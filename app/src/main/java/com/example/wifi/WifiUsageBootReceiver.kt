package com.example.wifi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles device reboot and package replacement:
 * - Resets the stored TrafficStats baseline so rebooted kernel counters (starting at 0)
 *   are never treated as negative deltas or counted as full-boot usage.
 * - Restarts the dedicated Wi-Fi tracker foreground service if enabled.
 */
class WifiUsageBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val isBoot = action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        if (isBoot || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (isBoot) {
                        WifiSsidTrackerEngine.getInstance(appCtx).onDeviceBoot()
                    }
                    if (WifiSsidCheckpointStore(appCtx).isTrackerEnabled()) {
                        WifiUsageTrackerService.start(appCtx)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
