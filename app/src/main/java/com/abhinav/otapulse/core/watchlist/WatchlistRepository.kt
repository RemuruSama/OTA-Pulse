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

package com.abhinav.otapulse.core.watchlist

import android.content.Context
import android.content.SharedPreferences
import com.abhinav.otapulse.core.model.WatchlistDevice
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WatchlistRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gson: Gson
) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _watchlistFlow = MutableStateFlow<List<WatchlistDevice>>(emptyList())
    val watchlistFlow: Flow<List<WatchlistDevice>> = _watchlistFlow.asStateFlow()

    private val lock = Any()
    private val persistMutex = kotlinx.coroutines.sync.Mutex()
    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val PREFS_NAME = "ota_watchlist_prefs"
        private const val KEY_WATCHLIST_JSON = "watchlist_devices_json"

        fun generateId(deviceName: String, region: String): String {
            return "${deviceName.trim()}_${region.trim()}".lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        }
    }

    @Volatile
    private var hasMutatedBeforeLoad = false

    init {
        coroutineScope.launch {
            loadWatchlist()
        }
    }

    private fun loadWatchlist() {
        val json = prefs.getString(KEY_WATCHLIST_JSON, null)
        val list = if (!json.isNullOrBlank()) {
            try {
                val type = object : TypeToken<List<WatchlistDevice>>() {}.type
                gson.fromJson<List<WatchlistDevice>>(json, type) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
        synchronized(lock) {
            if (!hasMutatedBeforeLoad) {
                _watchlistFlow.value = list
            }
        }
    }

    private fun saveWatchlistLocked(devices: List<WatchlistDevice>) {
        hasMutatedBeforeLoad = true
        _watchlistFlow.value = devices
        coroutineScope.launch {
            persistMutex.withLock {
                try {
                    val latestJson = synchronized(lock) { gson.toJson(_watchlistFlow.value) }
                    prefs.edit().putString(KEY_WATCHLIST_JSON, latestJson).apply()
                } catch (e: Exception) {
                    android.util.Log.e("WatchlistRepository", "Failed to save watchlist to preferences", e)
                }
            }
        }
    }

    fun getWatchlistSync(): List<WatchlistDevice> {
        synchronized(lock) {
            return _watchlistFlow.value
        }
    }

    fun getDeviceById(id: String): WatchlistDevice? {
        synchronized(lock) {
            return _watchlistFlow.value.find { it.id == id }
        }
    }

    fun isWatched(deviceName: String, region: String? = null): Boolean {
        synchronized(lock) {
            val list = _watchlistFlow.value
            return if (region.isNullOrBlank()) {
                list.any { it.deviceName.equals(deviceName, ignoreCase = true) && it.enabled }
            } else {
                val targetId = generateId(deviceName, region)
                list.any { (it.id == targetId || (it.deviceName.equals(deviceName, ignoreCase = true) && it.region.equals(region, ignoreCase = true))) && it.enabled }
            }
        }
    }

    fun isDeviceInWatchlist(deviceName: String, region: String? = null): Boolean {
        synchronized(lock) {
            val list = _watchlistFlow.value
            return if (region.isNullOrBlank()) {
                list.any { it.deviceName.equals(deviceName, ignoreCase = true) }
            } else {
                val targetId = generateId(deviceName, region)
                list.any { it.id == targetId || (it.deviceName.equals(deviceName, ignoreCase = true) && it.region.equals(region, ignoreCase = true)) }
            }
        }
    }

    fun addOrUpdate(device: WatchlistDevice) {
        synchronized(lock) {
            val current = _watchlistFlow.value.toMutableList()
            val existingIndex = current.indexOfFirst { it.id == device.id }
            if (existingIndex >= 0) {
                current[existingIndex] = device
            } else {
                current.add(device)
            }
            saveWatchlistLocked(current)
        }
    }

    fun toggle(device: WatchlistDevice): Boolean {
        synchronized(lock) {
            val current = _watchlistFlow.value.toMutableList()
            val existingIndex = current.indexOfFirst { it.id == device.id }
            val nowWatched = if (existingIndex >= 0) {
                current.removeAt(existingIndex)
                false
            } else {
                current.add(device.copy(enabled = true))
                true
            }
            saveWatchlistLocked(current)
            return nowWatched
        }
    }

    fun remove(id: String) {
        synchronized(lock) {
            val current = _watchlistFlow.value.filterNot { it.id == id }
            saveWatchlistLocked(current)
        }
    }

    fun removeByDeviceName(deviceName: String) {
        synchronized(lock) {
            val current = _watchlistFlow.value.filterNot { it.deviceName.equals(deviceName, ignoreCase = true) }
            saveWatchlistLocked(current)
        }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        synchronized(lock) {
            val current = _watchlistFlow.value.map {
                if (it.id == id) it.copy(
                    enabled = enabled,
                    lastNotifiedVersion = if (enabled) null else it.lastNotifiedVersion
                ) else it
            }
            saveWatchlistLocked(current)
        }
    }

    fun resetNotifiedVersion(id: String) {
        synchronized(lock) {
            val current = _watchlistFlow.value.map {
                if (it.id == id) it.copy(lastNotifiedVersion = null) else it
            }
            saveWatchlistLocked(current)
        }
    }

    fun updateCheckResult(
        id: String,
        serverVersion: String,
        notified: Boolean = false,
        otaJson: String? = null,
        downloadUrl: String? = null,
        size: String? = null
    ) {
        synchronized(lock) {
            val current = _watchlistFlow.value.map {
                if (it.id == id) {
                    it.copy(
                        lastCheckedVersion = serverVersion,
                        lastCheckedTime = System.currentTimeMillis(),
                        lastNotifiedVersion = if (notified) serverVersion else it.lastNotifiedVersion,
                        latestOtaJson = otaJson ?: it.latestOtaJson,
                        latestDownloadUrl = downloadUrl ?: it.latestDownloadUrl,
                        latestSize = size ?: it.latestSize
                    )
                } else it
            }
            saveWatchlistLocked(current)
        }
    }

    fun clearAll() {
        synchronized(lock) {
            saveWatchlistLocked(emptyList())
        }
    }

    fun exportWatchlist(): String {
        synchronized(lock) {
            return gson.toJson(_watchlistFlow.value)
        }
    }

    fun importWatchlist(json: String): Result<Int> {
        return runCatching {
            val type = object : TypeToken<List<WatchlistDevice>>() {}.type
            val imported: List<WatchlistDevice> = gson.fromJson(json, type) ?: emptyList()
            if (imported.isEmpty()) return@runCatching 0

            synchronized(lock) {
                val current = _watchlistFlow.value.toMutableList()
                var count = 0
                imported.forEach { device ->
                    val existingIndex = current.indexOfFirst { it.id == device.id }
                    if (existingIndex >= 0) {
                        current[existingIndex] = device
                    } else {
                        current.add(device)
                    }
                    count++
                }
                saveWatchlistLocked(current)
                count
            }
        }
    }
}
