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

import android.util.Log
import com.abhinav.otapulse.catalog.model.RegionData
import com.abhinav.otapulse.core.common.OtaUtils
import com.abhinav.otapulse.core.common.OtaUtils.resolvedOtaVersion
import com.abhinav.otapulse.core.model.Device
import com.abhinav.otapulse.core.model.OtaHistoryEntry
import com.abhinav.otapulse.core.model.OtaUpdate
import com.abhinav.otapulse.core.model.RegionVariant
import com.abhinav.otapulse.core.model.WatchlistDevice
import com.abhinav.otapulse.core.notifications.DownloadNotificationHelper
import com.abhinav.otapulse.core.preferences.AppSettingsPreferences
import com.abhinav.otapulse.feature.devices.domain.FetchOtaDetailsUseCase
import com.abhinav.otapulse.feature.history.data.OtaHistoryRepository
import com.abhinav.otapulse.feature.otatools.data.ArbLookupService
import com.google.gson.Gson
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * High-performance full-scan OTA engine for watched devices.
 * Always sweeps across all OS generation letters (A, C, F, H, J), all major regional server endpoints
 * (GL, CN, IN, EU), and all request modes (manual, server_auto, client_auto, taste) in parallel
 * to guarantee discovering the most up-to-date firmware release, matching Manual Query Full Scan.
 */
