package com.music.audify.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Process-wide view of the default network. It never owns or touches playback. */
object NetworkConnectivity {
    data class Status(
        val hasNetwork: Boolean = false,
        val hasInternet: Boolean = false,
        val validated: Boolean = false,
        val metered: Boolean? = null,
    ) {
        /** A validated route is required; Wi-Fi without working internet is offline. */
        val isOnline: Boolean get() = hasNetwork && hasInternet && validated
    }

    private val mutableStatus = MutableStateFlow(Status())
    val status: StateFlow<Status> = mutableStatus.asStateFlow()

    @Volatile private var initialized = false

    @Synchronized
    fun initialize(context: Context) {
        if (initialized) return
        val app = context.applicationContext
        val manager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return

        fun publish(network: Network? = manager.activeNetwork, supplied: NetworkCapabilities? = null) {
            val next = runCatching {
                if (network == null) return@runCatching Status()
                val capabilities = supplied ?: manager.getNetworkCapabilities(network)
                    ?: return@runCatching Status()
                Status(
                    hasNetwork = true,
                    hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                    validated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                    metered = manager.isActiveNetworkMetered,
                )
            }.getOrElse {
                Log.w("AudifyNetwork", "Could not read active network capabilities", it)
                Status()
            }
            mutableStatus.value = next
        }

        publish()
        try {
            manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = publish()

                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    if (runCatching { manager.activeNetwork == network }.getOrDefault(false)) {
                        publish(network, capabilities)
                    }
                }

                override fun onLost(network: Network) {
                    // A Wi-Fi -> cellular handoff can report the old network lost
                    // after the new default is already active. Re-read the default.
                    publish()
                }
            })
            initialized = true
        } catch (error: RuntimeException) {
            // Keep the initial capability snapshot usable if OEM networking
            // implementations reject callback registration.
            Log.w("AudifyNetwork", "Default network callback registration failed", error)
        }
    }
}
