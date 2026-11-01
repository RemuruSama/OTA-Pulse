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
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaChangelogFetcherTest {

    private val fetcher = OtaChangelogFetcher.getDefault()

    @Test
    fun `fetchChangelog with blank url returns failure`() = runBlocking {
        val result = fetcher.fetchChangelog("")
        assertTrue(result.isFailure)
    }

    @Test
    fun `fetchChangelog with non-http url returns failure`() = runBlocking {
        val result = fetcher.fetchChangelog("ftp://example.com/changelog.html")
        assertTrue(result.isFailure)
    }
}

