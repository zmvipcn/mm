package cn.zmvip.mm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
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
    private var cancelJob: Job? = null
    private var screenReceiver: BroadcastReceiver? = null
    private var lastRepostAt = 0L

    override fun onMessageReceived(message: RemoteMessage?) {
        super.onMessageReceived(message)
        if (message == null) return
        val data = runCatching { message.dataOfMap }.getOrNull().orEmpty()
        val type = data["type"].orEmpty()
        if (type != "call_invite") {
            report("push_rx type=$type")
            return
        }
        val callId = data["call_id"].orEmpty()
        val conversationId = data["conversation_id"]?.toLongOrNull() ?: 0L
        val media = data["media"].orEmpty()
        val fromUid = data["from_uid"]?.toIntOrNull() ?: 0
        val fromName = data["from_name"].orEmpty().ifBlank { "MM 用户" }
        if (callId.isBlank() || conversationId <= 0) return
        val sentAt = runCatching { message.sentTime }.getOrNull() ?: 0L
        if (sentAt > 0L && System.currentTimeMillis() - sentAt > STALE_MS) {
            report("call_push_stale call=$callId")
            return
        }
        report("call_push_rx call=$callId conv=$conversationId media=$media")
        val video = media == "video"
        runCatching {
            MessageNotifier.notifyIncomingCallPush(
                applicationContext, callId, conversationId, video, fromName, fromUid
            )
            report("call_push_shown call=$callId")
        }.onFailure {
            report("call_push_fail ${it.message ?: it.javaClass.simpleName}")
            return
        }
        watchScreenForRepost(callId, conversationId, video, fromName, fromUid)
        cancelJob?.cancel()
        cancelJob = scope.launch {
            delay(60_000)
            unregisterScreenReceiver()
            runCatching { MessageNotifier.cancelIncomingCall(applicationContext) }
        }
    }

    private fun watchScreenForRepost(
        callId: String,
        conversationId: Long,
        video: Boolean,
        fromName: String,
        fromUid: Int
    ) {
        unregisterScreenReceiver()
        val ctx = applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                if (action != Intent.ACTION_USER_PRESENT && action != Intent.ACTION_SCREEN_ON) return
                val now = System.currentTimeMillis()
                if (now - lastRepostAt < 3_000L) return
                lastRepostAt = now
                runCatching {
                    MessageNotifier.notifyIncomingCallPush(
                        ctx, callId, conversationId, video, fromName, fromUid
                    )
                }
            }
        }
        screenReceiver = receiver
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(ctx, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }
    }

    private fun unregisterScreenReceiver() {
        screenReceiver?.let { receiver ->
            runCatching { applicationContext.unregisterReceiver(receiver) }
        }
        screenReceiver = null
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

    private companion object {
        const val STALE_MS = 120_000L
    }
}
