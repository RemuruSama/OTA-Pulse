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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaChangelogParserTest {

    @Test
    fun `parse returns empty string for null or blank input`() {
        assertEquals("", OtaChangelogParser.parse(null))
        assertEquals("", OtaChangelogParser.parse(""))
        assertEquals("", OtaChangelogParser.parse("   "))
    }

    @Test
    fun `parse returns plain text as is if no HTML tags`() {
        val plain = "• Optimizes system performance\n• Improves battery life"
        assertEquals(plain, OtaChangelogParser.parse(plain))
    }

    @Test
    fun `parse extracts dl dt and dd categories correctly`() {
        val html = """
            <div class="con">
              <dl>
                <dt>System</dt>
                <dd>Integrates the October 2026 Android security patch to enhance system security.<br>Optimizes system stability.</dd>
                <dt>Camera</dt>
                <dd>• Fixes occasional shutter lag in Portrait mode.</dd>
              </dl>
            </div>
        """.trimIndent()

        val parsed = OtaChangelogParser.parse(html)

        assertTrue(parsed.contains("### System"))
        assertTrue(parsed.contains("Integrates the October 2026 Android security patch"))
        assertTrue(parsed.contains("Optimizes system stability."))
        assertTrue(parsed.contains("### Camera"))
        assertTrue(parsed.contains("Fixes occasional shutter lag in Portrait mode."))
    }

    @Test
    fun `parse extracts note and must-knows section`() {
        val html = """
            <div class="note">
              <h4>Must-knows</h4>
              <ul>
                <li>1. Upgrading the system won't delete data.<br>2. Device might get warm while optimizing.</li>
              </ul>
            </div>
        """.trimIndent()

        val parsed = OtaChangelogParser.parse(html)

        assertTrue(parsed.contains("### Must-knows"))
        assertTrue(parsed.contains("1. Upgrading the system won't delete data."))
        assertTrue(parsed.contains("2. Device might get warm while optimizing."))
    }

    @Test
    fun `parse extracts community discussion link`() {
        val html = """
            <div class="more">
              <div>To view more or join a discussion, %s</div>
              <a href="https://community.oneplus.com">OnePlus Community</a>
            </div>
        """.trimIndent()

        val parsed = OtaChangelogParser.parse(html)

        assertTrue(parsed.contains("[OnePlus Community](https://community.oneplus.com)"))
    }

    @Test
    fun `parse strips scripts styles and unescapes html entities`() {
        val html = """
            <script>alert('bad');</script>
            <style>body { color: red; }</style>
            <div class="con">
              <dl>
                <dt>Security &amp; Privacy</dt>
                <dd>Fixed &lt;CVE-2026-1234&gt; &quot;High severity&quot; flaw.</dd>
              </dl>
            </div>
        """.trimIndent()

        val parsed = OtaChangelogParser.parse(html)

        assertTrue(!parsed.contains("alert"))
        assertTrue(!parsed.contains("style"))
        assertTrue(parsed.contains("### Security & Privacy"))
        assertTrue(parsed.contains("""Fixed <CVE-2026-1234> "High severity" flaw."""))
    }

    @Test
    fun `parse fallback strips tags and returns clean text when no dt dd`() {
        val html = """
            <div>
              <p>General update release notes.</p>
              <p>Performance enhancements across all apps.</p>
            </div>
        """.trimIndent()

        val parsed = OtaChangelogParser.parse(html)

        assertTrue(parsed.contains("General update release notes."))
        assertTrue(parsed.contains("Performance enhancements across all apps."))
        assertTrue(!parsed.contains("<p>"))
    }
}

