package com.abhinav.otapulse.ota.network

import android.util.Log
import com.abhinav.otapulse.core.model.Device
import com.abhinav.otapulse.core.model.OtaError
import com.abhinav.otapulse.core.model.OtaUpdate
import com.abhinav.otapulse.core.model.RegionVariant
import com.abhinav.otapulse.core.network.NetworkComponent
import com.abhinav.otapulse.catalog.model.RegionData
import com.abhinav.otapulse.core.network.Data
import com.abhinav.otapulse.core.network.Request
import com.abhinav.otapulse.core.common.toDomain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OtaApi @Inject constructor(private val httpClient: OkHttpClient) {

    companion object {
        private const val TAG = "OtaApi"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    /**
     * Shared method that executes an OTA request and returns the parsed components.
     * This is the single source of truth for the HTTP → decrypt → parse pipeline.
     */
    suspend fun executeOtaRequest(request: Request): Result<List<NetworkComponent>> = withContext(Dispatchers.IO) {
        try {
            val payload = request.getPayload()

            Log.d(TAG, "Request URL: ${request.url}")

            val requestBody = payload.body.toRequestBody(JSON_MEDIA_TYPE)
            val okRequest = okhttp3.Request.Builder()
                .url(request.url)
                .post(requestBody)
                .apply { payload.headers.forEach { (key, value) -> addHeader(key, value) } }
                .build()

            val maxAttempts = 4
            var responseCode = 0
            var responseBody = ""
            for (attempt in 1..maxAttempts) {
                val result = httpClient.newCall(okRequest).execute().use { response ->
                    Pair(response.code, response.body.string())
                }
                responseCode = result.first
                responseBody = result.second
                if (responseCode != 429 || attempt == maxAttempts) break
                val backoffMs = 800L * attempt + (0L..400L).random()
                Log.w(TAG, "HTTP 429 rate-limited on ${request.url}, retrying attempt ${attempt + 1}/$maxAttempts in ${backoffMs}ms")
                kotlinx.coroutines.delay(backoffMs)
            }
            if (com.abhinav.otapulse.BuildConfig.DEBUG) {
                android.util.Log.d("RequestDebug", "Server Raw Response ($responseCode): $responseBody")
            }

            // Validate HTTP and JSON structure
            Request.validateResponse(responseCode, responseBody)

            val jsonResponse = JSONObject(responseBody)

            if (jsonResponse.has(request.responseContentKey)) {
                val decryptedContent = try {
                    request.decrypt(jsonResponse.getString(request.responseContentKey))
                } catch (e: OtaError) {
                    throw e
                } catch (e: Exception) {
                    throw OtaError.DecryptionError("Failed to decrypt response: ${e.message}")
                }
                val content = JSONObject(decryptedContent)

                // Check for server-side errors (e.g., "update check failed")
                Request.validateContent(content)

                val components = request.parseComponents(content)
                if (components.isNotEmpty()) {
                    Result.success(components)
                } else {
                    Result.failure(OtaError.EmptyResponse())
                }
            } else {
                Result.failure(OtaError.EmptyResponse("Response missing content key '${request.responseContentKey}'."))
            }
        } catch (e: OtaError) {
            Log.e(TAG, "OTA Fetch Failed: ${e.message}")
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "OTA Fetch Failed", e)
            Result.failure(OtaError.Unknown(e))
        }
    }

    suspend fun fetchOtaDetails(device: Device, variant: RegionVariant): Result<OtaUpdate> = withContext(Dispatchers.IO) {
        val regionInfo = RegionData.regions.find {
            it.displayName.equals(variant.displayName, ignoreCase = true) ||
            (variant.displayName.contains("Genshin", ignoreCase = true) && it.displayName == "Genshin Impact")
        }

        val regionIndex = if (regionInfo != null) {
            Data.getServerId(regionInfo.serverCode)
        } else {
            Data.getServerId(variant.region)
        }

        val nvIdentifier = variant.nvId ?: regionInfo?.nvid

        Log.d(TAG, "Fetching OTA: Model=${variant.productName}, Region=${variant.region} (Index=$regionIndex, NV=$nvIdentifier)")

        val resolvedReqMode = variant.reqMode?.takeIf { it.isNotBlank() } ?: "manual"

        val request = Request(
            reqVersion = if (device.ruiVersion == 1) 1 else 2,
            model = variant.productName,
            firmwareVersion = variant.firmwareVersion,
            region = regionIndex,
            ruiVersion = device.ruiVersion,
            imei0 = device.imei,
            beta = device.beta,
            nvIdentifier = nvIdentifier,
            language = variant.language,
            reqMode = resolvedReqMode,
            gray = variant.gray,
            recruitId = variant.recruitId,
            supportTaste = device.beta || resolvedReqMode.equals("taste", ignoreCase = true)
        )

        request.prepare()

        // Delegate to shared method
        val componentsResult = executeOtaRequest(request)
        componentsResult.map { components ->
            components.first().toDomain()
        }
    }
}

