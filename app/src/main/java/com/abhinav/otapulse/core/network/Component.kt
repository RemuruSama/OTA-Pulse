package com.abhinav.otapulse.core.network

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import java.io.File

object Component {
    const val OTA_UPDATES_DIR = "OTAPulseDownloader"

    /**
     * Returns the default base directory for OTA Pulse downloads, extracted partitions,
     * and JSON exports (`/storage/emulated/0/OTAPulseDownloader`), falling back to
     * app-specific storage on Android 11+ if All Files Access is not granted.
     */
    fun getDefaultBaseDir(context: Context): File {
        val root = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.getExternalFilesDir(null)
                ?: context.filesDir
        } else {
            @Suppress("DEPRECATION")
            Environment.getExternalStorageDirectory()
        }
        return File(root, OTA_UPDATES_DIR)
    }
}

@Parcelize
data class NetworkComponent(
    val componentId: String,
    val componentName: String,
    val componentVersion: String,
    val size: String,
    val manualUrl: String?,
    val url: String,
    val md5: String,
    val otaStreamingProperty: String?,
    val vabPackageHash: String?,
    val extraParams: String?,
    val fileHash: String?,
    val fileSize: String?,
    val metadataHash: String?,
    val metadataSize: String?,
    val androidVersion: String?,
    val oplusRomVersion: String?,
    val securityPatch: String?,
    val securityPatchVendor: String?,
    val versionTypeId: String?,
    val versionName: String?,
    val realVersionName: String?,
    val realAndroidVersion: String?,
    val realOsVersion: String?,
    val osVersion: String?,
    val colorOSVersion: String?,
    val panelUrl: String?,
    val realOtaVersion: String?,
    val rawJson: String? = null,
    val publishedTime: Long = 0,
    val status: String? = null,
    val nvId16: String? = null,
    val packetId: String? = null,
    val packetType: String? = null,
    val forbidOtaLocalUpdate: String? = null,
    val otaRootOrDebug: String? = null,
    val otaTargetVersion: String? = null,
    val oplusSeparateSoft: String? = null,
    val descriptionUrl: String? = null,
    val nightUpdateLimit: String? = null,
    val versionTypeH5: String? = null,
    val androidApiLevel: String? = null,
    val versionCode: Long? = null,
    val upgradeTips: String? = null,
    val secLevel: String? = null,
    val componentAssembleType: Boolean? = null,
    val firstTitle: String? = null,
    val opexVersionName: String? = null,
    val opexContent: String? = null,
    val opexTitle: String? = null,
    val oplusUpdateEngineVerifyDisable: String? = null,
    val changelogText: String? = null
) : Parcelable

