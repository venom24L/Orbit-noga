package com.example.wifi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles device reboot, unlock, and package replacement:
 * Resets the stored TrafficStats baseline on boot so rebooted kernel counters (starting at 0)
 * are never treated as negative deltas or counted as full-boot usage,
 * and attaches the silent Wi-Fi connectivity observer.
 */
class WifiUsageBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val isBoot = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_REBOOT ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        val isUnlockOrUpdate = action == Intent.ACTION_USER_UNLOCKED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (isBoot || isUnlockOrUpdate) {
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (isBoot) {
                        WifiSsidTrackerEngine.getInstance(appCtx).onDeviceBoot()
                    }
                    WifiBackgroundTracker.registerIfNeeded(appCtx)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
