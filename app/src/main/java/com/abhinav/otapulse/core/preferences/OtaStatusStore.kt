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

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.service.quicksettings.TileService
import android.text.format.DateUtils
import com.abhinav.otapulse.R
import com.abhinav.otapulse.core.common.DeviceUtils
import com.abhinav.otapulse.feature.quicktile.OtaQuickTileService
import com.abhinav.otapulse.feature.widget.OtaAppWidgetProvider

enum class OtaCheckStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    ERROR
}

data class OtaWidgetStatus(
    val status: OtaCheckStatus,
    val lastCheckedTime: Long,
    val currentVersion: String,
    val updateVersion: String?,
    val updateJson: String? = null,
    val deviceModel: String,
    val deviceName: String
)

object OtaStatusStore {
    private const val PREFS_NAME = "ota_widget_status_prefs"
    private const val KEY_STATUS = "key_status"
    private const val KEY_LAST_CHECKED = "key_last_checked"
    private const val KEY_CURRENT_VERSION = "key_current_version"
    private const val KEY_UPDATE_VERSION = "key_update_version"
    private const val KEY_UPDATE_JSON = "key_update_json"
    private const val KEY_DEVICE_MODEL = "key_device_model"
    private const val KEY_DEVICE_NAME = "key_device_name"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getStatus(context: Context): OtaWidgetStatus {
        val prefs = getPrefs(context)
        val statusName = prefs.getString(KEY_STATUS, OtaCheckStatus.IDLE.name)
        val status = runCatching { OtaCheckStatus.valueOf(statusName ?: OtaCheckStatus.IDLE.name) }
            .getOrDefault(OtaCheckStatus.IDLE)
        val lastChecked = prefs.getLong(KEY_LAST_CHECKED, 0L)

        val fallbackModel = DeviceUtils.getProductName()
        val fallbackName = DeviceUtils.getDeviceName().ifBlank { fallbackModel }
        val fallbackOta = DeviceUtils.getCurrentDeviceOtaVersion().ifBlank {
            DeviceUtils.getDisplayOtaVersion().ifBlank { DeviceUtils.getOsVersion() }
        }

        val currentVersion = prefs.getString(KEY_CURRENT_VERSION, fallbackOta) ?: fallbackOta
        val updateVersion = prefs.getString(KEY_UPDATE_VERSION, null)
        val updateJson = prefs.getString(KEY_UPDATE_JSON, null)
        val deviceModel = prefs.getString(KEY_DEVICE_MODEL, fallbackModel) ?: fallbackModel
        val deviceName = prefs.getString(KEY_DEVICE_NAME, fallbackName) ?: fallbackName

        return OtaWidgetStatus(
            status = status,
            lastCheckedTime = lastChecked,
            currentVersion = currentVersion,
            updateVersion = updateVersion,
            updateJson = updateJson,
            deviceModel = deviceModel,
            deviceName = deviceName
        )
    }

    fun saveStatus(
        context: Context,
        status: OtaCheckStatus,
        lastCheckedTime: Long = System.currentTimeMillis(),
        currentVersion: String? = null,
        updateVersion: String? = null,
        updateJson: String? = null,
        deviceModel: String? = null,
        deviceName: String? = null
    ) {
        val prefs = getPrefs(context)
        val current = getStatus(context)

        prefs.edit().apply {
            putString(KEY_STATUS, status.name)
            putLong(KEY_LAST_CHECKED, lastCheckedTime)
            putString(KEY_CURRENT_VERSION, currentVersion ?: current.currentVersion)
            putString(KEY_UPDATE_VERSION, updateVersion)
            val resolvedJson = when {
                updateJson != null -> updateJson
                status == OtaCheckStatus.UPDATE_AVAILABLE -> current.updateJson
                else -> null
            }
            putString(KEY_UPDATE_JSON, resolvedJson)
            putString(KEY_DEVICE_MODEL, deviceModel ?: current.deviceModel)
            putString(KEY_DEVICE_NAME, deviceName ?: current.deviceName)
            apply()
        }
    }

    fun saveChecking(context: Context) {
        val prefs = getPrefs(context)
        prefs.edit().putString(KEY_STATUS, OtaCheckStatus.CHECKING.name).apply()
    }

    fun notifyStatusChanged(context: Context) {
        // Update all home screen widgets
        OtaAppWidgetProvider.updateAllWidgets(context)

        // Request QS tile to refresh its state
        runCatching {
            val component = ComponentName(context, OtaQuickTileService::class.java)
            TileService.requestListeningState(context, component)
        }
    }

    fun formatRelativeTime(context: Context, timestamp: Long): String {
        if (timestamp <= 0L) {
            return context.getString(R.string.widget_status_unknown)
        }
        val now = System.currentTimeMillis()
        val diff = now - timestamp
        return if (diff < 60_000L) {
            context.getString(R.string.widget_last_checked_just_now)
        } else {
            val relative = DateUtils.getRelativeTimeSpanString(
                timestamp,
                now,
                DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE
            ).toString()
            context.getString(R.string.widget_last_checked_format, relative)
        }
    }
}

