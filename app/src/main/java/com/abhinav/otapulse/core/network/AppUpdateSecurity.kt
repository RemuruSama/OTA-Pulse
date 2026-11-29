package com.abhinav.otapulse.core.network

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.security.MessageDigest

/**
 * Security helpers for self-update URL validation, filename sanitization,
 * and APK signing-certificate verification.
 */
object AppUpdateSecurity {
    private const val TAG = "AppUpdateSecurity"
    private const val EXPECTED_REPO_PREFIX = "/RemuruSama/OTA-Pulse/"

    private val TRUSTED_GITHUB_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    fun isTrustedUpdateUrl(url: String): Boolean {
        val parsed = url.trim().toHttpUrlOrNull() ?: return false
        if (!parsed.isHttps) return false
        val host = parsed.host.lowercase()
        if (host == "github.com") {
            return parsed.encodedPath.startsWith(EXPECTED_REPO_PREFIX, ignoreCase = true)
        }
        if (host in TRUSTED_GITHUB_HOSTS) return true
        return host.endsWith(".githubusercontent.com")
    }

    fun sanitizeApkFileName(version: String): String {
        val sanitized = version
            .trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .replace("..", "_")
            .trim('_')
            .ifBlank { "latest" }
        return "otapulse_update_$sanitized.apk"
    }

    /**
     * Verifies that [apkFile] is signed with the same signing certificate(s)
     * as the currently installed application.
     */
    fun verifyApkSignature(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || !apkFile.isFile) return false
        return try {
            val pm = context.packageManager
            val installedDigests = getInstalledSigningDigests(pm, context.packageName)
            if (installedDigests.isEmpty()) {
                Log.e(TAG, "Unable to read installed app signing certificates")
                return false
            }

            @Suppress("DEPRECATION")
            val archiveFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, archiveFlags) ?: run {
                Log.e(TAG, "Unable to parse downloaded APK archive")
                return false
            }

            if (archiveInfo.packageName != context.packageName) {
                Log.e(TAG, "APK packageName mismatch: ${archiveInfo.packageName}")
                return false
            }

            val archiveDigests = extractSigningDigests(archiveInfo)
            if (archiveDigests.isEmpty()) {
                Log.e(TAG, "Downloaded APK has no signing certificates")
                return false
            }

            archiveDigests.any { it in installedDigests }
        } catch (e: Exception) {
            Log.e(TAG, "Error verifying APK signature", e)
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledSigningDigests(pm: PackageManager, packageName: String): Set<String> {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val info = pm.getPackageInfo(packageName, flags)
        return extractSigningDigests(info)
    }

    @Suppress("DEPRECATION")
    private fun extractSigningDigests(info: android.content.pm.PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            info.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return signatures.map { sig ->
            md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}
