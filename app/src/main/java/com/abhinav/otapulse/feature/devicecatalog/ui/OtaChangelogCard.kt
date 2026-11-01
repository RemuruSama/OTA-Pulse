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

package com.abhinav.otapulse.feature.devicecatalog.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.method.LinkMovementMethod
import android.widget.TextView
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.abhinav.otapulse.R
import com.abhinav.otapulse.core.common.HapticType
import com.abhinav.otapulse.core.common.haptic
import com.abhinav.otapulse.core.model.OtaUpdate
import com.abhinav.otapulse.core.ui.components.OtaCard
import com.abhinav.otapulse.core.ui.components.WavyProgressIndicator
import com.abhinav.otapulse.ota.changelog.OtaChangelogFetcher
import com.abhinav.otapulse.ota.changelog.OtaChangelogParser
import com.abhinav.otapulse.ota.changelog.OtaTranslator
import io.noties.markwon.Markwon
import kotlinx.coroutines.launch

/**
 * Native Material 3 expandable card displaying official OTA release notes & changelog.
 * Parses remote HTML from [OtaUpdate.panelUrl] into structured Markdown via Markwon,
 * with fallbacks to [OtaUpdate.changelogText] when offline or unavailable.
 * Supports on-device Chinese-to-English translation.
 */
@Composable
fun OtaChangelogCard(
    ota: OtaUpdate,
    onViewFullWebpage: (String?) -> Unit,
    modifier: Modifier = Modifier,
    isExpanded: Boolean = true,
    onToggleExpand: () -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val markwon = remember(context) { Markwon.create(context) }

    var isLoading by remember(ota.panelUrl) { mutableStateOf(!ota.panelUrl.isNullOrBlank()) }
    var changelogMarkdown by remember(ota.panelUrl, ota.changelogText) {
        mutableStateOf(ota.changelogText?.let { OtaChangelogParser.parse(it) } ?: "")
    }

    // Translation states
    var isTranslated by remember(ota.panelUrl, ota.changelogText) { mutableStateOf(false) }
    var isTranslating by remember(ota.panelUrl, ota.changelogText) { mutableStateOf(false) }
    var translatedMarkdown by remember(ota.panelUrl, ota.changelogText) { mutableStateOf<String?>(null) }

    LaunchedEffect(ota.panelUrl) {
        val url = ota.panelUrl
        if (!url.isNullOrBlank()) {
            isLoading = true
            val result = OtaChangelogFetcher.getDefault().fetchChangelog(url)
            result.onSuccess { markdown ->
                changelogMarkdown = markdown
                isLoading = false
            }.onFailure {
                isLoading = false
                if (changelogMarkdown.isBlank()) {
                    changelogMarkdown = ota.changelogText?.let { OtaChangelogParser.parse(it) } ?: ""
                }
            }
        } else {
            isLoading = false
        }
    }

    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label = "changelog_arrow_rotation"
    )

    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val linkColor = MaterialTheme.colorScheme.primary.toArgb()

    val currentDisplayText = if (isTranslated && !translatedMarkdown.isNullOrBlank()) {
        translatedMarkdown!!
    } else {
        changelogMarkdown
    }

    val hasChinese = remember(changelogMarkdown) {
        OtaTranslator.getDefault().hasChinese(changelogMarkdown)
    }

    OtaCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header: Tap to toggle expand/collapse
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        view.haptic(HapticType.CLICK)
                        onToggleExpand()
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Notes,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = stringResource(R.string.label_release_notes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isTranslated) stringResource(R.string.btn_show_original) else stringResource(R.string.label_official_changelog),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!ota.panelUrl.isNullOrBlank()) {
                        IconButton(
                            onClick = {
                                view.haptic(HapticType.CLICK)
                                onViewFullWebpage(ota.panelUrl)
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = stringResource(R.string.btn_open_web_view),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            view.haptic(HapticType.CLICK)
                            onToggleExpand()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(arrowRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 14.dp)
                ) {
                    if (isLoading) {
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.loading_changelog),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (currentDisplayText.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        TextView(ctx).apply {
                                            setTextColor(textColor)
                                            setLinkTextColor(linkColor)
                                            textSize = 13.5f
                                            setLineSpacing(0f, 1.25f)
                                            movementMethod = LinkMovementMethod.getInstance()
                                        }
                                    },
                                    update = { tv ->
                                        tv.setTextColor(textColor)
                                        tv.setLinkTextColor(linkColor)
                                        markwon.setMarkdown(tv, currentDisplayText)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Translate button near Copy Changelog
                                    if (hasChinese || isTranslated) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isTranslated) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                            },
                                            modifier = Modifier.clickable(enabled = !isTranslating) {
                                                view.haptic(HapticType.CLICK)
                                                if (isTranslated) {
                                                    isTranslated = false
                                                } else if (!translatedMarkdown.isNullOrBlank()) {
                                                    isTranslated = true
                                                } else {
                                                    coroutineScope.launch {
                                                        isTranslating = true
                                                        val res = OtaTranslator.getDefault().translateToEnglish(changelogMarkdown)
                                                        res.onSuccess {
                                                            translatedMarkdown = it
                                                            isTranslated = true
                                                        }.onFailure {
                                                            Toast.makeText(context, R.string.toast_translation_failed, Toast.LENGTH_SHORT).show()
                                                        }
                                                        isTranslating = false
                                                    }
                                                }
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isTranslating) {
                                                    WavyProgressIndicator(
                                                        modifier = Modifier.size(12.dp),
                                                        strokeWidth = 1.5.dp,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        size = 12.dp
                                                    )
                                                } else {
                                                    Icon(
                                                        imageVector = if (isTranslated) Icons.Rounded.Restore else Icons.Rounded.Translate,
                                                        contentDescription = null,
                                                        tint = if (isTranslated) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                                Text(
                                                    text = when {
                                                        isTranslating -> stringResource(R.string.btn_translating)
                                                        isTranslated -> stringResource(R.string.btn_show_original)
                                                        else -> stringResource(R.string.btn_translate_en)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                    color = if (isTranslated) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    // Copy Changelog Button
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.clickable {
                                            view.haptic(HapticType.CLICK)
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Changelog", currentDisplayText))
                                            Toast.makeText(context, R.string.toast_changelog_copied, Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = stringResource(R.string.btn_copy_changelog),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.catalog_changelog_unavail),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
