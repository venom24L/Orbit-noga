package com.example

import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Process
import android.telephony.TelephonyManager
import com.example.data.OrbitDatabase
import com.example.wifi.WifiBackgroundTracker
import com.example.wifi.WifiSsidCheckpointStore
import com.example.wifi.WifiSsidResolver
import com.example.wifi.WifiSsidTrackerEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Locale

enum class PingQuality {
    ULTRA_LOW,
    GOOD,
    HIGH,
    OFFLINE
}

data class NetworkSliceUsage(
    val name: String,
    val bytesUsed: Long,
    val formattedUsage: String,
    val sharePercent: Float,
    val isUnassigned: Boolean = false,
    val isResidual: Boolean = false,
    val isMobileCarrier: Boolean = false
)

data class DayWifiUsage(
    val dayOfMonth: Int,
    val dayOfWeek: String,
    val dateLabel: String,
    val rxBytes: Long,
    val txBytes: Long,
    val totalBytes: Long,
    val totalFormatted: String,
    val rxFormatted: String,
    val txFormatted: String,
    val isToday: Boolean,
    val isFuture: Boolean,
    val isExceededLimit: Boolean = false,
    val limitPercent: Float = 0f,
    val networks: List<NetworkSliceUsage> = emptyList()
)

data class MonthWifiSummary(
    val year: Int,
    val month: Int,
    val monthLabel: String,
    val totalBytes: Long,
    val totalFormatted: String,
    val rxBytes: Long,
    val rxFormatted: String,
    val txBytes: Long,
    val txFormatted: String,
    val dailyAverageBytes: Long,
    val dailyAverageFormatted: String,
    val peakDay: DayWifiUsage?,
    val days: List<DayWifiUsage>,
    val hasUsagePermission: Boolean,
    val dailyLimitMb: Float,
    val monthNetworks: List<NetworkSliceUsage> = emptyList()
)

data class DeviceNetworkStats(
    val rxBytes: Long,
    val txBytes: Long,
    val totalBytes: Long
)

data class WifiTelemetryMetrics(
    val isConnected: Boolean = false,
    val isWifi: Boolean = false,
    val isMobile: Boolean = false,
    val headerLabel: String = "",
    val networkTitle: String = "",
    val linkAndBand: String = "—",
    val ssid: String = "",
    val frequencyBand: String = "",
    val linkSpeedMbps: Int = 0,
    val carrierName: String = "",
    val networkGeneration: String = "",
    val signalLevel: Int = 3,
    val downloadSpeedBps: Long = 0L,
    val uploadSpeedBps: Long = 0L,
    val downloadValueStr: String = "0",
    val downloadUnitStr: String = "KB/s",
    val uploadValueStr: String = "0",
    val uploadUnitStr: String = "KB/s",
    val speedUnitIsBits: Boolean = false,

    // Today Wi-Fi usage (00:00:00 local time to now)
    val todayWifiBytes: Long? = null,
    val todayWifiFormatted: String = "—",
    val todayWifiMb: Float = 0f,

    // Today Mobile data usage (00:00:00 local time to now)
    val todayMobileBytes: Long? = null,
    val todayMobileFormatted: String = "—",
    val todayMobileMb: Float = 0f,

    // Usage for active connection / default tab
    val todayBytes: Long = 0L,
    val todayUsageFormatted: String = "—",
    val todayUsageMb: Float = 0f,

    val hasUsagePermission: Boolean = false,
    val pingMs: Int = -1,
    val pingQuality: PingQuality = PingQuality.OFFLINE,
    val dailyLimitMb: Float = 0f,
    val dailyLimitPercent: Float = 0f,
    val isNearLimit: Boolean = false,
    val isLimitExceeded: Boolean = false,
    val isHighTraffic: Boolean = false,
    val adaptiveIntervalMs: Long = 1000L
)

object WifiMonitorManager {

    private var lastSpeedSampleTime = 0L
    private var lastTotalRx = -1L
    private var lastTotalTx = -1L
    private var lastMobileRx = -1L
    private var lastMobileTx = -1L
    private var lastDownloadBps = 0L
    private var lastUploadBps = 0L

    private var lastPingSampleTime = 0L
    private var cachedPingMs = -1

    // Cached usage telemetry to avoid pounding NetworkStatsManager every second
    private var lastUsageQueryTimestamp = 0L
    private var cachedTodayWifiBytes: Long? = null
    private var cachedTodayMobileBytes: Long? = null
    private var liveWifiAtNsmAnchor = 0L
    private var liveMobileAtNsmAnchor = 0L
    private var cachedUsageDate: String = ""

    private val _todayWifiTotalFlow = MutableStateFlow(0L)
    val todayWifiTotalFlow: StateFlow<Long> = _todayWifiTotalFlow.asStateFlow()

    private val historyReconcileMutex = Mutex()

