package com.example

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Automatically activates Orbit's floating launcher service when the device finishes
 * booting, unlocks, or the app package is replaced, provided overlay permission has been granted.
 */
class OrbitBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val appCtx = context.applicationContext
        if (!Settings.canDrawOverlays(appCtx) || !ThemePreferences.isServiceUserEnabled(appCtx)) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val started = FloatingLauncherService.startIfPermitted(appCtx)
                if (!started || !FloatingLauncherService.isServiceRunning.value) {
                    scheduleRetryAlarm(appCtx)
                    delay(2_500L)
                    if (!FloatingLauncherService.isServiceRunning.value) {
                        FloatingLauncherService.startIfPermitted(appCtx)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun scheduleRetryAlarm(context: Context) {
        try {
            val retryIntent = Intent(context, OrbitBootReceiver::class.java).apply {
                action = ACTION_BOOT_RETRY
            }
            val pi = PendingIntent.getBroadcast(
                context,
                4138,
                retryIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 5_000L,
                pi
            )
        } catch (_: Throwable) {
        }
    }

    companion object {
        const val ACTION_BOOT_RETRY = "com.example.ACTION_ORBIT_BOOT_RETRY"

        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_REBOOT,
            Intent.ACTION_USER_UNLOCKED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            ACTION_BOOT_RETRY
        )
    }
}
