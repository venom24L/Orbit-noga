package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.OrbitRadii
import com.example.ui.theme.OrbitNumericStyles
import com.example.ui.theme.OrbitTheme
import com.example.ui.theme.rtlSafeLetterSpacing

@Composable
fun WifiMonitorSettingsDialog(
    context: Context,
    onDismiss: () -> Unit,
    onConfigChanged: () -> Unit = {}
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val statusWarning = ext.statusWarning
    val telemetryCyan = ext.telemetryCyan
    val statusSuccess = ext.statusSuccess
    val inkLight = cs.onSurface
    val inkDim = cs.onSurfaceVariant

    var currentLimitMb by remember { mutableStateOf(WifiMonitorPreferences.getDailyLimitMb(context)) }
    var currentDisplayMode by remember { mutableStateOf(WifiMonitorPreferences.getDisplayMode(context)) }
    var isPingEnabled by remember { mutableStateOf(WifiMonitorPreferences.isPingEnabled(context)) }
    var isAdaptiveEnabled by remember { mutableStateOf(WifiMonitorPreferences.isAdaptiveRefreshEnabled(context)) }
    var isSpeedUnitBits by remember { mutableStateOf(WifiMonitorPreferences.isSpeedUnitBits(context)) }
    var billingCycleDay by remember { mutableStateOf(WifiMonitorPreferences.getBillingCycleStartDay(context)) }
    var hasUsagePerm by remember { mutableStateOf(WifiMonitorManager.hasUsageStatsPermission(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsagePerm = WifiMonitorManager.hasUsageStatsPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var customInputText by remember {
        mutableStateOf(if (currentLimitMb > 0f) currentLimitMb.toInt().toString() else "")
    }

    val limitPresets = listOf(
        0f to stringResource(id = R.string.limit_unlimited),
        500f to "500 MB",
        1024f to "1 GB",
        2048f to "2 GB",
        5120f to "5 GB",
        10240f to "10 GB"
    )

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .border(1.dp, ext.borderSubtle, RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHighest),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(OrbitRadii.control))
                                .background(telemetryCyan.copy(alpha = 0.14f))
                                .border(1.dp, telemetryCyan.copy(alpha = 0.4f), RoundedCornerShape(OrbitRadii.control)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = null,
                                tint = telemetryCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(id = R.string.wifi_monitor_title),
                                color = inkLight,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(id = R.string.dialog_set_limit_title),
                                color = telemetryCyan,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = rtlSafeLetterSpacing(0.8.sp, layoutDirection)
                                )
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(id = R.string.overlay_close),
                            tint = inkDim,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // SECTION 1: Daily WiFi Data Limit
                Text(
                    text = stringResource(id = R.string.daily_limit_title),
                    color = inkLight,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(id = R.string.daily_limit_desc),
                    color = inkDim,
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val rows = limitPresets.chunked(3)
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { (mb, label) ->
                                val isSelected = currentLimitMb == mb
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clip(RoundedCornerShape(OrbitRadii.control))
                                        .background(
                                            if (isSelected) statusWarning.copy(alpha = if (ext.isDark) 0.2f else 0.14f)
                                            else ext.cardElevated
                                        )
                                        .border(
                                            1.dp,
                                            if (isSelected) statusWarning else ext.borderSubtle,
                                            RoundedCornerShape(OrbitRadii.control)
                                        )
                                        .clickable {
                                            currentLimitMb = mb
                                            customInputText = if (mb > 0f) mb.toInt().toString() else ""
                                        }
                                        .padding(vertical = 8.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) statusWarning else inkLight,
                                        style = OrbitNumericStyles.metricCompact,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = customInputText,
                    onValueChange = { input ->
                        val filtered = input.filter { it.isDigit() }
                        customInputText = filtered
                        val mbVal = filtered.toFloatOrNull() ?: 0f
                        currentLimitMb = mbVal
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(id = R.string.limit_custom), color = inkDim, style = MaterialTheme.typography.labelSmall) },
                    placeholder = { Text(stringResource(id = R.string.wifi_limit_placeholder), color = inkDim.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = inkLight,
                        unfocusedTextColor = inkLight,
                        focusedBorderColor = statusWarning,
                        unfocusedBorderColor = ext.borderSubtle,
                        cursorColor = statusWarning
                    ),
                    shape = RoundedCornerShape(OrbitRadii.control)
                )

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = ext.borderSubtle)
                Spacer(modifier = Modifier.height(16.dp))

                // SECTION: Billing Cycle Start Day
                Text(
                    text = stringResource(id = R.string.billing_cycle_title),
                    color = inkLight,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(id = R.string.billing_cycle_desc),
                    color = inkDim,
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(ext.cardElevated)
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.billing_cycle_day_fmt, billingCycleDay),
                            color = telemetryCyan,
                            style = OrbitNumericStyles.metricReadout,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "00:00",
                            color = inkDim,
                            style = OrbitNumericStyles.metricCompact,
                            fontSize = 11.sp
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { if (billingCycleDay > 1) billingCycleDay-- },
                            enabled = billingCycleDay > 1,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                Icons.Default.Remove,
                                contentDescription = stringResource(id = R.string.cd_decrease),
                                tint = if (billingCycleDay > 1) telemetryCyan else inkDim.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(telemetryCyan.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$billingCycleDay",
                                color = telemetryCyan,
                                style = OrbitNumericStyles.metricReadout.copy(textDirection = TextDirection.Ltr),
                                fontSize = 14.sp
                            )
                        }
                        IconButton(
                            onClick = { if (billingCycleDay < 31) billingCycleDay++ },
                            enabled = billingCycleDay < 31,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = stringResource(id = R.string.cd_increase),
                                tint = if (billingCycleDay < 31) telemetryCyan else inkDim.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = ext.borderSubtle)
                Spacer(modifier = Modifier.height(16.dp))

                // SECTION 2: Display Customization
                Text(
                    text = stringResource(id = R.string.display_customization_title),
                    color = inkLight,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(id = R.string.display_customization_desc),
                    color = inkDim,
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.height(10.dp))

                listOf(
                    WifiMonitorPreferences.DISPLAY_ALL to stringResource(id = R.string.display_mode_all),
                    WifiMonitorPreferences.DISPLAY_SPEED_ONLY to stringResource(id = R.string.display_mode_speed),
                    WifiMonitorPreferences.DISPLAY_USAGE_ONLY to stringResource(id = R.string.display_mode_usage)
                ).forEach { (modeKey, modeTitle) ->
                    val isSelected = currentDisplayMode == modeKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(OrbitRadii.control))
                            .background(
                                if (isSelected) telemetryCyan.copy(alpha = if (ext.isDark) 0.14f else 0.10f)
                                else ext.cardElevated
                            )
                            .border(
                                1.dp,
                                if (isSelected) telemetryCyan.copy(alpha = 0.7f) else ext.borderSubtle,
                                RoundedCornerShape(OrbitRadii.control)
                            )
                            .clickable { currentDisplayMode = modeKey }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = modeTitle,
                            color = if (isSelected) telemetryCyan else inkLight,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        RadioButton(
                            selected = isSelected,
                            onClick = { currentDisplayMode = modeKey },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = telemetryCyan,
                                unselectedColor = inkDim
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = ext.borderSubtle)
                Spacer(modifier = Modifier.height(14.dp))

                // SECTION 3: Speed Display Unit (Bytes vs Bits)
                Text(
                    text = stringResource(id = R.string.speed_unit_title),
                    color = inkLight,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(id = R.string.speed_unit_desc),
                    color = inkDim,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isBytesSelected = !isSpeedUnitBits
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(OrbitRadii.control))
                            .background(
                                if (isBytesSelected) telemetryCyan.copy(alpha = if (ext.isDark) 0.18f else 0.12f)
                                else ext.cardElevated
                            )
                            .border(
                                1.dp,
                                if (isBytesSelected) telemetryCyan else ext.borderSubtle,
                                RoundedCornerShape(OrbitRadii.control)
                            )
                            .clickable { isSpeedUnitBits = false }
                            .padding(vertical = 10.dp, horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "MB/s",
                                color = if (isBytesSelected) telemetryCyan else inkLight,
                                style = OrbitNumericStyles.metricReadout,
                                fontSize = 14.sp
                            )
                            Text(
                                text = stringResource(id = R.string.unit_megabytes_full),
                                color = inkDim,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(OrbitRadii.control))
                            .background(
                                if (isSpeedUnitBits) telemetryCyan.copy(alpha = if (ext.isDark) 0.18f else 0.12f)
                                else ext.cardElevated
                            )
                            .border(
                                1.dp,
                                if (isSpeedUnitBits) telemetryCyan else ext.borderSubtle,
                                RoundedCornerShape(OrbitRadii.control)
                            )
                            .clickable { isSpeedUnitBits = true }
                            .padding(vertical = 10.dp, horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Mbps",
                                color = if (isSpeedUnitBits) telemetryCyan else inkLight,
                                style = OrbitNumericStyles.metricReadout,
                                fontSize = 14.sp
                            )
                            Text(
                                text = stringResource(id = R.string.unit_megabits_full),
                                color = inkDim,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = ext.borderSubtle)
                Spacer(modifier = Modifier.height(14.dp))

                // SECTION 4: Smart Adaptive Refresh & Ping Switches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.adaptive_refresh_title),
                            color = inkLight,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(id = R.string.adaptive_refresh_desc),
                            color = inkDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = isAdaptiveEnabled,
                        onCheckedChange = { isAdaptiveEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = telemetryCyan,
                            uncheckedThumbColor = inkDim,
                            uncheckedTrackColor = ext.cardElevated
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.ping_label),
                            color = inkLight,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(id = R.string.unit_ms),
                            color = inkDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = isPingEnabled,
                        onCheckedChange = { isPingEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = statusWarning,
                            uncheckedThumbColor = inkDim,
                            uncheckedTrackColor = ext.cardElevated
                        )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = ext.borderSubtle)
                Spacer(modifier = Modifier.height(14.dp))

                // SECTION 5: Android OS System Usage Access Sync
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(
                            if (hasUsagePerm) statusSuccess.copy(alpha = if (ext.isDark) 0.12f else 0.09f)
                            else telemetryCyan.copy(alpha = if (ext.isDark) 0.12f else 0.09f)
                        )
                        .border(
                            1.dp,
                            if (hasUsagePerm) statusSuccess.copy(alpha = 0.4f) else telemetryCyan.copy(alpha = 0.4f),
                            RoundedCornerShape(OrbitRadii.control)
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (hasUsagePerm) Icons.Default.CheckCircle else Icons.Default.Sync,
                                contentDescription = null,
                                tint = if (hasUsagePerm) statusSuccess else telemetryCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.wifi_os_sync_title),
                                color = inkLight,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (hasUsagePerm) {
                                stringResource(id = R.string.wifi_metric_os_sync)
                            } else {
                                stringResource(id = R.string.wifi_os_sync_desc)
                            },
                            color = inkDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (!hasUsagePerm) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                try {
                                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    context.startActivity(intent)
                                } catch (_: Throwable) {
                                    try {
                                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                    } catch (_: Throwable) {}
                                }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = telemetryCyan,
                                contentColor = if (ext.isDark) Color(0xFF041E24) else Color.White
                            ),
                            shape = RoundedCornerShape(OrbitRadii.control),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.wifi_grant_permission),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Save Action Button
                Button(
                    onClick = {
                        WifiMonitorPreferences.setDailyLimitMb(context, currentLimitMb)
                        WifiMonitorPreferences.setBillingCycleStartDay(context, billingCycleDay)
                        WifiMonitorPreferences.setDisplayMode(context, currentDisplayMode)
                        WifiMonitorPreferences.setPingEnabled(context, isPingEnabled)
                        WifiMonitorPreferences.setAdaptiveRefreshEnabled(context, isAdaptiveEnabled)
                        WifiMonitorPreferences.setSpeedUnitBits(context, isSpeedUnitBits)
                        onConfigChanged()
                        Toast.makeText(
                            context,
                            context.getString(R.string.wifi_settings_updated_toast),
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(OrbitRadii.control),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = telemetryCyan,
                        contentColor = if (ext.isDark) Color(0xFF041E24) else Color.White
                    )
                ) {
                    Text(
                        text = stringResource(id = R.string.save),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
