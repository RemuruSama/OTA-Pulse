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

    // ── Bottom Nav (Fade Through) ─────────────────────────────────────────

    /**
     * Fade Through enter: incoming screen fades in and subtly scales up from 0.98f,
     * with a clean 220ms curve that feels lightweight and instantaneous at 120Hz.
     */
    fun bottomNavEnterTransition(): EnterTransition {
        return fadeIn(
            animationSpec = tween(durationMillis = 220, delayMillis = 35, easing = LinearOutSlowInEasing)
        ) + scaleIn(
            initialScale = 0.98f,
            animationSpec = tween(durationMillis = 220, delayMillis = 35, easing = LinearOutSlowInEasing)
        )
    }

    /**
     * Fade Through exit: outgoing screen fades out smoothly in 150ms without delay,
     * clearing the canvas for the incoming screen.
     */
    fun bottomNavExitTransition(): ExitTransition {
        return fadeOut(
            animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing)
        )
    }

    // ── Context-Aware Top-Level Transitions ───────────────────────────────

    fun topLevelEnterTransition(initialRoute: String?): EnterTransition =
        if (initialRoute in topLevelRoutes) bottomNavEnterTransition() else defaultEnterTransition()

    fun topLevelExitTransition(targetRoute: String?): ExitTransition =
        if (targetRoute in topLevelRoutes) bottomNavExitTransition() else defaultExitTransition()

    fun topLevelPopEnterTransition(initialRoute: String?): EnterTransition =
        if (initialRoute in topLevelRoutes) bottomNavEnterTransition() else defaultPopEnterTransition()

    fun topLevelPopExitTransition(targetRoute: String?): ExitTransition =
        if (targetRoute in topLevelRoutes) bottomNavExitTransition() else defaultPopExitTransition()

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

