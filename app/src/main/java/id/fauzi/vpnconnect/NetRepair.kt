package id.fauzi.vpnconnect

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * "Restore internet" on Android. The system removes a VPN's routes when the service stops, so unlike the desktop
 * apps there is no leftover tunnel to clean. What the phone can do is ask Android to validate the current network
 * again, then confirm the internet really answers. Used by Settings; only offered while the VPN is disconnected.
 */
object NetRepair {

    suspend fun run(context: Context): Boolean = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val network = manager?.activeNetwork
        val caps = network?.let { manager.getNetworkCapabilities(it) }
        if (network != null && caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true) {
            // Nudge ConnectivityService to re-check this network; a stale "no internet" verdict clears here.
            try { manager.reportNetworkConnectivity(network, true) } catch (_: Exception) { }
        }
        probe()
    }

    /** Google's connectivity check: answers 204 with an empty body when the internet is really there. */
    private fun probe(): Boolean {
        return try {
            val conn = URL("https://clients3.google.com/generate_204").openConnection() as HttpURLConnection
            conn.connectTimeout = 4000
            conn.readTimeout = 4000
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            conn.responseCode == 204
        } catch (_: Exception) {
            false
        }
    }
}
