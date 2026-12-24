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

package com.abhinav.otapulse.feature.updates.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.abhinav.otapulse.feature.otatools.data.ArbLookupService
import com.abhinav.otapulse.core.model.Device
import com.abhinav.otapulse.catalog.model.RegionData
import com.abhinav.otapulse.core.model.RegionVariant
import com.abhinav.otapulse.core.common.DeviceUtils
import com.abhinav.otapulse.core.common.OtaUtils
import com.abhinav.otapulse.core.common.OtaUtils.resolvedOtaVersion
import com.abhinav.otapulse.core.common.PendingOtaDetailsHolder
import com.abhinav.otapulse.core.model.OtaUpdate
import com.abhinav.otapulse.core.preferences.AppSettingsPreferences
import com.abhinav.otapulse.core.preferences.OtaCheckStatus
import com.abhinav.otapulse.core.preferences.OtaStatusStore
import com.abhinav.otapulse.feature.devicecatalog.ui.PartitionSelectDialogData
import com.abhinav.otapulse.feature.devices.domain.FetchOtaDetailsUseCase
import com.abhinav.otapulse.feature.downloads.domain.DownloadRepository
import com.abhinav.otapulse.ota.engine.OtaExtractor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeUpdateViewModel @Inject constructor(
    private val fetchOtaDetailsUseCase: FetchOtaDetailsUseCase,
    private val downloadRepository: DownloadRepository,
    private val arbLookupService: ArbLookupService,
    private val otaExtractor: OtaExtractor,
    private val otaHistoryRepository: com.abhinav.otapulse.feature.history.data.OtaHistoryRepository,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
    private val appSettingsPreferences: AppSettingsPreferences
) : ViewModel() {

    private val workManager = androidx.work.WorkManager.getInstance(context)

    private val _uiState = MutableStateFlow(HomeUpdateUiState())
    val uiState: StateFlow<HomeUpdateUiState> = _uiState.asStateFlow()

    init {
        populateDeviceInputs()
        observePendingOta()
    }

    private fun observePendingOta() {
        viewModelScope.launch {
            PendingOtaDetailsHolder.pendingOtaJson.collect { json ->
                if (!json.isNullOrBlank()) {
                    val ota = if (json == "__RESOLVE_FROM_CACHE__") {
                        val status = OtaStatusStore.getStatus(context)
                        val stored = status.updateJson?.let { OtaUpdate.fromString(it) }
                        if (stored != null) {
                            stored
                        } else {
                            val history = runCatching {
                                otaHistoryRepository.getAllHistory().firstOrNull()
                            }.getOrNull()
                            val match = history?.firstOrNull { entry ->
                                entry.otaUpdate.versionName == status.updateVersion ||
                                entry.otaUpdate.resolvedOtaVersion() == status.updateVersion
                            }?.otaUpdate
                            if (match != null) {
                                runCatching {
                                    val serialized = com.google.gson.Gson().toJson(match)
                                    OtaStatusStore.saveStatus(context, OtaCheckStatus.UPDATE_AVAILABLE, updateJson = serialized)
                                }
                            }
                            match
                        }
                    } else {
                        OtaUpdate.fromString(json)
                    }

                    if (ota != null) {
                        _uiState.update {
                            it.copy(
                                multiResults = listOf(ota),
                                selectedOta = ota,
                                isLoading = false,
                                error = null
                            )
                        }
                        PendingOtaDetailsHolder.consumePendingOta()
                    } else if (json == "__RESOLVE_FROM_CACHE__") {
                        PendingOtaDetailsHolder.consumePendingOta()
                        checkForUpdate(autoOpen = true)
                    }
                }
            }
        }
    }

    private fun populateDeviceInputs() {
        val model = DeviceUtils.getSystemProperty("ro.product.model")
        val name = DeviceUtils.getSystemProperty("ro.product.name")
        val marketName = DeviceUtils.getSystemProperty("ro.vendor.oplus.market.name")
        val nvId = DeviceUtils.getSystemProperty("ro.build.oplus_nv_id")
        val otaVersionLetter = DeviceUtils.getOtaVersionLetter()
        val osVersion = DeviceUtils.getOsVersion()
        val displayOtaVersion = DeviceUtils.getDisplayOtaVersion()
        val fallbackOtaVersion = DeviceUtils.getOtaVersion()
        val detectedRegion = DeviceUtils.getDeviceRegion()
        val buildType = DeviceUtils.getBuildType()

        val defaultModel = model.ifBlank { "RMX3840" }
        val defaultName = name.ifBlank { defaultModel }
        val defaultMarket = marketName.ifBlank { defaultName }
        val defaultLetter = otaVersionLetter.ifBlank { "A" }
        val defaultReq = if (isOnePlusDevice()) "taste" else "manual"
        val defaultRegion = detectedRegion.ifBlank { OtaUtils.inferRegionFromNvId(nvId) }

        _uiState.update {
            it.copy(
                deviceModel = defaultModel,
                deviceName = defaultName,
                marketName = defaultMarket,
                nvId = nvId,
                deviceRegion = defaultRegion,
                versionLetter = defaultLetter,
                reqMode = defaultReq,
                osVersion = osVersion,
                displayOtaVersion = displayOtaVersion,
                fallbackOtaVersion = fallbackOtaVersion,
                buildType = buildType
            )
        }
    }

    fun resetToSystemDefaults() {
        populateDeviceInputs()
        _uiState.update { it.copy(userMessage = "Reset fields to system defaults") }
    }

    fun updateModel(value: String) {
        _uiState.update { it.copy(deviceModel = value) }
    }

    fun updateName(value: String) {
        _uiState.update { it.copy(deviceName = value) }
    }

    fun updateNvId(value: String) {
        val inferred = OtaUtils.inferRegionFromNvId(value)
        _uiState.update { state ->
            state.copy(
                nvId = value,
                deviceRegion = if (inferred != "GLO" || state.deviceRegion.isBlank()) inferred else state.deviceRegion
            )
        }
    }

    fun updateDeviceRegion(value: String) {
        _uiState.update { it.copy(deviceRegion = value) }
    }

    fun updateVersionLetter(value: String) {
        _uiState.update { it.copy(versionLetter = value) }
    }

    fun updateReqMode(value: String) {
        _uiState.update { it.copy(reqMode = value) }
    }

    fun selectOta(ota: OtaUpdate?) {
        _uiState.update { it.copy(selectedOta = ota) }
    }

    fun clearPartitionSelectDialog() {
        _uiState.update { it.copy(partitionSelectDialog = null) }
    }

    fun clearStartingExtraction() {
        _uiState.update { it.copy(isStartingExtraction = false) }
    }

    fun cancelPartitionExtraction(workId: java.util.UUID) {
        workManager.cancelWorkById(workId)
        _uiState.update { it.copy(isStartingExtraction = false) }
    }

    fun clearUserMessage() {
        _uiState.update { it.copy(userMessage = null) }
    }

    fun checkForUpdate(autoOpen: Boolean = false) {
        val model = _uiState.value.deviceModel.trim()
        val name = _uiState.value.deviceName.trim()
        val nvIdInput = _uiState.value.nvId.trim()
        val reqMode = _uiState.value.reqMode.trim().ifBlank { defaultReqMode(model) }

        if (model.isBlank()) {
            _uiState.update { it.copy(userMessage = "Please fill required fields") }
            return
        }

        val region = _uiState.value.deviceRegion.trim().ifBlank { OtaUtils.inferRegionFromNvId(nvIdInput) }
        val apiModelParam = name.ifBlank { model }

        val customSearchOrder = OtaUtils.getServerSearchOrder(region, nvIdInput)
        val currentLetter = _uiState.value.versionLetter.trim().ifBlank { "A" }
        val letters = OtaUtils.prioritizeLetters(currentLetter)

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, multiResults = null, selectedOta = null, userMessage = null) }
            OtaStatusStore.saveChecking(context)
            OtaStatusStore.notifyStatusChanged(context)

            val detectedRui = DeviceUtils.getRuiVersion(fallback = 7)
            val dummyDevice = Device(
                name = "Custom|$apiModelParam",
                ruiVersion = detectedRui,
                imei = "0",
                beta = true,
                imageResId = null,
                firmwareGroups = emptyMap(),
                isFavorite = false,
                isCustom = true
            )

            val isArbDetectionEnabled = appSettingsPreferences.getAppSettings().arbDetection

            data class ServerResult(val server: String, val letter: String, val ota: OtaUpdate)

            val successfulResults: List<ServerResult> = coroutineScope {
                letters.flatMap { l ->
                    val otaVersion = OtaUtils.constructOtaString(model, nvIdInput, l)
                    customSearchOrder.map { server ->
                        async {
                            val regionVariant = RegionVariant(
                                displayName = region,
                                productModel = model,
                                productName = apiModelParam,
                                firmwareVersion = otaVersion,
                                region = server,
                                nvId = nvIdInput.takeIf { it.isNotBlank() },
                                language = "en-EN"
                            )
                            runCatching {
                                fetchOtaDetailsUseCase(
                                    device = dummyDevice,
                                    variant = regionVariant,
                                    reqMode = "taste",
                                    gray = 0,
                                    supportTaste = true,
                                    shouldLogHistory = false
                                )
                                    .getOrThrow()
                                    .let { ota ->
                                        val enriched = if (isArbDetectionEnabled) {
                                            arbLookupService.lookupByUrl(ota.downloadUrl)?.let { arbInfo ->
                                                ota.copy(arbStatus = arbInfo.toDisplayString())
                                            } ?: ota
                                        } else {
                                            ota.copy(arbStatus = "N/A")
                                        }
                                        ServerResult(server, l, enriched)
                                    }
                            }.getOrNull()
                        }
                    }
                }.mapNotNull { it.await() }
            }

            val effectiveDeviceName = _uiState.value.marketName.ifBlank { _uiState.value.deviceName.ifBlank { _uiState.value.deviceModel } }
            val effectiveProductName = _uiState.value.deviceName.ifBlank { model }

            if (successfulResults.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "No update found for this configuration.",
                        multiResults = emptyList()
                    )
                }
                OtaStatusStore.saveStatus(
                    context = context,
                    status = OtaCheckStatus.UP_TO_DATE,
                    currentVersion = _uiState.value.displayOtaVersion.ifBlank { _uiState.value.osVersion },
                    deviceModel = effectiveProductName,
                    deviceName = effectiveDeviceName
                )
                OtaStatusStore.notifyStatusChanged(context)
                return@launch
            }

            val bestResultsPerLetter = successfulResults
                .groupBy { it.letter }
                .map { (_, results) -> results.maxWith(compareBy { it.ota.resolvedOtaVersion() }) }
                .sortedByDescending { it.letter }

            bestResultsPerLetter.forEach { sr ->
                otaHistoryRepository.logOtaUpdate(
                    com.abhinav.otapulse.core.model.OtaHistoryEntry(
                        timestamp = System.currentTimeMillis(),
                        deviceName = effectiveDeviceName,
                        region = region,
                        otaUpdate = sr.ota
                    )
                )
            }

            val topOta = bestResultsPerLetter.firstOrNull()?.ota
            val currentOtaVersion = DeviceUtils.getCurrentDeviceOtaVersion()
            val isNewer = if (topOta != null) {
                OtaUtils.isServerVersionNewer(
                    serverOtaVersion = topOta.resolvedOtaVersion(),
                    currentOtaVersion = currentOtaVersion,
                    serverPublishedTime = topOta.publishedTime,
                    deviceBuildTime = DeviceUtils.getDeviceBuildTime()
                )
            } else false

            val otaJson = if (isNewer && topOta != null) {
                runCatching { com.google.gson.Gson().toJson(topOta) }.getOrNull()
            } else null

            OtaStatusStore.saveStatus(
                context = context,
                status = if (isNewer) OtaCheckStatus.UPDATE_AVAILABLE else OtaCheckStatus.UP_TO_DATE,
                currentVersion = currentOtaVersion.ifBlank { _uiState.value.displayOtaVersion },
                updateVersion = topOta?.versionName ?: topOta?.resolvedOtaVersion(),
                updateJson = otaJson,
                deviceModel = effectiveProductName,
                deviceName = effectiveDeviceName
            )
            OtaStatusStore.notifyStatusChanged(context)

            _uiState.update {
                it.copy(
                    isLoading = false,
                    multiResults = bestResultsPerLetter.map { sr -> sr.ota },
                    selectedOta = if (autoOpen || isNewer) topOta else it.selectedOta,
                    error = null
                )
            }
        }
    }

    fun startDownload(otaUpdate: OtaUpdate) {
        viewModelScope.launch {
            val deviceName = _uiState.value.deviceName.ifBlank { _uiState.value.deviceModel }
            val regionName = OtaUtils.inferRegionFromNvId(_uiState.value.nvId)
            downloadRepository.enqueueDownload(otaUpdate, deviceName, regionName, true)
        }
    }

    fun fetchExtractablePartitions(ota: OtaUpdate) {
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingPartitions = true) }
            try {
                val source = ota.url
                val versionName = ota.versionName ?: "Custom"
                val session = otaExtractor.open(source)
                val partitions = otaExtractor.listPartitions(session)
                _uiState.update {
                    it.copy(
                        isFetchingPartitions = false,
                        partitionSelectDialog = PartitionSelectDialogData(
                            url = source,
                            versionName = versionName,
                            partitions = partitions
                        )
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("HomeUpdateViewModel", "Error fetching partitions", e)
                _uiState.update {
                    it.copy(
                        isFetchingPartitions = false,
                        userMessage = "Could not parse partitions: ${e.message}"
                    )
                }
            }
        }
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
        _uiState.update { it.copy(isStartingExtraction = true) }
        return request.id
    }

    fun fetchChangelog(panelUrl: String) {
        if (panelUrl.isBlank()) return
        val state = _uiState.value
        if (state.changelogs.containsKey(panelUrl) || panelUrl in state.loadingChangelogUrls) return

        viewModelScope.launch {
            _uiState.update { it.copy(loadingChangelogUrls = it.loadingChangelogUrls + panelUrl) }
            val result = com.abhinav.otapulse.ota.changelog.OtaChangelogFetcher.getDefault().fetchChangelog(panelUrl)
            _uiState.update { current ->
                val updatedChangelogs = result.getOrNull()?.let { md ->
                    current.changelogs + (panelUrl to md)
                } ?: current.changelogs
                current.copy(
                    changelogs = updatedChangelogs,
                    loadingChangelogUrls = current.loadingChangelogUrls - panelUrl
                )
            }
        }
    }

    private fun defaultReqMode(model: String): String = if (isOnePlusDevice(model)) "taste" else "manual"

    private fun isOnePlusDevice(model: String = ""): Boolean {
        val brand = DeviceUtils.getDeviceBrand()
        return brand.equals("OnePlus", ignoreCase = true) || model.startsWith("CPH", ignoreCase = true) || model.startsWith("P", ignoreCase = true)
    }
}

