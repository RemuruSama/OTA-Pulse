package com.abhinav.otapulse.core.network

import com.abhinav.otapulse.core.model.OtaError
import com.abhinav.otapulse.core.model.OtaUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RequestTest {

    @Test
    fun `standard manual request does not enable taste fields`() {
        val request = Request(
            reqVersion = 2,
            model = "CPH2691",
            firmwareVersion = "CPH2691_11.H.31_3310_202610211518",
            region = 2,
            ruiVersion = 7,
            imei0 = "0",
            beta = false,
            nvIdentifier = "00011011",
            reqMode = "manual"
        )
        request.prepare()
        val body = request.buildRequestBodyMap()
        val payload = request.getPayload()

        assertEquals("0", body["mode"])
        assertEquals("0", body["supportDLTaste"])
        assertNull(body["canUpgVer"])
        assertNull(body["h5LinkVersion"])
        assertFalse(body.containsKey("recruitId"))
        assertEquals("manual", payload.headers["mode"])
    }

    @Test
    fun `taste reqMode enables ColorOS 17 early access body fields and header`() {
        val request = Request(
            reqVersion = 2,
            model = "CPH2691",
            firmwareVersion = "CPH2691_11.H.31_3310_202610211518",
            region = 2,
            ruiVersion = 7,
            imei0 = "0",
            beta = false,
            nvIdentifier = "00011011",
            reqMode = "taste"
        )
        request.prepare()
        val body = request.buildRequestBodyMap()
        val payload = request.getPayload()

        assertEquals("1", body["supportDLTaste"])
        assertEquals("svt", body["canUpgVer"])
        assertEquals(7, body["h5LinkVersion"])
        assertEquals("taste", payload.headers["mode"])
    }

    @Test
    fun `beta flag keeps body mode 0 for taste queries and sets taste fields`() {
        val request = Request(
            reqVersion = 2,
            model = "CPH2691",
            firmwareVersion = "CPH2691_11.H.31_3310_202610211518",
            region = 2,
            ruiVersion = 7,
            imei0 = "0",
            beta = true,
            nvIdentifier = "00011011",
            reqMode = "taste"
        )
        request.prepare()
        val body = request.buildRequestBodyMap()

        assertEquals("0", body["mode"])
        assertEquals("1", body["supportDLTaste"])
        assertEquals("svt", body["canUpgVer"])
        assertEquals(7, body["h5LinkVersion"])
    }

    @Test
    fun `recruitId is trimmed and included only when non-blank`() {
        val withId = Request(
            reqVersion = 2,
            model = "CPH2691",
            firmwareVersion = "CPH2691_11.H.31_3310_202610211518",
            region = 2,
            ruiVersion = 7,
            imei0 = "0",
            beta = false,
            nvIdentifier = "00011011",
            reqMode = "taste",
            recruitId = "  123456  "
        )
        withId.prepare()
        assertEquals("123456", withId.buildRequestBodyMap()["recruitId"])

        val blankId = Request(
            reqVersion = 2,
            model = "CPH2691",
            firmwareVersion = "CPH2691_11.H.31_3310_202610211518",
            region = 2,
            ruiVersion = 7,
            imei0 = "0",
            beta = false,
            nvIdentifier = "00011011",
            reqMode = "taste",
            recruitId = "   "
        )
        blankId.prepare()
        assertFalse(blankId.buildRequestBodyMap().containsKey("recruitId"))
    }

    @Test
    fun `validateResponse maps 2423 to TasteLimitReached`() {
        val json = """{"body":{"responseCode":2423,"errMsg":"quota exceeded"}}"""
        try {
            Request.validateResponse(200, json)
            fail("Expected OtaError.TasteLimitReached")
        } catch (e: OtaError.TasteLimitReached) {
            assertEquals(2423, e.code)
            assertTrue(e.message.contains("2423"))
        }
    }

    @Test
    fun `validateResponse maps non-2423 error to ServerError`() {
        val json = """{"body":{"responseCode":500,"errMsg":"internal error"}}"""
        try {
            Request.validateResponse(200, json)
            fail("Expected OtaError.ServerError")
        } catch (e: OtaError.ServerError) {
            assertEquals(500, e.code)
        }
    }

    @Test
    fun `validateResponse maps 2004 to EmptyResponse`() {
        val json = """{"body":{"responseCode":2004,"errMsg":"artifactV1Result is empty"}}"""
        try {
            Request.validateResponse(200, json)
            fail("Expected OtaError.EmptyResponse")
        } catch (e: OtaError.EmptyResponse) {
            assertTrue(e.message.contains("2004"))
        }
    }

    @Test
    fun `otaUpdate detects hidden and early access builds`() {
        val base = OtaUpdate(
            componentId = "1",
            componentName = "my_manifest",
            componentVersion = "1",
            size = "100 MB",
            manualUrl = null,
            url = "https://example.com/ota.zip",
            md5 = "",
            versionName = "RMX5051_17.0.1.200(EX01)",
            realAndroidVersion = "Android 17",
            realOsVersion = "ColorOS 17",
            securityPatch = null,
            panelUrl = null,
            fileName = "ota.zip",
            downloadUrl = "https://example.com/ota.zip",
            versionTypeId = "non_display"
        )
        assertTrue(base.isHiddenBuild)
        assertFalse(base.copy(versionTypeId = "official").isHiddenBuild)
        assertTrue(base.copy(versionName = "RMX5051 [Mode: TASTE]").isEarlyAccessOrRc)
        assertTrue(base.copy(versionTypeId = "beta").isEarlyAccessOrRc)
        assertFalse(base.copy(versionTypeId = "official", versionName = "Stable").isEarlyAccessOrRc)
    }

    @Test
    fun `resolveNvCarrier converts hex NVxx to 8-bit binary`() {
        val request = Request(
            reqVersion = 2,
            model = "RMX5051IN",
            firmwareVersion = "RMX5051_11.F.31_2310_202611061339",
            region = 2,
            ruiVersion = 7,
            imei0 = "0",
            beta = false,
            nvIdentifier = "NV1B",
            reqMode = "taste"
        )
        request.prepare()
        val payload = request.getPayload()
        assertEquals("00011011", payload.headers["nvCarrier"])
    }
}
