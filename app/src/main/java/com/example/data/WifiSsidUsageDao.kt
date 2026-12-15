package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface WifiSsidUsageDao {

    @Query("SELECT * FROM wifi_ssid_daily_usage WHERE date = :date ORDER BY bytesUsed DESC, lastActiveTimeMs DESC")
    fun observeUsageForDate(date: String): Flow<List<WifiSsidDailyUsage>>

    @Query("SELECT * FROM wifi_ssid_daily_usage WHERE date = :date ORDER BY bytesUsed DESC, lastActiveTimeMs DESC")
    suspend fun getUsageForDate(date: String): List<WifiSsidDailyUsage>

    @Query("SELECT * FROM wifi_ssid_daily_usage WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC, bytesUsed DESC")
    suspend fun getUsageForDateRange(startDate: String, endDate: String): List<WifiSsidDailyUsage>

    @Query("SELECT * FROM wifi_ssid_daily_usage WHERE date = :date AND ssid = :ssid LIMIT 1")
    suspend fun getRow(date: String, ssid: String): WifiSsidDailyUsage?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(entry: WifiSsidDailyUsage)

    @Transaction
    suspend fun recordDelta(
        date: String,
        ssid: String,
        deltaBytes: Long,
        timestampMs: Long
    ) {
        val safeDelta = deltaBytes.coerceAtLeast(0L)
        val existing = getRow(date, ssid)
        if (existing == null) {
            insertOrReplace(
                WifiSsidDailyUsage(
                    date = date,
                    ssid = ssid,
                    bytesUsed = safeDelta,
                    firstActiveTimeMs = timestampMs,
                    lastActiveTimeMs = timestampMs
                )
            )
        } else {
            val firstTime = if (existing.firstActiveTimeMs > 0L) {
                minOf(existing.firstActiveTimeMs, timestampMs)
            } else {
                timestampMs
            }
            insertOrReplace(
                existing.copy(
                    bytesUsed = existing.bytesUsed + safeDelta,
                    firstActiveTimeMs = firstTime,
                    lastActiveTimeMs = maxOf(existing.lastActiveTimeMs, timestampMs)
                )
            )
        }
    }

    @Query("DELETE FROM wifi_ssid_daily_usage WHERE date = :date AND ssid = :ssid")
    suspend fun deleteRow(date: String, ssid: String)

    @Query("SELECT DISTINCT date FROM wifi_ssid_daily_usage")
    suspend fun getAllTrackedDates(): List<String>

    @Transaction
    suspend fun clampDateUsageToOsTotal(date: String, osTotalBytes: Long) {
        val rows = getUsageForDate(date)
        if (rows.isEmpty()) return
        val safeOsTotal = osTotalBytes.coerceAtLeast(0L)
        val currentSum = rows.sumOf { it.bytesUsed }
        if (currentSum <= safeOsTotal) return
        if (safeOsTotal == 0L) {
            for (row in rows) {
                insertOrReplace(row.copy(bytesUsed = 0L))
            }
            return
        }
        val ratio = safeOsTotal.toDouble() / currentSum.toDouble()
        var assigned = 0L
        rows.forEachIndexed { index, row ->
            val scaled = if (index == rows.lastIndex) {
                (safeOsTotal - assigned).coerceAtLeast(0L)
            } else {
                (row.bytesUsed * ratio).toLong().coerceAtLeast(0L).also { assigned += it }
            }
            insertOrReplace(row.copy(bytesUsed = scaled))
        }
    }

    @Transaction
    suspend fun moveBytes(
        date: String,
        fromSsid: String,
        toSsid: String,
        bytesToMove: Long,
        timestampMs: Long,
        deleteSourceIfZero: Boolean = false
    ): Long {
        if (fromSsid == toSsid || bytesToMove <= 0L) return 0L
        val source = getRow(date, fromSsid) ?: return 0L
        val actualMove = minOf(bytesToMove, source.bytesUsed).coerceAtLeast(0L)
        if (actualMove <= 0L) {
            if (deleteSourceIfZero && source.bytesUsed == 0L) {
                deleteRow(date, fromSsid)
            }
            return 0L
        }
        val remaining = (source.bytesUsed - actualMove).coerceAtLeast(0L)
        if (remaining == 0L && deleteSourceIfZero) {
            deleteRow(date, fromSsid)
        } else {
            insertOrReplace(source.copy(bytesUsed = remaining))
        }
        val dest = getRow(date, toSsid)
        if (dest == null) {
            val firstTime = if (source.firstActiveTimeMs > 0L) {
                minOf(source.firstActiveTimeMs, timestampMs)
            } else {
                timestampMs
            }
            insertOrReplace(
                WifiSsidDailyUsage(
                    date = date,
                    ssid = toSsid,
                    bytesUsed = actualMove,
                    firstActiveTimeMs = firstTime,
                    lastActiveTimeMs = maxOf(source.lastActiveTimeMs, timestampMs)
                )
            )
        } else {
            val firstTime = when {
                dest.firstActiveTimeMs > 0L && source.firstActiveTimeMs > 0L ->
                    minOf(dest.firstActiveTimeMs, source.firstActiveTimeMs, timestampMs)
                dest.firstActiveTimeMs > 0L -> minOf(dest.firstActiveTimeMs, timestampMs)
                source.firstActiveTimeMs > 0L -> minOf(source.firstActiveTimeMs, timestampMs)
                else -> timestampMs
            }
            insertOrReplace(
                dest.copy(
                    bytesUsed = dest.bytesUsed + actualMove,
                    firstActiveTimeMs = firstTime,
                    lastActiveTimeMs = maxOf(dest.lastActiveTimeMs, source.lastActiveTimeMs, timestampMs)
                )
            )
        }
        return actualMove
    }
}
