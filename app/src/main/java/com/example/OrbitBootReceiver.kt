package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.example.shortcut.ShortcutNotificationManager
import com.example.shortcut.ShortcutNotificationPreferences
import com.example.wifi.WifiBackgroundTracker

/**
 * Automatically activates Orbit's floating launcher service, background Wi-Fi observer,
 * and shortcut notifications synchronously inside the BOOT_COMPLETED / USER_UNLOCKED
 * exemption window when the device finishes booting, unlocks, or the app is updated.
 */
class OrbitBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val appCtx = context.applicationContext

        // Attach background Wi-Fi tracker immediately
        WifiBackgroundTracker.registerIfNeeded(appCtx)

        // Synchronously start FloatingLauncherService inside onReceive() while the
        // system's BOOT_COMPLETED / USER_UNLOCKED FGS launch exemption is active.
        if (Settings.canDrawOverlays(appCtx) && ThemePreferences.isServiceUserEnabled(appCtx)) {
            FloatingLauncherService.startIfPermitted(appCtx)
        }

        // Also restore enabled shortcut notifications synchronously on boot
        if (ShortcutNotificationPreferences.isEnabled(appCtx)) {
            ShortcutNotificationManager.syncOnBoot(appCtx)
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
