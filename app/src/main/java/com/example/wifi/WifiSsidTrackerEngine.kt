package com.example.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import com.example.WifiMonitorManager
import com.example.WifiMonitorPreferences
import com.example.data.ManualWifiNetwork
import com.example.data.ManualWifiNetworkDao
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
 * granted) to the active Wi-Fi network on a per-local-day basis.
 *
 * Works completely WITHOUT Location permission or system Location Services via manual
 * network activation + LinkProperties router-signature matching, while also supporting
 * automatic SSID attribution when Location is available and no manual profiles exist.
 */
class WifiSsidTrackerEngine(
    private val dao: WifiSsidUsageDao,
    private val checkpointStore: WifiSsidCheckpointStore,
    private val manualNetworkDao: ManualWifiNetworkDao? = null,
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
            onWifiStateObservedLocked(
                connectedWifiSsid = connectedWifiSsid,
                counterBytes = counterBytes,
                accessStatus = accessStatus,
                nsmTodayWifiBytes = nsmTodayWifiBytes
            )
        }
    }

    private suspend fun onWifiStateObservedLocked(
        connectedWifiSsid: String?,
        counterBytes: Long?,
        accessStatus: WifiSsidAccessStatus = WifiSsidAccessStatus.GRANTED,
        nsmTodayWifiBytes: Long? = null
    ) {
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
            val newActiveSsid = connectedWifiSsid.orEmpty()
            if (newActiveSsid.isNotBlank() && newActiveSsid != UNASSIGNED_WIFI_LABEL) {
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
            val prevSession = checkpointStore.readManualSessionState()
            checkpointStore.writeManualSessionState(
                prevSession.copy(
                    currentSessionNetwork = newActiveSsid,
                    currentSessionBytes = 0L,
                    currentSessionStartMs = if (newActiveSsid.isNotBlank()) nowMs else 0L
                )
            )
            refreshPublishedSessionStateLocked(connectedWifiSsid)
            return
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

        // 2. Reconcile authoritative OS NetworkStatsManager TYPE_WIFI delta when available.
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

        // Track accumulated bytes for the active session so user can move forgotten sessions
        if (recordedDelta > 0L && prevSsid.isNotBlank()) {
            val session = checkpointStore.readManualSessionState()
            if (session.currentSessionNetwork == prevSsid) {
                checkpointStore.writeManualSessionState(
                    session.copy(currentSessionBytes = session.currentSessionBytes + recordedDelta)
                )
            }
        }

        // 3. Register session start row for explicit networks (never create empty 0B row for Unassigned)
        if (newSsid.isNotBlank() && ssidChanged && newSsid != UNASSIGNED_WIFI_LABEL) {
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
            if (!ssidChanged && recordedDelta == 0L && newSsid.isNotBlank() &&
                newSsid != UNASSIGNED_WIFI_LABEL && elapsedSinceLastWrite >= 30_000L
            ) {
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

        refreshPublishedSessionStateLocked(connectedWifiSsid)
    }

    private fun refreshPublishedSessionStateLocked(activeWifiNetwork: String?) {
        _activeSsidFlow.value = activeWifiNetwork
        _manualSessionStateFlow.value = checkpointStore.readManualSessionState()
    }

    suspend fun onDeviceBoot() {
        mutex.withLock {
            checkpointStore.resetForBoot()
            _activeSsidFlow.value = null
            _manualSessionStateFlow.value = checkpointStore.readManualSessionState()
        }
    }

    suspend fun addManualNetwork(rawName: String): Boolean {
        val trimmed = rawName.trim()
        if (trimmed.isBlank() || trimmed == UNASSIGNED_WIFI_LABEL) return false
        return mutex.withLock {
            val existing = manualNetworkDao?.getByName(trimmed)
            if (existing == null) {
                manualNetworkDao?.insertOrReplace(
                    ManualWifiNetwork(
                        name = trimmed,
                        createdAtMs = timeProvider(),
                        routerSignature = ""
                    )
                )
            }
            true
        }
    }

    suspend fun removeManualNetwork(context: Context, name: String) {
        mutex.withLock {
            // Flush any bytes accumulated so far before removing
            syncCurrentStateLocked(context = context, capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities)
            manualNetworkDao?.deleteByName(name)
            val session = checkpointStore.readManualSessionState()
            if (session.selectedNetwork == name) {
                checkpointStore.writeManualSessionState(
                    session.copy(
                        selectedNetwork = "",
                        currentSessionNetwork = if (session.currentSessionNetwork == name) "" else session.currentSessionNetwork,
                        currentSessionBytes = if (session.currentSessionNetwork == name) 0L else session.currentSessionBytes,
                        currentSessionStartMs = if (session.currentSessionNetwork == name) 0L else session.currentSessionStartMs
                    )
                )
            }
            syncCurrentStateLocked(context = context, capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities)
        }
    }

    suspend fun activateManualNetwork(
        context: Context,
        networkName: String,
        moveCurrentSession: Boolean = false
    ) {
        val trimmed = networkName.trim()
        if (trimmed.isBlank() || trimmed == UNASSIGNED_WIFI_LABEL) return

        mutex.withLock {
            activateManualNetworkLocked(
                context = context,
                trimmedName = trimmed,
                moveCurrentSession = moveCurrentSession
            )
        }
    }

    private suspend fun activateManualNetworkLocked(
        context: Context,
        trimmedName: String,
        moveCurrentSession: Boolean = false
    ) {
        // Ensure profile exists
        if (manualNetworkDao?.getByName(trimmedName) == null) {
            manualNetworkDao?.insertOrReplace(
                ManualWifiNetwork(
                    name = trimmedName,
                    createdAtMs = timeProvider(),
                    routerSignature = ""
                )
            )
        }

        // 1. Flush any bytes accumulated up to this instant to the previous network
        syncCurrentStateLocked(
            context = context,
            capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities,
            forceNsmQuery = true
        )

        val today = dateProvider().toString()
        val nowMs = timeProvider()
        val prevSession = checkpointStore.readManualSessionState()
        var movedBytes = 0L

        // 2. If user chose to move the current session (e.g. forgot to switch earlier), transfer those bytes
        if (moveCurrentSession &&
            prevSession.currentSessionNetwork.isNotBlank() &&
            prevSession.currentSessionNetwork != trimmedName &&
            prevSession.currentSessionBytes > 0L
        ) {
            movedBytes += dao.moveBytes(
                date = today,
                fromSsid = prevSession.currentSessionNetwork,
                toSsid = trimmedName,
                bytesToMove = prevSession.currentSessionBytes,
                timestampMs = nowMs,
                deleteSourceIfZero = (prevSession.currentSessionNetwork == UNASSIGNED_WIFI_LABEL)
            )
        }

        // Also absorb any leftover unassigned switch bytes when assigning or moving
        val unassignedRow = dao.getRow(today, UNASSIGNED_WIFI_LABEL)
        if (unassignedRow != null && unassignedRow.bytesUsed > 0L &&
            (prevSession.isPendingUnassignedSwitch || prevSession.currentSessionNetwork == UNASSIGNED_WIFI_LABEL || moveCurrentSession)
        ) {
            movedBytes += dao.moveBytes(
                date = today,
                fromSsid = UNASSIGNED_WIFI_LABEL,
                toSsid = trimmedName,
                bytesToMove = unassignedRow.bytesUsed,
                timestampMs = nowMs,
                deleteSourceIfZero = true
            )
        }

        val conn = WifiSsidResolver.resolveWifiConnectivityWithoutLocation(
            context = context,
            capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities
        )
        if (conn.isWifiConnected && conn.routerSignature.isNotBlank()) {
            manualNetworkDao?.updateRouterSignature(trimmedName, conn.routerSignature)
        }

        val newSessionStartMs = if (moveCurrentSession && prevSession.currentSessionStartMs > 0L) {
            prevSession.currentSessionStartMs
        } else {
            nowMs
        }

        checkpointStore.writeManualSessionState(
            ManualWifiSessionState(
                selectedNetwork = trimmedName,
                currentSessionNetwork = trimmedName,
                currentSessionBytes = movedBytes,
                currentSessionStartMs = newSessionStartMs,
                lastNetworkHandle = conn.networkHandle,
                lastRouterSignature = conn.routerSignature,
                isPendingUnassignedSwitch = false
            )
        )

        // 3. Re-baseline / create today's active row on the newly activated network
        val nsmToday = queryNsmIfPermitted(context, forceQuery = true, stateTransition = true)
        onWifiStateObservedLocked(
            connectedWifiSsid = if (conn.isWifiConnected) trimmedName else null,
            counterBytes = conn.wifiCounterBytes,
            accessStatus = WifiSsidAccessStatus.GRANTED,
            nsmTodayWifiBytes = nsmToday
        )
    }

    /**
     * Transfers [bytesToMove] of today's tracked usage from [fromNetworkName] to [toNetworkName]
     * (creating [toNetworkName] as a manual profile if it does not exist yet).
     */
    suspend fun moveUsageBetweenNetworks(
        context: Context,
        fromNetworkName: String,
        toNetworkName: String,
        bytesToMove: Long,
        activateTargetAfterMove: Boolean = true
    ): Long {
        val fromTrimmed = fromNetworkName.trim()
        val toTrimmed = toNetworkName.trim()
        if (fromTrimmed.isBlank() || toTrimmed.isBlank() ||
            toTrimmed == UNASSIGNED_WIFI_LABEL || fromTrimmed == toTrimmed || bytesToMove <= 0L
        ) {
            return 0L
        }

        return mutex.withLock {
            syncCurrentStateLocked(
                context = context,
                capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities,
                forceNsmQuery = true
            )

            if (manualNetworkDao?.getByName(toTrimmed) == null) {
                manualNetworkDao?.insertOrReplace(
                    ManualWifiNetwork(
                        name = toTrimmed,
                        createdAtMs = timeProvider(),
                        routerSignature = ""
                    )
                )
            }

            val today = dateProvider().toString()
            val nowMs = timeProvider()
            val moved = dao.moveBytes(
                date = today,
                fromSsid = fromTrimmed,
                toSsid = toTrimmed,
                bytesToMove = bytesToMove,
                timestampMs = nowMs,
                deleteSourceIfZero = (fromTrimmed == UNASSIGNED_WIFI_LABEL)
            )

            val prevSession = checkpointStore.readManualSessionState()
            if (moved > 0L && prevSession.currentSessionNetwork == fromTrimmed) {
                checkpointStore.writeManualSessionState(
                    prevSession.copy(
                        currentSessionBytes = (prevSession.currentSessionBytes - moved).coerceAtLeast(0L)
                    )
                )
            }

            if (activateTargetAfterMove) {
                activateManualNetworkLocked(
                    context = context,
                    trimmedName = toTrimmed,
                    moveCurrentSession = false
                )
            } else {
                syncCurrentStateLocked(
                    context = context,
                    capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities,
                    forceNsmQuery = true
                )
            }
            moved
        }
    }

    /**
     * Attributes pre-tracking OS Wi-Fi bytes ("Earlier Today") to a named network.
     */
    suspend fun assignEarlierTodayTo(
        context: Context,
        toNetworkName: String,
        bytesToAssign: Long,
        activateTargetAfterAssign: Boolean = false
    ) {
        val trimmed = toNetworkName.trim()
        if (trimmed.isBlank() || trimmed == UNASSIGNED_WIFI_LABEL || bytesToAssign <= 0L) return

        mutex.withLock {
            syncCurrentStateLocked(
                context = context,
                capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities,
                forceNsmQuery = true
            )

            if (manualNetworkDao?.getByName(trimmed) == null) {
                manualNetworkDao?.insertOrReplace(
                    ManualWifiNetwork(
                        name = trimmed,
                        createdAtMs = timeProvider(),
                        routerSignature = ""
                    )
                )
            }

            val today = dateProvider().toString()
            val nowMs = timeProvider()
            dao.recordDelta(
                date = today,
                ssid = trimmed,
                deltaBytes = bytesToAssign,
                timestampMs = nowMs
            )

            val checkpoint = checkpointStore.readCheckpoint()
            if (checkpoint.baselineDate == today && checkpoint.trackedAtNsmAnchorBytes >= 0L) {
                checkpointStore.writeCheckpoint(
                    checkpoint.copy(
                        trackedAtNsmAnchorBytes = checkpoint.trackedAtNsmAnchorBytes + bytesToAssign
                    )
                )
            }

            if (activateTargetAfterAssign) {
                activateManualNetworkLocked(
                    context = context,
                    trimmedName = trimmed,
                    moveCurrentSession = false
                )
            } else {
                refreshPublishedSessionStateLocked(_activeSsidFlow.value)
            }
        }
    }

    suspend fun pauseManualTracking(context: Context) {
        mutex.withLock {
            syncCurrentStateLocked(context = context, capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities)
            val prev = checkpointStore.readManualSessionState()
            checkpointStore.writeManualSessionState(
                prev.copy(
                    selectedNetwork = "",
                    currentSessionNetwork = "",
                    currentSessionBytes = 0L,
                    currentSessionStartMs = 0L,
                    isPendingUnassignedSwitch = false
                )
            )
            val conn = WifiSsidResolver.resolveWifiConnectivityWithoutLocation(
                context = context,
                capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities
            )
            onWifiStateObservedLocked(
                connectedWifiSsid = null,
                counterBytes = conn.wifiCounterBytes,
                accessStatus = WifiSsidAccessStatus.GRANTED,
                nsmTodayWifiBytes = cachedNsmTodayWifiBytes
            )
        }
    }

    suspend fun assignUnassignedTo(context: Context, networkName: String) {
        activateManualNetwork(context = context, networkName = networkName, moveCurrentSession = true)
    }

    suspend fun dismissUnassignedSwitchPrompt(context: Context) {
        mutex.withLock {
            val prev = checkpointStore.readManualSessionState()
            checkpointStore.writeManualSessionState(prev.copy(isPendingUnassignedSwitch = false))
            refreshPublishedSessionStateLocked(_activeSsidFlow.value)
        }
    }

    suspend fun syncCurrentState(
        context: Context,
        capabilitiesOverride: android.net.NetworkCapabilities? = null,
        forceNsmQuery: Boolean = false
    ) {
        mutex.withLock {
            syncCurrentStateLocked(context, capabilitiesOverride, forceNsmQuery)
        }
    }

    private suspend fun syncCurrentStateLocked(
        context: Context,
        capabilitiesOverride: android.net.NetworkCapabilities? = null,
        forceNsmQuery: Boolean = false
    ) {
        val conn = WifiSsidResolver.resolveWifiConnectivityWithoutLocation(
            context = context,
            capabilitiesOverride = capabilitiesOverride
        )
        val manualNetworks = manualNetworkDao?.getAll().orEmpty()
        val hasPerm = WifiSsidResolver.hasSsidPermission(context)

        val resolvedTarget: String?
        val accessStatus: WifiSsidAccessStatus

        if (manualNetworks.isNotEmpty() || !hasPerm) {
            accessStatus = WifiSsidAccessStatus.GRANTED
            resolvedTarget = resolveTargetForManualModeLocked(
                conn = conn,
                manualNetworks = manualNetworks
            )
        } else {
            val autoSnap = WifiSsidResolver.resolveSnapshot(
                context = context,
                capabilitiesOverride = capabilitiesOverride,
                checkpointStore = checkpointStore
            )
            resolvedTarget = if (autoSnap.isWifiConnected) autoSnap.ssid else null
            accessStatus = autoSnap.accessStatus
        }

        val checkpoint = checkpointStore.readCheckpoint()
        val stateTransition = resolvedTarget.orEmpty() != checkpoint.activeSsid
        val nsmTodayBytes = queryNsmIfPermitted(context, forceNsmQuery, stateTransition)

        onWifiStateObservedLocked(
            connectedWifiSsid = resolvedTarget,
            counterBytes = conn.wifiCounterBytes,
            accessStatus = accessStatus,
            nsmTodayWifiBytes = nsmTodayBytes
        )
    }

    private suspend fun resolveTargetForManualModeLocked(
        conn: WifiSsidResolver.WifiConnectivitySnapshot,
        manualNetworks: List<ManualWifiNetwork>
    ): String? {
        val session = checkpointStore.readManualSessionState()
        val nowMs = timeProvider()

        if (!conn.isWifiConnected) {
            if (session.lastNetworkHandle.isNotEmpty()) {
                checkpointStore.writeManualSessionState(
                    session.copy(lastNetworkHandle = "")
                )
            }
            return null
        }

        val sig = conn.routerSignature
        val handle = conn.networkHandle
        val handleChanged = handle.isNotEmpty() &&
            session.lastNetworkHandle.isNotEmpty() &&
            handle != session.lastNetworkHandle

        if (manualNetworks.isEmpty()) {
            // No saved manual networks yet: buffer any incoming Wi-Fi usage under Unassigned
            // so the user can still assign it once they add Winer7 / Art mac / Attab.
            if (session.currentSessionNetwork != UNASSIGNED_WIFI_LABEL) {
                checkpointStore.writeManualSessionState(
                    session.copy(
                        currentSessionNetwork = UNASSIGNED_WIFI_LABEL,
                        currentSessionBytes = 0L,
                        currentSessionStartMs = nowMs,
                        lastNetworkHandle = handle,
                        lastRouterSignature = sig
                    )
                )
            } else if (handle != session.lastNetworkHandle || sig != session.lastRouterSignature) {
                checkpointStore.writeManualSessionState(
                    session.copy(lastNetworkHandle = handle, lastRouterSignature = sig)
                )
            }
            return UNASSIGNED_WIFI_LABEL
        }

        val sigMatches = if (sig.isNotBlank()) {
            manualNetworks.filter { it.routerSignature == sig }
        } else {
            emptyList()
        }

        // Case 1: Unique router signature match for one of the user's saved networks!
        // Auto-switches seamlessly on router change without needing Location.
        if (sigMatches.size == 1 && (handleChanged || session.selectedNetwork.isBlank() || session.isPendingUnassignedSwitch)) {
            val matchedName = sigMatches.first().name
            val switched = matchedName != session.currentSessionNetwork
            checkpointStore.writeManualSessionState(
                session.copy(
                    selectedNetwork = matchedName,
                    currentSessionNetwork = matchedName,
                    currentSessionBytes = if (switched) 0L else session.currentSessionBytes,
                    currentSessionStartMs = if (switched || session.currentSessionStartMs == 0L) nowMs else session.currentSessionStartMs,
                    lastNetworkHandle = handle,
                    lastRouterSignature = sig,
                    isPendingUnassignedSwitch = false
                )
            )
            return matchedName
        }

        // Case 2: Wi-Fi switched to a different, unrecognized router while another network was active
        // (works even across a temporary Wi-Fi disconnect or when only 1 manual network is saved).
        // Hold new bytes in Unassigned so we don't pollute the old network's usage!
        val selectedProfile = manualNetworks.firstOrNull { it.name == session.selectedNetwork }
        val knownActiveSig = selectedProfile?.routerSignature.orEmpty()
        val routerDiffersFromActive = sig.isNotBlank() && (
            (session.lastRouterSignature.isNotBlank() && sig != session.lastRouterSignature) ||
                (knownActiveSig.isNotBlank() && sig != knownActiveSig)
            )
        if (session.selectedNetwork.isNotBlank() && sigMatches.isEmpty() && routerDiffersFromActive) {
            checkpointStore.writeManualSessionState(
                session.copy(
                    currentSessionNetwork = UNASSIGNED_WIFI_LABEL,
                    currentSessionBytes = 0L,
                    currentSessionStartMs = nowMs,
                    lastNetworkHandle = handle,
                    lastRouterSignature = sig,
                    isPendingUnassignedSwitch = true
                )
            )
            return UNASSIGNED_WIFI_LABEL
        }

        // Case 3: Pending unassigned switch prompt waiting for user's 1-tap choice
        if (session.isPendingUnassignedSwitch) {
            if (handle != session.lastNetworkHandle || sig != session.lastRouterSignature) {
                checkpointStore.writeManualSessionState(
                    session.copy(lastNetworkHandle = handle, lastRouterSignature = sig)
                )
            }
            return UNASSIGNED_WIFI_LABEL
        }

        // Case 4: Continue counting on the user's selected manual network
        val activeManual = session.selectedNetwork.takeIf { sel ->
            sel.isNotBlank() && manualNetworks.any { it.name == sel }
        }
        if (activeManual != null) {
            val networkObj = manualNetworks.firstOrNull { it.name == activeManual }
            if (networkObj != null && networkObj.routerSignature.isBlank() && sig.isNotBlank()) {
                manualNetworkDao?.updateRouterSignature(activeManual, sig)
            }
            val switched = session.currentSessionNetwork != activeManual
            if (switched || handle != session.lastNetworkHandle || sig != session.lastRouterSignature) {
                checkpointStore.writeManualSessionState(
                    session.copy(
                        selectedNetwork = activeManual,
                        currentSessionNetwork = activeManual,
                        currentSessionBytes = if (switched) 0L else session.currentSessionBytes,
                        currentSessionStartMs = if (switched || session.currentSessionStartMs == 0L) nowMs else session.currentSessionStartMs,
                        lastNetworkHandle = handle,
                        lastRouterSignature = sig
                    )
                )
            }
            return activeManual
        }

        // Case 5: Manual networks exist, none activated yet -> hold any live Wi-Fi traffic in Unassigned
        if (session.currentSessionNetwork != UNASSIGNED_WIFI_LABEL ||
            handle != session.lastNetworkHandle ||
            sig != session.lastRouterSignature
        ) {
            checkpointStore.writeManualSessionState(
                session.copy(
                    currentSessionNetwork = UNASSIGNED_WIFI_LABEL,
                    currentSessionBytes = if (session.currentSessionNetwork == UNASSIGNED_WIFI_LABEL) session.currentSessionBytes else 0L,
                    currentSessionStartMs = if (session.currentSessionNetwork == UNASSIGNED_WIFI_LABEL && session.currentSessionStartMs > 0L) session.currentSessionStartMs else nowMs,
                    lastNetworkHandle = handle,
                    lastRouterSignature = sig
                )
            )
        }
        return UNASSIGNED_WIFI_LABEL
    }

    private suspend fun queryNsmIfPermitted(
        context: Context,
        forceQuery: Boolean,
        stateTransition: Boolean
    ): Long? {
        val todayStr = dateProvider().toString()
        if (lastNsmQueryDate != todayStr) {
            cachedNsmTodayWifiBytes = null
            lastNsmQueryElapsedMs = 0L
            lastNsmQueryDate = todayStr
        }

        return if (WifiMonitorManager.hasUsageStatsPermission(context)) {
            val nowElapsed = elapsedProvider()
            val shouldQueryNsm = forceQuery ||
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
    }

    companion object {
        private const val NSM_QUERY_INTERVAL_MS = 10_000L
        const val UNASSIGNED_WIFI_LABEL = "__orbit_unassigned_wifi__"

        private val _activeSsidFlow = MutableStateFlow<String?>(null)
        val activeSsidFlow: StateFlow<String?> = _activeSsidFlow.asStateFlow()

        private val _accessStatusFlow = MutableStateFlow(WifiSsidAccessStatus.GRANTED)
        val accessStatusFlow: StateFlow<WifiSsidAccessStatus> = _accessStatusFlow.asStateFlow()

        private val _manualSessionStateFlow = MutableStateFlow(ManualWifiSessionState())
        val manualSessionStateFlow: StateFlow<ManualWifiSessionState> = _manualSessionStateFlow.asStateFlow()

        @Volatile
        private var instance: WifiSsidTrackerEngine? = null

        fun getInstance(context: Context): WifiSsidTrackerEngine {
            return instance ?: synchronized(this) {
                val db = OrbitDatabase.getDatabase(context.applicationContext)
                instance ?: WifiSsidTrackerEngine(
                    dao = db.wifiSsidUsageDao(),
                    checkpointStore = WifiSsidCheckpointStore(context.applicationContext),
                    manualNetworkDao = db.manualWifiNetworkDao()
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
