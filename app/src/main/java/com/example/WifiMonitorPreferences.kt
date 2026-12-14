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

    private const val KEY_MOBILE_TRACK_DATE = "key_mobile_track_date"
    private const val KEY_ACCUMULATED_MOBILE_TODAY_BYTES = "key_accumulated_mobile_today_bytes"
    private const val KEY_LAST_MOBILE_BOOT_BYTES = "key_last_mobile_boot_bytes"
    private const val KEY_LAST_MOBILE_ELAPSED_MS = "key_last_mobile_elapsed_ms"

    private fun getTodayDateString(): String {
        return LocalDate.now().toString()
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
     * Accurately tracks downloads across all apps (Google Play, browser, games)
     * even when Orbit is in background or device reboots.
     */
    @Synchronized
    fun updateTrafficDelta(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayStr = getTodayDateString()
        val savedDate = prefs.getString(KEY_USAGE_TRACK_DATE, "")
        val nowElapsed = SystemClock.elapsedRealtime()

        val totalRx = TrafficStats.getTotalRxBytes()
        val totalTx = TrafficStats.getTotalTxBytes()
        val mobileRx = TrafficStats.getMobileRxBytes()
        val mobileTx = TrafficStats.getMobileTxBytes()

        if (totalRx < 0 || totalTx < 0) {
            return getAccumulatedTodayBytes(context)
        }

        // Isolate Wi-Fi traffic from mobile cellular
        val wifiRx = if (mobileRx >= 0) (totalRx - mobileRx).coerceAtLeast(0L) else totalRx
        val wifiTx = if (mobileTx >= 0) (totalTx - mobileTx).coerceAtLeast(0L) else totalTx
        val currentWifiBoot = wifiRx + wifiTx

        val lastBootBytes = prefs.getLong(KEY_LAST_WIFI_BOOT_BYTES, -1L)
        val lastElapsed = prefs.getLong(KEY_LAST_WIFI_ELAPSED_MS, 0L)
        var accumulatedToday = prefs.getLong(KEY_ACCUMULATED_TODAY_BYTES, 0L)

        if (savedDate != todayStr) {
            // New calendar day: archive previous day if valid
            if (!savedDate.isNullOrEmpty() && accumulatedToday > 0L) {
                prefs.edit().putLong("hist_day_$savedDate", accumulatedToday).apply()
            }
            accumulatedToday = 0L
            prefs.edit()
                .putString(KEY_USAGE_TRACK_DATE, todayStr)
                .putLong(KEY_ACCUMULATED_TODAY_BYTES, 0L)
                .putLong(KEY_LAST_WIFI_BOOT_BYTES, currentWifiBoot)
                .putLong(KEY_LAST_WIFI_ELAPSED_MS, nowElapsed)
                .apply()
            return 0L
        }

        val rebooted = lastElapsed > 0L && nowElapsed < lastElapsed
        if (lastBootBytes < 0L || rebooted || currentWifiBoot < lastBootBytes) {
            // Baseline initialization or counter reset on reboot/counter-drop: start fresh baseline, add 0
            prefs.edit()
                .putString(KEY_USAGE_TRACK_DATE, todayStr)
                .putLong(KEY_LAST_WIFI_BOOT_BYTES, currentWifiBoot)
                .putLong(KEY_LAST_WIFI_ELAPSED_MS, nowElapsed)
                .apply()
            return accumulatedToday
        }

        val delta = currentWifiBoot - lastBootBytes
        if (delta > 0L) {
            accumulatedToday += delta
            prefs.edit()
                .putLong(KEY_ACCUMULATED_TODAY_BYTES, accumulatedToday)
                .putLong(KEY_LAST_WIFI_BOOT_BYTES, currentWifiBoot)
                .putLong(KEY_LAST_WIFI_ELAPSED_MS, nowElapsed)
                .putLong("hist_day_$todayStr", accumulatedToday)
                .apply()
        } else if (lastElapsed == 0L) {
            prefs.edit().putLong(KEY_LAST_WIFI_ELAPSED_MS, nowElapsed).apply()
        }

        return accumulatedToday
    }

    @Synchronized
    fun syncWifiTodayFloor(context: Context, floorBytes: Long): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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
    fun updateMobileTrafficDelta(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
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
