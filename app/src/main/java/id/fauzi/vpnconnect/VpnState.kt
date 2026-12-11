package id.fauzi.vpnconnect

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

enum class Phase { Disconnected, Connecting, Connected, Reconnecting, Disconnecting }

data class Sample(
    val rx: Float,
    val tx: Float,
    val at: Long = SystemClock.elapsedRealtimeNanos(),
    val periodNanos: Long = 1_000_000_000L,
)

data class VpnSnapshot(
    val phase: Phase = Phase.Disconnected,
    val step: String? = null,
    val connectedAt: Long? = null,
    val localIp: String? = null,
    val server: String? = null,
    val rxTotal: Long = 0,
    val txTotal: Long = 0,
    val rxRate: Float = 0f,
    val txRate: Float = 0f,
    val history: List<Sample> = emptyList(),
    val error: String? = null,
)

object VpnState {
    const val HISTORY = 64
    val flow = MutableStateFlow(VpnSnapshot())
    fun update(f: (VpnSnapshot) -> VpnSnapshot) = flow.update(f)
}

/** In-memory session log shown on the Log screen; nothing is written to disk. */
object AppLog {
    private const val MAX_LINES = 400
    val lines = MutableStateFlow<List<String>>(emptyList())
    private val clock = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)

    fun add(message: String) {
        val line = "${clock.format(java.util.Date())}  $message"
        lines.update { (it + line).takeLast(MAX_LINES) }
        android.util.Log.i("VpnConnect", message)
    }

    fun clear() {
        lines.value = emptyList()
    }

    /** `1795938937.612029 40 message` (machine-readable-output) down to the message; management chatter is dropped. */
    fun fromOpenVpn(raw: String) {
        val message = raw.split(' ', limit = 3).let { if (it.size == 3 && it[0].toDoubleOrNull() != null) it[2] else raw }
        if (message.isBlank() || message.startsWith("MANAGEMENT:")) return
        add(message)
    }
}
