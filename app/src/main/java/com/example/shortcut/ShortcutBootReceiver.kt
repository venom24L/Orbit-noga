package com.example.shortcut

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Automatically restores the persistent organized shortcut notifications after a device
 * reboot, unlock, or package update if enabled in user settings.
 */
class ShortcutBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action in SUPPORTED_ACTIONS) {
            val appCtx = context.applicationContext
            if (ShortcutNotificationPreferences.isEnabled(appCtx)) {
                ShortcutNotificationManager.syncOnBoot(appCtx)
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_REBOOT,
            Intent.ACTION_USER_UNLOCKED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
