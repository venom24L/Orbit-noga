package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.ocr.OcrManager
import com.example.shortcut.ShortcutNotificationManager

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

        // Attach silent, notification-free Wi-Fi connectivity observer
        com.example.wifi.WifiBackgroundTracker.registerIfNeeded(this)
    }
}
