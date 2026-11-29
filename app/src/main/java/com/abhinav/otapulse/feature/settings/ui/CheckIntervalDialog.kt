package com.abhinav.otapulse.feature.settings.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.abhinav.otapulse.R
import com.abhinav.otapulse.core.common.HapticType
import com.abhinav.otapulse.core.common.haptic
import com.abhinav.otapulse.core.ui.components.OtaDialog
import com.abhinav.otapulse.core.ui.components.OtaPrimaryButton
import com.abhinav.otapulse.core.ui.theme.OtaPulseTheme
import java.util.Locale
import kotlin.math.roundToInt

private const val MIN_INTERVAL_MINUTES = 15L
private const val MAX_INTERVAL_MINUTES = 1440L
private const val STEP_MINUTES = 15L

private data class FriendlyPreset(
    val minutes: Long,
    val title: String,
    val subtitle: String,
    val isRecommended: Boolean = false
)

private val FRIENDLY_PRESETS = listOf(
    FriendlyPreset(15L, "15 min", "Fastest"),
    FriendlyPreset(60L, "1 hour", "Hourly"),
    FriendlyPreset(180L, "3 hours", "Frequent"),
    FriendlyPreset(360L, "6 hours", "Recommended", isRecommended = true),
    FriendlyPreset(720L, "12 hours", "Battery saver"),
    FriendlyPreset(1440L, "24 hours", "Once daily")
)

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

    val initialMinutes = remember(currentHours, currentMinutes) {
        (currentHours * 60L + currentMinutes).coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)
    }
    var totalMinutes by remember(initialMinutes) { mutableLongStateOf(initialMinutes) }

    val selectedHours = totalMinutes / 60L
    val selectedMinutes = totalMinutes % 60L

    val isHolo = OtaPulseTheme.holographicConfig.isEnabled
    val containerColor = if (isHolo) {
        OtaPulseTheme.extendedColors.glassPanel
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    val friendlyDuration = remember(selectedHours, selectedMinutes) {
        when {
            selectedHours == 24L && selectedMinutes == 0L -> "Once a day"
            selectedHours == 0L -> "Every $selectedMinutes min"
            selectedMinutes == 0L -> if (selectedHours == 1L) "Every 1 hour" else "Every $selectedHours hours"
            else -> "Every ${selectedHours}h ${selectedMinutes}m"
        }
    }

    val frequencyHint = remember(totalMinutes) {
        val perDay = 1440.0 / totalMinutes.toDouble()
        val freqText = when {
            perDay >= 10.0 -> "${perDay.roundToInt()} checks a day"
            perDay >= 1.5 -> {
                val formatted = if (perDay % 1.0 == 0.0) "${perDay.toInt()}" else String.format(Locale.US, "%.1f", perDay)
                "$formatted checks a day"
            }
            else -> "1 check a day · Minimal battery"
        }
        when {
            totalMinutes == 360L -> "Recommended · $freqText"
            totalMinutes <= 60L -> "Rapid detection · $freqText"
            totalMinutes >= 720L -> "Battery friendly · $freqText"
            else -> freqText
        }
    }

    OtaDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 400.dp)
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(28.dp),
            color = containerColor,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── 1. Header ─────────────────────────────────────────────────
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
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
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
                            text = "How often to check for updates",
                            style = MaterialTheme.typography.bodySmall,
                            color = onSurfaceVariant
                        )
                    }
                }

                // ── 2. Friendly Hero Summary + Stepper ────────────────────────
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, primaryColor.copy(alpha = 0.22f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    val snapped = ((totalMinutes - 1) / STEP_MINUTES) * STEP_MINUTES
                                    totalMinutes = snapped.coerceAtLeast(MIN_INTERVAL_MINUTES)
                                },
                                enabled = totalMinutes > MIN_INTERVAL_MINUTES,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                ),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Decrease by 15 minutes",
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            AnimatedContent(
                                targetState = friendlyDuration,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "friendly_interval",
                                modifier = Modifier.weight(1f)
                            ) { text ->
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }

                            FilledTonalIconButton(
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    val snapped = ((totalMinutes / STEP_MINUTES) + 1) * STEP_MINUTES
                                    totalMinutes = snapped.coerceAtMost(MAX_INTERVAL_MINUTES)
                                },
                                enabled = totalMinutes < MAX_INTERVAL_MINUTES,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                ),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Increase by 15 minutes",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (totalMinutes == 360L) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = primaryColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = frequencyHint,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (totalMinutes == 360L) primaryColor else onSurfaceVariant
                            )
                        }
                    }
                }

                // ── 3. Easy 2x3 Quick-Pick Grid ───────────────────────────────
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FRIENDLY_PRESETS.chunked(3).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val isSelected = totalMinutes == preset.minutes
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                    },
                                    border = if (isSelected) {
                                        BorderStroke(1.5.dp, primaryColor)
                                    } else {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                                    },
                                    onClick = {
                                        view.haptic(HapticType.CLICK)
                                        totalMinutes = preset.minutes
                                    }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = preset.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                            ),
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1
                                        )
                                        Text(
                                            text = preset.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                            } else if (preset.isRecommended) {
                                                primaryColor
                                            } else {
                                                onSurfaceVariant
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 4. Fine-Tune Slider ───────────────────────────────────────
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Slider(
                        value = totalMinutes.toFloat(),
                        onValueChange = { raw ->
                            val snapped = (((raw / STEP_MINUTES).roundToInt()) * STEP_MINUTES)
                                .coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)
                            if (snapped != totalMinutes) {
                                view.haptic(HapticType.TICK)
                                totalMinutes = snapped
                            }
                        },
                        valueRange = MIN_INTERVAL_MINUTES.toFloat()..MAX_INTERVAL_MINUTES.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = primaryColor,
                            activeTrackColor = primaryColor,
                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "15 min",
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "Fine-tune (15m steps)",
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        Text(
                            text = "24 hours",
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }

                // ── 5. Actions ────────────────────────────────────────────────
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
                        text = "Save",
                        icon = Icons.Rounded.Check,
                        compact = true,
                        onClick = {
                            view.haptic(HapticType.CLICK)
                            onIntervalSelected(selectedHours, selectedMinutes)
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
