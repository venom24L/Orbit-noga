package com.example.wifi

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiFind
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.WifiMonitorCockpitContent
import com.example.WifiMonitorSettingsDialog
import com.example.ui.theme.CardDark
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun WifiUsageTabScreen(
    context: Context,
    accentColor: Color,
    viewModel: WifiUsageViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    var showWifiSettingsDialog by remember { mutableStateOf(false) }
    var wifiConfigVersion by remember { mutableIntStateOf(0) }

    val neonCyan = Color(0xFF00F0FF)
    val signalOrange = Color(0xFFFF6B35)
    val trackBlue = Color(0xFF3D9BFF)
    val emeraldGreen = Color(0xFF00E676)
    val alertPink = Color(0xFFFF2A85)
    val inkLight = Color(0xFFEEF0F6)
    val inkDim = Color(0xFF8E95AA)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndSample(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshPermissionsAndSample(context)
        while (isActive) {
            delay(2_000L)
            viewModel.sampleLive(context)
        }
    }

    val checkpointStore = remember { WifiSsidCheckpointStore(context) }
    var permissionRequestedBefore by remember {
        mutableStateOf(checkpointStore.hasRequestedSsidPermission())
    }

    val ssidPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { results ->
            checkpointStore.markSsidPermissionRequested()
            permissionRequestedBefore = true
            if (results.values.all { it }) {
                WifiUsageTrackerService.refreshAfterPermissionGrant(context)
            }
            viewModel.refreshPermissionsAndSample(context)
        }
    )

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {
            if (uiState.isTrackerEnabled) {
                WifiUsageTrackerService.start(context)
            }
            viewModel.refreshPermissionsAndSample(context)
        }
    )

    if (showWifiSettingsDialog) {
        WifiMonitorSettingsDialog(
            context = context,
            onDismiss = { showWifiSettingsDialog = false },
            onConfigChanged = { wifiConfigVersion++ }
        )
    }

    val pulseTransition = rememberInfiniteTransition(label = "WifiSsidActivePulse")
    val activePulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "activePulseAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
            .testTag("wifi_tab_screen")
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // 1. Top Section Header & Foreground Tracker Status Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.wifi_section_eyebrow),
                    color = neonCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(id = R.string.wifi_section_title),
                    color = inkLight,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (uiState.isTrackerServiceRunning) Color(0x2200E676) else Color(0x22FF2A85)
                    )
                    .border(
                        1.dp,
                        if (uiState.isTrackerServiceRunning) emeraldGreen else alertPink,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        if (!uiState.isTrackerServiceRunning) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            viewModel.setTrackerEnabled(context, true)
                        } else {
                            viewModel.setTrackerEnabled(context, false)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("wifi_tracker_status_pill"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (uiState.isTrackerServiceRunning) {
                                    emeraldGreen.copy(alpha = activePulseAlpha)
                                } else {
                                    alertPink
                                }
                            )
                    )
                    Text(
                        text = if (uiState.isTrackerServiceRunning) {
                            stringResource(id = R.string.wifi_tracker_active_badge)
                        } else {
                            stringResource(id = R.string.wifi_tracker_paused_badge)
                        },
                        color = if (uiState.isTrackerServiceRunning) emeraldGreen else alertPink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Permission Denied / Location Disabled Banner (graceful non-crashing handling)
        AnimatedVisibility(
            visible = !uiState.hasSsidPermission ||
                uiState.accessStatus == WifiSsidAccessStatus.LOCATION_SERVICES_DISABLED,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val isLocationOff = uiState.hasSsidPermission &&
                uiState.accessStatus == WifiSsidAccessStatus.LOCATION_SERVICES_DISABLED
            val isCoarseOnly = !uiState.hasSsidPermission &&
                WifiSsidResolver.hasCoarseWithoutFine(context)
            val bannerColor = if (isLocationOff) signalOrange else alertPink
            val requiredPerms = WifiSsidResolver.requiredRuntimePermissions()
            val activity = context as? Activity
            val shouldOpenSettings = permissionRequestedBefore && activity != null &&
                requiredPerms.any { perm ->
                    ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED &&
                        !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm)
                }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .border(1.dp, bannerColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .testTag("wifi_ssid_permission_banner"),
                colors = CardDefaults.cardColors(containerColor = bannerColor.copy(alpha = 0.10f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isLocationOff) Icons.Default.LocationOff else Icons.Default.Security,
                            contentDescription = null,
                            tint = bannerColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isLocationOff) {
                                stringResource(id = R.string.wifi_location_off_title)
                            } else {
                                stringResource(id = R.string.wifi_ssid_perm_title)
                            },
                            color = inkLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = when {
                            isLocationOff -> stringResource(id = R.string.wifi_location_off_desc)
                            isCoarseOnly -> stringResource(id = R.string.wifi_ssid_perm_desc_precise)
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                                stringResource(id = R.string.wifi_ssid_perm_desc_api33)
                            else -> stringResource(id = R.string.wifi_ssid_perm_desc_legacy)
                        },
                        color = inkDim,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (isLocationOff) {
                                try {
                                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                } catch (_: Throwable) {
                                }
                            } else if (shouldOpenSettings) {
                                try {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    context.startActivity(intent)
                                } catch (_: Throwable) {
                                }
                            } else {
                                ssidPermissionLauncher.launch(requiredPerms)
                            }
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("wifi_grant_ssid_permission_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = bannerColor.copy(alpha = 0.20f),
                            contentColor = bannerColor
                        ),
                        border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = when {
                                isLocationOff -> stringResource(id = R.string.wifi_open_location_settings)
                                shouldOpenSettings -> stringResource(id = R.string.wifi_open_app_settings)
                                else -> stringResource(id = R.string.wifi_grant_ssid_permission)
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // 3. Existing Wi-Fi Totals & Live Telemetry Cockpit
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, neonCyan.copy(alpha = 0.25f), RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                WifiMonitorCockpitContent(
                    context = context,
                    accentColor = accentColor,
                    onOpenSettings = { showWifiSettingsDialog = true },
                    configVersion = wifiConfigVersion
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4. NEW Per-SSID Today's Wi-Fi Usage Section (Under the existing totals)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, neonCyan.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                .testTag("wifi_ssid_usage_section"),
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Router,
                                contentDescription = null,
                                tint = neonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.wifi_ssid_section_title),
                                color = inkLight,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                id = R.string.wifi_ssid_section_subtitle,
                                uiState.todayDate
                            ),
                            color = inkDim,
                            fontSize = 11.sp
                        )
                    }

                    IconButton(
                        onClick = { viewModel.refreshPermissionsAndSample(context) },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("wifi_ssid_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(id = R.string.wifi_ssid_refresh_cd),
                            tint = neonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (uiState.networks.isEmpty() && uiState.earlierTodayBytes == 0L) {
                    // Empty state for today
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x0DFFFFFF))
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.WifiFind,
                                contentDescription = null,
                                tint = neonCyan.copy(alpha = 0.7f),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(
                                    id = if (!uiState.hasSsidPermission) {
                                        R.string.wifi_ssid_empty_perm_title
                                    } else {
                                        R.string.wifi_ssid_empty_title
                                    }
                                ),
                                color = inkLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    id = if (!uiState.hasSsidPermission) {
                                        R.string.wifi_ssid_empty_perm_desc
                                    } else {
                                        R.string.wifi_ssid_empty_desc
                                    }
                                ),
                                color = inkDim,
                                fontSize = 11.sp
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.networks.forEach { network ->
                            WifiSsidUsageRowCard(
                                row = network,
                                neonCyan = neonCyan,
                                emeraldGreen = emeraldGreen,
                                trackBlue = trackBlue,
                                inkLight = inkLight,
                                inkDim = inkDim
                            )
                        }
                        if (uiState.earlierTodayBytes > 0L) {
                            EarlierTodayUsageRowCard(
                                formattedUsage = uiState.earlierTodayFormatted,
                                shareFraction = uiState.earlierTodayShareFraction,
                                accentColor = signalOrange,
                                inkLight = inkLight,
                                inkDim = inkDim
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(modifier = Modifier.height(12.dp))

                // Total row for today's Wi-Fi usage across all tracked SSIDs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(neonCyan.copy(alpha = 0.12f))
                        .border(1.dp, neonCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("wifi_ssid_total_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.wifi_ssid_total_today_label),
                            color = inkLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                id = R.string.wifi_ssid_total_networks_fmt,
                                uiState.networks.size
                            ),
                            color = inkDim,
                            fontSize = 10.5.sp
                        )
                    }

                    Text(
                        text = uiState.totalTodayFormatted,
                        color = neonCyan,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.testTag("wifi_ssid_total_value")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 5. Background Foreground Tracker Service Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)),
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (uiState.isTrackerServiceRunning) {
                                    emeraldGreen.copy(alpha = 0.15f)
                                } else {
                                    trackBlue.copy(alpha = 0.15f)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sensors,
                            contentDescription = null,
                            tint = if (uiState.isTrackerServiceRunning) emeraldGreen else trackBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.wifi_bg_tracker_title),
                            color = inkLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(id = R.string.wifi_bg_tracker_desc),
                            color = inkDim,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Switch(
                    checked = uiState.isTrackerEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        viewModel.setTrackerEnabled(context, enabled)
                    },
                    modifier = Modifier.testTag("wifi_bg_tracker_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = emeraldGreen,
                        uncheckedThumbColor = Color(0xFF9E9E9E),
                        uncheckedTrackColor = Color(0xFF2A2E3D),
                        uncheckedBorderColor = Color.Transparent
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun WifiSsidUsageRowCard(
    row: WifiSsidRowUi,
    neonCyan: Color,
    emeraldGreen: Color,
    trackBlue: Color,
    inkLight: Color,
    inkDim: Color
) {
    val rowAccent = if (row.isCurrentlyActive) emeraldGreen else neonCyan
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x0EFFFFFF))
            .border(
                1.dp,
                if (row.isCurrentlyActive) emeraldGreen.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.07f),
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 12.dp, vertical = 11.dp)
            .testTag("wifi_ssid_row_${row.ssid}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowAccent.copy(alpha = 0.14f))
                        .border(1.dp, rowAccent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = rowAccent,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = row.ssid,
                            color = inkLight,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (row.isCurrentlyActive) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(emeraldGreen.copy(alpha = 0.18f))
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.wifi_ssid_active_badge),
                                    color = emeraldGreen,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = if (row.isCurrentlyActive) emeraldGreen else inkDim,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = row.activeTimeRange,
                            color = if (row.isCurrentlyActive) emeraldGreen else inkDim,
                            fontSize = 11.sp,
                            fontWeight = if (row.isCurrentlyActive) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = row.formattedUsage,
                color = if (row.isCurrentlyActive) emeraldGreen else neonCyan,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = row.shareFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (row.isCurrentlyActive) emeraldGreen else trackBlue)
            )
        }
    }
}

@Composable
private fun EarlierTodayUsageRowCard(
    formattedUsage: String,
    shareFraction: Float,
    accentColor: Color,
    inkLight: Color,
    inkDim: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x0BFFFFFF))
            .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp)
            .testTag("wifi_earlier_today_row")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.wifi_earlier_today_title),
                        color = inkLight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(id = R.string.wifi_earlier_today_desc),
                        color = inkDim,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = formattedUsage,
                color = accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = shareFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor.copy(alpha = 0.85f))
            )
        }
    }
}
