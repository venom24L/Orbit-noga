package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.OrbitDatabase
import com.example.wifi.WifiSsidCheckpointStore
import com.example.wifi.WifiSsidTrackerEngine
import com.example.wifi.WifiUsageViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WifiSsidTrackerTest {

    private lateinit var context: Context
    private lateinit var db: OrbitDatabase
    private lateinit var checkpointStore: WifiSsidCheckpointStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("orbit_wifi_ssid_tracker_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        db = Room.inMemoryDatabaseBuilder(context, OrbitDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        checkpointStore = WifiSsidCheckpointStore(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `attributes deltas across SSID switch and sorts descending`() = runBlocking {
        var currentDate = LocalDate.of(2026, 12, 14)
        var nowMs = 1_700_000_000_000L
        var elapsedMs = 10_000L

        val engine = WifiSsidTrackerEngine(
            dao = db.wifiSsidUsageDao(),
            checkpointStore = checkpointStore,
            dateProvider = { currentDate },
            timeProvider = { nowMs },
            elapsedProvider = { elapsedMs }
        )

        // Connect to HomeWiFi with initial counter 1000
        engine.onWifiStateObserved("HomeWiFi", 1_000L)
        // 60s sample while on HomeWiFi: +500_000 bytes
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved("HomeWiFi", 501_000L)

        // Switch to OfficeWiFi when counter is 701_000 (+200_000 attributed to HomeWiFi)
        nowMs += 30_000L
        elapsedMs += 30_000L
        engine.onWifiStateObserved("OfficeWiFi", 701_000L)

        // 60s sample on OfficeWiFi: +1_200_000 bytes, then disconnect
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved(null, 1_901_000L)

        val rows = db.wifiSsidUsageDao().getUsageForDate(currentDate.toString())
        assertEquals(2, rows.size)
        // Sorted descending: OfficeWiFi (1,200,000) then HomeWiFi (700,000)
        assertEquals("OfficeWiFi", rows[0].ssid)
        assertEquals(1_200_000L, rows[0].bytesUsed)
        assertEquals("HomeWiFi", rows[1].ssid)
        assertEquals(700_000L, rows[1].bytesUsed)
    }

    @Test
    fun `counter drop or reboot never produces negative delta or counts whole boot`() = runBlocking {
        var nowMs = 1_700_000_000_000L
        var elapsedMs = 500_000L

        val engine = WifiSsidTrackerEngine(
            dao = db.wifiSsidUsageDao(),
            checkpointStore = checkpointStore,
            dateProvider = { LocalDate.of(2026, 12, 14) },
            timeProvider = { nowMs },
            elapsedProvider = { elapsedMs }
        )

        engine.onWifiStateObserved("HomeWiFi", 10_000_000L)
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved("HomeWiFi", 10_500_000L) // +500_000

        // Simulate reboot: elapsed resets and counter resets lower (e.g., 200_000)
        engine.onDeviceBoot()
        nowMs += 120_000L
        elapsedMs = 15_000L
        engine.onWifiStateObserved("HomeWiFi", 200_000L) // Should reset baseline, add 0

        // Also test sudden counter drop without explicit boot broadcast
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved("HomeWiFi", 50_000L) // Counter went down -> baseline reset, +0

        // Subsequent positive delta after reset: +100_000
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved("HomeWiFi", 150_000L)

        val rows = db.wifiSsidUsageDao().getUsageForDate("2026-12-14")
        assertEquals(1, rows.size)
        assertEquals(600_000L, rows[0].bytesUsed)
        assertTrue(rows[0].bytesUsed >= 0L)
    }

    @Test
    fun `midnight rollover resets today usage to zero from midnight`() = runBlocking {
        var currentDate = LocalDate.of(2026, 12, 14)
        var nowMs = 1_700_000_000_000L
        var elapsedMs = 10_000L

        val engine = WifiSsidTrackerEngine(
            dao = db.wifiSsidUsageDao(),
            checkpointStore = checkpointStore,
            dateProvider = { currentDate },
            timeProvider = { nowMs },
            elapsedProvider = { elapsedMs }
        )

        engine.onWifiStateObserved("CafeNet", 1_000_000L)
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved("CafeNet", 3_000_000L) // 2 MB on Dec 14

        // Cross local midnight into Dec 15 while counter kept climbing
        currentDate = LocalDate.of(2026, 12, 15)
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved("CafeNet", 5_000_000L)

        val dec14 = db.wifiSsidUsageDao().getUsageForDate("2026-12-14")
        val dec15 = db.wifiSsidUsageDao().getUsageForDate("2026-12-15")
        assertEquals(2_000_000L, dec14[0].bytesUsed)
        assertEquals(0L, dec15[0].bytesUsed)

        // New traffic on Dec 15 starts counting from midnight baseline
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved("CafeNet", 5_400_000L)
        val dec15After = db.wifiSsidUsageDao().getUsageForDate("2026-12-15")
        assertEquals(400_000L, dec15After[0].bytesUsed)
    }

    @Test
    fun `formats bytes strictly as MB and GB`() {
        assertEquals("0.0 MB", WifiUsageViewModel.formatBytesMbGb(0L))
        assertEquals("0.50 MB", WifiUsageViewModel.formatBytesMbGb(512L * 1024L))
        assertEquals("125.0 MB", WifiUsageViewModel.formatBytesMbGb(125L * 1024L * 1024L))
        assertEquals("1.50 GB", WifiUsageViewModel.formatBytesMbGb(1536L * 1024L * 1024L))
    }

    @Test
    fun `nsm reconciliation captures missing bytes when TrafficStats under-reports without leaking pre-tracking usage`() = runBlocking {
        var nowMs = 1_700_000_000_000L
        var elapsedMs = 10_000L

        val engine = WifiSsidTrackerEngine(
            dao = db.wifiSsidUsageDao(),
            checkpointStore = checkpointStore,
            dateProvider = { LocalDate.of(2026, 12, 14) },
            timeProvider = { nowMs },
            elapsedProvider = { elapsedMs }
        )

        // Pre-existing 100 MB used earlier today before tracking started -> must NOT be added to HomeWiFi
        engine.onWifiStateObserved(
            connectedWifiSsid = "HomeWiFi",
            counterBytes = 10_000_000L,
            nsmTodayWifiBytes = 100_000_000L
        )

        // User runs 300 MB usage, but TrafficStats only saw 67 MB while NSM saw all 300 MB (total 400 MB)
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved(
            connectedWifiSsid = "HomeWiFi",
            counterBytes = 77_000_000L, // +67 MB
            nsmTodayWifiBytes = 400_000_000L // +300 MB since anchor (100 MB)
        )

        val rows = db.wifiSsidUsageDao().getUsageForDate("2026-12-14")
        assertEquals(1, rows.size)
        assertEquals("HomeWiFi", rows[0].ssid)
        assertEquals(300_000_000L, rows[0].bytesUsed)
    }

    @Test
    fun `nsm lagging flush from previous SSID never leaks into new SSID`() = runBlocking {
        var nowMs = 1_700_000_000_000L
        var elapsedMs = 10_000L

        val engine = WifiSsidTrackerEngine(
            dao = db.wifiSsidUsageDao(),
            checkpointStore = checkpointStore,
            dateProvider = { LocalDate.of(2026, 12, 14) },
            timeProvider = { nowMs },
            elapsedProvider = { elapsedMs }
        )

        engine.onWifiStateObserved("CafeWiFi", 1_000_000L, nsmTodayWifiBytes = 0L)

        // CafeWiFi uses 50 MB per TrafficStats, but NSM is lagging and only reports 45 MB at switch time
        nowMs += 30_000L
        elapsedMs += 30_000L
        engine.onWifiStateObserved("HomeWiFi", 51_000_000L, nsmTodayWifiBytes = 45_000_000L)

        // 20s later NSM flushes the remaining 5 MB from CafeWiFi while HomeWiFi used 0 bytes
        nowMs += 20_000L
        elapsedMs += 20_000L
        engine.onWifiStateObserved("HomeWiFi", 51_000_000L, nsmTodayWifiBytes = 50_000_000L)

        // Then HomeWiFi uses 10 MB
        nowMs += 20_000L
        elapsedMs += 20_000L
        engine.onWifiStateObserved("HomeWiFi", 61_000_000L, nsmTodayWifiBytes = 60_000_000L)

        val rows = db.wifiSsidUsageDao().getUsageForDate("2026-12-14")
        assertEquals(2, rows.size)
        assertEquals("CafeWiFi", rows[0].ssid)
        assertEquals(50_000_000L, rows[0].bytesUsed)
        assertEquals("HomeWiFi", rows[1].ssid)
        assertEquals(10_000_000L, rows[1].bytesUsed)
    }

    @Test
    fun `checkpoint store preserves resolved SSID per network handle`() {
        checkpointStore.saveLastResolvedNetworkSsid("net-101", "Office_5G")
        assertEquals("Office_5G", checkpointStore.getResolvedSsidForNetwork("net-101"))
        assertEquals(null, checkpointStore.getResolvedSsidForNetwork("net-202"))
        checkpointStore.clearLastResolvedNetworkSsid()
        assertEquals(null, checkpointStore.getResolvedSsidForNetwork("net-101"))
    }

    @Test
    fun `manual networks and session move fix forgot-to-switch usage accurately`() = runBlocking {
        var nowMs = 1_700_000_000_000L
        var elapsedMs = 10_000L

        val engine = WifiSsidTrackerEngine(
            dao = db.wifiSsidUsageDao(),
            checkpointStore = checkpointStore,
            manualNetworkDao = db.manualWifiNetworkDao(),
            dateProvider = { LocalDate.of(2026, 12, 14) },
            timeProvider = { nowMs },
            elapsedProvider = { elapsedMs }
        )

        engine.addManualNetwork("Winer7")
        engine.addManualNetwork("Art mac")
        engine.addManualNetwork("Attab")

        val profiles = db.manualWifiNetworkDao().getAll()
        assertEquals(listOf("Winer7", "Art mac", "Attab"), profiles.map { it.name })

        // User activates Winer7 and uses 100 MB, then forgets to switch when moving to Art mac and uses 40 MB
        checkpointStore.writeManualSessionState(
            com.example.wifi.ManualWifiSessionState(
                selectedNetwork = "Winer7",
                currentSessionNetwork = "Winer7",
                currentSessionBytes = 0L,
                currentSessionStartMs = nowMs
            )
        )
        engine.onWifiStateObserved("Winer7", 1_000_000L)
        nowMs += 60_000L
        elapsedMs += 60_000L
        engine.onWifiStateObserved("Winer7", 41_000_000L) // +40 MB tracked in current session

        // User realizes they forgot to switch and moves that 40 MB session to Art mac
        val moved = db.wifiSsidUsageDao().moveBytes(
            date = "2026-12-14",
            fromSsid = "Winer7",
            toSsid = "Art mac",
            bytesToMove = checkpointStore.readManualSessionState().currentSessionBytes,
            timestampMs = nowMs,
            deleteSourceIfZero = false
        )
        assertEquals(40_000_000L, moved)

        val rows = db.wifiSsidUsageDao().getUsageForDate("2026-12-14")
        val byName = rows.associateBy { it.ssid }
        assertEquals(0L, byName["Winer7"]?.bytesUsed ?: -1L)
        assertEquals(40_000_000L, byName["Art mac"]?.bytesUsed ?: -1L)
    }
}
