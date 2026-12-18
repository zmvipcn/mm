package cn.zmvip.mm.call

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Base64
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import cn.zmvip.mm.data.SessionStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private data class LocalPeer(val host: String, val port: Int)

class LocalCallTransport(
    context: Context,
    private val store: SessionStore,
    private val selfUid: () -> Int,
    private val onSignal: (JsonObject) -> Unit
) {
    private val appContext = context.applicationContext
    private val lock = Any()
    private var scope: CoroutineScope? = null
    private var server: ServerSocket? = null
    private var udp: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile private var serverPort = 0
    @Volatile private var running = false
    @Volatile private var lastNote = ""
    private val links = ConcurrentHashMap<Int, LocalLink>()
    private val probes = ConcurrentHashMap<Int, CompletableDeferred<LocalPeer>>()
    private val seenSignals = ConcurrentHashMap<String, Long>()
    private val peerAddresses = ConcurrentHashMap<Int, InetAddress>()

    fun start() {
        synchronized(lock) {
            if (running) return
            val newScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                val socket = ServerSocket(0)
                socket.reuseAddress = true
                server = socket
                serverPort = socket.localPort
            } catch (e: Exception) {
                lastNote = "tcp-bind:${e.message}"
                newScope.cancel()
                return
            }
            try {
                val socket = DatagramSocket(null)
                socket.reuseAddress = true
                socket.broadcast = true
                socket.bind(InetSocketAddress(UDP_PORT))
                udp = socket
            } catch (e: Exception) {
                lastNote = "udp-bind:${e.message}"
                server?.close()
                server = null
                newScope.cancel()
                return
            }
            try {
                val wifi = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                multicastLock = wifi?.createMulticastLock("mm-local-call")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            } catch (_: Exception) {
            }
            scope = newScope
            running = true
            newScope.launch { acceptLoop() }
            newScope.launch { udpLoop() }
        }
    }

    fun stop() {
        synchronized(lock) {
            if (!running) return
            running = false
            server?.close()
            server = null
            udp?.close()
            udp = null
            links.values.forEach { it.close() }
            links.clear()
            probes.values.forEach { it.cancel() }
            probes.clear()
            try {
                multicastLock?.release()
            } catch (_: Exception) {
            }
            multicastLock = null
            scope?.cancel()
            scope = null
        }
    }

    fun dispose() = stop()

    fun diagnostics(): String =
        "running=$running port=$serverPort links=${links.keys.sorted()} note=$lastNote"

    fun ensureStarted(): Boolean {
        start()
        return running && serverPort > 0
    }

    suspend fun ensureLink(peerUid: Int, timeoutMs: Long = 1_500): Boolean {
        if (peerUid <= 0 || peerUid == selfUid()) return false
        links[peerUid]?.takeIf { it.isAlive }?.let { return true }
        if (!ensureStarted()) {
            lastNote = "not-started"
            return false
        }
        val endpoint = probe(peerUid, timeoutMs) ?: run {
            lastNote = "probe-timeout"
            return false
        }
        if (!connect(peerUid, endpoint)) {
            lastNote = "connect-failed"
            return false
        }
        lastNote = "linked"
        return true
    }

    fun isRunning(): Boolean = running && serverPort > 0

    fun isLinked(peerUid: Int): Boolean = links[peerUid]?.takeIf { it.isAlive } != null

    fun send(peerUid: Int, signal: CallSignal): Boolean {
        if (peerUid <= 0 || !running) return false
        val obj = buildFrame(peerUid, signal) ?: return false
        val tcp = links[peerUid]?.takeIf { it.isAlive }?.send(obj) ?: false
        val udp = sendUdpFrame(peerUid, obj)
        val lan = signal.action == "invite" && broadcast(obj)
        return tcp || udp || lan
    }

    private fun buildFrame(peerUid: Int, signal: CallSignal): JsonObject? {
        val key = store.localCallKey(peerUid) ?: return null
        val obj = JsonObject().apply {
            addProperty("type", "call")
            addProperty("t", "call")
            addProperty("call_id", signal.callId)
            addProperty("conversation_id", signal.conversationId)
            addProperty("target_uid", signal.targetUid)
            addProperty("action", signal.action)
            addProperty("media", signal.media)
            add("payload", signal.payload)
        }
        val canonical = signalKey(
            signal.callId, signal.action, selfUid(), peerUid, signal.media, signal.payload.toString()
        )
        val ts = nowSeconds()
        obj.addProperty("from_uid", selfUid())
        obj.addProperty("ts", ts)
        obj.addProperty("sig", sign("$canonical:$ts", key))
        return obj
    }

    private suspend fun probe(targetUid: Int, timeoutMs: Long): LocalPeer? {
        val current = selfUid()
        if (current <= 0 || targetUid <= 0) return null
        val key = store.localCallKey(targetUid) ?: return null
        val deferred = CompletableDeferred<LocalPeer>()
        probes[targetUid]?.cancel()
        probes[targetUid] = deferred
        try {
            repeat(3) {
                val obj = JsonObject().apply {
                    addProperty("t", "probe")
                    addProperty("from", current)
                    addProperty("to", targetUid)
                    addProperty("port", serverPort)
                }
                signProbe(obj, "probe:$current:$targetUid", key)
                broadcast(obj)
                if (deferred.isCompleted) return@repeat
                delay(180)
            }
            return withTimeoutOrNull(timeoutMs) { deferred.await() }
        } finally {
            probes.remove(targetUid, deferred)
        }
    }

    private fun connect(peerUid: Int, endpoint: LocalPeer): Boolean {
        return try {
            val socket = Socket()
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(endpoint.host, endpoint.port), 2_500)
            runCatching { peerAddresses[peerUid] = InetAddress.getByName(endpoint.host) }
            val link = LocalLink(socket, peerUid)
            links[peerUid] = link
            link.startReader()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun acceptLoop() {
        val socket = server ?: return
        while (running) {
            try {
                val client = socket.accept()
                client.tcpNoDelay = true
                LocalLink(client, 0).startReader()
            } catch (_: Exception) {
                if (!running) break
            }
        }
    }

    private fun udpLoop() {
        val socket = udp ?: return
        val buffer = ByteArray(64 * 1024)
        while (running) {
            try {
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                val text = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                if (text.length > MAX_FRAME) continue
                val obj = runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull() ?: continue
                when (obj.string("t")) {
                    "probe" -> handleProbe(obj, packet)
                    "here" -> handleHere(obj, packet)
                    "call" -> handleUdpCall(obj, packet)
                }
            } catch (_: Exception) {
                if (!running) break
            }
        }
    }

    private fun handleProbe(obj: JsonObject, packet: DatagramPacket) {
        val from = obj.int("from") ?: return
        val to = obj.int("to") ?: return
        val current = selfUid()
        if (current <= 0 || to != current || from == current) return
        val key = store.localCallKey(from) ?: return
        val ts = obj.long("ts") ?: return
        if (!fresh(ts) || !verify(obj, "probe:$from:$to", key)) return
        val port = obj.int("port") ?: return
        if (port !in 1..65535) return
        peerAddresses[from] = packet.address
        val reply = JsonObject().apply {
            addProperty("t", "here")
            addProperty("from", current)
            addProperty("to", from)
            addProperty("port", serverPort)
        }
        signProbe(reply, "here:$current:$from", key)
        sendUdp(reply, packet.address, UDP_PORT)
    }

    private fun handleHere(obj: JsonObject, packet: DatagramPacket) {
        val from = obj.int("from") ?: return
        val to = obj.int("to") ?: return
        if (to != selfUid() || from == selfUid()) return
        val key = store.localCallKey(from) ?: return
        val ts = obj.long("ts") ?: return
        if (!fresh(ts) || !verify(obj, "here:$from:$to", key)) return
        val port = obj.int("port") ?: return
        val host = packet.address?.hostAddress ?: return
        peerAddresses[from] = packet.address
        probes[from]?.complete(LocalPeer(host, port))
    }

    private fun handleUdpCall(obj: JsonObject, packet: DatagramPacket) {
        val from = obj.int("from_uid") ?: return
        val to = obj.int("target_uid") ?: return
        if (to != selfUid() || from == selfUid()) return
        val key = store.localCallKey(from) ?: return
        val action = obj.string("action") ?: return
        val callId = obj.string("call_id") ?: return
        val media = obj.string("media") ?: "audio"
        val ts = obj.long("ts") ?: return
        if (!fresh(ts)) return
        val payload = obj.getAsJsonObject("payload")?.toString().orEmpty()
        if (!verify(obj, signalKey(callId, action, from, to, media, payload), key)) return
        val sig = obj.string("sig") ?: return
        if (!acceptOnce(sig, ts)) return
        peerAddresses[from] = packet.address
        onSignal(obj)
    }

    private fun sendUdpFrame(peerUid: Int, obj: JsonObject): Boolean {
        val address = peerAddresses[peerUid] ?: return false
        val bytes = obj.toString().toByteArray(Charsets.UTF_8)
        val local = interfaceAddressFor(address)
        val socket = if (local != null) {
            runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(local, 0))
                }
            }.getOrNull()
        } else null
        val target = socket ?: udp ?: return false
        return try {
            target.send(DatagramPacket(bytes, bytes.size, address, UDP_PORT))
            true
        } catch (_: Exception) {
            false
        } finally {
            if (socket != null) socket.close()
        }
    }

    private fun broadcast(obj: JsonObject): Boolean {
        val bytes = obj.toString().toByteArray(Charsets.UTF_8)
        var sent = false
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                for (address in nif.interfaceAddresses) {
                    val inet = address.address as? Inet4Address ?: continue
                    val targets = LinkedHashSet<InetAddress>()
                    address.broadcast?.let { targets.add(it) }
                    broadcastAddress(inet, address.networkPrefixLength)?.let { targets.add(it) }
                    gatewayAddress(inet, address.networkPrefixLength)?.let { targets.add(it) }
                    if (targets.isEmpty()) continue
                    val socket = DatagramSocket(null)
                    socket.reuseAddress = true
                    socket.broadcast = true
                    socket.bind(InetSocketAddress(inet, 0))
                    try {
                        targets.forEach { target ->
                            runCatching {
                                socket.send(DatagramPacket(bytes, bytes.size, target, UDP_PORT))
                                sent = true
                            }
                        }
                    } finally {
                        socket.close()
                    }
                    targets.forEach { target ->
                        runCatching {
                            udp?.send(DatagramPacket(bytes, bytes.size, target, UDP_PORT))
                            sent = true
                        }
                    }
                }
            }
        }
        runCatching {
            udp?.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName("255.255.255.255"), UDP_PORT))
            sent = true
        }
        return sent
    }

    private fun gatewayAddress(address: Inet4Address, prefix: Short): InetAddress? {
        val raw = address.address
        if (raw.size != 4) return null
        val bits = prefix.toInt().coerceIn(0, 32)
        val mask = if (bits == 0) 0 else (-1 shl (32 - bits))
        val network = (((raw[0].toInt() and 0xff) shl 24) or
            ((raw[1].toInt() and 0xff) shl 16) or
            ((raw[2].toInt() and 0xff) shl 8) or
            (raw[3].toInt() and 0xff)) and mask
        if (bits >= 31) return null
        val gateway = network + 1
        val bytes = byteArrayOf(
            ((gateway ushr 24) and 0xff).toByte(),
            ((gateway ushr 16) and 0xff).toByte(),
            ((gateway ushr 8) and 0xff).toByte(),
            (gateway and 0xff).toByte()
        )
        return runCatching { InetAddress.getByAddress(bytes) }.getOrNull()
    }

    private fun broadcastAddress(address: Inet4Address, prefix: Short): InetAddress? {
        val raw = address.address
        if (raw.size != 4) return null
        val value = ((raw[0].toInt() and 0xff) shl 24) or
            ((raw[1].toInt() and 0xff) shl 16) or
            ((raw[2].toInt() and 0xff) shl 8) or
            (raw[3].toInt() and 0xff)
        val bits = prefix.toInt().coerceIn(0, 32)
        val mask = if (bits == 0) 0 else (-1 shl (32 - bits))
        val broadcast = value or mask.inv()
        val bytes = byteArrayOf(
            ((broadcast ushr 24) and 0xff).toByte(),
            ((broadcast ushr 16) and 0xff).toByte(),
            ((broadcast ushr 8) and 0xff).toByte(),
            (broadcast and 0xff).toByte()
        )
        return runCatching { InetAddress.getByAddress(bytes) }.getOrNull()
    }

    private fun sendUdp(obj: JsonObject, address: InetAddress, port: Int) {
        val bytes = obj.toString().toByteArray(Charsets.UTF_8)
        val local = interfaceAddressFor(address)
        if (local != null) {
            val socket = DatagramSocket(null)
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(local, 0))
            try {
                socket.send(DatagramPacket(bytes, bytes.size, address, port))
                return
            } catch (_: Exception) {
            } finally {
                socket.close()
            }
        }
        runCatching {
            udp?.send(DatagramPacket(bytes, bytes.size, address, port))
        }
    }

    private fun interfaceAddressFor(remote: InetAddress): Inet4Address? {
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                for (address in nif.interfaceAddresses) {
                    val inet = address.address as? Inet4Address ?: continue
                    if (sameSubnet(inet, address.networkPrefixLength, remote)) return inet
                }
            }
        }
        return null
    }

    private fun sameSubnet(local: Inet4Address, prefix: Short, remote: InetAddress): Boolean {
        val remoteV4 = remote as? Inet4Address ?: return false
        val a = local.address
        val b = remoteV4.address
        if (a.size != 4 || b.size != 4) return false
        val bits = prefix.toInt().coerceIn(0, 32)
        val mask = if (bits == 0) 0 else (-1 shl (32 - bits))
        val av = ((a[0].toInt() and 0xff) shl 24) or ((a[1].toInt() and 0xff) shl 16) or
            ((a[2].toInt() and 0xff) shl 8) or (a[3].toInt() and 0xff)
        val bv = ((b[0].toInt() and 0xff) shl 24) or ((b[1].toInt() and 0xff) shl 16) or
            ((b[2].toInt() and 0xff) shl 8) or (b[3].toInt() and 0xff)
        return (av and mask) == (bv and mask)
    }

    private fun signProbe(obj: JsonObject, canonical: String, key: ByteArray) {
        val ts = nowSeconds()
        obj.addProperty("ts", ts)
        obj.addProperty("sig", sign("$canonical:$ts", key))
    }

    private fun verify(obj: JsonObject, canonical: String, key: ByteArray): Boolean {
        val ts = obj.long("ts") ?: return false
        val sig = obj.string("sig") ?: return false
        val expected = sign("$canonical:$ts", key)
        return MessageDigest.isEqual(expected.toByteArray(), sig.toByteArray())
    }

    private fun sign(value: String, key: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return Base64.encodeToString(mac.doFinal(value.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun signalKey(callId: String, action: String, from: Int, to: Int, media: String, payload: String): String =
        "call:$callId:$action:$from:$to:$media:$payload"

    private fun acceptOnce(sig: String, ts: Long): Boolean {
        val now = nowSeconds()
        if (seenSignals.size > 512) {
            for ((key, expiry) in seenSignals) {
                if (expiry < now) seenSignals.remove(key, expiry)
            }
        }
        return seenSignals.putIfAbsent(sig, ts + MAX_CLOCK_SKEW * 2) == null
    }

    private fun fresh(ts: Long): Boolean {
        val now = nowSeconds()
        return ts in (now - MAX_CLOCK_SKEW)..(now + MAX_CLOCK_SKEW)
    }

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000

    private fun JsonObject.string(key: String): String? =
        get(key)?.takeIf { !it.isJsonNull }?.asString

    private fun JsonObject.int(key: String): Int? =
        get(key)?.takeIf { !it.isJsonNull }?.asInt

    private fun JsonObject.long(key: String): Long? =
        get(key)?.takeIf { !it.isJsonNull }?.asLong

    private inner class LocalLink(
        private val socket: Socket,
        @Volatile var peerUid: Int
    ) {
        private val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
        private var readerJob: Job? = null

        val isAlive: Boolean
            get() = !socket.isClosed && socket.isConnected

        fun startReader() {
            readerJob = this@LocalCallTransport.scope?.launch {
                try {
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    while (isActive && running) {
                        val line = reader.readLine() ?: break
                        if (line.length > MAX_FRAME) continue
                        val obj = runCatching { JsonParser.parseString(line).asJsonObject }.getOrNull() ?: continue
                        val from = obj.int("from_uid") ?: continue
                        if (from <= 0 || from == selfUid()) continue
                        peerAddresses[from] = socket.inetAddress
                        val key = store.localCallKey(from) ?: continue
                        val ts = obj.long("ts") ?: continue
                        if (!fresh(ts)) continue
                        val action = obj.string("action") ?: continue
                        val callId = obj.string("call_id") ?: continue
                        val to = obj.int("target_uid") ?: continue
                        val media = obj.string("media") ?: "audio"
                        if (to != selfUid()) continue
                        val payload = obj.getAsJsonObject("payload")?.toString().orEmpty()
                        if (!verify(obj, signalKey(callId, action, from, to, media, payload), key)) continue
                        val sig = obj.string("sig") ?: continue
                        if (!acceptOnce(sig, ts)) continue
                        peerUid = from
                        links[from] = this@LocalLink
                        onSignal(obj)
                    }
                } catch (_: Exception) {
                } finally {
                    close()
                }
            }
        }

        fun send(obj: JsonObject): Boolean {
            if (!isAlive) return false
            return try {
                synchronized(writer) {
                    writer.write(obj.toString())
                    writer.newLine()
                    writer.flush()
                }
                true
            } catch (_: Exception) {
                close()
                false
            }
        }

        fun close() {
            try {
                socket.close()
            } catch (_: Exception) {
            }
            if (peerUid > 0) links.remove(peerUid, this)
            readerJob?.cancel()
        }
    }

    private companion object {
        const val UDP_PORT = 47823
        const val MAX_FRAME = 128 * 1024
        const val MAX_CLOCK_SKEW = 86_400L
    }
}
