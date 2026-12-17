package cn.zmvip.mm.call

import android.content.Context
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.widget.Toast
import androidx.compose.runtime.mutableStateOf
import cn.zmvip.mm.data.SessionStore
import com.google.gson.JsonObject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RTCStats
import org.webrtc.RTCStatsCollectorCallback
import org.webrtc.RTCStatsReport
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.UUID

data class CallSignal(
    val action: String,
    val callId: String,
    val conversationId: Long,
    val targetUid: Int,
    val media: String,
    val payload: JsonObject = JsonObject()
)

data class CallSession(
    val callId: String,
    val peerUid: Int,
    val conversationId: Long,
    val peerName: String,
    val peerAvatar: String?,
    val video: Boolean,
    val outgoing: Boolean,
    val mode: CallMode = CallMode.AUTO,
    val route: SignalRoute = SignalRoute.CLOUD,
    val connected: Boolean = false,
    val connectedAt: Long = 0,
    val status: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val media: String get() = if (video) "video" else "audio"
}

data class IncomingCall(
    val callId: String,
    val fromUid: Int,
    val conversationId: Long,
    val peerName: String,
    val peerAvatar: String?,
    val video: Boolean,
    val mode: CallMode = CallMode.AUTO,
    val route: SignalRoute = SignalRoute.CLOUD,
    val createdAt: Long = System.currentTimeMillis()
) {
    val media: String get() = if (video) "video" else "audio"
}

private data class PendingOutgoing(
    val callId: String,
    val peerUid: Int,
    val conversationId: Long,
    val peerName: String,
    val peerAvatar: String?,
    val video: Boolean,
    val mode: CallMode = CallMode.AUTO,
    val route: SignalRoute = SignalRoute.CLOUD,
    val createdAt: Long = System.currentTimeMillis()
) {
    val media: String get() = if (video) "video" else "audio"
}

