package com.abhinav.otapulse.feature.otatools.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abhinav.otapulse.feature.downloads.domain.DownloadRepository
import com.abhinav.otapulse.core.model.Device
import com.abhinav.otapulse.core.model.OtaUpdate
import com.abhinav.otapulse.core.model.RegionVariant
import com.abhinav.otapulse.catalog.model.RegionData
import com.abhinav.otapulse.feature.otatools.data.ArbLookupService
import com.abhinav.otapulse.feature.devices.domain.FetchOtaDetailsUseCase
import com.abhinav.otapulse.ota.payload.PartitionInfo
import com.abhinav.otapulse.core.network.OtaResolver
import com.abhinav.otapulse.core.model.OtaHistoryEntry
import com.abhinav.otapulse.feature.history.data.OtaHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OtaToolsUiState(
    val isLoading: Boolean = false,
    val isCheckingArb: Boolean = false,
    val checkingArbSource: String? = null,
    val result: Result<OtaUpdate>? = null,
    val multiResults: List<OtaUpdate>? = null,
    val deviceName: String = "",
    val regionName: String = "",
    val showOtaDetailsDialog: OtaUpdate? = null,
    val isFetchingPartitions: Boolean = false,
    val fetchingSource: String? = null,
    val isStartingExtraction: Boolean = false,
    val activeExtractionWorkId: java.util.UUID? = null,
    val activeExtractionNames: List<String> = emptyList(),
    val showPartitionSelectDialog: ManualQuerySelectDialogData? = null,
    val resolverResult: ResolvedLinkUiState? = null,
    val arbCheckResult: ArbCheckUiState? = null,
    val arbCheckNotFound: ArbNotFoundUiState? = null,
    val userMessage: String? = null
)

data class ManualQuerySelectDialogData(
    val source: String,
    val versionName: String,
    val sourceLabel: String,
    val partitions: List<PartitionInfo>
)

data class ResolvedLinkUiState(
    val originalUrl: String,
    val resolvedUrl: String,
    val fileName: String?
)

data class ArbCheckUiState(
    val source: String,
    val sourceLabel: String,
    val displayName: String,
    val arbInfo: ArbLookupService.ArbInfo
)

data class ArbNotFoundUiState(
    val source: String,
    val sourceLabel: String,
    val displayName: String,
    val isLocal: Boolean,
    val reason: String
)

