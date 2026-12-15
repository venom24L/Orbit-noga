package com.example.wifi

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import com.example.WifiMonitorManager
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Tracks real-time per-app internet usage deltas (Wi-Fi & Mobile) locally per day
 * and reconciles seamlessly with Android's NetworkStatsManager buckets.
 *
 * Why this is needed:
 * Android's NetworkStatsManager batches and flushes per-UID counters only periodically
 * (often 15-30+ minutes). This tracker captures active foreground app TrafficStats deltas
 * immediately and deducts them 1:1 whenever NetworkStatsManager catches up, so there is
 * zero double-counting and live usage shows up right away without Location permission.
 */
object AppLiveTrafficTracker {

    private const val PREFS_NAME = "orbit_app_live_traffic_prefs"
    private const val KEY_DATE = "track_date"
    private const val KEY_ELAPSED_MS = "last_elapsed_ms"
    private const val KEY_TOTAL_RX = "last_total_rx"
    private const val KEY_TOTAL_TX = "last_total_tx"
    private const val KEY_MOBILE_RX = "last_mobile_rx"
    private const val KEY_MOBILE_TX = "last_mobile_tx"
    private const val KEY_OWN_UID_BOOT = "last_own_uid_boot"
    private const val KEY_UID_ENTRIES = "uid_entries_json"

    private data class UidLiveRecord(
        val uid: Int,
        var packageName: String = "",
        var lastNsmWifi: Long = 0L,
        var lastNsmMobile: Long = 0L,
        var livePendingWifi: Long = 0L,
        var livePendingMobile: Long = 0L
    )

    private val lock = Any()

