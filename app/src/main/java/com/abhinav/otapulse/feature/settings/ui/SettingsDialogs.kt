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

package com.abhinav.otapulse.feature.settings.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import java.util.Calendar
import com.abhinav.otapulse.core.ui.components.OtaDialog
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import com.abhinav.otapulse.R
import com.abhinav.otapulse.core.ui.ApplyDialogBlurEffect
import com.abhinav.otapulse.core.common.LocaleHelper
import com.abhinav.otapulse.core.common.openExternalBrowser
import com.abhinav.otapulse.core.common.HapticType
import com.abhinav.otapulse.core.common.haptic
import com.abhinav.otapulse.core.ui.components.OtaOutlinedButton
import com.abhinav.otapulse.core.ui.components.OtaPrimaryButton
import com.abhinav.otapulse.core.ui.components.OtaTonalButton
import com.abhinav.otapulse.core.ui.theme.OtaPulseTheme
import androidx.compose.ui.res.stringResource

@Composable
fun LanguageSelectionDialog(
    onDismiss: () -> Unit,
    onLanguageSelected: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val currentLocaleTag = LocaleHelper.getSelectedLocale(context)

    val languages = linkedMapOf(
        "system" to context.getString(R.string.language_option_system),
        "ar"    to context.getString(R.string.lang_ar),
        "bn"    to context.getString(R.string.lang_bn),
        "zh"    to context.getString(R.string.lang_zh),
        "zh-TW" to context.getString(R.string.lang_zh_TW),
        "fr"    to context.getString(R.string.lang_fr),
        "de"    to context.getString(R.string.lang_de),
        "hi"    to context.getString(R.string.lang_hi),
        "id"    to context.getString(R.string.lang_id),
        "it"    to context.getString(R.string.lang_it),
        "ja"    to context.getString(R.string.lang_ja),
        "ms"    to context.getString(R.string.lang_ms),
        "pt-BR" to context.getString(R.string.lang_pt_BR),
        "pt-PT" to context.getString(R.string.lang_pt_PT),
        "ru"    to context.getString(R.string.lang_ru),
        "es"    to context.getString(R.string.lang_es),
        "fil"   to context.getString(R.string.lang_fil),
        "th"    to context.getString(R.string.lang_th),
        "tr"    to context.getString(R.string.lang_tr),
        "ur"    to context.getString(R.string.lang_ur),
        "vi"    to context.getString(R.string.lang_vi)
    )

    val isHolo = OtaPulseTheme.holographicConfig.isEnabled
    val containerColor = if (isHolo) OtaPulseTheme.extendedColors.glassPanel else AlertDialogDefaults.containerColor

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = containerColor,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = context.getString(R.string.settings_app_language),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                items(languages.entries.toList()) { entry ->
                    val isSelected = entry.key == currentLocaleTag
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onLanguageSelected(entry.key)
                                onDismiss()
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = {
                                onLanguageSelected(entry.key)
                                onDismiss()
                            }
                        )
                        Text(
                            text = entry.value,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            ApplyDialogBlurEffect()
            TextButton(onClick = onDismiss) {
                Text(
                    text = context.getString(R.string.cancel),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    )
}

enum class ClockPickerMode { HOUR, MINUTE }

@Composable
fun CheckIntervalDialog(
    currentHours: Long,
    onDismiss: () -> Unit,
    onIntervalSelected: (Long) -> Unit
) {
    CheckIntervalDialog(
        currentHours = currentHours,
        currentMinutes = 0L,
        onDismiss = onDismiss,
        onIntervalSelected = { hours, _ -> onIntervalSelected(hours) }
    )
}

@Composable
fun CheckIntervalDialog(
    currentHours: Long,
    currentMinutes: Long = 0L,
    onDismiss: () -> Unit,
    onIntervalSelected: (hours: Long, minutes: Long) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    var selectedHours by remember(currentHours) { mutableLongStateOf(currentHours) }
    var selectedMinutes by remember(currentMinutes) { mutableLongStateOf(currentMinutes) }
    var activeMode by remember { mutableStateOf(ClockPickerMode.HOUR) }

    // Live continuous second hand tracker (30fps smooth sweep)
    var currentSecond by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val sec = cal.get(Calendar.SECOND)
            val millis = cal.get(Calendar.MILLISECOND)
            currentSecond = sec + (millis / 1000f)
            delay(32)
        }
    }

    val isHolo = OtaPulseTheme.holographicConfig.isEnabled
    val containerColor = if (isHolo) OtaPulseTheme.extendedColors.glassPanel else MaterialTheme.colorScheme.surfaceContainerHigh

    // Target angle for the hour hand (12-hour clock layout: 30° per hour)
    val targetHourAngle = remember(selectedHours) {
        val h = if (selectedHours >= 24L) 12f else (selectedHours % 12).toFloat()
        h * 30f // 12 -> 360/0°, 1 -> 30°, 3 -> 90°, 6 -> 180°, etc.
    }

    // Target angle for the minute hand (60 minutes = 360°, 6° per minute)
    val targetMinuteAngle = remember(selectedMinutes) {
        (selectedMinutes % 60).toFloat() * 6f
    }

    var currentVisualHourAngle by remember { mutableFloatStateOf(targetHourAngle) }
    var currentVisualMinuteAngle by remember { mutableFloatStateOf(targetMinuteAngle) }

    LaunchedEffect(targetHourAngle) {
        var diff = (targetHourAngle - ((currentVisualHourAngle % 360f) + 360f) % 360f)
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        val destination = currentVisualHourAngle + diff
        animate(
            initialValue = currentVisualHourAngle,
            targetValue = destination,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
        ) { value, _ ->
            currentVisualHourAngle = value
        }
    }

    LaunchedEffect(targetMinuteAngle) {
        var diff = (targetMinuteAngle - ((currentVisualMinuteAngle % 360f) + 360f) % 360f)
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        val destination = currentVisualMinuteAngle + diff
        animate(
            initialValue = currentVisualMinuteAngle,
            targetValue = destination,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
        ) { value, _ ->
            currentVisualMinuteAngle = value
        }
    }

    val textMeasurer = rememberTextMeasurer()
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val surfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val secondHandColor = Color(0xFFFF3B30) // Chronometer sports red

    val totalMinutes = selectedHours * 60L + selectedMinutes
    val isUnderMin = totalMinutes < 15L

    OtaDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 410.dp)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(28.dp),
            color = containerColor,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── 1. Dialog Header ──────────────────────────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = context.getString(R.string.settings_check_interval_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Set background update check cadence",
                            style = MaterialTheme.typography.bodySmall,
                            color = surfaceVariantColor
                        )
                    }
                }

                // ── 2. Digital Readout (Tap Hour or Min to switch mode) ────────
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Hour Unit (Tap to edit hour)
                        DigitalTimeUnit(
                            value = String.format(java.util.Locale.US, "%02d", selectedHours),
                            unit = if (selectedHours == 1L) "HOUR" else "HOURS",
                            isHighlight = (activeMode == ClockPickerMode.HOUR),
                            onClick = {
                                view.haptic(HapticType.CLICK)
                                activeMode = ClockPickerMode.HOUR
                            }
                        )

                        Text(
                            text = ":",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = primaryColor,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        // Minute Unit (Tap to edit minute)
                        DigitalTimeUnit(
                            value = String.format(java.util.Locale.US, "%02d", selectedMinutes),
                            unit = "MIN",
                            isHighlight = (activeMode == ClockPickerMode.MINUTE),
                            onClick = {
                                view.haptic(HapticType.CLICK)
                                activeMode = ClockPickerMode.MINUTE
                            }
                        )

                        Text(
                            text = ":",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = primaryColor.copy(alpha = 0.5f),
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        // Second Unit (Live ticking)
                        val secInt = currentSecond.toInt().coerceIn(0, 59)
                        DigitalTimeUnit(
                            value = String.format(java.util.Locale.US, "%02d", secInt),
                            unit = "SEC",
                            isHighlight = false,
                            isAccent = true
                        )
                    }

                    // Mode Switcher Tabs (Balanced 50/50 Segmented Control)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (activeMode == ClockPickerMode.HOUR) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    activeMode = ClockPickerMode.HOUR
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "Edit Hours (${selectedHours}h)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (activeMode == ClockPickerMode.HOUR) MaterialTheme.colorScheme.onPrimaryContainer else surfaceVariantColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (activeMode == ClockPickerMode.MINUTE) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    activeMode = ClockPickerMode.MINUTE
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "Edit Minutes (${selectedMinutes}m)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (activeMode == ClockPickerMode.MINUTE) MaterialTheme.colorScheme.onPrimaryContainer else surfaceVariantColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Dynamic Smart Cadence Badge
                    val badgeText = when {
                        isUnderMin -> "⚠️ Min interval: 15 minutes"
                        totalMinutes <= 60L -> "⚡ High Frequency • ${1440 / totalMinutes} checks / day"
                        totalMinutes == 180L -> "⏱ Active • 8 checks / day"
                        totalMinutes == 360L -> "✨ Recommended • 4 checks / day"
                        totalMinutes == 720L -> "🔋 Battery Saver • 2 checks / day"
                        totalMinutes >= 1440L -> "💤 Daily Sweep • Minimal Battery"
                        else -> {
                            val checksPerDay = String.format(java.util.Locale.US, "%.1f", 1440.0 / totalMinutes)
                            "⏱ ~$checksPerDay checks / day"
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            isUnderMin -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                            totalMinutes == 360L -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = when {
                                isUnderMin -> MaterialTheme.colorScheme.onErrorContainer
                                totalMinutes == 360L -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> surfaceVariantColor
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // ── 3. Proper Analog Clock (Hour, Min, Sec Hands) ─────────────
                Box(
                    modifier = Modifier
                        .size(230.dp)
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(activeMode) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: continue
                                        if (change.pressed) {
                                            val center = Offset(size.width / 2f, size.height / 2f)
                                            val dx = change.position.x - center.x
                                            val dy = change.position.y - center.y
                                            val touchAngleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                            val clockAngle = (touchAngleDeg + 90f + 360f) % 360f

                                            if (activeMode == ClockPickerMode.HOUR) {
                                                val rawHour = (Math.round(clockAngle / 30f) % 12).let { if (it == 0) 12 else it }.toLong()
                                                val nextHours = if (rawHour == 12L && selectedHours == 12L) 24L else rawHour
                                                if (nextHours != selectedHours) {
                                                    view.haptic(HapticType.TICK)
                                                    selectedHours = nextHours
                                                }
                                            } else {
                                                // Minute mode: snap to 5-minute ticks if near or fine minute steps
                                                val rawMin = (Math.round(clockAngle / 6f) % 60).toLong()
                                                if (rawMin != selectedMinutes) {
                                                    view.haptic(HapticType.TICK)
                                                    selectedMinutes = rawMin
                                                }
                                            }
                                            change.consume()
                                        }
                                    }
                                }
                            }
                    ) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension / 2f - 14.dp.toPx()

                        // 3a. Soft dial radial background
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    primaryColor.copy(alpha = 0.08f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = radius * 1.05f
                            ),
                            radius = radius * 1.05f,
                            center = center
                        )

                        // 3b. Outer bezel ring
                        drawCircle(
                            color = outlineVariantColor.copy(alpha = 0.35f),
                            radius = radius,
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )

                        // 3c. 60 perimeter ticks (12 major ticks + 48 minor ticks)
                        for (i in 0 until 60) {
                            val tickAngleDeg = (i * 6f) - 90f
                            val rad = Math.toRadians(tickAngleDeg.toDouble())
                            val isMajor = (i % 5 == 0)
                            val tickLen = if (isMajor) 8.dp.toPx() else 4.dp.toPx()
                            val tickWidth = if (isMajor) 2.2.dp.toPx() else 1.dp.toPx()
                            val tickColor = if (isMajor) {
                                primaryColor.copy(alpha = 0.85f)
                            } else {
                                outlineVariantColor.copy(alpha = 0.35f)
                            }

                            val startX = center.x + (radius - tickLen) * cos(rad).toFloat()
                            val startY = center.y + (radius - tickLen) * sin(rad).toFloat()
                            val endX = center.x + radius * cos(rad).toFloat()
                            val endY = center.y + radius * sin(rad).toFloat()

                            drawLine(
                                color = tickColor,
                                start = Offset(startX, startY),
                                end = Offset(endX, endY),
                                strokeWidth = tickWidth,
                                cap = StrokeCap.Round
                            )
                        }

                        // 3d. Dial Numerals: either 1..12 (Hour Mode) or 00..55 (Minute Mode)
                        val numeralRadius = radius - 23.dp.toPx()
                        for (i in 1..12) {
                            val numAngleDeg = (i * 30f) - 90f
                            val rad = Math.toRadians(numAngleDeg.toDouble())
                            val nx = center.x + numeralRadius * cos(rad).toFloat()
                            val ny = center.y + numeralRadius * sin(rad).toFloat()

                            val (labelText, isSelected) = if (activeMode == ClockPickerMode.HOUR) {
                                val text = if (i == 12 && selectedHours == 24L) "24" else "$i"
                                val sel = (selectedHours == i.toLong()) || (i == 12 && (selectedHours == 24L || selectedHours == 0L))
                                Pair(text, sel)
                            } else {
                                val minVal = (i * 5) % 60
                                val text = String.format(java.util.Locale.US, "%02d", minVal)
                                val sel = (selectedMinutes == minVal.toLong())
                                Pair(text, sel)
                            }

                            // Glowing selection disc behind selected number
                            if (isSelected) {
                                drawCircle(
                                    color = primaryColor.copy(alpha = 0.22f),
                                    radius = 14.dp.toPx(),
                                    center = Offset(nx, ny)
                                )
                                drawCircle(
                                    color = primaryColor,
                                    radius = 11.dp.toPx(),
                                    center = Offset(nx, ny)
                                )
                            }

                            val textLayout = textMeasurer.measure(
                                text = labelText,
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                                    fontSize = if (isSelected) 12.sp else 11.sp,
                                    color = if (isSelected) onPrimaryColor else surfaceVariantColor.copy(alpha = 0.8f)
                                )
                            )

                            drawText(
                                textLayoutResult = textLayout,
                                topLeft = Offset(nx - textLayout.size.width / 2f, ny - textLayout.size.height / 2f)
                            )
                        }

                        // 3e. ── HOUR HAND ── (Shorter, bolder, points to interval hour)
                        val isHourActive = (activeMode == ClockPickerMode.HOUR)
                        val hourCanvasAngle = currentVisualHourAngle - 90f
                        val radH = Math.toRadians(hourCanvasAngle.toDouble())
                        val lenH = radius * 0.50f
                        val tailH = radius * 0.12f

                        val startHX = center.x - tailH * cos(radH).toFloat()
                        val startHY = center.y - tailH * sin(radH).toFloat()
                        val endHX = center.x + lenH * cos(radH).toFloat()
                        val endHY = center.y + lenH * sin(radH).toFloat()

                        drawLine(
                            color = if (isHourActive) primaryColor else surfaceVariantColor.copy(alpha = 0.7f),
                            start = Offset(startHX, startHY),
                            end = Offset(endHX, endHY),
                            strokeWidth = if (isHourActive) 5.dp.toPx() else 4.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // 3f. ── MINUTE HAND ── (Longer, sleeker, points to minute angle)
                        val isMinuteActive = (activeMode == ClockPickerMode.MINUTE)
                        val minCanvasAngle = currentVisualMinuteAngle - 90f
                        val radM = Math.toRadians(minCanvasAngle.toDouble())
                        val lenM = radius * 0.75f
                        val tailM = radius * 0.14f

                        val startMX = center.x - tailM * cos(radM).toFloat()
                        val startMY = center.y - tailM * sin(radM).toFloat()
                        val endMX = center.x + lenM * cos(radM).toFloat()
                        val endMY = center.y + lenM * sin(radM).toFloat()

                        drawLine(
                            color = if (isMinuteActive) primaryColor else surfaceVariantColor.copy(alpha = 0.6f),
                            start = Offset(startMX, startMY),
                            end = Offset(endMX, endMY),
                            strokeWidth = if (isMinuteActive) 4.2.dp.toPx() else 2.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // If minute hand is active, draw a pointer tip disc
                        if (isMinuteActive) {
                            drawCircle(
                                color = primaryColor,
                                radius = 4.dp.toPx(),
                                center = Offset(endMX, endMY)
                            )
                        }

                        // 3g. ── SECOND HAND ── (Fine, live sweeping in vibrant red with counterweight)
                        val secCanvasAngle = (currentSecond * 6f) - 90f
                        val radS = Math.toRadians(secCanvasAngle.toDouble())
                        val lenS = radius * 0.88f
                        val tailS = radius * 0.22f

                        val startSX = center.x - tailS * cos(radS).toFloat()
                        val startSY = center.y - tailS * sin(radS).toFloat()
                        val endSX = center.x + lenS * cos(radS).toFloat()
                        val endSY = center.y + lenS * sin(radS).toFloat()

                        drawLine(
                            color = secondHandColor,
                            start = Offset(startSX, startSY),
                            end = Offset(endSX, endSY),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Circular counterweight ring on second hand tail
                        val cwDist = tailS * 0.65f
                        val cwX = center.x - cwDist * cos(radS).toFloat()
                        val cwY = center.y - cwDist * sin(radS).toFloat()
                        drawCircle(
                            color = secondHandColor,
                            radius = 3.5.dp.toPx(),
                            center = Offset(cwX, cwY),
                            style = Stroke(width = 1.4.dp.toPx())
                        )

                        // 3h. ── CENTER HUB ──
                        drawCircle(
                            color = surfaceContainerColor,
                            radius = 7.dp.toPx(),
                            center = center
                        )
                        drawCircle(
                            color = primaryColor,
                            radius = 4.5.dp.toPx(),
                            center = center
                        )
                        drawCircle(
                            color = secondHandColor,
                            radius = 2.2.dp.toPx(),
                            center = center
                        )
                    }
                }

                // ── 4. Quick-Select Presets Row (Dynamic equal-weight pills, never wraps) ─
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (activeMode == ClockPickerMode.HOUR) {
                        listOf(0L, 1L, 3L, 6L, 12L, 24L).forEach { hours ->
                            val isSelected = selectedHours == hours
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)) else null,
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    selectedHours = hours
                                }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = "${hours}h",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else surfaceVariantColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    } else {
                        listOf(0L, 15L, 30L, 45L).forEach { minVal ->
                            val isSelected = selectedMinutes == minVal
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = if (!isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)) else null,
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    selectedMinutes = minVal
                                }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = "${minVal}m",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else surfaceVariantColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // ── 5. Impact & Cadence Description ───────────────────────────
                val durationText = buildString {
                    if (selectedHours > 0) append("${selectedHours}h ")
                    if (selectedMinutes > 0 || selectedHours == 0L) append("${selectedMinutes}m")
                }.trim()

                val impactDesc = when {
                    isUnderMin -> "Android WorkManager requires at least 15 minutes to preserve battery life. Setting will clamp to 15m."
                    totalMinutes <= 60L -> "Checks servers every $durationText. Fastest detection for early rollout tracking."
                    totalMinutes == 180L -> "Checks servers every 3 hours. Great balance for early rollout updates."
                    totalMinutes == 360L -> "Sweeps branches 4 times daily. Recommended optimal balance."
                    totalMinutes == 720L -> "Sweeps twice daily (morning & evening). Ultra battery friendly."
                    totalMinutes >= 1440L -> "Sweeps once every 24 hours. Minimal background battery usage."
                    else -> "Automated update checks will run every $durationText."
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = if (isUnderMin) MaterialTheme.colorScheme.error else primaryColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = impactDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = surfaceVariantColor
                        )
                    }
                }

                // ── 6. Dialog Actions ─────────────────────────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = {
                            view.haptic(HapticType.CLICK)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = context.getString(R.string.cancel),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }

                    OtaPrimaryButton(
                        text = "Set Interval",
                        icon = Icons.Rounded.Check,
                        compact = true,
                        onClick = {
                            view.haptic(HapticType.CLICK)
                            val finalMin = if (isUnderMin) 15L else selectedMinutes
                            val finalHours = if (isUnderMin) 0L else selectedHours
                            onIntervalSelected(finalHours, finalMin)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DigitalTimeUnit(
    value: String,
    unit: String,
    isHighlight: Boolean = false,
    isAccent: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = when {
                isHighlight -> MaterialTheme.colorScheme.primaryContainer
                isAccent -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 24.sp
                ),
                color = when {
                    isHighlight -> MaterialTheme.colorScheme.onPrimaryContainer
                    isAccent -> Color(0xFFFF3B30)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                fontSize = 9.sp
            ),
            color = when {
                isHighlight -> MaterialTheme.colorScheme.primary
                isAccent -> Color(0xFFFF3B30).copy(alpha = 0.85f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
fun ImportConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(text = context.getString(R.string.import_overwrite_title)) },
        text = { Text(text = context.getString(R.string.import_overwrite_message)) },
        confirmButton = {
            ApplyDialogBlurEffect()
            OtaPrimaryButton(
                text = context.getString(R.string.import_action),
                onClick = {
                    onConfirm()
                    onDismiss()
                }
            )
        },
        dismissButton = {
            OtaOutlinedButton(
                text = context.getString(R.string.cancel),
                onClick = onDismiss
            )
        }
    )
}

@Composable
fun DeveloperDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    Dialog(onDismissRequest = onDismiss) {
        ApplyDialogBlurEffect()
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // Avatar image (120dp x 120dp) cleanly clipped to CircleShape without internal padding
                Image(
                    painter = painterResource(id = R.drawable.ic_avatar_placeholder),
                    contentDescription = context.getString(R.string.creator_avatar_desc),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Developer Name
                Text(
                    text = context.getString(R.string.creator_name),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Developer Role
                Text(
                    text = context.getString(R.string.developer_role),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Developer Message
                Text(
                    text = context.getString(R.string.developer_message),
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Button Container
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    OtaTonalButton(
                        text = context.getString(R.string.github_button_text),
                        icon = ImageVector.vectorResource(id = R.drawable.ic_github),
                        onClick = {
                            context.openExternalBrowser("https://github.com/RemuruSama")
                            onDismiss()
                        },
                        modifier = Modifier.widthIn(min = 140.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ContributorsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.secondary) },
        title = { Text(text = stringResource(R.string.settings_contributors_label)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = stringResource(R.string.settings_open_source_sub), style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_special_thanks_msg),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        confirmButton = {
            ApplyDialogBlurEffect()
            OtaPrimaryButton(
                text = stringResource(R.string.settings_view_github_btn),
                onClick = {
                    context.openExternalBrowser("https://github.com/RemuruSama/OTA-Pulse")
                    onDismiss()
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = context.getString(R.string.close_action))
            }
        }
    )
}

@Composable
fun SupportDeveloperDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    Dialog(onDismissRequest = onDismiss) {
        ApplyDialogBlurEffect()
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Hero image background box with close button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(top = 20.dp, bottom = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_git_star),
                        contentDescription = stringResource(id = R.string.support_developer_image_content_description),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(width = 140.dp, height = 110.dp)
                    )

                    IconButton(
                        onClick = {
                            view.haptic(HapticType.CLICK)
                            onDismiss()
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 4.dp, end = 4.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = stringResource(id = R.string.close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Title
                Text(
                    text = stringResource(id = R.string.support_developer_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Subtitle message
                Text(
                    text = stringResource(id = R.string.support_developer_message),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Star on GitHub Button
                Button(
                    onClick = {
                        view.haptic(HapticType.CLICK)
                        context.openExternalBrowser("https://github.com/RemuruSama/OTA-Pulse")
                        onDismiss()
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(id = R.color.support_github_button),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_github),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.support_developer_star_github),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Donate Button
                Button(
                    onClick = {
                        view.haptic(HapticType.CLICK)
                        context.openExternalBrowser("https://paypal.me/Abhinavftp?country.x=IN&locale.x=en_GB")
                        onDismiss()
                    },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorResource(id = R.color.support_donate_button),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_favorite_filled),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.support_developer_donate),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Maybe later button
                Text(
                    text = stringResource(id = R.string.support_developer_maybe_later),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            view.haptic(HapticType.CLICK)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
fun BandwidthThrottleDialog(
    currentKbps: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var textValue by remember { mutableStateOf(if (currentKbps > 0) currentKbps.toString() else "5120") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_throttle_kbps_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_bandwidth_throttle_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 8) {
                            textValue = input
                        }
                    },
                    label = { Text("KB/s (0 = unlimited)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val kbps = textValue.toIntOrNull() ?: 0
                onConfirm(kbps)
            }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}


