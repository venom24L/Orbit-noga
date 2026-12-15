package com.example

import android.content.Context
import android.net.TrafficStats
import android.os.SystemClock
import java.time.LocalDate
import java.util.Locale

object WifiMonitorPreferences {
    private const val PREFS_NAME = "orbit_wifi_monitor_prefs"

    const val MODE_RAM = "RAM"
    const val MODE_WIFI = "WIFI"

    const val DISPLAY_ALL = "ALL"
    const val DISPLAY_SPEED_ONLY = "SPEED_ONLY"
    const val DISPLAY_USAGE_ONLY = "USAGE_ONLY"

    private const val KEY_SELECTED_MODE = "key_selected_mode"
    private const val KEY_DAILY_LIMIT_MB = "key_daily_limit_mb"
    private const val KEY_DISPLAY_MODE = "key_display_mode"
    private const val KEY_PING_ENABLED = "key_ping_enabled"
    private const val KEY_ADAPTIVE_REFRESH = "key_adaptive_refresh"
    private const val KEY_SPEED_UNIT_BITS = "key_speed_unit_bits"
    private const val KEY_BILLING_CYCLE_START_DAY = "key_billing_cycle_start_day"

    private const val KEY_USAGE_TRACK_DATE = "key_usage_track_date"
    private const val KEY_ACCUMULATED_TODAY_BYTES = "key_accumulated_today_bytes"
    private const val KEY_LAST_WIFI_BOOT_BYTES = "key_last_wifi_boot_bytes"
    private const val KEY_LAST_WIFI_ELAPSED_MS = "key_last_wifi_elapsed_ms"

    private const val KEY_LAST_RAW_TOTAL_RX = "key_last_raw_total_rx"
    private const val KEY_LAST_RAW_TOTAL_TX = "key_last_raw_total_tx"
    private const val KEY_LAST_RAW_MOBILE_RX = "key_last_raw_mobile_rx"
    private const val KEY_LAST_RAW_MOBILE_TX = "key_last_raw_mobile_tx"
    private const val KEY_COUNTER_FIX_VERSION = "key_counter_fix_version"
    private const val KEY_OS_HISTORY_RECONCILED_V2 = "key_os_history_reconciled_v2"
    private const val CURRENT_COUNTER_FIX_VERSION = 2

    private const val KEY_MOBILE_TRACK_DATE = "key_mobile_track_date"
    private const val KEY_ACCUMULATED_MOBILE_TODAY_BYTES = "key_accumulated_mobile_today_bytes"
    private const val KEY_LAST_MOBILE_BOOT_BYTES = "key_last_mobile_boot_bytes"
    private const val KEY_LAST_MOBILE_ELAPSED_MS = "key_last_mobile_elapsed_ms"

    private fun getTodayDateString(): String {
        return LocalDate.now().toString()
    }

    private fun ensureCounterFixMigration(prefs: android.content.SharedPreferences) {
        val currentVersion = prefs.getInt(KEY_COUNTER_FIX_VERSION, 0)
        if (currentVersion < CURRENT_COUNTER_FIX_VERSION) {
            prefs.edit()
                .remove(KEY_LAST_WIFI_BOOT_BYTES)
                .remove(KEY_LAST_MOBILE_BOOT_BYTES)
                .remove(KEY_LAST_WIFI_ELAPSED_MS)
                .remove(KEY_LAST_MOBILE_ELAPSED_MS)
                .remove(KEY_LAST_RAW_TOTAL_RX)
                .remove(KEY_LAST_RAW_TOTAL_TX)
                .remove(KEY_LAST_RAW_MOBILE_RX)
                .remove(KEY_LAST_RAW_MOBILE_TX)
                .putInt(KEY_COUNTER_FIX_VERSION, CURRENT_COUNTER_FIX_VERSION)
                .putBoolean(KEY_OS_HISTORY_RECONCILED_V2, false)
                .commit()
        }
    }