@Singleton
class WatchlistScanner @Inject constructor(
    private val fetchOtaDetailsUseCase: FetchOtaDetailsUseCase,
    private val arbLookupService: ArbLookupService,
    private val otaHistoryRepository: OtaHistoryRepository,
    private val appSettingsPreferences: AppSettingsPreferences,
    private val watchlistRepository: WatchlistRepository,
    private val notificationHelper: DownloadNotificationHelper,
    private val gson: Gson
) {
    private val scanSemaphore = Semaphore(4)

    companion object {
        private const val TAG = "WatchlistScanner"
        val FULL_SCAN_LETTERS = listOf("A", "C", "F", "H", "J")
        val FULL_SCAN_SERVERS = listOf("GL", "CN", "IN", "EU")
        val FULL_SCAN_MODES = listOf("manual", "server_auto", "client_auto", "taste")
    }

    private data class MatrixCandidate(
        val server: String,
        val letter: String,
        val mode: String,
        val ota: OtaUpdate
    )

    /**
     * Executes an exhaustive full scan for a watched device across all branch letters,
     * regional server endpoints, and request modes (identical to Manual Query Full Scan),
     * and selects the latest available firmware build.
     */
    suspend fun scanDevice(
        watched: WatchlistDevice,
        postNotification: Boolean = true,
        forceNotification: Boolean = false
    ): Result<OtaUpdate?> {
        val model = watched.productModel.ifBlank { watched.productName }.trim()
        if (model.isBlank()) {
            return Result.failure(IllegalArgumentException("Empty product model for ${watched.deviceName}"))
        }

        val resolvedNvId = watched.nvId?.takeIf { it.isNotBlank() } ?: RegionData.regions.find {
            it.displayName.equals(watched.region, ignoreCase = true)
        }?.nvid ?: ""

        val region = watched.region.ifBlank {
            OtaUtils.inferRegionFromNvId(resolvedNvId).ifBlank { "GLO" }
        }

        val effectiveProductName = watched.productName.ifBlank { watched.deviceName.ifBlank { model } }

        val dummyDevice = Device(
            name = "Custom|$effectiveProductName",
            ruiVersion = watched.ruiVersion,
            imei = watched.imei.ifBlank { "0" },
            beta = watched.beta,
            imageResId = null,
            firmwareGroups = emptyMap(),
            isFavorite = false,
            isCustom = true
        )

        val appSettings = appSettingsPreferences.getAppSettings()

        // Prioritized regional server endpoints combined with universal endpoints
        val regionalServers = OtaUtils.getServerSearchOrder(region, resolvedNvId)
        val combinedServers = (listOfNotNull(watched.server) + regionalServers + FULL_SCAN_SERVERS).distinct()

        Log.d(TAG, "Starting full scan for $effectiveProductName ($model, $region, NV: $resolvedNvId)")

        // Fan-out to all combinations in parallel
        val candidates: List<MatrixCandidate> = coroutineScope {
            FULL_SCAN_LETTERS.flatMap { letter ->
                val otaVersionStrings = listOfNotNull(
                    OtaUtils.constructOtaString(model, resolvedNvId, letter),
                    if (resolvedNvId.isNotBlank()) OtaUtils.constructOtaString(model, "", letter) else null
                ).filter { it.isNotBlank() }.distinct()

                otaVersionStrings.flatMap { otaVersionString ->
                    combinedServers.flatMap { server ->
                        FULL_SCAN_MODES.map { mode ->
                            async {
                                scanSemaphore.withPermit {
                                    val regionVariant = RegionVariant(
                                        displayName = region,
                                        productModel = model,
                                        productName = effectiveProductName,
                                        firmwareVersion = otaVersionString,
                                        region = server,
                                        nvId = resolvedNvId.ifEmpty { null },
                                        language = watched.language.ifBlank { "en-EN" }
                                    )
                                    try {
                                        fetchOtaDetailsUseCase(
                                            device = dummyDevice,
                                            variant = regionVariant,
                                            reqMode = mode,
                                            gray = watched.gray,
                                            recruitId = watched.recruitId,
                                            supportTaste = watched.beta || mode.equals("taste", ignoreCase = true),
                                            shouldLogHistory = false
                                        ).getOrThrow().let { rawOta ->
                                            val enriched = if (appSettings.arbDetection) {
                                                val arbInfo = arbLookupService.lookupByUrl(rawOta.downloadUrl)
                                                if (arbInfo != null) rawOta.copy(arbStatus = arbInfo.toDisplayString()) else rawOta
                                            } else {
                                                rawOta.copy(arbStatus = "N/A")
                                            }
                                            MatrixCandidate(server, letter, mode, enriched)
                                        }
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        null
                                    }
                                }
                            }
                        }
                    }
                }
            }.mapNotNull { it.await() }
        }

        if (candidates.isEmpty()) {
            Log.d(TAG, "No update found for $effectiveProductName ($model, $region)")
            watchlistRepository.updateCheckResult(
                id = watched.id,
                serverVersion = watched.lastCheckedVersion ?: "",
                notified = false
            )
            return Result.success(null)
        }

        // Chained hop discovery (up to 2 extra hops) in taste mode on the latest build per branch
        // across up to 2 preferred servers to uncover hidden / Early Access builds staged behind
        // an intermediate release (e.g. F.01 -> F.31 -> taste -> Android 17) without triggering HTTP 429.
        val preferredHopServers = combinedServers.take(2)
        val allCandidates = candidates.toMutableList()
        val seenRealOta = allCandidates.mapNotNull { it.ota.realOtaVersion?.takeIf { v -> v.isNotBlank() } }.toMutableSet()
        var frontier = allCandidates
            .filter { !it.ota.realOtaVersion.isNullOrBlank() }
            .groupBy { it.letter.uppercase() }
            .mapNotNull { (_, group) ->
                group.maxWithOrNull(compareBy(OtaUtils.otaUpdateComparator) { it.ota })
            }
            .flatMap { best ->
                val discoveredVer = best.ota.realOtaVersion ?: return@flatMap emptyList()
                preferredHopServers.map { srv -> Triple(best.letter, srv, discoveredVer) }
            }
            .distinctBy { "${it.second}_${it.third}" }

        repeat(2) {
            if (frontier.isEmpty()) return@repeat
            val hopCandidates = coroutineScope {
                frontier.map { (letter, server, discoveredVer) ->
                    async {
                        scanSemaphore.withPermit {
                            val regionVariant = RegionVariant(
                                displayName = region,
                                productModel = model,
                                productName = effectiveProductName,
                                firmwareVersion = discoveredVer,
                                region = server,
                                nvId = resolvedNvId.ifEmpty { null },
                                language = watched.language.ifBlank { "en-EN" }
                            )
                            try {
                                fetchOtaDetailsUseCase(
                                    device = dummyDevice,
                                    variant = regionVariant,
                                    reqMode = "taste",
                                    gray = watched.gray,
                                    recruitId = watched.recruitId,
                                    supportTaste = true,
                                    shouldLogHistory = false
                                ).getOrThrow().let { rawOta ->
                                    val enriched = if (appSettings.arbDetection) {
                                        val arbInfo = arbLookupService.lookupByUrl(rawOta.downloadUrl)
                                        if (arbInfo != null) rawOta.copy(arbStatus = arbInfo.toDisplayString()) else rawOta
                                    } else {
                                        rawOta.copy(arbStatus = "N/A")
                                    }
                                    MatrixCandidate(server, letter, "taste", enriched)
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                }.mapNotNull { it.await() }
            }
            val newlyFound = hopCandidates.filter { c ->
                val rv = c.ota.realOtaVersion
                !rv.isNullOrBlank() && seenRealOta.add(rv)
            }
            allCandidates.addAll(hopCandidates)
            frontier = newlyFound
                .mapNotNull { c -> c.ota.realOtaVersion?.let { Triple(c.letter, c.server, it) } }
                .distinctBy { "${it.second}_${it.third}" }
        }

        // Group by canonical build identity so identical builds across branches/CDNs aren't duplicated.
        val bestResults = allCandidates
            .groupBy { c ->
                (c.ota.realOtaVersion?.takeIf { it.isNotBlank() }
                    ?: c.ota.realVersionName?.substringBefore(" [")?.trim()?.takeIf { it.isNotBlank() }
                    ?: c.ota.versionName?.substringBefore(" [")?.trim()?.takeIf { it.isNotBlank() }
                    ?: c.ota.downloadUrl.substringAfterLast("/")).uppercase()
            }
            .map { (_, results) ->
                val first = results.first()
                val allBranches = results.map { it.letter.uppercase() }.distinct().sorted().joinToString(", ")
                val allModes = results.map { it.mode.uppercase() }.distinct().joinToString(", ")
                val allServers = results.map { it.server.uppercase() }.distinct().joinToString(", ")
                val baseTitle = (first.ota.versionName ?: first.ota.realVersionName ?: first.ota.realOtaVersion ?: "Branch $allBranches").substringBefore(" [").trim()
                val hiddenTag = if (first.ota.isHiddenBuild) " • Hidden" else ""
                val annotatedTitle = "$baseTitle [Branch $allBranches • Mode: $allModes • Server: $allServers$hiddenTag]"
                first.ota.copy(
                    versionName = annotatedTitle,
                    realVersionName = annotatedTitle
                )
            }
            .sortedWith(OtaUtils.otaUpdateComparator.reversed())

        // Pick highest build overall
        val latestOta = bestResults.firstOrNull() ?: candidates.map { it.ota }.maxWithOrNull(OtaUtils.otaUpdateComparator)!!
        val serverOtaVersion = latestOta.resolvedOtaVersion()
        val displayVersion = latestOta.versionName ?: serverOtaVersion

        val otaJson = runCatching { gson.toJson(latestOta) }.getOrNull()

        // Log each discovered distinct build into Search History (exact Manual Query behavior!)
        bestResults.forEach { ota ->
            runCatching {
                otaHistoryRepository.logOtaUpdate(
                    OtaHistoryEntry(
                        timestamp = System.currentTimeMillis(),
                        deviceName = effectiveProductName,
                        region = region,
                        otaUpdate = ota
                    )
                )
            }
        }

        val lastNotified = watched.lastNotifiedVersion
        val isNew = lastNotified == null || (serverOtaVersion != lastNotified && OtaUtils.isServerVersionNewer(serverOtaVersion, lastNotified))
        val willNotify = postNotification && (isNew || forceNotification)

        watchlistRepository.updateCheckResult(
            id = watched.id,
            serverVersion = serverOtaVersion,
            notified = willNotify,
            otaJson = otaJson,
            downloadUrl = latestOta.downloadUrl,
            size = latestOta.size
        )

        if (willNotify) {
            val cleanName = effectiveProductName.removePrefix("Custom|").trim()
            val notifId = 3000 + (Math.abs((cleanName + region).hashCode()) % 50000)
            Log.i(TAG, "Posting watchlist software update notification ($notifId) for $cleanName ($region): $displayVersion")
            notificationHelper.showSoftwareUpdateNotification(
                versionName = displayVersion,
                otaUpdate = latestOta,
                region = region,
                device = dummyDevice.copy(name = cleanName),
                notificationId = notifId
            )
        }

        Log.i(TAG, "Full scan result for $effectiveProductName: $displayVersion ($serverOtaVersion)")
        return Result.success(latestOta)
    }
}
