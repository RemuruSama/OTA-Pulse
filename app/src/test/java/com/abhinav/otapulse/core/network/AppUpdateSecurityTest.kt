package com.abhinav.otapulse.core.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateSecurityTest {

    @Test
    fun `isTrustedUpdateUrl allows official GitHub release and API URLs`() {
        assertTrue(
            AppUpdateSecurity.isTrustedUpdateUrl(
                "https://github.com/RemuruSama/OTA-Pulse/releases/download/v6.0.0/app-release.apk"
            )
        )
        assertTrue(
            AppUpdateSecurity.isTrustedUpdateUrl(
                "https://api.github.com/repos/RemuruSama/OTA-Pulse/releases/assets/12345"
            )
        )
    }

    @Test
    fun `isTrustedUpdateUrl rejects arbitrary githubusercontent subdomains and other repos`() {
        assertFalse(
            AppUpdateSecurity.isTrustedUpdateUrl(
                "https://raw.githubusercontent.com/attacker/repo/main/app.apk"
            )
        )
        assertFalse(
            AppUpdateSecurity.isTrustedUpdateUrl(
                "https://objects.githubusercontent.com/attacker/payload.apk"
            )
        )
        assertFalse(
            AppUpdateSecurity.isTrustedUpdateUrl(
                "https://github.com/attacker/OTA-Pulse/releases/download/v1.0/app.apk"
            )
        )
        assertFalse(
            AppUpdateSecurity.isTrustedUpdateUrl(
                "https://api.github.com/repos/attacker/OTA-Pulse/releases/assets/1"
            )
        )
        assertFalse(
            AppUpdateSecurity.isTrustedUpdateUrl(
                "http://github.com/RemuruSama/OTA-Pulse/releases/download/v6.0.0/app.apk"
            )
        )
    }
}
