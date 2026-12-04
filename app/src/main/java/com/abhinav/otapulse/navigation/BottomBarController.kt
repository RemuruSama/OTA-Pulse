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

package com.abhinav.otapulse.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Coordinates scroll-aware auto-hide visibility and tap-to-scroll-to-top events
 * between top-level screens and the floating bottom navigation bar.
 */
@Stable
class BottomBarState(
    private val scrollThresholdPx: Float
) {
    var isVisible by mutableStateOf(true)
        private set

    private var accumulatedDelta = 0f

    private val _scrollToTopEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val scrollToTopEvents: SharedFlow<String> = _scrollToTopEvents.asSharedFlow()

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            val deltaY = consumed.y
            if (deltaY == 0f) return Offset.Zero

            // Reset accumulator when scroll direction reverses
            if ((accumulatedDelta > 0f && deltaY < 0f) || (accumulatedDelta < 0f && deltaY > 0f)) {
                accumulatedDelta = 0f
            }
            accumulatedDelta += deltaY

            if (accumulatedDelta < -scrollThresholdPx && isVisible) {
                isVisible = false
                accumulatedDelta = 0f
            } else if (accumulatedDelta > scrollThresholdPx && !isVisible) {
                isVisible = true
                accumulatedDelta = 0f
            }
            return Offset.Zero
        }
    }

    fun show() {
        accumulatedDelta = 0f
        isVisible = true
    }

    fun emitScrollToTop(route: String) {
        show()
        _scrollToTopEvents.tryEmit(route)
    }
}

@Composable
fun rememberBottomBarState(): BottomBarState {
    val thresholdPx = with(LocalDensity.current) { 16.dp.toPx() }
    return remember(thresholdPx) { BottomBarState(thresholdPx) }
}

val LocalBottomBarController = staticCompositionLocalOf<BottomBarState?> { null }
