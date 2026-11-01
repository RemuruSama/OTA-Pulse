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

package com.abhinav.otapulse.ota.changelog

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaTranslatorTest {

    private val translator = OtaTranslator.getDefault()

    @Test
    fun `hasChinese correctly identifies Chinese text`() {
        assertTrue(translator.hasChinese("系统更新"))
        assertTrue(translator.hasChinese("### 潮汐引擎全面升级"))
        assertTrue(translator.hasChinese("优化相机拍照体验"))
        assertTrue(translator.hasChinese("1. 升级后系统会自动优化"))
        assertTrue(translator.hasChinese("ColorOS 17 流体设计"))
    }

    @Test
    fun `hasChinese returns false for purely English text`() {
        assertFalse(translator.hasChinese("System update with October 2026 security patch."))
        assertFalse(translator.hasChinese("### Notes & Must-knows"))
        assertFalse(translator.hasChinese("• Fixes camera shutter lag"))
        assertFalse(translator.hasChinese("https://community.oneplus.com"))
    }

    @Test
    fun `translateToEnglish with blank string returns success empty`() = runBlocking {
        val result = translator.translateToEnglish("   ")
        assertTrue(result.isSuccess)
        assertEquals("", result.getOrNull())
    }
}

