package com.example.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import com.example.WifiMonitorManager
import com.example.WifiMonitorPreferences
import com.example.data.OrbitDatabase
import com.example.data.WifiSsidUsageDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/**
 * Stateful, thread-safe tracking engine that attributes TrafficStats Wi-Fi byte deltas
 * (and reconciles authoritative NetworkStatsManager TYPE_WIFI deltas when Usage Access is
 * granted) to the active Wi-Fi SSID on a per-local-day basis.
 *
 * Guarantees:
 * - Never produces negative deltas (counter drops reset baseline and add 0).
 * - Resets strictly at local midnight so today's rows reflect 00:00 -> now only.
 * - Handles device reboots explicitly via both boot reset and elapsedRealtime/counter checks.
 * - Never leaks pre-tracking usage or another network's lagging NSM flush into an SSID row.
 */
class WifiSsidTrackerEngine(
    private val dao: WifiSsidUsageDao,
    private val checkpointStore: WifiSsidCheckpointStore,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val elapsedProvider: () -> Long = { SystemClock.elapsedRealtime() }
) {
    private val mutex = Mutex()

    @Volatile
    private var lastNsmQueryDate: String = ""

    @Volatile
    private var lastNsmQueryElapsedMs: Long = 0L

    @Volatile
    private var cachedNsmTodayWifiBytes: Long? = null

    suspend fun onWifiStateObserved(
        connectedWifiSsid: String?,
        counterBytes: Long?,
        accessStatus: WifiSsidAccessStatus = WifiSsidAccessStatus.GRANTED,
        nsmTodayWifiBytes: Long? = null
    ) {
        mutex.withLock {
            _accessStatusFlow.value = accessStatus
            val today = dateProvider().toString()
            val nowMs = timeProvider()
            val elapsedMs = elapsedProvider()
            val checkpoint = checkpointStore.readCheckpoint()

            // Detect reboot if SystemClock.elapsedRealtime() went backwards since last checkpoint.
            val rebootDetected = checkpoint.lastElapsedRealtimeMs > 0L &&
                elapsedMs < checkpoint.lastElapsedRealtimeMs

            val effectiveBaselineBytes = if (rebootDetected) -1L else checkpoint.baselineCounterBytes
            val isMidnightRollover = checkpoint.baselineDate.isNotEmpty() &&
                checkpoint.baselineDate != today

            if (isMidnightRollover) {
                // Midnight reset: never carry yesterday's or multi-day counter diff into today.
                // Start fresh at 0 bytes for today from the current TrafficStats / NSM counters.
                val newActiveSsid = connectedWifiSsid.orEmpty()
                if (newActiveSsid.isNotBlank()) {
                    dao.recordDelta(
                        date = today,
                        ssid = newActiveSsid,
                        deltaBytes = 0L,
                        timestampMs = nowMs
                    )
                }
                checkpointStore.writeCheckpoint(
                    WifiBaselineCheckpoint(
                        baselineDate = today,
                        baselineCounterBytes = counterBytes ?: -1L,
                        activeSsid = newActiveSsid,
                        lastElapsedRealtimeMs = elapsedMs,
                        nsmAnchorTodayBytes = nsmTodayWifiBytes ?: -1L,
                        trackedAtNsmAnchorBytes = 0L
                    )
                )
                _activeSsidFlow.value = connectedWifiSsid
                return@withLock
            }

            val prevSsid = checkpoint.activeSsid
            val newSsid = connectedWifiSsid.orEmpty()
            val ssidChanged = newSsid != prevSsid

            // 1. Attribute TrafficStats delta accumulated since the last baseline to prevSsid.
            var recordedDelta = 0L
            if (prevSsid.isNotBlank() && counterBytes != null) {
                recordedDelta = computeSafeDelta(
                    baseline = effectiveBaselineBytes,
                    current = counterBytes
                )
                if (recordedDelta > 0L) {
                    dao.recordDelta(
                        date = today,
                        ssid = prevSsid,
                        deltaBytes = recordedDelta,
                        timestampMs = nowMs
                    )
                }
            }

            // 2. Reconcile authoritative OS NetworkStatsManager TYPE_WIFI delta when available,
            // catching any traffic TrafficStats missed on-device while prevSsid was active.
            var nextNsmAnchor = checkpoint.nsmAnchorTodayBytes
            var nextTrackedAtAnchor = checkpoint.trackedAtNsmAnchorBytes
            if (nsmTodayWifiBytes != null) {
                var roomTotalNow = dao.getUsageForDate(today).sumOf { it.bytesUsed }
                if (prevSsid.isNotBlank() && checkpoint.nsmAnchorTodayBytes >= 0L) {
                    val osDeltaSinceAnchor = (nsmTodayWifiBytes - checkpoint.nsmAnchorTodayBytes)
                        .coerceAtLeast(0L)
                    val roomDeltaSinceAnchor = (roomTotalNow - checkpoint.trackedAtNsmAnchorBytes)
                        .coerceAtLeast(0L)
                    val extraNsmDelta = (osDeltaSinceAnchor - roomDeltaSinceAnchor)
                        .coerceAtLeast(0L)
                    if (extraNsmDelta > 0L) {
                        dao.recordDelta(
                            date = today,
                            ssid = prevSsid,
                            deltaBytes = extraNsmDelta,
                            timestampMs = nowMs
                        )
                        roomTotalNow += extraNsmDelta
                        recordedDelta += extraNsmDelta
                    }
                }

                when {
                    checkpoint.nsmAnchorTodayBytes < 0L -> {
                        nextNsmAnchor = nsmTodayWifiBytes
                        nextTrackedAtAnchor = roomTotalNow
                    }
                    ssidChanged && prevSsid.isNotBlank() -> {
                        val osDelta = (nsmTodayWifiBytes - checkpoint.nsmAnchorTodayBytes)
                            .coerceAtLeast(0L)
                        val roomDelta = (roomTotalNow - checkpoint.trackedAtNsmAnchorBytes)
                            .coerceAtLeast(0L)
                        val pendingFlush = (roomDelta - osDelta).coerceAtLeast(0L)
                        nextNsmAnchor = nsmTodayWifiBytes + pendingFlush
                        nextTrackedAtAnchor = roomTotalNow
                    }
                    ssidChanged && newSsid.isNotBlank() -> {
                        nextNsmAnchor = maxOf(checkpoint.nsmAnchorTodayBytes, nsmTodayWifiBytes)
                        nextTrackedAtAnchor = roomTotalNow
                    }
                }
            }

            // 3. If a new SSID became active (or first connection today), register its session start row.
            if (newSsid.isNotBlank() && ssidChanged) {
                dao.recordDelta(
                    date = today,
                    ssid = newSsid,
                    deltaBytes = 0L,
                    timestampMs = nowMs
                )
            }

            val updatedBaselineBytes = when {
                counterBytes != null -> counterBytes
                ssidChanged -> -1L
                else -> effectiveBaselineBytes
            }

            val elapsedSinceLastWrite = elapsedMs - checkpoint.lastElapsedRealtimeMs
            val anchorChanged = nextNsmAnchor != checkpoint.nsmAnchorTodayBytes ||
                nextTrackedAtAnchor != checkpoint.trackedAtNsmAnchorBytes
            val shouldPersistCheckpoint = ssidChanged ||
                recordedDelta > 0L ||
                rebootDetected ||
                anchorChanged ||
                checkpoint.baselineDate != today ||
                (effectiveBaselineBytes < 0L && updatedBaselineBytes >= 0L) ||
                elapsedSinceLastWrite >= 30_000L

            if (shouldPersistCheckpoint) {
                if (!ssidChanged && recordedDelta == 0L && newSsid.isNotBlank() && elapsedSinceLastWrite >= 30_000L) {
                    dao.recordDelta(
                        date = today,
                        ssid = newSsid,
                        deltaBytes = 0L,
                        timestampMs = nowMs
                    )
                }
                checkpointStore.writeCheckpoint(
                    WifiBaselineCheckpoint(
                        baselineDate = today,
                        baselineCounterBytes = updatedBaselineBytes,
                        activeSsid = newSsid,
                        lastElapsedRealtimeMs = elapsedMs,
                        nsmAnchorTodayBytes = nextNsmAnchor,
                        trackedAtNsmAnchorBytes = nextTrackedAtAnchor
                    )
                )
            }
            _activeSsidFlow.value = connectedWifiSsid
        }
    }

    suspend fun onDeviceBoot() {
        mutex.withLock {
            checkpointStore.resetForBoot()
            _activeSsidFlow.value = null
        }
    }

    suspend fun syncCurrentState(
        context: Context,
        capabilitiesOverride: android.net.NetworkCapabilities? = null,
        forceNsmQuery: Boolean = false
    ) {
        val snapshot = WifiSsidResolver.resolveSnapshot(
            context = context,
            capabilitiesOverride = capabilitiesOverride,
            checkpointStore = checkpointStore,
            knownSsidOverride = WifiUsageTrackerService.latestKnownSsid
        )

        val todayStr = dateProvider().toString()
        if (lastNsmQueryDate != todayStr) {
            cachedNsmTodayWifiBytes = null
            lastNsmQueryElapsedMs = 0L
            lastNsmQueryDate = todayStr
        }

        val nsmTodayBytes: Long? = if (WifiMonitorManager.hasUsageStatsPermission(context)) {
            val nowElapsed = elapsedProvider()
            val checkpoint = checkpointStore.readCheckpoint()
            val newSsidStr = if (snapshot.isWifiConnected) snapshot.ssid.orEmpty() else ""
            val stateTransition = newSsidStr != checkpoint.activeSsid
            val shouldQueryNsm = forceNsmQuery ||
                stateTransition ||
                cachedNsmTodayWifiBytes == null ||
                (nowElapsed - lastNsmQueryElapsedMs >= NSM_QUERY_INTERVAL_MS)

            if (shouldQueryNsm) {
                val queried = WifiMonitorManager.queryDeviceUsageBytes(
                    context = context,
                    networkType = ConnectivityManager.TYPE_WIFI,
                    startTime = WifiMonitorPreferences.getTodayStartEpoch(),
                    endTime = timeProvider()
                )
                if (queried != null) {
                    val prevCached = cachedNsmTodayWifiBytes
                    cachedNsmTodayWifiBytes = if (prevCached != null) maxOf(prevCached, queried) else queried
                }
                lastNsmQueryElapsedMs = nowElapsed
            }
            cachedNsmTodayWifiBytes
        } else {
            cachedNsmTodayWifiBytes = null
            null
        }

        onWifiStateObserved(
            connectedWifiSsid = if (snapshot.isWifiConnected) snapshot.ssid else null,
            counterBytes = snapshot.wifiCounterBytes,
            accessStatus = snapshot.accessStatus,
            nsmTodayWifiBytes = nsmTodayBytes
        )
    }

    companion object {
        private const val NSM_QUERY_INTERVAL_MS = 10_000L

        private val _activeSsidFlow = MutableStateFlow<String?>(null)
        val activeSsidFlow: StateFlow<String?> = _activeSsidFlow.asStateFlow()

        private val _accessStatusFlow = MutableStateFlow(WifiSsidAccessStatus.GRANTED)
        val accessStatusFlow: StateFlow<WifiSsidAccessStatus> = _accessStatusFlow.asStateFlow()

        @Volatile
        private var instance: WifiSsidTrackerEngine? = null

        fun getInstance(context: Context): WifiSsidTrackerEngine {
            return instance ?: synchronized(this) {
                instance ?: WifiSsidTrackerEngine(
                    dao = OrbitDatabase.getDatabase(context.applicationContext).wifiSsidUsageDao(),
                    checkpointStore = WifiSsidCheckpointStore(context.applicationContext)
                ).also { instance = it }
            }
        }

        /**
         * Never produces a negative delta. If baseline is unset (<0) or counter decreased
         * (e.g. device reboot or counter reset), returns 0 so the caller treats the current
         * counter as a fresh baseline.
         */
        fun computeSafeDelta(baseline: Long, current: Long): Long {
            if (baseline < 0L || current < 0L) return 0L
            return if (current >= baseline) current - baseline else 0L
        }
    }
}
