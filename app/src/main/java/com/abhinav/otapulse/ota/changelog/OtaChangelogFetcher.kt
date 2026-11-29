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

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches and caches OTA release notes and changelogs from remote panel URLs.
 */
@Singleton
class OtaChangelogFetcher @Inject constructor(
    private val httpClient: OkHttpClient
) {
    private val memoryCache: MutableMap<String, String> = java.util.Collections.synchronizedMap(
        object : java.util.LinkedHashMap<String, String>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 100
        }
    )

    suspend fun fetchChangelog(panelUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = panelUrl.trim()
        if (cleanUrl.isBlank() || !cleanUrl.startsWith("http", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid panel URL: $panelUrl"))
        }

        memoryCache[cleanUrl]?.let { cached ->
            return@withContext Result.success(cached)
        }

        try {
            val request = Request.Builder()
                .url(cleanUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Server returned HTTP ${response.code}: ${response.message}"))
                }
                val body = response.body
                if ((body.contentLength()) > 4L * 1024 * 1024) {
                    return@withContext Result.failure(IOException("Changelog response too large"))
                }
                val rawHtml = body.string()
                val markdown = OtaChangelogParser.parse(rawHtml)
                if (markdown.isNotBlank()) {
                    memoryCache[cleanUrl] = markdown
                    Result.success(markdown)
                } else {
                    Result.failure(IOException("Changelog was empty after parsing"))
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        @Volatile
        private var defaultInstance: OtaChangelogFetcher? = null

        fun getDefault(): OtaChangelogFetcher {
            return defaultInstance ?: synchronized(this) {
                defaultInstance ?: OtaChangelogFetcher(
                    OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(15, TimeUnit.SECONDS)
                        .fastFallback(true)
                        .build()
                ).also { defaultInstance = it }
            }
        }
    }
}