    suspend fun reconcileCorruptedWifiHistoryIfNeeded(context: Context) {
        if (WifiMonitorPreferences.isOsHistoryReconciledV2(context)) return
        if (!hasUsageStatsPermission(context)) return

        historyReconcileMutex.withLock {
            if (WifiMonitorPreferences.isOsHistoryReconciledV2(context)) return
            val appCtx = context.applicationContext
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val todayStr = today.toString()
            val nowMillis = System.currentTimeMillis()
            val dao = OrbitDatabase.getDatabase(appCtx).wifiSsidUsageDao()

            val trackedDates = try {
                dao.getAllTrackedDates()
            } catch (_: Throwable) {
                emptyList()
            }
            val prefDates = WifiMonitorPreferences.getAllHistoricalWifiDates(appCtx)
            val allDates = (trackedDates + prefDates + todayStr).distinct()

            for (dateStr in allDates) {
                val parsedDate = try {
                    LocalDate.parse(dateStr)
                } catch (_: Throwable) {
                    continue
                }
                if (parsedDate.isAfter(today)) continue

                val dayStart = parsedDate.atStartOfDay(zone).toInstant().toEpochMilli()
                val dayEnd = if (parsedDate == today) {
                    nowMillis
                } else {
                    parsedDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
                }
                val osWifi = queryDeviceUsageBytes(
                    context = appCtx,
                    networkType = ConnectivityManager.TYPE_WIFI,
                    startTime = dayStart,
                    endTime = dayEnd
                ) ?: continue

                if (parsedDate == today) {
                    val savedToday = WifiMonitorPreferences.getAccumulatedTodayBytes(appCtx)
                    if (savedToday > osWifi + (16L * 1024L * 1024L)) {
                        WifiMonitorPreferences.reconcileTodayWithOsExact(appCtx, dateStr, osWifi)
                    }
                    val roomToday = try {
                        dao.getUsageForDate(dateStr).sumOf { it.bytesUsed }
                    } catch (_: Throwable) {
                        0L
                    }
                    if (roomToday > osWifi + (16L * 1024L * 1024L)) {
                        try {
                            dao.clampDateUsageToOsTotal(dateStr, osWifi)
                            val store = WifiSsidCheckpointStore(appCtx)
                            val cp = store.readCheckpoint()
                            if (cp.baselineDate == dateStr) {
                                store.writeCheckpoint(
                                    cp.copy(
                                        baselineCounterBytes = -1L,
                                        nsmAnchorTodayBytes = osWifi,
                                        trackedAtNsmAnchorBytes = osWifi
                                    )
                                )
                            }
                        } catch (_: Throwable) {
                        }
                    }
                } else {
                    val prefStored = WifiMonitorPreferences.getHistoricalDayBytes(
                        appCtx,
                        parsedDate.year,
                        parsedDate.monthValue - 1,
                        parsedDate.dayOfMonth
                    )
                    if (prefStored > osWifi) {
                        WifiMonitorPreferences.setHistoricalDayBytesExact(appCtx, dateStr, osWifi)
                    }
                    try {
                        dao.clampDateUsageToOsTotal(dateStr, osWifi)
                    } catch (_: Throwable) {
                    }
                }
            }

            cachedTodayWifiBytes = null
            liveWifiAtNsmAnchor = 0L
            lastUsageQueryTimestamp = 0L
            WifiMonitorPreferences.markOsHistoryReconciledV2(appCtx)
        }
    }

    suspend fun refreshTodayWifiTotalBytes(context: Context): Long = withContext(Dispatchers.IO) {
        val todayStr = LocalDate.now().toString()
        val nowMillis = System.currentTimeMillis()
        val hasUsagePerm = hasUsageStatsPermission(context)

        if (hasUsagePerm) {
            reconcileCorruptedWifiHistoryIfNeeded(context)
        }

        val liveWifiToday = WifiMonitorPreferences.updateTrafficDelta(context)

        if (cachedUsageDate != todayStr) {
            cachedTodayWifiBytes = null
            cachedTodayMobileBytes = null
            liveWifiAtNsmAnchor = 0L
            liveMobileAtNsmAnchor = 0L
            cachedUsageDate = todayStr
        }

        if (hasUsagePerm && (cachedTodayWifiBytes == null || nowMillis - lastUsageQueryTimestamp >= 15_000L)) {
            val todayStart = WifiMonitorPreferences.getTodayStartEpoch()
            val nsmWifi = queryDeviceUsageBytes(
                context = context,
                networkType = ConnectivityManager.TYPE_WIFI,
                startTime = todayStart,
                endTime = nowMillis
            )
            if (nsmWifi != null) {
                val prevNsmWifi = cachedTodayWifiBytes
                if (prevNsmWifi == null || nsmWifi > prevNsmWifi) {
                    cachedTodayWifiBytes = nsmWifi
                    liveWifiAtNsmAnchor = liveWifiToday
                }
            }
            lastUsageQueryTimestamp = nowMillis
        } else if (!hasUsagePerm) {
            cachedTodayWifiBytes = null
            liveWifiAtNsmAnchor = 0L
        }

        val anchor = cachedTodayWifiBytes
        val total = if (hasUsagePerm && anchor != null) {
            maxOf(anchor, anchor + (liveWifiToday - liveWifiAtNsmAnchor).coerceAtLeast(0L))
        } else {
            liveWifiToday
        }
        _todayWifiTotalFlow.value = total
        total
    }

    /**
     * Checks whether the user has granted the special PACKAGE_USAGE_STATS permission
     * to read system-wide historical network telemetry.
     */
    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            if (mode == AppOpsManager.MODE_ALLOWED) {
                true
            } else if (mode == AppOpsManager.MODE_DEFAULT) {
                context.checkCallingOrSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Formats network bytes strictly with the requested display rules:
     * - < 1 MB: show KB (no decimals)
     * - < 1 GB: show MB (1 decimal)
     * - >= 1 GB: show GB (2 decimals)
     * Uses 1024-based binary units to match Android system numbers.
     * Returns "—" on null or negative values.
     */
    fun formatNetworkUsage(bytes: Long?): String {
        if (bytes == null || bytes < 0L) return "—"
        val b = bytes.toDouble()
        val oneKb = 1024.0
        val oneMb = 1024.0 * 1024.0
        val oneGb = 1024.0 * 1024.0 * 1024.0

        return when {
            b < oneMb -> {
                val kb = b / oneKb
                String.format(Locale.US, "%.0f KB", kb)
            }
            b < oneGb -> {
                val mb = b / oneMb
                String.format(Locale.US, "%.1f MB", mb)
            }
            else -> {
                val gb = b / oneGb
                String.format(Locale.US, "%.2f GB", gb)
            }
        }
    }

    fun formatDataSize(bytes: Long): String {
        return formatNetworkUsage(bytes)
    }

    /**
     * Queries device total network usage (rxBytes + txBytes) for the specified network type and time range.
     * Uses NetworkStatsManager.querySummaryForDevice only.
     * Runs strictly on Dispatchers.IO.
     * Catches RemoteException, SecurityException, and null buckets; on failure returns null ("—").
     *
     * Note: The Android system updates network stats periodically, so a small delay vs. real-time is expected.
     */
    suspend fun queryDeviceUsageBytes(
        context: Context,
        networkType: Int,
        startTime: Long,
        endTime: Long
    ): Long? = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission(context)) return@withContext null
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return@withContext null