    private fun isWifiTransportConnected(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                ?: return true
            val activeCaps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
            if (activeCaps != null && activeCaps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)) {
                return true
            }
            @Suppress("DEPRECATION")
            for (net in cm.allNetworks) {
                val caps = cm.getNetworkCapabilities(net) ?: continue
                if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) &&
                    caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                ) {
                    return true
                }
            }
            false
        } catch (_: Throwable) {
            true
        }
    }

    fun getSelectedMode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SELECTED_MODE, MODE_RAM) ?: MODE_RAM
    }

    fun setSelectedMode(context: Context, mode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SELECTED_MODE, mode).apply()
    }

    /**
     * Daily WiFi limit in MB. 0f represents No Limit (Disabled).
     */
    fun getDailyLimitMb(context: Context): Float {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getFloat(KEY_DAILY_LIMIT_MB, 0f)
    }

    fun setDailyLimitMb(context: Context, limitMb: Float) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putFloat(KEY_DAILY_LIMIT_MB, limitMb).apply()
    }

    fun getDisplayMode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_DISPLAY_MODE, DISPLAY_ALL) ?: DISPLAY_ALL
    }

    fun setDisplayMode(context: Context, mode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_DISPLAY_MODE, mode).apply()
    }

    fun isPingEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_PING_ENABLED, true)
    }

    fun setPingEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PING_ENABLED, enabled).apply()
    }

    fun isAdaptiveRefreshEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ADAPTIVE_REFRESH, true)
    }

    fun setAdaptiveRefreshEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_ADAPTIVE_REFRESH, enabled).apply()
    }

    fun isSpeedUnitBits(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SPEED_UNIT_BITS, false)
    }

    fun setSpeedUnitBits(context: Context, useBits: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SPEED_UNIT_BITS, useBits).apply()
    }

    fun getBillingCycleStartDay(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_BILLING_CYCLE_START_DAY, 1).coerceIn(1, 31)
    }

    fun setBillingCycleStartDay(context: Context, day: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_BILLING_CYCLE_START_DAY, day.coerceIn(1, 31)).apply()
    }

    /**
     * Calculates the epoch milliseconds for the start of the current billing cycle.
     * Cycle start = most recent occurrence of that day at 00:00 local time (clamped to the last day of month).
     */
    fun getBillingCycleStartEpoch(context: Context): Long {
        val cycleDay = getBillingCycleStartDay(context)
        val now = java.time.LocalDate.now()
        val zone = java.time.ZoneId.systemDefault()

        val maxDayThisMonth = now.lengthOfMonth()
        val dayThisMonth = cycleDay.coerceAtMost(maxDayThisMonth)
        val candidateThisMonth = now.withDayOfMonth(dayThisMonth)

        val cycleStartDate = if (!now.isBefore(candidateThisMonth)) {
            candidateThisMonth
        } else {
            val prevMonth = now.minusMonths(1)
            val maxDayPrevMonth = prevMonth.lengthOfMonth()
            val dayPrevMonth = cycleDay.coerceAtMost(maxDayPrevMonth)
            prevMonth.withDayOfMonth(dayPrevMonth)
        }

        return cycleStartDate.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    /**
     * Start of today 00:00:00.000 in the device's local timezone.
     */
    fun getTodayStartEpoch(): Long {
        val zone = java.time.ZoneId.systemDefault()
        return java.time.LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
    }

    /**
     * Updates cumulative Wi-Fi traffic delta using system kernel counters.
     * Tracks raw total and mobile counters independently so cellular/airplane-mode
     * resets never cause (total - mobile) subtraction spikes.
     */
    @Synchronized
    fun updateTrafficDelta(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ensureCounterFixMigration(prefs)

        val todayStr = getTodayDateString()
        val savedDate = prefs.getString(KEY_USAGE_TRACK_DATE, "")
        val nowElapsed = SystemClock.elapsedRealtime()

        val totalRx = TrafficStats.getTotalRxBytes()
        val totalTx = TrafficStats.getTotalTxBytes()
        val mobileRx = TrafficStats.getMobileRxBytes()
        val mobileTx = TrafficStats.getMobileTxBytes()

        if (totalRx < 0L || totalTx < 0L) {
            return getAccumulatedTodayBytes(context)
        }

        val lastElapsed = prefs.getLong(KEY_LAST_WIFI_ELAPSED_MS, 0L)
        var accumulatedToday = prefs.getLong(KEY_ACCUMULATED_TODAY_BYTES, 0L)

        if (savedDate != todayStr) {
            if (!savedDate.isNullOrEmpty() && accumulatedToday > 0L) {
                prefs.edit().putLong("hist_day_$savedDate", accumulatedToday).apply()
            }
            prefs.edit()
                .putString(KEY_USAGE_TRACK_DATE, todayStr)
                .putLong(KEY_ACCUMULATED_TODAY_BYTES, 0L)
                .putLong(KEY_LAST_RAW_TOTAL_RX, totalRx)
                .putLong(KEY_LAST_RAW_TOTAL_TX, totalTx)
                .putLong(KEY_LAST_RAW_MOBILE_RX, mobileRx)
                .putLong(KEY_LAST_RAW_MOBILE_TX, mobileTx)
                .putLong(KEY_LAST_WIFI_ELAPSED_MS, nowElapsed)
                .apply()
            return 0L
        }

        val lastTotalRx = prefs.getLong(KEY_LAST_RAW_TOTAL_RX, -1L)
        val lastTotalTx = prefs.getLong(KEY_LAST_RAW_TOTAL_TX, -1L)
        val lastMobileRx = prefs.getLong(KEY_LAST_RAW_MOBILE_RX, -1L)
        val lastMobileTx = prefs.getLong(KEY_LAST_RAW_MOBILE_TX, -1L)

        val rebooted = lastElapsed > 0L && nowElapsed < lastElapsed
        val anyResetOrUnset = rebooted ||
            lastTotalRx < 0L || lastTotalTx < 0L ||
            totalRx < lastTotalRx || totalTx < lastTotalTx ||
            (mobileRx >= 0L && (lastMobileRx < 0L || mobileRx < lastMobileRx)) ||
            (mobileTx >= 0L && (lastMobileTx < 0L || mobileTx < lastMobileTx))

        if (anyResetOrUnset) {
            prefs.edit()
                .putString(KEY_USAGE_TRACK_DATE, todayStr)
                .putLong(KEY_LAST_RAW_TOTAL_RX, totalRx)
                .putLong(KEY_LAST_RAW_TOTAL_TX, totalTx)
                .putLong(KEY_LAST_RAW_MOBILE_RX, mobileRx)
                .putLong(KEY_LAST_RAW_MOBILE_TX, mobileTx)
                .putLong(KEY_LAST_WIFI_ELAPSED_MS, nowElapsed)
                .apply()
            return accumulatedToday
        }

        val delta = if (isWifiTransportConnected(context)) {
            val deltaTotalRx = totalRx - lastTotalRx
            val deltaTotalTx = totalTx - lastTotalTx
            val deltaMobileRx = if (mobileRx >= 0L) (mobileRx - lastMobileRx).coerceAtLeast(0L) else 0L
            val deltaMobileTx = if (mobileTx >= 0L) (mobileTx - lastMobileTx).coerceAtLeast(0L) else 0L
            val deltaWifiRx = (deltaTotalRx - deltaMobileRx).coerceAtLeast(0L)
            val deltaWifiTx = (deltaTotalTx - deltaMobileTx).coerceAtLeast(0L)
            deltaWifiRx + deltaWifiTx
        } else {
            0L
        }

        if (delta > 0L) {
            accumulatedToday += delta
            prefs.edit()
                .putLong(KEY_ACCUMULATED_TODAY_BYTES, accumulatedToday)
                .putLong(KEY_LAST_RAW_TOTAL_RX, totalRx)
                .putLong(KEY_LAST_RAW_TOTAL_TX, totalTx)
                .putLong(KEY_LAST_RAW_MOBILE_RX, mobileRx)
                .putLong(KEY_LAST_RAW_MOBILE_TX, mobileTx)
                .putLong(KEY_LAST_WIFI_ELAPSED_MS, nowElapsed)
                .putLong("hist_day_$todayStr", accumulatedToday)
                .apply()
        } else {
            prefs.edit()
                .putLong(KEY_LAST_RAW_TOTAL_RX, totalRx)
                .putLong(KEY_LAST_RAW_TOTAL_TX, totalTx)
                .putLong(KEY_LAST_RAW_MOBILE_RX, mobileRx)
                .putLong(KEY_LAST_RAW_MOBILE_TX, mobileTx)
                .putLong(KEY_LAST_WIFI_ELAPSED_MS, nowElapsed)
                .apply()
        }

        return accumulatedToday
    }

    @Synchronized
    fun syncWifiTodayFloor(context: Context, floorBytes: Long): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ensureCounterFixMigration(prefs)
        val todayStr = getTodayDateString()
        val savedDate = prefs.getString(KEY_USAGE_TRACK_DATE, "")
        val current = if (savedDate == todayStr) prefs.getLong(KEY_ACCUMULATED_TODAY_BYTES, 0L) else 0L
        if (floorBytes > current) {
            prefs.edit()
                .putString(KEY_USAGE_TRACK_DATE, todayStr)
                .putLong(KEY_ACCUMULATED_TODAY_BYTES, floorBytes)
                .putLong("hist_day_$todayStr", floorBytes)
                .apply()
            return floorBytes
        }
        return current
    }

    @Synchronized
    fun isOsHistoryReconciledV2(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ensureCounterFixMigration(prefs)
        return prefs.getBoolean(KEY_OS_HISTORY_RECONCILED_V2, false)
    }

    @Synchronized
    fun markOsHistoryReconciledV2(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_OS_HISTORY_RECONCILED_V2, true).commit()
    }

    fun getAllHistoricalWifiDates(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.all.keys
            .filter { it.startsWith("hist_day_") }
            .map { it.removePrefix("hist_day_") }
    }

    @Synchronized
    fun setHistoricalDayBytesExact(context: Context, dateStr: String, bytes: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val safeBytes = bytes.coerceAtLeast(0L)
        if (safeBytes == 0L) {
            prefs.edit().remove("hist_day_$dateStr").apply()
        } else {
            prefs.edit().putLong("hist_day_$dateStr", safeBytes).apply()
        }
    }

    @Synchronized
    fun reconcileTodayWithOsExact(context: Context, dateStr: String, osTodayBytes: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val safeBytes = osTodayBytes.coerceAtLeast(0L)
        prefs.edit()
            .putString(KEY_USAGE_TRACK_DATE, dateStr)
            .putLong(KEY_ACCUMULATED_TODAY_BYTES, safeBytes)
            .apply {
                if (safeBytes == 0L) remove("hist_day_$dateStr")
                else putLong("hist_day_$dateStr", safeBytes)
            }
            .apply()
    }

    @Synchronized
    fun updateMobileTrafficDelta(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        ensureCounterFixMigration(prefs)
        val todayStr = getTodayDateString()
        val savedDate = prefs.getString(KEY_MOBILE_TRACK_DATE, "")
        val nowElapsed = SystemClock.elapsedRealtime()

        val mobileRx = TrafficStats.getMobileRxBytes()
        val mobileTx = TrafficStats.getMobileTxBytes()
        if (mobileRx < 0L || mobileTx < 0L) {
            return getAccumulatedMobileTodayBytes(context)
        }
        val currentMobileBoot = mobileRx + mobileTx
        val lastBootBytes = prefs.getLong(KEY_LAST_MOBILE_BOOT_BYTES, -1L)
        val lastElapsed = prefs.getLong(KEY_LAST_MOBILE_ELAPSED_MS, 0L)
        var accumulatedToday = prefs.getLong(KEY_ACCUMULATED_MOBILE_TODAY_BYTES, 0L)

        if (savedDate != todayStr) {
            if (!savedDate.isNullOrEmpty() && accumulatedToday > 0L) {
                prefs.edit().putLong("hist_mobile_day_$savedDate", accumulatedToday).apply()
            }
            prefs.edit()
                .putString(KEY_MOBILE_TRACK_DATE, todayStr)
                .putLong(KEY_ACCUMULATED_MOBILE_TODAY_BYTES, 0L)
                .putLong(KEY_LAST_MOBILE_BOOT_BYTES, currentMobileBoot)
                .putLong(KEY_LAST_MOBILE_ELAPSED_MS, nowElapsed)
                .apply()
            return 0L
        }

        val rebooted = lastElapsed > 0L && nowElapsed < lastElapsed
        if (lastBootBytes < 0L || rebooted || currentMobileBoot < lastBootBytes) {
            prefs.edit()
                .putString(KEY_MOBILE_TRACK_DATE, todayStr)
                .putLong(KEY_LAST_MOBILE_BOOT_BYTES, currentMobileBoot)
                .putLong(KEY_LAST_MOBILE_ELAPSED_MS, nowElapsed)
                .apply()
            return accumulatedToday
        }

        val delta = currentMobileBoot - lastBootBytes
        if (delta > 0L) {
            accumulatedToday += delta
            prefs.edit()
                .putLong(KEY_ACCUMULATED_MOBILE_TODAY_BYTES, accumulatedToday)
                .putLong(KEY_LAST_MOBILE_BOOT_BYTES, currentMobileBoot)
                .putLong(KEY_LAST_MOBILE_ELAPSED_MS, nowElapsed)
                .putLong("hist_mobile_day_$todayStr", accumulatedToday)
                .apply()
        } else if (lastElapsed == 0L) {
            prefs.edit().putLong(KEY_LAST_MOBILE_ELAPSED_MS, nowElapsed).apply()
        }
        return accumulatedToday
    }

    fun getAccumulatedMobileTodayBytes(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayStr = getTodayDateString()
        val savedDate = prefs.getString(KEY_MOBILE_TRACK_DATE, "")
        return if (savedDate == todayStr) {
            prefs.getLong(KEY_ACCUMULATED_MOBILE_TODAY_BYTES, 0L)
        } else {
            0L
        }
    }

    fun getHistoricalMobileDayBytes(context: Context, year: Int, month: Int, day: Int): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dateStr = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)
        return prefs.getLong("hist_mobile_day_$dateStr", 0L)
    }

    /**
     * Backward-compatible helper for adding an explicit delta.
     */
    @Synchronized
    fun addTrafficDelta(context: Context, deltaBytes: Long): Long {
        if (deltaBytes <= 0) return getAccumulatedTodayBytes(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayStr = getTodayDateString()
        val savedDate = prefs.getString(KEY_USAGE_TRACK_DATE, "")

        val newTotal = if (savedDate == todayStr) {
            prefs.getLong(KEY_ACCUMULATED_TODAY_BYTES, 0L) + deltaBytes
        } else {
            deltaBytes
        }

        prefs.edit()
            .putString(KEY_USAGE_TRACK_DATE, todayStr)
            .putLong(KEY_ACCUMULATED_TODAY_BYTES, newTotal)
            .apply()

        return newTotal
    }

    fun setAccumulatedTodayBytes(context: Context, bytes: Long) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayStr = getTodayDateString()
        prefs.edit()
            .putString(KEY_USAGE_TRACK_DATE, todayStr)
            .putLong(KEY_ACCUMULATED_TODAY_BYTES, bytes)
            .putLong("hist_day_$todayStr", bytes)
            .apply()
    }

    fun getAccumulatedTodayBytes(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayStr = getTodayDateString()
        val savedDate = prefs.getString(KEY_USAGE_TRACK_DATE, "")
        return if (savedDate == todayStr) {
            prefs.getLong(KEY_ACCUMULATED_TODAY_BYTES, 0L)
        } else {
            0L
        }
    }

    fun recordDayBytes(context: Context, dateStr: String, bytes: Long) {
        if (bytes <= 0L) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong("hist_day_$dateStr", bytes).apply()
    }

    fun getHistoricalDayBytes(context: Context, year: Int, month: Int, day: Int): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dateStr = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)
        return prefs.getLong("hist_day_$dateStr", 0L)
    }
}
