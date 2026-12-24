package com.abhinav.otapulse.feature.devices.domain

import com.abhinav.otapulse.core.model.Device
import com.abhinav.otapulse.core.model.OtaUpdate
import com.abhinav.otapulse.core.model.RegionVariant
import com.abhinav.otapulse.core.model.OtaRequest
import com.abhinav.otapulse.ota.engine.OtaRepository
import com.abhinav.otapulse.core.network.Data
import com.abhinav.otapulse.catalog.model.RegionData
import javax.inject.Inject

/**
 * Unified use case to fetch OTA details for both manual queries and predefined devices.
 */
class FetchOtaDetailsUseCase @Inject constructor(
    private val otaRepository: OtaRepository,
    private val otaHistoryRepository: com.abhinav.otapulse.feature.history.data.OtaHistoryRepository
) {
    suspend operator fun invoke(
        device: Device,
        variant: RegionVariant,
        reqMode: String? = variant.reqMode,
        gray: Int = variant.gray,
        recruitId: String? = variant.recruitId,
        supportTaste: Boolean = false,
        shouldLogHistory: Boolean = true
    ): Result<OtaUpdate> {
        // 1. Resolve Region Info / Server ID
        // Try mapping the region string directly (for manual "EU", "IN", etc.)
        var regionId = Data.getServerId(variant.region)
        
        // If it's a display name (e.g. "Vietnam" or "Genshin Impact"), find its corresponding server code
        val regionInfo = RegionData.regions.find {
            it.displayName.equals(variant.displayName, ignoreCase = true) ||
            (variant.displayName.contains("Genshin", ignoreCase = true) && it.displayName == "Genshin Impact")
        }
        
        if (regionInfo != null && (regionId == 0 && variant.region != "GL" || variant.displayName.contains("Genshin", ignoreCase = true))) {
            // Re-resolve server code for special display names or variants
            regionId = Data.getServerId(regionInfo.serverCode)
        }

        // 2. Resolve NV Identifier
        val nvIdentifier = variant.nvId ?: regionInfo?.nvid ?: "0"

        // 3. Resolve reqMode & beta
        // If variant has an explicit reqMode (e.g. "taste" defined in device JSON), it overrides for any device.
        val resolvedReqMode = when {
            !variant.reqMode.isNullOrBlank() && variant.reqMode != "manual" -> variant.reqMode
            !reqMode.isNullOrBlank() -> reqMode
            else -> variant.reqMode ?: "manual"
        }

        // 4. Construct Request
        val otaRequest = OtaRequest(
            version = if (device.ruiVersion == 1) 1 else 2,
            model = variant.productName,
            firmwareVersion = variant.firmwareVersion,
            region = regionId,
            ruiVersion = device.ruiVersion,
            imei0 = device.imei,
            beta = device.beta,
            nvIdentifier = nvIdentifier,
            language = variant.language,
            reqMode = resolvedReqMode,
            gray = gray,
            recruitId = recruitId,
            supportTaste = supportTaste || device.beta || resolvedReqMode.equals("taste", ignoreCase = true)
        )

        // 4. Fetch and Map — repository now returns List<OtaUpdate> directly
        return otaRepository.fetchOtaUpdate(otaRequest).mapCatching { updates ->
            if (updates.isNotEmpty()) {
                val bestUpdate = updates.first()
                if (shouldLogHistory) {
                    otaHistoryRepository.logOtaUpdate(
                        com.abhinav.otapulse.core.model.OtaHistoryEntry(
                            timestamp = System.currentTimeMillis(),
                            deviceName = device.name,
                            region = variant.displayName.ifBlank { variant.region },
                            otaUpdate = bestUpdate
                        )
                    )
                }
                bestUpdate
            } else {
                throw Exception("Server returned empty component list.")
            }
        }
    }
}

