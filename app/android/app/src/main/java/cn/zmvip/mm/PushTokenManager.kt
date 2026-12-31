package cn.zmvip.mm

import android.content.Context
import cn.zmvip.mm.data.ApiClient
import com.huawei.hms.aaid.HmsInstanceId
import com.huawei.hms.push.HmsMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object PushTokenManager {
    private const val HUAWEI_APP_ID = "120547021"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun registerAsync(context: Context) {
        if (ApiClient.token.isNullOrBlank()) return
        val appContext = context.applicationContext
        scope.launch {
            runCatching { HmsMessaging.getInstance(appContext).turnOnPush() }
            var token: String? = null
            var lastError: String? = null
            for (attempt in 0 until 3) {
                try {
                    val value = HmsInstanceId.getInstance(appContext).getToken(HUAWEI_APP_ID, "HCM")
                    if (!value.isNullOrBlank() && value != "0") {
                        token = value
                        break
                    }
                    lastError = "empty token"
                } catch (e: Exception) {
                    lastError = e.message ?: e.javaClass.simpleName
                }
                delay(2500L * (attempt + 1))
            }
            val value = token
            if (!value.isNullOrBlank()) {
                runCatching {
                    ApiClient.post<Unit>("/devices", mapOf("platform" to "android", "token" to value))
                }.onFailure { report("upload:" + (it.message ?: it.javaClass.simpleName)) }
            } else {
                report("token:" + (lastError ?: "unknown"))
            }
        }
    }

    private fun report(message: String) {
        if (ApiClient.token.isNullOrBlank()) return
        runCatching {
            ApiClient.post<Unit>("/push/huawei/diag", mapOf("message" to message.take(200)))
        }
    }
}
