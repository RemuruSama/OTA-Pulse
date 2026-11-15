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

import com.abhinav.otapulse.core.model.WatchlistDevice
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchlistRepositoryTest {

    private val gson = Gson()

    @Test
    fun testGenerateId() {
        assertEquals("realme_gt_7_pro_in", WatchlistRepository.generateId("realme GT 7 Pro", "IN"))
        assertEquals("oneplus_12r_eu", WatchlistRepository.generateId("OnePlus 12R", "EU"))
        assertEquals("find_x8_cn", WatchlistRepository.generateId("Find X8", "CN"))
        assertEquals("custom_dev_glo", WatchlistRepository.generateId("Custom Dev!", "GLO"))
    }

    @Test
    fun testWatchlistDeviceSerialization() {
        val device = WatchlistDevice(
            id = "rmx5200_in",
            deviceName = "realme GT 7 Pro",
            productModel = "RMX5200",
            productName = "RMX5200IN",
            region = "IN",
            firmwareVersion = "RMX5200_15.0.0.100(EX01)",
            nvId = "NV44",
            ruiVersion = 7,
            currentLetter = "H",
            lastCheckedTime = 1730000000000L,
            lastCheckedVersion = "RMX5200_15.0.0.500(EX01)",
            lastNotifiedVersion = "RMX5200_15.0.0.500(EX01)",
            enabled = true
        )

        val json = gson.toJson(device)
        assertNotNull(json)
        assertTrue(json.contains("realme GT 7 Pro"))
        assertTrue(json.contains("RMX5200"))

        val deserialized = gson.fromJson(json, WatchlistDevice::class.java)
        assertEquals(device, deserialized)
    }

    @Test
    fun testWatchlistDeviceListSerialization() {
        val list = listOf(
            WatchlistDevice(
                id = "realme_gt_7_pro_in",
                deviceName = "realme GT 7 Pro",
                productModel = "RMX5200",
                productName = "RMX5200IN",
                region = "IN"
            ),
            WatchlistDevice(
                id = "oneplus_12r_eu",
                deviceName = "OnePlus 12R",
                productModel = "CPH2585",
                productName = "CPH2585EEA",
                region = "EU"
            )
        )

        val json = gson.toJson(list)
        val type = object : TypeToken<List<WatchlistDevice>>() {}.type
        val deserializedList: List<WatchlistDevice> = gson.fromJson(json, type)

        assertEquals(2, deserializedList.size)
        assertEquals("realme GT 7 Pro", deserializedList[0].deviceName)
        assertEquals("OnePlus 12R", deserializedList[1].deviceName)
        assertEquals("EU", deserializedList[1].region)
    }

    @Test
    fun testWatchlistDeviceEnabledToggle() {
        val device = WatchlistDevice(
            id = "test_dev_in",
            deviceName = "Test Device",
            productModel = "TEST001",
            productName = "TEST001IN",
            region = "IN",
            enabled = true
        )

        val disabled = device.copy(enabled = false)
        assertFalse(disabled.enabled)

        val reEnabled = disabled.copy(enabled = true)
        assertTrue(reEnabled.enabled)
    }

    @Test
    fun testWatchlistDeviceUpdateCheckResult() {
        val device = WatchlistDevice(
            id = "test_dev_in",
            deviceName = "Test Device",
            productModel = "TEST001",
            productName = "TEST001IN",
            region = "IN",
            lastCheckedVersion = null,
            lastNotifiedVersion = null
        )

        val checked = device.copy(
            lastCheckedVersion = "TEST001_15.0.0.100(EX01)",
            lastCheckedTime = 123456789L,
            lastNotifiedVersion = "TEST001_15.0.0.100(EX01)"
        )

        assertEquals("TEST001_15.0.0.100(EX01)", checked.lastCheckedVersion)
        assertEquals(123456789L, checked.lastCheckedTime)
        assertEquals("TEST001_15.0.0.100(EX01)", checked.lastNotifiedVersion)
    }

    @Test
    fun testExportAndImportWatchlistRoundTrip() {
        val original = listOf(
            WatchlistDevice(
                id = "realme_gt_7_pro_in",
                deviceName = "realme GT 7 Pro",
                productModel = "RMX5200",
                productName = "RMX5200IN",
                region = "IN",
                firmwareVersion = "RMX5200_15.0.0.100(EX01)",
                enabled = true
            ),
            WatchlistDevice(
                id = "oneplus_12r_eu",
                deviceName = "OnePlus 12R",
                productModel = "CPH2585",
                productName = "CPH2585EEA",
                region = "EU",
                firmwareVersion = "CPH2585_14.0.0.800(EX01)",
                enabled = false
            )
        )

        val exportedJson = gson.toJson(original)
        assertTrue(exportedJson.isNotBlank())

        val type = object : TypeToken<List<WatchlistDevice>>() {}.type
        val importedList: List<WatchlistDevice> = gson.fromJson(exportedJson, type)

        assertEquals(2, importedList.size)
        assertEquals(original[0], importedList[0])
        assertEquals(original[1], importedList[1])
    }
}