    fun sampleForegroundTraffic(context: Context) {
        synchronized(lock) {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val todayStr = LocalDate.now().toString()
            val savedDate = prefs.getString(KEY_DATE, "") ?: ""
            val nowElapsed = SystemClock.elapsedRealtime()

            val totalRx = TrafficStats.getTotalRxBytes()
            val totalTx = TrafficStats.getTotalTxBytes()
            val mobileRx = TrafficStats.getMobileRxBytes()
            val mobileTx = TrafficStats.getMobileTxBytes()
            val ownUidRx = TrafficStats.getUidRxBytes(Process.myUid())
            val ownUidTx = TrafficStats.getUidTxBytes(Process.myUid())
            val currentOwnUidBoot = if (ownUidRx >= 0L && ownUidTx >= 0L) ownUidRx + ownUidTx else -1L

            if (totalRx < 0L || totalTx < 0L) return

            val lastElapsed = prefs.getLong(KEY_ELAPSED_MS, 0L)
            val rebooted = lastElapsed > 0L && nowElapsed < lastElapsed

            if (savedDate != todayStr) {
                prefs.edit()
                    .putString(KEY_DATE, todayStr)
                    .putLong(KEY_ELAPSED_MS, nowElapsed)
                    .putLong(KEY_TOTAL_RX, totalRx)
                    .putLong(KEY_TOTAL_TX, totalTx)
                    .putLong(KEY_MOBILE_RX, mobileRx)
                    .putLong(KEY_MOBILE_TX, mobileTx)
                    .putLong(KEY_OWN_UID_BOOT, currentOwnUidBoot)
                    .putString(KEY_UID_ENTRIES, "[]")
                    .apply()
                return
            }

            val prevTotalRx = prefs.getLong(KEY_TOTAL_RX, -1L)
            val prevTotalTx = prefs.getLong(KEY_TOTAL_TX, -1L)
            val prevMobileRx = prefs.getLong(KEY_MOBILE_RX, -1L)
            val prevMobileTx = prefs.getLong(KEY_MOBILE_TX, -1L)
            val prevOwnUidBoot = prefs.getLong(KEY_OWN_UID_BOOT, -1L)

            if (rebooted || prevTotalRx < 0L || prevTotalTx < 0L || totalRx < prevTotalRx || totalTx < prevTotalTx) {
                prefs.edit()
                    .putLong(KEY_ELAPSED_MS, nowElapsed)
                    .putLong(KEY_TOTAL_RX, totalRx)
                    .putLong(KEY_TOTAL_TX, totalTx)
                    .putLong(KEY_MOBILE_RX, mobileRx)
                    .putLong(KEY_MOBILE_TX, mobileTx)
                    .putLong(KEY_OWN_UID_BOOT, currentOwnUidBoot)
                    .apply()
                return
            }

            val deltaTotalRx = (totalRx - prevTotalRx).coerceAtLeast(0L)
            val deltaTotalTx = (totalTx - prevTotalTx).coerceAtLeast(0L)
            val deltaMobileRx = if (mobileRx >= 0L && prevMobileRx >= 0L && mobileRx >= prevMobileRx) {
                mobileRx - prevMobileRx
            } else {
                0L
            }
            val deltaMobileTx = if (mobileTx >= 0L && prevMobileTx >= 0L && mobileTx >= prevMobileTx) {
                mobileTx - prevMobileTx
            } else {
                0L
            }
            val deltaWifi = ((deltaTotalRx - deltaMobileRx).coerceAtLeast(0L)) +
                ((deltaTotalTx - deltaMobileTx).coerceAtLeast(0L))
            val deltaMobile = deltaMobileRx + deltaMobileTx

            val deltaOwnUid = if (currentOwnUidBoot >= 0L && prevOwnUidBoot >= 0L && currentOwnUidBoot >= prevOwnUidBoot) {
                currentOwnUidBoot - prevOwnUidBoot
            } else {
                0L
            }

            val hasUsagePerm = WifiMonitorManager.hasUsageStatsPermission(appCtx)
            val records = loadRecordsLocked(prefs)
            var recordsModified = false

            if (deltaOwnUid > 0L && hasUsagePerm) {
                val ownTransport = currentTransport(appCtx)
                val ownRec = records.getOrPut(Process.myUid()) {
                    UidLiveRecord(uid = Process.myUid(), packageName = appCtx.packageName)
                }
                if (ownTransport == TransportKind.MOBILE) {
                    ownRec.livePendingMobile += deltaOwnUid
                    recordsModified = true
                } else if (ownTransport == TransportKind.WIFI) {
                    ownRec.livePendingWifi += deltaOwnUid
                    recordsModified = true
                }
            }

            // Attribute external foreground app traffic delta only while screen is interactive
            val nonOwnWifi = (deltaWifi - (if (currentTransport(appCtx) == TransportKind.WIFI) deltaOwnUid else 0L)).coerceAtLeast(0L)
            val nonOwnMobile = (deltaMobile - (if (currentTransport(appCtx) == TransportKind.MOBILE) deltaOwnUid else 0L)).coerceAtLeast(0L)

            if (hasUsagePerm && (nonOwnWifi > 0L || nonOwnMobile > 0L)) {
                val powerManager = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
                val isInteractive = powerManager?.isInteractive ?: true
                if (isInteractive) {
                    val fgPackage = resolveForegroundPackage(appCtx)
                    if (!fgPackage.isNullOrBlank() && fgPackage != appCtx.packageName) {
                        val fgUid = resolveUidForPackage(appCtx, fgPackage)
                        if (fgUid != null && fgUid > 0) {
                            val rec = records.getOrPut(fgUid) {
                                UidLiveRecord(uid = fgUid, packageName = fgPackage)
                            }
                            if (rec.packageName.isBlank()) rec.packageName = fgPackage
                            rec.livePendingWifi += nonOwnWifi
                            rec.livePendingMobile += nonOwnMobile
                            recordsModified = true
                        }
                    }
                }
            }

            val editor = prefs.edit()
                .putLong(KEY_ELAPSED_MS, nowElapsed)
                .putLong(KEY_TOTAL_RX, totalRx)
                .putLong(KEY_TOTAL_TX, totalTx)
                .putLong(KEY_MOBILE_RX, mobileRx)
                .putLong(KEY_MOBILE_TX, mobileTx)
                .putLong(KEY_OWN_UID_BOOT, currentOwnUidBoot)
            if (recordsModified) {
                editor.putString(KEY_UID_ENTRIES, serializeRecordsLocked(records))
            }
            editor.apply()
        }
    }

