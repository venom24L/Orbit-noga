package com.example.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Notification-free, Location-free background Wi-Fi connectivity observer.
 * Attaches cleanly to the app process / FloatingLauncherService to detect Wi-Fi
 * connects, disconnects, and router changes without posting a separate Wi-Fi notification.
 */
object WifiBackgroundTracker {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    @Volatile
    private var isRegistered = false

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private val activeWifiNetworks = LinkedHashMap<Network, NetworkCapabilities?>()

    @Volatile
    var latestWifiCapabilities: NetworkCapabilities? = null
        private set

    @Volatile
    var latestWifiNetwork: Network? = null
        private set

    fun registerIfNeeded(context: Context) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            if (isRegistered) return
            val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            connectivityManager = cm

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val caps = cm.getNetworkCapabilities(network)
                    synchronized(lock) {
                        activeWifiNetworks[network] = caps
                        latestWifiNetwork = network
                        latestWifiCapabilities = caps
                    }
                    syncAsync(appCtx, caps)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    synchronized(lock) {
                        activeWifiNetworks[network] = networkCapabilities
                        latestWifiNetwork = network
                        latestWifiCapabilities = networkCapabilities
                    }
                    syncAsync(appCtx, networkCapabilities)
                }

                override fun onLost(network: Network) {
                    val remaining = synchronized(lock) {
                        activeWifiNetworks.remove(network)
                        val last = activeWifiNetworks.entries.lastOrNull()
                        latestWifiNetwork = last?.key
                        latestWifiCapabilities = last?.value
                        last?.value
                    }
                    syncAsync(appCtx, remaining)
                }
            }

            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()

            try {
                cm.registerNetworkCallback(request, callback)
                networkCallback = callback
                isRegistered = true
            } catch (_: Throwable) {
                networkCallback = null
                isRegistered = false
            }
        }
    }

    private fun syncAsync(context: Context, caps: NetworkCapabilities?) {
        scope.launch {
            try {
                WifiSsidTrackerEngine.getInstance(context).syncCurrentState(
                    context = context,
                    capabilitiesOverride = caps
                )
            } catch (_: Throwable) {
            }
        }
    }
}
