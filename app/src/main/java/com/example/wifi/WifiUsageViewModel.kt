package com.example.wifi

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WifiMonitorManager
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
    val shareFraction: Float
)

data class WifiUsageTabUiState(
    val todayDate: String = LocalDate.now().toString(),
    val networks: List<WifiSsidRowUi> = emptyList(),
    val earlierTodayBytes: Long = 0L,
    val earlierTodayFormatted: String = "0.0 MB",
    val earlierTodayShareFraction: Float = 0f,
    val totalTodayBytes: Long = 0L,
    val totalTodayFormatted: String = "0.0 MB",
    val activeSsid: String? = null,
    val hasSsidPermission: Boolean = false,
    val accessStatus: WifiSsidAccessStatus = WifiSsidAccessStatus.GRANTED,
    val isTrackerServiceRunning: Boolean = false,
    val isTrackerEnabled: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
class WifiUsageViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = OrbitRepository(OrbitDatabase.getDatabase(application))
    private val checkpointStore = WifiSsidCheckpointStore(application)

    private val currentDateFlow = MutableStateFlow(LocalDate.now().toString())
    private val hasSsidPermissionFlow = MutableStateFlow(WifiSsidResolver.hasSsidPermission(application))
    private val trackerEnabledFlow = MutableStateFlow(checkpointStore.isTrackerEnabled())

    private val todayRowsFlow = currentDateFlow.flatMapLatest { date ->
        repository.observeWifiUsageForDate(date)
    }

    val uiState: StateFlow<WifiUsageTabUiState> = combine(
        currentDateFlow,
        todayRowsFlow,
        WifiSsidTrackerEngine.activeSsidFlow,
        WifiSsidTrackerEngine.accessStatusFlow,
        hasSsidPermissionFlow,
        WifiUsageTrackerService.isServiceRunning,
        trackerEnabledFlow,
        WifiMonitorManager.todayWifiTotalFlow
    ) { values ->
        val date = values[0] as String
        @Suppress("UNCHECKED_CAST")
        val rows = values[1] as List<WifiSsidDailyUsage>
        val activeSsid = values[2] as String?
        val engineAccessStatus = values[3] as WifiSsidAccessStatus
        val hasPerm = values[4] as Boolean
        val isServiceRunning = values[5] as Boolean
        val isTrackerEnabled = values[6] as Boolean
        val osTodayTotalBytes = values[7] as Long

        val sortedRows = rows.sortedByDescending { it.bytesUsed }
        val trackedSumBytes = sortedRows.sumOf { it.bytesUsed }
        val unattributedGap = (osTodayTotalBytes - trackedSumBytes).coerceAtLeast(0L)
        val earlierBytes = if (unattributedGap >= 64L * 1024L) unattributedGap else 0L
        val totalBytes = trackedSumBytes + earlierBytes
        val maxRowBytes = maxOf(
            sortedRows.maxOfOrNull { it.bytesUsed } ?: 0L,
            earlierBytes
        ).coerceAtLeast(1L)

        val effectiveStatus = if (!hasPerm) {
            WifiSsidAccessStatus.PERMISSION_DENIED
        } else {
            engineAccessStatus
        }

        val uiRows = sortedRows.map { row ->
            val isActive = !activeSsid.isNullOrBlank() && row.ssid == activeSsid
            WifiSsidRowUi(
                ssid = row.ssid,
                bytesUsed = row.bytesUsed,
                formattedUsage = formatBytesMbGb(row.bytesUsed),
                activeTimeRange = formatActiveRange(
                    firstMs = row.firstActiveTimeMs,
                    lastMs = row.lastActiveTimeMs,
                    isActive = isActive
                ),
                isCurrentlyActive = isActive,
                shareFraction = if (totalBytes > 0L) {
                    (row.bytesUsed.toFloat() / maxRowBytes.toFloat()).coerceIn(0.03f, 1f)
                } else {
                    0f
                }
            )
        }

        WifiUsageTabUiState(
            todayDate = date,
            networks = uiRows,
            earlierTodayBytes = earlierBytes,
            earlierTodayFormatted = formatBytesMbGb(earlierBytes),
            earlierTodayShareFraction = if (earlierBytes > 0L) {
                (earlierBytes.toFloat() / maxRowBytes.toFloat()).coerceIn(0.03f, 1f)
            } else {
                0f
            },
            totalTodayBytes = totalBytes,
            totalTodayFormatted = formatBytesMbGb(totalBytes),
            activeSsid = activeSsid,
            hasSsidPermission = hasPerm,
            accessStatus = effectiveStatus,
            isTrackerServiceRunning = isServiceRunning,
            isTrackerEnabled = isTrackerEnabled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = WifiUsageTabUiState(
            hasSsidPermission = WifiSsidResolver.hasSsidPermission(application),
            isTrackerEnabled = checkpointStore.isTrackerEnabled(),
            isTrackerServiceRunning = WifiUsageTrackerService.isServiceRunning.value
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
                        WifiUsageTrackerService.latestWifiCapabilities
                    )
                }
                delay(15_000L)
            }
        }
    }

    suspend fun sampleLive(context: Context) {
        hasSsidPermissionFlow.value = WifiSsidResolver.hasSsidPermission(context)
        val nowDate = LocalDate.now().toString()
        if (currentDateFlow.value != nowDate) {
            currentDateFlow.value = nowDate
        }
        WifiSsidTrackerEngine.getInstance(context.applicationContext).syncCurrentState(
            context.applicationContext,
            WifiUsageTrackerService.latestWifiCapabilities
        )
        WifiMonitorManager.refreshTodayWifiTotalBytes(context.applicationContext)
    }

    fun refreshPermissionsAndSample(context: Context) {
        hasSsidPermissionFlow.value = WifiSsidResolver.hasSsidPermission(context)
        currentDateFlow.value = LocalDate.now().toString()
        trackerEnabledFlow.value = checkpointStore.isTrackerEnabled()

        viewModelScope.launch {
            WifiSsidTrackerEngine.getInstance(context.applicationContext).syncCurrentState(
                context = context.applicationContext,
                capabilitiesOverride = WifiUsageTrackerService.latestWifiCapabilities,
                forceNsmQuery = true
            )
            WifiMonitorManager.refreshTodayWifiTotalBytes(context.applicationContext)
        }
        if (checkpointStore.isTrackerEnabled()) {
            WifiUsageTrackerService.syncServiceState(context)
        }
    }

    fun setTrackerEnabled(context: Context, enabled: Boolean) {
        trackerEnabledFlow.value = enabled
        if (enabled) {
            WifiUsageTrackerService.start(context)
            refreshPermissionsAndSample(context)
        } else {
            WifiUsageTrackerService.stop(context)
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

        fun formatActiveRange(firstMs: Long, lastMs: Long, isActive: Boolean): String {
            if (firstMs <= 0L) return if (isActive) "Now" else "—"
            val zone = ZoneId.systemDefault()
            val startStr = timeFormatter.format(Instant.ofEpochMilli(firstMs).atZone(zone))
            return if (isActive) {
                "$startStr - Now"
            } else if (lastMs > 0L) {
                val endStr = timeFormatter.format(Instant.ofEpochMilli(lastMs).atZone(zone))
                "$startStr - $endStr"
            } else {
                startStr
            }
        }
    }
}
