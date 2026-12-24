/*
 * Copyright (C) 2026 OTA Pulse
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.abhinav.otapulse.feature.watchlist.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import com.abhinav.otapulse.core.common.OtaUtils.resolvedOtaVersion
import com.abhinav.otapulse.core.model.OtaUpdate
import com.abhinav.otapulse.core.model.WatchlistDevice
import com.abhinav.otapulse.core.preferences.AppSettingsPreferences
import com.abhinav.otapulse.core.watchlist.WatchlistRepository
import com.abhinav.otapulse.core.watchlist.WatchlistScanner
import com.abhinav.otapulse.core.worker.SoftwareUpdateScheduler
import com.abhinav.otapulse.feature.downloads.domain.DownloadRepository
import com.abhinav.otapulse.feature.devicecatalog.ui.PartitionSelectDialogData
import com.abhinav.otapulse.ota.engine.OtaExtractor
import com.abhinav.otapulse.arb.worker.PartitionExtractorWorker
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class WatchlistUiState(
    val isScanningAll: Boolean = false,
    val scanningDeviceIds: Set<String> = emptySet(),
    val toastMessage: String? = null,
    val showAddCustomDialog: Boolean = false,
    val selectedOtaUpdate: OtaUpdate? = null,
    val selectedDeviceName: String = "",
    val selectedRegion: String = "",
    val isFetchingPartitions: Boolean = false,
    val showPartitionDialog: PartitionSelectDialogData? = null,
    val isStartingExtraction: Boolean = false
)

@HiltViewModel
class WatchlistViewModel @Inject constructor(
    application: Application,
    private val watchlistRepository: WatchlistRepository,
    private val watchlistScanner: WatchlistScanner,
    private val downloadRepository: DownloadRepository,
    private val otaExtractor: OtaExtractor,
    private val appSettingsPreferences: AppSettingsPreferences,
    private val gson: Gson
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(WatchlistUiState())
    val uiState: StateFlow<WatchlistUiState> = _uiState.asStateFlow()

    private val workManager = WorkManager.getInstance(application)

    val checkIntervalHours: StateFlow<Long> =
        appSettingsPreferences.appSettingsFlow
            .map { it.checkIntervalHours }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = appSettingsPreferences.getAppSettings().checkIntervalHours
            )

    val checkIntervalMinutes: StateFlow<Long> =
        appSettingsPreferences.appSettingsFlow
            .map { it.checkIntervalMinutes }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = appSettingsPreferences.getAppSettings().checkIntervalMinutes
            )

    val watchlist: StateFlow<List<WatchlistDevice>> =
        watchlistRepository.watchlistFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = watchlistRepository.getWatchlistSync()
        )

    fun showAddCustomDialog() {
        _uiState.update { it.copy(showAddCustomDialog = true) }
    }

    fun dismissAddCustomDialog() {
        _uiState.update { it.copy(showAddCustomDialog = false) }
    }

    fun addCustomDevice(
        productModel: String,
        productName: String,
        region: String,
        versionLetter: String = "A",
        server: String = "GL",
        ruiVersion: Int = 7,
        nvId: String? = null,
        imei: String = "0",
        beta: Boolean = true,
        language: String = "en-EN",
        reqMode: String = "taste",
        gray: Int = 0
    ) {
        val model = productModel.trim().uppercase()
        val name = productName.trim().ifBlank { model }
        val reg = region.trim().uppercase()
        val id = WatchlistRepository.generateId(name, reg)

        val resolvedNvId = nvId?.trim()?.ifBlank { null } ?: com.abhinav.otapulse.catalog.model.RegionData.regions.find {
            it.displayName.equals(reg, ignoreCase = true)
        }?.nvid

        val device = WatchlistDevice(
            id = id,
            deviceName = name,
            productModel = model,
            productName = name,
            region = reg,
            nvId = resolvedNvId,
            ruiVersion = ruiVersion,
            currentLetter = versionLetter.ifBlank { "A" },
            server = server.ifBlank { "GL" },
            imei = imei.ifBlank { "0" },
            beta = beta,
            language = language.ifBlank { "en-EN" },
            reqMode = reqMode.ifBlank { "manual" },
            gray = gray,
            isCustom = true,
            enabled = true
        )
        watchlistRepository.addOrUpdate(device)
        _uiState.update { it.copy(toastMessage = "Added $name ($reg). Starting predefined full scan…") }

        // Always trigger fully predefined full scan immediately upon adding
        scanSingleDevice(device)
    }

    /**
     * Runs an exhaustive full scan across all branches, servers, and request modes for a single device,
     * immediately notifying the user when an update is found.
     */
    fun scanSingleDevice(device: WatchlistDevice, forceNotification: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(scanningDeviceIds = it.scanningDeviceIds + device.id) }
            try {
                val result = watchlistScanner.scanDevice(
                    watched = device,
                    postNotification = true,
                    forceNotification = forceNotification
                )
                result.onSuccess { ota ->
                    if (ota != null) {
                        val ver = ota.versionName ?: ota.resolvedOtaVersion()
                        _uiState.update {
                            it.copy(toastMessage = "Discovered build for ${device.deviceName}: $ver (Notification posted)")
                        }
                    } else {
                        _uiState.update {
                            it.copy(toastMessage = "${device.deviceName} is up to date (no active builds)")
                        }
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(toastMessage = "Scan failed for ${device.deviceName}: ${err.message}")
                    }
                }
            } finally {
                _uiState.update { it.copy(scanningDeviceIds = it.scanningDeviceIds - device.id) }
            }
        }
    }

    /**
     * Executes parallel exhaustive full scans across all branches, servers, and modes for all enabled devices.
     */
    fun scanAllDevices() {
        viewModelScope.launch {
            val enabledDevices = watchlist.value.filter { it.enabled }
            if (enabledDevices.isEmpty()) {
                _uiState.update { it.copy(toastMessage = "No enabled devices to scan") }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isScanningAll = true,
                    scanningDeviceIds = enabledDevices.map { d -> d.id }.toSet(),
                    toastMessage = "Starting full scan for ${enabledDevices.size} devices…"
                )
            }

            try {
                var foundCount = 0
                var failedCount = 0
                coroutineScope {
                    enabledDevices.map { device ->
                        async {
                            try {
                                val result = watchlistScanner.scanDevice(
                                    watched = device,
                                    postNotification = true,
                                    forceNotification = true
                                )
                                if (result.isSuccess) {
                                    if (result.getOrNull() != null) 1 else 0
                                } else {
                                    -1
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w("WatchlistVM", "Scan failed for ${device.deviceName}: ${e.message}")
                                -1
                            }
                        }
                    }.forEach { deferred ->
                        when (deferred.await()) {
                            1 -> foundCount++
                            -1 -> failedCount++
                        }
                    }
                }
                val summary = buildString {
                    append("Scanned ${enabledDevices.size} device${if (enabledDevices.size == 1) "" else "s"}: ")
                    when {
                        foundCount > 0 -> append("$foundCount update${if (foundCount == 1) "" else "s"} found")
                        else -> append("no new updates")
                    }
                    if (failedCount > 0) append(", $failedCount failed")
                }
                _uiState.update { it.copy(toastMessage = summary) }
            } finally {
                _uiState.update {
                    it.copy(
                        isScanningAll = false,
                        scanningDeviceIds = emptySet()
                    )
                }
            }
        }
    }

    fun openOtaDetails(device: WatchlistDevice) {
        val json = device.latestOtaJson
        if (!json.isNullOrBlank()) {
            val ota = runCatching { gson.fromJson(json, OtaUpdate::class.java) }.getOrNull()
            if (ota != null) {
                _uiState.update {
                    it.copy(
                        selectedOtaUpdate = ota,
                        selectedDeviceName = device.deviceName,
                        selectedRegion = device.region
                    )
                }
                return
            }
        }
        // If not cached yet, trigger immediate scan
        _uiState.update { it.copy(toastMessage = "Scanning for ${device.deviceName} details…") }
        viewModelScope.launch {
            val result = watchlistScanner.scanDevice(device, postNotification = false)
            result.getOrNull()?.let { ota ->
                _uiState.update {
                    it.copy(
                        selectedOtaUpdate = ota,
                        selectedDeviceName = device.deviceName,
                        selectedRegion = device.region
                    )
                }
            } ?: run {
                _uiState.update { it.copy(toastMessage = "No OTA build currently found for ${device.deviceName}") }
            }
        }
    }

    fun closeOtaDetails() {
        _uiState.update {
            it.copy(
                selectedOtaUpdate = null,
                selectedDeviceName = "",
                selectedRegion = "",
                showPartitionDialog = null
            )
        }
    }

    fun startDownload(ota: OtaUpdate, deviceName: String, region: String) {
        viewModelScope.launch {
            downloadRepository.enqueueDownload(ota, deviceName, region, isFromHomeUpdate = false)
            _uiState.update { it.copy(toastMessage = "Download queued: ${ota.versionName ?: "OTA Update"}") }
        }
    }

    fun fetchExtractablePartitions(ota: OtaUpdate) {
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingPartitions = true) }
            try {
                val session = otaExtractor.open(ota.url)
                val partitions = otaExtractor.listPartitions(session)
                _uiState.update {
                    it.copy(
                        isFetchingPartitions = false,
                        showPartitionDialog = PartitionSelectDialogData(
                            url = ota.url,
                            versionName = ota.versionName ?: "OTA Build",
                            partitions = partitions
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e("WatchlistVM", "Error listing partitions", e)
                _uiState.update {
                    it.copy(
                        isFetchingPartitions = false,
                        toastMessage = "Could not parse payload partitions: ${e.message}"
                    )
                }
            }
        }
    }

    fun clearPartitionDialog() {
        _uiState.update { it.copy(showPartitionDialog = null) }
    }

    fun extractPartitions(url: String, versionName: String, partitionNames: List<String>): UUID {
        val data = workDataOf(
            PartitionExtractorWorker.KEY_SOURCE to url,
            PartitionExtractorWorker.KEY_URL to url,
            PartitionExtractorWorker.KEY_VERSION_NAME to versionName,
            PartitionExtractorWorker.KEY_PARTITION_NAMES to partitionNames.toTypedArray(),
            PartitionExtractorWorker.KEY_REGION_NAME to _uiState.value.selectedRegion
        )
        val tagNames = partitionNames.joinToString("_")
        val request = OneTimeWorkRequestBuilder<PartitionExtractorWorker>()
            .setInputData(data)
            .addTag("extraction_$tagNames")
            .build()
        workManager.enqueue(request)
        _uiState.update { it.copy(isStartingExtraction = true) }
        return request.id
    }

    fun clearStartingExtraction() {
        _uiState.update { it.copy(isStartingExtraction = false) }
    }

    fun setCheckInterval(hours: Long, minutes: Long) {
        appSettingsPreferences.setCheckInterval(hours, minutes)
        val displayLabel = if (minutes == 0L) "${hours}h" else if (hours == 0L) "${minutes}m" else "${hours}h ${minutes}m"
        _uiState.update { it.copy(toastMessage = "Check interval updated to every $displayLabel") }
        if (appSettingsPreferences.getAppSettings().autoSoftwareUpdateCheck) {
            SoftwareUpdateScheduler.enqueuePeriodicCheck(
                getApplication(),
                appSettings = appSettingsPreferences.getAppSettings(),
                replaceExisting = true
            )
        }
    }

    fun setCheckIntervalHours(hours: Long) {
        setCheckInterval(hours, 0L)
    }

    fun removeDevice(id: String) = watchlistRepository.remove(id)

    fun setEnabled(id: String, enabled: Boolean) = watchlistRepository.setEnabled(id, enabled)

    fun clearAll() = watchlistRepository.clearAll()

    fun exportWatchlistToFile(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val json = watchlistRepository.exportWatchlist()
                val context = getApplication<Application>()
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(json.toByteArray(Charsets.UTF_8))
                }
                _uiState.update { it.copy(toastMessage = "Watchlist exported successfully") }
            } catch (e: Exception) {
                Log.e("WatchlistViewModel", "Failed to export watchlist", e)
                _uiState.update { it.copy(toastMessage = "Export failed: ${e.message}") }
            }
        }
    }

    fun importWatchlistFromFile(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val context = getApplication<Application>()
                val json = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    inputStream.bufferedReader(Charsets.UTF_8).readText()
                } ?: throw IllegalArgumentException("Could not read file")
                val result = watchlistRepository.importWatchlist(json)
                result.fold(
                    onSuccess = { count ->
                        _uiState.update { it.copy(toastMessage = "Imported $count device(s) successfully") }
                    },
                    onFailure = { error ->
                        _uiState.update { it.copy(toastMessage = "Import failed: ${error.message}") }
                    }
                )
            } catch (e: Exception) {
                Log.e("WatchlistViewModel", "Failed to import watchlist", e)
                _uiState.update { it.copy(toastMessage = "Import failed: ${e.message}") }
            }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }
}
