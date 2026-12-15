package com.example.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import com.example.WifiMonitorManager
import com.example.data.ManualWifiNetwork
import com.example.data.ManualWifiNetworkDao
import com.example.data.OrbitDatabase
import com.example.data.WifiSsidUsageDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Stateful, thread-safe tracking engine that ties Wi-Fi session open/close boundaries
 * directly to platform ConnectivityManager.registerDefaultNetworkCallback events
 * (onAvailable / onLost) and attributes TrafficStats Wi-Fi byte deltas strictly within
 * each single open session window.
 */
class WifiSsidTrackerEngine(
    private val dao: WifiSsidUsageDao,
    private val checkpointStore: WifiSsidCheckpointStore,
    private val manualNetworkDao: ManualWifiNetworkDao? = null,
    private val dateProvider: () -> LocalDate = { LocalDate.now() },
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val elapsedProvider: () -> Long = { SystemClock.elapsedRealtime() },
    private val counterProvider: () -> Long? = { WifiSsidResolver.readCurrentWifiCounterBytes() },
    private val zoneProvider: () -> ZoneId = { ZoneId.systemDefault() }
) {
    private val mutex = Mutex()

    @Volatile
    private var startupRecoveryDone = false

    private fun localDateStrForMs(epochMs: Long): String {
        return Instant.ofEpochMilli(epochMs).atZone(zoneProvider()).toLocalDate().toString()
    }

    private fun midnightEpochForDate(dateStr: String): Long {
        val localDate = try {
            LocalDate.parse(dateStr)
        } catch (_: Throwable) {
            dateProvider()
        }
        return localDate.atStartOfDay(zoneProvider()).toInstant().toEpochMilli()
    }

    suspend fun recoverOnAppStart() {
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            refreshPublishedSessionStateLocked()
        }
    }

    private suspend fun recoverUnclosedSessionIfNeededLocked() {
        if (startupRecoveryDone) return
        startupRecoveryDone = true

        try {
            dao.deleteZeroByteRows()
        } catch (_: Throwable) {
        }

        val open = checkpointStore.readOpenSession()
        if (open.isOpen) {
            val closeAtMs = maxOf(open.startMs, open.lastSampleMs)
            closeOpenSessionLocked(
                open = open,
                closeBoundaryMs = closeAtMs,
                attributeFinalDelta = false,
                finalCounterBytes = null
            )
        }
    }

    suspend fun onPlatformNetworkAvailable(
        context: Context,
        platformNetworkHandle: String,
        routerSignature: String,
        optionalSsid: String?,
        timestampMs: Long
    ) {
        val appCtx = context.applicationContext
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            val manualNetworks = manualNetworkDao?.getAll().orEmpty()
            val hasPerm = WifiSsidResolver.hasSsidPermission(appCtx)
            onPlatformWifiAvailableLocked(
                platformNetworkHandle = platformNetworkHandle,
                routerSignature = routerSignature,
                optionalSsid = optionalSsid,
                manualNetworks = manualNetworks,
                hasSsidPermission = hasPerm,
                counterBytes = counterProvider(),
                timestampMs = timestampMs
            )
        }
    }

    suspend fun onPlatformCapabilitiesChanged(
        context: Context,
        platformNetworkHandle: String,
        routerSignature: String,
        optionalSsid: String?,
        timestampMs: Long
    ) {
        val appCtx = context.applicationContext
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            val manualNetworks = manualNetworkDao?.getAll().orEmpty()
            val hasPerm = WifiSsidResolver.hasSsidPermission(appCtx)
            onPlatformCapabilitiesChangedLocked(
                platformNetworkHandle = platformNetworkHandle,
                routerSignature = routerSignature,
                optionalSsid = optionalSsid,
                manualNetworks = manualNetworks,
                hasSsidPermission = hasPerm,
                timestampMs = timestampMs
            )
        }
    }

    suspend fun onPlatformNetworkLost(
        context: Context,
        platformNetworkHandle: String,
        timestampMs: Long
    ) {
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            onPlatformWifiLostLocked(
                platformNetworkHandle = platformNetworkHandle,
                counterBytes = counterProvider(),
                timestampMs = timestampMs
            )
        }
    }

    suspend fun onPlatformDefaultNetworkNonWifi(
        context: Context,
        timestampMs: Long
    ) {
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            val open = checkpointStore.readOpenSession()
            if (open.isOpen) {
                val closeBoundary = minOf(
                    if (open.lastTrafficMs > 0L) open.lastTrafficMs else open.startMs,
                    timestampMs
                ).coerceAtLeast(open.startMs)
                closeOpenSessionLocked(
                    open = open,
                    closeBoundaryMs = closeBoundary,
                    attributeFinalDelta = false,
                    finalCounterBytes = null
                )
            }
            refreshPublishedSessionStateLocked()
        }
    }

    internal suspend fun onPlatformWifiAvailableForTest(
        platformNetworkHandle: String,
        routerSignature: String,
        optionalSsid: String?,
        counterBytes: Long?,
        timestampMs: Long,
        hasSsidPermission: Boolean = true
    ) {
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            val manualNetworks = manualNetworkDao?.getAll().orEmpty()
            onPlatformWifiAvailableLocked(
                platformNetworkHandle = platformNetworkHandle,
                routerSignature = routerSignature,
                optionalSsid = optionalSsid,
                manualNetworks = manualNetworks,
                hasSsidPermission = hasSsidPermission,
                counterBytes = counterBytes,
                timestampMs = timestampMs
            )
        }
    }

    internal suspend fun onPlatformCapabilitiesChangedForTest(
        platformNetworkHandle: String,
        routerSignature: String,
        optionalSsid: String?,
        timestampMs: Long,
        hasSsidPermission: Boolean = true
    ) {
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            val manualNetworks = manualNetworkDao?.getAll().orEmpty()
            onPlatformCapabilitiesChangedLocked(
                platformNetworkHandle = platformNetworkHandle,
                routerSignature = routerSignature,
                optionalSsid = optionalSsid,
                manualNetworks = manualNetworks,
                hasSsidPermission = hasSsidPermission,
                timestampMs = timestampMs
            )
        }
    }

    internal suspend fun onPlatformWifiLostForTest(
        platformNetworkHandle: String,
        counterBytes: Long?,
        timestampMs: Long
    ) {
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            onPlatformWifiLostLocked(
                platformNetworkHandle = platformNetworkHandle,
                counterBytes = counterBytes,
                timestampMs = timestampMs
            )
        }
    }

    internal suspend fun sampleOpenSessionForTest(
        counterBytes: Long?,
        timestampMs: Long,
        optionalSsid: String? = null,
        routerSignature: String? = null,
        hasSsidPermission: Boolean = true
    ) {
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            val manualNetworks = manualNetworkDao?.getAll().orEmpty()
            sampleOpenSessionLocked(
                counterBytes = counterBytes,
                nowMs = timestampMs,
                optionalSsid = optionalSsid,
                routerSignatureOverride = routerSignature,
                manualNetworks = manualNetworks,
                hasSsidPermission = hasSsidPermission
            )
        }
    }

    private suspend fun onPlatformWifiAvailableLocked(
        platformNetworkHandle: String,
        routerSignature: String,
        optionalSsid: String?,
        manualNetworks: List<ManualWifiNetwork>,
        hasSsidPermission: Boolean,
        counterBytes: Long?,
        timestampMs: Long
    ) {
        val existingOpen = checkpointStore.readOpenSession()
        if (existingOpen.isOpen) {
            val sameHandle = platformNetworkHandle.isNotBlank() &&
                existingOpen.platformNetworkHandle == platformNetworkHandle
            val sigMatches = routerSignature.isBlank() ||
                existingOpen.routerSignature.isBlank() ||
                existingOpen.routerSignature == routerSignature

            if (sameHandle && sigMatches) {
                // Re-notification of the same active platform network: keep original startMs,
                // enrich signature/name if pending.
                var updated = existingOpen
                if (existingOpen.routerSignature.isBlank() && routerSignature.isNotBlank()) {
                    updated = updated.copy(routerSignature = routerSignature)
                    checkpointStore.writeOpenSession(updated)
                }
                if (updated.isNamePending) {
                    val resolved = resolveNetworkNameLocked(
                        routerSignature = updated.routerSignature,
                        optionalSsid = optionalSsid,
                        manualNetworks = manualNetworks,
                        hasSsidPermission = hasSsidPermission
                    )
                    if (!resolved.isNullOrBlank()) {
                        attachPendingSessionToNameLocked(updated, resolved)
                    }
                }
                refreshPublishedSessionStateLocked()
                return
            }

            // Requirement 2 & 6: Enforce single open session. Close previous session at the
            // earlier of its last traffic sample (or start if no traffic) and new session start,
            // and stop adding bytes to it at that closing boundary.
            val oldLastTrafficOrStart = if (existingOpen.lastTrafficMs > 0L) {
                existingOpen.lastTrafficMs
            } else {
                existingOpen.startMs
            }
            val closeBoundaryMs = minOf(oldLastTrafficOrStart, timestampMs)
                .coerceAtLeast(existingOpen.startMs)
            closeOpenSessionLocked(
                open = existingOpen,
                closeBoundaryMs = closeBoundaryMs,
                attributeFinalDelta = false,
                finalCounterBytes = null
            )
        }

        val resolvedName = resolveNetworkNameLocked(
            routerSignature = routerSignature,
            optionalSsid = optionalSsid,
            manualNetworks = manualNetworks,
            hasSsidPermission = hasSsidPermission
        )
        val sessionDate = localDateStrForMs(timestampMs)

        if (!resolvedName.isNullOrBlank()) {
            mergeUnknownIfMatchesLocked(
                date = sessionDate,
                resolvedName = resolvedName,
                routerSignature = routerSignature
            )
        }

        val newOpen = OpenWifiSession(
            isOpen = true,
            sessionDate = sessionDate,
            platformNetworkHandle = platformNetworkHandle,
            routerSignature = routerSignature,
            resolvedName = resolvedName.orEmpty(),
            isNamePending = resolvedName.isNullOrBlank(),
            startMs = timestampMs,
            lastSampleMs = timestampMs,
            lastTrafficMs = 0L,
            lastCounterBytes = counterBytes ?: -1L,
            accumulatedBytes = 0L
        )
        checkpointStore.writeOpenSession(newOpen)

        val prevManual = checkpointStore.readManualSessionState()
        checkpointStore.writeManualSessionState(
            prevManual.copy(
                currentSessionNetwork = resolvedName.orEmpty(),
                currentSessionBytes = 0L,
                currentSessionStartMs = timestampMs,
                lastNetworkHandle = platformNetworkHandle,
                lastRouterSignature = routerSignature,
                isPendingUnassignedSwitch = resolvedName.isNullOrBlank() &&
                    manualNetworks.isNotEmpty() &&
                    prevManual.selectedNetwork.isNotBlank()
            )
        )

        refreshPublishedSessionStateLocked()
    }

    private suspend fun onPlatformCapabilitiesChangedLocked(
        platformNetworkHandle: String,
        routerSignature: String,
        optionalSsid: String?,
        manualNetworks: List<ManualWifiNetwork>,
        hasSsidPermission: Boolean,
        timestampMs: Long
    ) {
        val open = checkpointStore.readOpenSession()
        if (!open.isOpen) return

        val handleMatches = platformNetworkHandle.isBlank() ||
            open.platformNetworkHandle.isBlank() ||
            open.platformNetworkHandle == platformNetworkHandle
        if (!handleMatches) return

        var current = open
        val sigChanged = routerSignature.isNotBlank() &&
            current.routerSignature.isNotBlank() &&
            routerSignature != current.routerSignature

        if (sigChanged) {
            // Router behind the same network handle changed; enforce single non-overlapping session.
            val closeBoundaryMs = minOf(
                if (current.lastTrafficMs > 0L) current.lastTrafficMs else current.startMs,
                timestampMs
            ).coerceAtLeast(current.startMs)
            closeOpenSessionLocked(
                open = current,
                closeBoundaryMs = closeBoundaryMs,
                attributeFinalDelta = false,
                finalCounterBytes = null
            )
            onPlatformWifiAvailableLocked(
                platformNetworkHandle = platformNetworkHandle,
                routerSignature = routerSignature,
                optionalSsid = optionalSsid,
                manualNetworks = manualNetworks,
                hasSsidPermission = hasSsidPermission,
                counterBytes = counterProvider(),
                timestampMs = timestampMs
            )
            return
        }

        if (current.routerSignature.isBlank() && routerSignature.isNotBlank()) {
            current = current.copy(routerSignature = routerSignature)
            checkpointStore.writeOpenSession(current)
        }

        if (current.isNamePending) {
            val resolved = resolveNetworkNameLocked(
                routerSignature = current.routerSignature,
                optionalSsid = optionalSsid,
                manualNetworks = manualNetworks,
                hasSsidPermission = hasSsidPermission
            )
            if (!resolved.isNullOrBlank()) {
                attachPendingSessionToNameLocked(current, resolved)
            }
        }
        refreshPublishedSessionStateLocked()
    }

    private suspend fun onPlatformWifiLostLocked(
        platformNetworkHandle: String,
        counterBytes: Long?,
        timestampMs: Long
    ) {
        val open = checkpointStore.readOpenSession()
        if (!open.isOpen) {
            refreshPublishedSessionStateLocked()
            return
        }

        if (platformNetworkHandle.isNotBlank() &&
            open.platformNetworkHandle.isNotBlank() &&
            platformNetworkHandle != open.platformNetworkHandle
        ) {
            // Ignore delayed onLost for a previously superseded network.
            return
        }

        closeOpenSessionLocked(
            open = open,
            closeBoundaryMs = timestampMs.coerceAtLeast(open.startMs),
            attributeFinalDelta = true,
            finalCounterBytes = counterBytes
        )
        refreshPublishedSessionStateLocked()
    }

    private suspend fun sampleOpenSessionLocked(
        counterBytes: Long?,
        nowMs: Long,
        optionalSsid: String?,
        routerSignatureOverride: String?,
        manualNetworks: List<ManualWifiNetwork>,
        hasSsidPermission: Boolean
    ) {
        var open = checkpointStore.readOpenSession()
        if (!open.isOpen) {
            refreshPublishedSessionStateLocked()
            return
        }

        if (!routerSignatureOverride.isNullOrBlank() && open.routerSignature.isBlank()) {
            open = open.copy(routerSignature = routerSignatureOverride)
            checkpointStore.writeOpenSession(open)
        }

        // Handle local midnight rollover while a Wi-Fi session remains continuously open.
        val todayStr = localDateStrForMs(nowMs)
        if (open.sessionDate.isNotEmpty() && open.sessionDate != todayStr) {
            val todayMidnightMs = midnightEpochForDate(todayStr)
            if (open.isNamePending && open.accumulatedBytes > 0L) {
                val yesterdayEnd = if (open.lastTrafficMs > 0L) open.lastTrafficMs else open.startMs
                dao.recordSessionTraffic(
                    date = open.sessionDate,
                    ssid = UNKNOWN_WIFI_LABEL,
                    deltaBytes = open.accumulatedBytes,
                    sessionStartMs = open.startMs,
                    trafficTimestampMs = yesterdayEnd
                )
                if (open.routerSignature.isNotBlank()) {
                    checkpointStore.saveLastUnknownSignature(open.sessionDate, open.routerSignature)
                }
            }
            open = open.copy(
                sessionDate = todayStr,
                startMs = todayMidnightMs.coerceAtMost(nowMs),
                lastSampleMs = nowMs,
                lastTrafficMs = 0L,
                accumulatedBytes = 0L
            )
            checkpointStore.writeOpenSession(open)
        }

        // Resolve pending name if newly available
        if (open.isNamePending) {
            val resolved = resolveNetworkNameLocked(
                routerSignature = open.routerSignature,
                optionalSsid = optionalSsid,
                manualNetworks = manualNetworks,
                hasSsidPermission = hasSsidPermission
            )
            if (!resolved.isNullOrBlank()) {
                open = attachPendingSessionToNameLocked(open, resolved)
            }
        }

        val delta = if (counterBytes != null && open.lastCounterBytes >= 0L) {
            computeSafeDelta(open.lastCounterBytes, counterBytes)
        } else {
            0L
        }

        val lastActivityRef = if (open.lastTrafficMs > 0L) open.lastTrafficMs else open.startMs
        if (delta == 0L && (nowMs - lastActivityRef) >= INACTIVITY_TIMEOUT_MS) {
            // Requirement 3: Close open session after 10 minutes with no traffic.
            closeOpenSessionLocked(
                open = open,
                closeBoundaryMs = lastActivityRef,
                attributeFinalDelta = false,
                finalCounterBytes = null
            )
            refreshPublishedSessionStateLocked()
            return
        }

        val updatedCounter = counterBytes ?: open.lastCounterBytes
        if (delta > 0L) {
            val newAccumulated = open.accumulatedBytes + delta
            val updated = open.copy(
                lastSampleMs = nowMs,
                lastTrafficMs = nowMs,
                lastCounterBytes = updatedCounter,
                accumulatedBytes = newAccumulated
            )
            checkpointStore.writeOpenSession(updated)

            if (!updated.isNamePending && updated.resolvedName.isNotBlank()) {
                dao.recordSessionTraffic(
                    date = updated.sessionDate,
                    ssid = updated.resolvedName,
                    deltaBytes = delta,
                    sessionStartMs = updated.startMs,
                    trafficTimestampMs = nowMs
                )
            }

            val manualState = checkpointStore.readManualSessionState()
            checkpointStore.writeManualSessionState(
                manualState.copy(
                    currentSessionNetwork = updated.resolvedName.ifBlank {
                        if (manualNetworks.isNotEmpty()) UNASSIGNED_WIFI_LABEL else ""
                    },
                    currentSessionBytes = newAccumulated,
                    currentSessionStartMs = updated.startMs
                )
            )
        } else {
            val updated = open.copy(
                lastSampleMs = maxOf(open.lastSampleMs, nowMs),
                lastCounterBytes = updatedCounter
            )
            checkpointStore.writeOpenSession(updated)
        }

        refreshPublishedSessionStateLocked()
    }

    private suspend fun closeOpenSessionLocked(
        open: OpenWifiSession,
        closeBoundaryMs: Long,
        attributeFinalDelta: Boolean,
        finalCounterBytes: Long?
    ) {
        if (!open.isOpen) return

        var finalAccumulated = open.accumulatedBytes
        var finalTrafficMs = open.lastTrafficMs

        if (attributeFinalDelta &&
            finalCounterBytes != null &&
            open.lastCounterBytes >= 0L &&
            closeBoundaryMs >= open.lastSampleMs
        ) {
            val finalDelta = computeSafeDelta(open.lastCounterBytes, finalCounterBytes)
            if (finalDelta > 0L) {
                finalAccumulated += finalDelta
                finalTrafficMs = closeBoundaryMs
                if (!open.isNamePending && open.resolvedName.isNotBlank()) {
                    dao.recordSessionTraffic(
                        date = open.sessionDate,
                        ssid = open.resolvedName,
                        deltaBytes = finalDelta,
                        sessionStartMs = open.startMs,
                        trafficTimestampMs = closeBoundaryMs
                    )
                }
            }
        }

        // Requirement 4 & 5: End time is last real traffic (or start if no traffic).
        // Never create a 0.0 MB row; only persist Unknown if real traffic (> 0) occurred.
        if (open.isNamePending && finalAccumulated > 0L) {
            val endMs = if (finalTrafficMs > 0L) minOf(finalTrafficMs, closeBoundaryMs).coerceAtLeast(open.startMs) else open.startMs
            dao.recordSessionTraffic(
                date = open.sessionDate,
                ssid = UNKNOWN_WIFI_LABEL,
                deltaBytes = finalAccumulated,
                sessionStartMs = open.startMs,
                trafficTimestampMs = endMs
            )
            if (open.routerSignature.isNotBlank()) {
                checkpointStore.saveLastUnknownSignature(open.sessionDate, open.routerSignature)
            }
        }

        checkpointStore.clearOpenSession()

        val prevManual = checkpointStore.readManualSessionState()
        checkpointStore.writeManualSessionState(
            prevManual.copy(
                currentSessionNetwork = "",
                currentSessionBytes = 0L,
                currentSessionStartMs = 0L,
                lastNetworkHandle = "",
                isPendingUnassignedSwitch = false
            )
        )
    }

    private suspend fun attachPendingSessionToNameLocked(
        open: OpenWifiSession,
        resolvedName: String
    ): OpenWifiSession {
        val attached = open.copy(
            resolvedName = resolvedName,
            isNamePending = false
        )
        checkpointStore.writeOpenSession(attached)

        if (attached.accumulatedBytes > 0L) {
            val trafficEndMs = if (attached.lastTrafficMs > 0L) attached.lastTrafficMs else attached.startMs
            dao.recordSessionTraffic(
                date = attached.sessionDate,
                ssid = resolvedName,
                deltaBytes = attached.accumulatedBytes,
                sessionStartMs = attached.startMs,
                trafficTimestampMs = trafficEndMs
            )
        }

        mergeUnknownIfMatchesLocked(
            date = attached.sessionDate,
            resolvedName = resolvedName,
            routerSignature = attached.routerSignature
        )

        val prevManual = checkpointStore.readManualSessionState()
        checkpointStore.writeManualSessionState(
            prevManual.copy(
                currentSessionNetwork = resolvedName,
                currentSessionBytes = attached.accumulatedBytes,
                currentSessionStartMs = attached.startMs,
                isPendingUnassignedSwitch = false
            )
        )
        return attached
    }

    private suspend fun mergeUnknownIfMatchesLocked(
        date: String,
        resolvedName: String,
        routerSignature: String
    ) {
        if (resolvedName.isBlank() || resolvedName == UNKNOWN_WIFI_LABEL || resolvedName == UNASSIGNED_WIFI_LABEL) {
            return
        }
        val unknownRow = dao.getRow(date, UNKNOWN_WIFI_LABEL)
        val savedSig = checkpointStore.getLastUnknownSignatureForDate(date)
        val canMergeUnknown = unknownRow != null && (
            (routerSignature.isNotBlank() && savedSig.isNotBlank() && routerSignature == savedSig) ||
                savedSig.isBlank()
            )
        if (canMergeUnknown) {
            dao.mergeRows(date = date, fromSsid = UNKNOWN_WIFI_LABEL, toSsid = resolvedName)
            checkpointStore.clearLastUnknownSignature()
        }
    }

    private suspend fun resolveNetworkNameLocked(
        routerSignature: String,
        optionalSsid: String?,
        manualNetworks: List<ManualWifiNetwork>,
        hasSsidPermission: Boolean
    ): String? {
        if (manualNetworks.isNotEmpty() || !hasSsidPermission) {
            if (routerSignature.isNotBlank()) {
                val sigMatches = manualNetworks.filter { it.routerSignature == routerSignature }
                if (sigMatches.size == 1) {
                    val matched = sigMatches.first().name
                    val prev = checkpointStore.readManualSessionState()
                    if (prev.selectedNetwork != matched) {
                        checkpointStore.writeManualSessionState(prev.copy(selectedNetwork = matched))
                    }
                    return matched
                }
            }
            if (!optionalSsid.isNullOrBlank()) {
                val directMatch = manualNetworks.firstOrNull { it.name == optionalSsid }?.name
                if (directMatch != null) {
                    if (routerSignature.isNotBlank()) {
                        manualNetworkDao?.updateRouterSignature(directMatch, routerSignature)
                    }
                    return directMatch
                }
            }

            val session = checkpointStore.readManualSessionState()
            val selected = session.selectedNetwork.takeIf { sel ->
                sel.isNotBlank() && manualNetworks.any { it.name == sel }
            }
            if (selected != null) {
                val selectedProfile = manualNetworks.first { it.name == selected }
                val routerDiffers = routerSignature.isNotBlank() && (
                    (selectedProfile.routerSignature.isNotBlank() && routerSignature != selectedProfile.routerSignature) ||
                        (session.lastRouterSignature.isNotBlank() && routerSignature != session.lastRouterSignature)
                    )
                if (routerDiffers) {
                    return null
                }
                if (selectedProfile.routerSignature.isBlank() && routerSignature.isNotBlank()) {
                    manualNetworkDao?.updateRouterSignature(selected, routerSignature)
                }
                return selected
            }
            return null
        }

        return optionalSsid?.takeIf {
            it.isNotBlank() && it != UNKNOWN_WIFI_LABEL && it != UNASSIGNED_WIFI_LABEL
        }
    }

    /**
     * Backwards-compatible state observation method for unit tests.
     * Enforces single non-overlapping open session, last-traffic end times, and no 0.0 MB rows.
     */
    suspend fun onWifiStateObserved(
        connectedWifiSsid: String?,
        counterBytes: Long?,
        accessStatus: WifiSsidAccessStatus = WifiSsidAccessStatus.GRANTED,
        nsmTodayWifiBytes: Long? = null
    ) {
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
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

        val rebootDetected = checkpoint.lastElapsedRealtimeMs > 0L &&
            elapsedMs < checkpoint.lastElapsedRealtimeMs
        val effectiveBaselineBytes = if (rebootDetected) -1L else checkpoint.baselineCounterBytes
        val isMidnightRollover = checkpoint.baselineDate.isNotEmpty() &&
            checkpoint.baselineDate != today

        if (isMidnightRollover) {
            val newActiveSsid = connectedWifiSsid.orEmpty()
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
            val prevOpen = checkpointStore.readOpenSession()
            if (newActiveSsid.isNotBlank()) {
                checkpointStore.writeOpenSession(
                    prevOpen.copy(
                        isOpen = true,
                        sessionDate = today,
                        resolvedName = newActiveSsid,
                        isNamePending = newActiveSsid == UNASSIGNED_WIFI_LABEL,
                        startMs = nowMs,
                        lastSampleMs = nowMs,
                        lastTrafficMs = 0L,
                        lastCounterBytes = counterBytes ?: -1L,
                        accumulatedBytes = 0L
                    )
                )
            } else {
                checkpointStore.clearOpenSession()
            }
            val prevSession = checkpointStore.readManualSessionState()
            checkpointStore.writeManualSessionState(
                prevSession.copy(
                    currentSessionNetwork = newActiveSsid,
                    currentSessionBytes = 0L,
                    currentSessionStartMs = if (newActiveSsid.isNotBlank()) nowMs else 0L
                )
            )
            refreshPublishedSessionStateLocked()
            return
        }

        val prevSsid = checkpoint.activeSsid
        val newSsid = connectedWifiSsid.orEmpty()
        val ssidChanged = newSsid != prevSsid

        var recordedDelta = 0L
        if (prevSsid.isNotBlank() && counterBytes != null) {
            recordedDelta = computeSafeDelta(
                baseline = effectiveBaselineBytes,
                current = counterBytes
            )
            if (recordedDelta > 0L) {
                val prevOpen = checkpointStore.readOpenSession()
                val sessionStart = if (prevOpen.isOpen && prevOpen.startMs > 0L) prevOpen.startMs else nowMs
                dao.recordSessionTraffic(
                    date = today,
                    ssid = prevSsid,
                    deltaBytes = recordedDelta,
                    sessionStartMs = sessionStart,
                    trafficTimestampMs = nowMs
                )
            }
        }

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
                    val prevOpen = checkpointStore.readOpenSession()
                    val sessionStart = if (prevOpen.isOpen && prevOpen.startMs > 0L) prevOpen.startMs else nowMs
                    dao.recordSessionTraffic(
                        date = today,
                        ssid = prevSsid,
                        deltaBytes = extraNsmDelta,
                        sessionStartMs = sessionStart,
                        trafficTimestampMs = nowMs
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

        val currentOpen = checkpointStore.readOpenSession()
        if (ssidChanged) {
            if (newSsid.isNotBlank()) {
                checkpointStore.writeOpenSession(
                    OpenWifiSession(
                        isOpen = true,
                        sessionDate = today,
                        platformNetworkHandle = currentOpen.platformNetworkHandle,
                        routerSignature = currentOpen.routerSignature,
                        resolvedName = if (newSsid == UNASSIGNED_WIFI_LABEL) "" else newSsid,
                        isNamePending = (newSsid == UNASSIGNED_WIFI_LABEL),
                        startMs = nowMs,
                        lastSampleMs = nowMs,
                        lastTrafficMs = 0L,
                        lastCounterBytes = counterBytes ?: -1L,
                        accumulatedBytes = 0L
                    )
                )
            } else {
                checkpointStore.clearOpenSession()
            }
        } else if (newSsid.isNotBlank()) {
            val newTrafficMs = if (recordedDelta > 0L) nowMs else currentOpen.lastTrafficMs
            checkpointStore.writeOpenSession(
                currentOpen.copy(
                    isOpen = true,
                    sessionDate = today,
                    resolvedName = if (newSsid == UNASSIGNED_WIFI_LABEL) "" else newSsid,
                    isNamePending = (newSsid == UNASSIGNED_WIFI_LABEL),
                    startMs = if (currentOpen.startMs > 0L) currentOpen.startMs else nowMs,
                    lastSampleMs = nowMs,
                    lastTrafficMs = newTrafficMs,
                    lastCounterBytes = counterBytes ?: currentOpen.lastCounterBytes,
                    accumulatedBytes = currentOpen.accumulatedBytes + recordedDelta
                )
            )
        }

        if (recordedDelta > 0L && prevSsid.isNotBlank() && !ssidChanged) {
            val session = checkpointStore.readManualSessionState()
            if (session.currentSessionNetwork == prevSsid) {
                checkpointStore.writeManualSessionState(
                    session.copy(currentSessionBytes = session.currentSessionBytes + recordedDelta)
                )
            }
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

        refreshPublishedSessionStateLocked()
    }

    private fun refreshPublishedSessionStateLocked() {
        val open = checkpointStore.readOpenSession()
        _openSessionFlow.value = open
        _activeSsidFlow.value = when {
            !open.isOpen -> null
            open.isNamePending -> UNASSIGNED_WIFI_LABEL
            open.resolvedName.isNotBlank() -> open.resolvedName
            else -> null
        }
        _manualSessionStateFlow.value = checkpointStore.readManualSessionState()
    }

    suspend fun onDeviceBoot() {
        mutex.withLock {
            val open = checkpointStore.readOpenSession()
            if (open.isOpen) {
                val closeAtMs = maxOf(open.startMs, open.lastSampleMs)
                closeOpenSessionLocked(
                    open = open,
                    closeBoundaryMs = closeAtMs,
                    attributeFinalDelta = false,
                    finalCounterBytes = null
                )
            }
            startupRecoveryDone = true
            checkpointStore.resetForBoot()
            refreshPublishedSessionStateLocked()
        }
    }

    suspend fun addManualNetwork(rawName: String): Boolean {
        val trimmed = rawName.trim()
        if (trimmed.isBlank() || trimmed == UNASSIGNED_WIFI_LABEL || trimmed == UNKNOWN_WIFI_LABEL) return false
        return mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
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
        val appCtx = context.applicationContext
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            syncCurrentStateLocked(context = appCtx, capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities)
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
            val open = checkpointStore.readOpenSession()
            if (open.isOpen && open.resolvedName == name) {
                checkpointStore.writeOpenSession(
                    open.copy(resolvedName = "", isNamePending = true)
                )
            }
            refreshPublishedSessionStateLocked()
        }
    }

    suspend fun activateManualNetwork(
        context: Context,
        networkName: String,
        moveCurrentSession: Boolean = false
    ) {
        val trimmed = networkName.trim()
        if (trimmed.isBlank() || trimmed == UNASSIGNED_WIFI_LABEL || trimmed == UNKNOWN_WIFI_LABEL) return

        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            activateManualNetworkLocked(
                context = context.applicationContext,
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
        if (manualNetworkDao?.getByName(trimmedName) == null) {
            manualNetworkDao?.insertOrReplace(
                ManualWifiNetwork(
                    name = trimmedName,
                    createdAtMs = timeProvider(),
                    routerSignature = ""
                )
            )
        }

        // Flush any traffic accumulated so far on the open session before switching
        syncCurrentStateLocked(
            context = context,
            capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities,
            forceNsmQuery = false
        )

        val nowMs = timeProvider()
        val open = checkpointStore.readOpenSession()
        val prevManual = checkpointStore.readManualSessionState()
        val conn = WifiSsidResolver.resolveWifiConnectivityWithoutLocation(
            context = context,
            capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities
        )
        val effectiveSig = open.routerSignature.ifBlank { conn.routerSignature }
        if (effectiveSig.isNotBlank() && (open.isOpen || conn.isWifiConnected)) {
            manualNetworkDao?.updateRouterSignature(trimmedName, effectiveSig)
        }

        if (!open.isOpen) {
            // Wi-Fi is not connected: record selected profile preference without creating an active or 0.0 MB session
            checkpointStore.writeManualSessionState(
                prevManual.copy(
                    selectedNetwork = trimmedName,
                    currentSessionNetwork = "",
                    currentSessionBytes = 0L,
                    currentSessionStartMs = 0L,
                    isPendingUnassignedSwitch = false
                )
            )
            refreshPublishedSessionStateLocked()
            return
        }

        val today = open.sessionDate.ifBlank { localDateStrForMs(nowMs) }
        var movedBytes = 0L

        if (moveCurrentSession && open.accumulatedBytes > 0L) {
            if (open.isNamePending) {
                movedBytes += open.accumulatedBytes
            } else if (open.resolvedName.isNotBlank() && open.resolvedName != trimmedName) {
                movedBytes += dao.moveBytes(
                    date = today,
                    fromSsid = open.resolvedName,
                    toSsid = trimmedName,
                    bytesToMove = open.accumulatedBytes,
                    timestampMs = if (open.lastTrafficMs > 0L) open.lastTrafficMs else nowMs,
                    deleteSourceIfZero = true
                )
            }
        }

        // Also absorb any Unknown / Unassigned bytes from today into the chosen network
        val unassignedRow = dao.getRow(today, UNASSIGNED_WIFI_LABEL)
        if (unassignedRow != null && unassignedRow.bytesUsed > 0L &&
            (prevManual.isPendingUnassignedSwitch || open.isNamePending || moveCurrentSession)
        ) {
            movedBytes += dao.mergeRows(today, UNASSIGNED_WIFI_LABEL, trimmedName)
        }
        val unknownRow = dao.getRow(today, UNKNOWN_WIFI_LABEL)
        if (unknownRow != null && unknownRow.bytesUsed > 0L &&
            (prevManual.isPendingUnassignedSwitch || open.isNamePending || moveCurrentSession)
        ) {
            movedBytes += dao.mergeRows(today, UNKNOWN_WIFI_LABEL, trimmedName)
            checkpointStore.clearLastUnknownSignature()
        }

        if (moveCurrentSession) {
            val updatedOpen = open.copy(
                resolvedName = trimmedName,
                isNamePending = false,
                routerSignature = effectiveSig,
                accumulatedBytes = movedBytes.coerceAtLeast(open.accumulatedBytes)
            )
            if (open.isNamePending && open.accumulatedBytes > 0L) {
                val endMs = if (open.lastTrafficMs > 0L) open.lastTrafficMs else open.startMs
                dao.recordSessionTraffic(
                    date = today,
                    ssid = trimmedName,
                    deltaBytes = open.accumulatedBytes,
                    sessionStartMs = open.startMs,
                    trafficTimestampMs = endMs
                )
            }
            checkpointStore.writeOpenSession(updatedOpen)
            checkpointStore.writeManualSessionState(
                ManualWifiSessionState(
                    selectedNetwork = trimmedName,
                    currentSessionNetwork = trimmedName,
                    currentSessionBytes = updatedOpen.accumulatedBytes,
                    currentSessionStartMs = updatedOpen.startMs,
                    lastNetworkHandle = updatedOpen.platformNetworkHandle,
                    lastRouterSignature = effectiveSig,
                    isPendingUnassignedSwitch = false
                )
            )
        } else if (open.resolvedName == trimmedName && !open.isNamePending) {
            val updatedOpen = open.copy(
                routerSignature = effectiveSig.ifBlank { open.routerSignature }
            )
            checkpointStore.writeOpenSession(updatedOpen)
            checkpointStore.writeManualSessionState(
                ManualWifiSessionState(
                    selectedNetwork = trimmedName,
                    currentSessionNetwork = trimmedName,
                    currentSessionBytes = updatedOpen.accumulatedBytes,
                    currentSessionStartMs = updatedOpen.startMs,
                    lastNetworkHandle = updatedOpen.platformNetworkHandle,
                    lastRouterSignature = updatedOpen.routerSignature,
                    isPendingUnassignedSwitch = false
                )
            )
        } else {
            if (open.isNamePending && open.accumulatedBytes > 0L) {
                val endMs = if (open.lastTrafficMs > 0L) open.lastTrafficMs else open.startMs
                dao.recordSessionTraffic(
                    date = today,
                    ssid = UNKNOWN_WIFI_LABEL,
                    deltaBytes = open.accumulatedBytes,
                    sessionStartMs = open.startMs,
                    trafficTimestampMs = endMs
                )
                if (open.routerSignature.isNotBlank()) {
                    checkpointStore.saveLastUnknownSignature(today, open.routerSignature)
                }
            }
            val newStartMs = nowMs
            val currentCounter = conn.wifiCounterBytes ?: counterProvider() ?: open.lastCounterBytes
            val newOpen = open.copy(
                resolvedName = trimmedName,
                isNamePending = false,
                routerSignature = effectiveSig,
                startMs = newStartMs,
                lastSampleMs = newStartMs,
                lastTrafficMs = 0L,
                lastCounterBytes = currentCounter,
                accumulatedBytes = movedBytes
            )
            checkpointStore.writeOpenSession(newOpen)
            checkpointStore.writeManualSessionState(
                ManualWifiSessionState(
                    selectedNetwork = trimmedName,
                    currentSessionNetwork = trimmedName,
                    currentSessionBytes = movedBytes,
                    currentSessionStartMs = newStartMs,
                    lastNetworkHandle = newOpen.platformNetworkHandle,
                    lastRouterSignature = effectiveSig,
                    isPendingUnassignedSwitch = false
                )
            )
        }

        refreshPublishedSessionStateLocked()
    }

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
            toTrimmed == UNASSIGNED_WIFI_LABEL || toTrimmed == UNKNOWN_WIFI_LABEL ||
            fromTrimmed == toTrimmed || bytesToMove <= 0L
        ) {
            return 0L
        }

        return mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            syncCurrentStateLocked(
                context = context.applicationContext,
                capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities,
                forceNsmQuery = false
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
                deleteSourceIfZero = (fromTrimmed == UNASSIGNED_WIFI_LABEL || fromTrimmed == UNKNOWN_WIFI_LABEL)
            )

            val open = checkpointStore.readOpenSession()
            if (moved > 0L && open.isOpen && open.resolvedName == fromTrimmed) {
                checkpointStore.writeOpenSession(
                    open.copy(accumulatedBytes = (open.accumulatedBytes - moved).coerceAtLeast(0L))
                )
            }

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
                    context = context.applicationContext,
                    trimmedName = toTrimmed,
                    moveCurrentSession = false
                )
            } else {
                refreshPublishedSessionStateLocked()
            }
            moved
        }
    }

    suspend fun assignEarlierTodayTo(
        context: Context,
        toNetworkName: String,
        bytesToAssign: Long,
        activateTargetAfterAssign: Boolean = false
    ) {
        val trimmed = toNetworkName.trim()
        if (trimmed.isBlank() || trimmed == UNASSIGNED_WIFI_LABEL || trimmed == UNKNOWN_WIFI_LABEL || bytesToAssign <= 0L) return

        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            syncCurrentStateLocked(
                context = context.applicationContext,
                capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities,
                forceNsmQuery = false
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

            if (activateTargetAfterAssign) {
                activateManualNetworkLocked(
                    context = context.applicationContext,
                    trimmedName = trimmed,
                    moveCurrentSession = false
                )
            } else {
                refreshPublishedSessionStateLocked()
            }
        }
    }

    suspend fun pauseManualTracking(context: Context) {
        val appCtx = context.applicationContext
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            syncCurrentStateLocked(context = appCtx, capabilitiesOverride = WifiBackgroundTracker.latestWifiCapabilities)
            val open = checkpointStore.readOpenSession()
            if (open.isOpen) {
                val closeAt = if (open.lastTrafficMs > 0L) open.lastTrafficMs else open.startMs
                closeOpenSessionLocked(
                    open = open,
                    closeBoundaryMs = closeAt,
                    attributeFinalDelta = false,
                    finalCounterBytes = null
                )
            }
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
            refreshPublishedSessionStateLocked()
        }
    }

    suspend fun assignUnassignedTo(context: Context, networkName: String) {
        activateManualNetwork(context = context, networkName = networkName, moveCurrentSession = true)
    }

    suspend fun dismissUnassignedSwitchPrompt(context: Context) {
        mutex.withLock {
            val prev = checkpointStore.readManualSessionState()
            checkpointStore.writeManualSessionState(prev.copy(isPendingUnassignedSwitch = false))
            refreshPublishedSessionStateLocked()
        }
    }

    suspend fun syncCurrentState(
        context: Context,
        capabilitiesOverride: android.net.NetworkCapabilities? = null,
        @Suppress("UNUSED_PARAMETER") forceNsmQuery: Boolean = false
    ) {
        val appCtx = context.applicationContext
        mutex.withLock {
            recoverUnclosedSessionIfNeededLocked()
            syncCurrentStateLocked(appCtx, capabilitiesOverride, forceNsmQuery)
        }
    }

    private suspend fun syncCurrentStateLocked(
        context: Context,
        capabilitiesOverride: android.net.NetworkCapabilities? = null,
        @Suppress("UNUSED_PARAMETER") forceNsmQuery: Boolean = false
    ) {
        val hasPerm = WifiSsidResolver.hasSsidPermission(context)
        val manualNetworks = manualNetworkDao?.getAll().orEmpty()
        _accessStatusFlow.value = if (manualNetworks.isNotEmpty() || hasPerm) {
            WifiSsidAccessStatus.GRANTED
        } else if (!WifiSsidResolver.isLocationServiceEnabled(context)) {
            WifiSsidAccessStatus.LOCATION_SERVICES_DISABLED
        } else {
            WifiSsidAccessStatus.PERMISSION_DENIED
        }

        val open = checkpointStore.readOpenSession()
        if (!open.isOpen) {
            // Requirement 1: Never infer session start/end from periodic sampling.
            refreshPublishedSessionStateLocked()
            return
        }

        val conn = WifiSsidResolver.resolveWifiConnectivityWithoutLocation(
            context = context,
            capabilitiesOverride = capabilitiesOverride
        )
        val optionalSsid = if (hasPerm) {
            conn.optionalSsid ?: WifiSsidResolver.extractSsidFromCapabilities(capabilitiesOverride)
        } else {
            null
        }

        sampleOpenSessionLocked(
            counterBytes = conn.wifiCounterBytes,
            nowMs = timeProvider(),
            optionalSsid = optionalSsid,
            routerSignatureOverride = conn.routerSignature,
            manualNetworks = manualNetworks,
            hasSsidPermission = hasPerm
        )
    }

    companion object {
        const val INACTIVITY_TIMEOUT_MS = 10L * 60_000L
        const val UNASSIGNED_WIFI_LABEL = "__orbit_unassigned_wifi__"
        const val UNKNOWN_WIFI_LABEL = "Unknown"

        private val _activeSsidFlow = MutableStateFlow<String?>(null)
        val activeSsidFlow: StateFlow<String?> = _activeSsidFlow.asStateFlow()

        private val _openSessionFlow = MutableStateFlow(OpenWifiSession())
        val openSessionFlow: StateFlow<OpenWifiSession> = _openSessionFlow.asStateFlow()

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

        fun computeSafeDelta(baseline: Long, current: Long): Long {
            if (baseline < 0L || current < 0L) return 0L
            return if (current >= baseline) current - baseline else 0L
        }
    }
}