        val subscriberId: String? = if (networkType == ConnectivityManager.TYPE_MOBILE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                null
            } else {
                try {
                    val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                    @Suppress("DEPRECATION")
                    tm?.subscriberId
                } catch (_: SecurityException) {
                    null
                } catch (_: Throwable) {
                    null
                }
            }
        } else {
            null
        }

        try {
            val bucket = nsm.querySummaryForDevice(networkType, subscriberId, startTime, endTime)
            if (bucket != null) {
                bucket.rxBytes + bucket.txBytes
            } else {
                null
            }
        } catch (_: android.os.RemoteException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Detailed query returning rxBytes, txBytes, and totalBytes.
     */
    suspend fun queryDeviceStatsDetailed(
        context: Context,
        networkType: Int,
        startTime: Long,
        endTime: Long
    ): DeviceNetworkStats? = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission(context)) return@withContext null
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return@withContext null

        val subscriberId: String? = if (networkType == ConnectivityManager.TYPE_MOBILE) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                null
            } else {
                try {
                    val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                    @Suppress("DEPRECATION")
                    tm?.subscriberId
                } catch (_: SecurityException) {
                    null
                } catch (_: Throwable) {
                    null
                }
            }
        } else {
            null
        }

        try {
            val bucket = nsm.querySummaryForDevice(networkType, subscriberId, startTime, endTime)
            if (bucket != null) {
                DeviceNetworkStats(
                    rxBytes = bucket.rxBytes,
                    txBytes = bucket.txBytes,
                    totalBytes = bucket.rxBytes + bucket.txBytes
                )
            } else {
                null
            }
        } catch (_: android.os.RemoteException) {
            null
        } catch (_: SecurityException) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Samples network metrics including active network detection (Wi-Fi vs Mobile),
     * live speed counters, and today's local daily usage.
     */
    suspend fun sampleWifiMetrics(
        context: Context,
        forceUsageQuery: Boolean = false
    ): WifiTelemetryMetrics = withContext(Dispatchers.IO) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(activeNetwork)

        val isConnected = caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isWifiByCaps = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val connSnapshot = WifiSsidResolver.resolveWifiConnectivityWithoutLocation(
            context = context,
            capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities ?: caps
        )
        val isWifi = isWifiByCaps || connSnapshot.isWifiConnected
        val isMobile = !isWifi && caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)

        // 1. Wi-Fi Band & Signal Level
        var linkSpeed = 0
        var signalLevel = 3
        var frequencyBand = ""
        var wifiSsid = ""
        if (isWifi) {
            try {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val info = wm?.connectionInfo
                val freq = info?.frequency ?: 0
                frequencyBand = when {
                    freq in 2400..2500 -> "2.4 GHz"
                    freq in 4900..5900 -> "5 GHz"
                    freq in 5925..7125 -> "6 GHz"
                    else -> ""
                }
                val rawLink = info?.linkSpeed ?: -1
                linkSpeed = if (rawLink > 0) {
                    rawLink
                } else if (caps != null) {
                    caps.linkDownstreamBandwidthKbps / 1000
                } else {
                    0
                }
                val rssi = info?.rssi ?: -70
                signalLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps != null) {
                    caps.signalStrength.coerceIn(0, 4)
                } else {
                    WifiManager.calculateSignalLevel(rssi, 5).coerceIn(0, 4)
                }
                val activeTrackedName = WifiSsidTrackerEngine.activeSsidFlow.value
                    ?.takeIf { it.isNotBlank() && it != WifiSsidTrackerEngine.UNASSIGNED_WIFI_LABEL }
                val capSsid = activeTrackedName
                    ?: WifiSsidResolver.extractSsidFromCapabilities(caps)
                    ?: WifiSsidResolver.extractSsidFromCapabilities(WifiBackgroundTracker.latestWifiCapabilities)
                    ?: connSnapshot.optionalSsid
                wifiSsid = capSsid ?: getWifiSsid(context, frequencyBand)
            } catch (_: Throwable) {}
        }

        // 2. Mobile Carrier & Network Generation
        var carrierName = ""
        var networkGeneration = ""
        if (isMobile) {
            carrierName = getCarrierName(context)
            networkGeneration = getMobileNetworkGeneration(context)
        }

        // 3. Header, Title, Link & Band
        val headerLabel = when {
            !isConnected -> context.getString(R.string.header_not_connected)
            isWifi -> context.getString(R.string.header_connected_wifi)
            isMobile -> context.getString(R.string.header_connected_mobile)
            else -> context.getString(R.string.header_connected)
        }

        val networkTitle = when {
            !isConnected -> context.getString(R.string.wifi_disconnected)
            isWifi -> wifiSsid
            isMobile -> carrierName
            else -> context.getString(R.string.network_connected)
        }

        val linkAndBand = when {
            !isConnected -> "—"
            isWifi -> {
                if (frequencyBand.isNotBlank() && linkSpeed > 0) {
                    "$frequencyBand · $linkSpeed Mbps"
                } else if (linkSpeed > 0) {
                    "$linkSpeed Mbps"
                } else if (frequencyBand.isNotBlank()) {
                    frequencyBand
                } else {
                    "—"
                }
            }
            isMobile -> {
                if (networkGeneration.isNotBlank()) networkGeneration else context.getString(R.string.network_cellular)
            }
            else -> "—"
        }

        // 4. Real-Time Speeds (elapsed delta calculation for download/upload live sweep)
        val nowElapsed = android.os.SystemClock.elapsedRealtime()
        val totalRx = TrafficStats.getTotalRxBytes()
        val totalTx = TrafficStats.getTotalTxBytes()
        val mobileRx = TrafficStats.getMobileRxBytes()
        val mobileTx = TrafficStats.getMobileTxBytes()

        var downloadBps = 0L
        var uploadBps = 0L

        if (lastSpeedSampleTime > 0L && lastTotalRx >= 0L && totalRx >= lastTotalRx) {
            val elapsedMs = nowElapsed - lastSpeedSampleTime
            val elapsedSec = elapsedMs / 1000.0
            if (elapsedSec in 0.15..10.0) {
                val deltaTotalRx = totalRx - lastTotalRx
                val deltaTotalTx = if (lastTotalTx >= 0L && totalTx >= lastTotalTx) totalTx - lastTotalTx else 0L

                val deltaMobileRx = if (mobileRx >= 0L && lastMobileRx >= 0L && mobileRx >= lastMobileRx) {
                    mobileRx - lastMobileRx
                } else {
                    0L
                }
                val deltaMobileTx = if (mobileTx >= 0L && lastMobileTx >= 0L && mobileTx >= lastMobileTx) {
                    mobileTx - lastMobileTx
                } else {
                    0L
                }

                val deltaRx = if (isWifi) (deltaTotalRx - deltaMobileRx).coerceAtLeast(0L) else if (isMobile) deltaMobileRx else deltaTotalRx
                val deltaTx = if (isWifi) (deltaTotalTx - deltaMobileTx).coerceAtLeast(0L) else if (isMobile) deltaMobileTx else deltaTotalTx

                val rawDl = (deltaRx / elapsedSec).toLong()
                val rawUl = (deltaTx / elapsedSec).toLong()

                downloadBps = if (lastDownloadBps <= 0L || rawDl > lastDownloadBps) {
                    rawDl
                } else {
                    ((rawDl * 0.75) + (lastDownloadBps * 0.25)).toLong()
                }
                uploadBps = if (lastUploadBps <= 0L || rawUl > lastUploadBps) {
                    rawUl
                } else {
                    ((rawUl * 0.75) + (lastUploadBps * 0.25)).toLong()
                }
            }
        }

        lastSpeedSampleTime = nowElapsed
        lastTotalRx = totalRx
        lastTotalTx = totalTx
        lastMobileRx = mobileRx
        lastMobileTx = mobileTx
        lastDownloadBps = downloadBps
        lastUploadBps = uploadBps

        val useBits = WifiMonitorPreferences.isSpeedUnitBits(context)
        val (dlVal, dlUnit) = formatSpeedComponents(downloadBps, useBits)
        val (ulVal, ulUnit) = formatSpeedComponents(uploadBps, useBits)

        // 5. Daily Usage Calculation: Combine instant TrafficStats / NetworkStatsManager OS Sync
        val hasUsagePerm = hasUsageStatsPermission(context)
        val todayStr = LocalDate.now().toString()
        val nowMillis = System.currentTimeMillis()

        if (hasUsagePerm) {
            reconcileCorruptedWifiHistoryIfNeeded(context)
        }

        try {
            WifiSsidTrackerEngine.getInstance(context.applicationContext).syncCurrentState(
                context = context.applicationContext,
                capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities ?: caps,
                forceNsmQuery = forceUsageQuery
            )
        } catch (_: Throwable) {}

        val liveWifiToday = WifiMonitorPreferences.updateTrafficDelta(context)
        val liveMobileToday = WifiMonitorPreferences.updateMobileTrafficDelta(context)

        if (cachedUsageDate != todayStr) {
            cachedTodayWifiBytes = null
            cachedTodayMobileBytes = null
            liveWifiAtNsmAnchor = 0L
            liveMobileAtNsmAnchor = 0L
            cachedUsageDate = todayStr
        }

        val shouldQueryUsage = forceUsageQuery ||
                (nowMillis - lastUsageQueryTimestamp >= 30_000L) ||
                (cachedTodayWifiBytes == null)

        if (hasUsagePerm && shouldQueryUsage) {
            val todayStart = WifiMonitorPreferences.getTodayStartEpoch()
            val nsmWifi = queryDeviceUsageBytes(
                context = context,
                networkType = ConnectivityManager.TYPE_WIFI,
                startTime = todayStart,
                endTime = nowMillis
            )
            if (nsmWifi != null) {
                val prevNsmWifi = cachedTodayWifiBytes
                if (prevNsmWifi == null || nsmWifi > prevNsmWifi) {
                    cachedTodayWifiBytes = nsmWifi
                    liveWifiAtNsmAnchor = liveWifiToday
                }
            }
            val nsmMobile = queryDeviceUsageBytes(
                context = context,
                networkType = ConnectivityManager.TYPE_MOBILE,
                startTime = todayStart,
                endTime = nowMillis
            )
            if (nsmMobile != null) {
                val prevNsmMobile = cachedTodayMobileBytes
                if (prevNsmMobile == null || nsmMobile > prevNsmMobile) {
                    cachedTodayMobileBytes = nsmMobile
                    liveMobileAtNsmAnchor = liveMobileToday
                }
            }
            lastUsageQueryTimestamp = nowMillis
        } else if (!hasUsagePerm) {
            cachedTodayWifiBytes = null
            cachedTodayMobileBytes = null
            liveWifiAtNsmAnchor = 0L
            liveMobileAtNsmAnchor = 0L
        }

        val nsmWifiAnchor = cachedTodayWifiBytes
        val todayWifiBytes: Long = if (hasUsagePerm && nsmWifiAnchor != null) {
            val deltaSinceAnchor = (liveWifiToday - liveWifiAtNsmAnchor).coerceAtLeast(0L)
            maxOf(nsmWifiAnchor, nsmWifiAnchor + deltaSinceAnchor)
        } else {
            liveWifiToday
        }
        _todayWifiTotalFlow.value = todayWifiBytes
        val todayWifiFormatted = formatNetworkUsage(todayWifiBytes)
        val todayWifiMb = (todayWifiBytes.toDouble() / (1024.0 * 1024.0)).toFloat()

        val nsmMobileAnchor = cachedTodayMobileBytes
        val todayMobileBytes: Long = if (hasUsagePerm && nsmMobileAnchor != null) {
            val deltaSinceAnchor = (liveMobileToday - liveMobileAtNsmAnchor).coerceAtLeast(0L)
            maxOf(nsmMobileAnchor, nsmMobileAnchor + deltaSinceAnchor)
        } else {
            liveMobileToday
        }
        val todayMobileFormatted = formatNetworkUsage(todayMobileBytes)
        val todayMobileMb = (todayMobileBytes.toDouble() / (1024.0 * 1024.0)).toFloat()

        val activeBytes = if (isMobile) todayMobileBytes else todayWifiBytes
        val activeFormatted = if (isMobile) todayMobileFormatted else todayWifiFormatted
        val activeMb = if (isMobile) todayMobileMb else todayWifiMb

        // 6. Daily Limit & Alerts
        val dailyLimitMb = WifiMonitorPreferences.getDailyLimitMb(context)
        val dailyLimitPercent = if (dailyLimitMb > 0f && activeBytes != null) {
            (activeMb / dailyLimitMb).coerceAtLeast(0f)
        } else {
            0f
        }
        val isNearLimit = dailyLimitMb > 0f && dailyLimitPercent >= 0.8f && dailyLimitPercent < 1.0f
        val isLimitExceeded = dailyLimitMb > 0f && dailyLimitPercent >= 1.0f

        // 7. Ping / Latency
        val isPingEnabled = WifiMonitorPreferences.isPingEnabled(context)
        val pingMs = if (isPingEnabled && isConnected) {
            if (nowElapsed - lastPingSampleTime > 3000L || cachedPingMs < 0) {
                val measured = measurePing()
                cachedPingMs = measured
                lastPingSampleTime = nowElapsed
                measured
            } else {
                cachedPingMs
            }
        } else {
            -1
        }

        val pingQuality = when {
            pingMs < 0 -> PingQuality.OFFLINE
            pingMs <= 45 -> PingQuality.ULTRA_LOW
            pingMs <= 95 -> PingQuality.GOOD
            else -> PingQuality.HIGH
        }

        // 8. Responsive Refresh Rate Calculation
        val isAdaptive = WifiMonitorPreferences.isAdaptiveRefreshEnabled(context)
        val totalSpeed = downloadBps + uploadBps
        val isHighTraffic = totalSpeed > 30 * 1024 // > 30 KB/s

        val adaptiveIntervalMs = if (!isAdaptive) {
            1000L
        } else when {
            totalSpeed > 60 * 1024 -> 750L
            totalSpeed > 10 * 1024 -> 1000L
            else -> 1200L
        }

        WifiTelemetryMetrics(
            isConnected = isConnected,
            isWifi = isWifi,
            isMobile = isMobile,
            headerLabel = headerLabel,
            networkTitle = networkTitle,
            linkAndBand = linkAndBand,
            ssid = wifiSsid,
            frequencyBand = frequencyBand,
            linkSpeedMbps = linkSpeed,
            carrierName = carrierName,
            networkGeneration = networkGeneration,
            signalLevel = signalLevel,
            downloadSpeedBps = downloadBps,
            uploadSpeedBps = uploadBps,
            downloadValueStr = dlVal,
            downloadUnitStr = dlUnit,
            uploadValueStr = ulVal,
            uploadUnitStr = ulUnit,
            speedUnitIsBits = useBits,
            todayWifiBytes = todayWifiBytes,
            todayWifiFormatted = todayWifiFormatted,
            todayWifiMb = todayWifiMb,
            todayMobileBytes = todayMobileBytes,
            todayMobileFormatted = todayMobileFormatted,
            todayMobileMb = todayMobileMb,
            todayBytes = activeBytes ?: 0L,
            todayUsageFormatted = activeFormatted,
            todayUsageMb = activeMb,
            hasUsagePermission = hasUsagePerm,
            pingMs = pingMs,
            pingQuality = pingQuality,
            dailyLimitMb = dailyLimitMb,
            dailyLimitPercent = dailyLimitPercent,
            isNearLimit = isNearLimit,
            isLimitExceeded = isLimitExceeded,
            isHighTraffic = isHighTraffic,
            adaptiveIntervalMs = adaptiveIntervalMs
        )
    }

    fun getCarrierName(context: Context): String {
        return try {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val carrier = tm?.networkOperatorName?.takeIf { it.isNotBlank() }
                ?: tm?.simOperatorName?.takeIf { it.isNotBlank() }
            carrier ?: context.getString(R.string.wifi_app_usage_filter_mobile)
        } catch (_: Throwable) {
            context.getString(R.string.wifi_app_usage_filter_mobile)
        }
    }

    fun getMobileNetworkGeneration(context: Context): String {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return "4G"
        return try {
            val networkType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    tm.dataNetworkType
                } catch (_: SecurityException) {
                    @Suppress("DEPRECATION")
                    tm.networkType
                }
            } else {
                @Suppress("DEPRECATION")
                tm.networkType
            }
            when (networkType) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G"
                TelephonyManager.NETWORK_TYPE_LTE -> "4G"
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_HSDPA,
                TelephonyManager.NETWORK_TYPE_HSUPA,
                TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
                TelephonyManager.NETWORK_TYPE_EDGE,
                TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
                else -> "4G"
            }
        } catch (_: Throwable) {
            "4G"
        }
    }

    private fun getWifiSsid(context: Context, frequencyBand: String): String {
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val info = wm?.connectionInfo
            val raw = info?.ssid?.replace("\"", "") ?: ""
            if (raw.isNotBlank() && raw != "<unknown ssid>" && raw != "0x") {
                raw
            } else if (frequencyBand.isNotBlank()) {
                context.getString(R.string.wifi_band_fmt, frequencyBand)
            } else {
                context.getString(R.string.wifi_connected_generic)
            }
        } catch (_: Throwable) {
            if (frequencyBand.isNotBlank()) context.getString(R.string.wifi_band_fmt, frequencyBand)
            else context.getString(R.string.wifi_connected_generic)
        }
    }

    private fun measurePing(): Int {
        try {
            val start = System.currentTimeMillis()
            val url = URL("https://www.google.com/generate_204")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 1200
            conn.readTimeout = 1200
            conn.requestMethod = "HEAD"
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            conn.connect()
            val responseCode = conn.responseCode
            val latency = (System.currentTimeMillis() - start).toInt()
            conn.disconnect()
            if (responseCode in 200..399 && latency in 1..2500) {
                return latency
            }
        } catch (_: Throwable) {}

        val targets = listOf(
            Pair("1.1.1.1", 443),
            Pair("8.8.8.8", 53),
            Pair("1.0.0.1", 80)
        )
        for ((host, port) in targets) {
            try {
                val start = System.currentTimeMillis()
                val socket = Socket()
                socket.connect(InetSocketAddress(host, port), 900)
                val latency = (System.currentTimeMillis() - start).toInt()
                socket.close()
                if (latency in 1..2500) return latency
            } catch (_: Throwable) {}
        }

        return -1
    }

    fun formatSpeedComponents(bytesPerSec: Long, useBits: Boolean = false): Pair<String, String> {
        if (useBits) {
            val bits = (bytesPerSec.coerceAtLeast(0L) * 8).toDouble()
            return when {
                bits >= 1_000_000_000.0 -> {
                    Pair(String.format(Locale.US, "%.2f", bits / 1_000_000_000.0), "Gbps")
                }
                bits >= 1_000_000.0 -> {
                    Pair(String.format(Locale.US, "%.2f", bits / 1_000_000.0), "Mbps")
                }
                bits >= 1_000.0 -> {
                    Pair(String.format(Locale.US, "%.1f", bits / 1_000.0), "Kbps")
                }
                else -> {
                    Pair(String.format(Locale.US, "%.0f", bits), "bps")
                }
            }
        } else {
            val b = bytesPerSec.coerceAtLeast(0L).toDouble()
            return when {
                b >= 1024.0 * 1024.0 * 1024.0 -> {
                    val gb = b / (1024.0 * 1024.0 * 1024.0)
                    Pair(String.format(Locale.US, "%.2f", gb), "GB/s")
                }
                b >= 1024.0 * 1024.0 -> {
                    val mb = b / (1024.0 * 1024.0)
                    Pair(String.format(Locale.US, "%.2f", mb), "MB/s")
                }
                b >= 1024.0 -> {
                    val kb = b / 1024.0
                    Pair(String.format(Locale.US, if (kb < 10) "%.1f" else "%.0f", kb), "KB/s")
                }
                else -> {
                    Pair(String.format(Locale.US, "%.0f", b), "B/s")
                }
            }
        }
    }

    /**
     * Queries the billing cycle total usage separately.
     * Note: This does NOT modify the value labeled "Daily Usage".
     */
    suspend fun queryBillingCycleUsage(context: Context, networkType: Int): Pair<Long, Long>? = withContext(Dispatchers.IO) {
        val cycleStart = WifiMonitorPreferences.getBillingCycleStartEpoch(context)
        val now = System.currentTimeMillis()
        val stats = queryDeviceStatsDetailed(context, networkType, cycleStart, now)
        if (stats != null) {
            Pair(stats.rxBytes, stats.txBytes)
        } else {
            val zone = ZoneId.systemDefault()
            val startDate = java.time.Instant.ofEpochMilli(cycleStart).atZone(zone).toLocalDate()
            val todayDate = LocalDate.now(zone)
            var totalTracked = 0L
            var cursor = startDate
            val dao = OrbitDatabase.getDatabase(context.applicationContext).wifiSsidUsageDao()
            while (!cursor.isAfter(todayDate)) {
                val dayBytes = if (networkType == ConnectivityManager.TYPE_MOBILE) {
                    if (cursor == todayDate) {
                        WifiMonitorPreferences.updateMobileTrafficDelta(context)
                    } else {
                        WifiMonitorPreferences.getHistoricalMobileDayBytes(
                            context, cursor.year, cursor.monthValue - 1, cursor.dayOfMonth
                        )
                    }
                } else {
                    val roomBytes = try {
                        dao.getUsageForDate(cursor.toString()).sumOf { it.bytesUsed }
                    } catch (_: Throwable) { 0L }
                    val prefBytes = if (cursor == todayDate) {
                        WifiMonitorPreferences.updateTrafficDelta(context)
                    } else {
                        WifiMonitorPreferences.getHistoricalDayBytes(
                            context, cursor.year, cursor.monthValue - 1, cursor.dayOfMonth
                        )
                    }
                    maxOf(roomBytes, prefBytes)
                }
                totalTracked += dayBytes
                cursor = cursor.plusDays(1)
            }
            Pair(totalTracked, 0L)
        }
    }

    suspend fun getMonthDailyUsage(
        context: Context,
        networkType: Int,
        year: Int,
        month: Int
    ): MonthWifiSummary = withContext(Dispatchers.IO) {
        val hasUsagePermission = hasUsageStatsPermission(context)
        if (hasUsagePermission) {
            reconcileCorruptedWifiHistoryIfNeeded(context)
        }

        val dailyLimitMb = WifiMonitorPreferences.getDailyLimitMb(context)
        val dailyLimitBytes = (dailyLimitMb * 1024L * 1024L).toLong()

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val nowMillis = System.currentTimeMillis()
        val dao = OrbitDatabase.getDatabase(context.applicationContext).wifiSsidUsageDao()

        val monthCal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDaysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val monthLabel = monthFormat.format(monthCal.time)

        val dayFormat = SimpleDateFormat("MMM d", Locale.getDefault())
        val dayOfWeekFormat = SimpleDateFormat("EEE", Locale.getDefault())

        val firstDayOfMonth = LocalDate.of(year, month + 1, 1)
        val lastDayOfMonth = LocalDate.of(year, month + 1, maxDaysInMonth)
        val monthOsStats = if (hasUsagePermission && !firstDayOfMonth.isAfter(today)) {
            val monthStart = firstDayOfMonth.atStartOfDay(zone).toInstant().toEpochMilli()
            val monthEnd = if (lastDayOfMonth.isBefore(today)) {
                lastDayOfMonth.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
            } else {
                nowMillis
            }
            queryDeviceStatsDetailed(context, networkType, monthStart, monthEnd)
        } else {
            null
        }

        val rawRxPerDay = LongArray(maxDaysInMonth)
        val rawTxPerDay = LongArray(maxDaysInMonth)
        val isTodayPerDay = BooleanArray(maxDaysInMonth)
        val isFuturePerDay = BooleanArray(maxDaysInMonth)

        for (day in 1..maxDaysInMonth) {
            val idx = day - 1
            val dayDate = LocalDate.of(year, month + 1, day)
            val startTime = dayDate.atStartOfDay(zone).toInstant().toEpochMilli()
            val isToday = (dayDate == today)
            val isFuture = dayDate.isAfter(today)
            isTodayPerDay[idx] = isToday
            isFuturePerDay[idx] = isFuture

            if (!isFuture) {
                val endTime = if (isToday) {
                    nowMillis
                } else {
                    dayDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
                }

                if (hasUsagePermission) {
                    val stats = queryDeviceStatsDetailed(context, networkType, startTime, endTime)
                    val osRx = stats?.rxBytes ?: 0L
                    val osTx = stats?.txBytes ?: 0L
                    rawRxPerDay[idx] = osRx
                    rawTxPerDay[idx] = osTx

                    // Silently heal any corrupted local history for past days that exceeds OS reality
                    if (!isToday && networkType == ConnectivityManager.TYPE_WIFI) {
                        val osTotal = osRx + osTx
                        val prefDay = WifiMonitorPreferences.getHistoricalDayBytes(context, year, month, day)
                        if (prefDay > osTotal) {
                            WifiMonitorPreferences.setHistoricalDayBytesExact(context, dayDate.toString(), osTotal)
                        }
                        try {
                            dao.clampDateUsageToOsTotal(dayDate.toString(), osTotal)
                        } catch (_: Throwable) {
                        }
                    }
                } else {
                    val trackedBytes = if (networkType == ConnectivityManager.TYPE_MOBILE) {
                        if (isToday) {
                            WifiMonitorPreferences.updateMobileTrafficDelta(context)
                        } else {
                            WifiMonitorPreferences.getHistoricalMobileDayBytes(context, year, month, day)
                        }
                    } else {
                        val roomDay = try {
                            dao.getUsageForDate(dayDate.toString()).sumOf { it.bytesUsed }
                        } catch (_: Throwable) {
                            0L
                        }
                        val prefDay = if (isToday) {
                            WifiMonitorPreferences.updateTrafficDelta(context)
                        } else {
                            WifiMonitorPreferences.getHistoricalDayBytes(context, year, month, day)
                        }
                        maxOf(roomDay, prefDay)
                    }
                    rawRxPerDay[idx] = trackedBytes
                    rawTxPerDay[idx] = 0L
                }
            }
        }

        // Normalize boundary-bucket overlap across midnight so daily sum matches authoritative month OS query
        if (hasUsagePermission && monthOsStats != null) {
            val rawRxSum = rawRxPerDay.sum()
            if (rawRxSum > monthOsStats.rxBytes && rawRxSum > 0L) {
                val ratio = monthOsStats.rxBytes.toDouble() / rawRxSum.toDouble()
                var assigned = 0L
                var lastNonZeroIdx = -1
                for (i in 0 until maxDaysInMonth) {
                    if (rawRxPerDay[i] > 0L) lastNonZeroIdx = i
                }
                for (i in 0 until maxDaysInMonth) {
                    if (rawRxPerDay[i] > 0L) {
                        if (i == lastNonZeroIdx) {
                            rawRxPerDay[i] = (monthOsStats.rxBytes - assigned).coerceAtLeast(0L)
                        } else {
                            val scaled = (rawRxPerDay[i] * ratio).toLong().coerceAtLeast(0L)
                            rawRxPerDay[i] = scaled
                            assigned += scaled
                        }
                    }
                }
            }

            val rawTxSum = rawTxPerDay.sum()
            if (rawTxSum > monthOsStats.txBytes && rawTxSum > 0L) {
                val ratio = monthOsStats.txBytes.toDouble() / rawTxSum.toDouble()
                var assigned = 0L
                var lastNonZeroIdx = -1
                for (i in 0 until maxDaysInMonth) {
                    if (rawTxPerDay[i] > 0L) lastNonZeroIdx = i
                }
                for (i in 0 until maxDaysInMonth) {
                    if (rawTxPerDay[i] > 0L) {
                        if (i == lastNonZeroIdx) {
                            rawTxPerDay[i] = (monthOsStats.txBytes - assigned).coerceAtLeast(0L)
                        } else {
                            val scaled = (rawTxPerDay[i] * ratio).toLong().coerceAtLeast(0L)
                            rawTxPerDay[i] = scaled
                            assigned += scaled
                        }
                    }
                }
            }
        }

        val monthWifiRowsByDate = if (networkType == ConnectivityManager.TYPE_WIFI) {
            try {
                dao.getUsageForDateRange(
                    startDate = firstDayOfMonth.toString(),
                    endDate = lastDayOfMonth.toString()
                ).groupBy { it.date }
            } catch (_: Throwable) {
                emptyMap()
            }
        } else {
            emptyMap()
        }

        val unassignedNetworkLabel = context.getString(R.string.monthly_network_unassigned)
        val monthlyNetworkAccum = LinkedHashMap<Pair<String, Boolean>, Long>()

        val dayList = ArrayList<DayWifiUsage>(maxDaysInMonth)
        var monthRx = 0L
        var monthTx = 0L

        for (day in 1..maxDaysInMonth) {
            val idx = day - 1
            val dayDate = LocalDate.of(year, month + 1, day)
            val dayRx = rawRxPerDay[idx]
            val dayTx = rawTxPerDay[idx]
            val isToday = isTodayPerDay[idx]
            val isFuture = isFuturePerDay[idx]

            val totalDay = dayRx + dayTx
            monthRx += dayRx
            monthTx += dayTx

            val dayNetworks: List<NetworkSliceUsage> = if (!isFuture && networkType == ConnectivityManager.TYPE_WIFI) {
                val rawRows = monthWifiRowsByDate[dayDate.toString()]
                    .orEmpty()
                    .filter { it.bytesUsed > 0L }

                val rawSum = rawRows.sumOf { it.bytesUsed }
                val effectiveDayRows: List<Pair<String, Long>> = when {
                    rawRows.isEmpty() -> emptyList()
                    hasUsagePermission && totalDay == 0L -> {
                        if (!isToday || rawSum > 16L * 1024L * 1024L) {
                            try {
                                dao.clampDateUsageToOsTotal(dayDate.toString(), 0L)
                            } catch (_: Throwable) {
                            }
                        }
                        emptyList()
                    }
                    hasUsagePermission && rawSum > totalDay -> {
                        if (!isToday || rawSum > totalDay + (16L * 1024L * 1024L)) {
                            try {
                                dao.clampDateUsageToOsTotal(dayDate.toString(), totalDay)
                            } catch (_: Throwable) {
                            }
                        }
                        val ratio = totalDay.toDouble() / rawSum.toDouble()
                        var assigned = 0L
                        rawRows.mapIndexed { index, row ->
                            val scaled = if (index == rawRows.lastIndex) {
                                (totalDay - assigned).coerceAtLeast(0L)
                            } else {
                                (row.bytesUsed * ratio).toLong().coerceAtLeast(0L).also { assigned += it }
                            }
                            row.ssid to scaled
                        }.filter { it.second > 0L }
                    }
                    else -> rawRows.map { it.ssid to it.bytesUsed }
                }

                val mergedPerDay = LinkedHashMap<Pair<String, Boolean>, Long>()
                for ((rawSsid, bytes) in effectiveDayRows) {
                    val isUnassigned = (rawSsid == WifiSsidTrackerEngine.UNASSIGNED_WIFI_LABEL)
                    val displayName = if (isUnassigned) unassignedNetworkLabel else rawSsid
                    val key = displayName to isUnassigned
                    mergedPerDay[key] = (mergedPerDay[key] ?: 0L) + bytes
                    monthlyNetworkAccum[key] = (monthlyNetworkAccum[key] ?: 0L) + bytes
                }

                val denom = totalDay.coerceAtLeast(mergedPerDay.values.sum()).coerceAtLeast(1L)
                mergedPerDay.entries
                    .sortedByDescending { it.value }
                    .map { (key, bytes) ->
                        NetworkSliceUsage(
                            name = key.first,
                            bytesUsed = bytes,
                            formattedUsage = formatNetworkUsage(bytes),
                            sharePercent = (bytes.toFloat() / denom.toFloat()).coerceIn(0f, 1f),
                            isUnassigned = key.second
                        )
                    }
            } else {
                emptyList()
            }

            val isExceeded = dailyLimitBytes > 0 && totalDay > dailyLimitBytes
            val limitPercent = if (dailyLimitBytes > 0) (totalDay.toFloat() / dailyLimitBytes.toFloat()).coerceAtLeast(0f) else 0f

            val calForLabels = Calendar.getInstance().apply {
                clear()
                set(year, month, day)
            }

            val showDash = !hasUsagePermission && !isFuture && totalDay == 0L && !isToday
            dayList.add(
                DayWifiUsage(
                    dayOfMonth = day,
                    dayOfWeek = dayOfWeekFormat.format(calForLabels.time),
                    dateLabel = dayFormat.format(calForLabels.time),
                    rxBytes = dayRx,
                    txBytes = dayTx,
                    totalBytes = totalDay,
                    totalFormatted = if (showDash) "—" else formatNetworkUsage(totalDay),
                    rxFormatted = if (showDash) "—" else formatNetworkUsage(dayRx),
                    txFormatted = if (showDash) "—" else formatNetworkUsage(dayTx),
                    isToday = isToday,
                    isFuture = isFuture,
                    isExceededLimit = isExceeded,
                    limitPercent = limitPercent,
                    networks = dayNetworks
                )
            )
        }

        val totalMonth = monthRx + monthTx
        val effectiveDays = if (year == today.year && month == (today.monthValue - 1)) today.dayOfMonth.coerceAtLeast(1) else maxDaysInMonth
        val dailyAvg = if (effectiveDays > 0) totalMonth / effectiveDays else 0L
        val peakDay = dayList.filter { !it.isFuture }.maxByOrNull { it.totalBytes }?.takeIf { it.totalBytes > 0 }
        val hideMonthSummary = !hasUsagePermission && totalMonth == 0L

        val monthNetworks: List<NetworkSliceUsage> = if (networkType == ConnectivityManager.TYPE_MOBILE) {
            if (totalMonth > 0L) {
                listOf(
                    NetworkSliceUsage(
                        name = getCarrierName(context),
                        bytesUsed = totalMonth,
                        formattedUsage = formatNetworkUsage(totalMonth),
                        sharePercent = 1f,
                        isMobileCarrier = true
                    )
                )
            } else {
                emptyList()
            }
        } else {
            val sortedNamed = monthlyNetworkAccum.entries.sortedByDescending { it.value }
            if (sortedNamed.isEmpty()) {
                emptyList()
            } else {
                val trackedMonthSum = sortedNamed.sumOf { it.value }
                val denom = totalMonth.coerceAtLeast(trackedMonthSum).coerceAtLeast(1L)
                val list = sortedNamed.map { (key, bytes) ->
                    NetworkSliceUsage(
                        name = key.first,
                        bytesUsed = bytes,
                        formattedUsage = formatNetworkUsage(bytes),
                        sharePercent = (bytes.toFloat() / denom.toFloat()).coerceIn(0f, 1f),
                        isUnassigned = key.second
                    )
                }.toMutableList()
                val residual = if (hasUsagePermission) (totalMonth - trackedMonthSum).coerceAtLeast(0L) else 0L
                if (residual >= 1024L * 1024L && totalMonth > 0L) {
                    list.add(
                        NetworkSliceUsage(
                            name = context.getString(R.string.monthly_network_other_earlier),
                            bytesUsed = residual,
                            formattedUsage = formatNetworkUsage(residual),
                            sharePercent = (residual.toFloat() / totalMonth.toFloat()).coerceIn(0f, 1f),
                            isResidual = true
                        )
                    )
                }
                list
            }
        }

        MonthWifiSummary(
            year = year,
            month = month,
            monthLabel = monthLabel,
            totalBytes = totalMonth,
            totalFormatted = if (hideMonthSummary) "—" else formatNetworkUsage(totalMonth),
            rxBytes = monthRx,
            rxFormatted = if (hideMonthSummary) "—" else formatNetworkUsage(monthRx),
            txBytes = monthTx,
            txFormatted = if (hideMonthSummary) "—" else formatNetworkUsage(monthTx),
            dailyAverageBytes = dailyAvg,
            dailyAverageFormatted = if (hideMonthSummary) "—" else formatNetworkUsage(dailyAvg),
            peakDay = peakDay,
            days = dayList,
            hasUsagePermission = hasUsagePermission,
            dailyLimitMb = dailyLimitMb,
            monthNetworks = monthNetworks
        )
    }

    suspend fun getMonthDailyWifiUsage(context: Context, year: Int, month: Int): MonthWifiSummary {
        return getMonthDailyUsage(context, ConnectivityManager.TYPE_WIFI, year, month)
    }
}
