package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Automatically activates Orbit's floating launcher service when the device finishes
 * booting or the app package is replaced, provided overlay permission has been granted.
 */
class OrbitBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action in SUPPORTED_ACTIONS) {
            FloatingLauncherService.startIfPermitted(context.applicationContext)
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
