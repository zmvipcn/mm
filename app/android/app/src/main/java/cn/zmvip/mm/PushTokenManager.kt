package cn.zmvip.mm

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import cn.zmvip.mm.data.ApiClient
import com.huawei.hms.aaid.HmsInstanceId
import com.huawei.hms.push.HmsMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.MessageDigest

object PushTokenManager {
    private const val HUAWEI_APP_ID = "120547021"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var reportedOk = false

    fun registerAsync(context: Context) {
        if (ApiClient.token.isNullOrBlank()) return
        val appContext = context.applicationContext
        scope.launch {
            val info = contextInfo(appContext)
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
                }.onFailure { report(info + "|upload:" + (it.message ?: it.javaClass.simpleName)) }
                if (!reportedOk) {
                    reportedOk = true
                    report(info + "|ok")
                }
            } else {
                report(info + "|token:" + (lastError ?: "unknown"))
            }
        }
    }

    private fun contextInfo(context: Context): String {
        val pkg = context.packageName
        val pi = runCatching { context.packageManager.getPackageInfo(pkg, 0) }.getOrNull()
        val name = pi?.versionName ?: "?"
        val code = when {
            pi == null -> 0L
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> pi.longVersionCode
            else -> @Suppress("DEPRECATION") pi.versionCode.toLong()
        }
        return "v=$name($code) appid=$HUAWEI_APP_ID sha256=${signingSha256(context)}"
    }

    private fun signingSha256(context: Context): String = runCatching {
        val pm = context.packageManager
        val certs: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners ?: emptyArray()
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures ?: emptyArray()
        }
        certs.firstOrNull()?.let {
            MessageDigest.getInstance("SHA-256").digest(it.toByteArray())
                .joinToString("") { b -> "%02X".format(b) }
        } ?: "none"
    }.getOrDefault("error")

    private fun report(message: String) {
        if (ApiClient.token.isNullOrBlank()) return
        runCatching {
            ApiClient.post<Unit>("/push/huawei/diag", mapOf("message" to message.take(200)))
        }
    }
}
