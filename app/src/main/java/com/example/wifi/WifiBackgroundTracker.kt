package com.example.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Notification-free, Location-free background Wi-Fi connectivity observer.
 * Uses ConnectivityManager.registerDefaultNetworkCallback so session start/end
 * boundaries come directly from platform onAvailable and onLost events.
 */
object WifiBackgroundTracker {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val lock = Any()

    @Volatile
    private var isRegistered = false

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    @Volatile
    var latestWifiCapabilities: NetworkCapabilities? = null
        private set

    @Volatile
    var latestWifiNetwork: Network? = null
        private set

    private var pendingDefaultNetworkHandle: String? = null
    private var pendingDefaultNetworkTimeMs: Long = 0L

    fun registerIfNeeded(context: Context) {
        val appCtx = context.applicationContext
        synchronized(lock) {
            if (isRegistered) return
            val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            connectivityManager = cm

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val eventTimeMs = System.currentTimeMillis()
                    val caps = cm.getNetworkCapabilities(network)
                    val resolved = resolveWifiFromCallback(cm, network, caps)
                    val platformHandle = network.networkHandle.toString()

                    synchronized(lock) {
                        if (caps == null && resolved == null) {
                            pendingDefaultNetworkHandle = platformHandle
                            pendingDefaultNetworkTimeMs = eventTimeMs
                            return
                        }
                        if (pendingDefaultNetworkHandle == platformHandle) {
                            pendingDefaultNetworkHandle = null
                            pendingDefaultNetworkTimeMs = 0L
                        }
                        latestWifiNetwork = resolved?.first
                        latestWifiCapabilities = resolved?.second
                    }

                    if (resolved != null) {
                        val routerSig = WifiSsidResolver.extractRouterSignature(cm, resolved.first)
                        val optionalSsid = extractOptionalSsid(appCtx, resolved.second)
                        scope.launch {
                            try {
                                WifiSsidTrackerEngine.getInstance(appCtx).onPlatformNetworkAvailable(
                                    context = appCtx,
                                    platformNetworkHandle = platformHandle,
                                    routerSignature = routerSig,
                                    optionalSsid = optionalSsid,
                                    timestampMs = eventTimeMs
                                )
                            } catch (_: Throwable) {
                            }
                        }
                    } else {
                        scope.launch {
                            try {
                                WifiSsidTrackerEngine.getInstance(appCtx).onPlatformDefaultNetworkNonWifi(
                                    context = appCtx,
                                    timestampMs = eventTimeMs
                                )
                            } catch (_: Throwable) {
                            }
                        }
                    }
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    val eventTimeMs = System.currentTimeMillis()
                    val resolved = resolveWifiFromCallback(cm, network, networkCapabilities)
                    val platformHandle = network.networkHandle.toString()

                    val pendingAvailableTimeMs: Long?
                    synchronized(lock) {
                        if (pendingDefaultNetworkHandle == platformHandle) {
                            pendingAvailableTimeMs = pendingDefaultNetworkTimeMs
                            pendingDefaultNetworkHandle = null
                            pendingDefaultNetworkTimeMs = 0L
                        } else {
                            pendingAvailableTimeMs = null
                        }
                        latestWifiNetwork = resolved?.first
                        latestWifiCapabilities = resolved?.second
                    }

                    if (resolved != null) {
                        val routerSig = WifiSsidResolver.extractRouterSignature(cm, resolved.first)
                        val optionalSsid = extractOptionalSsid(appCtx, resolved.second)
                        if (pendingAvailableTimeMs != null) {
                            scope.launch {
                                try {
                                    WifiSsidTrackerEngine.getInstance(appCtx).onPlatformNetworkAvailable(
                                        context = appCtx,
                                        platformNetworkHandle = platformHandle,
                                        routerSignature = routerSig,
                                        optionalSsid = optionalSsid,
                                        timestampMs = pendingAvailableTimeMs
                                    )
                                } catch (_: Throwable) {
                                }
                            }
                        } else {
                            scope.launch {
                                try {
                                    WifiSsidTrackerEngine.getInstance(appCtx).onPlatformCapabilitiesChanged(
                                        context = appCtx,
                                        platformNetworkHandle = platformHandle,
                                        routerSignature = routerSig,
                                        optionalSsid = optionalSsid,
                                        timestampMs = eventTimeMs
                                    )
                                } catch (_: Throwable) {
                                }
                            }
                        }
                    } else {
                        scope.launch {
                            try {
                                WifiSsidTrackerEngine.getInstance(appCtx).onPlatformDefaultNetworkNonWifi(
                                    context = appCtx,
                                    timestampMs = pendingAvailableTimeMs ?: eventTimeMs
                                )
                            } catch (_: Throwable) {
                            }
                        }
                    }
                }

                override fun onLost(network: Network) {
                    val eventTimeMs = System.currentTimeMillis()
                    val platformHandle = network.networkHandle.toString()
                    synchronized(lock) {
                        if (pendingDefaultNetworkHandle == platformHandle) {
                            pendingDefaultNetworkHandle = null
                            pendingDefaultNetworkTimeMs = 0L
                        }
                        if (latestWifiNetwork == network || cm.activeNetwork == null) {
                            latestWifiNetwork = null
                            latestWifiCapabilities = null
                        }
                    }
                    scope.launch {
                        try {
                            WifiSsidTrackerEngine.getInstance(appCtx).onPlatformNetworkLost(
                                context = appCtx,
                                platformNetworkHandle = platformHandle,
                                timestampMs = eventTimeMs
                            )
                        } catch (_: Throwable) {
                        }
                    }
                }
            }

            try {
                cm.registerDefaultNetworkCallback(callback)
                networkCallback = callback
                isRegistered = true
            } catch (_: Throwable) {
                networkCallback = null
                isRegistered = false
            }
        }
    }

    private fun resolveWifiFromCallback(
        cm: ConnectivityManager,
        network: Network,
        caps: NetworkCapabilities?
    ): Pair<Network, NetworkCapabilities>? {
        if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return network to caps
        }
        if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
            return WifiSsidResolver.findActiveWifiNetwork(cm)
        }
        return null
    }

    private fun extractOptionalSsid(context: Context, caps: NetworkCapabilities): String? {
        if (!WifiSsidResolver.hasSsidPermission(context)) return null
        return WifiSsidResolver.extractSsidFromCapabilities(caps)
            ?: WifiSsidResolver.extractSsidFromWifiManager(context)
    }
}
