package com.example.wifi

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import android.telephony.TelephonyManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.R
import com.example.WifiMonitorManager
import com.example.WifiMonitorPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap

enum class AppUsageTransportFilter {
    ALL,
    WIFI,
    MOBILE
}

data class AppNetworkUsageItem(
    val uid: Int,
    val packageName: String,
    val appName: String,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val totalBytes: Long,
    val formattedTotal: String,
    val formattedBreakdown: String,
    val shareFraction: Float,
    val iconBitmap: ImageBitmap?
)

/**
 * Queries today's per-app internet data usage (Wi-Fi and Mobile) using Android's
 * NetworkStatsManager (expanded across the active 2-hour bucket + queryDetailsForUid fallback)
 * reconciled strictly with Orbit's own-UID live socket counters.
 * Works completely without Location permission.
 */
object AppNetworkUsageRepository {

    private data class CachedAppMeta(
        val packageName: String,
        val appName: String,
        val iconBitmap: ImageBitmap?
    )

    private val appMetaCache = ConcurrentHashMap<Int, CachedAppMeta>()

    suspend fun loadTodayAppUsage(
        context: Context,
        filter: AppUsageTransportFilter = AppUsageTransportFilter.ALL
    ): List<AppNetworkUsageItem> = withContext(Dispatchers.IO) {
        if (!WifiMonitorManager.hasUsageStatsPermission(context)) {
            return@withContext emptyList()
        }

        // Sample Orbit's own socket counters up to this instant (no guessing for other apps)
        try {
            AppLiveTrafficTracker.sampleOwnTraffic(context)
        } catch (_: Throwable) {
        }

        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
        val startTime = WifiMonitorPreferences.getTodayStartEpoch()
        val now = System.currentTimeMillis()
        val tomorrowStart = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Expand endTime past the current 2-hour NetworkStatsService bucket so active usage isn't clipped
        val endTime = maxOf(now + 2L * 3_600_000L, tomorrowStart)

        var nsmWifiByUid: Map<Int, Long> = emptyMap()
        var nsmMobileByUid: Map<Int, Long> = emptyMap()

        if (nsm != null) {
            nsmWifiByUid = querySummaryByUid(nsm, context, ConnectivityManager.TYPE_WIFI, startTime, endTime)
            nsmMobileByUid = querySummaryByUid(nsm, context, ConnectivityManager.TYPE_MOBILE, startTime, endTime)

            if (nsmWifiByUid.isEmpty() || nsmMobileByUid.isEmpty()) {
                val visibleUids = collectVisibleAppUids(context)
                if (nsmWifiByUid.isEmpty() && visibleUids.isNotEmpty()) {
                    nsmWifiByUid = queryDetailsForUidsFallback(
                        nsm, context, ConnectivityManager.TYPE_WIFI, startTime, endTime, visibleUids
                    )
                }
                if (nsmMobileByUid.isEmpty() && visibleUids.isNotEmpty()) {
                    nsmMobileByUid = queryDetailsForUidsFallback(
                        nsm, context, ConnectivityManager.TYPE_MOBILE, startTime, endTime, visibleUids
                    )
                }
            }
        }

        val (wifiByUid, mobileByUid) = AppLiveTrafficTracker.reconcileAndMerge(
            context = context,
            nsmWifiByUid = nsmWifiByUid,
            nsmMobileByUid = nsmMobileByUid
        )

        val allUids = HashSet<Int>(wifiByUid.size + mobileByUid.size).apply {
            addAll(wifiByUid.keys)
            addAll(mobileByUid.keys)
        }

        if (allUids.isEmpty()) return@withContext emptyList()

        val allItems = ArrayList<AppNetworkUsageItem>(allUids.size)
        for (uid in allUids) {
            val wifiBytes = wifiByUid[uid] ?: 0L
            val mobileBytes = mobileByUid[uid] ?: 0L
            if (wifiBytes + mobileBytes <= 0L) continue

            val meta = resolveAppMeta(context, uid)
            allItems.add(
                AppNetworkUsageItem(
                    uid = uid,
                    packageName = meta.packageName,
                    appName = meta.appName,
                    wifiBytes = wifiBytes,
                    mobileBytes = mobileBytes,
                    totalBytes = wifiBytes + mobileBytes,
                    formattedTotal = "",
                    formattedBreakdown = "",
                    shareFraction = 0f,
                    iconBitmap = meta.iconBitmap
                )
            )
        }

        applyFilter(context, allItems, filter)
    }

