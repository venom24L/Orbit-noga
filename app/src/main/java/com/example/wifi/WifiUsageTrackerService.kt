package com.example.wifi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Dedicated Foreground Service that continuously monitors Wi-Fi connectivity,
 * SSID transitions, and 60-second TrafficStats snapshots even when Orbit is closed.
 */
class WifiUsageTrackerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var connectivityManager: ConnectivityManager? = null
    private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var samplerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        _isServiceRunning.value = true
        createNotificationChannel()
        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        registerWifiCallback()
        startPeriodicSampler()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_REFRESH_CALLBACK) {
            reregisterWifiCallback()
        }

        val notification = buildNotification(WifiSsidTrackerEngine.activeSsidFlow.value)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to startForeground for WifiUsageTrackerService", t)
        }

        serviceScope.launch {
            try {
                WifiSsidTrackerEngine.getInstance(applicationContext)
                    .syncCurrentState(applicationContext, latestWifiCapabilities)
                refreshNotification()
            } catch (t: Throwable) {
                Log.w(TAG, "Initial Wi-Fi state sync failed", t)
            }
        }

        return START_STICKY
    }

    private fun registerWifiCallback() {
        val cm = connectivityManager ?: return
        if (wifiNetworkCallback != null) return

        val callback = createNetworkCallback()
        wifiNetworkCallback = callback

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        try {
            cm.registerNetworkCallback(request, callback)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to register Wi-Fi NetworkCallback", t)
        }
    }

    private fun reregisterWifiCallback() {
        val cm = connectivityManager ?: return
        wifiNetworkCallback?.let { cb ->
            try {
                cm.unregisterNetworkCallback(cb)
            } catch (_: Throwable) {
            }
        }
        wifiNetworkCallback = null
        synchronized(networkLock) {
            activeWifiNetworks.clear()
            resolvedSsidByNetwork.clear()
            latestWifiCapabilities = null
            latestKnownSsid = null
        }
        registerWifiCallback()
    }

    private val networkLock = Any()
    private val activeWifiNetworks = LinkedHashMap<Network, NetworkCapabilities?>()
    private val resolvedSsidByNetwork = HashMap<Network, String>()

    private fun createNetworkCallback(): ConnectivityManager.NetworkCallback {
        val handleEvent: (Network, NetworkCapabilities?, Boolean) -> Unit = { network, caps, isLost ->
            synchronized(networkLock) {
                if (isLost) {
                    activeWifiNetworks.remove(network)
                    resolvedSsidByNetwork.remove(network)
                } else {
                    activeWifiNetworks[network] = caps
                    val resolvedFromCaps = WifiSsidResolver.extractSsidFromCapabilities(caps)
                    val resolved = resolvedFromCaps ?: WifiSsidResolver.extractSsidFromWifiManager(applicationContext)
                    if (resolved != null) {
                        resolvedSsidByNetwork[network] = resolved
                        WifiSsidCheckpointStore(applicationContext)
                            .saveLastResolvedNetworkSsid(network.networkHandle.toString(), resolved)
                    }
                }

                val currentEntry = activeWifiNetworks.entries.lastOrNull()
                latestWifiCapabilities = currentEntry?.value
                latestKnownSsid = currentEntry?.key?.let { resolvedSsidByNetwork[it] }
            }

            serviceScope.launch {
                try {
                    WifiSsidTrackerEngine.getInstance(applicationContext)
                        .syncCurrentState(applicationContext, latestWifiCapabilities)
                    refreshNotification()
                } catch (t: Throwable) {
                    Log.w(TAG, "Error handling Wi-Fi callback event", t)
                }
            }
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) {
                    handleEvent(network, connectivityManager?.getNetworkCapabilities(network), false)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    handleEvent(network, networkCapabilities, false)
                }

                override fun onLost(network: Network) {
                    handleEvent(network, null, true)
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    handleEvent(network, connectivityManager?.getNetworkCapabilities(network), false)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    handleEvent(network, networkCapabilities, false)
                }

                override fun onLost(network: Network) {
                    handleEvent(network, null, true)
                }
            }
        }
    }

    private fun startPeriodicSampler() {
        if (samplerJob != null) return
        samplerJob = serviceScope.launch {
            while (isActive) {
                delay(SAMPLING_INTERVAL_MS)
                try {
                    WifiSsidTrackerEngine.getInstance(applicationContext)
                        .syncCurrentState(applicationContext, latestWifiCapabilities)
                    refreshNotification()
                } catch (t: Throwable) {
                    Log.w(TAG, "Periodic 60s Wi-Fi sample failed", t)
                }
            }
        }
    }

    private fun refreshNotification() {
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            manager.notify(NOTIFICATION_ID, buildNotification(WifiSsidTrackerEngine.activeSsidFlow.value))
        } catch (_: Throwable) {
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wifi_tracker_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.wifi_tracker_channel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(activeSsid: String?): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_WIFI_TAB, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val contentText = if (!activeSsid.isNullOrBlank()) {
            getString(R.string.wifi_tracker_notif_connected, activeSsid)
        } else if (!WifiSsidResolver.hasSsidPermission(this)) {
            getString(R.string.wifi_tracker_notif_permission_needed)
        } else {
            getString(R.string.wifi_tracker_notif_idle)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.wifi_tracker_notif_title))
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_orbit_small_monochrome)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun stopForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Throwable) {
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        serviceScope.launch {
            try {
                WifiSsidTrackerEngine.getInstance(applicationContext)
                    .syncCurrentState(applicationContext, latestWifiCapabilities)
            } catch (_: Throwable) {
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        super.onDestroy()
        _isServiceRunning.value = false
        synchronized(networkLock) {
            activeWifiNetworks.clear()
            resolvedSsidByNetwork.clear()
            latestWifiCapabilities = null
            latestKnownSsid = null
        }
        samplerJob?.cancel()
        samplerJob = null
        wifiNetworkCallback?.let { cb ->
            try {
                connectivityManager?.unregisterNetworkCallback(cb)
            } catch (_: Throwable) {
            }
        }
        wifiNetworkCallback = null
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "WifiUsageTrackerService"
        private const val CHANNEL_ID = "wifi_ssid_tracker_channel"
        private const val NOTIFICATION_ID = 4135
        const val ACTION_START = "com.example.wifi.ACTION_START_WIFI_TRACKER"
        const val ACTION_STOP = "com.example.wifi.ACTION_STOP_WIFI_TRACKER"
        const val ACTION_REFRESH_CALLBACK = "com.example.wifi.ACTION_REFRESH_WIFI_CALLBACK"
        const val EXTRA_OPEN_WIFI_TAB = "extra_open_wifi_tab"
        const val SAMPLING_INTERVAL_MS = 60_000L

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        @Volatile
        var latestWifiCapabilities: NetworkCapabilities? = null
            private set

        @Volatile
        var latestKnownSsid: String? = null
            private set

        fun start(context: Context) {
            val appCtx = context.applicationContext
            WifiSsidCheckpointStore(appCtx).setTrackerEnabled(true)
            val intent = Intent(appCtx, WifiUsageTrackerService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to start WifiUsageTrackerService right now", t)
            }
        }

        fun refreshAfterPermissionGrant(context: Context) {
            val appCtx = context.applicationContext
            if (!WifiSsidCheckpointStore(appCtx).isTrackerEnabled()) return
            val intent = Intent(appCtx, WifiUsageTrackerService::class.java).apply {
                action = ACTION_REFRESH_CALLBACK
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appCtx.startForegroundService(intent)
                } else {
                    appCtx.startService(intent)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to refresh WifiUsageTrackerService callback", t)
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            WifiSsidCheckpointStore(appCtx).setTrackerEnabled(false)
            try {
                appCtx.stopService(Intent(appCtx, WifiUsageTrackerService::class.java))
            } catch (t: Throwable) {
                Log.w(TAG, "Unable to stop WifiUsageTrackerService", t)
            }
        }

        fun syncServiceState(context: Context) {
            val appCtx = context.applicationContext
            if (WifiSsidCheckpointStore(appCtx).isTrackerEnabled() && !_isServiceRunning.value) {
                start(appCtx)
            }
        }
    }
}
