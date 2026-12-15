package com.example

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.OrbitProportionalBar
import com.example.ui.components.OrbitRadii
import com.example.ui.theme.OrbitNumericStyles
import com.example.ui.theme.OrbitTheme
import com.example.ui.theme.rtlSafeLetterSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin

enum class NetworkMonitorTab {
    WIFI,
    MOBILE
}

@Composable
fun WifiMonitorCockpitContent(
    context: Context,
    accentColor: Color,
    onOpenSettings: () -> Unit,
    configVersion: Int = 0,
    modifier: Modifier = Modifier
) {
    var metrics by remember { mutableStateOf(WifiTelemetryMetrics()) }
    var showMonthlyTracker by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(NetworkMonitorTab.WIFI) }
    var lastDetectedTransport by remember { mutableStateOf<String?>(null) }
    var networkChangeTrigger by remember { mutableStateOf(0) }

    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    val layoutDirection = LocalLayoutDirection.current
    val statusWarning = ext.statusWarning
    val telemetryCyan = ext.telemetryCyan
    val telemetryBlue = ext.telemetryBlue
    val inkLight = cs.onSurface
    val inkDim = cs.onSurfaceVariant
    val statusSuccess = ext.statusSuccess
    val statusDanger = ext.statusDanger
    val gaugeTrackColor = ext.borderSubtle.copy(alpha = if (ext.isDark) 0.75f else 0.9f)

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                networkChangeTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Register active network callback to auto-detect network changes immediately
    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onCapabilitiesChanged(network: android.net.Network, networkCapabilities: NetworkCapabilities) {
                    networkChangeTrigger++
                }
                override fun onAvailable(network: android.net.Network) {
                    networkChangeTrigger++
                }
                override fun onLost(network: android.net.Network) {
                    networkChangeTrigger++
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: android.net.Network, networkCapabilities: NetworkCapabilities) {
                    networkChangeTrigger++
                }
                override fun onAvailable(network: android.net.Network) {
                    networkChangeTrigger++
                }
                override fun onLost(network: android.net.Network) {
                    networkChangeTrigger++
                }
            }
        }
        try {
            cm?.registerDefaultNetworkCallback(callback)
        } catch (_: Throwable) {}

        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (_: Throwable) {}
        }
    }

    // Auto-switch selected tab when active network changes
    LaunchedEffect(metrics.isWifi, metrics.isMobile, metrics.isConnected) {
        val currentTransport = when {
            metrics.isWifi -> "WIFI"
            metrics.isMobile -> "MOBILE"
            else -> "NONE"
        }
        if (lastDetectedTransport != currentTransport) {
            lastDetectedTransport = currentTransport
            if (metrics.isMobile) {
                selectedTab = NetworkMonitorTab.MOBILE
            } else if (metrics.isWifi) {
                selectedTab = NetworkMonitorTab.WIFI
            }
        }
    }

    // Dynamic polling: on screen open, on network change, every 30s for usage, and at midnight rollover
    LaunchedEffect(configVersion, networkChangeTrigger) {
        var lastDay = LocalDate.now()
        var lastUsageQueryTime = 0L

        metrics = WifiMonitorManager.sampleWifiMetrics(context, forceUsageQuery = true)
        lastUsageQueryTime = System.currentTimeMillis()

        while (isActive) {
            val interval = if (!WifiMonitorPreferences.isAdaptiveRefreshEnabled(context)) {
                1000L
            } else {
                metrics.adaptiveIntervalMs
            }
            delay(interval)

            val now = System.currentTimeMillis()
            val currentDay = LocalDate.now()
            val isMidnightRollover = (currentDay != lastDay)
            val isPeriodicThirtySec = (now - lastUsageQueryTime >= 30_000L)
            val shouldQueryUsage = isMidnightRollover || isPeriodicThirtySec

            if (isMidnightRollover) {
                lastDay = currentDay
            }

            metrics = WifiMonitorManager.sampleWifiMetrics(context, forceUsageQuery = shouldQueryUsage)
            if (shouldQueryUsage) {
                lastUsageQueryTime = now
            }
        }
    }

    val displayMode = remember(configVersion) { WifiMonitorPreferences.getDisplayMode(context) }
    val isPingEnabledPref = remember(configVersion) { WifiMonitorPreferences.isPingEnabled(context) }

    val infiniteTransition = rememberInfiniteTransition(label = "WifiPulseTransition")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (metrics.isHighTraffic) 600 else 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wifiPulseAlpha"
    )
    val alertPulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alertPulse"
    )

    val currentUsageBytes = if (selectedTab == NetworkMonitorTab.MOBILE) metrics.todayMobileBytes else metrics.todayWifiBytes
    val currentUsageFormatted = if (selectedTab == NetworkMonitorTab.MOBILE) metrics.todayMobileFormatted else metrics.todayWifiFormatted
    val currentUsageMb = if (selectedTab == NetworkMonitorTab.MOBILE) metrics.todayMobileMb else metrics.todayWifiMb

    val dailyLimitMb = WifiMonitorPreferences.getDailyLimitMb(context)
    val usageRatio = if (dailyLimitMb > 0f && currentUsageBytes != null) {
        (currentUsageMb / dailyLimitMb).coerceAtLeast(0f)
    } else {
        0f
    }
    val isLimitExceeded = dailyLimitMb > 0f && usageRatio >= 1.0f
    val isNearLimit = dailyLimitMb > 0f && usageRatio >= 0.8f && usageRatio < 1.0f

    val speedBps = metrics.downloadSpeedBps.toDouble()
    val speedFraction = when {
        speedBps <= 0.0 -> 0.02f
        speedBps < 100 * 1024 -> ((speedBps / (100.0 * 1024)) * 0.25).toFloat()
        speedBps < 5 * 1024 * 1024 -> (0.25 + (speedBps / (5.0 * 1024 * 1024)) * 0.45).toFloat()
        else -> (0.70 + (log10(speedBps / (5.0 * 1024 * 1024)) / 2.0).coerceIn(0.0, 0.30)).toFloat()
    }.coerceIn(0.02f, 1.0f)

    val animatedSpeedFraction by animateFloatAsState(
        targetValue = speedFraction,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "wifiSpeedFractionAnim"
    )

    Column(modifier = modifier.fillMaxWidth()) {

        // 1. Network Status Banner & Quick Action Gear
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                .background(ext.cardElevated)
                .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium))
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                        .background(if (metrics.isConnected) telemetryCyan.copy(alpha = 0.14f) else statusDanger.copy(alpha = 0.14f))
                        .border(
                            1.dp,
                            if (metrics.isConnected) telemetryCyan.copy(alpha = 0.45f) else statusDanger.copy(alpha = 0.45f),
                            RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (metrics.isWifi) Icons.Default.Wifi else if (metrics.isMobile) Icons.Default.SignalCellularAlt else Icons.Default.WifiOff,
                        contentDescription = null,
                        tint = if (metrics.isConnected) telemetryCyan else statusDanger,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (metrics.isConnected) statusSuccess.copy(alpha = pulseAlpha) else statusDanger)
                        )
                        Text(
                            text = metrics.headerLabel.ifBlank { stringResource(id = R.string.header_not_connected) },
                            color = if (metrics.isConnected) telemetryCyan else statusDanger,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = rtlSafeLetterSpacing(0.8.sp, layoutDirection)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = metrics.networkTitle,
                            color = inkLight,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (metrics.isWifi && metrics.frequencyBand.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(telemetryCyan.copy(alpha = 0.15f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = metrics.frequencyBand,
                                    color = telemetryCyan,
                                    style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                    fontSize = 9.5.sp
                                )
                            }
                        } else if (metrics.isMobile && metrics.networkGeneration.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(telemetryBlue.copy(alpha = 0.15f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = metrics.networkGeneration,
                                    color = telemetryBlue,
                                    style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                    }
                }
            }

            // Latency / Ping Pill & Calendar/Settings Actions
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (isPingEnabledPref && metrics.pingMs >= 0) {
                    val pingColor = when (metrics.pingQuality) {
                        PingQuality.ULTRA_LOW -> statusSuccess
                        PingQuality.GOOD -> telemetryCyan
                        PingQuality.HIGH -> statusWarning
                        PingQuality.OFFLINE -> inkDim
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pingColor.copy(alpha = 0.12f))
                            .border(1.dp, pingColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(pingColor)
                            )
                            Text(
                                text = stringResource(id = R.string.ping_ms_fmt, metrics.pingMs),
                                color = pingColor,
                                style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { showMonthlyTracker = true },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = stringResource(id = R.string.monthly_tracker_button),
                        tint = telemetryCyan,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = stringResource(id = R.string.dialog_set_limit_title),
                        tint = inkDim,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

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
            val isWifiSelected = selectedTab == NetworkMonitorTab.WIFI
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isWifiSelected) {
                            if (ext.isDark) telemetryCyan.copy(alpha = 0.20f).compositeOver(ext.card) else ext.card
                        } else Color.Transparent
                    )
                    .border(
                        1.dp,
                        if (isWifiSelected) telemetryCyan.copy(alpha = if (ext.isDark) 0.65f else 0.50f) else Color.Transparent,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { selectedTab = NetworkMonitorTab.WIFI }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = if (isWifiSelected) telemetryCyan else inkDim,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.wifi_app_usage_filter_wifi),
                        color = if (isWifiSelected) inkLight else inkDim,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isWifiSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    Text(
                        text = "(${metrics.todayWifiFormatted})",
                        color = if (isWifiSelected) telemetryCyan else inkDim.copy(alpha = 0.75f),
                        style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }

            val isMobileSelected = selectedTab == NetworkMonitorTab.MOBILE
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isMobileSelected) {
                            if (ext.isDark) telemetryBlue.copy(alpha = 0.20f).compositeOver(ext.card) else ext.card
                        } else Color.Transparent
                    )
                    .border(
                        1.dp,
                        if (isMobileSelected) telemetryBlue.copy(alpha = if (ext.isDark) 0.65f else 0.50f) else Color.Transparent,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { selectedTab = NetworkMonitorTab.MOBILE }
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SignalCellularAlt,
                        contentDescription = null,
                        tint = if (isMobileSelected) telemetryBlue else inkDim,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.wifi_app_usage_filter_mobile),
                        color = if (isMobileSelected) inkLight else inkDim,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isMobileSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    Text(
                        text = "(${metrics.todayMobileFormatted})",
                        color = if (isMobileSelected) telemetryBlue else inkDim.copy(alpha = 0.75f),
                        style = OrbitNumericStyles.metricCompact.copy(textDirection = TextDirection.Ltr),
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Hero Cockpit HUD
        if (displayMode == WifiMonitorPreferences.DISPLAY_USAGE_ONLY) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                    .background(ext.cardElevated)
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val usageFraction = if (metrics.dailyLimitMb > 0f && currentUsageBytes != null) {
                    (currentUsageMb / metrics.dailyLimitMb).coerceIn(0.02f, 1.0f)
                } else {
                    0.04f
                }
                val animatedUsageFraction by animateFloatAsState(
                    targetValue = usageFraction,
                    animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
                    label = "wifiUsageFractionAnim"
                )

                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 8.dp.toPx()
                        val padding = strokeWidth / 2f + 4.dp.toPx()
                        val arcRadius = (size.minDimension - padding * 2f) / 2f
                        val arcCenter = Offset(size.width / 2f, size.height / 2f)

                        val totalTicks = 18
                        val startAngleDeg = 135f
                        val sweepAngleDeg = 270f
                        val activeSweepAngle = sweepAngleDeg * animatedUsageFraction

                        for (i in 0..totalTicks) {
                            val tickAngleDeg = startAngleDeg + (sweepAngleDeg * (i.toFloat() / totalTicks))
                            val tickAngleRad = Math.toRadians(tickAngleDeg.toDouble())
                            val isTickActive = (tickAngleDeg - startAngleDeg) <= activeSweepAngle

                            val outerR = arcRadius + 5.dp.toPx()
                            val innerR = arcRadius + 2.dp.toPx()

                            val startX = arcCenter.x + innerR * cos(tickAngleRad).toFloat()
                            val startY = arcCenter.y + innerR * sin(tickAngleRad).toFloat()
                            val endX = arcCenter.x + outerR * cos(tickAngleRad).toFloat()
                            val endY = arcCenter.y + outerR * sin(tickAngleRad).toFloat()

                            val tickColor = if (isLimitExceeded) statusDanger else if (isNearLimit) statusWarning else telemetryCyan
                            drawLine(
                                color = if (isTickActive) tickColor.copy(alpha = 0.85f) else gaugeTrackColor,
                                start = Offset(startX, startY),
                                end = Offset(endX, endY),
                                strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        drawArc(
                            color = gaugeTrackColor,
                            startAngle = startAngleDeg,
                            sweepAngle = sweepAngleDeg,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        val arcGradient = if (isLimitExceeded) {
                            Brush.sweepGradient(0.0f to statusDanger, 1.0f to statusDanger)
                        } else if (isNearLimit) {
                            Brush.sweepGradient(0.0f to statusWarning, 1.0f to statusDanger)
                        } else {
                            Brush.sweepGradient(
                                0.0f to telemetryBlue,
                                0.5f to telemetryCyan,
                                1.0f to statusSuccess
                            )
                        }

                        drawArc(
                            brush = arcGradient,
                            startAngle = startAngleDeg,
                            sweepAngle = activeSweepAngle,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        if (activeSweepAngle > 5f) {
                            val tipAngleRad = Math.toRadians((startAngleDeg + activeSweepAngle).toDouble())
                            val tipX = arcCenter.x + arcRadius * cos(tipAngleRad).toFloat()
                            val tipY = arcCenter.y + arcRadius * sin(tipAngleRad).toFloat()
                            drawCircle(
                                color = if (isLimitExceeded) statusDanger else telemetryCyan,
                                radius = 5.5.dp.toPx(),
                                center = Offset(tipX, tipY)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 2.5.dp.toPx(),
                                center = Offset(tipX, tipY)
                            )
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (currentUsageBytes == null) {
                                Text(
                                    text = "—",
                                    color = inkLight,
                                    style = OrbitNumericStyles.heroTotal,
                                    fontSize = 20.sp
                                )
                                Text(
                                    text = stringResource(id = R.string.wifi_gauge_no_data),
                                    color = inkDim,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            } else if (metrics.dailyLimitMb > 0f) {
                                val percentInt = (usageRatio * 100).toInt()
                                Text(
                                    text = "$percentInt%",
                                    color = if (isLimitExceeded) statusDanger else inkLight,
                                    style = OrbitNumericStyles.heroTotal,
                                    fontSize = 18.sp
                                )
                                Text(
                                    text = stringResource(id = R.string.wifi_gauge_limit),
                                    color = if (isLimitExceeded) statusDanger else telemetryCyan,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                val formatted = currentUsageFormatted
                                val numberPart = formatted.substringBefore(" ")
                                val unitPart = formatted.substringAfter(" ", "MB")
                                Text(
                                    text = numberPart,
                                    color = inkLight,
                                    style = OrbitNumericStyles.heroTotal,
                                    fontSize = 17.sp
                                )
                                Text(
                                    text = unitPart,
                                    color = if (selectedTab == NetworkMonitorTab.MOBILE) telemetryBlue else telemetryCyan,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    val syncColor = if (metrics.hasUsagePermission) statusSuccess else telemetryCyan
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(syncColor.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(syncColor)
                            )
                            Text(
                                text = stringResource(
                                    id = if (metrics.hasUsagePermission) R.string.wifi_metric_os_sync else R.string.wifi_metric_live_track
                                ),
                                color = syncColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.5.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedTab == NetworkMonitorTab.MOBILE) {
                                stringResource(id = R.string.wifi_daily_mobile_label)
                            } else {
                                stringResource(id = R.string.daily_usage_title)
                            },
                            color = inkDim,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(telemetryCyan.copy(alpha = 0.14f))
                                .border(1.dp, telemetryCyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                                .clickable { showMonthlyTracker = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = telemetryCyan, modifier = Modifier.size(12.dp))
                                Text(
                                    stringResource(R.string.wifi_metric_monthly),
                                    color = telemetryCyan,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = currentUsageFormatted,
                        color = if (selectedTab == NetworkMonitorTab.MOBILE) telemetryBlue else telemetryCyan,
                        style = OrbitNumericStyles.heroTotal.copy(
                            fontSize = 23.sp,
                            textDirection = TextDirection.Ltr
                        )
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (metrics.dailyLimitMb > 0f && currentUsageBytes != null) {
                        val remainingMb = (metrics.dailyLimitMb - currentUsageMb).coerceAtLeast(0f)
                        val remainingStr = if (remainingMb >= 1024f) {
                            "%.2f GB".format(remainingMb / 1024f)
                        } else {
                            "%.0f MB".format(remainingMb)
                        }
                        val limitColor = if (isLimitExceeded) statusDanger else statusSuccess
                        val limitLabel = if (isLimitExceeded) stringResource(R.string.wifi_quota_exceeded) else stringResource(R.string.wifi_quota_remaining, remainingStr)
                        Text(
                            text = limitLabel,
                            color = limitColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = stringResource(id = R.string.limit_unlimited),
                            color = inkDim,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        } else {
            // Hero Cockpit HUD Speedometer (Shown for ALL and SPEED_ONLY)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(OrbitRadii.cardMedium))
                    .background(ext.cardElevated)
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 8.dp.toPx()
                        val padding = strokeWidth / 2f + 4.dp.toPx()
                        val arcRadius = (size.minDimension - padding * 2f) / 2f
                        val arcCenter = Offset(size.width / 2f, size.height / 2f)

                        val totalTicks = 18
                        val startAngleDeg = 135f
                        val sweepAngleDeg = 270f
                        val activeSweepAngle = sweepAngleDeg * animatedSpeedFraction

                        for (i in 0..totalTicks) {
                            val tickAngleDeg = startAngleDeg + (sweepAngleDeg * (i.toFloat() / totalTicks))
                            val tickAngleRad = Math.toRadians(tickAngleDeg.toDouble())
                            val isTickActive = (tickAngleDeg - startAngleDeg) <= activeSweepAngle

                            val outerR = arcRadius + 5.dp.toPx()
                            val innerR = arcRadius + 2.dp.toPx()

                            val startX = arcCenter.x + innerR * cos(tickAngleRad).toFloat()
                            val startY = arcCenter.y + innerR * sin(tickAngleRad).toFloat()
                            val endX = arcCenter.x + outerR * cos(tickAngleRad).toFloat()
                            val endY = arcCenter.y + outerR * sin(tickAngleRad).toFloat()

                            drawLine(
                                color = if (isTickActive) telemetryCyan.copy(alpha = 0.85f) else gaugeTrackColor,
                                start = Offset(startX, startY),
                                end = Offset(endX, endY),
                                strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        drawArc(
                            color = gaugeTrackColor,
                            startAngle = startAngleDeg,
                            sweepAngle = sweepAngleDeg,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        val arcGradient = Brush.sweepGradient(
                            0.0f to telemetryBlue,
                            0.45f to telemetryCyan,
                            0.85f to statusSuccess,
                            1.0f to telemetryBlue
                        )
                        drawArc(
                            brush = arcGradient,
                            startAngle = startAngleDeg,
                            sweepAngle = activeSweepAngle,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        if (activeSweepAngle > 5f) {
                            val tipAngleRad = Math.toRadians((startAngleDeg + activeSweepAngle).toDouble())
                            val tipX = arcCenter.x + arcRadius * cos(tipAngleRad).toFloat()
                            val tipY = arcCenter.y + arcRadius * sin(tipAngleRad).toFloat()
                            drawCircle(
                                color = telemetryCyan,
                                radius = 5.5.dp.toPx(),
                                center = Offset(tipX, tipY)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 2.5.dp.toPx(),
                                center = Offset(tipX, tipY)
                            )
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = metrics.downloadValueStr,
                                color = inkLight,
                                style = OrbitNumericStyles.heroTotal,
                                fontSize = 18.sp
                            )
                            Text(
                                text = metrics.downloadUnitStr,
                                color = telemetryCyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = null,
                                tint = telemetryCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.download_speed),
                                color = inkDim,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "${metrics.downloadValueStr} ${metrics.downloadUnitStr}",
                            color = telemetryCyan,
                            style = OrbitNumericStyles.metricReadout.copy(
                                fontSize = 14.sp,
                                textDirection = TextDirection.Ltr
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = null,
                                tint = statusWarning,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(id = R.string.upload_speed),
                                color = inkDim,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "${metrics.uploadValueStr} ${metrics.uploadUnitStr}",
                            color = statusWarning,
                            style = OrbitNumericStyles.metricReadout.copy(
                                fontSize = 14.sp,
                                textDirection = TextDirection.Ltr
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 14-Segment VU Activity Meter
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val segmentCount = 14
                        for (idx in 0 until segmentCount) {
                            val segFrac = (idx + 1).toFloat() / segmentCount
                            val isLit = segFrac <= (animatedSpeedFraction + 0.05f)
                            val segColor = when {
                                segFrac > 0.8f -> statusDanger
                                segFrac > 0.45f -> telemetryCyan
                                else -> telemetryBlue
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isLit) segColor else gaugeTrackColor)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (metrics.isHighTraffic) Icons.Default.Bolt else Icons.Default.BatterySaver,
                            contentDescription = null,
                            tint = if (metrics.isHighTraffic) telemetryCyan else statusSuccess,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (metrics.isHighTraffic) {
                                stringResource(id = R.string.adaptive_refresh_live)
                            } else {
                                stringResource(id = R.string.adaptive_refresh_idle)
                            },
                            color = if (metrics.isHighTraffic) telemetryCyan else statusSuccess,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = rtlSafeLetterSpacing(0.4.sp, layoutDirection)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }

        // 3. Avionics Metric Pods (Tailored per Display Mode)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val limitBorderColor = when {
                metrics.isLimitExceeded -> statusDanger
                metrics.isNearLimit -> statusWarning
                else -> telemetryBlue
            }
            val pingStatColor = when (metrics.pingQuality) {
                PingQuality.ULTRA_LOW -> statusSuccess
                PingQuality.GOOD -> telemetryCyan
                PingQuality.HIGH -> statusWarning
                PingQuality.OFFLINE -> inkDim
            }

            when (displayMode) {
                WifiMonitorPreferences.DISPLAY_SPEED_ONLY -> {
                    MetricPodCard(
                        modifier = Modifier.weight(1f),
                        accent = telemetryCyan,
                        icon = Icons.Default.Speed,
                        label = stringResource(R.string.wifi_metric_link_speed),
                        value = stringResource(R.string.wifi_speed_mbps_format, metrics.linkSpeedMbps),
                        barProgress = (metrics.linkSpeedMbps / 866f).coerceIn(0.15f, 1f)
                    )
                    MetricPodCard(
                        modifier = Modifier.weight(1f),
                        accent = telemetryBlue,
                        icon = Icons.Default.Wifi,
                        label = stringResource(R.string.wifi_metric_band),
                        value = if (metrics.frequencyBand.isNotEmpty()) metrics.frequencyBand else "2.4 GHz",
                        barProgress = 0.7f
                    )
                    MetricPodCard(
                        modifier = Modifier.weight(1f),
                        accent = pingStatColor,
                        icon = Icons.Default.Sensors,
                        label = stringResource(R.string.wifi_metric_latency),
                        value = if (metrics.pingMs >= 0) stringResource(id = R.string.ping_ms_fmt, metrics.pingMs) else stringResource(id = R.string.ping_offline),
                        barProgress = if (metrics.pingMs >= 0) (1f - (metrics.pingMs / 200f)).coerceIn(0.15f, 1f) else 0.1f
                    )
                }

                WifiMonitorPreferences.DISPLAY_USAGE_ONLY -> {
                    MetricPodCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenSettings() },
                        accent = limitBorderColor,
                        borderOverride = if (metrics.isLimitExceeded) statusDanger.copy(alpha = alertPulseAlpha) else null,
                        icon = if (metrics.isLimitExceeded) Icons.Default.Warning else Icons.Default.Speed,
                        label = stringResource(id = R.string.daily_limit_title),
                        value = if (metrics.dailyLimitMb > 0f) {
                            val percentInt = (metrics.dailyLimitPercent * 100).toInt()
                            stringResource(id = R.string.daily_limit_used_fmt, percentInt)
                        } else {
                            stringResource(id = R.string.daily_limit_none)
                        },
                        barProgress = if (metrics.dailyLimitMb > 0f) metrics.dailyLimitPercent.coerceIn(0f, 1f) else 0.25f
                    )
                    MetricPodCard(
                        modifier = Modifier.weight(1f),
                        accent = telemetryCyan,
                        icon = Icons.Default.Wifi,
                        label = stringResource(R.string.wifi_metric_link_band),
                        value = metrics.linkAndBand,
                        barProgress = 0.72f
                    )
                    MetricPodCard(
                        modifier = Modifier.weight(1f),
                        accent = pingStatColor,
                        icon = Icons.Default.Sensors,
                        label = stringResource(R.string.wifi_metric_latency),
                        value = if (metrics.pingMs >= 0) stringResource(id = R.string.ping_ms_fmt, metrics.pingMs) else stringResource(id = R.string.ping_offline),
                        barProgress = if (metrics.pingMs >= 0) (1f - (metrics.pingMs / 200f)).coerceIn(0.15f, 1f) else 0.1f
                    )
                }

                else -> {
                    MetricPodCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showMonthlyTracker = true },
                        accent = if (selectedTab == NetworkMonitorTab.MOBILE) telemetryBlue else telemetryCyan,
                        icon = Icons.Default.DataUsage,
                        label = if (selectedTab == NetworkMonitorTab.MOBILE) {
                            stringResource(id = R.string.wifi_daily_mobile_label)
                        } else {
                            stringResource(id = R.string.wifi_daily_wifi_label)
                        },
                        value = currentUsageFormatted,
                        badgeText = stringResource(
                            if (metrics.hasUsagePermission) R.string.wifi_metric_os_sync else R.string.wifi_metric_live_track
                        ),
                        badgeColor = if (metrics.hasUsagePermission) statusSuccess else telemetryCyan,
                        barProgress = if (metrics.dailyLimitMb > 0f) usageRatio.coerceIn(0.1f, 1f) else 0.6f
                    )
                    MetricPodCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenSettings() },
                        accent = limitBorderColor,
                        borderOverride = if (isLimitExceeded) statusDanger.copy(alpha = alertPulseAlpha) else null,
                        icon = if (isLimitExceeded) Icons.Default.Warning else Icons.Default.Speed,
                        label = stringResource(id = R.string.daily_limit_title),
                        value = if (metrics.dailyLimitMb > 0f && currentUsageBytes != null) {
                            val percentInt = (usageRatio * 100).toInt()
                            stringResource(id = R.string.daily_limit_used_fmt, percentInt)
                        } else {
                            stringResource(id = R.string.limit_unlimited)
                        },
                        barProgress = if (metrics.dailyLimitMb > 0f) usageRatio.coerceIn(0f, 1f) else 0.25f
                    )
                    MetricPodCard(
                        modifier = Modifier.weight(1f),
                        accent = pingStatColor,
                        icon = Icons.Default.Sensors,
                        label = stringResource(R.string.wifi_metric_latency),
                        value = if (metrics.pingMs >= 0) stringResource(id = R.string.ping_ms_fmt, metrics.pingMs) else stringResource(id = R.string.ping_offline),
                        barProgress = if (metrics.pingMs >= 0) (1f - (metrics.pingMs / 200f)).coerceIn(0.15f, 1f) else 0.1f
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3.5. OS Data Usage Sync Reminder Banner (if not yet granted)
        if (!metrics.hasUsagePermission && displayMode != WifiMonitorPreferences.DISPLAY_SPEED_ONLY) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(OrbitRadii.control))
                    .background(telemetryCyan.copy(alpha = if (ext.isDark) 0.12f else 0.09f).compositeOver(ext.card))
                    .border(1.dp, telemetryCyan.copy(alpha = 0.35f), RoundedCornerShape(OrbitRadii.control))
                    .clickable {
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
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        tint = telemetryCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(id = R.string.network_usage_perm_desc),
                        color = inkLight,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.network_usage_grant_btn),
                    color = telemetryCyan,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // 4. Limit Alert Banners
        AnimatedVisibility(
            visible = (isLimitExceeded || isNearLimit) && displayMode != WifiMonitorPreferences.DISPLAY_SPEED_ONLY && currentUsageBytes != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            val alertBannerColor = if (isLimitExceeded) statusDanger else statusWarning
            val percentInt = (usageRatio * 100).toInt()
            val bannerText = if (isLimitExceeded) {
                stringResource(id = R.string.daily_limit_exceeded, percentInt)
            } else {
                stringResource(id = R.string.daily_limit_warning, percentInt)
            }

            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OrbitRadii.control))
                        .background(alertBannerColor.copy(alpha = if (ext.isDark) 0.15f else 0.10f).compositeOver(ext.card))
                        .border(
                            1.dp,
                            alertBannerColor.copy(alpha = alertPulseAlpha),
                            RoundedCornerShape(OrbitRadii.control)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (metrics.isLimitExceeded) Icons.Default.ErrorOutline else Icons.Default.Warning,
                        contentDescription = null,
                        tint = alertBannerColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = bannerText,
                        color = alertBannerColor,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // 5. Quick Set Limit & Customization Cockpit Action Bar
        Button(
            onClick = onOpenSettings,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("wifi_monitor_config_button"),
            shape = RoundedCornerShape(OrbitRadii.control),
            colors = ButtonDefaults.buttonColors(
                containerColor = ext.cardElevated,
                contentColor = inkLight
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
                focusedElevation = 0.dp,
                hoveredElevation = 0.dp
            ),
            border = BorderStroke(1.dp, ext.borderSubtle),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = cs.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(id = R.string.dialog_set_limit_title),
                        color = inkLight,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(cs.primaryContainer)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (metrics.dailyLimitMb > 0f) {
                            stringResource(id = R.string.wifi_limit_active_fmt, metrics.dailyLimitMb.toInt())
                        } else {
                            stringResource(id = R.string.wifi_limit_off_label)
                        },
                        color = cs.onPrimaryContainer,
                        style = OrbitNumericStyles.metricCompact,
                        fontSize = 10.sp
                    )
                }
            }
        }

        if (showMonthlyTracker) {
            WifiMonthlyTrackerDialog(
                context = context,
                initialTab = selectedTab,
                onDismiss = { showMonthlyTracker = false }
            )
        }
    }
}

@Composable
private fun MetricPodCard(
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    barProgress: Float,
    modifier: Modifier = Modifier,
    borderOverride: Color? = null,
    badgeText: String? = null,
    badgeColor: Color = accent
) {
    val ext = OrbitTheme.colors
    val cs = MaterialTheme.colorScheme
    Card(
        modifier = modifier
            .border(1.dp, borderOverride ?: ext.borderSubtle, RoundedCornerShape(OrbitRadii.cardMedium)),
        colors = CardDefaults.cardColors(containerColor = ext.cardElevated),
        shape = RoundedCornerShape(OrbitRadii.cardMedium)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 9.dp)
            ) {
                if (!badgeText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(badgeColor.copy(alpha = 0.18f))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = badgeColor,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                    Text(
                        text = label,
                        color = cs.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = value,
                    color = accent,
                    style = OrbitNumericStyles.metricReadout.copy(
                        fontSize = 12.5.sp,
                        textDirection = TextDirection.Ltr
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(7.dp))
                OrbitProportionalBar(
                    progress = barProgress,
                    startColor = accent,
                    endColor = accent.copy(alpha = 0.75f),
                    height = 4.dp
                )
            }
        }
    }
}
