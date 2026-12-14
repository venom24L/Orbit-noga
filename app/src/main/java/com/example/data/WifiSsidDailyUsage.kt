package com.example.data

import androidx.room.Entity

/**
 * Persisted daily Wi-Fi data usage per calendar date and Wi-Fi SSID.
 * Composite primary key (date, ssid) guarantees one row per day and network.
 */
@Entity(
    tableName = "wifi_ssid_daily_usage",
    primaryKeys = ["date", "ssid"]
)
data class WifiSsidDailyUsage(
    val date: String,
    val ssid: String,
    val bytesUsed: Long = 0L,
    val firstActiveTimeMs: Long = 0L,
    val lastActiveTimeMs: Long = 0L
)
