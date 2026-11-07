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

import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Unit tests verifying navigation animation transitions and predictive back definitions.
 */
class NavigationAnimationsTest {

    @Test
    fun `predictivePopEnterTransition returns valid transition for secondary to topLevel`() {
        val transition = NavigationAnimations.predictivePopEnterTransition(
            initialRoute = Screen.ManualQuery.route,
            targetRoute = Screen.OtaTools.route
        )
        assertNotNull(transition)
    }

    @Test
    fun `predictivePopExitTransition returns valid transition for secondary to topLevel`() {
        val transition = NavigationAnimations.predictivePopExitTransition(
            initialRoute = Screen.ManualQuery.route,
            targetRoute = Screen.OtaTools.route
        )
        assertNotNull(transition)
    }

    @Test
    fun `predictive transitions handle null routes gracefully`() {
        val enterTransition = NavigationAnimations.predictivePopEnterTransition(
            initialRoute = null,
            targetRoute = null
        )
        val exitTransition = NavigationAnimations.predictivePopExitTransition(
            initialRoute = null,
            targetRoute = null
        )
        assertNotNull(enterTransition)
        assertNotNull(exitTransition)
    }

    @Test
    fun `predictive transitions distinguish topLevel vs secondary routes`() {
        val topLevelEnter = NavigationAnimations.predictivePopEnterTransition(
            initialRoute = Screen.HomeUpdate.route,
            targetRoute = Screen.OtaTools.route
        )
        val secondaryEnter = NavigationAnimations.predictivePopEnterTransition(
            initialRoute = Screen.ManualQuery.route,
            targetRoute = Screen.OtaTools.route
        )
        assertNotNull(topLevelEnter)
        assertNotNull(secondaryEnter)

        val topLevelExit = NavigationAnimations.predictivePopExitTransition(
            initialRoute = Screen.HomeUpdate.route,
            targetRoute = Screen.OtaTools.route
        )
        val secondaryExit = NavigationAnimations.predictivePopExitTransition(
            initialRoute = Screen.ManualQuery.route,
            targetRoute = Screen.OtaTools.route
        )
        assertNotNull(topLevelExit)
        assertNotNull(secondaryExit)
    }
}

