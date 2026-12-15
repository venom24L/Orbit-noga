package com.example.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Process
import android.os.SystemClock
import com.example.WifiMonitorManager
import java.time.LocalDate

/**
 * Tracks real-time byte deltas strictly for Orbit's own UID (Process.myUid()) using
 * kernel-accurate TrafficStats.getUidRxBytes/TxBytes and reconciles 1:1 with Android's
 * NetworkStatsManager buckets.
 *
 * Other apps are intentionally NOT guessed from device-wide TrafficStats or foreground
 * window heuristics, because background downloads (e.g. downloaders or updates running
 * while the user is on a Phone Call or Home Launcher) would otherwise be falsely blamed
 * on whichever app happens to be on screen. All other apps rely strictly on Android's
 * per-UID kernel accounting in NetworkStatsManager.
 */
object AppLiveTrafficTracker {

    private const val PREFS_NAME = "orbit_app_live_traffic_prefs"
    private const val KEY_TRACKER_VERSION = "tracker_version"
    private const val CURRENT_TRACKER_VERSION = 2

    private const val KEY_DATE = "track_date"
    private const val KEY_ELAPSED_MS = "last_elapsed_ms"
    private const val KEY_OWN_UID_BOOT = "last_own_uid_boot"
    private const val KEY_OWN_LAST_NSM_WIFI = "own_last_nsm_wifi"
    private const val KEY_OWN_LAST_NSM_MOBILE = "own_last_nsm_mobile"
    private const val KEY_OWN_PENDING_WIFI = "own_pending_wifi"
    private const val KEY_OWN_PENDING_MOBILE = "own_pending_mobile"

    private val lock = Any()

    fun sampleOwnTraffic(context: Context) {
        synchronized(lock) {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val todayStr = LocalDate.now().toString()
            val nowElapsed = SystemClock.elapsedRealtime()

            // Clear legacy v1 prefs that stored foreground-guessed entries for other apps
            if (prefs.getInt(KEY_TRACKER_VERSION, 1) != CURRENT_TRACKER_VERSION) {
                prefs.edit().clear()
                    .putInt(KEY_TRACKER_VERSION, CURRENT_TRACKER_VERSION)
                    .apply()
            }

            val myUid = Process.myUid()
            val ownRx = TrafficStats.getUidRxBytes(myUid)
            val ownTx = TrafficStats.getUidTxBytes(myUid)
            val currentOwnUidBoot = if (ownRx >= 0L && ownTx >= 0L) ownRx + ownTx else -1L
            if (currentOwnUidBoot < 0L) return

            val savedDate = prefs.getString(KEY_DATE, "") ?: ""
            val lastElapsed = prefs.getLong(KEY_ELAPSED_MS, 0L)
            val rebooted = lastElapsed > 0L && nowElapsed < lastElapsed

            if (savedDate != todayStr) {
                prefs.edit()
                    .putInt(KEY_TRACKER_VERSION, CURRENT_TRACKER_VERSION)
                    .putString(KEY_DATE, todayStr)
                    .putLong(KEY_ELAPSED_MS, nowElapsed)
                    .putLong(KEY_OWN_UID_BOOT, currentOwnUidBoot)
                    .putLong(KEY_OWN_LAST_NSM_WIFI, 0L)
                    .putLong(KEY_OWN_LAST_NSM_MOBILE, 0L)
                    .putLong(KEY_OWN_PENDING_WIFI, 0L)
                    .putLong(KEY_OWN_PENDING_MOBILE, 0L)
                    .apply()
                return
            }

            val prevOwnUidBoot = prefs.getLong(KEY_OWN_UID_BOOT, -1L)
            if (rebooted || prevOwnUidBoot < 0L || currentOwnUidBoot < prevOwnUidBoot) {
                prefs.edit()
                    .putLong(KEY_ELAPSED_MS, nowElapsed)
                    .putLong(KEY_OWN_UID_BOOT, currentOwnUidBoot)
                    .apply()
                return
            }

            val deltaOwn = currentOwnUidBoot - prevOwnUidBoot
            val editor = prefs.edit()
                .putLong(KEY_ELAPSED_MS, nowElapsed)
                .putLong(KEY_OWN_UID_BOOT, currentOwnUidBoot)

            if (deltaOwn > 0L && WifiMonitorManager.hasUsageStatsPermission(appCtx)) {
                when (currentTransport(appCtx)) {
                    TransportKind.WIFI -> {
                        val updated = prefs.getLong(KEY_OWN_PENDING_WIFI, 0L).coerceAtLeast(0L) + deltaOwn
                        editor.putLong(KEY_OWN_PENDING_WIFI, updated)
                    }
                    TransportKind.MOBILE -> {
                        val updated = prefs.getLong(KEY_OWN_PENDING_MOBILE, 0L).coerceAtLeast(0L) + deltaOwn
                        editor.putLong(KEY_OWN_PENDING_MOBILE, updated)
                    }
                    TransportKind.NONE -> Unit
                }
            }
            editor.apply()
        }
    }

