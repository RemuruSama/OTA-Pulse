package com.abhinav.otapulse.core.network

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object OtaUrlUtils {
    /**
     * Returns true for `downloadCheck` API URLs that OtaResolver can follow to get a
     * fresh direct CDN URL. Direct CDN URLs (e.g. allawnfs.com signed URLs) return false.
     */
    fun isDownloadCheckUrl(url: String): Boolean {
        val parsed = url.trim().toHttpUrlOrNull()
        if (parsed != null) {
            return parsed.encodedPath.contains("/downloadCheck", ignoreCase = true)
        }
        return url.contains("/downloadCheck", ignoreCase = true)
    }
}
