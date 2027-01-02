package cn.zmvip.mm

import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.SessionStore
import com.huawei.hms.push.HmsMessageService
import com.huawei.hms.push.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HmsPushService : HmsMessageService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(message: RemoteMessage?) {
        super.onMessageReceived(message)
        if (message == null) return
        val data = runCatching { message.dataOfMap }.getOrNull().orEmpty()
        val type = data["type"].orEmpty()
        report("push_rx type=$type keys=${data.keys} hasCall=${data.containsKey("call_id")}")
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
}