    /**
     * Reconciles authoritative NetworkStatsManager per-UID totals with live pending deltas.
     * Whenever NSM flushes new bytes for a UID, those flushed bytes are deducted 1:1 from
     * livePending so totals never double-count.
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
            val savedDate = prefs.getString(KEY_DATE, "") ?: ""

            val records = if (savedDate == todayStr) {
                loadRecordsLocked(prefs)
            } else {
                mutableMapOf()
            }

            val allUids = HashSet<Int>(nsmWifiByUid.size + nsmMobileByUid.size + records.size).apply {
                addAll(nsmWifiByUid.keys)
                addAll(nsmMobileByUid.keys)
                addAll(records.keys)
            }

            val mergedWifi = HashMap<Int, Long>(allUids.size)
            val mergedMobile = HashMap<Int, Long>(allUids.size)
            var modified = savedDate != todayStr

            for (uid in allUids) {
                val nsmWifi = nsmWifiByUid[uid] ?: 0L
                val nsmMobile = nsmMobileByUid[uid] ?: 0L
                val rec = records[uid] ?: UidLiveRecord(uid = uid).also { records[uid] = it }

                if (nsmWifi > rec.lastNsmWifi) {
                    val flushed = nsmWifi - rec.lastNsmWifi
                    rec.livePendingWifi = (rec.livePendingWifi - flushed).coerceAtLeast(0L)
                    rec.lastNsmWifi = nsmWifi
                    modified = true
                }
                if (nsmMobile > rec.lastNsmMobile) {
                    val flushed = nsmMobile - rec.lastNsmMobile
                    rec.livePendingMobile = (rec.livePendingMobile - flushed).coerceAtLeast(0L)
                    rec.lastNsmMobile = nsmMobile
                    modified = true
                }

                val totalWifi = maxOf(nsmWifi, rec.lastNsmWifi) + rec.livePendingWifi
                val totalMobile = maxOf(nsmMobile, rec.lastNsmMobile) + rec.livePendingMobile
                if (totalWifi > 0L) mergedWifi[uid] = totalWifi
                if (totalMobile > 0L) mergedMobile[uid] = totalMobile
            }

            if (modified) {
                prefs.edit()
                    .putString(KEY_DATE, todayStr)
                    .putString(KEY_UID_ENTRIES, serializeRecordsLocked(records))
                    .apply()
            }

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

    private fun resolveForegroundPackage(context: Context): String? {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return null
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(now - 90_000L, now)
            val event = UsageEvents.Event()
            var latestPkg: String? = null
            var latestTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForeground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                        event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (isForeground && !event.packageName.isNullOrBlank() && event.timeStamp >= latestTs) {
                    latestTs = event.timeStamp
                    latestPkg = event.packageName
                }
            }
            if (!latestPkg.isNullOrBlank()) return latestPkg

            // Fallback when the user stays inside the same video/streaming activity > 90s
            val recentStats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 600_000L, now)
            recentStats
                ?.filter { it.lastTimeUsed >= now - 600_000L }
                ?.maxByOrNull { it.lastTimeUsed }
                ?.packageName
        } catch (_: Throwable) {
            null
        }
    }

    private fun resolveUidForPackage(context: Context, packageName: String): Int? {
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(packageName, 0)
            }
            appInfo.uid
        } catch (_: Throwable) {
            null
        }
    }

    private fun loadRecordsLocked(prefs: android.content.SharedPreferences): MutableMap<Int, UidLiveRecord> {
        val raw = prefs.getString(KEY_UID_ENTRIES, null) ?: return mutableMapOf()
        val map = mutableMapOf<Int, UidLiveRecord>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val uid = obj.optInt("uid", -1)
                if (uid < 0) continue
                map[uid] = UidLiveRecord(
                    uid = uid,
                    packageName = obj.optString("pkg", ""),
                    lastNsmWifi = obj.optLong("nsmW", 0L).coerceAtLeast(0L),
                    lastNsmMobile = obj.optLong("nsmM", 0L).coerceAtLeast(0L),
                    livePendingWifi = obj.optLong("liveW", 0L).coerceAtLeast(0L),
                    livePendingMobile = obj.optLong("liveM", 0L).coerceAtLeast(0L)
                )
            }
        } catch (_: Throwable) {
        }
        return map
    }

    private fun serializeRecordsLocked(map: Map<Int, UidLiveRecord>): String {
        val arr = JSONArray()
        for (rec in map.values) {
            val obj = JSONObject().apply {
                put("uid", rec.uid)
                put("pkg", rec.packageName)
                put("nsmW", rec.lastNsmWifi)
                put("nsmM", rec.lastNsmMobile)
                put("liveW", rec.livePendingWifi)
                put("liveM", rec.livePendingMobile)
            }
            arr.put(obj)
        }
        return arr.toString()
    }
}
