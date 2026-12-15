package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.ocr.OcrManager
import com.example.shortcut.ShortcutNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application subclass for Orbit.
 *
 * Registered in AndroidManifest.xml via `android:name=".OrbitApp"` on `<application>`.
 */
class OrbitApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Hand the application context to OcrManager so it can initialize.
        OcrManager.setApplicationContext(this)

        // Monitor cache size asynchronously on app startup and auto-clear if >= 100MB
        CacheManager.checkAndAutoClearCache(this)

        // Initialize and sync custom persistent shortcut notification if enabled
        ShortcutNotificationManager.init(this)

        // Clean up any legacy Wi-Fi tracker notification/channel from earlier builds
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(4135)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm?.deleteNotificationChannel("wifi_ssid_tracker_channel")
            }
        } catch (_: Throwable) {
        }

        // Recover any previously open Wi-Fi session at its last sample time and register connectivity observer
        kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
        ).launch {
            try {
                com.example.wifi.WifiSsidTrackerEngine.getInstance(this@OrbitApp).recoverOnAppStart()
            } catch (_: Throwable) {
            }
            com.example.wifi.WifiBackgroundTracker.registerIfNeeded(this@OrbitApp)
        }
    }
}
