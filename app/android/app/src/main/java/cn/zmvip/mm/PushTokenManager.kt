package cn.zmvip.mm

import android.content.Context
import cn.zmvip.mm.data.ApiClient
import com.huawei.hms.aaid.HmsInstanceId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object PushTokenManager {
    private const val HUAWEI_APP_ID = "120547021"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun registerAsync(context: Context) {
        if (ApiClient.token.isNullOrBlank()) return
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                val token = HmsInstanceId.getInstance(appContext).getToken(HUAWEI_APP_ID, "HCM")
                if (!token.isNullOrBlank()) {
                    ApiClient.post<Unit>(
                        "/devices",
                        mapOf("platform" to "android", "token" to token),
                        auth = true
                    )
                }
            }
        }
    }
}
