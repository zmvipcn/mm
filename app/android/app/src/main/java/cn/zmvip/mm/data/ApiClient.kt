package cn.zmvip.mm.data

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

object ApiClient {
    const val ORIGIN = "https://mm.zmvip.cn"
    const val BASE_URL = "$ORIGIN/api"
    const val WS_URL = "wss://mm.zmvip.cn/api/ws"

    val gson: Gson = GsonBuilder().create()
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    val wsHttp: OkHttpClient = http.newBuilder()
        .pingInterval(25, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    @Volatile
    var token: String? = null

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    inline fun <reified T> get(
        path: String,
        params: Map<String, String> = emptyMap(),
        auth: Boolean = true
    ): T = fromJson(execute("GET", path, null, params, auth))

    inline fun <reified T> post(
        path: String,
        body: Any? = null,
        auth: Boolean = true
    ): T = fromJson(execute("POST", path, body, emptyMap(), auth))

    inline fun <reified T> put(path: String, body: Any? = null): T =
        fromJson(execute("PUT", path, body, emptyMap(), true))

    inline fun <reified T> delete(path: String): T =
        fromJson(execute("DELETE", path, null, emptyMap(), true))

    @PublishedApi
    internal inline fun <reified T> fromJson(dataJson: String): T {
        if (T::class == Unit::class) {
            @Suppress("UNCHECKED_CAST")
            return Unit as T
        }
        return gson.fromJson(dataJson, object : TypeToken<T>() {}.type)
    }

    fun upload(bytes: ByteArray, fileName: String, mime: String): UploadResult {
        val part = MultipartBody.Part.createFormData(
            "file",
            fileName,
            bytes.toRequestBody(mime.toMediaTypeOrNull())
        )
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addPart(part)
            .build()
        val builder = Request.Builder().url("$BASE_URL/upload").post(multipart)
        token?.let { builder.header("Authorization", "Bearer $it") }
        http.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (text.isBlank()) throw ApiException(resp.code, "上传失败")
            val root = JsonParser.parseString(text).asJsonObject
            val code = root.get("code")?.asInt ?: resp.code
            val message = root.get("message")?.asString ?: "上传失败"
            if (!resp.isSuccessful || code != 0) throw ApiException(code, message)
            return gson.fromJson(root.get("data"), UploadResult::class.java)
        }
    }

    fun absolute(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return if (url.startsWith("http://") || url.startsWith("https://")) url else ORIGIN + url
    }

    @PublishedApi
    internal fun execute(
        method: String,
        path: String,
        body: Any?,
        params: Map<String, String>,
        auth: Boolean
    ): String {
        val urlBuilder = (BASE_URL + path).toHttpUrl().newBuilder()
        params.forEach { (key, value) -> urlBuilder.addQueryParameter(key, value) }
        val requestBuilder = Request.Builder().url(urlBuilder.build())
        if (auth && !token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer ${token}")
        }
        val requestBody = body?.let { gson.toJson(it).toRequestBody(jsonMedia) }
        when (method) {
            "GET" -> requestBuilder.get()
            "POST" -> requestBuilder.post(requestBody ?: ByteArray(0).toRequestBody(jsonMedia))
            "PUT" -> requestBuilder.put(requestBody ?: ByteArray(0).toRequestBody(jsonMedia))
            "DELETE" -> requestBuilder.delete()
        }
        http.newCall(requestBuilder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (text.isBlank()) {
                if (resp.isSuccessful) return "null"
                throw ApiException(resp.code, "网络请求失败 (${resp.code})")
            }
            val root = try {
                JsonParser.parseString(text).asJsonObject
            } catch (_: Exception) {
                throw ApiException(resp.code, "服务器返回格式异常")
            }
            val code = root.get("code")?.takeIf { !it.isJsonNull }?.asInt ?: resp.code
            val message = root.get("message")?.takeIf { !it.isJsonNull }?.asString ?: "请求失败"
            if (!resp.isSuccessful || code != 0) throw ApiException(code, message)
            val data = root.get("data")
            return if (data == null || data.isJsonNull) "null" else data.toString()
        }
    }
}