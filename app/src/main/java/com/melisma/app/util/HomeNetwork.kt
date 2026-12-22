package com.melisma.app.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.InetAddress

/** The Wi-Fi or wired network this device is on, and its own address there. */
class HomeNetwork(val network: Network, val address: InetAddress)

/**
 * Null when it is on neither. A VPN is passed over: the other device is on the network underneath.
 */
@Suppress("DEPRECATION") // allNetworks: a question asked once, where the replacement is a callback.
fun Context.homeNetwork(): HomeNetwork? {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return null
    return manager.allNetworks.firstNotNullOfOrNull { network ->
        val can = manager.getNetworkCapabilities(network) ?: return@firstNotNullOfOrNull null
        val home = can.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            can.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        if (!home || can.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return@firstNotNullOfOrNull null
        manager.getLinkProperties(network)?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
            ?.let { HomeNetwork(network, it) }
    }
}
