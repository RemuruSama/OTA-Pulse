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

package com.abhinav.otapulse.core.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.abhinav.otapulse.core.preferences.AppSettings
import com.abhinav.otapulse.core.preferences.AppSettingsPreferences
import java.util.concurrent.TimeUnit

/**
 * Canonical scheduler for periodic background software update checks.
 * Enforces single-source-of-truth WorkManager constraints, minimum 15-minute interval bounds,
 * backoff policies, and consistent hour + minute calculation.
 */
object SoftwareUpdateScheduler {

    fun enqueuePeriodicCheck(
        context: Context,
        appSettings: AppSettings? = null,
        replaceExisting: Boolean = false
    ) {
        val settings = appSettings ?: AppSettingsPreferences(context).getAppSettings()
        val workManager = WorkManager.getInstance(context)

        if (!settings.autoSoftwareUpdateCheck) {
            workManager.cancelUniqueWork(SoftwareUpdateCheckWorker.WORK_NAME)
            return
        }

        val totalMinutes = maxOf(15L, settings.checkIntervalHours * 60L + settings.checkIntervalMinutes)

        val networkType = if (settings.wifiOnlyDownloads) NetworkType.UNMETERED else NetworkType.CONNECTED
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<SoftwareUpdateCheckWorker>(
            totalMinutes, TimeUnit.MINUTES
        ).setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                10000L,
                TimeUnit.MILLISECONDS
            )
            .build()

        workManager.enqueueUniquePeriodicWork(
            SoftwareUpdateCheckWorker.WORK_NAME,
            if (replaceExisting) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(SoftwareUpdateCheckWorker.WORK_NAME)
    }
}

