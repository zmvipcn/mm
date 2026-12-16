package cn.zmvip.mm.call

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.NetworkInfo
import android.net.wifi.WpsInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceInfo
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceRequest
import android.net.wifi.p2p.nsd.WifiP2pServiceInfo
import android.net.wifi.p2p.nsd.WifiP2pServiceRequest
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

class WifiDirectTransport(
    context: Context,
    private val selfUid: () -> Int
) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var scope: CoroutineScope? = null
    private var receiverRegistered = false
    private var running = false
    private var targetUid = 0
    private var peerWaiter: CompletableDeferred<WifiP2pDevice>? = null
    private var connectionWaiter: CompletableDeferred<WifiP2pInfo>? = null
    private var lastInfo: WifiP2pInfo? = null
    private var localService: WifiP2pServiceInfo? = null
    private var serviceRequest: WifiP2pServiceRequest? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> discoverServices()
                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                    @Suppress("DEPRECATION")
                    val network = intent.getParcelableExtra<NetworkInfo>(WifiP2pManager.EXTRA_NETWORK_INFO)
                    if (network?.isConnected == true) {
                        requestConnectionInfo()
                    } else {
                        lastInfo = null
                    }
                }
            }
        }
    }

    fun isSupported(): Boolean =
        appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT) && manager != null

    fun hasPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.NEARBY_WIFI_DEVICES) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun start() {
        if (running) return
        val mgr = manager ?: return
        val newChannel = runCatching {
            mgr.initialize(appContext, Looper.getMainLooper(), null)
        }.getOrNull() ?: return
        running = true
        channel = newChannel
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        }
        runCatching {
            ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiverRegistered = true
        }
        runCatching {
            mgr.setDnsSdResponseListeners(
                newChannel,
                { instanceName: String?, _: String?, device: WifiP2pDevice? ->
                    if (device != null && targetUid > 0 && instanceName == serviceName(targetUid)) {
                        peerWaiter?.complete(device)
                    }
                },
                { _: String?, txt: Map<String, String>?, device: WifiP2pDevice? ->
                    if (device != null && targetUid > 0 && txt?.get("uid")?.toIntOrNull() == targetUid) {
                        peerWaiter?.complete(device)
                    }
                }
            )
        }
        runCatching {
            val info = WifiP2pDnsSdServiceInfo.newInstance(
                serviceName(selfUid()),
                SERVICE_TYPE,
                mapOf("uid" to selfUid().toString())
            )
            localService = info
            mgr.addLocalService(newChannel, info, null)
        }
        runCatching {
            val request = WifiP2pDnsSdServiceRequest.newInstance(SERVICE_TYPE)
            serviceRequest = request
            mgr.addServiceRequest(newChannel, request, null)
        }
        discover()
        discoverServices()
    }

    fun stop() {
        if (!running) return
        running = false
        peerWaiter?.cancel()
        peerWaiter = null
        connectionWaiter?.cancel()
        connectionWaiter = null
        lastInfo = null
        val mgr = manager
        val ch = channel
        if (mgr != null && ch != null) {
            localService?.let { runCatching { mgr.removeLocalService(ch, it, null) } }
            serviceRequest?.let { runCatching { mgr.removeServiceRequest(ch, it, null) } }
            runCatching { mgr.stopPeerDiscovery(ch, null) }
        }
        localService = null
        serviceRequest = null
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(receiver) }
            receiverRegistered = false
        }
        scope?.cancel()
        scope = null
        channel = null
    }

    fun dispose() = stop()

    suspend fun ensureGroup(peerUid: Int, timeoutMs: Long = 20_000): Boolean {
        if (peerUid <= 0 || !isSupported() || !hasPermission()) return false
        start()
        lastInfo?.takeIf { it.groupFormed }?.let { return true }
        val peer = findPeer(peerUid) ?: return false
        val mgr = manager ?: return false
        val ch = channel ?: return false
        val waiter = CompletableDeferred<WifiP2pInfo>()
        connectionWaiter = waiter
        val config = WifiP2pConfig().apply {
            deviceAddress = peer.deviceAddress
            wps.setup = WpsInfo.PBC
            groupOwnerIntent = 0
        }
        val started = CompletableDeferred<Boolean>()
        runCatching {
            mgr.connect(ch, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    started.complete(true)
                }

                override fun onFailure(reason: Int) {
                    started.complete(false)
                }
            })
        }.onFailure {
            started.complete(false)
        }
        if (started.await() != true) {
            connectionWaiter = null
            return false
        }
        val info = withTimeoutOrNull(timeoutMs) { waiter.await() }
        connectionWaiter = null
        return info?.groupFormed == true
    }

    private suspend fun findPeer(peerUid: Int): WifiP2pDevice? {
        targetUid = peerUid
        repeat(3) {
            val waiter = CompletableDeferred<WifiP2pDevice>()
            peerWaiter = waiter
            discover()
            discoverServices()
            val device = withTimeoutOrNull(8_000) { waiter.await() }
            if (device != null) return device
            delay(500)
        }
        return null
    }

    private fun serviceName(uid: Int) = "mm-call-$uid"

    private fun discover() {
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching {
            mgr.discoverPeers(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {}
                override fun onFailure(reason: Int) {}
            })
        }
    }

    private fun discoverServices() {
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching {
            mgr.discoverServices(ch, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {}
                override fun onFailure(reason: Int) {}
            })
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestConnectionInfo() {
        val mgr = manager ?: return
        val ch = channel ?: return
        runCatching {
            mgr.requestConnectionInfo(ch) { info ->
                if (info?.groupFormed == true) {
                    lastInfo = info
                    connectionWaiter?.complete(info)
                }
            }
        }
    }

    companion object {
        private const val SERVICE_TYPE = "_mmcall._tcp"
    }
}
