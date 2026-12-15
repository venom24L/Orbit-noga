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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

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
        assertTrue(dec15.isEmpty() || dec15[0].bytesUsed == 0L)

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
        nowMs += 100L
        engine.addManualNetwork("Art mac")
        nowMs += 100L
        engine.addManualNetwork("Attab")
        nowMs += 100L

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

    private fun epochUtc(hour: Int, minute: Int, day: Int = 15): Long {
        return LocalDateTime.of(2026, 12, day, hour, minute, 0)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
    }

    @Test
    fun `platform callbacks open and close non-overlapping sessions with last-traffic end time`() = runBlocking {
        var nowMs = epochUtc(9, 43)
        val engine = WifiSsidTrackerEngine(
            dao = db.wifiSsidUsageDao(),
            checkpointStore = checkpointStore,
            manualNetworkDao = db.manualWifiNetworkDao(),
            dateProvider = { Instant.ofEpochMilli(nowMs).atZone(ZoneOffset.UTC).toLocalDate() },
            timeProvider = { nowMs },
            zoneProvider = { ZoneOffset.UTC }
        )

        // Sampling without onAvailable must NEVER open a session
        engine.sampleOpenSessionForTest(counterBytes = 10_000_000L, timestampMs = nowMs)
        assertFalse(checkpointStore.readOpenSession().isOpen)
        assertTrue(db.wifiSsidUsageDao().getUsageForDate("2026-12-15").isEmpty())

        // 09:43 onAvailable for Art mac
        val artStart = epochUtc(9, 43)
        nowMs = artStart
        engine.onPlatformWifiAvailableForTest(
            platformNetworkHandle = "net-art",
            routerSignature = "sig-art",
            optionalSsid = "Art mac",
            counterBytes = 1_000_000L,
            timestampMs = artStart
        )
        assertTrue(checkpointStore.readOpenSession().isOpen)
        assertEquals(artStart, checkpointStore.readOpenSession().startMs)
        assertTrue(db.wifiSsidUsageDao().getUsageForDate("2026-12-15").isEmpty())

        // 16:30 real traffic delta (+10 MB)
        val artLastTraffic = epochUtc(16, 30)
        nowMs = artLastTraffic
        engine.sampleOpenSessionForTest(counterBytes = 11_000_000L, timestampMs = artLastTraffic)

        // 16:35 idle sample with 0 delta must NOT advance lastActiveTimeMs
        nowMs = epochUtc(16, 35)
        engine.sampleOpenSessionForTest(counterBytes = 11_000_000L, timestampMs = nowMs)

        // 19:02 onAvailable for Winer7 while Art mac hadn't received onLost yet -> closes Art mac at 16:30
        val winerStart = epochUtc(19, 2)
        nowMs = winerStart
        engine.onPlatformWifiAvailableForTest(
            platformNetworkHandle = "net-winer",
            routerSignature = "sig-winer",
            optionalSsid = "Winer7",
            counterBytes = 11_500_000L,
            timestampMs = winerStart
        )

        // Winer7 receives 5 MB at 20:53 then onLost at 20:55 with no new bytes
        val winerLastTraffic = epochUtc(20, 53)
        nowMs = winerLastTraffic
        engine.sampleOpenSessionForTest(counterBytes = 16_500_000L, timestampMs = winerLastTraffic)

        nowMs = epochUtc(20, 55)
        engine.onPlatformWifiLostForTest(
            platformNetworkHandle = "net-winer",
            counterBytes = 16_500_000L,
            timestampMs = nowMs
        )

        val rows = db.wifiSsidUsageDao().getUsageForDate("2026-12-15").associateBy { it.ssid }
        val artRow = rows["Art mac"]!!
        val winerRow = rows["Winer7"]!!

        // Art mac never overlaps Winer7 and ends at last real traffic (16:30), not 20:53!
        assertEquals(artStart, artRow.firstActiveTimeMs)
        assertEquals(artLastTraffic, artRow.lastActiveTimeMs)
        assertEquals(10_000_000L, artRow.bytesUsed)

        // Winer7 got only its own window delta (5 MB, not the 500 KB before its onAvailable)
        assertEquals(winerStart, winerRow.firstActiveTimeMs)
        assertEquals(winerLastTraffic, winerRow.lastActiveTimeMs)
        assertEquals(5_000_000L, winerRow.bytesUsed)
        assertTrue(artRow.lastActiveTimeMs < winerRow.firstActiveTimeMs)
        assertFalse(checkpointStore.readOpenSession().isOpen)
    }

    @Test
    fun `startup recovery closes persisted session at last sample time and cleans zero-byte rows`() = runBlocking {
        val dbDao = db.wifiSsidUsageDao()
        val startMs = epochUtc(9, 43)
        val lastSampleMs = epochUtc(16, 30)
        val muchLaterNowMs = epochUtc(22, 15)

        // Seed a legacy 0-byte placeholder row + a persisted open session from before process death
        dbDao.recordDelta("2026-12-15", "Wi-Fi Network", 0L, startMs)
        checkpointStore.writeOpenSession(
            com.example.wifi.OpenWifiSession(
                isOpen = true,
                sessionDate = "2026-12-15",
                platformNetworkHandle = "net-art",
                routerSignature = "sig-art",
                resolvedName = "",
                isNamePending = true,
                startMs = startMs,
                lastSampleMs = lastSampleMs,
                lastTrafficMs = lastSampleMs,
                lastCounterBytes = 5_000_000L,
                accumulatedBytes = 2_000_000L
            )
        )

        val recoveredEngine = WifiSsidTrackerEngine(
            dao = dbDao,
            checkpointStore = checkpointStore,
            manualNetworkDao = db.manualWifiNetworkDao(),
            dateProvider = { LocalDate.of(2026, 12, 15) },
            timeProvider = { muchLaterNowMs },
            zoneProvider = { ZoneOffset.UTC }
        )

        recoveredEngine.recoverOnAppStart()

        assertFalse(checkpointStore.readOpenSession().isOpen)
        val rows = dbDao.getUsageForDate("2026-12-15")
        // Zero-byte placeholder removed; pending session closed at lastSampleMs (16:30), NOT now (22:15)
        assertEquals(1, rows.size)
        assertEquals(WifiSsidTrackerEngine.UNKNOWN_WIFI_LABEL, rows[0].ssid)
        assertEquals(2_000_000L, rows[0].bytesUsed)
        assertEquals(startMs, rows[0].firstActiveTimeMs)
        assertEquals(lastSampleMs, rows[0].lastActiveTimeMs)
    }

    @Test
    fun `inactivity timeout closes open session after 10 minutes with no traffic`() = runBlocking {
        var nowMs = epochUtc(10, 0)
        val engine = WifiSsidTrackerEngine(
            dao = db.wifiSsidUsageDao(),
            checkpointStore = checkpointStore,
            dateProvider = { LocalDate.of(2026, 12, 15) },
            timeProvider = { nowMs },
            zoneProvider = { ZoneOffset.UTC }
        )

        engine.onPlatformWifiAvailableForTest(
            platformNetworkHandle = "net-1",
            routerSignature = "sig-1",
            optionalSsid = "HomeNet",
            counterBytes = 1_000_000L,
            timestampMs = nowMs
        )

        // Traffic at 10:05
        val lastTraffic = epochUtc(10, 5)
        nowMs = lastTraffic
        engine.sampleOpenSessionForTest(counterBytes = 3_000_000L, timestampMs = nowMs)
        assertTrue(checkpointStore.readOpenSession().isOpen)

        // 9 minutes idle -> still open
        nowMs = epochUtc(10, 14)
        engine.sampleOpenSessionForTest(counterBytes = 3_000_000L, timestampMs = nowMs)
        assertTrue(checkpointStore.readOpenSession().isOpen)

        // 10 minutes with zero traffic (10:15) -> auto-closed at lastTraffic (10:05)
        nowMs = epochUtc(10, 15)
        engine.sampleOpenSessionForTest(counterBytes = 3_000_000L, timestampMs = nowMs)
        assertFalse(checkpointStore.readOpenSession().isOpen)

        val row = db.wifiSsidUsageDao().getRow("2026-12-15", "HomeNet")!!
        assertEquals(epochUtc(10, 0), row.firstActiveTimeMs)
        assertEquals(lastTraffic, row.lastActiveTimeMs)
        assertEquals(2_000_000L, row.bytesUsed)
    }

    @Test
    fun `pending name session creates no row until resolved and merges Unknown entry cleanly`() = runBlocking {
        var nowMs = epochUtc(11, 0)
        val engine = WifiSsidTrackerEngine(
            dao = db.wifiSsidUsageDao(),
            checkpointStore = checkpointStore,
            manualNetworkDao = db.manualWifiNetworkDao(),
            dateProvider = { LocalDate.of(2026, 12, 15) },
            timeProvider = { nowMs },
            zoneProvider = { ZoneOffset.UTC }
        )

        // Session 1 starts with unresolved name, accumulates 1.5 MB, then closes -> labeled "Unknown"
        engine.onPlatformWifiAvailableForTest(
            platformNetworkHandle = "net-u1",
            routerSignature = "sig-art-router",
            optionalSsid = null,
            counterBytes = 100_000L,
            timestampMs = nowMs,
            hasSsidPermission = false
        )
        assertTrue(db.wifiSsidUsageDao().getUsageForDate("2026-12-15").isEmpty())

        nowMs = epochUtc(11, 10)
        engine.sampleOpenSessionForTest(counterBytes = 1_600_000L, timestampMs = nowMs, hasSsidPermission = false)
        // Still pending in memory; no placeholder DB row created while active
        assertTrue(db.wifiSsidUsageDao().getUsageForDate("2026-12-15").isEmpty())

        nowMs = epochUtc(11, 12)
        engine.onPlatformWifiLostForTest("net-u1", counterBytes = 1_600_000L, timestampMs = nowMs)
        val afterLost = db.wifiSsidUsageDao().getUsageForDate("2026-12-15")
        assertEquals(1, afterLost.size)
        assertEquals(WifiSsidTrackerEngine.UNKNOWN_WIFI_LABEL, afterLost[0].ssid)
        assertEquals(1_500_000L, afterLost[0].bytesUsed)

        // Session 2 connects to same router and resolves SSID "Art mac" -> merges Unknown into "Art mac"
        nowMs = epochUtc(11, 20)
        engine.onPlatformWifiAvailableForTest(
            platformNetworkHandle = "net-u2",
            routerSignature = "sig-art-router",
            optionalSsid = "Art mac",
            counterBytes = 2_000_000L,
            timestampMs = nowMs,
            hasSsidPermission = true
        )

        val afterResolve = db.wifiSsidUsageDao().getUsageForDate("2026-12-15")
        assertEquals(1, afterResolve.size)
        assertEquals("Art mac", afterResolve[0].ssid)
        assertEquals(1_500_000L, afterResolve[0].bytesUsed)
        assertNull(db.wifiSsidUsageDao().getRow("2026-12-15", WifiSsidTrackerEngine.UNKNOWN_WIFI_LABEL))
    }

    @Test
    fun `no-traffic session end equals start in formatted range`() = runBlocking {
        val startMs = epochUtc(14, 0)
        assertEquals(
            WifiUsageViewModel.formatActiveRange(startMs, startMs, isActive = false),
            WifiUsageViewModel.formatActiveRange(startMs, 0L, isActive = false)
        )
    }
}
