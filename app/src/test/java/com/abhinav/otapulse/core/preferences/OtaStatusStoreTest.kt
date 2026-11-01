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

package com.abhinav.otapulse.core.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtaStatusStoreTest {

    @Test
    fun testOtaCheckStatusValues() {
        val statuses = OtaCheckStatus.values()
        assertEquals(5, statuses.size)
        assertEquals(OtaCheckStatus.IDLE, OtaCheckStatus.valueOf("IDLE"))
        assertEquals(OtaCheckStatus.CHECKING, OtaCheckStatus.valueOf("CHECKING"))
        assertEquals(OtaCheckStatus.UP_TO_DATE, OtaCheckStatus.valueOf("UP_TO_DATE"))
        assertEquals(OtaCheckStatus.UPDATE_AVAILABLE, OtaCheckStatus.valueOf("UPDATE_AVAILABLE"))
        assertEquals(OtaCheckStatus.ERROR, OtaCheckStatus.valueOf("ERROR"))
    }

    @Test
    fun testOtaWidgetStatusDataClass() {
        val status = OtaWidgetStatus(
            status = OtaCheckStatus.UPDATE_AVAILABLE,
            lastCheckedTime = 1700000000000L,
            currentVersion = "CPH2581_14.0.0.800(EX01)",
            updateVersion = "CPH2581_14.0.0.810(EX01)",
            updateJson = "{\"versionName\":\"CPH2581_14.0.0.810(EX01)\"}",
            deviceModel = "CPH2581",
            deviceName = "OnePlus 12"
        )

        assertEquals(OtaCheckStatus.UPDATE_AVAILABLE, status.status)
        assertEquals("CPH2581_14.0.0.810(EX01)", status.updateVersion)
        assertEquals("{\"versionName\":\"CPH2581_14.0.0.810(EX01)\"}", status.updateJson)
        assertEquals("OnePlus 12", status.deviceName)
    }

    @Test
    fun testUpToDateStatus() {
        val status = OtaWidgetStatus(
            status = OtaCheckStatus.UP_TO_DATE,
            lastCheckedTime = 1700000000000L,
            currentVersion = "RMX3840_14.0.0.700(EX01)",
            updateVersion = null,
            deviceModel = "RMX3840",
            deviceName = "Realme 12 Pro+"
        )

        assertEquals(OtaCheckStatus.UP_TO_DATE, status.status)
        assertNull(status.updateVersion)
    }
}

