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

package com.abhinav.otapulse.app


import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Context
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.abhinav.otapulse.R
import com.abhinav.otapulse.core.common.HapticType
import com.abhinav.otapulse.core.common.haptic
import com.abhinav.otapulse.core.download.DownloadStatus
import com.abhinav.otapulse.core.preferences.AppSettingsPreferences
import com.abhinav.otapulse.core.preferences.ThemePreferences
import com.abhinav.otapulse.core.ui.theme.HoloPrimary
import com.abhinav.otapulse.core.ui.theme.HoloSecondary
import com.abhinav.otapulse.core.ui.theme.HoloTertiary
import com.abhinav.otapulse.core.ui.theme.LocalReduceMotion
import com.abhinav.otapulse.core.ui.theme.OtaPulseMotion
import com.abhinav.otapulse.core.ui.theme.OtaPulseTheme
import com.abhinav.otapulse.core.ui.theme.ThemeMode
import com.abhinav.otapulse.core.ui.theme.holographicEdge
import com.abhinav.otapulse.feature.about.ui.WhatsNewHelper
import com.abhinav.otapulse.feature.about.ui.WhatsNewSheet
import com.abhinav.otapulse.feature.downloads.domain.DownloadRepository
import com.abhinav.otapulse.feature.settings.AppUpdateRepository
import com.abhinav.otapulse.feature.settings.ui.SupportDeveloperDialog
import com.abhinav.otapulse.navigation.BottomNavItem
import com.abhinav.otapulse.navigation.LocalBottomBarController
import com.abhinav.otapulse.navigation.LocalNavBarFabOffset
import com.abhinav.otapulse.navigation.LocalNavBarHeight
import com.abhinav.otapulse.navigation.OtaPulseNavGraph
import com.abhinav.otapulse.navigation.Screen
import com.abhinav.otapulse.navigation.otaPulseBottomNavItems
import com.abhinav.otapulse.navigation.rememberBottomBarState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private const val TAG = "OtaPulseApp"

