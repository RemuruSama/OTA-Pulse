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

package com.abhinav.otapulse.feature.quicktile

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.abhinav.otapulse.R
import com.abhinav.otapulse.app.MainActivity
import com.abhinav.otapulse.core.preferences.OtaCheckStatus
import com.abhinav.otapulse.core.preferences.OtaStatusStore
import com.abhinav.otapulse.core.worker.SoftwareUpdateCheckWorker

class OtaQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val status = OtaStatusStore.getStatus(this)

        if (status.status == OtaCheckStatus.UPDATE_AVAILABLE) {
            launchMainActivity()
        } else {
            // Set status to checking immediately
            OtaStatusStore.saveChecking(this)
            updateTileState()
            OtaStatusStore.notifyStatusChanged(this)

            // Trigger background check
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<SoftwareUpdateCheckWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(SoftwareUpdateCheckWorker.KEY_IS_MANUAL to true))
                .build()

            WorkManager.getInstance(this).enqueueUniqueWork(
                SoftwareUpdateCheckWorker.MANUAL_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                workRequest
            )
        }
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val status = OtaStatusStore.getStatus(this)

        tile.label = getString(R.string.quick_tile_label)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_quick_tile)

        when (status.status) {
            OtaCheckStatus.CHECKING -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.quick_tile_subtitle_checking)
                }
            }
            OtaCheckStatus.UPDATE_AVAILABLE -> {
                tile.state = Tile.STATE_ACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.quick_tile_subtitle_update_available)
                }
            }
            OtaCheckStatus.UP_TO_DATE -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.quick_tile_subtitle_up_to_date)
                }
            }
            OtaCheckStatus.IDLE,
            OtaCheckStatus.ERROR -> {
                tile.state = Tile.STATE_INACTIVE
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = getString(R.string.quick_tile_subtitle_tap_to_check)
                }
            }
        }

        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    private fun launchMainActivity() {
        val status = OtaStatusStore.getStatus(this)
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (status.status == OtaCheckStatus.UPDATE_AVAILABLE) {
                action = "com.abhinav.otapulse.ACTION_OPEN_OTA_DETAILS"
                if (!status.updateJson.isNullOrBlank()) {
                    putExtra("ota_update_json", status.updateJson)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                101,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            startActivityAndCollapse(intent)
        }
    }
}

