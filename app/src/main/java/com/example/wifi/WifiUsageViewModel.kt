package com.example.wifi

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.WifiMonitorManager
import com.example.data.ManualWifiNetwork
import com.example.data.OrbitDatabase
import com.example.data.OrbitRepository
import com.example.data.WifiSsidDailyUsage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class WifiSsidRowUi(
    val ssid: String,
    val bytesUsed: Long,
    val formattedUsage: String,
    val activeTimeRange: String,
    val isCurrentlyActive: Boolean,
    val isManualProfile: Boolean,
    val hasRouterFingerprint: Boolean,
    val shareFraction: Float
)

data class WifiUsageTabUiState(
    val todayDate: String = LocalDate.now().toString(),
    val networks: List<WifiSsidRowUi> = emptyList(),
    val unassignedBytes: Long = 0L,
    val unassignedFormatted: String = "0.0 MB",
    val isPendingUnassignedSwitch: Boolean = false,
    val earlierTodayBytes: Long = 0L,
    val earlierTodayFormatted: String = "0.0 MB",
    val earlierTodayShareFraction: Float = 0f,
    val totalTodayBytes: Long = 0L,
    val totalTodayFormatted: String = "0.0 MB",
    val activeNetworkName: String? = null,
    val currentSessionNetwork: String = "",
    val currentSessionBytes: Long = 0L,
    val currentSessionFormatted: String = "0.0 MB",
    val currentSessionStartTime: String = "",
    val hasUsageAccessPermission: Boolean = false,
    val appUsageFilter: AppUsageTransportFilter = AppUsageTransportFilter.ALL,
    val appUsageList: List<AppNetworkUsageItem> = emptyList(),
    val isLoadingAppUsage: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class WifiUsageViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OrbitRepository(OrbitDatabase.getDatabase(application))
    private val checkpointStore = WifiSsidCheckpointStore(application)

    private val currentDateFlow = MutableStateFlow(LocalDate.now().toString())
    private val hasUsageAccessFlow = MutableStateFlow(WifiMonitorManager.hasUsageStatsPermission(application))
    private val appUsageFilterFlow = MutableStateFlow(AppUsageTransportFilter.ALL)
    private val appUsageListFlow = MutableStateFlow<List<AppNetworkUsageItem>>(emptyList())
    private val isLoadingAppUsageFlow = MutableStateFlow(false)
    private var lastAppUsageRefreshMs = 0L

    private val todayRowsFlow = currentDateFlow.flatMapLatest { date ->
        repository.observeWifiUsageForDate(date)
    }
    private val manualNetworksFlow = repository.observeManualWifiNetworks()

    val uiState: StateFlow<WifiUsageTabUiState> = combine(
        currentDateFlow,
        todayRowsFlow,
        manualNetworksFlow,
        WifiSsidTrackerEngine.activeSsidFlow,
        WifiSsidTrackerEngine.manualSessionStateFlow,
        WifiMonitorManager.todayWifiTotalFlow,
        hasUsageAccessFlow,
        appUsageFilterFlow,
        appUsageListFlow,
        isLoadingAppUsageFlow,
        WifiSsidTrackerEngine.openSessionFlow
    ) { values ->
        val date = values[0] as String
        @Suppress("UNCHECKED_CAST")
        val rows = values[1] as List<WifiSsidDailyUsage>
        @Suppress("UNCHECKED_CAST")
        val manualProfiles = values[2] as List<ManualWifiNetwork>
        val engineActiveSsid = values[3] as String?
        val sessionState = values[4] as ManualWifiSessionState
        val osTodayTotalBytes = values[5] as Long
        val hasUsagePerm = values[6] as Boolean
        val appFilter = values[7] as AppUsageTransportFilter
        @Suppress("UNCHECKED_CAST")
        val rawApps = values[8] as List<AppNetworkUsageItem>
        val apps = AppNetworkUsageRepository.applyFilter(getApplication(), rawApps, appFilter)
        val isLoadingApps = values[9] as Boolean
        val openSession = values[10] as OpenWifiSession

        val unassignedRow = rows.firstOrNull { it.ssid == WifiSsidTrackerEngine.UNASSIGNED_WIFI_LABEL }
        val pendingSessionBytes = if (openSession.isOpen && openSession.isNamePending && openSession.sessionDate == date) {
            openSession.accumulatedBytes
        } else {
            0L
        }
        val unassignedBytes = (unassignedRow?.bytesUsed ?: 0L) + pendingSessionBytes
        val regularRowsByName = rows
            .filter {
                it.ssid != WifiSsidTrackerEngine.UNASSIGNED_WIFI_LABEL &&
                    it.bytesUsed > 0L
            }
            .associateBy { it.ssid }
        val manualProfilesByName = manualProfiles.associateBy { it.name }

        val allNetworkNames = LinkedHashSet<String>().apply {
            manualProfiles.forEach { add(it.name) }
            regularRowsByName.keys.forEach { add(it) }
        }

        val activeSelectedName = when {
            openSession.isOpen && !openSession.isNamePending && openSession.resolvedName.isNotBlank() ->
                openSession.resolvedName
            !engineActiveSsid.isNullOrBlank() &&
                engineActiveSsid != WifiSsidTrackerEngine.UNASSIGNED_WIFI_LABEL -> engineActiveSsid
            else -> null
        }

        val trackedSumBytes = regularRowsByName.values.sumOf { it.bytesUsed } + unassignedBytes
        val unattributedGap = (osTodayTotalBytes - trackedSumBytes).coerceAtLeast(0L)
        val earlierBytes = if (unattributedGap >= 64L * 1024L) unattributedGap else 0L
        val totalBytes = trackedSumBytes + earlierBytes

        val maxRowBytes = maxOf(
            regularRowsByName.values.maxOfOrNull { it.bytesUsed } ?: 0L,
            earlierBytes,
            unassignedBytes
        ).coerceAtLeast(1L)

        val appCtx = getApplication<Application>()
        val nowLabel = appCtx.getString(R.string.wifi_status_now)
        val readyLabel = appCtx.getString(R.string.wifi_status_ready)
        val rawCombined = allNetworkNames.map { name ->
            val usageRow = regularRowsByName[name]
            val manualProfile = manualProfilesByName[name]
            val isActive = name == activeSelectedName
            val bytes = usageRow?.bytesUsed ?: 0L
            val firstMs = when {
                isActive && openSession.isOpen && openSession.startMs > 0L && usageRow != null && usageRow.firstActiveTimeMs > 0L ->
                    minOf(usageRow.firstActiveTimeMs, openSession.startMs)
                isActive && openSession.isOpen && openSession.startMs > 0L -> openSession.startMs
                usageRow != null -> usageRow.firstActiveTimeMs
                else -> 0L
            }
            val lastMs = usageRow?.lastActiveTimeMs ?: 0L
            val timeRange = when {
                firstMs > 0L -> formatActiveRange(
                    firstMs = firstMs,
                    lastMs = lastMs,
                    isActive = isActive,
                    nowLabel = nowLabel,
                    readyLabel = readyLabel,
                    nowRangeProvider = { startStr ->
                        appCtx.getString(R.string.wifi_time_range_to_now_fmt, startStr)
                    }
                )
                isActive -> nowLabel
                else -> readyLabel
            }
            WifiSsidRowUi(
                ssid = name,
                bytesUsed = bytes,
                formattedUsage = formatBytesMbGb(bytes),
                activeTimeRange = timeRange,
                isCurrentlyActive = isActive,
                isManualProfile = manualProfile != null,
                hasRouterFingerprint = !manualProfile?.routerSignature.isNullOrBlank(),
                shareFraction = if (bytes > 0L) {
                    (bytes.toFloat() / maxRowBytes.toFloat()).coerceIn(0.03f, 1f)
                } else {
                    0f
                }
            )
        }.sortedWith(
            compareByDescending<WifiSsidRowUi> { it.isCurrentlyActive }
                .thenByDescending { it.bytesUsed }
                .thenBy { it.ssid.lowercase(Locale.getDefault()) }
        )

        val sessionStartTime = if (sessionState.currentSessionStartMs > 0L) {
            timeFormatter.format(Instant.ofEpochMilli(sessionState.currentSessionStartMs).atZone(ZoneId.systemDefault()))
        } else {
            ""
        }

        WifiUsageTabUiState(
            todayDate = date,
            networks = rawCombined,
            unassignedBytes = unassignedBytes,
            unassignedFormatted = formatBytesMbGb(unassignedBytes),
            isPendingUnassignedSwitch = sessionState.isPendingUnassignedSwitch || unassignedBytes >= 64L * 1024L,
            earlierTodayBytes = earlierBytes,
            earlierTodayFormatted = formatBytesMbGb(earlierBytes),
            earlierTodayShareFraction = if (earlierBytes > 0L) {
                (earlierBytes.toFloat() / maxRowBytes.toFloat()).coerceIn(0.03f, 1f)
            } else {
                0f
            },
            totalTodayBytes = totalBytes,
            totalTodayFormatted = formatBytesMbGb(totalBytes),
            activeNetworkName = activeSelectedName,
            currentSessionNetwork = sessionState.currentSessionNetwork,
            currentSessionBytes = sessionState.currentSessionBytes,
            currentSessionFormatted = formatBytesMbGb(sessionState.currentSessionBytes),
            currentSessionStartTime = sessionStartTime,
            hasUsageAccessPermission = hasUsagePerm,
            appUsageFilter = appFilter,
            appUsageList = apps,
            isLoadingAppUsage = isLoadingApps
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = WifiUsageTabUiState(
            hasUsageAccessPermission = WifiMonitorManager.hasUsageStatsPermission(application)
        )
    )

    init {
        viewModelScope.launch {
            while (isActive) {
                val nowDate = LocalDate.now().toString()
                if (currentDateFlow.value != nowDate) {
                    currentDateFlow.value = nowDate
                    WifiSsidTrackerEngine.getInstance(getApplication()).syncCurrentState(
                        getApplication(),
                        WifiBackgroundTracker.latestWifiCapabilities
                    )
                }
                delay(15_000L)
            }
        }
    }

    suspend fun sampleLive(context: Context) {
        val appCtx = context.applicationContext
        val nowDate = LocalDate.now().toString()
        if (currentDateFlow.value != nowDate) {
            currentDateFlow.value = nowDate
        }
        WifiBackgroundTracker.registerIfNeeded(appCtx)
        WifiSsidTrackerEngine.getInstance(appCtx).syncCurrentState(
            appCtx,
            WifiBackgroundTracker.latestWifiCapabilities
        )
        WifiMonitorManager.refreshTodayWifiTotalBytes(appCtx)

        val hasPerm = WifiMonitorManager.hasUsageStatsPermission(appCtx)
        hasUsageAccessFlow.value = hasPerm
        val nowMs = System.currentTimeMillis()
        if (hasPerm && (nowMs - lastAppUsageRefreshMs >= 4_000L || appUsageListFlow.value.isEmpty())) {
            refreshAppUsageInternal(appCtx, appUsageFilterFlow.value)
        }
    }

    fun refreshAll(context: Context) {
        val appCtx = context.applicationContext
        currentDateFlow.value = LocalDate.now().toString()
        val hasPerm = WifiMonitorManager.hasUsageStatsPermission(appCtx)
        hasUsageAccessFlow.value = hasPerm
        WifiBackgroundTracker.registerIfNeeded(appCtx)

        viewModelScope.launch {
            WifiSsidTrackerEngine.getInstance(appCtx).syncCurrentState(
                context = appCtx,
                capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities,
                forceNsmQuery = true
            )
            WifiMonitorManager.refreshTodayWifiTotalBytes(appCtx)
            if (hasPerm) {
                refreshAppUsageInternal(appCtx, appUsageFilterFlow.value)
            } else {
                appUsageListFlow.value = emptyList()
            }
        }
    }

    fun addManualNetwork(context: Context, name: String, activateImmediately: Boolean = false) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            val engine = WifiSsidTrackerEngine.getInstance(appCtx)
            val added = engine.addManualNetwork(name)
            if (added && activateImmediately) {
                engine.activateManualNetwork(appCtx, name.trim(), moveCurrentSession = false)
            }
            WifiMonitorManager.refreshTodayWifiTotalBytes(appCtx)
        }
    }

    fun removeManualNetwork(context: Context, name: String) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            WifiSsidTrackerEngine.getInstance(appCtx).removeManualNetwork(appCtx, name)
            WifiMonitorManager.refreshTodayWifiTotalBytes(appCtx)
        }
    }

    fun activateNetwork(context: Context, name: String, moveCurrentSession: Boolean) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            WifiSsidTrackerEngine.getInstance(appCtx).activateManualNetwork(
                context = appCtx,
                networkName = name,
                moveCurrentSession = moveCurrentSession
            )
            WifiMonitorManager.refreshTodayWifiTotalBytes(appCtx)
        }
    }

    fun pauseTracking(context: Context) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            WifiSsidTrackerEngine.getInstance(appCtx).pauseManualTracking(appCtx)
            WifiMonitorManager.refreshTodayWifiTotalBytes(appCtx)
        }
    }

    fun assignUnassignedTo(context: Context, name: String) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            WifiSsidTrackerEngine.getInstance(appCtx).assignUnassignedTo(appCtx, name)
            WifiMonitorManager.refreshTodayWifiTotalBytes(appCtx)
        }
    }

    fun moveUsageBetweenNetworks(
        context: Context,
        fromName: String,
        toName: String,
        bytesToMove: Long,
        activateAfterMove: Boolean
    ) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            WifiSsidTrackerEngine.getInstance(appCtx).moveUsageBetweenNetworks(
                context = appCtx,
                fromNetworkName = fromName,
                toNetworkName = toName,
                bytesToMove = bytesToMove,
                activateTargetAfterMove = activateAfterMove
            )
            WifiMonitorManager.refreshTodayWifiTotalBytes(appCtx)
        }
    }

    fun assignEarlierTodayTo(
        context: Context,
        toName: String,
        bytesToAssign: Long,
        activateAfterAssign: Boolean
    ) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            WifiSsidTrackerEngine.getInstance(appCtx).assignEarlierTodayTo(
                context = appCtx,
                toNetworkName = toName,
                bytesToAssign = bytesToAssign,
                activateTargetAfterAssign = activateAfterAssign
            )
            WifiMonitorManager.refreshTodayWifiTotalBytes(appCtx)
        }
    }

    fun setAppUsageFilter(context: Context, filter: AppUsageTransportFilter) {
        appUsageFilterFlow.value = filter
        val appCtx = context.applicationContext
        if (appUsageListFlow.value.isEmpty()) {
            viewModelScope.launch {
                refreshAppUsageInternal(appCtx, AppUsageTransportFilter.ALL)
            }
        }
    }

    private suspend fun refreshAppUsageInternal(context: Context, @Suppress("UNUSED_PARAMETER") filter: AppUsageTransportFilter) {
        if (!WifiMonitorManager.hasUsageStatsPermission(context)) {
            appUsageListFlow.value = emptyList()
            isLoadingAppUsageFlow.value = false
            return
        }
        isLoadingAppUsageFlow.value = true
        try {
            appUsageListFlow.value = AppNetworkUsageRepository.loadTodayAppUsage(
                context = context,
                filter = AppUsageTransportFilter.ALL
            )
            lastAppUsageRefreshMs = System.currentTimeMillis()
        } finally {
            isLoadingAppUsageFlow.value = false
        }
    }

    companion object {
        private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

        /**
         * Formats bytes strictly as MB and GB (1024-based units).
         */
        fun formatBytesMbGb(bytes: Long): String {
            val safeBytes = bytes.coerceAtLeast(0L)
            val oneMb = 1024.0 * 1024.0
            val oneGb = 1024.0 * 1024.0 * 1024.0
            return if (safeBytes >= oneGb) {
                val gb = safeBytes / oneGb
                String.format(Locale.US, "%.2f GB", gb)
            } else {
                val mb = safeBytes / oneMb
                when {
                    mb == 0.0 -> "0.0 MB"
                    mb < 10.0 -> String.format(Locale.US, "%.2f MB", mb)
                    else -> String.format(Locale.US, "%.1f MB", mb)
                }
            }
        }

        fun formatActiveRange(
            firstMs: Long,
            lastMs: Long,
            isActive: Boolean,
            nowLabel: String = "Now",
            readyLabel: String = "Ready",
            nowRangeProvider: ((String) -> String)? = null
        ): String {
            if (firstMs <= 0L) return if (isActive) nowLabel else readyLabel
            val zone = ZoneId.systemDefault()
            val startStr = timeFormatter.format(Instant.ofEpochMilli(firstMs).atZone(zone))
            return if (isActive) {
                nowRangeProvider?.invoke(startStr) ?: "$startStr - $nowLabel"
            } else {
                val effectiveEndMs = if (lastMs >= firstMs) lastMs else firstMs
                val endStr = timeFormatter.format(Instant.ofEpochMilli(effectiveEndMs).atZone(zone))
                "$startStr - $endStr"
            }
        }
    }
}
