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

package com.abhinav.otapulse.core.preferences

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

data class AppSettings(
    val advancedMode: Boolean = true,
    val autoUpdateCheck: Boolean = true,
    val autoSoftwareUpdateCheck: Boolean = true,
    val checkIntervalHours: Long = 6L,
    val checkIntervalMinutes: Long = 0L,
    val arbDetection: Boolean = true,
    val browserDesktopMode: Boolean = false,
    val browserShowControls: Boolean = true,
    val showJsonOutput: Boolean = false,
    val wifiOnlyDownloads: Boolean = false,
    val downloadLocation: String = "", // empty = default
    val bandwidthThrottleEnabled: Boolean = false,
    val bandwidthThrottleKbps: Int = 0, // 0 = unlimited
    val autoExtractAfterDownload: Boolean = false
)

@Singleton
class AppSettingsPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        const val PREFS_NAME = "app_settings_prefs"
        const val PREF_ADVANCED_MODE_ENABLED = "advanced_mode_enabled"
        const val PREF_AUTO_UPDATE_CHECK = "auto_update_check_enabled"
        const val PREF_AUTO_SOFTWARE_UPDATE_CHECK = "auto_software_update_check_enabled"
        const val PREF_CHECK_INTERVAL_HOURS = "check_interval_hours"
        const val PREF_CHECK_INTERVAL_MINUTES = "check_interval_minutes"
        const val PREF_ARB_DETECTION_ENABLED = "arb_detection_enabled"
        const val PREF_BROWSER_DESKTOP_MODE = "browser_desktop_mode"
        const val PREF_BROWSER_SHOW_CONTROLS = "browser_show_controls"
        const val PREF_SHOW_JSON_OUTPUT = "show_json_output"
        const val PREF_WIFI_ONLY_DOWNLOADS = "wifi_only_downloads"
        const val PREF_DOWNLOAD_LOCATION = "download_location"
        const val PREF_BANDWIDTH_THROTTLE_ENABLED = "bandwidth_throttle_enabled"
        const val PREF_BANDWIDTH_THROTTLE_KBPS = "bandwidth_throttle_kbps"
        const val PREF_AUTO_EXTRACT_AFTER_DOWNLOAD = "auto_extract_after_download"
        const val DEFAULT_CHECK_INTERVAL_HOURS = 6L
        const val DEFAULT_CHECK_INTERVAL_MINUTES = 0L
    }

    val appSettingsFlow: Flow<AppSettings> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            trySend(getAppSettings())
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        trySend(getAppSettings())
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun getAppSettings(): AppSettings {
        return AppSettings(
            advancedMode = prefs.getBoolean(PREF_ADVANCED_MODE_ENABLED, true),
            autoUpdateCheck = prefs.getBoolean(PREF_AUTO_UPDATE_CHECK, true),
            autoSoftwareUpdateCheck = prefs.getBoolean(PREF_AUTO_SOFTWARE_UPDATE_CHECK, true),
            checkIntervalHours = prefs.getLong(PREF_CHECK_INTERVAL_HOURS, DEFAULT_CHECK_INTERVAL_HOURS),
            checkIntervalMinutes = prefs.getLong(PREF_CHECK_INTERVAL_MINUTES, DEFAULT_CHECK_INTERVAL_MINUTES),
            arbDetection = prefs.getBoolean(PREF_ARB_DETECTION_ENABLED, true),
            browserDesktopMode = prefs.getBoolean(PREF_BROWSER_DESKTOP_MODE, false),
            browserShowControls = prefs.getBoolean(PREF_BROWSER_SHOW_CONTROLS, true),
            showJsonOutput = prefs.getBoolean(PREF_SHOW_JSON_OUTPUT, false),
            wifiOnlyDownloads = prefs.getBoolean(PREF_WIFI_ONLY_DOWNLOADS, false),
            downloadLocation = prefs.getString(PREF_DOWNLOAD_LOCATION, "").orEmpty(),
            bandwidthThrottleEnabled = prefs.getBoolean(PREF_BANDWIDTH_THROTTLE_ENABLED, false),
            bandwidthThrottleKbps = prefs.getInt(PREF_BANDWIDTH_THROTTLE_KBPS, 0),
            autoExtractAfterDownload = prefs.getBoolean(PREF_AUTO_EXTRACT_AFTER_DOWNLOAD, false)
        )
    }

    fun setAdvancedMode(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_ADVANCED_MODE_ENABLED, enabled).apply()
    }

    fun setAutoUpdateCheck(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_AUTO_UPDATE_CHECK, enabled).apply()
    }

    fun setAutoSoftwareUpdateCheck(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_AUTO_SOFTWARE_UPDATE_CHECK, enabled).apply()
    }

    fun setCheckInterval(hours: Long, minutes: Long) {
        prefs.edit()
            .putLong(PREF_CHECK_INTERVAL_HOURS, hours)
            .putLong(PREF_CHECK_INTERVAL_MINUTES, minutes)
            .apply()
    }

    fun setCheckIntervalHours(hours: Long) {
        setCheckInterval(hours, 0L)
    }

    fun setArbDetection(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_ARB_DETECTION_ENABLED, enabled).apply()
    }

    fun setBrowserDesktopMode(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_BROWSER_DESKTOP_MODE, enabled).apply()
    }

    fun setBrowserShowControls(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_BROWSER_SHOW_CONTROLS, enabled).apply()
    }

    fun setShowJsonOutput(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_SHOW_JSON_OUTPUT, enabled).apply()
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_WIFI_ONLY_DOWNLOADS, enabled).apply()
    }

    fun setDownloadLocation(path: String) {
        prefs.edit().putString(PREF_DOWNLOAD_LOCATION, path).apply()
    }

    fun setBandwidthThrottleEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_BANDWIDTH_THROTTLE_ENABLED, enabled).apply()
    }

    fun setBandwidthThrottleKbps(kbps: Int) {
        prefs.edit().putInt(PREF_BANDWIDTH_THROTTLE_KBPS, kbps).apply()
    }

    fun setAutoExtractAfterDownload(enabled: Boolean) {
        prefs.edit().putBoolean(PREF_AUTO_EXTRACT_AFTER_DOWNLOAD, enabled).apply()
    }
}

