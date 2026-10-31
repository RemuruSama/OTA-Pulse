package com.abhinav.otapulse.core.model

data class OtaHistoryEntry(
    val timestamp: Long,
    val deviceName: String,
    val region: String,
    val otaUpdate: OtaUpdate,
    val id: Long = 0
)

fun OtaHistoryEntry.matchesSearchQuery(query: String): Boolean {
    if (query.isBlank()) return true
    val q = query.trim().lowercase()
    val ota = otaUpdate
    return deviceName.lowercase().contains(q) ||
            deviceName.removePrefix("Custom|").lowercase().contains(q) ||
            region.lowercase().contains(q) ||
            ota.versionName?.lowercase()?.contains(q) == true ||
            ota.realVersionName?.lowercase()?.contains(q) == true ||
            ota.realOtaVersion?.lowercase()?.contains(q) == true ||
            ota.componentVersion.lowercase().contains(q) ||
            ota.otaTargetVersion?.lowercase()?.contains(q) == true ||
            ota.realOsVersion?.lowercase()?.contains(q) == true ||
            ota.oplusRomVersion?.lowercase()?.contains(q) == true
}

