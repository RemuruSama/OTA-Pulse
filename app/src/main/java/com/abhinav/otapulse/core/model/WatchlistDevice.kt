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

package com.abhinav.otapulse.core.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Represents a device pinned to the background OTA Watchlist.
 * SoftwareUpdateCheckWorker periodically checks for updates for these devices
 * on the configured schedule using an exhaustive full scan matrix across branch
 * letters, regional servers, and request modes.
 */
@Parcelize
data class WatchlistDevice(
    val id: String, // Unique key, e.g. "${deviceName}_${region}"
    val deviceName: String,
    val productModel: String,
    val productName: String,
    val region: String,
    val firmwareVersion: String = "",
    val nvId: String? = null,
    val ruiVersion: Int = 7,
    val currentLetter: String? = "A",
    val server: String? = "GL",
    val imei: String = "0",
    val beta: Boolean = false,
    val language: String = "en-EN",
    val reqMode: String = "manual",
    val gray: Int = 0,
    val recruitId: String? = null,
    val lastCheckedTime: Long = 0L,
    val lastCheckedVersion: String? = null,
    val lastNotifiedVersion: String? = null,
    val latestOtaJson: String? = null,
    val latestDownloadUrl: String? = null,
    val latestSize: String? = null,
    val isCustom: Boolean = false,
    val enabled: Boolean = true
) : Parcelable