@Composable
fun OtaPulseApp(
    themePreferences: ThemePreferences,
    appSettingsPreferences: AppSettingsPreferences,
    downloadRepository: DownloadRepository,
    appUpdateRepository: AppUpdateRepository,
    navigationEvent: Flow<String>
) {
    val themeSettings by themePreferences.themeSettingsFlow.collectAsStateWithLifecycle(initialValue = themePreferences.getThemeSettings())
    val appSettings by appSettingsPreferences.appSettingsFlow.collectAsStateWithLifecycle(initialValue = appSettingsPreferences.getAppSettings())
    val downloads by downloadRepository.allDownloads.collectAsStateWithLifecycle(initialValue = emptyList())
    val activeDownloads = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
    }
    val isDownloading = activeDownloads.isNotEmpty()
    val downloadProgress: Float? = remember(activeDownloads) {
        if (activeDownloads.isEmpty()) null
        else {
            val total = activeDownloads.sumOf { it.totalBytes.coerceAtLeast(0L) }
            if (total > 0L) {
                (activeDownloads.sumOf { it.downloadedBytes.coerceAtLeast(0L) }.toFloat() / total.toFloat())
                    .coerceIn(0f, 1f)
            } else {
                val avg = activeDownloads.map { it.progress }.filter { it in 0..100 }
                if (avg.isNotEmpty()) (avg.average().toFloat() / 100f).coerceIn(0f, 1f) else null
            }
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route
    val context = LocalContext.current
    val bottomBarState = rememberBottomBarState()
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
    val coroutineScope = rememberCoroutineScope()

    var whatsNewData by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showSupportDeveloperDialog by remember { mutableStateOf(false) }

    val visibleBottomNavItems = remember(appSettings.advancedMode) {
        otaPulseBottomNavItems.filter { it.screen != Screen.OtaTools || appSettings.advancedMode }
    }

    val topLevelRoutes = remember(visibleBottomNavItems) {
        visibleBottomNavItems.map { it.screen.route }.toSet()
    }

    val pagerState = rememberPagerState(pageCount = { visibleBottomNavItems.size })
    val activeTabRoute = visibleBottomNavItems.getOrNull(pagerState.currentPage)?.screen?.route
        ?: Screen.HomeUpdate.route
    var lastSettledRoute by rememberSaveable { mutableStateOf(Screen.HomeUpdate.route) }

    LaunchedEffect(pagerState.isScrollInProgress, activeTabRoute) {
        if (!pagerState.isScrollInProgress) {
            lastSettledRoute = activeTabRoute
        }
    }

    // Preserve active tab (e.g. Settings) when Advanced Mode adds/removes OtaTools
    LaunchedEffect(visibleBottomNavItems) {
        val targetIndex = visibleBottomNavItems.indexOfFirst { it.screen.route == lastSettledRoute }
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
            pagerState.scrollToPage(targetIndex)
        }
    }

    LaunchedEffect(currentRoute, activeTabRoute) {
        bottomBarState.show()
    }

    val isOnTopLevelHost = currentRoute == Screen.HomeUpdate.route || currentRoute == null

    val selectTopLevelTab: (String, Boolean) -> Unit = { route, shouldSnap ->
        val targetIndex = visibleBottomNavItems.indexOfFirst { it.screen.route == route }
        if (targetIndex >= 0) {
            if (!isOnTopLevelHost) {
                navController.popBackStack(Screen.HomeUpdate.route, inclusive = false)
            }
            coroutineScope.launch {
                if (shouldSnap) {
                    pagerState.scrollToPage(targetIndex)
                } else {
                    pagerState.animateScrollToPage(targetIndex)
                }
            }
        }
    }

    LaunchedEffect(navigationEvent) {
        navigationEvent.collect { route ->
            if (topLevelRoutes.contains(route)) {
                selectTopLevelTab(route, false)
            } else {
                navController.navigate(route) {
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val currentVersion = packageInfo.versionName ?: return@LaunchedEffect
            if (WhatsNewHelper.shouldShow(context, currentVersion)) {
                val result = appUpdateRepository.fetchChangelog(currentVersion)
                result.onSuccess { changelog ->
                    if (!changelog.isNullOrBlank()) {
                        whatsNewData = Pair(currentVersion, changelog)
                    } else {
                        WhatsNewHelper.markShown(context, currentVersion)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch what's new changelog", e)
        }

        val prefs = context.getSharedPreferences("support_dialog_prefs", Context.MODE_PRIVATE)
        val lastShown = prefs.getLong("last_shown_time", 0L)
        val oneDayMs = 24 * 60 * 60 * 1000L
        if (lastShown == 0L) {
            // First install / initial setup: don't show support dialog immediately. Start 24h timer from now.
            prefs.edit().putLong("last_shown_time", System.currentTimeMillis()).apply()
        } else if (System.currentTimeMillis() - lastShown >= oneDayMs) {
            kotlinx.coroutines.delay(800)
            showSupportDeveloperDialog = true
        }
    }
    val showBottomBar = isOnTopLevelHost

    // The global downloads action is shown on Home and OtaTools destinations only.
    // About, Settings, and DeviceCatalog each have their own controls or no action.
    val showDownloadsAction = showBottomBar &&
        activeTabRoute != Screen.About.route &&
        activeTabRoute != Screen.Settings.route &&
        activeTabRoute != Screen.DeviceCatalog.route

    // Measure the actual rendered height of the bottom bar (pill + system nav inset)
    // so every screen can reference a single, accurate value.
    var bottomBarHeightPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val navBarHeight: Dp = remember(bottomBarHeightPx, density, isWideScreen) {
        if (isWideScreen) 0.dp else with(density) { bottomBarHeightPx.toDp() }
    }
    // FABs that need to clear the bar get a bit of extra breathing room
    val fabOffset: Dp = remember(navBarHeight) { navBarHeight + 8.dp }
    val isHolographic = themeSettings.themeMode == ThemeMode.HOLOGRAPHIC
    val onQuickAction: (Screen) -> Unit = { screen ->
        when (screen) {
            Screen.DeviceCatalog -> navController.navigate(Screen.Watchlist.route)
            Screen.HomeUpdate -> navController.navigate(Screen.History.route)
            Screen.OtaTools, Screen.Settings -> navController.navigate(Screen.Downloads.route)
            else -> Unit
        }
    }

    OtaPulseTheme(
        themeMode = themeSettings.themeMode,
        darkTheme = when (themeSettings.nightMode) {
            AppCompatDelegate.MODE_NIGHT_NO -> false
            AppCompatDelegate.MODE_NIGHT_YES -> true
            else -> isSystemInDarkTheme()
        },
        amoledDark = themeSettings.amoledDark,
        dynamicColor = themeSettings.dynamicColor,
        seedColor = Color(themeSettings.seedColor),
        paletteStyle = themeSettings.paletteStyle
    ) {
      com.abhinav.otapulse.core.ui.theme.MotionProvider {
        val reduceMotion = LocalReduceMotion.current
        val navigateToTab: (String) -> Unit = { route -> selectTopLevelTab(route, reduceMotion) }

        BackHandler(enabled = isOnTopLevelHost && pagerState.currentPage != 0) {
            coroutineScope.launch {
                if (reduceMotion) pagerState.scrollToPage(0) else pagerState.animateScrollToPage(0)
            }
        }

        CompositionLocalProvider(
            LocalNavBarHeight provides navBarHeight,
            LocalNavBarFabOffset provides fabOffset,
            LocalBottomBarController provides bottomBarState
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                floatingActionButton = {
                    if (!isWideScreen) {
                        AnimatedVisibility(
                            visible = showDownloadsAction && bottomBarState.isVisible,
                            enter = scaleIn() + fadeIn(),
                            exit = scaleOut() + fadeOut()
                        ) {
                            FloatingActionButton(
                                onClick = { navController.navigate(Screen.Downloads.route) },
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = CircleShape,
                                // Offset upward by the full measured bar height so the FAB clears the pill
                                modifier = Modifier.padding(bottom = fabOffset)
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (isDownloading) {
                                            Badge()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.tools_active_downloads_title))
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                if (isWideScreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AnimatedVisibility(
                            visible = showBottomBar,
                            enter = expandHorizontally() + fadeIn(),
                            exit = shrinkHorizontally() + fadeOut()
                        ) {
                            OtaPulseNavigationRail(
                                activeRoute = activeTabRoute,
                                isHolographic = isHolographic,
                                items = visibleBottomNavItems,
                                showDownloadsAction = showDownloadsAction,
                                isDownloading = isDownloading,
                                downloadProgress = downloadProgress,
                                onTabClick = { item, selected ->
                                    if (selected) {
                                        bottomBarState.emitScrollToTop(item.screen.route)
                                    } else {
                                        navigateToTab(item.screen.route)
                                    }
                                },
                                onTabLongClick = { item -> onQuickAction(item.screen) },
                                onDownloadsClick = { navController.navigate(Screen.Downloads.route) }
                            )
                        }
                        OtaPulseNavGraph(
                            navController = navController,
                            pagerState = pagerState,
                            visibleBottomNavItems = visibleBottomNavItems,
                            onSelectTab = navigateToTab,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        )
                    }
                } else {
                    OtaPulseNavGraph(
                        navController = navController,
                        pagerState = pagerState,
                        visibleBottomNavItems = visibleBottomNavItems,
                        onSelectTab = navigateToTab,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                }
            }

            // Overlay the floating split bottom navigation bar directly on top of the page content
            // so the background and cards flow all the way to the bottom of the screen behind the pill.
            // onGloballyPositioned captures the rendered height so LocalNavBarHeight stays accurate.
            if (!isWideScreen) {
                val navBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                AnimatedVisibility(
                    visible = showBottomBar && bottomBarState.isVisible,
                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onGloballyPositioned { coords ->
                            if (coords.size.height != bottomBarHeightPx) {
                                bottomBarHeightPx = coords.size.height
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = navBarsBottom + 12.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        OtaPulseBottomBar(
                            activeRoute = activeTabRoute,
                            pagerState = pagerState,
                            isHolographic = isHolographic,
                            items = visibleBottomNavItems,
                            onTabClick = { item, selected ->
                                if (selected) {
                                    bottomBarState.emitScrollToTop(item.screen.route)
                                } else {
                                    navigateToTab(item.screen.route)
                                }
                            },
                            onTabLongClick = { item -> onQuickAction(item.screen) }
                        )
                    }
                }
            }

            whatsNewData?.let { (version, changelog) ->
                WhatsNewSheet(
                    isVisible = true,
                    onDismiss = { whatsNewData = null },
                    version = version,
                    changelog = changelog
                )
            }

            if (showSupportDeveloperDialog) {
                SupportDeveloperDialog(
                    onDismiss = {
                        val prefs = context.getSharedPreferences("support_dialog_prefs", Context.MODE_PRIVATE)
                        prefs.edit().putLong("last_shown_time", System.currentTimeMillis()).apply()
                        showSupportDeveloperDialog = false
                    }
                )
            }
        }
        }
      }
    }
}

@Composable
private fun OtaPulseBottomBar(
    activeRoute: String,
    pagerState: PagerState,
    isHolographic: Boolean,
    items: List<BottomNavItem>,
    onTabClick: (BottomNavItem, Boolean) -> Unit,
    onTabLongClick: (BottomNavItem) -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val view = LocalView.current
    val holoConfig = OtaPulseTheme.holographicConfig
    val pillShape = CircleShape

    // Track (leftPx, widthPx, heightPx) of each tab inside the Row for the sliding pill indicator
    val itemBounds = remember { mutableStateMapOf<String, Triple<Float, Float, Int>>() }
    var isDragging by remember { mutableStateOf(false) }
    var dragHoveredRoute by remember { mutableStateOf<String?>(null) }
    val displayRoute = dragHoveredRoute ?: activeRoute
    val activeBounds = itemBounds[displayRoute]

    // Continuous 1:1 pill scrubbing when swiping the HorizontalPager
    val pagerInterpolatedBounds: Pair<Float, Float>? = if (!isDragging && !reduceMotion && pagerState.isScrollInProgress && items.isNotEmpty()) {
        val fromIdx = pagerState.currentPage.coerceIn(0, items.lastIndex)
        val offsetFraction = pagerState.currentPageOffsetFraction
        val toIdx = (if (offsetFraction >= 0f) fromIdx + 1 else fromIdx - 1).coerceIn(0, items.lastIndex)
        val fraction = kotlin.math.abs(offsetFraction).coerceIn(0f, 1f)
        val fromBounds = itemBounds[items[fromIdx].screen.route]
        val toBounds = itemBounds[items[toIdx].screen.route]
        if (fromBounds != null && toBounds != null) {
            val x = fromBounds.first + (toBounds.first - fromBounds.first) * fraction
            val w = fromBounds.second + (toBounds.second - fromBounds.second) * fraction
            x to w
        } else null
    } else null

    val animatedIndicatorOffsetX by animateDpAsState(
        targetValue = with(density) { (activeBounds?.first ?: 0f).toDp() },
        animationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else OtaPulseMotion.NavTabSpringDp,
        label = "nav_indicator_offset_x"
    )
    val animatedIndicatorWidth by animateDpAsState(
        targetValue = with(density) { (activeBounds?.second ?: 0f).toDp() },
        animationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else OtaPulseMotion.NavTabSpringDp,
        label = "nav_indicator_width"
    )
    val indicatorOffsetX = pagerInterpolatedBounds?.let { with(density) { it.first.toDp() } } ?: animatedIndicatorOffsetX
    val indicatorWidth = pagerInterpolatedBounds?.let { with(density) { it.second.toDp() } } ?: animatedIndicatorWidth

    val indicatorStretchX by animateFloatAsState(
        targetValue = if (!reduceMotion && isDragging) 1.05f else 1f,
        animationSpec = OtaPulseMotion.StackPressSpring,
        label = "nav_indicator_stretch_x"
    )
    val indicatorStretchY by animateFloatAsState(
        targetValue = if (!reduceMotion && isDragging) 0.96f else 1f,
        animationSpec = OtaPulseMotion.StackPressSpring,
        label = "nav_indicator_stretch_y"
    )
    val indicatorHeight = with(density) { (activeBounds?.third ?: 0).toDp() }

    val containerModifier = if (isHolographic) {
        Modifier
            .shadow(
                elevation = 16.dp,
                shape = pillShape,
                spotColor = HoloPrimary.copy(alpha = 0.5f),
                ambientColor = HoloSecondary.copy(alpha = 0.3f)
            )
            .holographicEdge(shape = pillShape, config = holoConfig)
            .clip(pillShape)
            .background(Color(0xFF0D0D1A).copy(alpha = 0.90f))
    } else {
        Modifier
            .shadow(
                elevation = 8.dp,
                shape = pillShape,
                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                ambientColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(pillShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = pillShape
            )
    }

    val indicatorColor = if (isHolographic) {
        HoloPrimary.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val indicatorBorder = if (isHolographic) {
        BorderStroke(1.dp, Brush.horizontalGradient(listOf(HoloPrimary, HoloSecondary)))
    } else {
        null
    }

    fun findRouteAtX(xPx: Float): String? {
        if (itemBounds.isEmpty()) return null
        return itemBounds.entries.firstOrNull { (_, bounds) ->
            xPx >= bounds.first && xPx <= bounds.first + bounds.second
        }?.key ?: itemBounds.entries.minByOrNull { (_, bounds) ->
            val center = bounds.first + bounds.second / 2f
            kotlin.math.abs(xPx - center)
        }?.key
    }

    Box(modifier = containerModifier) {
        Box(
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .pointerInput(items, activeRoute) {
                    var dragX = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragX = offset.x
                            val hit = findRouteAtX(dragX)
                            if (hit != null && hit != dragHoveredRoute) {
                                dragHoveredRoute = hit
                                if (hit != activeRoute) {
                                    view.haptic(HapticType.TICK)
                                }
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragX = (dragX + dragAmount).coerceIn(0f, size.width.toFloat())
                            val hit = findRouteAtX(dragX)
                            if (hit != null && hit != dragHoveredRoute) {
                                dragHoveredRoute = hit
                                view.haptic(HapticType.TICK)
                            }
                        },
                        onDragEnd = {
                            val targetRoute = dragHoveredRoute
                            isDragging = false
                            dragHoveredRoute = null
                            if (targetRoute != null && targetRoute != activeRoute) {
                                items.firstOrNull { it.screen.route == targetRoute }?.let { targetItem ->
                                    onTabClick(targetItem, false)
                                }
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragHoveredRoute = null
                        }
                    )
                }
        ) {
            if (activeBounds != null && indicatorWidth > 0.dp && indicatorHeight > 0.dp) {
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffsetX)
                        .width(indicatorWidth)
                        .height(indicatorHeight)
                        .graphicsLayer {
                            scaleX = indicatorStretchX
                            scaleY = indicatorStretchY
                        }
                        .clip(pillShape)
                        .then(
                            if (indicatorBorder != null) Modifier.border(indicatorBorder, pillShape) else Modifier
                        )
                        .background(indicatorColor)
                )
            }

            Row(
                modifier = Modifier
                    .animateContentSize(
                        animationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else OtaPulseMotion.NavTabEnterSpringSize
                    ),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = item.screen.route == displayRoute
                    val isActualSelected = item.screen.route == activeRoute
                    OtaPulseBottomBarItem(
                        item = item,
                        selected = selected,
                        isHolographic = isHolographic,
                        onBoundsChanged = { x, w, h ->
                            val existing = itemBounds[item.screen.route]
                            if (existing == null || existing.first != x || existing.second != w || existing.third != h) {
                                itemBounds[item.screen.route] = Triple(x, w, h)
                            }
                        },
                        onClick = { onTabClick(item, isActualSelected) },
                        onLongClick = { onTabLongClick(item) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OtaPulseBottomBarItem(
    item: BottomNavItem,
    selected: Boolean,
    isHolographic: Boolean,
    onBoundsChanged: (Float, Float, Int) -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val view = LocalView.current
    val reduceMotion = LocalReduceMotion.current
    val label = stringResource(id = item.labelRes)
    val itemShape = CircleShape

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // Smooth physics-based press scale
    val pressScale by animateFloatAsState(
        targetValue = if (!reduceMotion && isPressed) 0.94f else 1f,
        animationSpec = if (isPressed) OtaPulseMotion.StackPressSpring else OtaPulseMotion.StackReleaseSpring,
        label = "nav_item_scale"
    )

    // Animated internal padding to morph seamlessly with tab expansion
    val horizontalPadding by animateDpAsState(
        targetValue = if (selected) 14.dp else 11.dp,
        animationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else OtaPulseMotion.NavTabSpringDp,
        label = "nav_item_padding"
    )

    // Animated content/icon tint
    val targetContentColor = when {
        isHolographic -> if (selected) HoloSecondary else Color.White.copy(alpha = 0.65f)
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "nav_item_content_color"
    )

    // Subtle tactile bounce on active icon
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1.0f,
        animationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else OtaPulseMotion.NavTabIconSpring,
        label = "nav_item_icon_scale"
    )

    Box(
        modifier = Modifier
            .onGloballyPositioned { coords ->
                onBoundsChanged(
                    coords.positionInParent().x,
                    coords.size.width.toFloat(),
                    coords.size.height
                )
            }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(itemShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = contentColor),
                role = Role.Tab,
                onClick = {
                    view.haptic(HapticType.TICK)
                    onClick()
                },
                onLongClick = {
                    view.haptic(HapticType.HEAVY_CLICK)
                    onLongClick()
                }
            )
            .padding(
                horizontal = horizontalPadding,
                vertical = 10.dp
            )
            .semantics {
                this.role = Role.Tab
                this.selected = selected
                this.contentDescription = label
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Icon with crossfade transition between unselected and selected vectors
            Crossfade(
                targetState = selected,
                animationSpec = if (reduceMotion) androidx.compose.animation.core.snap() else tween(durationMillis = 200, easing = FastOutSlowInEasing),
                label = "nav_icon_crossfade"
            ) { isSel ->
                val iconModifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }

                if (item.iconRes != null) {
                    Icon(
                        painter = painterResource(id = item.iconRes),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = iconModifier
                    )
                } else {
                    Icon(
                        imageVector = if (isSel) item.selectedIcon else item.icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = iconModifier
                    )
                }
            }

            // Expanding label with spring transition
            AnimatedVisibility(
                visible = selected,
                enter = if (reduceMotion) fadeIn() else fadeIn(
                    animationSpec = tween(durationMillis = 200, delayMillis = 50, easing = FastOutSlowInEasing)
                ) + expandHorizontally(
                    animationSpec = OtaPulseMotion.NavTabEnterSpringSize,
                    expandFrom = Alignment.Start,
                    clip = true
                ),
                exit = if (reduceMotion) fadeOut() else fadeOut(
                    animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
                ) + shrinkHorizontally(
                    animationSpec = OtaPulseMotion.NavTabExitSpringSize,
                    shrinkTowards = Alignment.Start,
                    clip = true
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 0.1.sp
                        ),
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun DockedDownloadsButton(
    isHolographic: Boolean,
    isDownloading: Boolean,
    progress: Float?,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val holoConfig = OtaPulseTheme.holographicConfig
    val shape = CircleShape
    val containerColor = if (isHolographic) {
        Color(0xFF0D0D1A).copy(alpha = 0.90f)
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isHolographic) {
        HoloSecondary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    val containerModifier = if (isHolographic) {
        Modifier
            .shadow(
                elevation = 16.dp,
                shape = shape,
                spotColor = HoloPrimary.copy(alpha = 0.5f),
                ambientColor = HoloSecondary.copy(alpha = 0.3f)
            )
            .holographicEdge(shape = shape, config = holoConfig)
            .clip(shape)
            .background(containerColor)
    } else {
        Modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                ambientColor = Color.Black.copy(alpha = 0.08f)
            )
            .clip(shape)
            .background(containerColor)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                shape = shape
            )
    }

    Box(
        modifier = containerModifier
            .size(52.dp)
            .clickable {
                view.haptic(HapticType.CLICK)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        if (isDownloading) {
            if (progress != null) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(44.dp),
                    color = contentColor,
                    trackColor = contentColor.copy(alpha = 0.2f),
                    strokeWidth = 2.5.dp,
                    strokeCap = StrokeCap.Round
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(44.dp),
                    color = contentColor,
                    trackColor = contentColor.copy(alpha = 0.2f),
                    strokeWidth = 2.5.dp,
                    strokeCap = StrokeCap.Round
                )
            }
        }

        BadgedBox(
            badge = {
                if (isDownloading) {
                    Badge()
                }
            }
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = stringResource(R.string.tools_active_downloads_title),
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OtaPulseNavigationRail(
    activeRoute: String,
    isHolographic: Boolean,
    items: List<BottomNavItem>,
    showDownloadsAction: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float?,
    onTabClick: (BottomNavItem, Boolean) -> Unit,
    onTabLongClick: (BottomNavItem) -> Unit,
    onDownloadsClick: () -> Unit
) {
    val view = LocalView.current
    val holoConfig = OtaPulseTheme.holographicConfig
    val railShape = RoundedCornerShape(28.dp)

    val containerModifier = if (isHolographic) {
        Modifier
            .shadow(16.dp, railShape, spotColor = HoloPrimary.copy(alpha = 0.45f))
            .holographicEdge(shape = railShape, config = holoConfig)
            .clip(railShape)
            .background(Color(0xFF0D0D1A).copy(alpha = 0.90f))
    } else {
        Modifier
            .shadow(8.dp, railShape, spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
            .clip(railShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.94f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), railShape)
    }

    Column(
        modifier = Modifier
            .statusBarsPadding()
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = containerModifier.padding(vertical = 10.dp, horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            items.forEach { item ->
                val selected = item.screen.route == activeRoute
                val label = stringResource(id = item.labelRes)
                val bgColor = when {
                    selected && isHolographic -> HoloPrimary.copy(alpha = 0.28f)
                    selected -> MaterialTheme.colorScheme.primaryContainer
                    else -> Color.Transparent
                }
                val contentColor = when {
                    isHolographic -> if (selected) HoloSecondary else Color.White.copy(alpha = 0.65f)
                    selected -> MaterialTheme.colorScheme.onPrimaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(bgColor)
                        .combinedClickable(
                            role = Role.Tab,
                            onClick = {
                                view.haptic(HapticType.TICK)
                                onTabClick(item, selected)
                            },
                            onLongClick = {
                                view.haptic(HapticType.HEAVY_CLICK)
                                onTabLongClick(item)
                            }
                        )
                        .semantics {
                            this.role = Role.Tab
                            this.selected = selected
                            this.contentDescription = label
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (item.iconRes != null) {
                        Icon(
                            painter = painterResource(id = item.iconRes),
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.icon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showDownloadsAction,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut()
        ) {
            DockedDownloadsButton(
                isHolographic = isHolographic,
                isDownloading = isDownloading,
                progress = downloadProgress,
                onClick = onDownloadsClick
            )
        }
    }
}

