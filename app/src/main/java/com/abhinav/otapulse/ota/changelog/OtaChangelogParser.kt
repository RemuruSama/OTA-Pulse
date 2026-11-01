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

/**
 * Parses BBK/OnePlus/Oppo server OTA release notes HTML (or raw text) into
 * clean, structured Markdown suitable for native in-app rendering with Markwon.
 */
object OtaChangelogParser {

    /**
     * Converts raw server HTML or text into clean Markdown.
     */
    fun parse(rawInput: String?): String {
        if (rawInput.isNullOrBlank()) return ""
        val input = rawInput.trim()

        // If it does not contain HTML tags, return formatted plain text
        if (!input.contains("<") || !input.contains(">")) {
            return input
        }

        return parseHtml(input)
    }

    private fun parseHtml(html: String): String {
        // Strip out scripts, styles, and comments
        var clean = html.replace(Regex("(?is)<script[\\s\\S]*?</script>"), "")
        clean = clean.replace(Regex("(?is)<style[\\s\\S]*?</style>"), "")
        clean = clean.replace(Regex("(?is)<!--[\\s\\S]*?-->"), "")

        val sections = mutableListOf<String>()

        // 1. Definition lists: <dt>Category Title</dt><dd>Body...</dd>
        val dtDdPairs = Regex("(?is)<dt>(.*?)</dt>\\s*<dd>(.*?)</dd>").findAll(clean)
        for (match in dtDdPairs) {
            val dtRaw = match.groupValues[1]
            val ddRaw = match.groupValues[2]
            val title = stripTagsAndDecode(dtRaw).trim()
            if (title.isBlank()) continue

            val body = formatBlockText(ddRaw)
            if (body.isNotBlank()) {
                sections.add("### $title\n\n$body")
            }
        }

        // 2. Note / Must-knows: <div class="note"><h4>...</h4><ul><li>...</li></ul></div>
        // Match up to the next closing block or note section
        val noteBlocks = Regex("(?is)<div[^>]*class=[\"'][^\"']*note[^\"']*[\"'][^>]*>(.*?)</div>\\s*(?:<div|</body>)").findAll(clean)
        val noteContentMatches = if (noteBlocks.any()) {
            noteBlocks
        } else {
            Regex("(?is)<div[^>]*class=[\"'][^\"']*note[^\"']*[\"'][^>]*>(.*)").findAll(clean)
        }
        for (match in noteContentMatches) {
            val noteContent = match.groupValues[1]
            val hMatch = Regex("(?is)<h[1-6]>(.*?)</h[1-6]>").find(noteContent)
            val noteTitle = if (hMatch != null) stripTagsAndDecode(hMatch.groupValues[1]).trim() else "Must-knows"
            val contentWithoutHeader = noteContent.replace(Regex("(?is)<h[1-6]>.*?</h[1-6]>"), "")

            val items = Regex("(?is)<li>(.*?)</li>").findAll(contentWithoutHeader)
                .map { formatBlockText(it.groupValues[1]) }
                .filter { it.isNotBlank() }
                .toList()

            val body = if (items.isNotEmpty()) {
                items.joinToString("\n")
            } else {
                formatBlockText(contentWithoutHeader)
            }

            if (body.isNotBlank()) {
                sections.add("### $noteTitle\n\n$body")
            }
        }

        // 3. Discussion / Community links: <a href="http...">...</a>
        val linkMatches = Regex("(?is)<a[^>]+href=[\"'](https?://[^\"']+)[\"'][^>]*>(.*?)</a>").findAll(clean)
        val seenUrls = mutableSetOf<String>()
        for (match in linkMatches) {
            val url = match.groupValues[1].trim()
            if (seenUrls.add(url)) {
                val text = stripTagsAndDecode(match.groupValues[2]).trim().ifBlank { url }
                sections.add("[$text]($url)")
            }
        }

        // 4. Fallback if no structured tags found:
        if (sections.isEmpty()) {
            val bodyMatch = Regex("(?is)<body[^>]*>(.*?)</body>").find(clean)
            val candidate = bodyMatch?.groupValues?.get(1) ?: clean
            val formatted = formatBlockText(candidate)
            if (formatted.isNotBlank()) {
                sections.add(formatted)
            }
        }

        return sections.joinToString("\n\n").trim()
    }

    private fun formatBlockText(htmlBlock: String): String {
        var text = htmlBlock.replace(Regex("(?i)<br\\s*/?>"), "\n")
        text = text.replace(Regex("(?i)</p>"), "\n")
        text = text.replace(Regex("(?i)</li>"), "\n")
        text = text.replace(Regex("(?i)<li[^>]*>"), "• ")
        text = stripTagsAndDecode(text)
        return text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != "%s" }
            .joinToString("\n")
    }

    private fun stripTagsAndDecode(html: String): String {
        val noTags = html.replace(Regex("<[^>]+>"), "")
        return unescapeHtml(noTags)
    }

    private fun unescapeHtml(text: String): String {
        if (!text.contains("&")) return text
        var res = text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
        res = Regex("&#(\\d+);").replace(res) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null) code.toChar().toString() else match.value
        }
        res = Regex("&#x([0-9a-fA-F]+);").replace(res) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null) code.toChar().toString() else match.value
        }
        return res
    }
}
