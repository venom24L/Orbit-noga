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
}
