package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ManualWifiNetworkDao {

    @Query("SELECT * FROM manual_wifi_networks ORDER BY createdAtMs ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ManualWifiNetwork>>

    @Query("SELECT * FROM manual_wifi_networks ORDER BY createdAtMs ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<ManualWifiNetwork>

    @Query("SELECT * FROM manual_wifi_networks WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): ManualWifiNetwork?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(network: ManualWifiNetwork)

    @Query("UPDATE manual_wifi_networks SET routerSignature = :signature WHERE name = :name")
    suspend fun updateRouterSignature(name: String, signature: String)

    @Query("DELETE FROM manual_wifi_networks WHERE name = :name")
    suspend fun deleteByName(name: String)
}
