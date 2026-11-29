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
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service for translating Chinese and non-English OTA changelog notes to English.
 */
@Singleton
class OtaTranslator @Inject constructor(
    private val httpClient: OkHttpClient
) {
    private val translationCache: MutableMap<String, String> = java.util.Collections.synchronizedMap(
        object : java.util.LinkedHashMap<String, String>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 100
        }
    )

    /**
     * Returns true if the text contains Chinese (CJK Unified Ideographs).
     */
    fun hasChinese(text: String): Boolean {
        return text.any { char ->
            val code = char.code
            (code in 0x4E00..0x9FFF) || (code in 0x3400..0x4DBF) || (code in 0x20000..0x2A6DF)
        }
    }

    /**
     * Translates the given text into English using the public translation endpoint.
     */
    suspend fun translateToEnglish(text: String): Result<String> = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext Result.success("")

        translationCache[text]?.let { return@withContext Result.success(it) }

        try {
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=en&dt=t"
            val formBody = FormBody.Builder()
                .add("q", text)
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36")
                .post(formBody)
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("Translation HTTP ${response.code}: ${response.message}"))
                }
                val rawJson = response.body.string()
                val jsonArray = JSONArray(rawJson)
                val sentencesArray = jsonArray.optJSONArray(0)
                    ?: return@withContext Result.failure(IOException("Invalid translation response structure"))

                val builder = StringBuilder()
                for (i in 0 until sentencesArray.length()) {
                    val sentenceObj = sentencesArray.optJSONArray(i)
                    val sentenceText = sentenceObj?.optString(0)
                    if (!sentenceText.isNullOrEmpty()) {
                        builder.append(sentenceText)
                    }
                }
                val translated = builder.toString().trim()
                if (translated.isNotBlank()) {
                    translationCache[text] = translated
                    Result.success(translated)
                } else {
                    Result.failure(IOException("Empty translation result"))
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
        private var defaultInstance: OtaTranslator? = null

        fun getDefault(): OtaTranslator {
            return defaultInstance ?: synchronized(this) {
                defaultInstance ?: OtaTranslator(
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

