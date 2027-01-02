package cn.zmvip.mm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.SessionStore
import com.huawei.hms.push.HmsMessageService
import com.huawei.hms.push.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class HmsPushService : HmsMessageService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(message: RemoteMessage?) {
        super.onMessageReceived(message)
        if (message == null) return
        val data = runCatching { message.dataOfMap }.getOrNull().orEmpty()
        val type = data["type"].orEmpty()
        report("push_rx type=$type keys=${data.keys} hasCall=${data.containsKey("call_id")}")
        if (type != "call_invite") return
        val callId = data["call_id"].orEmpty()
        val conversationId = data["conversation_id"]?.toLongOrNull() ?: 0L
        val media = data["media"].orEmpty()
        if (callId.isBlank() || conversationId <= 0) return
        val sentAt = runCatching { message.sentTime }.getOrNull() ?: 0L
        if (sentAt > 0L && System.currentTimeMillis() - sentAt > STALE_MS) {
            report("call_push_stale call=$callId")
            return
        }
        if (ringingCallId == callId) return
        report("call_push_rx call=$callId conv=$conversationId media=$media")
        if (startRingtone(applicationContext, callId)) {
            report("call_ring_shown call=$callId")
        } else {
            report("call_ring_fail call=$callId")
        }
    }

    override fun onNewToken(token: String?) {
        super.onNewToken(token)
        if (token.isNullOrBlank()) return
        ensureToken()
        scope.launch {
            runCatching {
                ApiClient.post<Unit>("/devices", mapOf("platform" to "android", "token" to token))
            }.onFailure { report("token_upload_fail ${it.message}") }
        }
    }

    private fun ensureToken() {
        if (!ApiClient.token.isNullOrBlank()) return
        SessionStore(applicationContext).token?.takeIf { it.isNotBlank() }?.let {
            ApiClient.token = it
        }
    }

    private fun report(text: String) {
        ensureToken()
        if (ApiClient.token.isNullOrBlank()) return
        val message = text.take(200)
        scope.launch {
            runCatching { ApiClient.post<Unit>("/push/huawei/diag", mapOf("message" to message)) }
        }
    }

    companion object {
        private const val STALE_MS = 120_000L
        private const val RING_MS = 25_000L
        private const val TAG = "mm-call-ring"

        private val mainHandler = Handler(Looper.getMainLooper())
        @Volatile private var ringingCallId: String? = null
        private var player: MediaPlayer? = null
        private var wakeLock: PowerManager.WakeLock? = null
        private val stopTask = Runnable { stopRingtone() }

        fun startRingtone(context: Context, callId: String): Boolean {
            mainHandler.post {
                stopRingtone()
                ringingCallId = callId
                runCatching {
                    val power = context.getSystemService(PowerManager::class.java)
                    wakeLock = power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG)?.apply {
                        setReferenceCounted(false)
                        acquire(RING_MS + 5_000L)
                    }
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    val uri = Settings.System.DEFAULT_ALARM_ALERT_URI ?: Settings.System.DEFAULT_RINGTONE_URI
                    val mp = MediaPlayer()
                    mp.setAudioAttributes(attrs)
                    mp.setDataSource(context, Uri.parse(uri.toString()))
                    mp.isLooping = true
                    mp.prepare()
                    mp.start()
                    player = mp
                }
                mainHandler.removeCallbacks(stopTask)
                mainHandler.postDelayed(stopTask, RING_MS)
            }
            return true
        }

        fun stopRingtone() {
            mainHandler.post {
                ringingCallId = null
                runCatching { player?.stop() }
                runCatching { player?.release() }
                player = null
                runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
                wakeLock = null
                mainHandler.removeCallbacks(stopTask)
            }
        }
    }
}
