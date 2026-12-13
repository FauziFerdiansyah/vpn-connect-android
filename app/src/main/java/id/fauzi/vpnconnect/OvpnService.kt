package id.fauzi.vpnconnect

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.LocalServerSocket
import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.net.Network
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.Os
import android.util.Log
import java.io.File
import java.io.FileDescriptor
import java.net.Inet4Address
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class OvpnService : VpnService() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    companion object {
        private const val TAG = "VpnConnect"
        private const val ACTION_CONNECT = "id.fauzi.vpnconnect.CONNECT"
        private const val ACTION_DISCONNECT = "id.fauzi.vpnconnect.DISCONNECT"
        private const val CHANNEL = "vpn_status"
        private const val MAX_AUTH_FAILURES = 3

        /** First connection: long enough for a rejected TOTP to be retried in the next 30 s window. */
        private const val CONNECT_TIMEOUT_MS = 2 * 60_000L

        /** A dropped tunnel keeps traffic blocked while it retries, so retrying forever would strand the phone offline. */
        private const val RECONNECT_TIMEOUT_MS = 5 * 60_000L

        /** Wi-Fi handovers fire several callbacks in a burst; act once things stop moving. */
        private const val NETWORK_SETTLE_MS = 1500L

        fun connect(ctx: Context) =
            ctx.startForegroundService(Intent(ctx, OvpnService::class.java).setAction(ACTION_CONNECT))

        fun disconnect(ctx: Context) =
            ctx.startService(Intent(ctx, OvpnService::class.java).setAction(ACTION_DISCONNECT))
    }

    private class Route(val dest: String, val mask: String, val gateway: String)

    @Volatile private var running = false
    @Volatile private var stopping = false
    private var process: Process? = null
    private var mgmt: LocalSocket? = null
    private val writeLock = Any()

    private lateinit var profile: Profile
    private val pendingFds = ArrayDeque<FileDescriptor>()
    private var ifconfig: List<String>? = null
    private val routes = ArrayList<Route>()
    private val dns = ArrayList<String>()
    private var domain: String? = null
    private var authFailures = 0
    private var waitForNextTotp = false
    private var lastBytes: Triple<Long, Long, Long>? = null

    private val main = Handler(Looper.getMainLooper())
    private val netLock = Any()
    @Volatile private var fatal: String? = null
    @Volatile private var downSince = 0L
    @Volatile private var everConnected = false
    private var online = true
    private var holdPending = false
    private var lastHoldRelease = 0L
    @Volatile private var bestNetwork: Network? = null
    @Volatile private var bestFingerprint: String? = null
    private var sessionFingerprint: String? = null

    /** Tracks the phone's best non-VPN network, which is what the tunnel's own socket rides on. */
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) {
            bestNetwork = network
            // Interface + IPv4 only: IPv6 privacy addresses rotate on their own and are not a network change.
            bestFingerprint = lp.interfaceName + "|" +
                lp.linkAddresses.map { it.address }.filterIsInstance<Inet4Address>().map { it.hostAddress }.sorted()
            settleNetwork()
        }

        override fun onLost(network: Network) {
            if (network != bestNetwork) return
            bestNetwork = null
            bestFingerprint = null
            settleNetwork()
        }
    }

    private val evaluateNetwork = Runnable {
        if (!running || stopping) return@Runnable
        val fingerprint = bestFingerprint
        synchronized(netLock) {
            when {
                fingerprint == null -> if (online) {
                    online = false
                    AppLog.add(getString(R.string.log_net_lost))
                    // Park openvpn in its hold state instead of letting it hammer a dead link.
                    if (holdPending) main.removeCallbacks(delayedRelease) else send("signal SIGUSR1\n")
                }
                !online -> {
                    online = true
                    AppLog.add(getString(R.string.log_net_back))
                    main.removeCallbacks(delayedRelease)
                    if (holdPending) releaseHold()
                }
                VpnState.flow.value.phase == Phase.Connected && sessionFingerprint != null && fingerprint != sessionFingerprint -> {
                    AppLog.add(getString(R.string.log_net_changed))
                    sessionFingerprint = fingerprint
                    send("signal SIGUSR1\n")
                }
            }
        }
    }

    private val watchdog = object : Runnable {
        override fun run() {
            val since = downSince
            if (!running) return
            if (!stopping && since != 0L) {
                val waited = SystemClock.elapsedRealtime() - since
                if (everConnected && waited > RECONNECT_TIMEOUT_MS) {
                    return giveUp(getString(R.string.err_reconnect_timeout))
                }
                if (!everConnected && waited > CONNECT_TIMEOUT_MS) {
                    return giveUp(getString(R.string.err_connect_timeout))
                }
            }
            main.postDelayed(this, 5000)
        }
    }

    private fun settleNetwork() {
        main.removeCallbacks(evaluateNetwork)
        main.postDelayed(evaluateNetwork, NETWORK_SETTLE_MS)
    }

    private fun releaseHold() {
        holdPending = false
        lastHoldRelease = SystemClock.elapsedRealtime()
        send("hold release\nbytecount 1\nstate on\n")
    }

    private val delayedRelease = Runnable {
        synchronized(netLock) { if (running && !stopping && online && holdPending) releaseHold() }
    }

    /** `>HOLD:Waiting for hold release:N`: openvpn parks here before every (re)connect and suggests waiting N seconds. */
    private fun onHold(arg: String) = synchronized(netLock) {
        holdPending = true
        if (!online) {
            VpnState.update { it.copy(step = getString(R.string.step_wait_network)) }
            updateNotification(getString(R.string.notif_wait_network))
            return@synchronized
        }
        // A link that fails instantly would otherwise loop through hold hundreds of times a second.
        val tooSoon = SystemClock.elapsedRealtime() - lastHoldRelease < 2000
        val waitSecs = maxOf(arg.substringAfterLast(':').toLongOrNull() ?: 0, if (tooSoon) 2 else 0)
        if (waitSecs == 0L) releaseHold() else main.postDelayed(delayedRelease, waitSecs * 1000)
    }

    private fun giveUp(reason: String) {
        fatal = reason
        stopVpn()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> if (running) stopVpn() else stopSelf()
            else -> {
                startForeground(1, notification(getString(R.string.notif_connecting)), ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
                getSystemService(NotificationManager::class.java).cancel(2)
                if (!running) {
                    running = true
                    stopping = false
                    thread(name = "ovpn-session") { runSession() }
                }
            }
        }
        return START_NOT_STICKY
    }

    /** Another VPN app took over (or the user revoked us in Settings). */
    override fun onRevoke() {
        AppLog.add(getString(R.string.log_revoked))
        stopVpn()
    }

    override fun onDestroy() {
        process?.destroy()
        super.onDestroy()
    }

    private fun stopVpn() {
        if (stopping) return
        stopping = true
        VpnState.update { it.copy(phase = Phase.Disconnecting, step = null) }
        AppLog.add(getString(R.string.log_disconnecting))
        send("signal SIGINT\n")
        val p = process
        thread(name = "ovpn-reaper") {
            if (p != null && !p.waitFor(3, TimeUnit.SECONDS)) p.destroy()
        }
    }

    private fun send(text: String) {
        val socket = mgmt ?: return
        synchronized(writeLock) {
            runCatching { socket.outputStream.write(text.toByteArray()) }
        }
    }

    private fun runSession() {
        var failure: String? = null
        try {
            profile = ProfileStore.load(this)
            profile.problem()?.let { throw IllegalStateException(getString(it)) }
            VpnState.update { VpnSnapshot(phase = Phase.Connecting, server = "${profile.host}:${profile.port}") }
            AppLog.add(getString(R.string.log_connecting_to, "${profile.host}:${profile.port}", profile.proto))

            val sockFile = File(cacheDir, "mgmt.sock").apply { delete() }
            val config = Ovpn.buildConfig(profile.ovpn, profile.host, profile.port, profile.proto, sockFile.path)
            val bound = LocalSocket().apply {
                bind(LocalSocketAddress(sockFile.path, LocalSocketAddress.Namespace.FILESYSTEM))
            }
            val server = LocalServerSocket(bound.fileDescriptor)

            val libDir = applicationInfo.nativeLibraryDir
            val proc = ProcessBuilder("$libDir/libovpnexec.so", "--config", "stdin")
                .redirectErrorStream(true)
                .apply {
                    environment()["LD_LIBRARY_PATH"] = libDir
                    environment()["TMPDIR"] = cacheDir.path
                }
                .start()
            process = proc
            proc.outputStream.use { it.write(config.toByteArray()) }
            thread(name = "ovpn-stdout") {
                // The stream is torn down under us when the process is destroyed.
                runCatching {
                    proc.inputStream.bufferedReader().forEachLine { line ->
                        AppLog.fromOpenVpn(line)
                        // Bad options make openvpn exit before the management socket is up, so this is the only trace.
                        if ("Options error:" in line) {
                            fatal = getString(if (profile.hasOvpn) R.string.err_ovpn_unusable else R.string.err_needs_cert)
                        }
                    }
                }
            }
            // accept() has no timeout: if openvpn dies before dialing in, this dummy connection unblocks it.
            thread(name = "ovpn-exit-watch") {
                proc.waitFor()
                runCatching {
                    LocalSocket().apply {
                        connect(LocalSocketAddress(sockFile.path, LocalSocketAddress.Namespace.FILESYSTEM))
                        close()
                    }
                }
            }

            fatal = null
            everConnected = false
            downSince = SystemClock.elapsedRealtime()
            synchronized(netLock) {
                online = true
                holdPending = false
                lastHoldRelease = 0L
                sessionFingerprint = null
            }
            getSystemService(ConnectivityManager::class.java)
                .registerBestMatchingNetworkCallback(NetworkRequest.Builder().build(), networkCallback, main)
            // Covers starting with no network at all, where no callback ever fires.
            settleNetwork()
            main.postDelayed(watchdog, 5000)

            val socket = server.accept()
            mgmt = socket
            if (stopping) send("signal SIGINT\n")
            val input = socket.inputStream
            val buf = ByteArray(4096)
            var pending = ""
            while (true) {
                // openvpn exiting shows up as EOF or as a reset, depending on timing.
                val n = runCatching { input.read(buf) }.getOrDefault(-1)
                if (n <= 0) break
                socket.ancillaryFileDescriptors?.let(pendingFds::addAll)
                pending += String(buf, 0, n)
                while (true) {
                    val i = pending.indexOf('\n')
                    if (i < 0) break
                    handleLine(pending.substring(0, i).trimEnd('\r'))
                    pending = pending.substring(i + 1)
                }
            }
            runCatching { socket.close() }
            runCatching { server.close() }
            runCatching { bound.close() }
            sockFile.delete()
            failure = fatal ?: getString(R.string.err_openvpn_stopped).takeIf { !stopping }
        } catch (e: Exception) {
            Log.e(TAG, "sesi gagal", e)
            failure = e.message ?: getString(R.string.err_start_failed)
        } finally {
            runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback) }
            main.removeCallbacks(evaluateNetwork)
            main.removeCallbacks(watchdog)
            main.removeCallbacks(delayedRelease)
            process?.destroy()
            process = null
            mgmt = null
            lastBytes = null
            authFailures = 0
            waitForNextTotp = false
            // A finished session leaves nothing behind on screen except the reason it failed, if any.
            VpnState.flow.value = VpnSnapshot(error = failure)
            AppLog.add(failure?.let { getString(R.string.log_failed, it) } ?: getString(R.string.log_disconnected))
            running = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            // The ongoing notification is gone now; a VPN that switched itself off must not go unnoticed.
            if (failure != null) getSystemService(NotificationManager::class.java).notify(2, notification(failure, ongoing = false))
            stopSelf()
        }
    }

    private fun handleLine(line: String) {
        if (!line.startsWith(">")) {
            if (line.startsWith("ERROR")) Log.w(TAG, "mgmt: $line")
            return
        }
        val cmd = line.substring(1).substringBefore(':')
        val arg = line.substringAfter(':', "")
        when (cmd) {
            "HOLD" -> onHold(arg)
            "PASSWORD" -> onPassword(arg)
            "NEED-OK" -> Ovpn.parseNeedOk(arg)?.let(::onNeedOk)
            "STATE" -> onState(arg.split(','))
            "BYTECOUNT" -> onByteCount(arg)
            "PROXY" -> send("proxy NONE\n")
            "FATAL" -> fatal = arg
        }
    }

    private fun onPassword(arg: String) {
        if (arg.startsWith("Verification Failed")) {
            authFailures++
            AppLog.add(getString(R.string.log_auth_rejected, authFailures, MAX_AUTH_FAILURES))
            waitForNextTotp = true
            if (authFailures >= MAX_AUTH_FAILURES) {
                giveUp(getString(R.string.err_auth_rejected, authFailures))
            }
            return
        }
        if (!arg.startsWith("Need 'Auth'")) return
        if (waitForNextTotp) {
            // The server already saw the current code; replaying it fails, so wait for the next 30 s window.
            VpnState.update { it.copy(step = getString(R.string.step_wait_totp)) }
            val until = SystemClock.elapsedRealtime() + (Totp.secondsToNextWindow(System.currentTimeMillis() / 1000) + 1) * 1000
            while (!stopping && SystemClock.elapsedRealtime() < until) Thread.sleep(200)
            waitForNextTotp = false
        }
        AppLog.add(getString(R.string.log_sending_auth))
        val otp = Totp.code(profile.totpSeed, System.currentTimeMillis() / 1000)
        val password = Totp.scrv1(profile.password, otp)
        send("username 'Auth' ${Ovpn.quote(profile.username)}\npassword 'Auth' ${Ovpn.quote(password)}\n")
    }

    private fun onNeedOk(need: NeedOk) {
        val extra = need.extra
        var reply = "ok"
        when (need.what) {
            "PROTECTFD" -> pendingFds.removeFirstOrNull()?.let { fd ->
                ParcelFileDescriptor.dup(fd).use { protect(it.fd) }
                runCatching { Os.close(fd) }
            }
            "IFCONFIG" -> ifconfig = extra.split(' ')
            "ROUTE" -> extra.split(' ').let { if (it.size >= 3) routes += Route(it[0], it[1], it[2]) }
            "DNSSERVER" -> dns += extra
            "DNSDOMAIN" -> domain = extra
            "PERSIST_TUN_ACTION" -> reply = "OPEN_BEFORE_CLOSE"
            "OPENTUN" -> {
                val tun = openTun() ?: return send("needok 'OPENTUN' cancel\n")
                // The tun fd rides along as ancillary data on this reply; openvpn then owns its own copy.
                mgmt?.setFileDescriptorsForSend(arrayOf(tun.fileDescriptor))
                send("needok 'OPENTUN' ok\n")
                mgmt?.setFileDescriptorsForSend(null)
                tun.close()
                return
            }
        }
        send("needok '${need.what}' $reply\n")
    }

    private fun openTun(): ParcelFileDescriptor? {
        val cfg = ifconfig ?: return null
        val (ip, mask) = cfg
        val subnet = cfg.getOrNull(3) == "subnet"
        val builder = Builder()
            .setSession(getString(R.string.app_name))
            .setMtu(cfg.getOrNull(2)?.toIntOrNull() ?: 1500)
            .addAddress(ip, if (subnet) Ovpn.maskToPrefix(mask) else 32)
            .addDisallowedApplication(packageName)
            .setMetered(false)
            .apply { ExcludedApps.get(this@OvpnService).forEach { runCatching { addDisallowedApplication(it) } } }
            .setConfigureIntent(activityIntent())
        // Routes via the physical gateway are the server bypass; protect() already covers that on Android.
        routes.filter { !subnet || Ovpn.sameSubnet(it.gateway, ip, mask) }
            .map { Ovpn.route(it.dest, it.mask) }.distinct()
            .forEach { builder.addRoute(it.addr, it.prefix) }
        dns.distinct().forEach { builder.addDnsServer(it) }
        domain?.let { builder.addSearchDomain(it) }
        routes.clear()
        dns.clear()
        domain = null

        val tun = runCatching { builder.establish() }.onFailure { Log.e(TAG, "establish gagal", it) }.getOrNull()
        if (tun == null) {
            fatal = getString(R.string.err_tunnel_refused)
        }
        return tun
    }

    private fun onState(f: List<String>) {
        val name = f.getOrNull(1) ?: return
        when (name) {
            "CONNECTED" -> {
                authFailures = 0
                everConnected = true
                downSince = 0L
                synchronized(netLock) { sessionFingerprint = bestFingerprint }
                VpnState.update {
                    it.copy(
                        phase = Phase.Connected, step = null, error = null,
                        connectedAt = it.connectedAt ?: SystemClock.elapsedRealtime(),
                        localIp = f.getOrNull(3)?.takeIf(String::isNotEmpty),
                    )
                }
                AppLog.add(getString(R.string.log_connected, f.getOrNull(3).orEmpty()))
                updateNotification(getString(R.string.notif_connected, VpnState.flow.value.server.orEmpty()), connected = true)
            }
            "EXITING" -> Unit
            else -> {
                val step = when (name) {
                    "RESOLVE", "TCP_CONNECT", "CONNECTING" -> getString(R.string.step_contacting)
                    "WAIT" -> getString(R.string.step_wait_server)
                    "AUTH" -> getString(R.string.step_auth)
                    "GET_CONFIG" -> getString(R.string.step_config)
                    "ASSIGN_IP", "ADD_ROUTES" -> getString(R.string.step_tunnel)
                    "RECONNECTING" -> getString(R.string.step_reconnecting)
                    else -> null
                }
                if (stopping) return
                if (downSince == 0L) downSince = SystemClock.elapsedRealtime()
                VpnState.update {
                    val wasUp = it.connectedAt != null
                    it.copy(phase = if (wasUp) Phase.Reconnecting else Phase.Connecting, step = step, rxRate = 0f, txRate = 0f)
                }
                if (name == "RECONNECTING") updateNotification(getString(R.string.notif_reconnecting))
            }
        }
    }

    private fun onByteCount(arg: String) {
        val parts = arg.split(',')
        val rx = parts.getOrNull(0)?.toLongOrNull() ?: return
        val tx = parts.getOrNull(1)?.toLongOrNull() ?: return
        val now = SystemClock.elapsedRealtime()
        val last = lastBytes
        // Two reports close together would make a sliver of a bar; let the next one cover both.
        if (last != null && now - last.third < 800 && rx >= last.first && tx >= last.second) return
        lastBytes = Triple(rx, tx, now)
        if (last == null) return
        val secs = ((now - last.third) / 1000f).coerceAtLeast(0.2f)
        // Counters restart from zero after a reconnect.
        val dRx = (rx - last.first).coerceAtLeast(0)
        val dTx = (tx - last.second).coerceAtLeast(0)
        VpnState.update {
            it.copy(
                rxTotal = it.rxTotal + dRx, txTotal = it.txTotal + dTx,
                rxRate = dRx / secs, txRate = dTx / secs,
                history = (it.history + Sample(
                    dRx / secs, dTx / secs,
                    at = now * 1_000_000L,
                    periodNanos = (secs.coerceIn(0.2f, 3f) * 1e9f).toLong(),
                )).takeLast(VpnState.HISTORY),
            )
        }
    }

    private fun activityIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun notification(text: String, connected: Boolean = false, ongoing: Boolean = true): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        // Default importance (kept silent) is the lowest level that still gets an icon in the status bar.
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
            },
        )
        nm.deleteNotificationChannel("vpn")
        val stop = PendingIntent.getService(
            this, 1, Intent(this, OvpnService::class.java).setAction(ACTION_DISCONNECT), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            // The status bar draws small icons as a one-color silhouette; the green only shows in the shade.
            .setSmallIcon(if (connected) R.drawable.ic_stat_snail_on else R.drawable.ic_stat_snail)
            .setColor(if (connected) 0xFF2DB55D.toInt() else 0xFFFF7A00.toInt())
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(activityIntent())
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setOnlyAlertOnce(true)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .apply { if (ongoing) addAction(Notification.Action.Builder(null, getString(R.string.notif_disconnect), stop).build()) }
            .build()
    }

    private fun updateNotification(text: String, connected: Boolean = false) =
        getSystemService(NotificationManager::class.java).notify(1, notification(text, connected))
}
