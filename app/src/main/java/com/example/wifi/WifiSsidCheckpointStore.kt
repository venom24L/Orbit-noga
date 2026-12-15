package com.example.wifi

import android.content.Context

data class WifiBaselineCheckpoint(
    val baselineDate: String = "",
    val baselineCounterBytes: Long = -1L,
    val activeSsid: String = "",
    val lastElapsedRealtimeMs: Long = 0L,
    val nsmAnchorTodayBytes: Long = -1L,
    val trackedAtNsmAnchorBytes: Long = 0L
)

data class ManualWifiSessionState(
    val selectedNetwork: String = "",
    val currentSessionNetwork: String = "",
    val currentSessionBytes: Long = 0L,
    val currentSessionStartMs: Long = 0L,
    val lastNetworkHandle: String = "",
    val lastRouterSignature: String = "",
    val isPendingUnassignedSwitch: Boolean = false
)

data class OpenWifiSession(
    val isOpen: Boolean = false,
    val sessionDate: String = "",
    val platformNetworkHandle: String = "",
    val routerSignature: String = "",
    val resolvedName: String = "",
    val isNamePending: Boolean = false,
    val startMs: Long = 0L,
    val lastSampleMs: Long = 0L,
    val lastTrafficMs: Long = 0L,
    val lastCounterBytes: Long = -1L,
    val accumulatedBytes: Long = 0L
)

class WifiSsidCheckpointStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun readCheckpoint(): WifiBaselineCheckpoint {
        return WifiBaselineCheckpoint(
            baselineDate = prefs.getString(KEY_BASELINE_DATE, "") ?: "",
            baselineCounterBytes = prefs.getLong(KEY_BASELINE_COUNTER_BYTES, -1L),
            activeSsid = prefs.getString(KEY_ACTIVE_SSID, "") ?: "",
            lastElapsedRealtimeMs = prefs.getLong(KEY_LAST_ELAPSED_REALTIME_MS, 0L),
            nsmAnchorTodayBytes = prefs.getLong(KEY_NSM_ANCHOR_TODAY_BYTES, -1L),
            trackedAtNsmAnchorBytes = prefs.getLong(KEY_TRACKED_AT_NSM_ANCHOR_BYTES, 0L)
        )
    }

    fun writeCheckpoint(checkpoint: WifiBaselineCheckpoint) {
        prefs.edit()
            .putString(KEY_BASELINE_DATE, checkpoint.baselineDate)
            .putLong(KEY_BASELINE_COUNTER_BYTES, checkpoint.baselineCounterBytes)
            .putString(KEY_ACTIVE_SSID, checkpoint.activeSsid)
            .putLong(KEY_LAST_ELAPSED_REALTIME_MS, checkpoint.lastElapsedRealtimeMs)
            .putLong(KEY_NSM_ANCHOR_TODAY_BYTES, checkpoint.nsmAnchorTodayBytes)
            .putLong(KEY_TRACKED_AT_NSM_ANCHOR_BYTES, checkpoint.trackedAtNsmAnchorBytes)
            .commit()
    }

    fun readOpenSession(): OpenWifiSession {
        return OpenWifiSession(
            isOpen = prefs.getBoolean(KEY_OPEN_IS_OPEN, false),
            sessionDate = prefs.getString(KEY_OPEN_DATE, "") ?: "",
            platformNetworkHandle = prefs.getString(KEY_OPEN_NET_HANDLE, "") ?: "",
            routerSignature = prefs.getString(KEY_OPEN_ROUTER_SIG, "") ?: "",
            resolvedName = prefs.getString(KEY_OPEN_RESOLVED_NAME, "") ?: "",
            isNamePending = prefs.getBoolean(KEY_OPEN_NAME_PENDING, false),
            startMs = prefs.getLong(KEY_OPEN_START_MS, 0L),
            lastSampleMs = prefs.getLong(KEY_OPEN_LAST_SAMPLE_MS, 0L),
            lastTrafficMs = prefs.getLong(KEY_OPEN_LAST_TRAFFIC_MS, 0L),
            lastCounterBytes = prefs.getLong(KEY_OPEN_LAST_COUNTER_BYTES, -1L),
            accumulatedBytes = prefs.getLong(KEY_OPEN_ACCUMULATED_BYTES, 0L)
        )
    }

    fun writeOpenSession(session: OpenWifiSession) {
        prefs.edit()
            .putBoolean(KEY_OPEN_IS_OPEN, session.isOpen)
            .putString(KEY_OPEN_DATE, session.sessionDate)
            .putString(KEY_OPEN_NET_HANDLE, session.platformNetworkHandle)
            .putString(KEY_OPEN_ROUTER_SIG, session.routerSignature)
            .putString(KEY_OPEN_RESOLVED_NAME, session.resolvedName)
            .putBoolean(KEY_OPEN_NAME_PENDING, session.isNamePending)
            .putLong(KEY_OPEN_START_MS, session.startMs)
            .putLong(KEY_OPEN_LAST_SAMPLE_MS, session.lastSampleMs)
            .putLong(KEY_OPEN_LAST_TRAFFIC_MS, session.lastTrafficMs)
            .putLong(KEY_OPEN_LAST_COUNTER_BYTES, session.lastCounterBytes)
            .putLong(KEY_OPEN_ACCUMULATED_BYTES, session.accumulatedBytes.coerceAtLeast(0L))
            .commit()
    }

    fun clearOpenSession() {
        writeOpenSession(OpenWifiSession(isOpen = false))
    }

    fun saveLastUnknownSignature(date: String, routerSignature: String) {
        if (date.isBlank() || routerSignature.isBlank()) return
        prefs.edit()
            .putString(KEY_LAST_UNKNOWN_DATE, date)
            .putString(KEY_LAST_UNKNOWN_SIG, routerSignature)
            .commit()
    }

    fun getLastUnknownSignatureForDate(date: String): String {
        val savedDate = prefs.getString(KEY_LAST_UNKNOWN_DATE, "") ?: ""
        return if (savedDate == date) prefs.getString(KEY_LAST_UNKNOWN_SIG, "") ?: "" else ""
    }

    fun clearLastUnknownSignature() {
        prefs.edit()
            .remove(KEY_LAST_UNKNOWN_DATE)
            .remove(KEY_LAST_UNKNOWN_SIG)
            .commit()
    }

    fun readManualSessionState(): ManualWifiSessionState {
        return ManualWifiSessionState(
            selectedNetwork = prefs.getString(KEY_MANUAL_SELECTED_NETWORK, "") ?: "",
            currentSessionNetwork = prefs.getString(KEY_SESSION_NETWORK, "") ?: "",
            currentSessionBytes = prefs.getLong(KEY_SESSION_BYTES, 0L),
            currentSessionStartMs = prefs.getLong(KEY_SESSION_START_MS, 0L),
            lastNetworkHandle = prefs.getString(KEY_LAST_NETWORK_HANDLE, "") ?: "",
            lastRouterSignature = prefs.getString(KEY_LAST_ROUTER_SIG, "") ?: "",
            isPendingUnassignedSwitch = prefs.getBoolean(KEY_PENDING_UNASSIGNED, false)
        )
    }

    fun writeManualSessionState(state: ManualWifiSessionState) {
        prefs.edit()
            .putString(KEY_MANUAL_SELECTED_NETWORK, state.selectedNetwork)
            .putString(KEY_SESSION_NETWORK, state.currentSessionNetwork)
            .putLong(KEY_SESSION_BYTES, state.currentSessionBytes.coerceAtLeast(0L))
            .putLong(KEY_SESSION_START_MS, state.currentSessionStartMs)
            .putString(KEY_LAST_NETWORK_HANDLE, state.lastNetworkHandle)
            .putString(KEY_LAST_ROUTER_SIG, state.lastRouterSignature)
            .putBoolean(KEY_PENDING_UNASSIGNED, state.isPendingUnassignedSwitch)
            .commit()
    }

    fun resetForBoot() {
        prefs.edit()
            .putLong(KEY_BASELINE_COUNTER_BYTES, -1L)
            .putString(KEY_ACTIVE_SSID, "")
            .putLong(KEY_LAST_ELAPSED_REALTIME_MS, 0L)
            .putString(KEY_LAST_NETWORK_HANDLE, "")
            .putLong(KEY_OPEN_LAST_COUNTER_BYTES, -1L)
            .remove(KEY_LAST_NETWORK_ID)
            .remove(KEY_LAST_RESOLVED_SSID)
            .commit()
    }

    fun saveLastResolvedNetworkSsid(networkId: String, ssid: String) {
        if (networkId.isBlank() || ssid.isBlank()) return
        prefs.edit()
            .putString(KEY_LAST_NETWORK_ID, networkId)
            .putString(KEY_LAST_RESOLVED_SSID, ssid)
            .apply()
    }

    fun getResolvedSsidForNetwork(networkId: String): String? {
        if (networkId.isBlank()) return null
        val savedNetId = prefs.getString(KEY_LAST_NETWORK_ID, "") ?: ""
        val savedSsid = prefs.getString(KEY_LAST_RESOLVED_SSID, "") ?: ""
        return if (savedNetId == networkId && savedSsid.isNotBlank()) savedSsid else null
    }

    fun clearLastResolvedNetworkSsid() {
        if (prefs.contains(KEY_LAST_NETWORK_ID) || prefs.contains(KEY_LAST_RESOLVED_SSID)) {
            prefs.edit()
                .remove(KEY_LAST_NETWORK_ID)
                .remove(KEY_LAST_RESOLVED_SSID)
                .apply()
        }
    }

    fun isTrackerEnabled(): Boolean {
        return prefs.getBoolean(KEY_TRACKER_ENABLED, true)
    }

    fun setTrackerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TRACKER_ENABLED, enabled).apply()
    }

    fun hasRequestedSsidPermission(): Boolean {
        return prefs.getBoolean(KEY_SSID_PERM_REQUESTED, false)
    }

    fun markSsidPermissionRequested() {
        prefs.edit().putBoolean(KEY_SSID_PERM_REQUESTED, true).apply()
    }

    companion object {
        private const val PREFS_NAME = "orbit_wifi_ssid_tracker_prefs"
        private const val KEY_BASELINE_DATE = "baseline_date"
        private const val KEY_BASELINE_COUNTER_BYTES = "baseline_counter_bytes"
        private const val KEY_ACTIVE_SSID = "active_ssid"
        private const val KEY_LAST_ELAPSED_REALTIME_MS = "last_elapsed_realtime_ms"
        private const val KEY_NSM_ANCHOR_TODAY_BYTES = "nsm_anchor_today_bytes"
        private const val KEY_TRACKED_AT_NSM_ANCHOR_BYTES = "tracked_at_nsm_anchor_bytes"
        private const val KEY_LAST_NETWORK_ID = "last_network_id"
        private const val KEY_LAST_RESOLVED_SSID = "last_resolved_ssid"
        private const val KEY_TRACKER_ENABLED = "tracker_enabled"
        private const val KEY_SSID_PERM_REQUESTED = "ssid_perm_requested"

        private const val KEY_OPEN_IS_OPEN = "open_session_is_open"
        private const val KEY_OPEN_DATE = "open_session_date"
        private const val KEY_OPEN_NET_HANDLE = "open_session_net_handle"
        private const val KEY_OPEN_ROUTER_SIG = "open_session_router_sig"
        private const val KEY_OPEN_RESOLVED_NAME = "open_session_resolved_name"
        private const val KEY_OPEN_NAME_PENDING = "open_session_name_pending"
        private const val KEY_OPEN_START_MS = "open_session_start_ms"
        private const val KEY_OPEN_LAST_SAMPLE_MS = "open_session_last_sample_ms"
        private const val KEY_OPEN_LAST_TRAFFIC_MS = "open_session_last_traffic_ms"
        private const val KEY_OPEN_LAST_COUNTER_BYTES = "open_session_last_counter_bytes"
        private const val KEY_OPEN_ACCUMULATED_BYTES = "open_session_accumulated_bytes"

        private const val KEY_LAST_UNKNOWN_DATE = "last_unknown_date"
        private const val KEY_LAST_UNKNOWN_SIG = "last_unknown_sig"

        private const val KEY_MANUAL_SELECTED_NETWORK = "manual_selected_network"
        private const val KEY_SESSION_NETWORK = "manual_session_network"
        private const val KEY_SESSION_BYTES = "manual_session_bytes"
        private const val KEY_SESSION_START_MS = "manual_session_start_ms"
        private const val KEY_LAST_NETWORK_HANDLE = "manual_last_network_handle"
        private const val KEY_LAST_ROUTER_SIG = "manual_last_router_sig"
        private const val KEY_PENDING_UNASSIGNED = "manual_pending_unassigned"
    }
}
