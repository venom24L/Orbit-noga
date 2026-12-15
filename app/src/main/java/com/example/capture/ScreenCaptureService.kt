package com.example.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Rect
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.FloatingLauncherService
import com.example.OverlayActivity
import com.example.R
import com.example.data.OrbitDatabase
import com.example.data.VaultEntry
import com.example.ocr.OcrManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated foreground service for the Vault "Scan Screen" OCR feature.
 *
 * Isolating `mediaProjection` into this on-demand service ensures that
 * [FloatingLauncherService] only needs `specialUse` in AndroidManifest.xml
 * and can start automatically on device reboot on Android 15+ (`targetSdk >= 35`).
 */
class ScreenCaptureService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "ScreenCaptureService"
        private const val CAPTURE_CHANNEL_ID = "screen_capture_channel"
        private const val CAPTURE_NOTIFICATION_ID = 4133

        const val ACTION_START_PROJECTION = "com.example.capture.ACTION_START_PROJECTION"
        const val ACTION_CAPTURE_SCREEN = "com.example.capture.ACTION_CAPTURE_SCREEN"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_CAPTURE_REGION = "extra_capture_region"
        private const val CAPTURE_SETTLE_DELAY_MS = 350L
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createCaptureChannel()
        val promoteOk = promoteToMediaProjectionForeground()
        if (!promoteOk) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_START_PROJECTION -> handleStartProjection(intent)
            ACTION_CAPTURE_SCREEN -> handleCaptureScreen(intent)
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun promoteToMediaProjectionForeground(): Boolean {
        return try {
            val notif = buildCaptureNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    CAPTURE_NOTIFICATION_ID,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(CAPTURE_NOTIFICATION_ID, notif)
            }
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start MediaProjection foreground service", t)
            false
        }
    }

    private fun handleStartProjection(intent: Intent) {
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (resultData != null) {
            ScreenCaptureManager.createProjection(this, resultCode, resultData)
        }
        notifyLauncherBubble(FloatingLauncherService.ACTION_HIDE_BUBBLE)
    }

    private fun handleCaptureScreen(intent: Intent) {
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        val region: Rect? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_CAPTURE_REGION, Rect::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_CAPTURE_REGION)
        }

        if (region == null) {
            Log.e(TAG, "ACTION_CAPTURE_SCREEN missing required region extra")
            notifyLauncherBubble(FloatingLauncherService.ACTION_SHOW_BUBBLE)
            stopSelfCleanly()
            return
        }

        if (resultData != null) {
            ScreenCaptureManager.createProjection(this, resultCode, resultData)
        } else if (!ScreenCaptureManager.hasActiveProjection()) {
            Log.e(TAG, "No active MediaProjection available")
            notifyLauncherBubble(FloatingLauncherService.ACTION_SHOW_BUBBLE)
            stopSelfCleanly()
            return
        }

        notifyLauncherBubble(FloatingLauncherService.ACTION_HIDE_BUBBLE)

        serviceScope.launch {
            try {
                delay(CAPTURE_SETTLE_DELAY_MS)
                val bitmap = ScreenCaptureManager.captureRegion(this@ScreenCaptureService, region)
                if (bitmap == null) {
                    val details = ScreenCaptureManager.lastError ?: getString(R.string.unable_take_screenshot)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            this@ScreenCaptureService,
                            getString(R.string.capture_failed_format, details),
                            Toast.LENGTH_LONG
                        ).show()
                        notifyLauncherBubble(FloatingLauncherService.ACTION_SHOW_BUBBLE)
                        reopenVaultTab()
                    }
                    return@launch
                }

                var errorText: String? = null
                val recognizedText = try {
                    OcrManager.recognize(bitmap)
                } catch (t: Throwable) {
                    errorText = t.localizedMessage ?: t.toString()
                    ""
                } finally {
                    bitmap.recycle()
                }

                if (recognizedText.isNotBlank()) {
                    val database = OrbitDatabase.getDatabase(this@ScreenCaptureService)
                    database.vaultDao().insert(
                        VaultEntry(
                            content = recognizedText,
                            source = "OCR",
                            folderId = null
                        )
                    )
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            this@ScreenCaptureService,
                            getString(R.string.saved_to_vault_short, recognizedText.take(30)),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        val msg = if (errorText != null) {
                            getString(R.string.ocr_failed_format, errorText)
                        } else {
                            getString(R.string.ocr_no_text)
                        }
                        Toast.makeText(this@ScreenCaptureService, msg, Toast.LENGTH_LONG).show()
                    }
                }

                withContext(Dispatchers.Main) {
                    notifyLauncherBubble(FloatingLauncherService.ACTION_SHOW_BUBBLE)
                    reopenVaultTab()
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Capture+OCR flow failed", t)
                withContext(Dispatchers.Main) {
                    notifyLauncherBubble(FloatingLauncherService.ACTION_SHOW_BUBBLE)
                    reopenVaultTab()
                }
            } finally {
                withContext(Dispatchers.Main) {
                    stopSelfCleanly()
                }
            }
        }
    }

    private fun notifyLauncherBubble(actionName: String) {
        if (!FloatingLauncherService.isServiceRunning.value) return
        try {
            val intent = Intent(this, FloatingLauncherService::class.java).apply {
                action = actionName
            }
            startService(intent)
        } catch (_: Throwable) {
        }
    }

    private fun reopenVaultTab() {
        try {
            val launchIntent = Intent(this, OverlayActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra("launch_tab", "vault")
            }
            startActivity(launchIntent)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to reopen OverlayActivity on Vault tab", t)
        }
    }

    private fun stopSelfCleanly() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Throwable) {
        }
        stopSelf()
    }

    private fun createCaptureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val captureChannel = NotificationChannel(
                CAPTURE_CHANNEL_ID,
                getString(R.string.notif_channel_screen_capture_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notif_channel_screen_capture_desc)
            }
            manager.createNotificationChannel(captureChannel)
        }
    }

    private fun buildCaptureNotification(): Notification {
        return NotificationCompat.Builder(this, CAPTURE_CHANNEL_ID)
            .setContentTitle(getString(R.string.orbit_reading_screen))
            .setContentText(getString(R.string.orbit_ocr_desc))
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            serviceScope.cancel()
        } catch (_: Throwable) {
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
