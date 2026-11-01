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

package com.abhinav.otapulse.feature.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.abhinav.otapulse.R
import com.abhinav.otapulse.app.MainActivity
import com.abhinav.otapulse.core.common.DeviceUtils
import com.abhinav.otapulse.core.preferences.OtaCheckStatus
import com.abhinav.otapulse.core.preferences.OtaStatusStore
import com.abhinav.otapulse.core.preferences.OtaWidgetStatus
import com.abhinav.otapulse.core.worker.SoftwareUpdateCheckWorker

class OtaAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_CHECK_NOW) {
            // Update UI state to CHECKING immediately
            OtaStatusStore.saveChecking(context)
            updateAllWidgets(context)

            // Trigger immediate background check worker
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<SoftwareUpdateCheckWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(SoftwareUpdateCheckWorker.KEY_IS_MANUAL to true))
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                SoftwareUpdateCheckWorker.MANUAL_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                workRequest
            )
        }
    }

    companion object {
        const val ACTION_CHECK_NOW = "com.abhinav.otapulse.action.WIDGET_CHECK_NOW"

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val status = OtaStatusStore.getStatus(context)

            val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val compactViews = buildRemoteViews(context, status, R.layout.widget_ota_pulse_compact)
                val wideViews = buildRemoteViews(context, status, R.layout.widget_ota_pulse)
                RemoteViews(
                    mapOf(
                        SizeF(120f, 90f) to compactViews,
                        SizeF(240f, 90f) to wideViews
                    )
                )
            } else {
                buildRemoteViews(context, status, R.layout.widget_ota_pulse)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun buildRemoteViews(
            context: Context,
            status: OtaWidgetStatus,
            @LayoutRes layoutId: Int
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutId)

            // Header: Device Name & Product Name pill (ro.product.name)
            val productName = DeviceUtils.getProductName().ifBlank { status.deviceModel }
            views.setTextViewText(R.id.tv_widget_device_name, status.deviceName)
            views.setTextViewText(R.id.tv_widget_device_model, productName)

            val isAmoled = isAmoledTheme(context)

            // Pure Black AMOLED vs Material 3 Dynamic Styling
            if (isAmoled) {
                views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_card_amoled)
                views.setTextColor(R.id.tv_widget_device_name, android.graphics.Color.WHITE)
                views.setInt(R.id.tv_widget_device_model, "setBackgroundResource", R.drawable.bg_widget_pill_amoled)
                views.setTextColor(
                    R.id.tv_widget_device_model,
                    androidx.core.content.ContextCompat.getColor(context, R.color.amoled_on_surface)
                )
                views.setInt(R.id.btn_widget_refresh, "setColorFilter", android.graphics.Color.parseColor("#CCCCCC"))
            } else {
                views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.bg_widget_card)
                views.setTextColor(
                    R.id.tv_widget_device_name,
                    androidx.core.content.ContextCompat.getColor(context, R.color.widget_text_primary)
                )
                views.setInt(R.id.tv_widget_device_model, "setBackgroundResource", R.drawable.bg_widget_pill)
                views.setTextColor(
                    R.id.tv_widget_device_model,
                    androidx.core.content.ContextCompat.getColor(context, R.color.widget_text_secondary)
                )
                views.setInt(
                    R.id.btn_widget_refresh,
                    "setColorFilter",
                    androidx.core.content.ContextCompat.getColor(context, R.color.widget_text_secondary)
                )
            }

            val statusTextColor = if (isAmoled) {
                android.graphics.Color.WHITE
            } else {
                androidx.core.content.ContextCompat.getColor(context, R.color.widget_text_primary)
            }

            val versionTextColor = if (isAmoled) {
                android.graphics.Color.parseColor("#9E9E9E")
            } else {
                androidx.core.content.ContextCompat.getColor(context, R.color.widget_text_secondary)
            }

            val neutralBadgeBg = if (isAmoled) {
                R.drawable.bg_widget_status_circle_amoled
            } else {
                R.drawable.bg_widget_status_circle_neutral
            }

            val neutralPillBg = if (isAmoled) {
                R.drawable.bg_widget_pill_amoled
            } else {
                R.drawable.bg_widget_pill
            }

            val neutralTextColor = if (isAmoled) {
                androidx.core.content.ContextCompat.getColor(context, R.color.amoled_on_surface)
            } else {
                androidx.core.content.ContextCompat.getColor(context, R.color.widget_text_secondary)
            }

            // Status headline, emblem background, icon, and action button
            val isChecking = status.status == OtaCheckStatus.CHECKING
            if (isChecking) {
                views.setViewVisibility(R.id.pb_widget_status, android.view.View.VISIBLE)
                views.setViewVisibility(R.id.iv_widget_status, android.view.View.GONE)
            } else {
                views.setViewVisibility(R.id.pb_widget_status, android.view.View.GONE)
                views.setViewVisibility(R.id.iv_widget_status, android.view.View.VISIBLE)
            }

            when (status.status) {
                OtaCheckStatus.CHECKING -> {
                    views.setInt(
                        R.id.layout_status_badge,
                        "setBackgroundResource",
                        neutralBadgeBg
                    )
                    views.setTextViewText(
                        R.id.tv_widget_status,
                        context.getString(R.string.widget_status_checking)
                    )
                    views.setTextColor(R.id.tv_widget_status, statusTextColor)
                    views.setTextViewText(R.id.tv_widget_version, status.currentVersion)
                    views.setTextColor(R.id.tv_widget_version, versionTextColor)
                    views.setInt(
                        R.id.layout_widget_action,
                        "setBackgroundResource",
                        neutralPillBg
                    )
                    views.setTextViewText(R.id.tv_widget_action_label, "...")
                    views.setTextColor(R.id.tv_widget_action_label, neutralTextColor)
                }
                OtaCheckStatus.UPDATE_AVAILABLE -> {
                    views.setInt(
                        R.id.layout_status_badge,
                        "setBackgroundResource",
                        R.drawable.bg_widget_status_circle_accent
                    )
                    views.setTextViewText(
                        R.id.tv_widget_status,
                        context.getString(R.string.widget_status_update_available)
                    )
                    views.setTextColor(R.id.tv_widget_status, statusTextColor)
                    views.setTextViewText(
                        R.id.tv_widget_version,
                        status.updateVersion ?: status.currentVersion
                    )
                    views.setTextColor(R.id.tv_widget_version, versionTextColor)
                    views.setImageViewResource(
                        R.id.iv_widget_status,
                        R.drawable.ic_widget_update_arrow
                    )
                    views.setInt(
                        R.id.layout_widget_action,
                        "setBackgroundResource",
                        R.drawable.bg_widget_chip_accent
                    )
                    views.setTextViewText(R.id.tv_widget_action_label, "View ›")
                    views.setTextColor(
                        R.id.tv_widget_action_label,
                        androidx.core.content.ContextCompat.getColor(context, R.color.widget_on_accent_container)
                    )
                }
                OtaCheckStatus.UP_TO_DATE -> {
                    views.setInt(
                        R.id.layout_status_badge,
                        "setBackgroundResource",
                        R.drawable.bg_widget_status_circle_ok
                    )
                    views.setTextViewText(
                        R.id.tv_widget_status,
                        context.getString(R.string.widget_status_up_to_date)
                    )
                    views.setTextColor(R.id.tv_widget_status, statusTextColor)
                    views.setTextViewText(R.id.tv_widget_version, status.currentVersion)
                    views.setTextColor(R.id.tv_widget_version, versionTextColor)
                    views.setImageViewResource(R.id.iv_widget_status, R.drawable.ic_widget_check)
                    views.setInt(
                        R.id.layout_widget_action,
                        "setBackgroundResource",
                        R.drawable.bg_widget_chip_ok
                    )
                    views.setTextViewText(R.id.tv_widget_action_label, "Latest")
                    views.setTextColor(
                        R.id.tv_widget_action_label,
                        androidx.core.content.ContextCompat.getColor(context, R.color.widget_status_ok_text)
                    )
                }
                OtaCheckStatus.ERROR -> {
                    views.setInt(
                        R.id.layout_status_badge,
                        "setBackgroundResource",
                        neutralBadgeBg
                    )
                    views.setTextViewText(
                        R.id.tv_widget_status,
                        context.getString(R.string.widget_status_error)
                    )
                    views.setTextColor(R.id.tv_widget_status, statusTextColor)
                    views.setTextViewText(R.id.tv_widget_version, status.currentVersion)
                    views.setTextColor(R.id.tv_widget_version, versionTextColor)
                    views.setImageViewResource(R.id.iv_widget_status, R.drawable.ic_widget_refresh)
                    views.setInt(
                        R.id.layout_widget_action,
                        "setBackgroundResource",
                        neutralPillBg
                    )
                    views.setTextViewText(R.id.tv_widget_action_label, "Retry")
                    views.setTextColor(R.id.tv_widget_action_label, neutralTextColor)
                }
                OtaCheckStatus.IDLE -> {
                    views.setInt(
                        R.id.layout_status_badge,
                        "setBackgroundResource",
                        neutralBadgeBg
                    )
                    views.setTextViewText(
                        R.id.tv_widget_status,
                        context.getString(R.string.widget_status_unknown)
                    )
                    views.setTextColor(R.id.tv_widget_status, statusTextColor)
                    views.setTextViewText(R.id.tv_widget_version, status.currentVersion)
                    views.setTextColor(R.id.tv_widget_version, versionTextColor)
                    views.setImageViewResource(R.id.iv_widget_status, R.drawable.ic_widget_refresh)
                    views.setInt(
                        R.id.layout_widget_action,
                        "setBackgroundResource",
                        neutralPillBg
                    )
                    views.setTextViewText(R.id.tv_widget_action_label, "Check")
                    views.setTextColor(
                        R.id.tv_widget_action_label,
                        if (isAmoled) android.graphics.Color.WHITE else androidx.core.content.ContextCompat.getColor(context, R.color.widget_text_primary)
                    )
                }
            }

            // Footer
            views.setTextViewText(
                R.id.tv_widget_last_checked,
                OtaStatusStore.formatRelativeTime(context, status.lastCheckedTime)
            )
            val isOnePlus = DeviceUtils.getDeviceBrand().equals("OnePlus", ignoreCase = true) ||
                status.deviceModel.startsWith("CPH", ignoreCase = true)
            val osDisplay = if (isOnePlus) {
                "OxygenOS ${DeviceUtils.getAndroidVersion()}"
            } else {
                "Android ${DeviceUtils.getAndroidVersion()}"
            }
            views.setTextViewText(R.id.tv_widget_action_hint, osDisplay)

            val footerTextColor = if (isAmoled) {
                android.graphics.Color.parseColor("#757575")
            } else {
                androidx.core.content.ContextCompat.getColor(context, R.color.widget_text_secondary)
            }
            views.setTextColor(R.id.tv_widget_last_checked, footerTextColor)
            views.setTextColor(R.id.tv_widget_action_hint, footerTextColor)

            // Click Body -> Open MainActivity
            val appIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val appPendingIntent = PendingIntent.getActivity(
                context,
                0,
                appIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, appPendingIntent)

            // Click "View ›" Action Button -> Open OTA Details dialog when update available
            val actionIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (status.status == OtaCheckStatus.UPDATE_AVAILABLE) {
                    action = "com.abhinav.otapulse.ACTION_OPEN_OTA_DETAILS"
                    if (!status.updateJson.isNullOrBlank()) {
                        putExtra("ota_update_json", status.updateJson)
                    }
                }
            }
            val actionPendingIntent = PendingIntent.getActivity(
                context,
                if (status.status == OtaCheckStatus.UPDATE_AVAILABLE) 100 else 0,
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.layout_widget_action, actionPendingIntent)

            // Click Refresh button -> Send ACTION_CHECK_NOW broadcast
            val refreshIntent = Intent(context, OtaAppWidgetProvider::class.java).apply {
                action = ACTION_CHECK_NOW
            }
            val refreshPendingIntent = PendingIntent.getBroadcast(
                context,
                1,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_widget_refresh, refreshPendingIntent)

            return views
        }

        fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, OtaAppWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            for (appWidgetId in appWidgetIds) {
                updateAppWidget(context, appWidgetManager, appWidgetId)
            }
        }

        fun isAmoledTheme(context: Context): Boolean {
            val prefs = context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)
            val amoled = prefs.getBoolean("amoled_mode", false)
            if (!amoled) return false

            val nightMode = prefs.getInt("night_mode", androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            return when (nightMode) {
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES -> true
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO -> false
                else -> {
                    val uiMode = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                    uiMode == android.content.res.Configuration.UI_MODE_NIGHT_YES
                }
            }
        }
    }
}
