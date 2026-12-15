package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * User-defined Wi-Fi network profile for manual (Location-free) usage tracking.
 * [routerSignature] optionally stores the learned gateway/DNS fingerprint from LinkProperties
 * so Orbit can auto-detect switching back to this router without needing Location services.
 */
@Entity(tableName = "manual_wifi_networks")
data class ManualWifiNetwork(
    @PrimaryKey
    val name: String,
    val createdAtMs: Long = 0L,
    val routerSignature: String = ""
)
