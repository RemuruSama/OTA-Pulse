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

package com.abhinav.otapulse.ota.engine

import com.abhinav.otapulse.core.common.toDomain
import com.abhinav.otapulse.core.model.OtaRequest
import com.abhinav.otapulse.core.model.OtaUpdate
import com.abhinav.otapulse.core.network.Request
import com.abhinav.otapulse.ota.changelog.OtaChangelogFetcher
import com.abhinav.otapulse.ota.network.OtaApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OtaRepositoryImpl @Inject constructor(
    private val otaApi: OtaApi,
    private val changelogFetcher: OtaChangelogFetcher
) : OtaRepository {

    override suspend fun fetchOtaUpdate(request: OtaRequest): Result<List<OtaUpdate>> =
        withContext(Dispatchers.IO) {

            val requestHelper = Request(
                reqVersion = request.version,
                model = request.model,
                firmwareVersion = request.firmwareVersion,
                region = request.region,
                ruiVersion = request.ruiVersion,
                imei0 = request.imei0,
                beta = request.beta,
                deviceId = request.deviceId,
                nvIdentifier = request.nvIdentifier,
                imei1 = request.imei1,
                language = request.language,
                reqMode = request.reqMode,
                gray = request.gray,
                recruitId = request.recruitId,
                supportTaste = request.supportTaste
            )

            requestHelper.prepare()

            otaApi.executeOtaRequest(requestHelper)
                .map { components -> components.map { it.toDomain() } }
        }

    override suspend fun fetchChangelog(panelUrl: String): Result<String> =
        changelogFetcher.fetchChangelog(panelUrl)
}
