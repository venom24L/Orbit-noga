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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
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
import com.example.ui.components.OrbitEmptyStateCard
import com.example.ui.components.OrbitProportionalBar
import com.example.ui.components.OrbitRadii
import com.example.ui.components.OrbitScreenHeader
import com.example.ui.components.OrbitSectionCard
import com.example.ui.components.OrbitStatusPill
import com.example.ui.theme.OrbitNumericStyles
import com.example.ui.theme.OrbitTheme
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
    var showUnassignedNewNetworkInput by remember { mutableStateOf(false) }
    var unassignedNewNetworkName by remember { mutableStateOf("") }
    var moveSourceRow by remember { mutableStateOf<WifiSsidRowUi?>(null) }
    var showAssignEarlierDialog by remember { mutableStateOf(false) }

    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val telemetryCyan = ext.telemetryCyan
    val statusWarning = ext.statusWarning
    val telemetryBlue = ext.telemetryBlue
    val statusSuccess = ext.statusSuccess
    val statusDanger = ext.statusDanger
    val inkLight = cs.onSurface
    val inkDim = cs.onSurfaceVariant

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
            stringResource(id = R.string.monthly_network_unassigned)
        } else {
            uiState.currentSessionNetwork
        }
        AlertDialog(
            onDismissRequest = { pendingSwitchTarget = null },
            containerColor = cs.surfaceContainerHighest,
            titleContentColor = inkLight,
            textContentColor = inkDim,
            shape = RoundedCornerShape(OrbitRadii.cardLarge),
            title = {
                Text(
                    text = stringResource(id = R.string.wifi_switch_dialog_title, targetName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(
                        id = R.string.wifi_switch_dialog_desc,
                        uiState.currentSessionFormatted,
                        sourceName,
                        uiState.currentSessionStartTime.ifBlank { stringResource(id = R.string.wifi_session_earlier) }
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.activateNetwork(context, targetName, moveCurrentSession = true)
                        pendingSwitchTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = statusSuccess,
                        contentColor = if (ext.isDark) Color(0xFF04140B) else Color.White
                    ),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("wifi_move_session_confirm")
                ) {
                    Text(
                        text = stringResource(
                            id = R.string.wifi_switch_move_session,
                            uiState.currentSessionFormatted,
                            targetName
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.activateNetwork(context, targetName, moveCurrentSession = false)
                        pendingSwitchTarget = null
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("wifi_switch_from_now_btn")
                ) {
                    Text(
                        text = stringResource(id = R.string.wifi_switch_from_now),
                        color = telemetryCyan,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        )
    }

    // Manual usage transfer dialog ("forgot to switch" recovery to existing or brand-new network)
    moveSourceRow?.let { sourceRow ->
        MoveUsageDialog(
            sourceRow = sourceRow,
            existingNetworks = uiState.networks,
            currentSessionNetwork = uiState.currentSessionNetwork,
            currentSessionBytes = uiState.currentSessionBytes,
            onDismiss = { moveSourceRow = null },
            onConfirm = { targetName, bytesToMove, activateAfter ->
                viewModel.moveUsageBetweenNetworks(
                    context = context,
                    fromName = sourceRow.ssid,
                    toName = targetName,
                    bytesToMove = bytesToMove,
                    activateAfterMove = activateAfter
                )
                moveSourceRow = null
            }
        )
    }

    if (showAssignEarlierDialog && uiState.earlierTodayBytes >= 64L * 1024L) {
        AssignEarlierUsageDialog(
            earlierBytes = uiState.earlierTodayBytes,
            earlierFormatted = uiState.earlierTodayFormatted,
            existingNetworks = uiState.networks,
            onDismiss = { showAssignEarlierDialog = false },
            onConfirm = { targetName, activateAfter ->
                viewModel.assignEarlierTodayTo(
                    context = context,
                    toName = targetName,
                    bytesToAssign = uiState.earlierTodayBytes,
                    activateAfterAssign = activateAfter
                )
                showAssignEarlierDialog = false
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
        OrbitScreenHeader(
            eyebrow = stringResource(id = R.string.wifi_section_eyebrow),
            title = stringResource(id = R.string.wifi_section_title),
            eyebrowColor = telemetryCyan,
            trailing = {
                Button(
                    onClick = { showAddInput = !showAddInput },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("wifi_header_add_network_button"),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        focusedElevation = 0.dp,
                        hoveredElevation = 0.dp,
                        disabledElevation = 0.dp
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(id = R.string.wifi_manual_add_network),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Existing Wi-Fi Totals & Live Telemetry Cockpit
        OrbitSectionCard(
            borderColor = telemetryCyan.copy(alpha = 0.28f),
            contentPadding = PaddingValues(16.dp)
        ) {
            WifiMonitorCockpitContent(
                context = context,
                accentColor = accentColor,
                onOpenSettings = { showWifiSettingsDialog = true },
                configVersion = wifiConfigVersion
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. Unassigned / Router-Switch Safeguard Banner (appears automatically when Wi-Fi switches to an unrecognized router)
        AnimatedVisibility(
            visible = uiState.isPendingUnassignedSwitch || uiState.unassignedBytes >= 64L * 1024L,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val showNewInputInline = showUnassignedNewNetworkInput || uiState.networks.isEmpty()
            OrbitSectionCard(
                modifier = Modifier
                    .padding(bottom = 14.dp)
                    .testTag("wifi_unassigned_switch_banner"),
                containerColor = statusWarning.copy(alpha = if (ext.isDark) 0.14f else 0.09f),
                borderColor = statusWarning.copy(alpha = 0.55f),
                cornerRadius = OrbitRadii.cardMedium,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                statusWarning.copy(alpha = if (ext.isDark) 0.20f else 0.14f)
                                    .compositeOver(ext.card)
                            )
                            .border(
                                1.dp,
                                statusWarning.copy(alpha = 0.45f),
                                RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            tint = statusWarning,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                id = R.string.wifi_unassigned_banner_title,
                                uiState.unassignedFormatted
                            ),
                            color = inkLight,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(id = R.string.wifi_unassigned_banner_desc),
                            color = inkDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                if (uiState.networks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.networks.forEach { net ->
                            Surface(
                                onClick = { viewModel.assignUnassignedTo(context, net.ssid) },
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("wifi_assign_chip_${net.ssid}"),
                                shape = RoundedCornerShape(OrbitRadii.control),
                                color = ext.card,
                                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Wifi,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = net.ssid,
                                        color = cs.onSurface,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = cs.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showUnassignedNewNetworkInput = !showUnassignedNewNetworkInput },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("wifi_unassigned_create_toggle"),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ext.card,
                            contentColor = statusWarning
                        ),
                        border = BorderStroke(1.dp, statusWarning.copy(alpha = 0.50f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                id = R.string.wifi_unassigned_create_and_assign,
                                uiState.unassignedFormatted
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                AnimatedVisibility(visible = showNewInputInline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = unassignedNewNetworkName,
                            onValueChange = { unassignedNewNetworkName = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = stringResource(id = R.string.wifi_unassigned_new_hint),
                                    color = inkDim.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    val trimmed = unassignedNewNetworkName.trim()
                                    if (trimmed.isNotBlank()) {
                                        viewModel.assignUnassignedTo(context, trimmed)
                                        unassignedNewNetworkName = ""
                                        showUnassignedNewNetworkInput = false
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = inkLight,
                                unfocusedTextColor = inkLight,
                                focusedContainerColor = ext.card,
                                unfocusedContainerColor = ext.card,
                                focusedBorderColor = cs.primary,
                                unfocusedBorderColor = ext.borderSubtle,
                                cursorColor = cs.primary
                            ),
                            shape = RoundedCornerShape(OrbitRadii.control),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wifi_unassigned_new_input")
                        )

                        Button(
                            onClick = {
                                val trimmed = unassignedNewNetworkName.trim()
                                if (trimmed.isNotBlank()) {
                                    viewModel.assignUnassignedTo(context, trimmed)
                                    unassignedNewNetworkName = ""
                                    showUnassignedNewNetworkInput = false
                                }
                            },
                            enabled = unassignedNewNetworkName.trim().isNotBlank(),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("wifi_unassigned_new_submit"),
                            shape = RoundedCornerShape(OrbitRadii.control),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cs.primary,
                                contentColor = cs.onPrimary,
                                disabledContainerColor = ext.cardElevated,
                                disabledContentColor = inkDim
                            ),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 0.dp,
                                pressedElevation = 0.dp,
                                focusedElevation = 0.dp,
                                hoveredElevation = 0.dp,
                                disabledElevation = 0.dp
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.wifi_unassigned_assign_btn),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // 4. Today's Wi-Fi Networks (Manual Activation + Smart Auto-Match) + Total Wi-Fi Row
        OrbitSectionCard(
            modifier = Modifier.testTag("wifi_ssid_usage_section"),
            borderColor = telemetryCyan.copy(alpha = 0.28f),
            contentPadding = PaddingValues(16.dp)
        ) {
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
                            tint = telemetryCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(id = R.string.wifi_ssid_section_title),
                            color = inkLight,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            id = R.string.wifi_manual_section_subtitle,
                            uiState.todayDate
                        ),
                        color = inkDim,
                        style = MaterialTheme.typography.bodySmall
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
                            tint = statusSuccess,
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
                            tint = telemetryCyan,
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
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitNewNetwork() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = inkLight,
                                unfocusedTextColor = inkLight,
                                focusedContainerColor = ext.card,
                                unfocusedContainerColor = ext.card,
                                focusedBorderColor = telemetryCyan,
                                unfocusedBorderColor = ext.borderSubtle,
                                cursorColor = telemetryCyan
                            ),
                            shape = RoundedCornerShape(OrbitRadii.control),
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
                            shape = RoundedCornerShape(OrbitRadii.control),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = statusSuccess,
                                contentColor = if (ext.isDark) Color(0xFF04140B) else Color.White,
                                disabledContainerColor = ext.cardElevated,
                                disabledContentColor = inkDim
                            ),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 0.dp,
                                pressedElevation = 0.dp,
                                focusedElevation = 0.dp,
                                hoveredElevation = 0.dp,
                                disabledElevation = 0.dp
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.save),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (uiState.networks.isEmpty() && uiState.earlierTodayBytes == 0L) {
                OrbitEmptyStateCard(
                    icon = Icons.Default.Wifi,
                    title = stringResource(id = R.string.wifi_manual_empty_title),
                    description = stringResource(id = R.string.wifi_manual_empty_desc),
                    iconTint = telemetryCyan
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    uiState.networks.forEach { network ->
                        ManualWifiNetworkRowCard(
                            row = network,
                            telemetryCyan = telemetryCyan,
                            statusSuccess = statusSuccess,
                            telemetryBlue = telemetryBlue,
                            statusDanger = statusDanger,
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
                            onMoveUsage = { moveSourceRow = network },
                            onDelete = { viewModel.removeManualNetwork(context, network.ssid) }
                        )
                    }

                    if (uiState.earlierTodayBytes > 0L) {
                        EarlierTodayUsageRowCard(
                            formattedUsage = uiState.earlierTodayFormatted,
                            shareFraction = uiState.earlierTodayShareFraction,
                            accentColor = statusWarning,
                            inkLight = inkLight,
                            inkDim = inkDim,
                            canAssign = uiState.earlierTodayBytes >= 64L * 1024L,
                            onAssign = { showAssignEarlierDialog = true }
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
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = ext.borderSubtle)
            Spacer(modifier = Modifier.height(12.dp))

            // Total Wi-Fi Usage Row directly under the networks
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                    .background(telemetryCyan.copy(alpha = if (ext.isDark) 0.12f else 0.09f))
                    .border(1.dp, telemetryCyan.copy(alpha = 0.45f), RoundedCornerShape(OrbitRadii.cardMedium))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("wifi_ssid_total_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.wifi_ssid_total_today_label),
                        color = inkLight,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            id = R.string.wifi_ssid_total_networks_fmt,
                            uiState.networks.size
                        ),
                        color = inkDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Text(
                    text = uiState.totalTodayFormatted,
                    color = telemetryCyan,
                    style = OrbitNumericStyles.heroTotal.copy(
                        fontSize = 18.sp,
                        textDirection = TextDirection.Ltr
                    ),
                    modifier = Modifier.testTag("wifi_ssid_total_value")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 5. Per-App Internet Usage Section
        OrbitSectionCard(
            modifier = Modifier.testTag("wifi_app_usage_section"),
            borderColor = telemetryBlue.copy(alpha = 0.28f),
            contentPadding = PaddingValues(16.dp)
        ) {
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
                            tint = telemetryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(id = R.string.wifi_app_usage_title),
                            color = inkLight,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(id = R.string.wifi_app_usage_subtitle),
                        color = inkDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (uiState.isLoadingAppUsage) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = telemetryBlue
                        )
                    }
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
                            tint = telemetryBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips: Unified Segmented Container (All / Wi-Fi / Mobile)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OrbitRadii.control))
                    .background(ext.cardElevated)
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppUsageFilterChip(
                    label = stringResource(id = R.string.wifi_app_usage_filter_all),
                    selected = uiState.appUsageFilter == AppUsageTransportFilter.ALL,
                    accentColor = telemetryCyan,
                    inkDim = inkDim,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wifi_app_filter_all"),
                    onClick = { viewModel.setAppUsageFilter(context, AppUsageTransportFilter.ALL) }
                )
                AppUsageFilterChip(
                    label = stringResource(id = R.string.wifi_app_usage_filter_wifi),
                    selected = uiState.appUsageFilter == AppUsageTransportFilter.WIFI,
                    accentColor = statusSuccess,
                    inkDim = inkDim,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wifi_app_filter_wifi"),
                    onClick = { viewModel.setAppUsageFilter(context, AppUsageTransportFilter.WIFI) }
                )
                AppUsageFilterChip(
                    label = stringResource(id = R.string.wifi_app_usage_filter_mobile),
                    selected = uiState.appUsageFilter == AppUsageTransportFilter.MOBILE,
                    accentColor = statusWarning,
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
                        .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                        .background(
                            statusWarning.copy(alpha = if (ext.isDark) 0.12f else 0.08f)
                                .compositeOver(ext.card)
                        )
                        .border(1.dp, statusWarning.copy(alpha = 0.4f), RoundedCornerShape(OrbitRadii.cardMedium))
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
                                tint = statusWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.wifi_app_usage_perm_title),
                                color = inkLight,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(id = R.string.wifi_app_usage_perm_desc),
                            color = inkDim,
                            style = MaterialTheme.typography.bodySmall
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
                            shape = RoundedCornerShape(OrbitRadii.control),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = statusWarning,
                                contentColor = if (ext.isDark) Color(0xFF1A1200) else Color.White
                            ),
                            elevation = ButtonDefaults.buttonElevation(
                                defaultElevation = 0.dp,
                                pressedElevation = 0.dp,
                                focusedElevation = 0.dp,
                                hoveredElevation = 0.dp,
                                disabledElevation = 0.dp
                            )
                        ) {
                            Text(
                                text = stringResource(id = R.string.network_usage_grant_btn),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            } else if (uiState.appUsageList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                        .background(ext.cardElevated)
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium))
                        .padding(horizontal = 14.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(id = R.string.wifi_app_usage_empty),
                        color = inkDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                val displayedApps = if (showAllApps) uiState.appUsageList else uiState.appUsageList.take(8)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayedApps.forEach { app ->
                        AppNetworkUsageRowCard(
                            item = app,
                            accentColor = when (uiState.appUsageFilter) {
                                AppUsageTransportFilter.ALL -> telemetryBlue
                                AppUsageTransportFilter.WIFI -> statusSuccess
                                AppUsageTransportFilter.MOBILE -> statusWarning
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
                        shape = RoundedCornerShape(OrbitRadii.control),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ext.card,
                            contentColor = telemetryBlue
                        ),
                        border = BorderStroke(1.dp, telemetryBlue.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = if (showAllApps) {
                                stringResource(id = R.string.wifi_app_usage_show_less)
                            } else {
                                stringResource(id = R.string.wifi_app_usage_show_all, uiState.appUsageList.size)
                            },
                            color = telemetryBlue,
                            style = MaterialTheme.typography.labelLarge
                        )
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
    telemetryCyan: Color,
    statusSuccess: Color,
    telemetryBlue: Color,
    statusDanger: Color,
    inkLight: Color,
    inkDim: Color,
    onActivate: () -> Unit,
    onPause: () -> Unit,
    onMoveUsage: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val rowAccent = if (row.isCurrentlyActive) statusSuccess else telemetryCyan
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
            .background(
                if (row.isCurrentlyActive) {
                    statusSuccess.copy(alpha = if (ext.isDark) 0.12f else 0.08f).compositeOver(ext.card)
                } else {
                    ext.cardElevated
                }
            )
            .border(
                1.dp,
                if (row.isCurrentlyActive) statusSuccess.copy(alpha = 0.5f) else ext.borderSubtle,
                RoundedCornerShape(OrbitRadii.cardMedium)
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowAccent.copy(alpha = 0.14f))
                        .border(1.dp, rowAccent.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = rowAccent,
                        modifier = Modifier.size(18.dp)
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
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (row.isCurrentlyActive) {
                            OrbitStatusPill(
                                text = stringResource(id = R.string.wifi_ssid_active_badge),
                                color = statusSuccess,
                                isPulsing = true
                            )
                        } else if (row.hasRouterFingerprint) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = stringResource(id = R.string.wifi_manual_auto_linked),
                                tint = telemetryCyan.copy(alpha = 0.85f),
                                modifier = Modifier.size(13.dp)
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
                            tint = if (row.isCurrentlyActive) statusSuccess else inkDim,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = row.activeTimeRange,
                            color = if (row.isCurrentlyActive) statusSuccess else inkDim,
                            style = MaterialTheme.typography.bodySmall,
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
                color = if (row.isCurrentlyActive) statusSuccess else telemetryCyan,
                style = OrbitNumericStyles.metricReadout.copy(
                    fontSize = 15.sp,
                    textDirection = TextDirection.Ltr
                )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OrbitProportionalBar(
            progress = row.shareFraction,
            startColor = if (row.isCurrentlyActive) statusSuccess else telemetryBlue,
            endColor = telemetryCyan,
            height = 5.dp
        )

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
                    shape = RoundedCornerShape(OrbitRadii.control),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = ext.card,
                        contentColor = statusSuccess
                    ),
                    border = BorderStroke(1.dp, statusSuccess.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = null,
                        tint = statusSuccess,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(id = R.string.wifi_manual_pause),
                        color = statusSuccess,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                Button(
                    onClick = onActivate,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("wifi_activate_btn_${row.ssid}"),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = cs.primary,
                        contentColor = cs.onPrimary
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        focusedElevation = 0.dp,
                        hoveredElevation = 0.dp,
                        disabledElevation = 0.dp
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(id = R.string.wifi_manual_activate),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (row.bytesUsed >= 64L * 1024L) {
                    OutlinedButton(
                        onClick = onMoveUsage,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("wifi_move_btn_${row.ssid}"),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ext.card,
                            contentColor = telemetryCyan
                        ),
                        border = BorderStroke(1.dp, ext.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = stringResource(id = R.string.wifi_move_usage_cd),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(id = R.string.wifi_move_usage_btn),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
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
                            tint = statusDanger.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
    inkDim: Color,
    canAssign: Boolean,
    onAssign: () -> Unit
) {
    val ext = OrbitTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OrbitRadii.cardMedium))
            .background(ext.cardElevated)
            .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(OrbitRadii.cardMedium))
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(id = R.string.wifi_earlier_today_title),
                        color = inkLight,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(id = R.string.wifi_earlier_today_desc),
                        color = inkDim,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = formattedUsage,
                    color = accentColor,
                    style = OrbitNumericStyles.metricReadout.copy(
                        fontSize = 15.sp,
                        textDirection = TextDirection.Ltr
                    )
                )
                if (canAssign) {
                    OutlinedButton(
                        onClick = onAssign,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("wifi_earlier_assign_button"),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ext.card,
                            contentColor = accentColor
                        ),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.wifi_earlier_assign_btn),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OrbitProportionalBar(
            progress = shareFraction,
            startColor = accentColor,
            endColor = accentColor.copy(alpha = 0.7f),
            height = 4.dp
        )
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
    val ext = OrbitTheme.colors
    val shape = RoundedCornerShape(OrbitRadii.control - 2.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(shape)
            .background(
                when {
                    selected && ext.isDark -> accentColor.copy(alpha = 0.20f).compositeOver(ext.card)
                    selected -> ext.card
                    else -> Color.Transparent
                }
            )
            .then(
                if (selected) {
                    Modifier.border(1.dp, accentColor.copy(alpha = 0.55f), shape)
                } else {
                    Modifier
                }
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
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                color = if (selected) accentColor else inkDim,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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
    val ext = OrbitTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OrbitRadii.control))
            .background(ext.cardElevated)
            .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control))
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
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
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
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.formattedBreakdown,
                        color = inkDim,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = item.formattedTotal,
                color = accentColor,
                style = OrbitNumericStyles.metricReadout.copy(
                    fontSize = 14.sp,
                    textDirection = TextDirection.Ltr
                )
            )
        }

        Spacer(modifier = Modifier.height(7.dp))

        OrbitProportionalBar(
            progress = item.shareFraction,
            startColor = accentColor,
            endColor = ext.telemetryCyan,
            height = 4.dp
        )
    }
}

private enum class MoveAmountPreset {
    ALL, SESSION, CUSTOM
}

private enum class MoveUnitChoice {
    GB, MB
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveUsageDialog(
    sourceRow: WifiSsidRowUi,
    existingNetworks: List<WifiSsidRowUi>,
    currentSessionNetwork: String,
    currentSessionBytes: Long,
    onDismiss: () -> Unit,
    onConfirm: (targetName: String, bytesToMove: Long, activateAfter: Boolean) -> Unit
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val otherNetworks = remember(existingNetworks, sourceRow.ssid) {
        existingNetworks.filter { it.ssid != sourceRow.ssid }
    }
    var useNewNetwork by remember(sourceRow.ssid, otherNetworks.size) {
        mutableStateOf(otherNetworks.isEmpty())
    }
    var selectedExisting by remember(sourceRow.ssid, otherNetworks.size) {
        mutableStateOf(otherNetworks.firstOrNull()?.ssid.orEmpty())
    }
    var newNetworkName by remember(sourceRow.ssid) { mutableStateOf("") }

    val hasSessionOption = currentSessionNetwork == sourceRow.ssid &&
        currentSessionBytes >= 64L * 1024L &&
        currentSessionBytes < sourceRow.bytesUsed

    var amountPreset by remember(sourceRow.ssid) {
        mutableStateOf(if (hasSessionOption) MoveAmountPreset.SESSION else MoveAmountPreset.ALL)
    }
    var customAmountText by remember(sourceRow.ssid) { mutableStateOf("") }
    var customUnit by remember(sourceRow.ssid) {
        mutableStateOf(
            if (sourceRow.bytesUsed >= 1024L * 1024L * 1024L) MoveUnitChoice.GB else MoveUnitChoice.MB
        )
    }
    var activateAfter by remember(sourceRow.ssid) { mutableStateOf(true) }

    val parsedCustomBytes = remember(customAmountText, customUnit, sourceRow.bytesUsed) {
        val normalized = normalizeDecimalInput(customAmountText)
        val numeric = normalized.toDoubleOrNull()
        if (numeric != null && numeric > 0.0) {
            val multiplier = if (customUnit == MoveUnitChoice.GB) {
                1024.0 * 1024.0 * 1024.0
            } else {
                1024.0 * 1024.0
            }
            (numeric * multiplier).toLong().coerceIn(1L, sourceRow.bytesUsed)
        } else {
            0L
        }
    }

    val resolvedBytesToMove = when (amountPreset) {
        MoveAmountPreset.ALL -> sourceRow.bytesUsed
        MoveAmountPreset.SESSION -> if (hasSessionOption) currentSessionBytes else sourceRow.bytesUsed
        MoveAmountPreset.CUSTOM -> parsedCustomBytes
    }.coerceIn(0L, sourceRow.bytesUsed)

    val resolvedTargetName = if (useNewNetwork) newNetworkName.trim() else selectedExisting.trim()
    val canConfirm = resolvedTargetName.isNotBlank() &&
        !resolvedTargetName.equals(sourceRow.ssid, ignoreCase = true) &&
        resolvedBytesToMove >= 1024L

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHighest,
        titleContentColor = cs.onSurface,
        textContentColor = cs.onSurfaceVariant,
        shape = RoundedCornerShape(OrbitRadii.cardLarge),
        title = {
            Text(
                text = stringResource(id = R.string.wifi_move_dialog_title, sourceRow.ssid),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(
                        id = R.string.wifi_move_dialog_available,
                        sourceRow.ssid,
                        sourceRow.formattedUsage
                    ),
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )

                Text(
                    text = stringResource(id = R.string.wifi_move_target_label),
                    color = cs.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    otherNetworks.forEach { net ->
                        val isSelected = !useNewNetwork && selectedExisting == net.ssid
                        Surface(
                            onClick = {
                                useNewNetwork = false
                                selectedExisting = net.ssid
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .testTag("wifi_move_target_${net.ssid}"),
                            shape = RoundedCornerShape(OrbitRadii.control),
                            color = if (isSelected) {
                                cs.primary.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
                                    .compositeOver(ext.card)
                            } else {
                                ext.cardElevated
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) cs.primary else ext.borderSubtle
                            )
                        ) {
                            Text(
                                text = net.ssid,
                                color = if (isSelected) cs.primary else cs.onSurface,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = { useNewNetwork = true },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .testTag("wifi_move_target_new"),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        color = if (useNewNetwork) {
                            cs.primary.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
                                .compositeOver(ext.card)
                        } else {
                            ext.cardElevated
                        },
                        border = BorderStroke(
                            1.dp,
                            if (useNewNetwork) cs.primary else ext.borderSubtle
                        )
                    ) {
                        Text(
                            text = stringResource(id = R.string.wifi_move_new_network_option),
                            color = if (useNewNetwork) cs.primary else cs.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (useNewNetwork) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (useNewNetwork) {
                    OutlinedTextField(
                        value = newNetworkName,
                        onValueChange = { newNetworkName = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(id = R.string.wifi_unassigned_new_hint),
                                color = cs.onSurfaceVariant.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = cs.onSurface,
                            unfocusedTextColor = cs.onSurface,
                            focusedContainerColor = ext.card,
                            unfocusedContainerColor = ext.card,
                            focusedBorderColor = cs.primary,
                            unfocusedBorderColor = ext.borderSubtle,
                            cursorColor = cs.primary
                        ),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wifi_move_new_name_input")
                    )
                }

                Text(
                    text = stringResource(id = R.string.wifi_move_amount_label),
                    color = cs.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasSessionOption) {
                        val selected = amountPreset == MoveAmountPreset.SESSION
                        Surface(
                            onClick = { amountPreset = MoveAmountPreset.SESSION },
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            shape = RoundedCornerShape(OrbitRadii.control),
                            color = if (selected) {
                                cs.primary.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
                                    .compositeOver(ext.card)
                            } else {
                                ext.cardElevated
                            },
                            border = BorderStroke(1.dp, if (selected) cs.primary else ext.borderSubtle)
                        ) {
                            Text(
                                text = stringResource(
                                    id = R.string.wifi_move_preset_session,
                                    WifiUsageViewModel.formatBytesMbGb(currentSessionBytes)
                                ),
                                color = if (selected) cs.primary else cs.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    run {
                        val selected = amountPreset == MoveAmountPreset.ALL
                        Surface(
                            onClick = { amountPreset = MoveAmountPreset.ALL },
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            shape = RoundedCornerShape(OrbitRadii.control),
                            color = if (selected) {
                                cs.primary.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
                                    .compositeOver(ext.card)
                            } else {
                                ext.cardElevated
                            },
                            border = BorderStroke(1.dp, if (selected) cs.primary else ext.borderSubtle)
                        ) {
                            Text(
                                text = stringResource(
                                    id = R.string.wifi_move_preset_all,
                                    sourceRow.formattedUsage
                                ),
                                color = if (selected) cs.primary else cs.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    run {
                        val selected = amountPreset == MoveAmountPreset.CUSTOM
                        Surface(
                            onClick = { amountPreset = MoveAmountPreset.CUSTOM },
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            shape = RoundedCornerShape(OrbitRadii.control),
                            color = if (selected) {
                                cs.primary.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
                                    .compositeOver(ext.card)
                            } else {
                                ext.cardElevated
                            },
                            border = BorderStroke(1.dp, if (selected) cs.primary else ext.borderSubtle)
                        ) {
                            Text(
                                text = stringResource(id = R.string.wifi_move_preset_custom),
                                color = if (selected) cs.primary else cs.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                if (amountPreset == MoveAmountPreset.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customAmountText,
                            onValueChange = { customAmountText = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = stringResource(id = R.string.wifi_move_custom_hint),
                                    color = cs.onSurfaceVariant.copy(alpha = 0.7f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = cs.onSurface,
                                unfocusedTextColor = cs.onSurface,
                                focusedContainerColor = ext.card,
                                unfocusedContainerColor = ext.card,
                                focusedBorderColor = cs.primary,
                                unfocusedBorderColor = ext.borderSubtle,
                                cursorColor = cs.primary
                            ),
                            shape = RoundedCornerShape(OrbitRadii.control),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wifi_move_custom_input")
                        )

                        MoveUnitChoice.entries.forEach { unit ->
                            val selected = customUnit == unit
                            Surface(
                                onClick = { customUnit = unit },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                shape = RoundedCornerShape(OrbitRadii.control),
                                color = if (selected) cs.primary else ext.cardElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) cs.primary else ext.borderSubtle
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = unit.name,
                                        color = if (selected) cs.onPrimary else cs.onSurface,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .clickable { activateAfter = !activateAfter }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = activateAfter,
                        onCheckedChange = { activateAfter = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = cs.primary,
                            checkmarkColor = cs.onPrimary
                        )
                    )
                    Text(
                        text = stringResource(id = R.string.wifi_move_activate_after),
                        color = cs.onSurface,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(resolvedTargetName, resolvedBytesToMove, activateAfter) },
                enabled = canConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                    focusedElevation = 0.dp,
                    hoveredElevation = 0.dp,
                    disabledElevation = 0.dp
                ),
                shape = RoundedCornerShape(OrbitRadii.control),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("wifi_move_dialog_confirm")
            ) {
                Text(
                    text = stringResource(
                        id = R.string.wifi_move_confirm_fmt,
                        WifiUsageViewModel.formatBytesMbGb(resolvedBytesToMove)
                    ),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.cancel),
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssignEarlierUsageDialog(
    earlierBytes: Long,
    earlierFormatted: String,
    existingNetworks: List<WifiSsidRowUi>,
    onDismiss: () -> Unit,
    onConfirm: (targetName: String, activateAfter: Boolean) -> Unit
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    var useNewNetwork by remember(existingNetworks.size) { mutableStateOf(existingNetworks.isEmpty()) }
    var selectedExisting by remember(existingNetworks.size) {
        mutableStateOf(existingNetworks.firstOrNull()?.ssid.orEmpty())
    }
    var newNetworkName by remember { mutableStateOf("") }
    var activateAfter by remember { mutableStateOf(true) }

    val resolvedTargetName = if (useNewNetwork) newNetworkName.trim() else selectedExisting.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHighest,
        titleContentColor = cs.onSurface,
        textContentColor = cs.onSurfaceVariant,
        shape = RoundedCornerShape(OrbitRadii.cardLarge),
        title = {
            Text(
                text = stringResource(id = R.string.wifi_earlier_dialog_title, earlierFormatted),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.wifi_earlier_dialog_desc),
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    existingNetworks.forEach { net ->
                        val isSelected = !useNewNetwork && selectedExisting == net.ssid
                        Surface(
                            onClick = {
                                useNewNetwork = false
                                selectedExisting = net.ssid
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            shape = RoundedCornerShape(OrbitRadii.control),
                            color = if (isSelected) {
                                cs.primary.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
                                    .compositeOver(ext.card)
                            } else {
                                ext.cardElevated
                            },
                            border = BorderStroke(1.dp, if (isSelected) cs.primary else ext.borderSubtle)
                        ) {
                            Text(
                                text = net.ssid,
                                color = if (isSelected) cs.primary else cs.onSurface,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = { useNewNetwork = true },
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        color = if (useNewNetwork) {
                            cs.primary.copy(alpha = if (ext.isDark) 0.22f else 0.12f)
                                .compositeOver(ext.card)
                        } else {
                            ext.cardElevated
                        },
                        border = BorderStroke(1.dp, if (useNewNetwork) cs.primary else ext.borderSubtle)
                    ) {
                        Text(
                            text = stringResource(id = R.string.wifi_move_new_network_option),
                            color = if (useNewNetwork) cs.primary else cs.onSurface,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (useNewNetwork) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (useNewNetwork) {
                    OutlinedTextField(
                        value = newNetworkName,
                        onValueChange = { newNetworkName = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(id = R.string.wifi_unassigned_new_hint),
                                color = cs.onSurfaceVariant.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = cs.onSurface,
                            unfocusedTextColor = cs.onSurface,
                            focusedContainerColor = ext.card,
                            unfocusedContainerColor = ext.card,
                            focusedBorderColor = cs.primary,
                            unfocusedBorderColor = ext.borderSubtle,
                            cursorColor = cs.primary
                        ),
                        shape = RoundedCornerShape(OrbitRadii.control),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wifi_earlier_new_name_input")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .clickable { activateAfter = !activateAfter }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = activateAfter,
                        onCheckedChange = { activateAfter = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = cs.primary,
                            checkmarkColor = cs.onPrimary
                        )
                    )
                    Text(
                        text = stringResource(id = R.string.wifi_move_activate_after),
                        color = cs.onSurface,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(resolvedTargetName, activateAfter) },
                enabled = resolvedTargetName.isNotBlank() && earlierBytes >= 1024L,
                colors = ButtonDefaults.buttonColors(
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 0.dp,
                    pressedElevation = 0.dp,
                    focusedElevation = 0.dp,
                    hoveredElevation = 0.dp,
                    disabledElevation = 0.dp
                ),
                shape = RoundedCornerShape(OrbitRadii.control),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("wifi_earlier_dialog_confirm")
            ) {
                Text(
                    text = stringResource(id = R.string.wifi_unassigned_assign_btn),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.cancel),
                    color = cs.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}

private fun normalizeDecimalInput(raw: String): String {
    val sb = StringBuilder(raw.length)
    for (ch in raw.trim()) {
        when (ch) {
            in '0'..'9', '.' -> sb.append(ch)
            ',' , '٫' -> sb.append('.')
            in '٠'..'٩' -> sb.append(('0'.code + (ch - '٠')).toChar())
            in '۰'..'۹' -> sb.append(('0'.code + (ch - '۰')).toChar())
        }
    }
    return sb.toString()
}

