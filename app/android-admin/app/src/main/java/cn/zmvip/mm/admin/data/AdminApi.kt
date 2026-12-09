package cn.zmvip.mm.admin.data

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.File
import java.util.concurrent.TimeUnit

object AdminApi {
    const val ORIGIN = "https://mm.zmvip.cn"
    const val BASE_URL = "$ORIGIN/api"

    val gson: Gson = GsonBuilder().create()
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile
    var token: String? = null

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    inline fun <reified T> get(
        path: String,
        params: Map<String, String> = emptyMap(),
        auth: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap()
    ): T = fromJson(execute("GET", path, null, params, auth, extraHeaders))

    inline fun <reified T> post(
        path: String,
        body: Any? = null,
        auth: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap()
    ): T = fromJson(execute("POST", path, body, emptyMap(), auth, extraHeaders))

    inline fun <reified T> put(
        path: String,
        body: Any? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): T = fromJson(execute("PUT", path, body, emptyMap(), true, extraHeaders))

    inline fun <reified T> delete(
        path: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): T = fromJson(execute("DELETE", path, null, emptyMap(), true, extraHeaders))

    fun absolute(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return if (url.startsWith("http://") || url.startsWith("https://")) url else ORIGIN + url
    }

    inline fun <reified T> uploadFile(
        scope: String,
        file: File,
        fileName: String,
        mime: String,
        crossinline onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): T {
        val body = ProgressFileBody(file, mime.toMediaTypeOrNull()) { done, total -> onProgress(done, total) }
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", fileName, body)
            .build()
        val url = (BASE_URL + "/admin/files").toHttpUrl().newBuilder()
            .addQueryParameter("scope", scope)
            .build()
        val builder = Request.Builder().url(url).post(multipart)
        token?.let { builder.header("Authorization", "Bearer $it") }
        http.newBuilder().readTimeout(5, TimeUnit.MINUTES).writeTimeout(5, TimeUnit.MINUTES).build()
            .newCall(builder.build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                return parseData(resp.code, resp.isSuccessful, text)
            }
    }

    inline fun <reified T> uploadApp(
        platform: String,
        version: String,
        build: Int,
        targetGroup: String,
        targetSite: Long,
        changelog: String,
        forceUpdate: Boolean,
        file: File,
        fileName: String,
        crossinline onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): T {
        val body = ProgressFileBody(file, "application/vnd.android.package-archive".toMediaTypeOrNull()) { done, total ->
            onProgress(done, total)
        }
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("platform", platform)
            .addFormDataPart("version", version)
            .addFormDataPart("build", build.toString())
            .addFormDataPart("target_group", targetGroup)
            .addFormDataPart("target_site", targetSite.toString())
            .addFormDataPart("changelog", changelog)
            .addFormDataPart("force_update", if (forceUpdate) "1" else "0")
            .addFormDataPart("file", fileName, body)
            .build()
        val builder = Request.Builder().url("$BASE_URL/admin/apps").post(multipart)
        token?.let { builder.header("Authorization", "Bearer $it") }
        http.newBuilder().readTimeout(5, TimeUnit.MINUTES).writeTimeout(5, TimeUnit.MINUTES).build()
            .newCall(builder.build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                return parseData(resp.code, resp.isSuccessful, text)
            }
    }

    fun downloadAdminFile(scope: String, path: String, dest: File, onProgress: (Long, Long) -> Unit) {
        val url = (BASE_URL + "/admin/files/download").toHttpUrl().newBuilder()
            .addQueryParameter("scope", scope)
            .addQueryParameter("path", path)
            .build()
        val builder = Request.Builder().url(url).get()
        token?.let { builder.header("Authorization", "Bearer $it") }
        http.newBuilder().readTimeout(5, TimeUnit.MINUTES).build()
            .newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) throw ApiException(resp.code, "下载失败 (${resp.code})")
                val body = resp.body ?: throw ApiException(-1, "下载内容为空")
                val total = body.contentLength()
                var done = 0L
                dest.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    dest.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            done += read
                            onProgress(done, total)
                        }
                    }
                }
            }
    }

    @PublishedApi
    internal inline fun <reified T> parseData(status: Int, successful: Boolean, text: String): T {
        if (text.isBlank()) {
            if (successful) return fromJson("null")
            throw ApiException(status, "网络请求失败 ($status)")
        }
        val root = try {
            JsonParser.parseString(text).asJsonObject
        } catch (_: Exception) {
            throw ApiException(status, "服务器返回格式异常")
        }
        val code = root.get("code")?.takeIf { !it.isJsonNull }?.asInt ?: status
        val message = root.get("message")?.takeIf { !it.isJsonNull }?.asString ?: "请求失败"
        if (!successful || code != 0) throw ApiException(code, message)
        val data = root.get("data")
        return fromJson(if (data == null || data.isJsonNull) "null" else data.toString())
    }

    @PublishedApi
    internal class ProgressFileBody(
        private val file: File,
        private val mediaType: MediaType?,
        private val onProgress: (Long, Long) -> Unit
    ) : RequestBody() {
        override fun contentType(): MediaType? = mediaType
        override fun contentLength(): Long = file.length()
        override fun writeTo(sink: BufferedSink) {
            val total = file.length()
            var uploaded = 0L
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    sink.write(buffer, 0, read)
                    uploaded += read
                    onProgress(uploaded, total)
                }
            }
        }
    }

    @PublishedApi
    internal inline fun <reified T> fromJson(dataJson: String): T {
        if (T::class == Unit::class) {
            @Suppress("UNCHECKED_CAST")
            return Unit as T
        }
        return gson.fromJson(dataJson, object : TypeToken<T>() {}.type)
    }

    @PublishedApi
    internal fun execute(
        method: String,
        path: String,
        body: Any?,
        params: Map<String, String>,
        auth: Boolean,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        val urlBuilder = (BASE_URL + path).toHttpUrl().newBuilder()
        params.forEach { (key, value) -> urlBuilder.addQueryParameter(key, value) }
        val requestBuilder = Request.Builder().url(urlBuilder.build())
        if (auth && !token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer ${token}")
        }
        extraHeaders.forEach { (key, value) -> requestBuilder.header(key, value) }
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
