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

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Provides the total height occupied by the floating bottom navigation bar,
 * including its own height and the system navigation bar inset below it.
 *
 * Content that scrolls beneath the nav bar (LazyColumn, Column with verticalScroll,
 * etc.) should add this as bottom content padding so the last item is never hidden
 * behind the pill. FABs positioned above the pill should use [LocalNavBarFabOffset]
 * instead.
 *
 * Usage inside any Composable beneath [OtaPulseApp]:
 * ```kotlin
 * val navBarHeight = LocalNavBarHeight.current
 * LazyColumn(contentPadding = PaddingValues(bottom = navBarHeight)) { … }
 * Spacer(modifier = Modifier.height(navBarHeight))
 * ```
 *
 * Default is 0.dp so screens that do not scroll beneath the bar are unaffected
 * before measurement completes on the first frame.
 */
val LocalNavBarHeight = compositionLocalOf<Dp> { 0.dp }

/**
 * Provides the bottom offset a FAB should add via [Modifier.padding(bottom = …)]
 * to clear the floating nav bar.
 *
 * This is [LocalNavBarHeight] + 8.dp spacing so the FAB hovers comfortably
 * above the pill.
 *
 * Usage:
 * ```kotlin
 * val fabOffset = LocalNavBarFabOffset.current
 * FloatingActionButton(modifier = Modifier.padding(bottom = fabOffset)) { … }
 * ```
 */
val LocalNavBarFabOffset = compositionLocalOf<Dp> { 0.dp }

