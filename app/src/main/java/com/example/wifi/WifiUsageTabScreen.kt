package com.example.wifi

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.WifiMonitorCockpitContent
import com.example.WifiMonitorSettingsDialog
import com.example.ui.theme.CardDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(ExperimentalLayoutApi::class)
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
    var showAddInput by remember { mutableStateOf(false) }
    var newNetworkName by remember { mutableStateOf("") }
    var pendingSwitchTarget by remember { mutableStateOf<String?>(null) }
    var showAllApps by remember { mutableStateOf(false) }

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
                viewModel.refreshAll(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAll(context)
        while (isActive) {
            delay(2_000L)
            viewModel.sampleLive(context)
        }
    }

    if (showWifiSettingsDialog) {
        WifiMonitorSettingsDialog(
            context = context,
            onDismiss = { showWifiSettingsDialog = false },
            onConfigChanged = { wifiConfigVersion++ }
        )
    }

    // "Forgot to switch?" session move prompt when activating another network with recent session bytes
    pendingSwitchTarget?.let { targetName ->
        val sourceName = if (uiState.currentSessionNetwork == WifiSsidTrackerEngine.UNASSIGNED_WIFI_LABEL) {
            "Unassigned Wi-Fi"
        } else {
            uiState.currentSessionNetwork
        }
        AlertDialog(
            onDismissRequest = { pendingSwitchTarget = null },
            containerColor = CardDark,
            titleContentColor = inkLight,
            textContentColor = inkDim,
            title = {
                Text(
                    text = stringResource(id = R.string.wifi_switch_dialog_title, targetName),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = stringResource(
                        id = R.string.wifi_switch_dialog_desc,
                        uiState.currentSessionFormatted,
                        sourceName,
                        uiState.currentSessionStartTime.ifBlank { "earlier" }
                    ),
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.activateNetwork(context, targetName, moveCurrentSession = true)
                        pendingSwitchTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = emeraldGreen,
                        contentColor = Color(0xFF04140B)
                    ),
                    modifier = Modifier.testTag("wifi_move_session_confirm")
                ) {
                    Text(
                        text = stringResource(
                            id = R.string.wifi_switch_move_session,
                            uiState.currentSessionFormatted,
                            targetName
                        ),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.activateNetwork(context, targetName, moveCurrentSession = false)
                        pendingSwitchTarget = null
                    },
                    modifier = Modifier.testTag("wifi_switch_from_now_btn")
                ) {
                    Text(
                        text = stringResource(id = R.string.wifi_switch_from_now),
                        color = neonCyan,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        )
    }

    val submitNewNetwork: () -> Unit = {
        val trimmed = newNetworkName.trim()
        if (trimmed.isNotBlank()) {
            viewModel.addManualNetwork(context, trimmed, activateImmediately = false)
            newNetworkName = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
            .testTag("wifi_tab_screen")
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // 1. Top Section Header & Quick Add Network Button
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

            Button(
                onClick = { showAddInput = !showAddInput },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("wifi_header_add_network_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = neonCyan.copy(alpha = 0.16f),
                    contentColor = neonCyan
                ),
                border = BorderStroke(1.dp, neonCyan.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(id = R.string.wifi_manual_add_network),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Existing Wi-Fi Totals & Live Telemetry Cockpit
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

        // 3. Unassigned / Router-Switch Safeguard Banner (appears automatically when Wi-Fi switches to an unrecognized router)
        AnimatedVisibility(
            visible = uiState.isPendingUnassignedSwitch || uiState.unassignedBytes >= 64L * 1024L,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .border(1.dp, signalOrange.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .testTag("wifi_unassigned_switch_banner"),
                colors = CardDefaults.cardColors(containerColor = signalOrange.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = signalOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(
                                id = R.string.wifi_unassigned_banner_title,
                                uiState.unassignedFormatted
                            ),
                            color = inkLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = stringResource(id = R.string.wifi_unassigned_banner_desc),
                        color = inkDim,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                    if (uiState.networks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.networks.forEach { net ->
                                Button(
                                    onClick = { viewModel.assignUnassignedTo(context, net.ssid) },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("wifi_assign_chip_${net.ssid}"),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = emeraldGreen.copy(alpha = 0.18f),
                                        contentColor = emeraldGreen
                                    ),
                                    border = BorderStroke(1.dp, emeraldGreen.copy(alpha = 0.55f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = net.ssid,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Today's Wi-Fi Networks (Manual Activation + Smart Auto-Match) + Total Wi-Fi Row
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, neonCyan.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                .testTag("wifi_ssid_usage_section"),
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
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
                                id = R.string.wifi_manual_section_subtitle,
                                uiState.todayDate
                            ),
                            color = inkDim,
                            fontSize = 11.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showAddInput = !showAddInput },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("wifi_inline_add_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(id = R.string.wifi_manual_add_network),
                                tint = emeraldGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.refreshAll(context) },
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
                }

                // Inline Quick-Add Input Bar
                AnimatedVisibility(
                    visible = showAddInput || uiState.networks.isEmpty(),
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newNetworkName,
                                onValueChange = { newNetworkName = it },
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        text = stringResource(id = R.string.wifi_manual_add_hint),
                                        color = inkDim.copy(alpha = 0.7f),
                                        fontSize = 12.sp
                                    )
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submitNewNetwork() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = inkLight,
                                    unfocusedTextColor = inkLight,
                                    focusedBorderColor = neonCyan,
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                                    cursorColor = neonCyan
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wifi_add_network_input")
                            )

                            Button(
                                onClick = submitNewNetwork,
                                enabled = newNetworkName.isNotBlank(),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 52.dp)
                                    .testTag("wifi_add_network_submit"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = emeraldGreen,
                                    contentColor = Color(0xFF04140B),
                                    disabledContainerColor = Color.White.copy(alpha = 0.08f),
                                    disabledContentColor = inkDim
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.save),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (uiState.networks.isEmpty() && uiState.earlierTodayBytes == 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x0DFFFFFF))
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = null,
                                tint = neonCyan.copy(alpha = 0.75f),
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(id = R.string.wifi_manual_empty_title),
                                color = inkLight,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(id = R.string.wifi_manual_empty_desc),
                                color = inkDim,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.networks.forEach { network ->
                            ManualWifiNetworkRowCard(
                                row = network,
                                neonCyan = neonCyan,
                                emeraldGreen = emeraldGreen,
                                trackBlue = trackBlue,
                                alertPink = alertPink,
                                inkLight = inkLight,
                                inkDim = inkDim,
                                onActivate = {
                                    val hasMovableSession =
                                        uiState.currentSessionNetwork.isNotBlank() &&
                                            uiState.currentSessionNetwork != network.ssid &&
                                            uiState.currentSessionBytes >= 64L * 1024L
                                    if (hasMovableSession) {
                                        pendingSwitchTarget = network.ssid
                                    } else {
                                        viewModel.activateNetwork(
                                            context = context,
                                            name = network.ssid,
                                            moveCurrentSession = false
                                        )
                                    }
                                },
                                onPause = { viewModel.pauseTracking(context) },
                                onDelete = { viewModel.removeManualNetwork(context, network.ssid) }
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

                if (!uiState.activeNetworkName.isNullOrBlank() && uiState.currentSessionBytes >= 64L * 1024L) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(
                            id = R.string.wifi_session_hint_fmt,
                            uiState.currentSessionFormatted,
                            uiState.activeNetworkName.orEmpty()
                        ),
                        color = inkDim,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Spacer(modifier = Modifier.height(12.dp))

                // Total Wi-Fi Usage Row directly under the networks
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

        // 5. Per-App Internet Usage Section
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, trackBlue.copy(alpha = 0.28f), RoundedCornerShape(20.dp))
                .testTag("wifi_app_usage_section"),
            colors = CardDefaults.cardColors(containerColor = CardDark),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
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
                                imageVector = Icons.Default.Apps,
                                contentDescription = null,
                                tint = trackBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.wifi_app_usage_title),
                                color = inkLight,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(id = R.string.wifi_app_usage_subtitle),
                            color = inkDim,
                            fontSize = 11.sp
                        )
                    }

                    if (uiState.isLoadingAppUsage) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = trackBlue
                        )
                    } else {
                        IconButton(
                            onClick = { viewModel.refreshAll(context) },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("wifi_app_usage_refresh")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(id = R.string.wifi_ssid_refresh_cd),
                                tint = trackBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Filter Chips: All / Wi-Fi / Mobile
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppUsageFilterChip(
                        label = stringResource(id = R.string.wifi_app_usage_filter_all),
                        selected = uiState.appUsageFilter == AppUsageTransportFilter.ALL,
                        accentColor = neonCyan,
                        inkDim = inkDim,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wifi_app_filter_all"),
                        onClick = { viewModel.setAppUsageFilter(context, AppUsageTransportFilter.ALL) }
                    )
                    AppUsageFilterChip(
                        label = stringResource(id = R.string.wifi_app_usage_filter_wifi),
                        selected = uiState.appUsageFilter == AppUsageTransportFilter.WIFI,
                        accentColor = emeraldGreen,
                        inkDim = inkDim,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wifi_app_filter_wifi"),
                        onClick = { viewModel.setAppUsageFilter(context, AppUsageTransportFilter.WIFI) }
                    )
                    AppUsageFilterChip(
                        label = stringResource(id = R.string.wifi_app_usage_filter_mobile),
                        selected = uiState.appUsageFilter == AppUsageTransportFilter.MOBILE,
                        accentColor = signalOrange,
                        inkDim = inkDim,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wifi_app_filter_mobile"),
                        onClick = { viewModel.setAppUsageFilter(context, AppUsageTransportFilter.MOBILE) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!uiState.hasUsageAccessPermission) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(signalOrange.copy(alpha = 0.10f))
                            .border(1.dp, signalOrange.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = signalOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(id = R.string.wifi_app_usage_perm_title),
                                    color = inkLight,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(id = R.string.wifi_app_usage_perm_desc),
                                color = inkDim,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                    }
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Throwable) {
                                        try {
                                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                        } catch (_: Throwable) {
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("wifi_enable_usage_access_btn"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = signalOrange.copy(alpha = 0.22f),
                                    contentColor = signalOrange
                                ),
                                border = BorderStroke(1.dp, signalOrange.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = stringResource(id = R.string.network_usage_grant_btn),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                } else if (uiState.appUsageList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x0DFFFFFF))
                            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.wifi_app_usage_empty),
                            color = inkDim,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    val displayedApps = if (showAllApps) uiState.appUsageList else uiState.appUsageList.take(8)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        displayedApps.forEach { app ->
                            AppNetworkUsageRowCard(
                                item = app,
                                accentColor = when (uiState.appUsageFilter) {
                                    AppUsageTransportFilter.ALL -> trackBlue
                                    AppUsageTransportFilter.WIFI -> emeraldGreen
                                    AppUsageTransportFilter.MOBILE -> signalOrange
                                },
                                inkLight = inkLight,
                                inkDim = inkDim
                            )
                        }
                    }

                    if (uiState.appUsageList.size > 8) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showAllApps = !showAllApps },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("wifi_app_usage_show_all_btn"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, trackBlue.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = if (showAllApps) {
                                    stringResource(id = R.string.wifi_app_usage_show_less)
                                } else {
                                    stringResource(id = R.string.wifi_app_usage_show_all, uiState.appUsageList.size)
                                },
                                color = trackBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun ManualWifiNetworkRowCard(
    row: WifiSsidRowUi,
    neonCyan: Color,
    emeraldGreen: Color,
    trackBlue: Color,
    alertPink: Color,
    inkLight: Color,
    inkDim: Color,
    onActivate: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit
) {
    val rowAccent = if (row.isCurrentlyActive) emeraldGreen else neonCyan
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (row.isCurrentlyActive) emeraldGreen.copy(alpha = 0.08f) else Color(0x0EFFFFFF))
            .border(
                1.dp,
                if (row.isCurrentlyActive) emeraldGreen.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.07f),
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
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
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (row.isCurrentlyActive) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(emeraldGreen.copy(alpha = 0.2f))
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
                        } else if (row.hasRouterFingerprint) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = stringResource(id = R.string.wifi_manual_auto_linked),
                                tint = neonCyan.copy(alpha = 0.8f),
                                modifier = Modifier.size(12.dp)
                            )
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

            Spacer(modifier = Modifier.width(8.dp))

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
            if (row.shareFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = row.shareFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (row.isCurrentlyActive) emeraldGreen else trackBlue)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (row.isCurrentlyActive) {
                OutlinedButton(
                    onClick = onPause,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("wifi_pause_btn_${row.ssid}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, emeraldGreen.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = null,
                        tint = emeraldGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(id = R.string.wifi_manual_pause),
                        color = emeraldGreen,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = onActivate,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("wifi_activate_btn_${row.ssid}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = neonCyan.copy(alpha = 0.16f),
                        contentColor = neonCyan
                    ),
                    border = BorderStroke(1.dp, neonCyan.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(id = R.string.wifi_manual_activate),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (row.isManualProfile) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("wifi_delete_btn_${row.ssid}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(id = R.string.wifi_delete_network_cd),
                        tint = alertPink.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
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

@Composable
private fun AppUsageFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    inkDim: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accentColor.copy(alpha = 0.18f) else Color(0x0DFFFFFF))
            .border(
                1.dp,
                if (selected) accentColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                color = if (selected) accentColor else inkDim,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AppNetworkUsageRowCard(
    item: AppNetworkUsageItem,
    accentColor: Color,
    inkLight: Color,
    inkDim: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x0BFFFFFF))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("wifi_app_row_${item.packageName}")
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
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.iconBitmap != null) {
                        Image(
                            bitmap = item.iconBitmap,
                            contentDescription = item.appName,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Android,
                            contentDescription = item.appName,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.appName,
                        color = inkLight,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.formattedBreakdown,
                        color = inkDim,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = item.formattedTotal,
                color = accentColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Black
            )
        }

        Spacer(modifier = Modifier.height(7.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = item.shareFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor.copy(alpha = 0.85f))
            )
        }
    }
}