    /**
     * Returns authoritative NetworkStatsManager per-UID totals, reconciling only Orbit's
     * own UID with any unflushed live socket delta. All other UIDs reflect exact OS accounting.
     */
    fun reconcileAndMerge(
        context: Context,
        nsmWifiByUid: Map<Int, Long>,
        nsmMobileByUid: Map<Int, Long>
    ): Pair<Map<Int, Long>, Map<Int, Long>> {
        synchronized(lock) {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val todayStr = LocalDate.now().toString()

            if (prefs.getInt(KEY_TRACKER_VERSION, 1) != CURRENT_TRACKER_VERSION) {
                prefs.edit().clear()
                    .putInt(KEY_TRACKER_VERSION, CURRENT_TRACKER_VERSION)
                    .putString(KEY_DATE, todayStr)
                    .apply()
            }

            val savedDate = prefs.getString(KEY_DATE, "") ?: ""
            val myUid = Process.myUid()
            val mergedWifi = HashMap(nsmWifiByUid)
            val mergedMobile = HashMap(nsmMobileByUid)

            if (savedDate != todayStr) {
                prefs.edit()
                    .putInt(KEY_TRACKER_VERSION, CURRENT_TRACKER_VERSION)
                    .putString(KEY_DATE, todayStr)
                    .putLong(KEY_OWN_LAST_NSM_WIFI, 0L)
                    .putLong(KEY_OWN_LAST_NSM_MOBILE, 0L)
                    .putLong(KEY_OWN_PENDING_WIFI, 0L)
                    .putLong(KEY_OWN_PENDING_MOBILE, 0L)
                    .apply()
            }

            var lastNsmWifi = prefs.getLong(KEY_OWN_LAST_NSM_WIFI, 0L).coerceAtLeast(0L)
            var lastNsmMobile = prefs.getLong(KEY_OWN_LAST_NSM_MOBILE, 0L).coerceAtLeast(0L)
            var pendingWifi = prefs.getLong(KEY_OWN_PENDING_WIFI, 0L).coerceAtLeast(0L)
            var pendingMobile = prefs.getLong(KEY_OWN_PENDING_MOBILE, 0L).coerceAtLeast(0L)

            val currentNsmWifi = (nsmWifiByUid[myUid] ?: 0L).coerceAtLeast(0L)
            val currentNsmMobile = (nsmMobileByUid[myUid] ?: 0L).coerceAtLeast(0L)
            var modified = false

            if (currentNsmWifi > lastNsmWifi) {
                val flushed = currentNsmWifi - lastNsmWifi
                pendingWifi = (pendingWifi - flushed).coerceAtLeast(0L)
                lastNsmWifi = currentNsmWifi
                modified = true
            }
            if (currentNsmMobile > lastNsmMobile) {
                val flushed = currentNsmMobile - lastNsmMobile
                pendingMobile = (pendingMobile - flushed).coerceAtLeast(0L)
                lastNsmMobile = currentNsmMobile
                modified = true
            }

            if (modified) {
                prefs.edit()
                    .putString(KEY_DATE, todayStr)
                    .putLong(KEY_OWN_LAST_NSM_WIFI, lastNsmWifi)
                    .putLong(KEY_OWN_LAST_NSM_MOBILE, lastNsmMobile)
                    .putLong(KEY_OWN_PENDING_WIFI, pendingWifi)
                    .putLong(KEY_OWN_PENDING_MOBILE, pendingMobile)
                    .apply()
            }

            val ownTotalWifi = maxOf(currentNsmWifi, lastNsmWifi) + pendingWifi
            val ownTotalMobile = maxOf(currentNsmMobile, lastNsmMobile) + pendingMobile
            if (ownTotalWifi > 0L) mergedWifi[myUid] = ownTotalWifi
            if (ownTotalMobile > 0L) mergedMobile[myUid] = ownTotalMobile

            return Pair(mergedWifi, mergedMobile)
        }
    }

    private enum class TransportKind { WIFI, MOBILE, NONE }

    private fun currentTransport(context: Context): TransportKind {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            when {
                caps == null -> TransportKind.NONE
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> TransportKind.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> TransportKind.MOBILE
                else -> TransportKind.NONE
            }
        } catch (_: Throwable) {
            TransportKind.NONE
        }
    }
}
