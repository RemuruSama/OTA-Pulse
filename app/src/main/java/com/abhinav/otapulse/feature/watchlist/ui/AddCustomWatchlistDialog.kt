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

package com.abhinav.otapulse.feature.watchlist.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abhinav.otapulse.R
import com.abhinav.otapulse.catalog.model.RegionData
import com.abhinav.otapulse.core.common.DeviceUtils
import com.abhinav.otapulse.core.common.HapticType
import com.abhinav.otapulse.core.common.haptic
import com.abhinav.otapulse.core.ui.ApplyDialogBlurEffect
import com.abhinav.otapulse.core.ui.components.OtaCard
import com.abhinav.otapulse.core.ui.components.OtaOutlinedButton
import com.abhinav.otapulse.core.ui.components.OtaPrimaryButton
import com.abhinav.otapulse.core.ui.components.OtaSwitch
import com.abhinav.otapulse.core.ui.components.OtaTextField
import com.abhinav.otapulse.core.ui.components.OtaTonalButton
import com.abhinav.otapulse.core.ui.theme.OtaPulseTheme

/**
 * Full-featured Add Custom Device bottom sheet for Device Watchlist.
 * Adapts the exact input architecture and full-scan matrix options from ManualQueryScreen:
 * - Hardware Identification (Model, Name, Auto-Fill)
 * - Firmware Matrix (Target Region, Branch Letter, Endpoint Server, Request Mode, Gray Channel, RUI version)
 * - Advanced Configuration Accordion (NV ID, IMEI, Beta channel, Language code)
 * - Always triggers predefined full scan across all branches, servers, and modes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCustomWatchlistDialog(
    onDismiss: () -> Unit,
    onAddDevice: (
        productModel: String,
        productName: String,
        region: String,
        versionLetter: String,
        server: String,
        ruiVersion: Int,
        nvId: String?,
        imei: String,
        beta: Boolean,
        language: String,
        reqMode: String,
        gray: Int
    ) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Form inputs (mirroring ManualQueryScreen)
    var productModel by remember { mutableStateOf("") }
    var productName by remember { mutableStateOf("") }
    var ruiVersion by remember { mutableStateOf("7") }
    var region by remember { mutableStateOf("IN") }
    var versionLetter by remember { mutableStateOf("A") }
    var server by remember { mutableStateOf("GL") }

    // Advanced inputs
    var showAdvanced by remember { mutableStateOf(false) }
    var imei by remember { mutableStateOf("0") }
    var beta by remember { mutableStateOf(false) }
    var nvId by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("en-EN") }
    var reqMode by remember { mutableStateOf("manual") }
    var gray by remember { mutableStateOf("0") }

    val regionOptions = remember { RegionData.regions.map { it.displayName } }
    val letterOptions = listOf("A", "C", "F", "H", "J")
    val serverOptions = listOf("GL", "CN", "IN", "EU")
    val languageOptions = listOf("en-EN", "zh-CN", "ru-RU", "hi-IN", "es-ES")
    val reqModeOptions = listOf("manual", "server_auto", "client_auto", "taste")
    val grayOptions = listOf("0", "1")
    val ruiOptions = listOf("4", "5", "6", "7")

    val isValid = productModel.isNotBlank() && region.isNotBlank()

    val isHolo = OtaPulseTheme.holographicConfig.isEnabled
    val containerColor = if (isHolo) {
        OtaPulseTheme.extendedColors.glassPanel
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = containerColor,
        shape = MaterialTheme.shapes.extraLarge,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        properties = ModalBottomSheetDefaults.properties
    ) {
        ApplyDialogBlurEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.watchlist_add_custom_device),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Predefined Full Scan Monitor Matrix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Auto-Fill Action Button
            OtaTonalButton(
                text = stringResource(R.string.manual_autofill_title),
                icon = Icons.Rounded.AutoFixHigh,
                onClick = {
                    view.haptic(HapticType.CLICK)
                    val model = DeviceUtils.getSystemProperty("ro.product.model")
                    val name = DeviceUtils.getSystemProperty("ro.product.name")
                    val nvIdProp = DeviceUtils.getSystemProperty("ro.build.oplus_nv_id")
                    val letterProp = DeviceUtils.getOtaVersionLetter()

                    if (model.isNotBlank()) productModel = model
                    if (name.isNotBlank()) productName = name
                    if (nvIdProp.isNotBlank()) nvId = nvIdProp
                    if (letterProp.isNotBlank()) versionLetter = letterProp

                    if (name.isNotBlank()) {
                        val foundRegion = when {
                            name.endsWith("EEA", ignoreCase = true) -> RegionData.regions.find { it.displayName == "EU" }
                            name.endsWith("RU", ignoreCase = true) -> RegionData.regions.find { it.displayName == "RU" }
                            name.endsWith("IN", ignoreCase = true) -> RegionData.regions.find { it.displayName == "IN" }
                            name.endsWith("CN", ignoreCase = true) -> RegionData.regions.find { it.displayName == "CN" }
                            else -> RegionData.regions.find { name.endsWith(it.displayName, ignoreCase = true) }
                        }
                        if (foundRegion != null) {
                            region = foundRegion.displayName
                            if (serverOptions.contains(foundRegion.serverCode)) {
                                server = foundRegion.serverCode
                            }
                        }
                    }
                    Toast.makeText(context, context.getString(R.string.toast_device_details_fetched), Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            )

            // 3. Hardware Identification Card
            OtaCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SectionHeader(
                        title = stringResource(R.string.manual_hw_id_title),
                        icon = Icons.Rounded.Smartphone
                    )

                    OtaTextField(
                        value = productModel,
                        onValueChange = { productModel = it.uppercase().trim() },
                        label = { Text(stringResource(R.string.product_model_label)) },
                        placeholder = { Text(stringResource(R.string.manual_model_placeholder)) },
                        showPaste = true,
                        showClear = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Next
                        )
                    )

                    OtaTextField(
                        value = productName,
                        onValueChange = { productName = it },
                        label = { Text(stringResource(R.string.product_name_label)) },
                        placeholder = { Text(stringResource(R.string.manual_region_placeholder)) },
                        showPaste = true,
                        showClear = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done
                        )
                    )
                }
            }

            // 4. Firmware Matrix Card (Choice Pills matching Manual Query)
            OtaCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SectionHeader(
                        title = stringResource(R.string.manual_target_region_title),
                        icon = Icons.Rounded.Public
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        regionOptions.forEach { opt ->
                            ChoicePill(
                                text = opt,
                                selected = region.equals(opt, ignoreCase = true),
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    region = opt
                                    val found = RegionData.regions.find { it.displayName.equals(opt, ignoreCase = true) }
                                    if (found != null && serverOptions.contains(found.serverCode)) {
                                        server = found.serverCode
                                    }
                                }
                            )
                        }
                    }

                    SectionHeader(
                        title = stringResource(R.string.manual_branch_prefix_title),
                        icon = Icons.Rounded.Info
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        letterOptions.forEach { opt ->
                            ChoicePill(
                                text = opt,
                                selected = versionLetter == opt,
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    versionLetter = opt
                                }
                            )
                        }
                    }

                    SectionHeader(
                        title = stringResource(R.string.manual_endpoint_title),
                        icon = Icons.Rounded.Dns
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        serverOptions.forEach { opt ->
                            ChoicePill(
                                text = opt,
                                selected = server == opt,
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    server = opt
                                }
                            )
                        }
                    }

                    SectionHeader(
                        title = stringResource(R.string.manual_req_mode_title),
                        icon = Icons.Rounded.Tune
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        reqModeOptions.forEach { opt ->
                            ChoicePill(
                                text = opt,
                                selected = reqMode == opt,
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    reqMode = opt
                                }
                            )
                        }
                    }

                    SectionHeader(
                        title = stringResource(R.string.manual_gray_channel_title),
                        icon = Icons.Rounded.Info
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        grayOptions.forEach { opt ->
                            ChoicePill(
                                text = if (opt == "0") "Standard (0)" else "Gray Channel ($opt)",
                                selected = gray == opt,
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    gray = opt
                                }
                            )
                        }
                    }

                    SectionHeader(
                        title = "Realme UI / ColorOS Version",
                        icon = Icons.Rounded.Layers
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ruiOptions.forEach { opt ->
                            ChoicePill(
                                text = "UI $opt",
                                selected = ruiVersion == opt,
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    ruiVersion = opt
                                }
                            )
                        }
                    }
                }
            }

            // 5. Advanced Parameters Accordion Card
            OtaCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                view.haptic(HapticType.CLICK)
                                showAdvanced = !showAdvanced
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Advanced Parameters",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "NV ID, Carrier Override, Beta & Release Channels",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(
                        visible = showAdvanced,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )

                            OtaTextField(
                                value = nvId,
                                onValueChange = { nvId = it.trim() },
                                label = { Text(stringResource(R.string.manual_nv_carrier_label)) },
                                placeholder = { Text(stringResource(R.string.manual_nv_placeholder)) }
                            )

                            OtaTextField(
                                value = imei,
                                onValueChange = { imei = it.trim() },
                                label = { Text(stringResource(R.string.manual_imei_override_label)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )

                            // Beta Channel Switch Surface
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 12.dp)
                                    ) {
                                        Text(
                                            text = "Beta & Early Access Channel",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Target preview OTA servers when available",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OtaSwitch(
                                        checked = beta,
                                        onCheckedChange = {
                                            view.haptic(HapticType.CLICK)
                                            beta = it
                                        }
                                    )
                                }
                            }

                            Text(
                                text = stringResource(R.string.manual_lang_code_label),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                languageOptions.forEach { opt ->
                                    ChoicePill(
                                        text = opt,
                                        selected = language == opt,
                                        onClick = {
                                            view.haptic(HapticType.CLICK)
                                            language = opt
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Predefined Full Scan Note Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Predefined Full Scan automatically sweeps across all 5 branch prefix letters (A, C, F, H, J), all 4 server endpoints (GL, CN, IN, EU), and all 4 request modes (80 checks) to discover any hidden or staged builds.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 7. Action Buttons (Cancel / Add & Full Scan)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OtaOutlinedButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = {
                        view.haptic(HapticType.CLICK)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                )

                OtaPrimaryButton(
                    text = stringResource(R.string.watchlist_add_and_scan_btn),
                    icon = Icons.Rounded.Speed,
                    enabled = isValid,
                    onClick = {
                        if (isValid) {
                            view.haptic(HapticType.CLICK)
                            val effectiveName = productName.trim().ifBlank { productModel.trim() }
                            onAddDevice(
                                productModel.trim(),
                                effectiveName,
                                region.trim(),
                                versionLetter.trim(),
                                server.trim(),
                                ruiVersion.toIntOrNull() ?: 7,
                                nvId.trim().ifBlank { null },
                                imei.trim().ifBlank { "0" },
                                beta,
                                language.trim().ifBlank { "en-EN" },
                                reqMode.trim().ifBlank { "manual" },
                                gray.toIntOrNull() ?: 0
                            )
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ChoicePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

