package com.example.shortcut

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Automatically restores the persistent shortcut notification after a device reboot
 * if the feature is enabled in user settings.
 */
class ShortcutBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            if (ShortcutNotificationPreferences.isEnabled(context)) {
                ShortcutNotificationManager.syncServiceState(context)
            }
        }
    }
}