@HiltViewModel
class OtaToolsViewModel @Inject constructor(
    private val fetchOtaDetailsUseCase: FetchOtaDetailsUseCase,
    private val downloadRepository: DownloadRepository,
    private val arbLookupService: ArbLookupService,
    private val otaExtractor: com.abhinav.otapulse.ota.engine.OtaExtractor,
    private val otaHistoryRepository: OtaHistoryRepository,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val appSettingsPreferences: com.abhinav.otapulse.core.preferences.AppSettingsPreferences
) : ViewModel() {

    private val workManager = androidx.work.WorkManager.getInstance(context)

    private val _uiState = MutableStateFlow(OtaToolsUiState())
    val uiState: StateFlow<OtaToolsUiState> = _uiState.asStateFlow()

    fun sendRequest(
        model: String,
        displayDeviceName: String? = null,
        otaVersion: String,
        ruiVersion: Int,
        region: String,
        server: String,
        regionsArray: Array<String>,
        // Advanced Options
        imei: String = "0",
        beta: Boolean = false,
        nvId: String? = null,
        language: String? = "en-EN",
        reqMode: String? = "manual",
        gray: Int = 0,
        recruitId: String? = null,
        autoShowDialog: Boolean = true
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, result = null) }

            val dummyDevice = Device(
                name = "Custom|" + (displayDeviceName?.takeIf { it.isNotBlank() } ?: model),
                ruiVersion = ruiVersion,
                imei = imei,
                beta = beta,
                imageResId = null,
                firmwareGroups = emptyMap(),
                isFavorite = false,
                isCustom = true
            )

            // CRITICAL: Decouple 'Region Variant' (NVID) from 'Target Server'
            // Resolve NV ID from RegionData if user didn't provide one
            val resolvedNvId = nvId ?: RegionData.regions.find {
                it.displayName.equals(region, ignoreCase = true)
            }?.nvid ?: ""

            val fullFirmwareVersion = buildFirmwareVersionString(model, resolvedNvId, otaVersion)

            val effectiveProductName = displayDeviceName?.takeIf { it.isNotBlank() } ?: model
            val regionVariant = RegionVariant(
                displayName = region,
                productModel = model,
                productName = effectiveProductName,
                firmwareVersion = fullFirmwareVersion,
                region = server, // Use the manually selected server
                nvId = resolvedNvId.ifEmpty { null },
                language = language,
                recruitId = recruitId?.trim()?.ifBlank { null }
            )

            val result = fetchOtaDetailsUseCase(
                device = dummyDevice,
                variant = regionVariant,
                reqMode = reqMode,
                gray = gray,
                recruitId = recruitId?.trim()?.ifBlank { null },
                supportTaste = beta || reqMode.equals("taste", ignoreCase = true),
                shouldLogHistory = false
            )

            // Enrich with verified ARB data from community database
            val isArbDetectionEnabled = appSettingsPreferences.getAppSettings().arbDetection

            val enrichedResult = result.map { ota ->
                if (isArbDetectionEnabled) {
                    val arbInfo = arbLookupService.lookupByUrl(ota.downloadUrl)
                    if (arbInfo != null) {
                        ota.copy(arbStatus = arbInfo.toDisplayString())
                    } else ota
                } else {
                    ota.copy(arbStatus = "N/A")
                }
            }

            enrichedResult.getOrNull()?.let { enrichedOta ->
                otaHistoryRepository.logOtaUpdate(
                    OtaHistoryEntry(
                        timestamp = System.currentTimeMillis(),
                        deviceName = effectiveProductName,
                        region = "${regionVariant.displayName} (Server: $server)",
                        otaUpdate = enrichedOta
                    )
                )
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    result = enrichedResult,
                    deviceName = dummyDevice.name,
                    regionName = "${regionVariant.displayName} (Server: $server)",
                    showOtaDetailsDialog = if (autoShowDialog) enrichedResult.getOrNull() else null
                )
            }
        }
    }

    fun sendRequestAcrossServers(
        model: String,
        otaVersion: String,
        ruiVersion: Int,
        region: String,
        servers: List<String>,
        regionsArray: Array<String>,
        imei: String = "0",
        beta: Boolean = false,
        nvId: String? = null,
        language: String? = "en-EN",
        reqMode: String? = "manual",
        gray: Int = 0,
        recruitId: String? = null,
        autoShowDialog: Boolean = true,
        displayDeviceName: String? = null
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, result = null, userMessage = null) }

            val resolvedNvId = nvId ?: RegionData.regions.find {
                it.displayName.equals(region, ignoreCase = true)
            }?.nvid ?: ""

            val fullFirmwareVersion = buildFirmwareVersionString(model, resolvedNvId, otaVersion)
            val effectiveProductName = displayDeviceName?.takeIf { it.isNotBlank() } ?: model

            val dummyDevice = Device(
                name = "Custom|" + effectiveProductName,
                ruiVersion = ruiVersion,
                imei = imei,
                beta = beta,
                imageResId = null,
                firmwareGroups = emptyMap(),
                isFavorite = false,
                isCustom = true
            )

            val isArbDetectionEnabled = appSettingsPreferences.getAppSettings().arbDetection

            // ── Fan-out to ALL servers in parallel, then pick the latest version ──
            // This guarantees that a stale server can never hide a newer build
            // that is already live on another server.
            data class ServerResult(val server: String, val ota: OtaUpdate)

            val successfulResults: List<ServerResult> = coroutineScope {
                servers.map { server ->
                    async {
                        val regionVariant = RegionVariant(
                            displayName = region,
                            productModel = model,
                            productName = effectiveProductName,
                            firmwareVersion = fullFirmwareVersion,
                            region = server,
                            nvId = resolvedNvId.ifEmpty { null },
                            language = language,
                            recruitId = recruitId?.trim()?.ifBlank { null }
                        )
                        runCatching {
                            fetchOtaDetailsUseCase(
                                device = dummyDevice,
                                variant = regionVariant,
                                reqMode = reqMode,
                                gray = gray,
                                recruitId = recruitId?.trim()?.ifBlank { null },
                                supportTaste = beta || reqMode.equals("taste", ignoreCase = true),
                                shouldLogHistory = false
                            )
                                .getOrThrow()
                                .let { ota ->
                                    val enriched = if (isArbDetectionEnabled) {
                                        val arbInfo = arbLookupService.lookupByUrl(ota.downloadUrl)
                                        if (arbInfo != null) ota.copy(arbStatus = arbInfo.toDisplayString()) else ota
                                    } else {
                                        ota.copy(arbStatus = "N/A")
                                    }
                                    ServerResult(server, enriched)
                                }
                        }.getOrNull()
                    }
                }.mapNotNull { it.await() }
            }

            if (successfulResults.isEmpty()) {
                // All servers failed — surface the last error for UX feedback
                val lastError = runCatching {
                    val regionVariant = RegionVariant(
                        displayName = region,
                        productModel = model,
                        productName = model,
                        firmwareVersion = fullFirmwareVersion,
                        region = servers.last(),
                        nvId = resolvedNvId.ifEmpty { null },
                        language = language,
                        recruitId = recruitId?.trim()?.ifBlank { null }
                    )
                    fetchOtaDetailsUseCase(
                        device = dummyDevice,
                        variant = regionVariant,
                        reqMode = reqMode,
                        gray = gray,
                        recruitId = recruitId?.trim()?.ifBlank { null },
                        supportTaste = beta || reqMode.equals("taste", ignoreCase = true),
                        shouldLogHistory = false
                    )
                }.getOrElse { Result.failure<OtaUpdate>(it) }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        result = lastError,
                        deviceName = dummyDevice.name,
                        regionName = "$region (Searched: ${servers.joinToString(", ")})"
                    )
                }
                return@launch
            }

            // Pick the result with the highest OTA version string.
            // realOtaVersion encodes a build timestamp in its trailing segment
            // (e.g. CPH2487_11.H.54_3540_202602261724), so lexicographic max
            // naturally selects the most recent build.
            val best = successfulResults.maxWith(compareBy { it.ota.resolvedOtaVersion() })

            otaHistoryRepository.logOtaUpdate(
                OtaHistoryEntry(
                    timestamp = System.currentTimeMillis(),
                    deviceName = effectiveProductName,
                    region = "$region (Server: ${best.server})",
                    otaUpdate = best.ota
                )
            )

            _uiState.update {
                it.copy(
                    isLoading = false,
                    result = Result.success(best.ota),
                    deviceName = dummyDevice.name,
                    regionName = "$region (Server: ${best.server})",
                    showOtaDetailsDialog = if (autoShowDialog) best.ota else null
                )
            }
        }
    }

    fun sendRequestAcrossVersionsAndServers(
        model: String,
        displayDeviceName: String? = null,
        baseOtaVersion: String, // E.g., RMX3840_11 or whatever base is before the letter
        ruiVersion: Int,
        region: String,
        servers: List<String>,
        letters: List<String>, // E.g. listOf("A", "C", "F", "H", "J")
        reqModes: List<String> = listOf("manual", "server_auto", "client_auto", "taste"),
        imei: String = "0",
        beta: Boolean = false,
        nvId: String? = null,
        language: String? = "en-EN",
        reqMode: String? = "manual",
        gray: Int = 0,
        recruitId: String? = null,
        autoShowDialog: Boolean = true
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, result = null, multiResults = null, userMessage = null) }

            val effectiveProductName = displayDeviceName?.takeIf { it.isNotBlank() } ?: model
            val dummyDevice = Device(
                name = "Custom|" + effectiveProductName,
                ruiVersion = ruiVersion,
                imei = imei,
                beta = beta,
                imageResId = null,
                firmwareGroups = emptyMap(),
                isFavorite = false,
                isCustom = true
            )

            val isArbDetectionEnabled = appSettingsPreferences.getAppSettings().arbDetection

            // Resolve NV ID from RegionData if user didn't provide one
            val resolvedNvId = nvId ?: RegionData.regions.find {
                it.displayName.equals(region, ignoreCase = true)
            }?.nvid ?: ""

            // Ensure regional model suffix is tried when user supplies a bare model (e.g. "RMX5051" + IN/NV1B -> "RMX5051IN").
            val regionSuffix = when {
                region.equals("IN", ignoreCase = true) || resolvedNvId.equals("NV1B", ignoreCase = true) || resolvedNvId == "00011011" -> "IN"
                region.equals("EU", ignoreCase = true) || region.equals("EEA", ignoreCase = true) || resolvedNvId.equals("NV44", ignoreCase = true) || resolvedNvId == "01000100" -> "EEA"
                region.equals("CN", ignoreCase = true) -> ""
                else -> ""
            }
            val effectiveModel = if (
                regionSuffix.isNotEmpty() &&
                !model.endsWith(regionSuffix, ignoreCase = true) &&
                !model.endsWith("EU", ignoreCase = true) &&
                !model.endsWith("EEA", ignoreCase = true) &&
                !model.endsWith("IN", ignoreCase = true)
            ) {
                model + regionSuffix
            } else {
                model
            }

            data class ServerResult(val server: String, val letter: String, val mode: String, val ota: OtaUpdate)
            val scanSemaphore = kotlinx.coroutines.sync.Semaphore(4)

            val successfulResults: List<ServerResult> = coroutineScope {
                letters.flatMap { letter ->
                    val otaVersion = buildFirmwareVersionString(model, resolvedNvId, letter)
                    
                    servers.flatMap { server ->
                        reqModes.map { mode ->
                            async {
                                scanSemaphore.acquire()
                                try {
                                    kotlinx.coroutines.delay(100L)
                                    val regionVariant = RegionVariant(
                                        displayName = region,
                                        productModel = effectiveModel,
                                        productName = effectiveModel,
                                        firmwareVersion = otaVersion,
                                        region = server,
                                        nvId = resolvedNvId.ifEmpty { null },
                                        language = language,
                                        recruitId = recruitId?.trim()?.ifBlank { null }
                                    )
                                    runCatching {
                                        fetchOtaDetailsUseCase(
                                            device = dummyDevice,
                                            variant = regionVariant,
                                            reqMode = mode,
                                            gray = gray,
                                            recruitId = recruitId?.trim()?.ifBlank { null },
                                            supportTaste = beta || mode.equals("taste", ignoreCase = true),
                                            shouldLogHistory = false
                                        )
                                            .getOrThrow()
                                            .let { ota ->
                                                val enriched = if (isArbDetectionEnabled) {
                                                    val arbInfo = arbLookupService.lookupByUrl(ota.downloadUrl)
                                                    if (arbInfo != null) ota.copy(arbStatus = arbInfo.toDisplayString()) else ota
                                                } else {
                                                    ota.copy(arbStatus = "N/A")
                                                }
                                                ServerResult(server, letter, mode, enriched)
                                            }
                                    }.getOrNull()
                                } finally {
                                    scanSemaphore.release()
                                }
                            }
                        }
                    }
                }.mapNotNull { it.await() }
            }

            if (successfulResults.isEmpty()) {
                // All failed
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        result = Result.failure(Exception("No update found across any branch letter, server, or request mode.")),
                        multiResults = emptyList(),
                        deviceName = dummyDevice.name,
                        regionName = "$region (Searched: ${servers.size} servers × ${letters.size} branches × ${reqModes.size} modes)"
                    )
                }
                return@launch
            }

            fun buildBestResults(results: List<ServerResult>): List<OtaUpdate> =
                results
                    .groupBy { sr ->
                        (sr.ota.realOtaVersion?.takeIf { it.isNotBlank() }
                            ?: sr.ota.realVersionName?.substringBefore(" [")?.trim()?.takeIf { it.isNotBlank() }
                            ?: sr.ota.versionName?.substringBefore(" [")?.trim()?.takeIf { it.isNotBlank() }
                            ?: sr.ota.downloadUrl.substringAfterLast("/")).uppercase()
                    }
                    .map { (_, grouped) ->
                        val first = grouped.first()
                        val allBranches = grouped.map { it.letter.uppercase() }.distinct().sorted().joinToString(", ")
                        val allModes = grouped.map { it.mode.uppercase() }.distinct().joinToString(", ")
                        val allServers = grouped.map { it.server.uppercase() }.distinct().joinToString(", ")
                        val baseTitle = (first.ota.versionName ?: first.ota.realVersionName ?: first.ota.realOtaVersion ?: "Branch $allBranches").substringBefore(" [").trim()
                        val hiddenTag = if (first.ota.isHiddenBuild) " • Hidden" else ""
                        val annotatedTitle = "$baseTitle [Branch $allBranches • Mode: $allModes • Server: $allServers$hiddenTag]"
                        first.ota.copy(
                            versionName = annotatedTitle,
                            realVersionName = annotatedTitle
                        )
                    }
                    .sortedByDescending { it.resolvedOtaVersion() }

            // Show Hop 1 results immediately while chained Early Access / Hidden hop checks run
            val allResults = successfulResults.toMutableList()
            val hop1Best = buildBestResults(allResults)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    result = hop1Best.maxWithOrNull(compareBy { ota -> ota.resolvedOtaVersion() })?.let { best -> Result.success(best) },
                    multiResults = hop1Best,
                    deviceName = dummyDevice.name,
                    regionName = "$region (Scanning Early Access / Hidden builds…)",
                    showOtaDetailsDialog = null
                )
            }

            // Streamlined chained hop discovery (up to 2 extra hops):
            // Only probe the newest discovered build per branch using taste mode across up to 2 servers
            // (cuts Hop 2 from ~48 requests down to ~4-6 while still catching RMX5051 F.31 -> Android 17).
            val seenRealOta = allResults.mapNotNull { it.ota.realOtaVersion?.takeIf { v -> v.isNotBlank() } }.toMutableSet()
            val preferredServerOrder = listOf("IN", "GL", "EU", "CN")
            var frontier = allResults
                .filter { !it.ota.realOtaVersion.isNullOrBlank() }
                .groupBy { it.letter }
                .mapNotNull { (_, branchResults) ->
                    val latestVer = branchResults.maxByOrNull { it.ota.resolvedOtaVersion() }?.ota?.realOtaVersion ?: return@mapNotNull null
                    val targetServers = branchResults.map { it.server }.distinct()
                        .sortedBy { preferredServerOrder.indexOf(it).let { idx -> if (idx == -1) 99 else idx } }
                        .take(2)
                    targetServers.map { srv -> Triple(branchResults.first().letter, srv, latestVer) }
                }
                .flatten()
                .distinctBy { "${it.second}_${it.third}" }

            val loggedKeys = mutableSetOf<String>()
            hop1Best.forEach { ota ->
                loggedKeys.add(ota.resolvedOtaVersion())
                otaHistoryRepository.logOtaUpdate(
                    OtaHistoryEntry(
                        timestamp = System.currentTimeMillis(),
                        deviceName = effectiveProductName,
                        region = region,
                        otaUpdate = ota
                    )
                )
            }

            repeat(2) { hop ->
                if (frontier.isEmpty()) return@repeat
                android.util.Log.d("RequestDebug", "FullScan Hop ${hop + 2} frontier (${frontier.size}): $frontier")
                val hopResults = coroutineScope {
                    frontier.map { (letter, server, discoveredVer) ->
                        async {
                            scanSemaphore.acquire()
                            try {
                                kotlinx.coroutines.delay(100L)
                                val regionVariant = RegionVariant(
                                    displayName = region,
                                    productModel = effectiveModel,
                                    productName = effectiveModel,
                                    firmwareVersion = discoveredVer,
                                    region = server,
                                    nvId = resolvedNvId.ifEmpty { null },
                                    language = language,
                                    recruitId = recruitId?.trim()?.ifBlank { null }
                                )
                                runCatching {
                                    fetchOtaDetailsUseCase(
                                        device = dummyDevice,
                                        variant = regionVariant,
                                        reqMode = "taste",
                                        gray = gray,
                                        recruitId = recruitId?.trim()?.ifBlank { null },
                                        supportTaste = true,
                                        shouldLogHistory = false
                                    ).getOrThrow().let { ota ->
                                        val enriched = if (isArbDetectionEnabled) {
                                            val arbInfo = arbLookupService.lookupByUrl(ota.downloadUrl)
                                            if (arbInfo != null) ota.copy(arbStatus = arbInfo.toDisplayString()) else ota
                                        } else {
                                            ota.copy(arbStatus = "N/A")
                                        }
                                        ServerResult(server, letter, "taste", enriched)
                                    }
                                }.getOrNull()
                            } finally {
                                scanSemaphore.release()
                            }
                        }
                    }.mapNotNull { it.await() }
                }
                val newlyFound = hopResults.filter { sr ->
                    val rv = sr.ota.realOtaVersion
                    !rv.isNullOrBlank() && seenRealOta.add(rv)
                }
                android.util.Log.d("RequestDebug", "FullScan Hop ${hop + 2} found ${hopResults.size} total, ${newlyFound.size} NEW: ${newlyFound.map { it.ota.realVersionName }}")
                allResults.addAll(hopResults)
                if (newlyFound.isNotEmpty()) {
                    val updatedBest = buildBestResults(allResults)
                    updatedBest.forEach { ota ->
                        if (loggedKeys.add(ota.resolvedOtaVersion())) {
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
                    _uiState.update {
                        it.copy(
                            result = updatedBest.maxWithOrNull(compareBy { o -> o.resolvedOtaVersion() })?.let { best -> Result.success(best) },
                            multiResults = updatedBest
                        )
                    }
                }
                frontier = newlyFound
                    .mapNotNull { sr -> sr.ota.realOtaVersion?.let { Triple(sr.letter, sr.server, it) } }
                    .distinctBy { "${it.second}_${it.third}" }
            }

            val finalBest = buildBestResults(allResults)
            val bestOverall = finalBest.maxWithOrNull(compareBy { it.resolvedOtaVersion() })

            _uiState.update {
                it.copy(
                    isLoading = false,
                    result = bestOverall?.let { best -> Result.success(best) },
                    multiResults = finalBest,
                    deviceName = dummyDevice.name,
                    regionName = "$region (Full Matrix: ${reqModes.size} modes × ${servers.size} servers × ${letters.size} branches)",
                    showOtaDetailsDialog = null
                )
            }
        }
    }

    /**
     * Returns the canonical OTA version string used for comparing builds across servers.
     * Prefers [OtaUpdate.realOtaVersion] and falls back to [OtaUpdate.componentVersion].
     */
    private fun OtaUpdate.resolvedOtaVersion(): String =
        realOtaVersion
            ?: componentVersion.substringBefore(".")
                .let { base -> if (base.count { it == '_' } >= 3) base else componentVersion }

    fun fetchExtractablePartitions(ota: OtaUpdate) {
        fetchExtractablePartitions(
            source = ota.url,
            versionName = ota.versionName ?: "Custom",
            sourceLabel = "Manual query result"
        )
    }

    fun fetchExtractablePartitions(source: String, versionName: String, sourceLabel: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingPartitions = true, fetchingSource = source) }
            try {
                val session = otaExtractor.open(source)
                val partitions = otaExtractor.listPartitions(session)
                _uiState.update {
                    it.copy(
                        isFetchingPartitions = false,
                        fetchingSource = null,
                        showPartitionSelectDialog = ManualQuerySelectDialogData(
                            source = source,
                            versionName = versionName,
                            sourceLabel = sourceLabel,
                            partitions = partitions
                        )
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("OtaToolsViewModel", "Error fetching partitions", e)
                val errorMessage = when (e) {
                    is java.lang.IllegalArgumentException -> e.message ?: "Invalid OTA package structure."
                    else -> e.message ?: "Unknown error"
                }
                _uiState.update {
                    it.copy(
                        isFetchingPartitions = false,
                        fetchingSource = null,
                        userMessage = "Could not parse partitions: $errorMessage"
                    )
                }
            }
        }
    }

    fun resolveLink(inputUrl: String) {
        viewModelScope.launch {
            val trimmedUrl = inputUrl.trim()
            if (trimmedUrl.isBlank()) {
                _uiState.update { it.copy(userMessage = "Paste a link first.") }
                return@launch
            }

            _uiState.update { it.copy(isLoading = true) }

            runCatching { OtaResolver.resolveUrl(trimmedUrl) }
                .onSuccess { resolved ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            resolverResult = ResolvedLinkUiState(
                                originalUrl = trimmedUrl,
                                resolvedUrl = resolved.url,
                                fileName = resolved.contentDispositionFileName
                            )
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            userMessage = "Could not resolve link: ${error.message}"
                        )
                    }
                }
        }
    }

    fun checkArb(source: String, sourceLabel: String, displayName: String) {
        viewModelScope.launch {
            val trimmedSource = source.trim()
            if (trimmedSource.isBlank()) {
                _uiState.update { it.copy(userMessage = "Paste a link or choose a ZIP first.") }
                return@launch
            }

            _uiState.update {
                it.copy(
                    isCheckingArb = true,
                    checkingArbSource = source,
                    arbCheckResult = null,
                    arbCheckNotFound = null
                )
            }

            val isLocal = !trimmedSource.startsWith("http", ignoreCase = true)

            runCatching { arbLookupService.lookup(trimmedSource) }
                .onSuccess { arbInfo ->
                    if (arbInfo != null) {
                        _uiState.update {
                            it.copy(
                                isCheckingArb = false,
                                checkingArbSource = null,
                                arbCheckResult = ArbCheckUiState(
                                    source = trimmedSource,
                                    sourceLabel = sourceLabel,
                                    displayName = displayName,
                                    arbInfo = arbInfo
                                ),
                                arbCheckNotFound = null
                            )
                        }
                    } else {
                        val message = if (isLocal) {
                            "No anti-rollback (ARB) metadata was detected in this local ZIP. The package may be an incremental update, does not contain xbl_config.img, or belongs to a non-Qualcomm chipset."
                        } else {
                            "No anti-rollback (ARB) metadata was detected for this URL. The package may be for a non-Qualcomm (e.g. MediaTek) device, an incremental update without xbl_config, or the server blocked byte-range requests."
                        }
                        val toastMsg = if (isLocal) {
                            "No ARB status found in local ZIP"
                        } else {
                            "No ARB status found for this URL"
                        }
                        _uiState.update {
                            it.copy(
                                isCheckingArb = false,
                                checkingArbSource = null,
                                arbCheckResult = null,
                                arbCheckNotFound = ArbNotFoundUiState(
                                    source = trimmedSource,
                                    sourceLabel = sourceLabel,
                                    displayName = displayName,
                                    isLocal = isLocal,
                                    reason = message
                                ),
                                userMessage = toastMsg
                            )
                        }
                    }
                }
                .onFailure { error ->
                    val failureReason = error.message ?: "Failed to inspect package."
                    val message = if (isLocal) {
                        "Failed to inspect local ZIP for ARB status: $failureReason"
                    } else {
                        "Failed to inspect URL for ARB status: $failureReason"
                    }
                    _uiState.update {
                        it.copy(
                            isCheckingArb = false,
                            checkingArbSource = null,
                            arbCheckResult = null,
                            arbCheckNotFound = ArbNotFoundUiState(
                                source = trimmedSource,
                                sourceLabel = sourceLabel,
                                displayName = displayName,
                                isLocal = isLocal,
                                reason = message
                            ),
                            userMessage = "Could not check ARB: ${error.message ?: "Unknown error"}"
                        )
                    }
                }
        }
    }

    fun clearResolverResult() {
        _uiState.update { it.copy(resolverResult = null) }
    }

    fun clearArbCheckResult() {
        _uiState.update { it.copy(arbCheckResult = null, arbCheckNotFound = null) }
    }

    fun extractPartitions(source: String, versionName: String, partitionNames: List<String>, regionName: String? = null): java.util.UUID {
        val data = androidx.work.workDataOf(
            com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_SOURCE to source,
            com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_URL to source,
            com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_VERSION_NAME to versionName,
            com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_PARTITION_NAMES to partitionNames.toTypedArray(),
            com.abhinav.otapulse.arb.worker.PartitionExtractorWorker.KEY_REGION_NAME to regionName
        )

        val tagNames = partitionNames.joinToString("_")
        val request = androidx.work.OneTimeWorkRequestBuilder<com.abhinav.otapulse.arb.worker.PartitionExtractorWorker>()
            .setInputData(data)
            .addTag("extraction_$tagNames")
            .build()

        workManager.enqueue(request)
        _uiState.update { it.copy(
            isStartingExtraction = true,
            activeExtractionWorkId = request.id,
            activeExtractionNames = partitionNames
        ) }
        return request.id
    }

    fun clearPartitionSelectDialog() {
        _uiState.update { it.copy(showPartitionSelectDialog = null) }
    }

    fun clearUserMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }

    fun clearStartingExtraction() {
        _uiState.update { it.copy(isStartingExtraction = false) }
    }

    fun clearActiveExtraction() {
        _uiState.update { it.copy(isStartingExtraction = false, activeExtractionWorkId = null, activeExtractionNames = emptyList()) }
    }

    fun cancelPartitionExtraction(workId: java.util.UUID, partitionName: String) {
        workManager.cancelWorkById(workId)
        _uiState.update { it.copy(isStartingExtraction = false, activeExtractionWorkId = null, activeExtractionNames = emptyList()) }
    }

    fun showOtaDetails(ota: OtaUpdate) {
        _uiState.update { it.copy(showOtaDetailsDialog = ota) }
    }

    fun clearOtaDetailsDialog() {
        _uiState.update { it.copy(showOtaDetailsDialog = null) }
    }

    fun startDownload(otaUpdate: OtaUpdate, deviceName: String, regionName: String, isFromHomeUpdate: Boolean = false) {
        viewModelScope.launch {
            downloadRepository.enqueueDownload(otaUpdate, deviceName, regionName, isFromHomeUpdate)
        }
    }

    private fun buildFirmwareVersionString(modelInput: String, nvIdInput: String?, versionOrLetter: String): String {
        if (versionOrLetter.contains("_11.") || versionOrLetter.count { it == '_' } >= 3) {
            return versionOrLetter
        }

        val suffixesToStrip = listOf("EEA", "IN", "RU", "TR", "CN", "EU", "TW", "MEA", "SA", "SG", "TH", "LATAM", "BR", "MY", "ID", "KZ", "OCA", "VN", "GLO", "PH", "LK").distinct()
        var baseModel = modelInput.substringBefore("_11").substringBefore(".")
        for (suffix in suffixesToStrip) {
            if (baseModel.endsWith(suffix, ignoreCase = true)) {
                baseModel = baseModel.dropLast(suffix.length)
                break
            }
        }
        val cleanBase = baseModel.replace(Regex("NV[0-9A-Z]{2}$", RegexOption.IGNORE_CASE), "")

        val nvSuffix = if (nvIdInput != null && nvIdInput.trim().startsWith("NV", ignoreCase = true) && nvIdInput.trim().length == 4) {
            nvIdInput.trim().uppercase()
        } else {
            ""
        }

        val letter = if (versionOrLetter.length == 1 && versionOrLetter[0].isLetter()) {
            versionOrLetter.uppercase()
        } else {
            versionOrLetter.takeIf { it.isNotBlank() } ?: "A"
        }

        return "${cleanBase}${nvSuffix}_11.${letter}.01_0001_100001010000"
    }
}

