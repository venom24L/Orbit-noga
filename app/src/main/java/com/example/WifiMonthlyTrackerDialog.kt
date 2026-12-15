package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.OrbitRadii
import com.example.ui.theme.OrbitNumericStyles
import com.example.ui.theme.OrbitTheme
import com.example.ui.theme.rtlSafeLetterSpacing
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun WifiMonthlyTrackerDialog(
    context: Context,
    initialTab: NetworkMonitorTab = NetworkMonitorTab.WIFI,
    onDismiss: () -> Unit
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val telemetryCyan = ext.telemetryCyan
    val statusSuccess = ext.statusSuccess
    val statusDanger = ext.statusDanger
    val telemetryBlue = ext.telemetryBlue
    val inkLight = cs.onSurface
    val inkDim = cs.onSurfaceVariant

    val currentCal = remember { Calendar.getInstance() }
    val currentYear = remember { currentCal.get(Calendar.YEAR) }
    val currentMonth = remember { currentCal.get(Calendar.MONTH) }

    var selectedNetworkTab by remember { mutableStateOf(initialTab) }
    var selectedYear by remember { mutableStateOf(currentYear) }
    var selectedMonth by remember { mutableStateOf(currentMonth) }

    var summary by remember { mutableStateOf<MonthWifiSummary?>(null) }
    var billingCycleUsagePair by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }

    val billingCycleStartDay = remember { WifiMonitorPreferences.getBillingCycleStartDay(context) }
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    fun loadMonthData() {
        isLoading = true
        coroutineScope.launch {
            val netType = if (selectedNetworkTab == NetworkMonitorTab.MOBILE) {
                android.net.ConnectivityManager.TYPE_MOBILE
            } else {
                android.net.ConnectivityManager.TYPE_WIFI
            }
            summary = WifiMonitorManager.getMonthDailyUsage(context, netType, selectedYear, selectedMonth)
            billingCycleUsagePair = WifiMonitorManager.queryBillingCycleUsage(context, netType)
            isLoading = false
        }
    }

    LaunchedEffect(selectedYear, selectedMonth, selectedNetworkTab) {
        loadMonthData()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                loadMonthData()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isCurrentMonth = (selectedYear == currentYear && selectedMonth == currentMonth)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .padding(vertical = 12.dp)
                .border(1.dp, telemetryCyan.copy(alpha = 0.28f), RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHighest),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                // Top Navigation Bar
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
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(telemetryCyan.copy(alpha = 0.14f))
                                .border(1.dp, telemetryCyan.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = telemetryCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(id = R.string.monthly_tracker_title),
                                color = inkLight,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(id = R.string.monthly_tracker_subtitle),
                                color = inkDim,
                                style = MaterialTheme.typography.bodySmall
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

                Spacer(modifier = Modifier.height(12.dp))

                // Wi-Fi / Mobile Data Segmented Tab Selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(ext.cardElevated)
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.control))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val isWifiSel = selectedNetworkTab == NetworkMonitorTab.WIFI
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isWifiSel) telemetryCyan.copy(alpha = if (ext.isDark) 0.20f else 0.13f)
                                else Color.Transparent
                            )
                            .border(
                                1.dp,
                                if (isWifiSel) telemetryCyan.copy(alpha = 0.65f) else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedNetworkTab = NetworkMonitorTab.WIFI }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = if (isWifiSel) telemetryCyan else inkDim, modifier = Modifier.size(14.dp))
                            Text(
                                stringResource(id = R.string.wifi_app_usage_filter_wifi),
                                color = if (isWifiSel) inkLight else inkDim,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    val isMobileSel = selectedNetworkTab == NetworkMonitorTab.MOBILE
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isMobileSel) telemetryBlue.copy(alpha = if (ext.isDark) 0.20f else 0.13f)
                                else Color.Transparent
                            )
                            .border(
                                1.dp,
                                if (isMobileSel) telemetryBlue.copy(alpha = 0.65f) else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedNetworkTab = NetworkMonitorTab.MOBILE }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.SignalCellularAlt, contentDescription = null, tint = if (isMobileSel) telemetryBlue else inkDim, modifier = Modifier.size(14.dp))
                            Text(
                                stringResource(id = R.string.wifi_app_usage_filter_mobile),
                                color = if (isMobileSel) inkLight else inkDim,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Current Billing Cycle Card
                billingCycleUsagePair?.let { (cycleRx, cycleTx) ->
                    val cycleTotal = cycleRx + cycleTx
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, telemetryCyan.copy(alpha = 0.24f), RoundedCornerShape(OrbitRadii.control)),
                        colors = CardDefaults.cardColors(containerColor = ext.cardElevated),
                        shape = RoundedCornerShape(OrbitRadii.control)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.EventRepeat, contentDescription = null, tint = telemetryCyan, modifier = Modifier.size(13.dp))
                                    Text(
                                        stringResource(id = R.string.billing_cycle_title),
                                        color = telemetryCyan,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = rtlSafeLetterSpacing(0.4.sp, layoutDirection)
                                        )
                                    )
                                }
                                Text(
                                    "Day $billingCycleStartDay",
                                    color = inkDim,
                                    style = OrbitNumericStyles.metricCompact,
                                    fontSize = 11.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = WifiMonitorManager.formatNetworkUsage(cycleTotal),
                                    color = if (selectedNetworkTab == NetworkMonitorTab.MOBILE) telemetryBlue else telemetryCyan,
                                    style = OrbitNumericStyles.metricReadout.copy(
                                        fontSize = 15.sp,
                                        textDirection = TextDirection.Ltr
                                    )
                                )
                                Text(
                                    "↓ ${WifiMonitorManager.formatNetworkUsage(cycleRx)} • ↑ ${WifiMonitorManager.formatNetworkUsage(cycleTx)}",
                                    color = inkDim,
                                    style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Month Selector Bar
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium)),
                    colors = CardDefaults.cardColors(containerColor = ext.cardElevated),
                    shape = RoundedCornerShape(OrbitRadii.cardMedium)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                if (selectedMonth == 0) {
                                    selectedMonth = 11
                                    selectedYear -= 1
                                } else {
                                    selectedMonth -= 1
                                }
                            },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Previous Month",
                                tint = telemetryCyan,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = summary?.monthLabel ?: "…",
                                color = inkLight,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (isCurrentMonth) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(statusSuccess.copy(alpha = 0.18f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.monthly_day_today),
                                        color = statusSuccess,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.5.sp
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = {
                                if (!isCurrentMonth) {
                                    if (selectedMonth == 11) {
                                        selectedMonth = 0
                                        selectedYear += 1
                                    } else {
                                        selectedMonth += 1
                                    }
                                }
                            },
                            enabled = !isCurrentMonth,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Next Month",
                                tint = if (!isCurrentMonth) telemetryCyan else inkDim.copy(alpha = 0.3f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = telemetryCyan,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                } else if (summary != null) {
                    val s = summary!!

                    // 1. Overview Metric Pods (Total, Daily Average, Peak Day)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, telemetryCyan.copy(alpha = 0.25f), RoundedCornerShape(OrbitRadii.control)),
                            colors = CardDefaults.cardColors(containerColor = ext.cardElevated),
                            shape = RoundedCornerShape(OrbitRadii.control)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = stringResource(id = R.string.wifi_month_total_label),
                                    color = inkDim,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = s.totalFormatted,
                                    color = telemetryCyan,
                                    style = OrbitNumericStyles.metricReadout.copy(
                                        fontSize = 14.sp,
                                        textDirection = TextDirection.Ltr
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "↓ ${s.rxFormatted} • ↑ ${s.txFormatted}",
                                    color = inkDim,
                                    style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, telemetryBlue.copy(alpha = 0.25f), RoundedCornerShape(OrbitRadii.control)),
                            colors = CardDefaults.cardColors(containerColor = ext.cardElevated),
                            shape = RoundedCornerShape(OrbitRadii.control)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = stringResource(id = R.string.wifi_month_avg_label),
                                    color = inkDim,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = s.dailyAverageFormatted,
                                    color = telemetryBlue,
                                    style = OrbitNumericStyles.metricReadout.copy(
                                        fontSize = 14.sp,
                                        textDirection = TextDirection.Ltr
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(id = R.string.monthly_daily_average),
                                    color = inkDim,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, statusSuccess.copy(alpha = 0.25f), RoundedCornerShape(OrbitRadii.control)),
                            colors = CardDefaults.cardColors(containerColor = ext.cardElevated),
                            shape = RoundedCornerShape(OrbitRadii.control)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = stringResource(id = R.string.wifi_month_peak_label),
                                    color = inkDim,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = s.peakDay?.totalFormatted ?: "0 B",
                                    color = statusSuccess,
                                    style = OrbitNumericStyles.metricReadout.copy(
                                        fontSize = 14.sp,
                                        textDirection = TextDirection.Ltr
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = s.peakDay?.dateLabel ?: "—",
                                    color = inkDim,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (!s.hasUsagePermission) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, statusSuccess.copy(alpha = 0.4f), RoundedCornerShape(OrbitRadii.control)),
                            colors = CardDefaults.cardColors(
                                containerColor = statusSuccess.copy(alpha = if (ext.isDark) 0.12f else 0.08f)
                                    .compositeOver(ext.card)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            shape = RoundedCornerShape(OrbitRadii.control)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = null,
                                        tint = statusSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(id = R.string.monthly_permission_hint),
                                        color = inkLight,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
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
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = statusSuccess,
                                        contentColor = if (ext.isDark) Color(0xFF04140B) else Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.wifi_grant_permission),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // 2. Visual Daily Bar Chart / Activity Strip
                    val maxBytesInMonth = s.days.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1024L * 1024L) ?: (1024L * 1024L)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium)),
                        colors = CardDefaults.cardColors(containerColor = ext.cardElevated),
                        shape = RoundedCornerShape(OrbitRadii.cardMedium)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(id = R.string.monthly_chart_title),
                                    color = inkLight,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = "${s.days.size} d",
                                    color = inkDim,
                                    style = OrbitNumericStyles.metricCompact
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val chartScrollState = rememberScrollState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(74.dp)
                                    .horizontalScroll(chartScrollState),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                s.days.forEachIndexed { index, day ->
                                    val barRatio = (day.totalBytes.toFloat() / maxBytesInMonth.toFloat()).coerceIn(0.05f, 1f)
                                    val barHeight = (barRatio * 46f).dp
                                    val isSelected = selectedDayIndex == index
                                    val barColor = when {
                                        day.isToday -> telemetryCyan
                                        day.isExceededLimit -> statusDanger
                                        day.totalBytes > 0 -> telemetryBlue
                                        else -> ext.borderSubtle
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(20.dp)
                                            .clickable {
                                                selectedDayIndex = if (isSelected) null else index
                                                coroutineScope.launch {
                                                    val reverseIndex = s.days.size - 1 - index
                                                    listState.animateScrollToItem(reverseIndex.coerceAtLeast(0))
                                                }
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(if (isSelected) 11.dp else 8.dp)
                                                .height(barHeight)
                                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                                .background(if (isSelected) telemetryCyan else barColor)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${day.dayOfMonth}",
                                            color = if (day.isToday || isSelected) telemetryCyan else inkDim,
                                            style = OrbitNumericStyles.metricCompact,
                                            fontSize = 9.sp,
                                            fontWeight = if (day.isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 3. Everyday Usage Log
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.monthly_days_title),
                            color = inkLight,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val reversedDays = remember(s.days) { s.days.reversed() }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(reversedDays, key = { it.dayOfMonth }) { day ->
                            val isFocused = selectedDayIndex != null && s.days.getOrNull(selectedDayIndex!!)?.dayOfMonth == day.dayOfMonth

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (day.isToday || isFocused) 1.5.dp else 1.dp,
                                        color = when {
                                            isFocused -> telemetryCyan
                                            day.isToday -> telemetryCyan.copy(alpha = 0.5f)
                                            day.isExceededLimit -> statusDanger.copy(alpha = 0.45f)
                                            else -> ext.borderSubtle
                                        },
                                        shape = RoundedCornerShape(OrbitRadii.control)
                                    ),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (day.isToday) {
                                        telemetryCyan.copy(alpha = if (ext.isDark) 0.14f else 0.09f)
                                            .compositeOver(ext.card)
                                    } else {
                                        ext.cardElevated
                                    }
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                shape = RoundedCornerShape(OrbitRadii.control)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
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
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (day.isToday) telemetryCyan.copy(alpha = 0.18f) else ext.overlayCard
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "${day.dayOfMonth}",
                                                    color = if (day.isToday) telemetryCyan else inkLight,
                                                    style = OrbitNumericStyles.metricCompact,
                                                    fontSize = 12.sp
                                                )
                                                Text(
                                                    text = day.dayOfWeek.take(3),
                                                    color = if (day.isToday) telemetryCyan else inkDim,
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }

                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = day.dateLabel,
                                                    color = inkLight,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                if (day.isToday) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(telemetryCyan.copy(alpha = 0.18f))
                                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                                    ) {
                                                        Text(
                                                            text = stringResource(id = R.string.monthly_day_today),
                                                            color = telemetryCyan,
                                                            fontSize = 8.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                } else if (day.isExceededLimit) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(statusDanger.copy(alpha = 0.18f))
                                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                                    ) {
                                                        Text(
                                                            text = stringResource(id = R.string.monthly_day_exceeded),
                                                            color = statusDanger,
                                                            fontSize = 8.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                } else if (day.isFuture) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(4.dp))
                                                            .background(ext.overlayCard)
                                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                                    ) {
                                                        Text(
                                                            text = stringResource(id = R.string.monthly_day_upcoming),
                                                            color = inkDim,
                                                            fontSize = 8.5.sp
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = if (day.isFuture) "—" else "↓ ${day.rxFormatted}  •  ↑ ${day.txFormatted}",
                                                color = inkDim,
                                                style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                                fontSize = 10.sp
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = if (day.isFuture) "0 B" else day.totalFormatted,
                                            color = when {
                                                day.isExceededLimit -> statusDanger
                                                day.isToday -> telemetryCyan
                                                day.totalBytes > 0 -> inkLight
                                                else -> inkDim
                                            },
                                            style = OrbitNumericStyles.metricReadout.copy(
                                                fontSize = 13.sp,
                                                textDirection = TextDirection.Ltr
                                            )
                                        )
                                        if (s.dailyLimitMb > 0f && !day.isFuture && day.totalBytes > 0) {
                                            val pct = (day.limitPercent * 100).toInt()
                                            Text(
                                                text = "$pct%",
                                                color = if (day.isExceededLimit) statusDanger else inkDim,
                                                style = OrbitNumericStyles.metricCompact,
                                                fontSize = 9.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    border = BorderStroke(1.dp, ext.borderSubtle),
                    shape = RoundedCornerShape(OrbitRadii.control)
                ) {
                    Text(
                        text = stringResource(id = R.string.overlay_close),
                        color = inkLight,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
