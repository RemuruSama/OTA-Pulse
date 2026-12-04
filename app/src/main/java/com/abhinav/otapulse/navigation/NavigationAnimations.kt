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

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import com.abhinav.otapulse.core.ui.theme.OtaPulseMotion

/**
 * Shared animation definitions for navigation transitions in OTA Pulse.
 *
 * Bottom Nav tabs use **Fade Through** (Material Motion pattern):
 *   outgoing screen fades out + scales down → incoming screen fades in + scales up.
 *   This creates a peer-to-peer feel without directional sliding.
 *
 * Push/Pop navigation uses **Shared Axis Z** with depth cues:
 *   push adds a subtle scale-down to the exiting screen for depth perception.
 *
 * Sheet transitions use slide-up + fade for modal bottom sheets.
 */
object NavigationAnimations {

    val topLevelRoutes = setOf(
        Screen.HomeUpdate.route,
        Screen.DeviceCatalog.route,
        Screen.OtaTools.route,
        Screen.About.route,
        Screen.Settings.route
    )

    // ── Push Navigation (Secondary Screens) ───────────────────────────────

    fun defaultEnterTransition(): EnterTransition {
        return fadeIn(animationSpec = OtaPulseMotion.NavFadeInSpec) +
                slideInHorizontally(animationSpec = OtaPulseMotion.NavSlideSpring) { fullWidth -> fullWidth }
    }

    fun defaultExitTransition(): ExitTransition {
        return fadeOut(animationSpec = OtaPulseMotion.NavFadeOutSpec) +
                slideOutHorizontally(animationSpec = OtaPulseMotion.NavSlideSpring) { fullWidth -> -fullWidth / 4 } +
                scaleOut(targetScale = 0.96f, animationSpec = OtaPulseMotion.NavScaleSpring)
    }

    fun defaultPopEnterTransition(): EnterTransition {
        return fadeIn(animationSpec = OtaPulseMotion.NavFadeInSpec) +
                slideInHorizontally(animationSpec = OtaPulseMotion.NavSlideSpring) { fullWidth -> -fullWidth / 4 } +
                scaleIn(initialScale = 0.96f, animationSpec = OtaPulseMotion.NavScaleSpring)
    }

    fun defaultPopExitTransition(): ExitTransition {
        return fadeOut(animationSpec = OtaPulseMotion.NavFadeOutSpec) +
                slideOutHorizontally(animationSpec = OtaPulseMotion.NavSlideSpring) { fullWidth -> fullWidth }
    }

    // ── Bottom Nav (Directional Slide + Fade, YouTube-style) ────────────────

    private val tabOrder = listOf(
        Screen.HomeUpdate.route,
        Screen.DeviceCatalog.route,
        Screen.OtaTools.route,
        Screen.About.route,
        Screen.Settings.route
    )

    private fun tabDirection(initialRoute: String?, targetRoute: String?): Int {
        val fromIdx = tabOrder.indexOf(initialRoute)
        val toIdx = tabOrder.indexOf(targetRoute)
        if (fromIdx == -1 || toIdx == -1 || fromIdx == toIdx) return 0
        return if (toIdx > fromIdx) 1 else -1
    }

    /**
     * Directional slide + fade enter for top-level bottom nav tabs.
     * Slides subtly from right when moving to a higher-index tab, or from left when moving back.
     */
    fun bottomNavEnterTransition(
        initialRoute: String? = null,
        targetRoute: String? = null
    ): EnterTransition {
        val dir = tabDirection(initialRoute, targetRoute)
        val fade = fadeIn(
            animationSpec = tween(durationMillis = 220, easing = LinearOutSlowInEasing)
        )
        return if (dir != 0) {
            fade + slideInHorizontally(
                animationSpec = OtaPulseMotion.NavSlideSpring,
                initialOffsetX = { fullWidth -> dir * (fullWidth / 10) }
            )
        } else {
            fade + scaleIn(
                initialScale = 0.98f,
                animationSpec = tween(durationMillis = 220, delayMillis = 35, easing = LinearOutSlowInEasing)
            )
        }
    }

    /**
     * Directional slide + fade exit for top-level bottom nav tabs.
     */
    fun bottomNavExitTransition(
        initialRoute: String? = null,
        targetRoute: String? = null
    ): ExitTransition {
        val dir = tabDirection(initialRoute, targetRoute)
        val fade = fadeOut(
            animationSpec = tween(durationMillis = 160, easing = FastOutLinearInEasing)
        )
        return if (dir != 0) {
            fade + slideOutHorizontally(
                animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing),
                targetOffsetX = { fullWidth -> -dir * (fullWidth / 12) }
            )
        } else {
            fade
        }
    }

    // ── Context-Aware Top-Level Transitions ───────────────────────────────

    fun topLevelEnterTransition(initialRoute: String?, targetRoute: String? = null): EnterTransition =
        if (initialRoute in topLevelRoutes) bottomNavEnterTransition(initialRoute, targetRoute) else defaultEnterTransition()

    fun topLevelExitTransition(targetRoute: String?, initialRoute: String? = null): ExitTransition =
        if (targetRoute in topLevelRoutes) bottomNavExitTransition(initialRoute, targetRoute) else defaultExitTransition()

    fun topLevelPopEnterTransition(initialRoute: String?, targetRoute: String? = null): EnterTransition =
        if (initialRoute in topLevelRoutes) bottomNavEnterTransition(initialRoute, targetRoute) else defaultPopEnterTransition()

    fun topLevelPopExitTransition(targetRoute: String?, initialRoute: String? = null): ExitTransition =
        if (targetRoute in topLevelRoutes) bottomNavExitTransition(initialRoute, targetRoute) else defaultPopExitTransition()

    // ── Predictive Back Transitions ───────────────────────────────────────

    /**
     * Context-aware predictive pop enter transition.
     * When navigating back between top-level bottom nav destinations, performs a fade through.
     * When navigating back to/from secondary destinations, slides and scales in the target screen.
     */
    fun predictivePopEnterTransition(
        initialRoute: String?,
        targetRoute: String?,
        swipeEdge: Int = 0
    ): EnterTransition =
        if (initialRoute in topLevelRoutes && targetRoute in topLevelRoutes) {
            bottomNavEnterTransition()
        } else {
            defaultPopEnterTransition()
        }

    /**
     * Context-aware predictive pop exit transition.
     * Replaces Navigation Compose 2.10+'s default harsh 70% scale-down with full-width
     * slide-out motion synchronized to the user's gesture progress.
     */
    fun predictivePopExitTransition(
        initialRoute: String?,
        targetRoute: String?,
        swipeEdge: Int = 0
    ): ExitTransition =
        if (initialRoute in topLevelRoutes && targetRoute in topLevelRoutes) {
            bottomNavExitTransition()
        } else {
            defaultPopExitTransition()
        }

    // ── Sheet Transitions ─────────────────────────────────────────────────

    fun sheetEnterTransition(): EnterTransition {
        return fadeIn(
            animationSpec = OtaPulseMotion.NavFadeInSpec
        ) + slideInVertically(
            animationSpec = OtaPulseMotion.NavSlideSpring
        ) { it / 3 }
    }

    fun sheetExitTransition(): ExitTransition {
        return fadeOut(
            animationSpec = OtaPulseMotion.NavFadeOutSpec
        ) + slideOutVertically(
            animationSpec = OtaPulseMotion.NavSlideSpring
        ) { it / 3 }
    }
}

