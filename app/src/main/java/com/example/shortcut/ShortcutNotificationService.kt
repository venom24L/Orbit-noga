package com.example.shortcut

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Ongoing Foreground Service hosting custom shortcut notifications.
 *
 * Binds the foreground notification to the group summary whenever multiple shortcuts
 * are active so Android/One UI keeps them organized in a single expandable stack.
 */
class ShortcutNotificationService : Service() {

    companion object {
        private const val TAG = "ShortcutNotifService"
        val isServiceRunning = MutableStateFlow(false)
    }

    override fun onCreate() {
        super.onCreate()
        isServiceRunning.value = true
        ShortcutNotificationManager.createNotificationChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val allShortcuts = ShortcutNotificationPreferences.getAllShortcuts(this)
        val enabledShortcuts = allShortcuts.filter {
            it.isEnabled && !it.isLocked && it.packageName.isNotBlank()
        }

        if (enabledShortcuts.isEmpty() || intent?.action == ShortcutNotificationManager.ACTION_STOP) {
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        // When 2+ shortcuts are active, attach startForeground() to the group summary itself so
        // the summary cannot be torn down separately from its child notifications.
        val (foregroundId, foregroundNotification) = if (enabledShortcuts.size > 1) {
            ShortcutNotificationManager.SUMMARY_NOTIFICATION_ID to
                ShortcutNotificationManager.buildSummaryNotification(this, enabledShortcuts)
        } else {
            notificationManager?.cancel(ShortcutNotificationManager.SUMMARY_NOTIFICATION_ID)
            val single = enabledShortcuts.first()
            single.notificationId to ShortcutNotificationManager.buildNotification(this, single, sortIndex = 0)
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    foregroundId,
                    foregroundNotification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(foregroundId, foregroundNotification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to startForeground for ShortcutNotificationService", e)
        }

        if (notificationManager != null) {
            if (enabledShortcuts.size > 1) {
                enabledShortcuts.forEachIndexed { index, shortcut ->
                    try {
                        val notif = ShortcutNotificationManager.buildNotification(
                            context = this,
                            item = shortcut,
                            sortIndex = index
                        )
                        notificationManager.notify(shortcut.notificationId, notif)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to notify shortcut ${shortcut.id}", e)
                    }
                }
            }

            for (shortcut in allShortcuts.filter { !it.isEnabled || it.isLocked || it.packageName.isBlank() }) {
                try {
                    notificationManager.cancel(shortcut.notificationId)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to cancel muted shortcut ${shortcut.id}", e)
                }
            }
        }

        return START_STICKY
    }

    private fun stopForegroundCompat() {
        try {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.cancel(ShortcutNotificationManager.SUMMARY_NOTIFICATION_ID)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping foreground service", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning.value = false
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