class CallManager(
    private val context: Context,
    private val store: SessionStore,
    private val sendCloudSignal: (CallSignal) -> Boolean,
    private val selfUid: () -> Int,
    private val selfName: () -> String,
    private val selfAvatar: () -> String?,
    private val cloudConnected: () -> Boolean,
    private val refreshLocalKey: suspend (Int) -> Unit = {}
) {
    val session = mutableStateOf<CallSession?>(null)
    val incoming = mutableStateOf<IncomingCall?>(null)
    val micMuted = mutableStateOf(false)
    val speakerOn = mutableStateOf(false)
    val hasRemoteVideo = mutableStateOf(false)
    val mode = mutableStateOf(CallMode.AUTO)
    val channel = mutableStateOf(CallChannelState())

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val local = LocalCallTransport(context, store, selfUid) { data ->
        scope.launch { onSignal(data, SignalRoute.LOCAL) }
    }

    private var eglBase: EglBase? = null
    private var factory: PeerConnectionFactory? = null
    private var audioModule: JavaAudioDeviceModule? = null
    private var peer: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var videoSource: VideoSource? = null
    private var videoTrack: VideoTrack? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var localSink: SurfaceViewRenderer? = null
    private var remoteSink: SurfaceViewRenderer? = null
    private var remoteDescSet = false
    private val pendingIce = mutableListOf<IceCandidate>()
    private var timeoutJob: Job? = null
    private var switchTimeoutJob: Job? = null
    private var statsJob: Job? = null
    private var routeMonitorJob: Job? = null
    private var peerRoute = SignalRoute.CLOUD
    private var pendingOutgoing: PendingOutgoing? = null
    private var inviteFallbackJob: Job? = null
    private var ringtone: Ringtone? = null
    private var audioConfigured = false
    private var previousAudioMode = AudioManager.MODE_NORMAL
    private var previousSpeaker = false

    fun eglContext(): EglBase.Context = ensureEglBase().eglBaseContext

    fun startOutgoing(
        peerUid: Int,
        conversationId: Long,
        peerName: String,
        peerAvatar: String?,
        selfName: String,
        selfAvatar: String?,
        video: Boolean
    ) {
        clearStaleState()
        if (session.value != null || incoming.value != null || pendingOutgoing != null) return
        val callId = UUID.randomUUID().toString()
        val pending = PendingOutgoing(callId, peerUid, conversationId, peerName, peerAvatar, video, CallMode.AUTO, SignalRoute.CLOUD)
        pendingOutgoing = pending
        scope.launch {
            val route = resolveRoute(peerUid)
            val current = pendingOutgoing ?: return@launch
            if (current.callId != callId) return@launch
            if (route == null) {
                pendingOutgoing = null
                showToastMessage(routeFailureMessage())
                return@launch
            }
            val payload = JsonObject().apply {
                addProperty("from_name", selfName)
                addProperty("mode", CallMode.AUTO.key)
                if (!selfAvatar.isNullOrBlank()) addProperty("from_avatar", selfAvatar)
            }
            var activeRoute = route
            if (!sendSignal(CallSignal("invite", callId, conversationId, peerUid, pending.media, payload), activeRoute)) {
                if (activeRoute == SignalRoute.LOCAL && cloudConnected()) {
                    activeRoute = SignalRoute.CLOUD
                    if (!sendSignal(CallSignal("invite", callId, conversationId, peerUid, pending.media, payload), activeRoute)) {
                        pendingOutgoing = null
                        showToastMessage("网络未连接，无法发起通话")
                        return@launch
                    }
                } else {
                    pendingOutgoing = null
                    showToastMessage("网络未连接，无法发起通话")
                    return@launch
                }
            }
            pendingOutgoing = null
            session.value = CallSession(
                callId = callId,
                peerUid = peerUid,
                conversationId = conversationId,
                peerName = peerName,
                peerAvatar = peerAvatar,
                video = video,
                outgoing = true,
                mode = CallMode.AUTO,
                route = activeRoute,
                status = if (video) "正在呼叫视频通话…" else "正在呼叫语音通话…"
            )
            channel.value = CallChannelState(
                signaling = if (activeRoute == SignalRoute.LOCAL) SignalingPath.LOCAL else SignalingPath.CLOUD
            )
            startTimeout(45_000) {
                if (session.value?.callId == callId && session.value?.connected != true) {
                    finish("无人接听", showToast = true)
                }
            }
            if (activeRoute == SignalRoute.LOCAL) {
                scheduleInviteFallback(callId, peerUid, conversationId, pending.media, payload)
            }
        }
    }

    private fun scheduleInviteFallback(
        callId: String,
        peerUid: Int,
        conversationId: Long,
        media: String,
        payload: JsonObject
    ) {
        inviteFallbackJob?.cancel()
        inviteFallbackJob = scope.launch {
            var waited = 0L
            var switched = false
            while (waited < 20_000L) {
                val current = session.value ?: return@launch
                if (current.callId != callId || current.connected || current.route != SignalRoute.LOCAL) return@launch
                delay(800)
                waited += 800
                val latest = session.value ?: return@launch
                if (latest.callId != callId || latest.connected || latest.route != SignalRoute.LOCAL) return@launch
                sendSignal(
                    CallSignal("invite", callId, conversationId, peerUid, media, payload),
                    SignalRoute.LOCAL
                )
                if (!switched && waited >= 4_800 && cloudConnected()) {
                    switched = true
                    sendDiag(callId, conversationId, peerUid, media, "local_invite_timeout")
                    if (sendCloudSignal(CallSignal("invite", callId, conversationId, peerUid, media, payload))) {
                        session.value = latest.copy(route = SignalRoute.CLOUD, status = "正在接通…")
                        channel.value = CallChannelState(signaling = SignalingPath.CLOUD)
                        return@launch
                    }
                }
            }
        }
    }

    private fun sendDiag(callId: String, conversationId: Long, peerUid: Int, media: String, stage: String) {
        if (conversationId <= 0 || peerUid <= 0) return
        val payload = JsonObject().apply {
            addProperty("stage", stage)
            addProperty("route", session.value?.route?.name ?: "")
            addProperty("transport", local.diagnostics())
        }
        sendCloudSignal(CallSignal("diag", callId, conversationId, peerUid, media, payload))
    }

    private fun clearStaleState(now: Long = System.currentTimeMillis()) {
        val s = session.value
        if (s != null && !s.connected && now - s.createdAt >= 60_000) {
            session.value = null
            cleanupPeer()
            restoreAudio()
        }
        val inc = incoming.value
        if (inc != null && now - inc.createdAt >= 65_000) {
            incoming.value = null
            stopRingtone()
        }
        val p = pendingOutgoing
        if (p != null && now - p.createdAt >= 20_000) pendingOutgoing = null
    }

    fun acceptIncoming() {
        val call = incoming.value ?: return
        incoming.value = null
        stopRingtone()
        timeoutJob?.cancel()
        session.value = CallSession(
            callId = call.callId,
            peerUid = call.fromUid,
            conversationId = call.conversationId,
            peerName = call.peerName,
            peerAvatar = call.peerAvatar,
            video = call.video,
            outgoing = false,
            mode = call.mode,
            route = call.route,
            status = "正在接通…"
        )
        channel.value = CallChannelState(
            signaling = if (call.route == SignalRoute.LOCAL) SignalingPath.LOCAL else SignalingPath.CLOUD
        )
        sendSignal(CallSignal("accept", call.callId, call.conversationId, call.fromUid, call.media), call.route)
        startTimeout(45_000) {
            if (session.value?.callId == call.callId && session.value?.connected != true) finish("接通超时", showToast = true)
        }
        scheduleLocalFallback(call.callId)
    }

    private fun scheduleLocalFallback(callId: String) {
        scope.launch {
            delay(4_000)
            val current = session.value ?: return@launch
            if (current.callId != callId || current.connected || current.route != SignalRoute.LOCAL) return@launch
            if (!cloudConnected() || selfUid() >= current.peerUid) return@launch
            initiateAutoSwitch(current, SignalRoute.CLOUD)
        }
    }

    fun rejectIncoming() {
        val call = incoming.value ?: return
        sendSignal(CallSignal("reject", call.callId, call.conversationId, call.fromUid, call.media), call.route)
        incoming.value = null
        stopRingtone()
        timeoutJob?.cancel()
    }

    fun hangup() {
        if (incoming.value != null) {
            rejectIncoming()
            return
        }
        val current = session.value ?: return
        finish(if (current.connected) "通话已结束" else "已取消")
    }

    fun toggleMute(): Boolean {
        val muted = !micMuted.value
        micMuted.value = muted
        audioTrack?.setEnabled(!muted)
        return muted
    }

    fun toggleSpeaker(): Boolean {
        val enabled = !speakerOn.value
        speakerOn.value = enabled
        audioManager?.isSpeakerphoneOn = enabled
        return enabled
    }

    fun switchCamera() {
        try {
            videoCapturer?.switchCamera(null)
        } catch (_: Exception) {
        }
    }

    fun attachLocalRenderer(renderer: SurfaceViewRenderer) {
        localSink = renderer
        videoTrack?.addSink(renderer)
    }

    fun detachLocalRenderer(renderer: SurfaceViewRenderer) {
        videoTrack?.removeSink(renderer)
        if (localSink === renderer) localSink = null
    }

    fun attachRemoteRenderer(renderer: SurfaceViewRenderer) {
        remoteSink = renderer
        remoteVideoTrack?.addSink(renderer)
    }

    fun detachRemoteRenderer(renderer: SurfaceViewRenderer) {
        remoteVideoTrack?.removeSink(renderer)
        if (remoteSink === renderer) remoteSink = null
    }

    fun onSignal(data: JsonObject, route: SignalRoute = SignalRoute.CLOUD) {
        val callId = data.get("call_id")?.takeIf { !it.isJsonNull }?.asString ?: return
        val action = data.get("action")?.takeIf { !it.isJsonNull }?.asString ?: return
        val fromUid = data.get("from_uid")?.takeIf { !it.isJsonNull }?.asInt ?: 0
        val conversationId = data.get("conversation_id")?.takeIf { !it.isJsonNull }?.asLong ?: 0L
        val media = data.get("media")?.takeIf { !it.isJsonNull }?.asString ?: "audio"
        val payload = data.getAsJsonObject("payload") ?: JsonObject()
        val requestedMode = CallMode.fromKey(payload.get("mode")?.takeIf { !it.isJsonNull }?.asString)
        when (action) {
            "invite" -> {
                val now = System.currentTimeMillis()
                val activeSession = session.value?.takeIf { it.connected || now - it.createdAt < 60_000 }
                val activeIncoming = incoming.value?.takeIf { now - it.createdAt < 65_000 }
                val activePending = pendingOutgoing?.takeIf { now - it.createdAt < 20_000 }
                if (activeSession != null || activeIncoming != null || activePending != null) {
                    if (activeIncoming?.callId == callId) {
                        if (activeIncoming.route != route) {
                            incoming.value = activeIncoming.copy(route = route)
                            channel.value = CallChannelState(
                                signaling = if (route == SignalRoute.LOCAL) SignalingPath.LOCAL else SignalingPath.CLOUD
                            )
                        } else if (route == SignalRoute.LOCAL) {
                            sendSignal(
                                CallSignal("ringing", callId, conversationId, fromUid, media),
                                SignalRoute.LOCAL
                            )
                        }
                        return
                    }
                    if (activeSession?.callId == callId) return
                    sendSignal(CallSignal("busy", callId, conversationId, fromUid, media), route)
                    return
                }
                if (session.value != null) {
                    session.value = null
                    cleanupPeer()
                    restoreAudio()
                }
                if (incoming.value != null) {
                    incoming.value = null
                    stopRingtone()
                }
                pendingOutgoing = null
                val name = payload.get("from_name")?.takeIf { !it.isJsonNull }?.asString
                    ?.takeIf { it.isNotBlank() } ?: "MM 用户"
                val avatar = payload.get("from_avatar")?.takeIf { !it.isJsonNull }?.asString
                incoming.value = IncomingCall(
                    callId = callId,
                    fromUid = fromUid,
                    conversationId = conversationId,
                    peerName = name,
                    peerAvatar = avatar,
                    video = media == "video",
                    mode = requestedMode,
                    route = route
                )
                startRingtone()
                if (route == SignalRoute.LOCAL) {
                    sendSignal(CallSignal("ringing", callId, conversationId, fromUid, media), SignalRoute.LOCAL)
                    sendDiag(callId, conversationId, fromUid, media, "local_invite_received")
                }
                startTimeout(60_000) {
                    if (incoming.value?.callId == callId) {
                        sendSignal(CallSignal("reject", callId, conversationId, fromUid, media), route)
                        incoming.value = null
                        stopRingtone()
                    }
                }
            }

            "ringing" -> {
                val current = session.value
                if (current != null && current.callId == callId && current.outgoing) {
                    inviteFallbackJob?.cancel()
                    if (current.route == SignalRoute.LOCAL) {
                        sendDiag(callId, current.conversationId, current.peerUid, current.media, "local_ringing")
                    }
                    updateSession {
                        it.copy(status = if (it.video) "对方已响铃…" else "对方已响铃…")
                    }
                    return
                }
                val pending = pendingOutgoing ?: return
                if (pending.callId != callId) return
                pendingOutgoing = null
                timeoutJob?.cancel()
                session.value = CallSession(
                    callId = pending.callId,
                    peerUid = pending.peerUid,
                    conversationId = pending.conversationId,
                    peerName = pending.peerName,
                    peerAvatar = pending.peerAvatar,
                    video = pending.video,
                    outgoing = true,
                    mode = pending.mode,
                    route = pending.route,
                    status = if (pending.video) "正在呼叫视频通话…" else "正在呼叫语音通话…"
                )
                channel.value = CallChannelState(
                    signaling = if (pending.route == SignalRoute.LOCAL) SignalingPath.LOCAL else SignalingPath.CLOUD
                )
                startTimeout(45_000) {
                    if (session.value?.callId == callId && session.value?.connected != true) {
                        finish("无人接听", showToast = true)
                    }
                }
            }

            "accept" -> {
                val current = session.value ?: return
                if (current.callId != callId || !current.outgoing || current.peerUid != fromUid) return
                inviteFallbackJob?.cancel()
                if (current.route == SignalRoute.LOCAL) {
                    sendDiag(callId, current.conversationId, current.peerUid, current.media, "local_accept")
                }
                updateSession { it.copy(status = "正在接通…") }
                ensurePeer(current.video, current.route)
                createOffer()
                startTimeout(45_000) {
                    if (session.value?.callId == callId && session.value?.connected != true) finish("接通超时", showToast = true)
                }
                scheduleLocalFallback(callId)
            }

            "offer" -> {
                val current = session.value ?: return
                if (current.callId != callId || current.outgoing || current.peerUid != fromUid) return
                ensurePeer(current.video, current.route)
                setRemoteDescription(payload) { createAnswer() }
            }

            "answer" -> {
                val current = session.value ?: return
                if (current.callId != callId || !current.outgoing || current.peerUid != fromUid) return
                setRemoteDescription(payload)
            }

            "ice" -> {
                val current = session.value ?: return
                if (current.callId != callId || current.peerUid != fromUid) return
                addRemoteIce(payload)
            }

            "renegotiate" -> {
                val current = session.value ?: return
                if (current.callId != callId || current.peerUid != fromUid) return
                val targetRoute = if (payload.get("route")?.takeIf { !it.isJsonNull }?.asString == "local") {
                    SignalRoute.LOCAL
                } else {
                    SignalRoute.CLOUD
                }
                applyRenegotiation(current, targetRoute)
                if (selfUid() < current.peerUid) createOffer()
            }

            "reject" -> endFromRemote(callId, "对方已拒绝", showToast = true)
            "busy" -> endFromRemote(callId, "对方忙线中", showToast = true)
            "unavailable" -> {
                if (pendingOutgoing?.callId == callId) {
                    pendingOutgoing = null
                    timeoutJob?.cancel()
                    showToastMessage("对方不在线，无法发起通话")
                } else {
                    endFromRemote(callId, "对方不在线", showToast = true)
                }
            }
            "hangup", "end", "cancel" -> {
                val ringing = incoming.value?.callId == callId
                val connected = session.value?.connected == true
                endFromRemote(callId, if (ringing) "对方已取消" else "通话已结束", showToast = ringing || !connected)
            }
        }
    }

    fun startLocal() {
        local.start()
    }

    suspend fun probeLocal(peerUid: Int, timeoutMs: Long = 900): Boolean =
        local.ensureLink(peerUid, timeoutMs)

    fun isLocalLinked(peerUid: Int): Boolean = local.isLinked(peerUid)

    fun stopLocal() {
        if (session.value == null && incoming.value == null) {
            local.stop()
        }
    }

    private fun applyRenegotiation(current: CallSession, route: SignalRoute) {
        if (current.route == route) {
            channel.value = channel.value.copy(switching = false)
            return
        }
        cleanupPeer(keepChannel = true)
        peerRoute = route
        updateSession {
            it.copy(mode = CallMode.AUTO, route = route, status = "正在切换连接方式…")
        }
        channel.value = CallChannelState(
            signaling = if (route == SignalRoute.LOCAL) SignalingPath.LOCAL else SignalingPath.CLOUD,
            switching = true
        )
        ensurePeer(current.video, route)
        startTimeout(45_000) {
            val latest = session.value
            if (latest?.callId == current.callId && latest.connected != true) {
                finish("接通超时", showToast = true)
            }
        }
    }

    private suspend fun resolveRoute(peerUid: Int): SignalRoute? =
        withContext(Dispatchers.IO) {
            if (store.localCallKey(peerUid) == null) {
                withTimeoutOrNull(1_500) { runCatching { refreshLocalKey(peerUid) } }
            }
            when {
                local.ensureLink(peerUid, 900) -> SignalRoute.LOCAL
                store.localCallKey(peerUid) != null && local.isRunning() -> SignalRoute.LOCAL
                cloudConnected() -> SignalRoute.CLOUD
                else -> null
            }
        }

    private fun routeFailureMessage(): String = "暂时无法建立通话，请检查网络或处于同一局域网/热点"

    private fun startRouteMonitor() {
        routeMonitorJob?.cancel()
        routeMonitorJob = null
    }

    private fun initiateAutoSwitch(current: CallSession, target: SignalRoute) {
        if (channel.value.switching || current.route == target) return
        channel.value = channel.value.copy(switching = true)
        scope.launch {
            val payload = JsonObject().apply {
                addProperty("mode", CallMode.AUTO.key)
                addProperty("route", if (target == SignalRoute.LOCAL) "local" else "cloud")
            }
            val signal = CallSignal(
                "renegotiate",
                current.callId,
                current.conversationId,
                current.peerUid,
                current.media,
                payload
            )
            if (!sendSignal(signal, target)) {
                channel.value = channel.value.copy(switching = false)
                return@launch
            }
            applyRenegotiation(current, target)
            if (selfUid() < current.peerUid) createOffer()
            switchTimeoutJob?.cancel()
            switchTimeoutJob = scope.launch {
                delay(12_000)
                if (channel.value.switching) {
                    channel.value = channel.value.copy(switching = false)
                }
            }
        }
    }

    fun reset() {
        timeoutJob?.cancel()
        inviteFallbackJob?.cancel()
        inviteFallbackJob = null
        switchTimeoutJob?.cancel()
        statsJob?.cancel()
        statsJob = null
        routeMonitorJob?.cancel()
        routeMonitorJob = null
        stopRingtone()
        pendingOutgoing = null
        session.value = null
        incoming.value = null
        channel.value = CallChannelState()
        cleanupPeer()
        restoreAudio()
    }

    fun dispose() {
        reset()
        local.dispose()
        try {
            peer?.close()
            peer?.dispose()
            peer = null
            factory?.dispose()
            factory = null
            audioModule?.release()
            audioModule = null
            eglBase?.release()
            eglBase = null
            scope.cancel()
        } catch (_: Exception) {
        }
    }

    private fun endFromRemote(callId: String, reason: String, showToast: Boolean = false) {
        val pending = pendingOutgoing
        if (pending?.callId == callId) {
            pendingOutgoing = null
            timeoutJob?.cancel()
            if (showToast) showToastMessage(reason)
            return
        }
        val current = session.value
        if (current?.callId == callId) {
            finish(reason, notifyPeer = false, showToast = showToast)
            return
        }
        val incomingCall = incoming.value
        if (incomingCall?.callId == callId) {
            incoming.value = null
            stopRingtone()
            timeoutJob?.cancel()
            if (showToast) showToastMessage(reason)
        }
    }

    private fun sendSignal(signal: CallSignal, route: SignalRoute): Boolean = when (route) {
        SignalRoute.CLOUD -> sendCloudSignal(signal)
        SignalRoute.LOCAL -> if (local.send(signal.targetUid, signal)) {
            true
        } else {
            cloudConnected() && sendCloudSignal(signal)
        }
    }

    private fun finish(reason: String, notifyPeer: Boolean = true, showToast: Boolean = false) {
        timeoutJob?.cancel()
        inviteFallbackJob?.cancel()
        inviteFallbackJob = null
        switchTimeoutJob?.cancel()
        stopRingtone()
        if (showToast) showToastMessage(reason)
        val current = session.value
        if (notifyPeer && current != null) {
            sendSignal(
                CallSignal("hangup", current.callId, current.conversationId, current.peerUid, current.media),
                current.route
            )
        }
        pendingOutgoing = null
        session.value = null
        incoming.value = null
        cleanupPeer()
        restoreAudio()
    }

    private fun showToastMessage(message: String) {
        if (message.isBlank()) return
        scope.launch {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun startTimeout(ms: Long, block: suspend () -> Unit) {
        timeoutJob?.cancel()
        timeoutJob = scope.launch {
            delay(ms)
            block()
        }
    }

    private fun updateSession(block: (CallSession) -> CallSession) {
        scope.launch {
            session.value = session.value?.let(block)
        }
    }

    private fun ensureEglBase(): EglBase {
        return eglBase ?: EglBase.create().also { eglBase = it }
    }

    private fun ensureFactory() {
        if (factory != null) return
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
        )
        val egl = ensureEglBase()
        audioModule = JavaAudioDeviceModule.builder(context).createAudioDeviceModule()
        val factoryOptions = PeerConnectionFactory.Options().apply {
            disableNetworkMonitor = true
        }
        factory = PeerConnectionFactory.builder()
            .setOptions(factoryOptions)
            .setAudioDeviceModule(audioModule)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
    }

    private fun ensurePeer(video: Boolean, route: SignalRoute = SignalRoute.CLOUD) {
        if (peer != null) return
        ensureFactory()
        peerRoute = route
        val iceServers = listOf(
            "stun:stun.l.google.com:19302",
            "stun:stun.cloudflare.com:3478",
            "stun:stun.miwifi.com:3478",
            "stun:stun.qq.com:3478"
        ).map { PeerConnection.IceServer.builder(it).createIceServer() } + listOf(
            "turn:47.108.160.75:888?transport=udp",
            "turn:47.108.160.75:888?transport=tcp"
        ).map {
            PeerConnection.IceServer.builder(it)
                .setUsername("mm")
                .setPassword("md0v2_FEsZpxWe1NzkALItGx")
                .createIceServer()
        }
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            iceTransportsType = PeerConnection.IceTransportsType.ALL
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        peer = factory?.createPeerConnection(config, peerObserver)
        if (peer == null) {
            finish("无法建立通话", showToast = true)
            return
        }
        startLocalMedia(video)
    }

    private fun startLocalMedia(video: Boolean) {
        val factory = factory ?: return
        val peer = peer ?: return
        val streamId = "mm-stream"
        audioSource = factory.createAudioSource(MediaConstraints())
        audioTrack = factory.createAudioTrack("mm-audio", audioSource).apply {
            setEnabled(!micMuted.value)
        }
        peer.addTrack(audioTrack, listOf(streamId))
        if (video) {
            val capturer = createCameraCapturer()
            if (capturer == null) {
                finish("无法打开摄像头", showToast = true)
                return
            }
            videoCapturer = capturer
            val egl = ensureEglBase()
            val helper = SurfaceTextureHelper.create("MMCapture", egl.eglBaseContext)
            surfaceTextureHelper = helper
            val source = factory.createVideoSource(false)
            videoSource = source
            capturer.initialize(helper, context, source.capturerObserver)
            try {
                capturer.startCapture(1280, 720, 30)
            } catch (_: Exception) {
                capturer.startCapture(640, 480, 30)
            }
            videoTrack = factory.createVideoTrack("mm-video", source).apply {
                setEnabled(true)
            }
            videoTrack?.let { track ->
                peer.addTrack(track, listOf(streamId))
                localSink?.let { track.addSink(it) }
            }
        }
        configureAudio(video)
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator: CameraEnumerator =
            if (Camera2Enumerator.isSupported(context)) Camera2Enumerator(context) else Camera1Enumerator(true)
        for (name in enumerator.deviceNames) {
            if (enumerator.isFrontFacing(name)) {
                enumerator.createCapturer(name, null)?.let { return it }
            }
        }
        for (name in enumerator.deviceNames) {
            enumerator.createCapturer(name, null)?.let { return it }
        }
        return null
    }

    private val peerObserver = object : PeerConnection.Observer {
        override fun onSignalingChange(state: PeerConnection.SignalingState?) {}

        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
            when (state) {
                PeerConnection.IceConnectionState.CONNECTED,
                PeerConnection.IceConnectionState.COMPLETED -> markConnected()

                PeerConnection.IceConnectionState.FAILED -> {
                    if (session.value?.connected != true) finish("连接失败", showToast = true)
                }

                else -> {}
            }
        }

        override fun onIceConnectionReceivingChange(receiving: Boolean) {}

        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}

        override fun onIceCandidate(candidate: IceCandidate?) {
            val current = session.value ?: return
            val ice = candidate ?: return
            val payload = JsonObject().apply {
                addProperty("candidate", ice.sdp)
                addProperty("sdpMid", ice.sdpMid)
                addProperty("sdpMLineIndex", ice.sdpMLineIndex)
            }
            sendSignal(
                CallSignal("ice", current.callId, current.conversationId, current.peerUid, current.media, payload),
                current.route
            )
        }

        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

        override fun onAddStream(stream: MediaStream?) {}

        override fun onRemoveStream(stream: MediaStream?) {}

        override fun onDataChannel(channel: DataChannel?) {}

        override fun onRenegotiationNeeded() {}

        override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
            attachRemoteTrack(receiver?.track())
        }
    }

    private fun attachRemoteTrack(track: MediaStreamTrack?) {
        val video = track as? VideoTrack ?: return
        scope.launch {
            remoteVideoTrack?.removeSink(remoteSink)
            remoteVideoTrack = video
            remoteSink?.let { video.addSink(it) }
            hasRemoteVideo.value = true
        }
    }

    private fun createOffer() {
        peer?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) return
                peer?.setLocalDescription(object : SdpObserver {
                    override fun onCreateSuccess(desc: SessionDescription?) {}
                    override fun onSetSuccess() {
                        sendSdp("offer", sdp)
                    }

                    override fun onCreateFailure(error: String?) {
                        finish("呼叫失败", showToast = true)
                    }

                    override fun onSetFailure(error: String?) {
                        finish("呼叫失败", showToast = true)
                    }
                }, sdp)
            }

            override fun onSetSuccess() {}
            override fun onCreateFailure(error: String?) {
                finish("呼叫失败", showToast = true)
            }

            override fun onSetFailure(error: String?) {}
        }, MediaConstraints())
    }

    private fun createAnswer() {
        peer?.createAnswer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) return
                peer?.setLocalDescription(object : SdpObserver {
                    override fun onCreateSuccess(desc: SessionDescription?) {}
                    override fun onSetSuccess() {
                        sendSdp("answer", sdp)
                    }

                    override fun onCreateFailure(error: String?) {
                        finish("接听失败", showToast = true)
                    }

                    override fun onSetFailure(error: String?) {
                        finish("接听失败", showToast = true)
                    }
                }, sdp)
            }

            override fun onSetSuccess() {}
            override fun onCreateFailure(error: String?) {
                finish("接听失败", showToast = true)
            }

            override fun onSetFailure(error: String?) {}
        }, MediaConstraints())
    }

    private fun sendSdp(action: String, sdp: SessionDescription) {
        val current = session.value ?: return
        val payload = JsonObject().apply {
            addProperty("type", sdp.type.canonicalForm())
            addProperty("sdp", sdp.description)
        }
        sendSignal(
            CallSignal(action, current.callId, current.conversationId, current.peerUid, current.media, payload),
            current.route
        )
    }

    private fun setRemoteDescription(payload: JsonObject, onSet: (() -> Unit)? = null) {
        val type = payload.get("type")?.takeIf { !it.isJsonNull }?.asString ?: return
        val sdp = payload.get("sdp")?.takeIf { !it.isJsonNull }?.asString ?: return
        val description = SessionDescription(
            if (type == "answer") SessionDescription.Type.ANSWER else SessionDescription.Type.OFFER,
            sdp
        )
        peer?.setRemoteDescription(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {}
            override fun onSetSuccess() {
                remoteDescSet = true
                flushPendingIce()
                onSet?.invoke()
            }

            override fun onCreateFailure(error: String?) {
                finish("通话协商失败", showToast = true)
            }

            override fun onSetFailure(error: String?) {
                finish("通话协商失败", showToast = true)
            }
        }, description)
    }

    private fun addRemoteIce(payload: JsonObject) {
        val candidate = payload.get("candidate")?.takeIf { !it.isJsonNull }?.asString ?: return
        val mid = payload.get("sdpMid")?.takeIf { !it.isJsonNull }?.asString
        val index = payload.get("sdpMLineIndex")?.takeIf { !it.isJsonNull }?.asInt ?: 0
        val ice = IceCandidate(mid, index, candidate)
        if (remoteDescSet) {
            peer?.addIceCandidate(ice)
        } else {
            pendingIce.add(ice)
        }
    }

    private fun flushPendingIce() {
        while (pendingIce.isNotEmpty()) {
            peer?.addIceCandidate(pendingIce.removeAt(0))
        }
    }

    private fun markConnected() {
        val current = session.value ?: return
        if (current.route == SignalRoute.LOCAL) {
            sendDiag(current.callId, current.conversationId, current.peerUid, current.media, "local_connected")
        }
        val first = !current.connected
        timeoutJob?.cancel()
        switchTimeoutJob?.cancel()
        scope.launch {
            session.value = session.value?.copy(
                connected = true,
                connectedAt = if (first) System.currentTimeMillis() else current.connectedAt,
                status = "通话中"
            )
            channel.value = channel.value.copy(switching = false)
        }
        startStats()
        startRouteMonitor()
    }

    private fun startStats() {
        statsJob?.cancel()
        statsJob = scope.launch {
            while (isActive) {
                val currentPeer = peer ?: break
                val deferred = CompletableDeferred<RTCStatsReport?>()
                val ok = runCatching {
                    currentPeer.getStats(object : RTCStatsCollectorCallback {
                        override fun onStatsDelivered(report: RTCStatsReport) {
                            deferred.complete(report)
                        }
                    })
                }.isSuccess
                if (!ok) break
                val report = withTimeoutOrNull(1_500) { deferred.await() }
                if (report != null) applyStats(report.statsMap)
                delay(2_000)
            }
        }
    }

    private fun applyStats(stats: Map<String, RTCStats>) {
        val current = session.value ?: return
        val transport = stats.values.firstOrNull { it.type == "transport" }
        val pairId = transport?.members?.get("selectedCandidatePairId") as? String
        val pair = pairId?.let { stats[it] }
            ?: stats.values.firstOrNull {
                it.type == "candidate-pair" &&
                    (it.members["nominated"] == true || it.members["state"] == "succeeded")
            }
        val localId = pair?.members?.get("localCandidateId") as? String
        val local = localId?.let { stats[it] }
        val type = local?.members?.get("candidateType") as? String
        val rtt = (pair?.members?.get("currentRoundTripTime") as? Number)
            ?.toDouble()
            ?.let { (it * 1000).toInt() }
        val media = when {
            type == "relay" -> MediaPath.CLOUD_RELAY
            type == "host" -> MediaPath.LAN
            type == "srflx" || type == "prflx" -> MediaPath.CLOUD_P2P
            else -> return
        }
        channel.value = CallChannelState(
            media = media,
            signaling = if (current.route == SignalRoute.LOCAL) SignalingPath.LOCAL else SignalingPath.CLOUD,
            rttMs = rtt?.takeIf { it >= 0 },
            switching = channel.value.switching
        )
    }

    private fun cleanupPeer(keepChannel: Boolean = false) {
        timeoutJob?.cancel()
        statsJob?.cancel()
        statsJob = null
        routeMonitorJob?.cancel()
        routeMonitorJob = null
        if (!keepChannel) channel.value = CallChannelState()
        try {
            videoTrack?.let { track -> localSink?.let { track.removeSink(it) } }
            remoteVideoTrack?.let { track -> remoteSink?.let { track.removeSink(it) } }
            videoCapturer?.let {
                try {
                    it.stopCapture()
                } catch (_: Exception) {
                }
                it.dispose()
            }
            surfaceTextureHelper?.dispose()
            videoTrack?.dispose()
            videoSource?.dispose()
            audioTrack?.dispose()
            audioSource?.dispose()
            peer?.close()
            peer?.dispose()
        } catch (_: Exception) {
        }
        videoCapturer = null
        surfaceTextureHelper = null
        videoTrack = null
        videoSource = null
        remoteVideoTrack = null
        audioTrack = null
        audioSource = null
        peer = null
        remoteDescSet = false
        pendingIce.clear()
        micMuted.value = false
        hasRemoteVideo.value = false
    }

    private fun configureAudio(video: Boolean) {
        val manager = audioManager ?: return
        if (!audioConfigured) {
            previousAudioMode = manager.mode
            previousSpeaker = manager.isSpeakerphoneOn
            audioConfigured = true
        }
        manager.mode = AudioManager.MODE_IN_COMMUNICATION
        manager.isSpeakerphoneOn = video
        speakerOn.value = video
        manager.isMicrophoneMute = false
    }

    private fun restoreAudio() {
        val manager = audioManager ?: return
        if (audioConfigured) {
            manager.isSpeakerphoneOn = previousSpeaker
            manager.mode = previousAudioMode
            audioConfigured = false
        }
        speakerOn.value = false
    }

    private fun startRingtone() {
        stopRingtone()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(context, uri)?.also { it.play() }
        } catch (_: Exception) {
        }
    }

    private fun stopRingtone() {
        try {
            ringtone?.stop()
        } catch (_: Exception) {
        }
        ringtone = null
    }
}