    fun applyFilter(
        context: Context,
        items: List<AppNetworkUsageItem>,
        filter: AppUsageTransportFilter
    ): List<AppNetworkUsageItem> {
        if (items.isEmpty()) return emptyList()
        val wifiSub = context.getString(R.string.wifi_app_usage_wifi_sub)
        val mobileSub = context.getString(R.string.wifi_app_usage_mobile_sub)

        val filtered = ArrayList<AppNetworkUsageItem>(items.size)
        for (item in items) {
            val selectedBytes = when (filter) {
                AppUsageTransportFilter.ALL -> item.wifiBytes + item.mobileBytes
                AppUsageTransportFilter.WIFI -> item.wifiBytes
                AppUsageTransportFilter.MOBILE -> item.mobileBytes
            }
            if (selectedBytes <= 0L) continue

            val breakdown = when (filter) {
                AppUsageTransportFilter.ALL -> {
                    val parts = mutableListOf<String>()
                    if (item.wifiBytes > 0L) {
                        parts.add(
                            context.getString(
                                R.string.wifi_app_breakdown_wifi_fmt,
                                WifiUsageViewModel.formatBytesMbGb(item.wifiBytes)
                            )
                        )
                    }
                    if (item.mobileBytes > 0L) {
                        parts.add(
                            context.getString(
                                R.string.wifi_app_breakdown_mobile_fmt,
                                WifiUsageViewModel.formatBytesMbGb(item.mobileBytes)
                            )
                        )
                    }
                    parts.joinToString(" · ").ifBlank { WifiUsageViewModel.formatBytesMbGb(selectedBytes) }
                }
                AppUsageTransportFilter.WIFI -> wifiSub
                AppUsageTransportFilter.MOBILE -> mobileSub
            }

            filtered.add(
                item.copy(
                    totalBytes = selectedBytes,
                    formattedTotal = WifiUsageViewModel.formatBytesMbGb(selectedBytes),
                    formattedBreakdown = breakdown
                )
            )
        }

        val sorted = filtered.sortedByDescending { it.totalBytes }
        val maxBytes = sorted.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1L) ?: 1L
        return sorted.map { item ->
            item.copy(
                shareFraction = (item.totalBytes.toFloat() / maxBytes.toFloat()).coerceIn(0.03f, 1f)
            )
        }
    }

    private fun querySummaryByUid(
        nsm: NetworkStatsManager,
        context: Context,
        networkType: Int,
        startTime: Long,
        endTime: Long
    ): Map<Int, Long> {
        val candidateSubs = buildSubscriberCandidates(context, networkType)
        for (subId in candidateSubs) {
            val map = querySummaryInternal(nsm, networkType, subId, startTime, endTime)
            if (map.isNotEmpty()) return map
        }
        return emptyMap()
    }

    private fun querySummaryInternal(
        nsm: NetworkStatsManager,
        networkType: Int,
        subscriberId: String?,
        startTime: Long,
        endTime: Long
    ): Map<Int, Long> {
        val untagged = HashMap<Int, Long>()
        val anyTag = HashMap<Int, Long>()
        var stats: NetworkStats? = null
        try {
            stats = nsm.querySummary(networkType, subscriberId, startTime, endTime)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                if (!stats.getNextBucket(bucket)) break
                val uid = bucket.uid
                if (uid == NetworkStats.Bucket.UID_ALL) continue
                val bytes = (bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L)
                if (bytes <= 0L) continue

                if (bucket.tag == NetworkStats.Bucket.TAG_NONE) {
                    untagged[uid] = (untagged[uid] ?: 0L) + bytes
                }
                anyTag[uid] = (anyTag[uid] ?: 0L) + bytes
            }
        } catch (_: Throwable) {
        } finally {
            try {
                stats?.close()
            } catch (_: Throwable) {
            }
        }
        return if (untagged.isNotEmpty()) untagged else anyTag
    }

    private fun queryDetailsForUidsFallback(
        nsm: NetworkStatsManager,
        context: Context,
        networkType: Int,
        startTime: Long,
        endTime: Long,
        uids: Set<Int>
    ): Map<Int, Long> {
        val candidateSubs = buildSubscriberCandidates(context, networkType)
        val result = HashMap<Int, Long>()
        val bucket = NetworkStats.Bucket()

        for (uid in uids) {
            var uidTotal = 0L
            for (subId in candidateSubs) {
                var stats: NetworkStats? = null
                try {
                    stats = nsm.queryDetailsForUid(networkType, subId, startTime, endTime, uid)
                    var sum = 0L
                    while (stats.hasNextBucket()) {
                        if (!stats.getNextBucket(bucket)) break
                        sum += (bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L)
                    }
                    if (sum > 0L) {
                        uidTotal = sum
                        break
                    }
                } catch (_: Throwable) {
                } finally {
                    try {
                        stats?.close()
                    } catch (_: Throwable) {
                    }
                }
            }
            if (uidTotal > 0L) {
                result[uid] = uidTotal
            }
        }
        return result
    }

    private fun buildSubscriberCandidates(context: Context, networkType: Int): List<String?> {
        if (networkType != ConnectivityManager.TYPE_MOBILE) {
            return listOf(null, "")
        }
        val list = mutableListOf<String?>(null)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            try {
                val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                @Suppress("DEPRECATION")
                val sub = tm?.subscriberId
                if (!sub.isNullOrBlank()) {
                    list.add(0, sub)
                }
            } catch (_: Throwable) {
            }
        }
        list.add("")
        return list.distinct()
    }

    private fun collectVisibleAppUids(context: Context): Set<Int> {
        val uids = HashSet<Int>()
        uids.add(Process.myUid())
        try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val infos = pm.queryIntentActivities(mainIntent, 0)
            for (ri in infos) {
                val uid = ri.activityInfo?.applicationInfo?.uid ?: continue
                if (uid > 0) uids.add(uid)
            }
        } catch (_: Throwable) {
        }
        return uids
    }

    private fun resolveAppMeta(context: Context, uid: Int): CachedAppMeta {
        appMetaCache[uid]?.let { return it }

        val pm = context.applicationContext.packageManager
        val resolved: CachedAppMeta = when (uid) {
            NetworkStats.Bucket.UID_REMOVED -> CachedAppMeta(
                packageName = "removed_apps",
                appName = context.getString(R.string.wifi_app_removed),
                iconBitmap = null
            )
            NetworkStats.Bucket.UID_TETHERING -> CachedAppMeta(
                packageName = "tethering",
                appName = context.getString(R.string.wifi_app_hotspot),
                iconBitmap = null
            )
            Process.SYSTEM_UID -> CachedAppMeta(
                packageName = "android",
                appName = context.getString(R.string.wifi_app_android_system),
                iconBitmap = loadAppIconBitmap(pm, "android")
            )
            else -> {
                val packages = try {
                    pm.getPackagesForUid(uid)
                } catch (_: Throwable) {
                    null
                }
                if (packages.isNullOrEmpty()) {
                    val nameForUid = try {
                        pm.getNameForUid(uid)
                    } catch (_: Throwable) {
                        null
                    }
                    CachedAppMeta(
                        packageName = nameForUid ?: "uid_$uid",
                        appName = cleanUidLabel(context, nameForUid, uid),
                        iconBitmap = null
                    )
                } else {
                    val primaryPkg = packages.firstOrNull { pkg ->
                        try {
                            pm.getLaunchIntentForPackage(pkg) != null
                        } catch (_: Throwable) {
                            false
                        }
                    } ?: packages.first()

                    val label = try {
                        val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pm.getApplicationInfo(primaryPkg, PackageManager.ApplicationInfoFlags.of(0))
                        } else {
                            @Suppress("DEPRECATION")
                            pm.getApplicationInfo(primaryPkg, 0)
                        }
                        pm.getApplicationLabel(appInfo).toString().ifBlank { primaryPkg }
                    } catch (_: Throwable) {
                        primaryPkg
                    }
                    CachedAppMeta(
                        packageName = primaryPkg,
                        appName = label,
                        iconBitmap = loadAppIconBitmap(pm, primaryPkg)
                    )
                }
            }
        }

        appMetaCache[uid] = resolved
        return resolved
    }

    private fun cleanUidLabel(context: Context, nameForUid: String?, uid: Int): String {
        if (nameForUid.isNullOrBlank()) {
            return context.getString(R.string.wifi_app_system_uid, uid)
        }
        return when {
            nameForUid.contains("google.uid.shared") -> context.getString(R.string.uid_label_google_services)
            nameForUid.contains("media") -> context.getString(R.string.uid_label_media_downloads)
            nameForUid.startsWith("shared:") -> nameForUid.removePrefix("shared:").substringBefore(":")
            else -> nameForUid.substringBefore(":")
        }
    }

    private fun loadAppIconBitmap(pm: PackageManager, packageName: String): ImageBitmap? {
        return try {
            val drawable = pm.getApplicationIcon(packageName)
            drawableToBitmap(drawable, 72)?.asImageBitmap()
        } catch (_: Throwable) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val bmp = drawable.bitmap
                if (bmp.width == sizePx && bmp.height == sizePx) return bmp
                return Bitmap.createScaledBitmap(bmp, sizePx, sizePx, true)
            }
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (_: Throwable) {
            null
        }
    }
}
