package com.genoma.territoryconqueror.online

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the phone can reach the internet right now. The game needs it (solo too: progress is
 * saved to the account, guests included once they sign in), and asks for it while it's missing.
 *
 * "Reachable" means Android checked the connection works (NET_CAPABILITY_VALIDATED), not merely
 * that Wi-Fi is on: a café login page or a SIM without data counts as offline.
 */
class InternetMonitor(context: Context) {

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private val _online = MutableStateFlow(checkNow())
    val online: StateFlow<Boolean> = _online.asStateFlow()

    init {
        // Callbacks arrive one at a time on a system thread. They must not ask ConnectivityManager
        // for the current state (it can still report the network just lost), so they keep track
        // of the default network themselves.
        connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            private var current: Network? = null

            override fun onAvailable(network: Network) {
                current = network // its capabilities follow
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                current = network
                _online.value = capabilities.reachesInternet()
            }

            // No default network any more (a switch to another network comes as onAvailable).
            override fun onLost(network: Network) {
                if (current == null || network == current) {
                    current = null
                    _online.value = false
                }
            }
        })
    }

    /** Looks again now, for a "Try again" button. Returns whether the phone is online. */
    fun recheck(): Boolean = checkNow().also { _online.value = it }

    private fun checkNow(): Boolean =
        connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.reachesInternet() == true

    private fun NetworkCapabilities.reachesInternet(): Boolean =
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
