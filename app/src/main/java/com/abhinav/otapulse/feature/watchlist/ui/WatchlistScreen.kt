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

package com.abhinav.otapulse.feature.watchlist.ui


import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.lazy.itemsIndexed
import android.net.Uri
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.abhinav.otapulse.R
import com.abhinav.otapulse.core.common.FormatUtils
import com.abhinav.otapulse.core.common.HapticType
import com.abhinav.otapulse.core.common.OtaCardData
import com.abhinav.otapulse.core.common.OtaJsonOutputHelper
import com.abhinav.otapulse.core.common.OtaShareHelper
import com.abhinav.otapulse.core.common.haptic
import com.abhinav.otapulse.core.model.WatchlistDevice
import com.abhinav.otapulse.core.ui.ApplyDialogBlurEffect
import com.abhinav.otapulse.core.ui.components.OtaCard
import com.abhinav.otapulse.core.ui.components.OtaPrimaryButton
import com.abhinav.otapulse.core.ui.components.OtaSwitch
import com.abhinav.otapulse.core.ui.components.OtaTonalButton
import com.abhinav.otapulse.core.ui.components.OtaTopAppBar
import com.abhinav.otapulse.core.ui.components.StaggeredItem
import com.abhinav.otapulse.feature.browser.InAppBrowserActivity
import com.abhinav.otapulse.feature.devicecatalog.ui.OtaDetailsSheet
import com.abhinav.otapulse.feature.devicecatalog.ui.PartitionSelectDialog
import com.abhinav.otapulse.feature.otatools.ui.JsonOutputActivity
import com.abhinav.otapulse.feature.settings.ui.CheckIntervalDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchlistScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WatchlistViewModel = hiltViewModel()
) {
    val watchlist by viewModel.watchlist.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val checkIntervalHours by viewModel.checkIntervalHours.collectAsStateWithLifecycle()
    val checkIntervalMinutes by viewModel.checkIntervalMinutes.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    var showClearConfirm by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showIntervalDialog by remember { mutableStateOf(false) }

    // Toast handler
    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    WatchlistContent(
        watchlist = watchlist,
        uiState = uiState,
        checkIntervalHours = checkIntervalHours,
        checkIntervalMinutes = checkIntervalMinutes,
        onNavigateBack = onNavigateBack,
        onScanAll = { viewModel.scanAllDevices() },
        onShowAddCustom = { viewModel.showAddCustomDialog() },
        onShowInfoDialog = { showInfoDialog = true },
        onScanSingle = { device -> viewModel.scanSingleDevice(device) },
        onOpenDetails = { device -> viewModel.openOtaDetails(device) },
        onToggleEnabled = { id, enabled -> viewModel.setEnabled(id, enabled) },
        onRemoveDevice = { id -> viewModel.removeDevice(id) },
        onPromptClearAll = { showClearConfirm = true },
        onOpenIntervalDialog = { showIntervalDialog = true },
        onExportWatchlist = { uri -> viewModel.exportWatchlistToFile(uri) },
        onImportWatchlist = { uri -> viewModel.importWatchlistFromFile(uri) },
        modifier = modifier
    )

    // ── Check Interval Dialog (Clock-like) ──────────────────────────────────
    if (showIntervalDialog) {
        CheckIntervalDialog(
            currentHours = checkIntervalHours,
            currentMinutes = checkIntervalMinutes,
            onDismiss = { showIntervalDialog = false },
            onIntervalSelected = { hours, minutes ->
                viewModel.setCheckInterval(hours, minutes)
            }
        )
    }

    // ── Add Custom Device Dialog ────────────────────────────────────────────
    if (uiState.showAddCustomDialog) {
        AddCustomWatchlistDialog(
            onDismiss = { viewModel.dismissAddCustomDialog() },
            onAddDevice = { model, name, region, versionLetter, server, ruiVersion, nvId, imei, beta, language, reqMode, gray ->
                viewModel.addCustomDevice(
                    productModel = model,
                    productName = name,
                    region = region,
                    versionLetter = versionLetter,
                    server = server,
                    ruiVersion = ruiVersion,
                    nvId = nvId,
                    imei = imei,
                    beta = beta,
                    language = language,
                    reqMode = reqMode,
                    gray = gray
                )
            }
        )
    }

    // ── Clear All Confirmation Dialog ───────────────────────────────────────
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = {
                Text(
                    text = stringResource(R.string.watchlist_clear_all),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.watchlist_clear_confirm),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                ApplyDialogBlurEffect()
                TextButton(
                    onClick = {
                        view.haptic(HapticType.CLICK)
                        viewModel.clearAll()
                        showClearConfirm = false
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }

    // ── Info / Guide Dialog ────────────────────────────────────────────────
    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            confirmButton = {
                ApplyDialogBlurEffect()
                TextButton(onClick = { showInfoDialog = false }) {
                    Text(
                        text = stringResource(R.string.manual_got_it_btn),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Device Watchlist Guide",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Text(
                            text = "Automated Monitoring",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    item {
                        InfoDetailRow(
                            title = "Continuous Background Checks",
                            desc = "OTA Pulse schedules automated background checks to periodically query update servers for every enabled device in your watchlist."
                        )
                    }
                    item {
                        InfoDetailRow(
                            title = "Predefined Full Scan Matrix",
                            desc = "Full scans sweep across all 5 branch prefix letters (A, C, F, H, J), all 4 server endpoints (GL, CN, IN, EU), and multiple request modes (80 checks) to catch hidden or staged OTA releases."
                        )
                    }
                    item {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        )
                    }
                    item {
                        Text(
                            text = "Device Management",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                    item {
                        InfoDetailRow(
                            title = "Catalog & Custom Devices",
                            desc = "Add devices directly from the Device Catalog or tap '+ Add Custom' to specify custom model numbers, region codes, NV IDs, and carrier overrides."
                        )
                    }
                    item {
                        InfoDetailRow(
                            title = "Payload Inspection & Extraction",
                            desc = "View full changelogs, payload properties, JSON output trees, and directly extract boot, init_boot, or vendor partitions from any discovered build."
                        )
                    }
                }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }

    // ── Partition Select Dialog (if extracting partitions from details) ──────
    uiState.showPartitionDialog?.let { dialogData ->
        PartitionSelectDialog(
            data = dialogData,
            onDismiss = { viewModel.clearPartitionDialog() },
            onExtractPartitions = { url, versionName, partitionNames ->
                val id = viewModel.extractPartitions(url, versionName, partitionNames)
                viewModel.clearPartitionDialog()
                Toast.makeText(context, context.getString(R.string.toast_partition_extraction_started), Toast.LENGTH_SHORT).show()
                id
            },
            isStartingExtraction = uiState.isStartingExtraction,
            onClearStartingExtraction = { viewModel.clearStartingExtraction() }
        )
    }

    // ── OTA Details Sheet (Full changelog, partitions, download) ────────────
    uiState.selectedOtaUpdate?.let { ota ->
        OtaDetailsSheet(
            ota = ota,
            onDismiss = { viewModel.closeOtaDetails() },
            onDownload = { selected ->
                viewModel.startDownload(selected, uiState.selectedDeviceName, uiState.selectedRegion)
                viewModel.closeOtaDetails()
                Toast.makeText(context, context.getString(R.string.toast_download_started), Toast.LENGTH_SHORT).show()
            },
            onCopyLink = { url ->
                clipboardManager.setText(AnnotatedString(url))
                Toast.makeText(context, context.getString(R.string.toast_link_copied), Toast.LENGTH_SHORT).show()
            },
            onViewChangelog = { changelogUrl ->
                if (!changelogUrl.isNullOrBlank()) {
                    context.startActivity(InAppBrowserActivity.createIntent(context, changelogUrl, "Changelog"))
                }
            },
            onShare = { selected ->
                OtaShareHelper.shareOtaCard(
                    context,
                    OtaCardData(
                        deviceName = uiState.selectedDeviceName,
                        versionName = selected.versionName,
                        regionName = uiState.selectedRegion,
                        androidVersion = selected.realAndroidVersion?.removePrefix("Android ")?.trim(),
                        securityPatch = selected.securityPatch,
                        size = selected.size,
                        arbStatus = selected.arbStatus,
                        md5 = selected.md5,
                        downloadUrl = selected.url,
                        changelogUrl = selected.panelUrl,
                        nvId = selected.nvId16,
                        projectId = selected.oplusSeparateSoft,
                        buildDate = FormatUtils.formatBuildDate(selected),
                        targetVersion = selected.otaTargetVersion?.ifBlank { null } ?: selected.realOtaVersion?.ifBlank { null }
                    )
                )
            },
            onViewJson = { selected ->
                val otaWithJson = if (selected.rawJson.isNullOrBlank()) {
                    selected.copy(rawJson = OtaJsonOutputHelper.getJsonOutput(selected))
                } else {
                    selected
                }
                context.startActivity(JsonOutputActivity.createIntent(context, otaWithJson, uiState.selectedRegion))
            },
            isFetchingPartitions = uiState.isFetchingPartitions,
            onFetchPartitions = { selected -> viewModel.fetchExtractablePartitions(selected) },
            partitionDialogData = uiState.showPartitionDialog,
            onDismissPartitionDialog = { viewModel.clearPartitionDialog() },
            onExtractPartitions = { url, versionName, partitionNames ->
                val id = viewModel.extractPartitions(url, versionName, partitionNames)
                viewModel.clearPartitionDialog()
                id
            },
            isStartingExtraction = uiState.isStartingExtraction,
            onClearStartingExtraction = { viewModel.clearStartingExtraction() }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WatchlistContent(
    watchlist: List<WatchlistDevice>,
    uiState: WatchlistUiState,
    checkIntervalHours: Long,
    checkIntervalMinutes: Long,
    onNavigateBack: () -> Unit,
    onScanAll: () -> Unit,
    onShowAddCustom: () -> Unit,
    onShowInfoDialog: () -> Unit,
    onScanSingle: (WatchlistDevice) -> Unit,
    onOpenDetails: (WatchlistDevice) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onRemoveDevice: (String) -> Unit,
    onPromptClearAll: () -> Unit,
    onOpenIntervalDialog: () -> Unit,
    onExportWatchlist: (Uri) -> Unit = {},
    onImportWatchlist: (Uri) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val view = LocalView.current
    val listState = rememberLazyListState()
    var showSections by rememberSaveable { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { onExportWatchlist(it) }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onImportWatchlist(it) }
    }

    LaunchedEffect(Unit) { showSections = true }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            OtaTopAppBar(
                title = stringResource(R.string.watchlist_title),
                scrollBehavior = scrollBehavior,
                onNavigateBack = onNavigateBack,
                actions = {
                    var showOverflowMenu by remember { mutableStateOf(false) }

                    IconButton(onClick = {
                        view.haptic(HapticType.CLICK)
                        onShowInfoDialog()
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "Watchlist Guide",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Box {
                        IconButton(onClick = {
                            view.haptic(HapticType.CLICK)
                            showOverflowMenu = true
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Export Watchlist") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Upload,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    showOverflowMenu = false
                                    exportLauncher.launch("watchlist_backup.json")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import Watchlist") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null
                                    )
                                },
                                onClick = {
                                    view.haptic(HapticType.CLICK)
                                    showOverflowMenu = false
                                    importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                }
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── 1. Hero Header Gradient Card (Matching OTA Tools Look) ─────────
            item {
                StaggeredItem(visible = showSections, index = 0) {
                    OtaCard(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(16.dp))

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "WATCHLIST_DAEMON.sh",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }

                                    Text(
                                        text = stringResource(R.string.watchlist_title),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    Text(
                                        text = "Automated continuous background checks across branches (A, C, F, H, J), server endpoints, and request modes to discover firmware updates.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── 2. Daemon & Schedule Overview Card ───────────────────────────
            item {
                StaggeredItem(visible = showSections, index = 1) {
                    OtaCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            SectionHeader(
                                title = "Daemon & Schedule Overview",
                                icon = Icons.Rounded.Speed
                            )

                            // Status Badges Strip (FlowRow so no horizontal truncation)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // 1. Device Count Badge
                                StatusBadge(
                                    icon = Icons.Rounded.Smartphone,
                                    text = when (watchlist.size) {
                                        0 -> stringResource(R.string.watchlist_count_zero)
                                        1 -> stringResource(R.string.watchlist_count_singular)
                                        else -> stringResource(R.string.watchlist_count_plural, watchlist.size)
                                    },
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )

                                // 2. Daemon Status Badge
                                val isScanningAll = uiState.isScanningAll
                                StatusBadge(
                                    icon = if (isScanningAll) Icons.Rounded.Sync else Icons.Rounded.CheckCircle,
                                    text = if (isScanningAll) "Scanning all…" else if (watchlist.any { it.enabled }) "Daemon Active" else "Daemon Idle",
                                    containerColor = if (isScanningAll) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    contentColor = if (isScanningAll) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    isSpinning = isScanningAll
                                )

                                // 3. Schedule Interval Badge (Clickable clock interval picker)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                    onClick = {
                                        view.haptic(HapticType.CLICK)
                                        onOpenIntervalDialog()
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        val intervalText = when {
                                            checkIntervalHours == 0L && checkIntervalMinutes > 0L -> "Every ${checkIntervalMinutes}m"
                                            checkIntervalHours > 0L && checkIntervalMinutes == 0L -> "Every ${checkIntervalHours}h"
                                            checkIntervalHours > 0L && checkIntervalMinutes > 0L -> "Every ${checkIntervalHours}h ${checkIntervalMinutes}m"
                                            else -> "Every 15m"
                                        }
                                        Text(
                                            text = intervalText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }

                            // 50/50 Action Buttons Grid (Compact to prevent truncation)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OtaPrimaryButton(
                                    text = if (uiState.isScanningAll) "Scanning…" else "Full Scan",
                                    icon = if (uiState.isScanningAll) Icons.Rounded.Sync else Icons.Rounded.Speed,
                                    enabled = !uiState.isScanningAll && watchlist.any { it.enabled },
                                    compact = true,
                                    onClick = {
                                        view.haptic(HapticType.CLICK)
                                        onScanAll()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                )

                                OtaTonalButton(
                                    text = "Add Custom",
                                    icon = Icons.Rounded.Add,
                                    compact = true,
                                    onClick = {
                                        view.haptic(HapticType.CLICK)
                                        onShowAddCustom()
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

            // ── 3. Empty State Card ──────────────────────────────────────────
            if (watchlist.isEmpty()) {
                item {
                    StaggeredItem(visible = showSections, index = 2) {
                        OtaCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(36.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NotificationsNone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.watchlist_empty_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )

                                Text(
                                    text = stringResource(R.string.watchlist_empty_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                OtaPrimaryButton(
                                    text = stringResource(R.string.watchlist_add_custom_device),
                                    icon = Icons.Rounded.Add,
                                    onClick = {
                                        view.haptic(HapticType.CLICK)
                                        onShowAddCustom()
                                    },
                                    modifier = Modifier.fillMaxWidth(0.85f)
                                )
                            }
                        }
                    }
                }
            }

            // ── 4. Monitored Devices List ────────────────────────────────────
            if (watchlist.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Smartphone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Monitored Devices",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${watchlist.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        TextButton(
                            onClick = onPromptClearAll,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.watchlist_clear_all),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                itemsIndexed(watchlist, key = { _, it -> it.id }) { index, item ->
                    val isScanning = uiState.scanningDeviceIds.contains(item.id)
                    StaggeredItem(visible = showSections, index = index + 3) {
                        WatchlistItemCard(
                            item = item,
                            isScanning = isScanning,
                            onScan = { onScanSingle(item) },
                            onOpenDetails = { onOpenDetails(item) },
                            onToggleEnabled = { enabled -> onToggleEnabled(item.id, enabled) },
                            onRemove = { onRemoveDevice(item.id) }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WatchlistItemCard(
    item: WatchlistDevice,
    isScanning: Boolean,
    onScan: () -> Unit,
    onOpenDetails: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    val view = LocalView.current
    val hasUpdate = !item.lastCheckedVersion.isNullOrBlank() || item.latestOtaJson != null

    OtaCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── 1. Header: Device Info + Badges + Switch + Delete ─────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (item.enabled)
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (item.enabled) Icons.Rounded.Smartphone else Icons.Rounded.NotificationsPaused,
                            contentDescription = null,
                            tint = if (item.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Title: Full width available, bold and prominent without inline badge competition
                        Text(
                            text = item.deviceName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Subtitle: Badges + Config in a clean, elegant flow
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            // Region Badge
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = item.region,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            // Custom Badge
                            if (item.isCustom) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.watchlist_custom_badge),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            // Subtitle Details (omit redundant model repetition if already in deviceName)
                            val details = buildList {
                                val model = item.productModel.ifBlank { item.productName }
                                if (model.isNotBlank() && !item.deviceName.contains(model, ignoreCase = true)) {
                                    add(model)
                                }
                                val branch = item.currentLetter?.takeIf { it.isNotBlank() } ?: "A"
                                add("Branch $branch")
                                val srv = item.server?.takeIf { it.isNotBlank() } ?: "GL"
                                add(srv)
                            }.joinToString(" • ")

                            if (details.isNotBlank()) {
                                Text(
                                    text = details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Switch + Delete Controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OtaSwitch(
                        checked = item.enabled,
                        onCheckedChange = { enabled ->
                            view.haptic(if (enabled) HapticType.TOGGLE_ON else HapticType.TOGGLE_OFF)
                            onToggleEnabled(enabled)
                        }
                    )
                    IconButton(
                        onClick = {
                            view.haptic(HapticType.CLICK)
                            onRemove()
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.watchlist_remove),
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.75f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                thickness = 0.8.dp
            )

            // ── 2. Firmware Discovery / Status Section ────────────────────────
            if (isScanning) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Scanning branches & servers…",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else if (hasUpdate) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            view.haptic(HapticType.CLICK)
                            onOpenDetails()
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top: Clean status + Separated time
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Latest Firmware",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            val timeAgo = if (item.lastCheckedTime > 0) {
                                DateUtils.getRelativeTimeSpanString(item.lastCheckedTime).toString()
                            } else "Just now"
                            Text(
                                text = timeAgo,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        // Version string
                        Text(
                            text = item.lastCheckedVersion ?: "Update Discovered",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.2.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Bottom info: Size + Click prompt
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val meta = buildList {
                                item.latestSize?.let { add("Size: $it") }
                                if (item.reqMode.isNotBlank()) add("Mode: ${item.reqMode}")
                            }.joinToString(" • ")

                            Text(
                                text = meta.ifBlank { "Firmware ready" },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Details",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.watchlist_never_checked),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // ── 3. Bottom Dual Action Buttons (50/50 Split) ───────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OtaTonalButton(
                    text = if (isScanning) "Scanning…" else "Scan Now",
                    icon = Icons.Rounded.Sync,
                    enabled = !isScanning,
                    isLoading = isScanning,
                    compact = true,
                    onClick = {
                        view.haptic(HapticType.CLICK)
                        onScan()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                )

                OtaPrimaryButton(
                    text = "View Update",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    enabled = hasUpdate,
                    compact = true,
                    onClick = {
                        view.haptic(HapticType.CLICK)
                        onOpenDetails()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(
    icon: ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
    isSpinning: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val rotation = if (isSpinning) {
                val transition = rememberInfiniteTransition(label = "spin_badge")
                val angle by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(animation = tween(1000, easing = LinearEasing)),
                    label = "angle_badge"
                )
                angle
            } else 0f

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .size(14.dp)
                    .rotate(rotation)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor
            )
        }
    }
}

@Composable
private fun MetadataPill(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun InfoDetailRow(title: String, desc: String) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        )
        Text(
            text = desc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
