package com.example.wifi

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.R

enum class WifiSsidAccessStatus {
    GRANTED,
    PERMISSION_DENIED,
    LOCATION_SERVICES_DISABLED
}

data class ActiveWifiSnapshot(
    val isWifiConnected: Boolean,
    val ssid: String?,
    val accessStatus: WifiSsidAccessStatus,
    val wifiCounterBytes: Long?
)

object WifiSsidResolver {

    /**
     * Runtime permissions required to reliably read the active Wi-Fi SSID:
     * - Android 13+ (API 33+): NEARBY_WIFI_DEVICES + ACCESS_FINE_LOCATION
     *   (AOSP WifiInfo.getSSID() requires fine location even on Android 13+).
     * - Android 12 and below: ACCESS_FINE_LOCATION
     */
    fun requiredRuntimePermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun hasSsidPermission(context: Context): Boolean {
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasNearbyWifi = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
            hasNearbyWifi && hasFineLocation
        } else {
            hasFineLocation
        }
    }

    fun hasCoarseWithoutFine(context: Context): Boolean {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return hasCoarse && !hasFine
    }

    fun isLocationServiceEnabled(context: Context): Boolean {
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lm?.isLocationEnabled == true
            } else {
                true
            }
        } catch (_: Throwable) {
            true
        }
    }

    private var lastCounterTotalRx = -1L
    private var lastCounterTotalTx = -1L
    private var lastCounterMobileRx = -1L
    private var lastCounterMobileTx = -1L
    private var safeCumulativeWifiBytes = 0L

    @Synchronized
    fun readCurrentWifiCounterBytes(): Long? {
        return try {
            val totalRx = TrafficStats.getTotalRxBytes()
            val totalTx = TrafficStats.getTotalTxBytes()
            if (totalRx < 0L || totalTx < 0L) {
                return null
            }
            val mobileRx = TrafficStats.getMobileRxBytes()
            val mobileTx = TrafficStats.getMobileTxBytes()

            val anyResetOrUnset = lastCounterTotalRx < 0L || lastCounterTotalTx < 0L ||
                totalRx < lastCounterTotalRx || totalTx < lastCounterTotalTx ||
                (mobileRx >= 0L && (lastCounterMobileRx < 0L || mobileRx < lastCounterMobileRx)) ||
                (mobileTx >= 0L && (lastCounterMobileTx < 0L || mobileTx < lastCounterMobileTx))

            if (!anyResetOrUnset) {
                val deltaTotalRx = totalRx - lastCounterTotalRx
                val deltaTotalTx = totalTx - lastCounterTotalTx
                val deltaMobileRx = if (mobileRx >= 0L) (mobileRx - lastCounterMobileRx).coerceAtLeast(0L) else 0L
                val deltaMobileTx = if (mobileTx >= 0L) (mobileTx - lastCounterMobileTx).coerceAtLeast(0L) else 0L
                val deltaWifiRx = (deltaTotalRx - deltaMobileRx).coerceAtLeast(0L)
                val deltaWifiTx = (deltaTotalTx - deltaMobileTx).coerceAtLeast(0L)
                safeCumulativeWifiBytes += (deltaWifiRx + deltaWifiTx)
            }

            lastCounterTotalRx = totalRx
            lastCounterTotalTx = totalTx
            lastCounterMobileRx = mobileRx
            lastCounterMobileTx = mobileTx
            safeCumulativeWifiBytes
        } catch (_: Throwable) {
            null
        }
    }

    fun resolveSnapshot(
        context: Context,
        capabilitiesOverride: NetworkCapabilities? = null,
        checkpointStore: WifiSsidCheckpointStore? = null,
        knownSsidOverride: String? = null
    ): ActiveWifiSnapshot {
        val hasPerm = hasSsidPermission(context)
        val counter = readCurrentWifiCounterBytes()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

        val activeNetwork = cm?.activeNetwork
        val activeNetworkCaps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val activeIsWifi = activeNetworkCaps != null &&
            activeNetworkCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val activeIsVpnOrNull = activeNetworkCaps == null ||
            activeNetworkCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)

        var wifiNetwork: android.net.Network? = if (activeIsWifi) activeNetwork else null
        var wifiCaps: NetworkCapabilities? = if (activeIsWifi) activeNetworkCaps else null

        if (!activeIsWifi && activeIsVpnOrNull && cm != null) {
            @Suppress("DEPRECATION")
            val candidateNetworks = cm.allNetworks
            var fallbackWifiNet: android.net.Network? = null
            var fallbackWifiCaps: NetworkCapabilities? = null
            for (net in candidateNetworks) {
                val caps = cm.getNetworkCapabilities(net) ?: continue
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                ) {
                    if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                        wifiNetwork = net
                        wifiCaps = caps
                        break
                    } else if (fallbackWifiNet == null) {
                        fallbackWifiNet = net
                        fallbackWifiCaps = caps
                    }
                }
            }
            if (wifiNetwork == null && fallbackWifiNet != null) {
                wifiNetwork = fallbackWifiNet
                wifiCaps = fallbackWifiCaps
            }
        }

        val activeAllowsWifiOverride = activeIsWifi || activeIsVpnOrNull
        val effectiveCaps = if (capabilitiesOverride != null &&
            capabilitiesOverride.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            activeAllowsWifiOverride
        ) {
            capabilitiesOverride
        } else {
            wifiCaps
        }

        val isWifi = effectiveCaps != null &&
            effectiveCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)

        if (!isWifi) {
            checkpointStore?.clearLastResolvedNetworkSsid()
            return ActiveWifiSnapshot(
                isWifiConnected = false,
                ssid = null,
                accessStatus = if (hasPerm) WifiSsidAccessStatus.GRANTED else WifiSsidAccessStatus.PERMISSION_DENIED,
                wifiCounterBytes = counter
            )
        }

        if (!hasPerm) {
            return ActiveWifiSnapshot(
                isWifiConnected = true,
                ssid = null,
                accessStatus = WifiSsidAccessStatus.PERMISSION_DENIED,
                wifiCounterBytes = counter
            )
        }

        val ssidFromCaps = extractSsidFromCapabilities(wifiCaps)
        val ssidFromOverride = extractSsidFromCapabilities(capabilitiesOverride)
        val ssidFromWifiManager = extractSsidFromWifiManager(context)
        val rawResolvedSsid = ssidFromCaps ?: ssidFromOverride ?: ssidFromWifiManager

        val netId = wifiNetwork?.networkHandle?.toString().orEmpty()
        if (rawResolvedSsid != null && netId.isNotEmpty()) {
            checkpointStore?.saveLastResolvedNetworkSsid(netId, rawResolvedSsid)
        }

        val preservedSsid = if (rawResolvedSsid == null) {
            knownSsidOverride?.takeIf { it.isNotBlank() }
                ?: checkpointStore?.getResolvedSsidForNetwork(netId)
        } else {
            null
        }

        val locationEnabled = isLocationServiceEnabled(context)
        val accessStatus = if (rawResolvedSsid == null && preservedSsid == null && !locationEnabled) {
            WifiSsidAccessStatus.LOCATION_SERVICES_DISABLED
        } else {
            WifiSsidAccessStatus.GRANTED
        }

        // Return null when unresolved so we never create placeholder "Wi-Fi Network" rows.
        val effectiveSsid = rawResolvedSsid ?: preservedSsid

        return ActiveWifiSnapshot(
            isWifiConnected = true,
            ssid = effectiveSsid,
            accessStatus = accessStatus,
            wifiCounterBytes = counter
        )
    }

    fun findActiveWifiNetwork(cm: ConnectivityManager?): Pair<android.net.Network, NetworkCapabilities>? {
        if (cm == null) return null
        val activeNetwork = cm.activeNetwork
        val activeCaps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (activeNetwork != null && activeCaps != null && activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return activeNetwork to activeCaps
        }
        val activeIsVpnOrNull = activeCaps == null || activeCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        if (!activeIsVpnOrNull) return null

        @Suppress("DEPRECATION")
        val candidateNetworks = cm.allNetworks
        var fallback: Pair<android.net.Network, NetworkCapabilities>? = null
        for (net in candidateNetworks) {
            val caps = cm.getNetworkCapabilities(net) ?: continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            ) {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                    return net to caps
                } else if (fallback == null) {
                    fallback = net to caps
                }
            }
        }
        return fallback
    }

    data class WifiConnectivitySnapshot(
        val isWifiConnected: Boolean,
        val networkHandle: String,
        val routerSignature: String,
        val wifiCounterBytes: Long?,
        val optionalSsid: String?
    )

    /**
     * Resolves whether Wi-Fi is currently active, its kernel TrafficStats counter,
     * its Android Network handle, and its gateway/DNS router signature — all WITHOUT
     * requiring Location permission or system Location Services.
     */
    fun resolveWifiConnectivityWithoutLocation(
        context: Context,
        capabilitiesOverride: NetworkCapabilities? = null
    ): WifiConnectivitySnapshot {
        val counter = readCurrentWifiCounterBytes()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

        val activeNetwork = cm?.activeNetwork
        val activeNetworkCaps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val activeIsWifi = activeNetworkCaps != null &&
            activeNetworkCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val activeIsVpnOrNull = activeNetworkCaps == null ||
            activeNetworkCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)

        var wifiNetwork: android.net.Network? = if (activeIsWifi) activeNetwork else null
        var wifiCaps: NetworkCapabilities? = if (activeIsWifi) activeNetworkCaps else null

        if (!activeIsWifi && activeIsVpnOrNull && cm != null) {
            @Suppress("DEPRECATION")
            val candidateNetworks = cm.allNetworks
            var fallbackWifiNet: android.net.Network? = null
            var fallbackWifiCaps: NetworkCapabilities? = null
            for (net in candidateNetworks) {
                val caps = cm.getNetworkCapabilities(net) ?: continue
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                ) {
                    if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                        wifiNetwork = net
                        wifiCaps = caps
                        break
                    } else if (fallbackWifiNet == null) {
                        fallbackWifiNet = net
                        fallbackWifiCaps = caps
                    }
                }
            }
            if (wifiNetwork == null && fallbackWifiNet != null) {
                wifiNetwork = fallbackWifiNet
                wifiCaps = fallbackWifiCaps
            }
        }

        val activeAllowsWifiOverride = activeIsWifi || activeIsVpnOrNull
        val effectiveCaps = if (capabilitiesOverride != null &&
            capabilitiesOverride.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            activeAllowsWifiOverride
        ) {
            capabilitiesOverride
        } else {
            wifiCaps
        }

        val isWifi = effectiveCaps != null &&
            effectiveCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)

        if (!isWifi) {
            return WifiConnectivitySnapshot(
                isWifiConnected = false,
                networkHandle = "",
                routerSignature = "",
                wifiCounterBytes = counter,
                optionalSsid = null
            )
        }

        val netHandle = wifiNetwork?.networkHandle?.toString().orEmpty()
        val routerSig = extractRouterSignature(cm, wifiNetwork)
        val optionalSsid = if (hasSsidPermission(context)) {
            extractSsidFromCapabilities(wifiCaps)
                ?: extractSsidFromCapabilities(capabilitiesOverride)
                ?: extractSsidFromWifiManager(context)
        } else {
            null
        }

        return WifiConnectivitySnapshot(
            isWifiConnected = true,
            networkHandle = netHandle,
            routerSignature = routerSig,
            wifiCounterBytes = counter,
            optionalSsid = optionalSsid
        )
    }

    fun extractRouterSignature(cm: ConnectivityManager?, network: android.net.Network?): String {
        if (cm == null || network == null) return ""
        return try {
            val lp = cm.getLinkProperties(network) ?: return ""
            val gateway = lp.routes
                .firstOrNull { it.isDefaultRoute && it.gateway != null }
                ?.gateway?.hostAddress
                ?.trim()
                .orEmpty()
            val dns = lp.dnsServers
                .mapNotNull { it.hostAddress?.trim()?.takeIf(String::isNotEmpty) }
                .distinct()
                .sorted()
                .joinToString(",")
            val domain = lp.domains?.trim().orEmpty()
            val dhcpServer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                lp.dhcpServerAddress?.hostAddress?.trim().orEmpty()
            } else {
                ""
            }
            if (gateway.isEmpty() && dns.isEmpty() && dhcpServer.isEmpty() && domain.isEmpty()) {
                ""
            } else {
                "gw=$gateway|dhcp=$dhcpServer|dns=$dns|dom=$domain"
            }
        } catch (_: Throwable) {
            ""
        }
    }

    fun extractSsidFromCapabilities(capabilities: NetworkCapabilities?): String? {
        if (capabilities == null) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val wifiInfo = capabilities.transportInfo as? WifiInfo
            val sanitized = sanitizeSsid(wifiInfo?.ssid)
            if (sanitized != null) return sanitized
        }
        return null
    }

    @Suppress("DEPRECATION")
    internal fun extractSsidFromWifiManager(context: Context): String? {
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val info = wm?.connectionInfo
            sanitizeSsid(info?.ssid)
        } catch (_: SecurityException) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    fun sanitizeSsid(rawSsid: String?): String? {
        if (rawSsid.isNullOrBlank()) return null
        val unquoted = rawSsid.trim().removeSurrounding("\"").trim()
        if (unquoted.isEmpty()) return null
        if (unquoted.equals("<unknown ssid>", ignoreCase = true)) return null
        if (unquoted.equals("0x", ignoreCase = true)) return null
        return unquoted
    }
}
