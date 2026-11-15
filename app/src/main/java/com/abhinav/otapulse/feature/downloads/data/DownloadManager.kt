package com.abhinav.otapulse.feature.downloads.data

import android.content.Context
import android.os.Environment
import android.util.Log
import com.abhinav.otapulse.core.common.Md5Verifier
import com.abhinav.otapulse.core.common.VerificationResult
import com.abhinav.otapulse.core.download.DownloadError
import com.abhinav.otapulse.core.download.DownloadForegroundService
import com.abhinav.otapulse.core.download.DownloadListener
import com.abhinav.otapulse.core.download.DownloadRecord
import com.abhinav.otapulse.core.download.DownloadStatus
import com.abhinav.otapulse.core.download.OkHttpDownloadEngine
import com.abhinav.otapulse.core.model.DownloadInfo
import com.abhinav.otapulse.core.model.DownloadState
import com.abhinav.otapulse.core.model.Md5Status
import com.abhinav.otapulse.core.model.OtaUpdate
import com.abhinav.otapulse.core.model.toDownloadInfo
import com.abhinav.otapulse.core.model.toExtras
import com.abhinav.otapulse.feature.downloads.domain.DownloadRepository
import com.abhinav.otapulse.core.network.Component
import com.abhinav.otapulse.core.notifications.DownloadNotificationHelper
import com.abhinav.otapulse.core.network.OtaResolver
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: OkHttpDownloadEngine,
    private val notificationHelper: DownloadNotificationHelper,
    private val appSettingsPreferences: com.abhinav.otapulse.core.preferences.AppSettingsPreferences
) : DownloadRepository, DownloadListener {

    private val _allDownloads = MutableStateFlow<List<DownloadInfo>>(emptyList())
    override val allDownloads: StateFlow<List<DownloadInfo>> = _allDownloads.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    override val downloadStates: StateFlow<Map<String, DownloadState>> = _downloadStates.asStateFlow()

    private val ioScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // Thread-Safe Map for Rate Limiting to prevent SystemUI crashes
    private val lastProgressUpdateMap = ConcurrentHashMap<Int, Long>()

    // Speed Smoothing Map
    // Stores the calculated "smoothed" speed for each download ID to prevent visual jumping
    private val speedSmoothingMap = ConcurrentHashMap<Int, Long>()

    // MD5 Verification Status Map
    // Tracks the per-download MD5 verification state for UI display
    private val md5StatusMap = ConcurrentHashMap<Int, Md5Status>()

    // Track automatic retry attempts per download to prevent infinite loops.
    private val autoRetryAttempts = ConcurrentHashMap<Int, AtomicInteger>()

    init {
        engine.addListener(this)
        updateDownloadsList()
    }

    override fun getTargetFile(otaUpdate: OtaUpdate, deviceName: String, regionName: String): File {
        return resolveTargetFile(otaUpdate, deviceName, regionName, resolvedInfo = null)
    }

    override suspend fun getResolvedTargetFile(
        otaUpdate: OtaUpdate,
        deviceName: String,
        regionName: String
    ): File {
        val resolvedInfo = if (isDownloadCheckUrl(otaUpdate.downloadUrl)) {
            try {
                OtaResolver.resolveUrl(otaUpdate.downloadUrl)
            } catch (e: Exception) {
                Log.w(TAG, "URL resolution failed during target lookup, using original: ${e.message}")
                OtaResolver.ResolvedUrlInfo(otaUpdate.downloadUrl, null)
            }
        } else {
            // Direct CDN URL — no resolution needed, use as-is
            OtaResolver.ResolvedUrlInfo(otaUpdate.downloadUrl, null)
        }
        return resolveTargetFile(otaUpdate, deviceName, regionName, resolvedInfo)
    }

    private fun resolveTargetFile(
        otaUpdate: OtaUpdate,
        deviceName: String,
        regionName: String,
        resolvedInfo: OtaResolver.ResolvedUrlInfo?
    ): File {
        val customLoc = appSettingsPreferences.getAppSettings().downloadLocation
        val baseDir = if (customLoc.isNotBlank()) {
            val customDir = File(customLoc)
            if (customDir.exists() || customDir.mkdirs()) customDir
            else File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.getExternalFilesDir(null)
                    ?: context.filesDir,
                Component.OTA_UPDATES_DIR
            )
        } else {
            File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.getExternalFilesDir(null)
                    ?: context.filesDir,
                Component.OTA_UPDATES_DIR
            )
        }

        // Structure: OTAPulseDownloader/Firmware/<region>-<versionName>/
        val firmwareDir = File(baseDir, "Firmware")
        val versionName = sanitizeFolderSegment(otaUpdate.versionName ?: "Unknown")
        val regionFolderPrefix = sanitizeFolderSegment(regionName).takeIf { regionName.isNotBlank() }.orEmpty()
        val folderName = if (regionFolderPrefix.isBlank()) versionName else "$regionFolderPrefix-$versionName"
        val targetDir = File(firmwareDir, folderName).also {
            if (!it.exists()) it.mkdirs()
        }

        // Extract filename from the OTA URL (query params stripped by URL.path)
        val raw = otaUpdate.fileName.takeIf { isValidFilename(it) }
            ?: extractFileNameFromUrl(otaUpdate.downloadUrl).takeIf { isValidFilename(it) }
            ?: "ota_${System.currentTimeMillis()}.zip"

        // Safety: ext4 filename limit is 255 bytes — truncate while preserving extension
        val finalFileName = if (raw.length > 200) {
            val ext = if ('.' in raw) ".${raw.substringAfterLast('.')}" else ""
            raw.substringBeforeLast('.').take(200 - ext.length) + ext
        } else raw

        val resolvedUrl = resolvedInfo?.url.orEmpty()
        val cdName = resolvedInfo?.contentDispositionFileName
        val candidateName = when {
            isValidFilename(resolvedFileNameFromUrl(resolvedUrl)) -> {
                sanitizeFileName(resolvedFileNameFromUrl(resolvedUrl))
            }
            !cdName.isNullOrBlank() && isValidFilename(cdName) -> {
                sanitizeFileName(cdName)
            }
            else -> finalFileName
        }

        val targetDirCanonical = targetDir.canonicalFile
        val resolvedFile = File(targetDir, candidateName).canonicalFile
        return if (resolvedFile.parentFile?.canonicalFile == targetDirCanonical) {
            resolvedFile
        } else {
            Log.w(TAG, "Path traversal attempt detected in candidate filename '$candidateName'. Falling back to safe filename.")
            val safeFile = File(targetDir, sanitizeFileName(finalFileName)).canonicalFile
            if (safeFile.parentFile?.canonicalFile == targetDirCanonical) {
                safeFile
            } else {
                File(targetDir, "ota_${System.currentTimeMillis()}.zip")
            }
        }
    }

    override fun deleteFile(file: File): Boolean {
        return try {
            if (file.exists()) {
                val deleted = file.delete()
                if (deleted) {
                    Log.i(TAG, "File deleted successfully: ${file.absolutePath}")
                    cleanupEmptyParentDirectories(file)
                } else {
                    Log.e(TAG, "File.delete() returned false for: ${file.absolutePath}")
                }
                deleted
            } else {
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete file: ${file.absolutePath}", e)
            false
        }
    }

    override fun enqueueDownload(otaUpdate: OtaUpdate, deviceName: String, regionName: String, isFromHomeUpdate: Boolean) {
        ioScope.launch {
            Log.d(TAG, "Starting download process for ${otaUpdate.fileName}")

            // Only resolve downloadCheck URLs — direct CDN URLs need no resolution.
            val resolvedInfo = if (isDownloadCheckUrl(otaUpdate.downloadUrl)) {
                try {
                    OtaResolver.resolveUrl(otaUpdate.downloadUrl)
                } catch (e: Exception) {
                    Log.w(TAG, "URL resolution failed, using original: ${e.message}")
                    OtaResolver.ResolvedUrlInfo(otaUpdate.downloadUrl, null)
                }
            } else {
                OtaResolver.ResolvedUrlInfo(otaUpdate.downloadUrl, null)
            }
            val finalTargetFile = resolveTargetFile(otaUpdate, deviceName, regionName, resolvedInfo)
            val resolvedUrl = resolvedInfo.url

            Log.i(TAG, "Target File Path: ${finalTargetFile.absolutePath}")

            val otaInfoForExtras = otaUpdate.copy(fileName = finalTargetFile.name)
            val otaUpdateJson = Gson().toJson(otaInfoForExtras)

            val extras = mapOf(
                "otaUpdate" to otaUpdateJson,
                "deviceName" to deviceName,
                "regionName" to regionName,
                "originalFileName" to finalTargetFile.name,
                "isFromHomeUpdate" to isFromHomeUpdate.toString()
            ).toExtras()

            engine.enqueue(resolvedUrl, finalTargetFile.absolutePath, extras)
            Log.i(TAG, "Enqueued: ${finalTargetFile.absolutePath}")

            // Start foreground service to keep downloads alive in background
            DownloadForegroundService.start(context)
        }
    }

    private fun extractFileNameFromUrl(url: String): String {
        return try {
            val urlObj = java.net.URL(url)
            val path = urlObj.path
            val rawName = path.substringAfterLast('/')
            if (rawName.isBlank()) "" else URLDecoder.decode(rawName, "UTF-8")
        } catch (e: Exception) {
            url.substringAfterLast('/').takeIf { it.isNotBlank() }?.substringBefore('?') ?: ""
        }
    }

    private fun resolvedFileNameFromUrl(url: String): String {
        val fromResolved = try {
            java.net.URL(url).path.substringAfterLast('/').let {
                URLDecoder.decode(it, "UTF-8")
            }
        } catch (_: Exception) { "" }

        return if (fromResolved.length > 200) {
            val ext = if ('.' in fromResolved) ".${fromResolved.substringAfterLast('.')}" else ""
            fromResolved.substringBeforeLast('.').take(200 - ext.length) + ext
        } else fromResolved
    }

    private fun sanitizeFileName(name: String): String {
        val baseName = File(name).name
        val cleaned = baseName
            .replace(Regex("[\\\\/:*?\"<>|]+"), "_")
            .trim('.')
            .trim()
        return if (cleaned.length > 200) {
            val ext = if ('.' in cleaned) ".${cleaned.substringAfterLast('.')}" else ""
            cleaned.substringBeforeLast('.').take(200 - ext.length) + ext
        } else {
            cleaned.ifBlank { "ota_${System.currentTimeMillis()}.zip" }
        }
    }

    private fun isValidFilename(name: String): Boolean {
        if (name.isBlank() || name.contains("..") || name.contains('/') || name.contains('\\') || name.contains('\u0000')) {
            return false
        }
        val cleanName = File(name).name
        return cleanName.isNotBlank() &&
               !cleanName.equals(INVALID_FILENAME_DOWNLOAD_CHECK, ignoreCase = true) &&
               !cleanName.equals(INVALID_FILENAME_UNKNOWN_VERSION, ignoreCase = true) &&
               !cleanName.equals(INVALID_FILENAME_DOWNLOADED_FILE, ignoreCase = true)
    }

    private fun cleanupEmptyParentDirectories(file: File) {
        val baseDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.getExternalFilesDir(null)
                ?: context.filesDir,
            Component.OTA_UPDATES_DIR
        ).absoluteFile

        var current = file.parentFile?.absoluteFile
        while (current != null && current != baseDir) {
            val relativePath = runCatching { current.relativeTo(baseDir).path }.getOrNull() ?: break
            if (relativePath.isBlank()) break

            val children = current.listFiles()
            if (children != null && children.isEmpty()) {
                if (current.delete()) {
                    Log.i(TAG, "Removed empty directory: ${current.absolutePath}")
                    current = current.parentFile?.absoluteFile
                } else {
                    Log.w(TAG, "Failed to remove empty directory: ${current.absolutePath}")
                    break
                }
            } else {
                break
            }
        }
    }

    private fun sanitizeFolderSegment(value: String): String {
        return value
            .trim()
            .replace(Regex("[\\\\/:*?\"<>|]+"), "_")
            .replace(Regex("\\s+"), " ")
            .trim('.')
            .ifBlank { "Unknown" }
    }

    override fun pauseDownload(downloadInfo: DownloadInfo) {
        engine.pause(downloadInfo.id)
        notificationHelper.cancelNotification(downloadInfo.id)
    }

    override fun resumeDownload(downloadInfo: DownloadInfo) {
        // Reset the auto-retry counter so the user gets a fresh retry window after manually resuming.
        autoRetryAttempts.remove(downloadInfo.id)
        engine.resume(downloadInfo.id)
    }

    override fun cancelDownload(downloadInfo: DownloadInfo) {
        engine.cancel(downloadInfo.id)
        lastProgressUpdateMap.remove(downloadInfo.id)
        speedSmoothingMap.remove(downloadInfo.id)
        autoRetryAttempts.remove(downloadInfo.id)
        md5StatusMap.remove(downloadInfo.id)
    }

    override fun retryDownload(downloadInfo: DownloadInfo) {
        // Reset auto-retry counter on manual retry.
        autoRetryAttempts.remove(downloadInfo.id)
        engine.retry(downloadInfo.id)
    }

    override fun deleteDownload(downloadInfo: DownloadInfo) {
        val targetFile = File(downloadInfo.file)
        engine.delete(downloadInfo.id)
        if (targetFile.exists()) {
            val deleted = targetFile.delete()
            if (!deleted && targetFile.exists()) {
                Log.w(TAG, "Unable to delete file during download cleanup: ${targetFile.absolutePath}")
            }
        }
        if (!targetFile.exists()) {
            cleanupEmptyParentDirectories(targetFile)
        }
        lastProgressUpdateMap.remove(downloadInfo.id)
        speedSmoothingMap.remove(downloadInfo.id)
        autoRetryAttempts.remove(downloadInfo.id)
        md5StatusMap.remove(downloadInfo.id)
    }

    /** Checks if the error indicates an expired, invalid, or range-rejected download URL */
    private fun isExpiredUrlError(error: DownloadError): Boolean {
        return error == DownloadError.REQUEST_NOT_SUCCESSFUL ||
               error == DownloadError.HTTP_NOT_FOUND ||
               error == DownloadError.UNKNOWN
    }

    private fun shouldAutoRetry(error: DownloadError): Boolean {
        return isExpiredUrlError(error) ||
            error == DownloadError.NO_NETWORK_CONNECTION ||
            error == DownloadError.CONNECTION_TIMED_OUT ||
            error == DownloadError.UNKNOWN_IO_ERROR ||
            error == DownloadError.UNKNOWN
    }

    private fun scheduleAutoRetry(record: DownloadRecord, error: DownloadError): Boolean {
        if (!shouldAutoRetry(error)) return false

        val attempts = autoRetryAttempts.getOrPut(record.id) { AtomicInteger(0) }
        val nextAttempt = attempts.incrementAndGet()
        if (nextAttempt > MAX_AUTO_RETRY_ATTEMPTS) {
            attempts.set(MAX_AUTO_RETRY_ATTEMPTS)
            return false
        }

        val retryDelayMs = AUTO_RETRY_BASE_DELAY_MS * nextAttempt
        Log.w(
            TAG,
            "Auto retry scheduled for download ${record.id}: " +
                "attempt $nextAttempt/$MAX_AUTO_RETRY_ATTEMPTS in ${retryDelayMs}ms after $error"
        )

        updateSingleDownloadState(record)
        notificationHelper.cancelNotification(record.id)

        ioScope.launch {
            delay(retryDelayMs)
            engine.retry(record.id)
        }
        return true
    }

    private fun updateDownloadsList() {
        val downloads = engine.getDownloads()
        _allDownloads.value = downloads.map {
            it.toDownloadInfo(
                smoothedSpeed = speedSmoothingMap[it.id],
                md5Status = md5StatusMap[it.id] ?: Md5Status.NONE
            )
        }
    }

    private fun updateSingleDownloadState(record: DownloadRecord, newFilePath: String? = null, smoothedSpeed: Long? = null) {
        _allDownloads.update { currentDownloads ->
            val mutableList = currentDownloads.toMutableList()
            val index = mutableList.indexOfFirst { it.id == record.id }

            // Prefer passed smoothed speed, then map value, then fallback to null (which uses raw)
            val displaySpeed = smoothedSpeed ?: speedSmoothingMap[record.id]

            val updatedInfo = record.toDownloadInfo(
                newFilePath = newFilePath ?: record.file,
                smoothedSpeed = displaySpeed,
                md5Status = md5StatusMap[record.id] ?: Md5Status.NONE
            )

            if (index != -1) {
                mutableList[index] = updatedInfo
            } else {
                mutableList.add(updatedInfo)
            }
            mutableList.sortedByDescending { it.original.created }
        }
    }

    // --- DownloadListener Callbacks ---

    override fun onQueued(record: DownloadRecord, waitingOnNetwork: Boolean) {
        updateDownloadsList()
        notificationHelper.showProgressNotification(record.toDownloadInfo())
    }

    override fun onStarted(record: DownloadRecord) {
        // Reset smoothing and auto-retry counter on successful start.
        speedSmoothingMap[record.id] = 0L
        autoRetryAttempts.remove(record.id)
        updateSingleDownloadState(record)
        notificationHelper.showProgressNotification(record.toDownloadInfo())
        lastProgressUpdateMap[record.id] = System.currentTimeMillis()
    }

    override fun onProgress(record: DownloadRecord, etaInMilliSeconds: Long, downloadedBytesPerSecond: Long) {
        // SPEED SMOOTHING ALGORITHM
        // Applies a low-pass filter (Exponential Moving Average)
        // 80% previous speed + 20% current instantaneous speed
        val oldSpeed = speedSmoothingMap[record.id] ?: downloadedBytesPerSecond
        val smoothedSpeed = ((oldSpeed * 0.8) + (downloadedBytesPerSecond * 0.2)).toLong()

        speedSmoothingMap[record.id] = smoothedSpeed

        updateSingleDownloadState(record, smoothedSpeed = smoothedSpeed)

        val now = System.currentTimeMillis()
        val lastUpdate = lastProgressUpdateMap[record.id] ?: 0L

        if (now - lastUpdate >= PROGRESS_UPDATE_DELAY_MS) {
            notificationHelper.showProgressNotification(record.toDownloadInfo(smoothedSpeed = smoothedSpeed))
            lastProgressUpdateMap[record.id] = now
        }
    }

    override fun onCompleted(record: DownloadRecord) {
        ioScope.launch {
            lastProgressUpdateMap.remove(record.id)
            speedSmoothingMap.remove(record.id)
            autoRetryAttempts.remove(record.id)

            val completedDownloadInfo = record.toDownloadInfo(newFilePath = record.file)
            updateSingleDownloadState(record, newFilePath = record.file)
            notificationHelper.showCompletedNotification(completedDownloadInfo)
            Log.i(TAG, "Download completed: ${record.file}")

            // --- MD5 Verification ---
            verifyMd5(record)

            val appSettings = appSettingsPreferences.getAppSettings()
            if (appSettings.autoExtractAfterDownload) {
                tryAutoExtract(record)
            }

            // Stop foreground service if no more active downloads
            stopForegroundServiceIfIdle()
        }
    }

    /**
     * Runs post-download MD5 integrity verification.
     * Updates the UI state and notification based on the result.
     */
    private suspend fun verifyMd5(record: DownloadRecord) {
        val otaUpdateString = record.extras["otaUpdate"] ?: ""
        val otaUpdate = if (otaUpdateString.isBlank()) null else OtaUpdate.fromString(otaUpdateString)
        val expectedMd5 = otaUpdate?.md5.orEmpty()

        if (expectedMd5.isBlank()) {
            md5StatusMap[record.id] = Md5Status.SKIPPED
            updateSingleDownloadState(record, newFilePath = record.file)
            Log.d(TAG, "MD5 verification skipped for ${record.file} — no hash available")
            return
        }

        // Set VERIFYING state so the UI shows a loading indicator
        md5StatusMap[record.id] = Md5Status.VERIFYING
        updateSingleDownloadState(record, newFilePath = record.file)

        val file = File(record.file)
        val result = Md5Verifier.verify(file, expectedMd5)

        val md5Status = when (result) {
            VerificationResult.VERIFIED -> Md5Status.VERIFIED
            VerificationResult.FAILED -> Md5Status.FAILED
            VerificationResult.SKIPPED -> Md5Status.SKIPPED
            VerificationResult.ERROR -> Md5Status.ERROR
        }

        md5StatusMap[record.id] = md5Status
        updateSingleDownloadState(record, newFilePath = record.file)

        // Update the notification with the verification result
        val downloadInfo = record.toDownloadInfo(newFilePath = record.file, md5Status = md5Status)
        when (md5Status) {
            Md5Status.VERIFIED -> notificationHelper.showVerifiedNotification(downloadInfo)
            Md5Status.FAILED -> notificationHelper.showMd5FailedNotification(downloadInfo)
            else -> { /* No notification change for SKIPPED/ERROR */ }
        }
    }

    private fun tryAutoExtract(record: DownloadRecord) {
        val otaUpdateString = record.extras["otaUpdate"] ?: ""
        val otaUpdate = if (otaUpdateString.isBlank()) null else OtaUpdate.fromString(otaUpdateString)
        val targetFile = File(record.file)
        if (!targetFile.exists()) return

        val versionName = otaUpdate?.versionName ?: targetFile.nameWithoutExtension
        val regionName = record.extras["region"] ?: ""
        val workRequest = androidx.work.OneTimeWorkRequestBuilder<com.abhinav.otapulse.arb.worker.PartitionExtractorWorker>()
            .setInputData(
                androidx.work.workDataOf(
                    com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_SOURCE to targetFile.absolutePath,
                    com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_URL to targetFile.absolutePath,
                    com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_VERSION_NAME to versionName,
                    com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_PARTITION_NAMES to arrayOf("boot", "init_boot"),
                    com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_REGION_NAME to regionName
                )
            )
            .build()
        androidx.work.WorkManager.getInstance(context).enqueue(workRequest)
        Log.i(TAG, "Enqueued auto-extraction for ${targetFile.name}")
    }

    override fun onError(record: DownloadRecord, error: DownloadError, throwable: Throwable?) {
        lastProgressUpdateMap.remove(record.id)
        speedSmoothingMap.remove(record.id)

        if (scheduleAutoRetry(record, error)) {
            return
        }

        autoRetryAttempts.remove(record.id)
        handleDefaultError(record, error, throwable)

        // Stop foreground service if no more active downloads
        stopForegroundServiceIfIdle()
    }

    private fun handleDefaultError(record: DownloadRecord, error: DownloadError, throwable: Throwable?) {
        updateSingleDownloadState(record)
        notificationHelper.showErrorNotification(record.toDownloadInfo())
        Log.e(TAG, "Download error for ${record.file}: $error - ${throwable?.message}")
    }

    override fun onCancelled(record: DownloadRecord) {
        updateSingleDownloadState(record)
        notificationHelper.cancelNotification(record.id)
        lastProgressUpdateMap.remove(record.id)
        speedSmoothingMap.remove(record.id)
        autoRetryAttempts.remove(record.id)
        md5StatusMap.remove(record.id)

        // Stop foreground service if no more active downloads
        stopForegroundServiceIfIdle()
    }

    override fun onRemoved(record: DownloadRecord) {
        updateDownloadsList()
        notificationHelper.cancelNotification(record.id)
        lastProgressUpdateMap.remove(record.id)
        speedSmoothingMap.remove(record.id)
        autoRetryAttempts.remove(record.id)
        md5StatusMap.remove(record.id)
    }

    override fun onDeleted(record: DownloadRecord) {
        updateDownloadsList()
        notificationHelper.cancelNotification(record.id)
        lastProgressUpdateMap.remove(record.id)
        speedSmoothingMap.remove(record.id)
        autoRetryAttempts.remove(record.id)
        md5StatusMap.remove(record.id)
    }

    override fun onAdded(record: DownloadRecord) = updateDownloadsList()
    
    override fun onPaused(record: DownloadRecord) {
        updateSingleDownloadState(record)
        notificationHelper.showProgressNotification(record.toDownloadInfo(smoothedSpeed = speedSmoothingMap[record.id]))

        // Stop foreground service if no more active downloads
        stopForegroundServiceIfIdle()
    }

    override fun onResumed(record: DownloadRecord) {
        updateSingleDownloadState(record)
        notificationHelper.showProgressNotification(record.toDownloadInfo(smoothedSpeed = speedSmoothingMap[record.id]))
    }

    companion object {
        private const val TAG = "DownloadManager"

        private const val PROGRESS_UPDATE_DELAY_MS = 800L // Only update notification every 800ms
        private const val MAX_AUTO_RETRY_ATTEMPTS = 3
        private const val AUTO_RETRY_BASE_DELAY_MS = 1_500L

        // Sentinel filenames that indicate an invalid or placeholder download name
        private const val INVALID_FILENAME_DOWNLOAD_CHECK = "downloadCheck"
        private const val INVALID_FILENAME_UNKNOWN_VERSION = "External-Unknown Version.zip"
        private const val INVALID_FILENAME_DOWNLOADED_FILE = "downloaded_file.zip"

        /**
         * Returns true for `downloadCheck` API URLs that OtaResolver can follow to get a
         * fresh direct CDN URL. Direct CDN URLs (e.g. allawnfs.com signed URLs) return false.
         */
        fun isDownloadCheckUrl(url: String): Boolean =
            url.contains("/downloadCheck", ignoreCase = true)
    }

    /**
     * Stops the foreground service if no downloads are actively running or queued.
     */
    private fun stopForegroundServiceIfIdle() {
        if (!engine.hasActiveDownloads()) {
            DownloadForegroundService.stop(context)
        }
    }
}

