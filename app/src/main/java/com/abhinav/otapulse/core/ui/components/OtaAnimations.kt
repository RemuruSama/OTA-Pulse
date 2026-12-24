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

package com.abhinav.otapulse.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import com.abhinav.otapulse.core.ui.theme.LocalReduceMotion
import com.abhinav.otapulse.core.ui.theme.OtaPulseMotion
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A wrapper that provides a staggered entry animation for its content.
 * Ideal for lists, bento grids, and section-based layouts.
 *
 * Animates with fade + slide up + scale-in for a premium stacking effect.
 */
@Composable
fun StaggeredItem(
    visible: Boolean,
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalReduceMotion.current) {
        if (visible) {
            Box(modifier = modifier) {
                content()
            }
        }
        return
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(
            animationSpec = tween(
                durationMillis = OtaPulseMotion.StackEnterDuration,
                delayMillis = OtaPulseMotion.staggerDelayForIndex(index).toInt()
            )
        ) + slideInVertically(
            initialOffsetY = { it / 4 },
            animationSpec = OtaPulseMotion.StackSlideOffset
        ) + scaleIn(
            initialScale = 0.95f,
            animationSpec = OtaPulseMotion.StackScaleSpring
        ),
        exit = fadeOut(
            animationSpec = OtaPulseMotion.FadeOutSpec
        ) + androidx.compose.animation.scaleOut(
            targetScale = 0.96f,
            animationSpec = OtaPulseMotion.SpringSnappy
        )
    ) {
        content()
    }
}

/**
 * Variant of [StaggeredItem] designed for screen-level section entrance.
 * Uses slightly longer stagger for a more deliberate reveal.
 */
@Composable
fun StaggeredSection(
    visible: Boolean,
    index: Int,
    staggerDelayMs: Int = 40,
    content: @Composable () -> Unit
) {
    if (LocalReduceMotion.current) {
        if (visible) {
            content()
        }
        return
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(
            animationSpec = tween(
                durationMillis = OtaPulseMotion.DurationMedium,
                delayMillis = index * staggerDelayMs
            )
        ) + slideInVertically(
            initialOffsetY = { it / 5 },
            animationSpec = OtaPulseMotion.SpringGentleOffset
        ) + scaleIn(
            initialScale = 0.97f,
            animationSpec = OtaPulseMotion.SpringGentle
        ),
        exit = fadeOut(
            animationSpec = OtaPulseMotion.FadeOutSpec
        )
    ) {
        content()
    }
}

// Material 3 Emphasized Decelerate curve: fast response, silky glide to rest.
private val SmoothScrollEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
private const val MIN_SCROLL_DURATION_MS = 320
private const val MAX_SCROLL_DURATION_MS = 680
private const val MIN_SCROLL_DELTA_PX = 12f

private fun computeScrollDurationMs(distancePx: Float): Int {
    val scaled = (MIN_SCROLL_DURATION_MS + abs(distancePx) * 0.18f).roundToInt()
    return scaled.coerceIn(MIN_SCROLL_DURATION_MS, MAX_SCROLL_DURATION_MS)
}

/**
 * Smoothly scrolls a [LazyListState] to [index] with optional [topPaddingPx] breathing room,
 * waiting a frame for newly inserted items to lay out and skipping animation when [reduceMotion] is enabled.
 */
suspend fun LazyListState.scrollToItemRespectingMotion(
    index: Int,
    reduceMotion: Boolean,
    topPaddingPx: Int = 0
) {
    // Allow newly composed loading/result items to be measured before calculating scroll delta.
    withFrameNanos { }

    val clampedIndex = index.coerceIn(0, (layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
    val scrollOffset = -topPaddingPx

    if (reduceMotion) {
        scrollToItem(clampedIndex, scrollOffset)
        return
    }

    val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == clampedIndex }
    if (visibleItem != null) {
        val delta = (visibleItem.offset - topPaddingPx).toFloat()
        if (abs(delta) < MIN_SCROLL_DELTA_PX) return
        animateScrollBy(
            value = delta,
            animationSpec = tween(
                durationMillis = computeScrollDurationMs(delta),
                easing = SmoothScrollEasing
            )
        )
    } else {
        // Estimate remaining distance for one continuous decelerating glide instead of a harsh snap.
        val visible = layoutInfo.visibleItemsInfo
        if (visible.isNotEmpty()) {
            val avgItemSpan = visible.map { it.size }.average().toFloat() + layoutInfo.mainAxisItemSpacing
            val anchor = visible.first()
            val estimatedDelta = ((clampedIndex - anchor.index) * avgItemSpan) + (anchor.offset - topPaddingPx)
            animateScrollBy(
                value = estimatedDelta,
                animationSpec = tween(
                    durationMillis = computeScrollDurationMs(estimatedDelta),
                    easing = SmoothScrollEasing
                )
            )
            // Fine-tune if variable item heights left the target slightly off.
            val settled = layoutInfo.visibleItemsInfo.firstOrNull { it.index == clampedIndex }
            if (settled != null) {
                val residual = (settled.offset - topPaddingPx).toFloat()
                if (abs(residual) >= MIN_SCROLL_DELTA_PX) {
                    animateScrollBy(
                        value = residual,
                        animationSpec = tween(
                            durationMillis = 240,
                            easing = SmoothScrollEasing
                        )
                    )
                }
            } else {
                animateScrollToItem(clampedIndex, scrollOffset)
            }
        } else {
            animateScrollToItem(clampedIndex, scrollOffset)
        }
    }
}

/**
 * Smoothly scrolls a [ScrollState] to [value] using distance-scaled Emphasized Decelerate easing,
 * waiting a frame for layout updates and skipping animation when [reduceMotion] is enabled.
 */
suspend fun ScrollState.scrollToRespectingMotion(value: Int, reduceMotion: Boolean) {
    // Allow newly composed content (e.g., results below hero card) to update maxValue first.
    withFrameNanos { }

    val target = value.coerceIn(0, maxValue)
    if (reduceMotion) {
        scrollTo(target)
        return
    }
    val delta = (target - this.value).toFloat()
    if (abs(delta) < MIN_SCROLL_DELTA_PX) return

    animateScrollTo(
        value = target,
        animationSpec = tween(
            durationMillis = computeScrollDurationMs(delta),
            easing = SmoothScrollEasing
        )
    )
}

