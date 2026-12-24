package com.abhinav.otapulse.core.network

import com.abhinav.otapulse.core.common.Crypto
import com.abhinav.otapulse.core.model.OtaError
import org.json.JSONException
import org.json.JSONObject

data class RequestPayload(val body: String, val headers: Map<String, String>)

/**
 * Refactored Request class to handle OTA protocol logic.
 * Adapted for ColorOS 17 / Android 17 JSON structure (and legacy ColorOS/RUI).
 */
class Request(
    private val reqVersion: Int,
    private val model: String,
    private val firmwareVersion: String,
    private val region: Int,
    private val ruiVersion: Int,
    private val imei0: String?,
    private val beta: Boolean,
    private val deviceId: String? = null,
    private val nvIdentifier: String? = null,
    private val imei1: String? = null,
    private val language: String? = "en-EN",
    private val reqMode: String? = "manual",
    private val gray: Int = 0,
    private val recruitId: String? = null,
    private val supportTaste: Boolean = false
) {
    private val properties: MutableMap<String, Any> = mutableMapOf()
    private var v2SymmetricKey: String? = null
    lateinit var responseContentKey: String private set
    lateinit var url: String private set

    init {
        initializeProperties()
    }

    private fun initializeProperties() {
        properties["model"] = model
        properties["productName"] = model
        properties["otaVersion"] = firmwareVersion
        properties["rui_version"] = ruiVersion
        properties["region"] = region
        properties["imei"] = imei0 ?: Data.defaultBody["imei"]!!
        properties["imei1"] = imei1 ?: Data.defaultBody["imei1"]!!
        val otaPrefix = firmwareVersion.split("_").take(2).joinToString("_")
        properties["otaPrefix"] = otaPrefix
        properties["romVersion"] = otaPrefix
        properties["nvId"] = nvIdentifier ?: "0"
        properties["language"] = language ?: "en-EN"
        properties["gray"] = gray.toString()
        properties["reqMode"] = reqMode ?: "manual"

        val idToHash = deviceId ?: imei0 ?: Data.defaultHeaders["deviceId"]!!
        properties["deviceId"] = Crypto.sha256(idToHash)

        if (ruiVersion == 1) properties["version"] = "2"
    }

    fun prepare() {
        val region = properties["region"] as Int
        val ruiVersion = properties["rui_version"] as Int
        val nvId = properties["nvId"] as String
        val regionStr = when (region) { 1 -> "CN" 2 -> "IN" 3 -> "EU" else -> "GL" }

        properties["trackRegion"] = regionStr
        properties["uRegion"] = regionStr

        if (region == 1 && properties["language"] == "en-EN") {
            properties["language"] = "zh-CN"
        }

        properties["nvCarrier"] = resolveNvCarrier(nvId, region)

        // Android & ColorOS Version Calculation
        // Supports unified RUI generation numbers (e.g. 7 = ColorOS 17, 6 = ColorOS 16)
        // and direct ColorOS versions (e.g. 17 = ColorOS 17, 16 = ColorOS 16).
        // On Android 17 / ColorOS 17, realme UI and OxygenOS merge into base ColorOS,
        // so all supported devices query as unified ColorOS (isRealme = "0").
        val (androidVer, cosVer) = when {
            ruiVersion >= 11 -> ruiVersion to ruiVersion
            ruiVersion >= 6 -> 10 + ruiVersion to 10 + ruiVersion
            ruiVersion == 1 -> 10 to 7
            else -> 10 + ruiVersion - 1 to 11 + ruiVersion - 2
        }
        properties["androidVersion"] = if (androidVer >= 17) "Android $androidVer" else "Android${androidVer}.0"
        properties["colorOSVersion"] = if (cosVer >= 17) "ColorOS $cosVer.0" else "ColorOS$cosVer"

        // On Android 17 (ColorOS 17+), realme & OxygenOS merge into base ColorOS with no separate brand flag
        properties["isRealme"] = if (cosVer >= 17) "0" else if (model.contains("RMX", ignoreCase = true)) "1" else "0"
        properties["time"] = System.currentTimeMillis().toString()

        url = resolveUrl(ruiVersion, region)
        responseContentKey = if (reqVersion == 2 && ruiVersion >= 2) "body" else "params"
        val isTasteQuery = supportTaste || beta || (reqMode?.equals("taste", ignoreCase = true) == true)
        try {
            android.util.Log.d("RequestDebug", "Prepared Request -> url: $url, model: $model, firmwareVersion: $firmwareVersion, region: $region, ruiVersion: $ruiVersion, nvId: $nvId, nvCarrier: ${properties["nvCarrier"]}, reqMode: ${properties["reqMode"]}, otaPrefix: ${properties["otaPrefix"]}, supportDLTaste: ${if (isTasteQuery) "1" else "0"}, recruitId: ${recruitId?.trim().orEmpty()}")
        } catch (e: Exception) {
            try {
                android.util.Log.w("Request", "Failed to output request debug log", e)
            } catch (_: Throwable) {}
        }
    }

    private fun resolveNvCarrier(nvId: String, region: Int): String {
        val trimmed = nvId.trim()
        if (trimmed.isBlank() || trimmed == "0") {
            return when (region) {
                1 -> "10010111"
                3 -> "01000100"
                else -> "00011011"
            }
        }
        // Convert hex NV identifier format (e.g. "NV1B", "NV44") to 8-bit binary carrier string
        // (e.g. "00011011", "01000100"). Sending literal "NV1B" causes server HTTP 200 / responseCode 500.
        if (trimmed.startsWith("NV", ignoreCase = true) && trimmed.length >= 3) {
            val hexPart = trimmed.substring(2)
            val decimal = hexPart.toIntOrNull(16)
            if (decimal != null) {
                return decimal.toString(2).padStart(8, '0')
            }
        }
        return trimmed
    }

    private fun resolveUrl(ruiVersion: Int, region: Int): String {
        return when {
            ruiVersion >= 2 && reqVersion == 2 -> Data.serverParams.getValue(region).serverURL
            else -> Data.urls.getValue(minOf(ruiVersion, 2)).getValue(region)
        }
    }

    fun buildRequestBodyMap(): MutableMap<String, Any> {
        val rawBody: MutableMap<String, Any> = Data.defaultBody.toMutableMap()
        properties.forEach { (key, value) ->
            if (rawBody.containsKey(key)) rawBody[key] = value.toString()
        }
        val isTasteQuery = supportTaste || beta || (reqMode?.equals("taste", ignoreCase = true) == true)
        // On ColorOS 17 / PC /update/v3, body "mode"="1" corresponds to internal QA mode (sys.ota.checkmode=1)
        // and returns responseCode 2426 on public Early Access / RC builds. Early Access / RC uses
        // header mode="taste" + supportDLTaste="1" with body mode="0".
        if (beta && !isTasteQuery) rawBody["mode"] = "1"
        if (isTasteQuery) {
            rawBody["supportDLTaste"] = "1"
            rawBody["canUpgVer"] = Data.DEFAULT_CAN_UPG_VER
            rawBody["h5LinkVersion"] = Data.DEFAULT_H5_LINK_VERSION
        }
        val trimmedRecruitId = recruitId?.trim()
        if (!trimmedRecruitId.isNullOrEmpty()) {
            rawBody["recruitId"] = trimmedRecruitId
        }
        return rawBody
    }

    fun getPayload(): RequestPayload {
        val rawBody = buildRequestBodyMap()

        val bodyJson = JSONObject(rawBody as Map<*, *>)
        val headers = buildHeaders()
        val bodyString: String

        if (reqVersion == 2 && properties["rui_version"] as Int >= 2) {
            val (cipher, key, iv) = Crypto.encryptCtrV2(bodyJson.toString())
            this.v2SymmetricKey = key

            val paramsObject = JSONObject(mapOf("cipher" to cipher, "iv" to iv))
            bodyString = JSONObject(mapOf("params" to paramsObject.toString())).toString()

            val region = properties["region"] as Int
            val serverConfig = Data.serverParams.getValue(region)
            val protectedKey = Crypto.generateProtectedKey(key, serverConfig.pubKey)

            val time = (properties["time"] as String).toLong()
            val version = (time + 86400 * 1000).toString()

            val protectedKeyHeader = JSONObject(mapOf(
                "SCENE_1" to mapOf(
                    "protectedKey" to protectedKey,
                    "version" to version,
                    "negotiationVersion" to serverConfig.negotiationVersion
                )
            ))
            headers["protectedKey"] = protectedKeyHeader.toString()
        } else {
            val cipher = if (properties["rui_version"] == 1) {
                Crypto.encryptEcb(bodyJson.toString())
            } else {
                Crypto.encryptCtrV1(bodyJson.toString())
            }
            bodyString = JSONObject(mapOf("params" to cipher)).toString()
        }
        return RequestPayload(body = bodyString, headers = headers)
    }

    fun decrypt(responseBody: String): String {
        return try {
            when {
                reqVersion == 2 && properties["rui_version"] as Int >= 2 -> {
                    val key = v2SymmetricKey
                        ?: error("decrypt() called before getPayload(); v2SymmetricKey is unset")
                    val bodyObject = JSONObject(responseBody)
                    val cipher = bodyObject.optString("cipher")
                    val iv = bodyObject.optString("iv")
                    if (cipher.isBlank() || iv.isBlank()) {
                        throw OtaError.DecryptionError("Response missing cipher or iv")
                    }
                    Crypto.decryptCtrV2(cipher, key, iv)
                }
                properties["rui_version"] == 1 -> Crypto.decryptEcb(responseBody)
                else -> Crypto.decryptCtrV1(responseBody)
            }
        } catch (e: OtaError) {
            throw e
        } catch (e: Exception) {
            throw OtaError.DecryptionError("Failed to decrypt response: ${e.message}")
        }
    }

    fun parseComponents(content: JSONObject): List<NetworkComponent> {
        val componentsList = mutableListOf<NetworkComponent>()
        val rawJson = content.toString(2)

        // Adaptive Parsing: Check if the useful content is wrapped inside a "body" object
        val dataRoot = if (content.has("body")) content.optJSONObject("body") ?: content else content

        val componentsArray = dataRoot.optJSONArray("components") ?: return emptyList()

        for (i in 0 until componentsArray.length()) {
            val componentObject = componentsArray.optJSONObject(i) ?: continue
            val componentPackets = componentObject.optJSONObject("componentPackets") ?: JSONObject()
            val vabInfo = componentPackets.optJSONObject("vabInfo")?.optJSONObject("data")

            val headerMap = extractHeaderMap(vabInfo)

            // Description parsing logic
            val descriptionObj = dataRoot.optJSONObject("description")
            val changelogUrl = descriptionObj?.optString("panelUrl") ?: ""
            val h5Url = descriptionObj?.optString("url") ?: ""

            // Clean URLs by aggressively filtering out ANY whitespace character (spaces, tabs, newlines, unicode spaces)
            val cleanManualUrl = componentPackets.optString("manualUrl").filter { !it.isWhitespace() }
            val cleanUrl = componentPackets.optString("url").filter { !it.isWhitespace() }
            val cleanPanelUrl = changelogUrl.filter { !it.isWhitespace() }
            val cleanH5Url = h5Url.filter { !it.isWhitespace() }

            val opexObj = dataRoot.optJSONObject("opex")
            val opexVersionName = opexObj?.optString("opexVersionName")?.takeIf { it.isNotEmpty() }
            val opexContent = opexObj?.optString("content")?.takeIf { it.isNotEmpty() }
            val opexTitle = opexObj?.optString("title")?.takeIf { it.isNotEmpty() }
            val firstTitle = descriptionObj?.optString("firstTitle")?.takeIf { it.isNotEmpty() }
            val descContent = descriptionObj?.optString("content")?.takeIf { it.isNotEmpty() }
                ?: descriptionObj?.optJSONObject("opex")?.optString("content")?.takeIf { it.isNotEmpty() }
                ?: dataRoot.optString("change_log").takeIf { it.isNotEmpty() }
                ?: dataRoot.optString("changelog").takeIf { it.isNotEmpty() }
            val changelogText = descContent ?: opexContent ?: firstTitle
            val androidApiLevel = dataRoot.optString("androidApiLevel").takeIf { it.isNotEmpty() }
            val versionCode = dataRoot.optLong("versionCode", 0L).takeIf { it > 0 }
            val upgradeTips = dataRoot.optString("upgradeTips").takeIf { it.isNotEmpty() }
            val secLevel = dataRoot.optString("secLevel").takeIf { it.isNotEmpty() }
            val componentAssembleType = if (dataRoot.has("componentAssembleType")) dataRoot.optBoolean("componentAssembleType") else null
            val oplusUpdateEngineVerifyDisable = headerMap["oplus_update_engine_verify_disable"]

            componentsList.add(
                NetworkComponent(
                    componentId = componentObject.optString("componentId"),
                    componentName = componentObject.optString("componentName"),
                    componentVersion = componentObject.optString("componentVersion"),
                    size = componentPackets.optString("size"),
                    manualUrl = cleanManualUrl,
                    url = cleanUrl,
                    md5 = componentPackets.optString("md5"),
                    otaStreamingProperty = vabInfo?.optString("otaStreamingProperty"),
                    vabPackageHash = vabInfo?.optString("vab_package_hash"),
                    extraParams = vabInfo?.optString("extra_params"),
                    fileHash = headerMap["FILE_HASH"],
                    fileSize = headerMap["FILE_SIZE"],
                    metadataHash = headerMap["METADATA_HASH"],
                    metadataSize = headerMap["METADATA_SIZE"],
                    androidVersion = headerMap["android_version"],
                    oplusRomVersion = headerMap["oplus_rom_version"],
                    securityPatch = headerMap["security_patch"] ?: dataRoot.optString("securityPatch").takeIf { it.isNotEmpty() },
                    securityPatchVendor = headerMap["security_patch_vendor"] ?: dataRoot.optString("securityPatchVendor").takeIf { it.isNotEmpty() } ?: headerMap["security_patch"] ?: dataRoot.optString("securityPatch").takeIf { it.isNotEmpty() },
                    versionTypeId = dataRoot.optString("versionTypeId"),
                    versionName = dataRoot.optString("versionName"),
                    // New fields from latest JSON
                    realVersionName = dataRoot.optString("realVersionName"),
                    publishedTime = dataRoot.optLong("publishedTime", 0),
                    status = dataRoot.optString("status"),
                    // Existing fields
                    realAndroidVersion = dataRoot.optString("realAndroidVersion").takeIf { it.isNotEmpty() } ?: dataRoot.optString("androidVersion").takeIf { it.isNotEmpty() },
                    realOsVersion = dataRoot.optString("realOsVersion").takeIf { it.isNotEmpty() } ?: dataRoot.optString("osVersion").takeIf { it.isNotEmpty() },
                    osVersion = dataRoot.optString("osVersion"),
                    colorOSVersion = dataRoot.optString("colorOSVersion"),
                    panelUrl = cleanPanelUrl,
                    realOtaVersion = dataRoot.optString("realOtaVersion").takeIf { it.isNotEmpty() } ?: dataRoot.optString("otaVersion").takeIf { it.isNotEmpty() },
                    rawJson = rawJson,
                    nvId16 = dataRoot.optString("nvId16").takeIf { it.isNotEmpty() },
                    packetId = componentPackets.optString("id").takeIf { it.isNotEmpty() },
                    packetType = componentPackets.optString("type").takeIf { it.isNotEmpty() },
                    forbidOtaLocalUpdate = headerMap["forbid_ota_local_update"],
                    otaRootOrDebug = headerMap["ota_root_or_debug"],
                    otaTargetVersion = headerMap["ota_target_version"],
                    oplusSeparateSoft = headerMap["oplus_separate_soft"],
                    descriptionUrl = cleanH5Url.takeIf { it.isNotEmpty() },
                    nightUpdateLimit = dataRoot.optString("nightUpdateLimit").takeIf { it.isNotEmpty() },
                    versionTypeH5 = dataRoot.optString("versionTypeH5").takeIf { it.isNotEmpty() },
                    androidApiLevel = androidApiLevel,
                    versionCode = versionCode,
                    upgradeTips = upgradeTips,
                    secLevel = secLevel,
                    componentAssembleType = componentAssembleType,
                    firstTitle = firstTitle,
                    opexVersionName = opexVersionName,
                    opexContent = opexContent,
                    opexTitle = opexTitle,
                    oplusUpdateEngineVerifyDisable = oplusUpdateEngineVerifyDisable,
                    changelogText = changelogText
                )
            )
            if (componentsList.isNotEmpty()) {
                val first = componentsList.first()
                try {
                    android.util.Log.d("RequestDebug", "Parsed OTA -> realOtaVersion: ${first.realOtaVersion}, realVersionName: ${first.realVersionName}, versionTypeId: ${first.versionTypeId}, status: ${first.status}")
                } catch (_: Throwable) {}
            }
        }
        return componentsList
    }

    private fun extractHeaderMap(vabInfo: JSONObject?): Map<String, String> {
        val headerMap = mutableMapOf<String, String>()
        vabInfo?.optJSONArray("header")?.let { array ->
            for (j in 0 until array.length()) {
                val entry = array.getString(j)
                // Use indexOf instead of split so values containing '=' (e.g. Base64
                // padding or date strings like "2025-04=01") are never truncated.
                val eqIdx = entry.indexOf('=')
                if (eqIdx > 0) {
                    val key = entry.substring(0, eqIdx)
                    val value = entry.substring(eqIdx + 1)
                    headerMap[key] = value
                }
            }
        }
        return headerMap
    }

    private fun buildHeaders(): MutableMap<String, String> {
        val headers = Data.defaultHeaders.toMutableMap()
        properties.forEach { (key, value) ->
            if (headers.containsKey(key)) headers[key] = value.toString()
        }
        if (reqVersion == 2) headers["version"] = "2"
        // Override header 'mode' with reqMode (e.g. "manual", "client_auto", "server_auto", "taste")
        headers["mode"] = (reqMode ?: "manual")
        return headers
    }

    companion object {
        fun validateResponse(responseCode: Int, responseBody: String) {
            if (responseCode != 200) throw OtaError.NetworkError(responseCode, "HTTP Error: $responseCode. Body: $responseBody")
            try {
                val json = JSONObject(responseBody)
                // Check outer body if it exists, or root
                val toCheck = if (json.has("body") && json.optJSONObject("body") != null) {
                    json.getJSONObject("body")
                } else {
                    json
                }

                val serverCode = toCheck.optInt("responseCode", 200)
                if (serverCode != 200) {
                    val errMsg = toCheck.optString("errMsg", "Unknown server error")
                    if (serverCode == Data.RESPONSE_CODE_NO_UPDATE) {
                        throw OtaError.EmptyResponse("No newer OTA build available (2004).")
                    }
                    if (serverCode == Data.RESPONSE_CODE_TASTE_LIMIT) {
                        throw OtaError.TasteLimitReached(serverCode, errMsg.ifBlank { "Early Access / Release Candidate quota reached." })
                    }
                    throw OtaError.ServerError(serverCode, errMsg)
                }
            } catch (e: OtaError) {
                throw e
            } catch (e: JSONException) {
                throw OtaError.ServerError(responseCode, "Server returned non-JSON response: $responseBody")
            }
        }

        fun validateContent(content: JSONObject) {
            val toCheck = if (content.has("body")) content.getJSONObject("body") else content
            if (toCheck.has("checkFailReason") && toCheck.get("checkFailReason") != JSONObject.NULL) {
                throw OtaError.UpdateCheckFailed(toCheck.getString("checkFailReason"))
            }
        }
    }
}

