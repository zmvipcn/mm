package cn.zmvip.mm.admin.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

enum class UpdateDownloadPhase { IDLE, DOWNLOADING, PAUSED, READY, FAILED }

data class UpdateDownloadState(
    val releaseId: Long = 0,
    val version: String = "",
    val build: Int = 0,
    val downloaded: Long = 0,
    val total: Long = 0,
    val phase: UpdateDownloadPhase = UpdateDownloadPhase.IDLE,
    val error: String? = null,
    val filePath: String? = null
) {
    val percent: Int
        get() = if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else 0
}

class UpdateDownloader(context: Context) {
    private val dir = File(context.filesDir, "updates").apply { mkdirs() }
    private val client = AdminApi.http.newBuilder()
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var call: Call? = null

    fun inspect(release: AppRelease?): UpdateDownloadState? {
        if (release == null || release.id <= 0) return null
        val file = fileFor(release)
        if (!file.isFile || file.length() <= 0) return null
        val length = file.length()
        val ready = release.fileSize > 0 && length == release.fileSize
        return UpdateDownloadState(
            releaseId = release.id,
            version = release.version,
            build = release.build,
            downloaded = length,
            total = release.fileSize,
            phase = if (ready) UpdateDownloadPhase.READY else UpdateDownloadPhase.PAUSED,
            filePath = file.absolutePath
        )
    }

    suspend fun download(
        release: AppRelease,
        onProgress: suspend (downloaded: Long, total: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val file = fileFor(release)
        dir.listFiles()?.forEach { old ->
            if (old != file && old.isFile) old.delete()
        }
        if (release.fileSize > 0 && file.length() == release.fileSize) {
            onProgress(file.length(), release.fileSize)
            return@withContext file
        }
        var failures = 0
        var bestBytes = file.length()
        while (true) {
            currentCoroutineContext().ensureActive()
            try {
                return@withContext downloadOnce(release, file, onProgress)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val current = file.length()
                if (current > bestBytes) {
                    bestBytes = current
                    failures = 0
                } else {
                    failures += 1
                }
                onProgress(current, release.fileSize)
                if (failures >= 3) throw e
                delay(1200L * failures)
            }
        }
        @Suppress("UNREACHABLE_CODE")
        file
    }

    fun cancel() {
        call?.cancel()
    }

    private suspend fun downloadOnce(
        release: AppRelease,
        file: File,
        onProgress: suspend (Long, Long) -> Unit
    ): File {
        var existing = file.length().coerceAtLeast(0)
        if (release.fileSize > 0 && existing > release.fileSize) {
            file.delete()
            existing = 0
        }
        if (release.fileSize > 0 && existing == release.fileSize) {
            onProgress(existing, release.fileSize)
            return file
        }
        val url = AdminApi.absolute(release.fileUrl)
            ?: "${AdminApi.BASE_URL}/app/download/${release.id}"
        val builder = Request.Builder().url(url)
        if (existing > 0) builder.header("Range", "bytes=$existing-")
        val request = builder.build()
        val activeCall = client.newCall(request)
        call = activeCall
        try {
            activeCall.execute().use { response ->
                if (response.code == 416) {
                    val rangeTotal = totalFromContentRange(response.header("Content-Range"))
                    if (existing > 0 && (rangeTotal == existing || release.fileSize == existing)) {
                        onProgress(existing, existing)
                        return file
                    }
                    file.delete()
                    throw IOException("续传位置已失效，请重新下载")
                }
                if (!response.isSuccessful) {
                    throw ApiException(response.code, "下载失败 (${response.code})")
                }
                val body = response.body ?: throw ApiException(-1, "下载内容为空")
                val append = existing > 0 && response.code == 206
                var expectedTotal = release.fileSize
                if (response.code == 206) {
                    val range = parseContentRange(response.header("Content-Range"))
                    if (range != null) {
                        if (range.first != existing) {
                            file.delete()
                            throw IOException("续传位置已失效，请重新下载")
                        }
                        if (range.third > 0) expectedTotal = range.third
                    }
                } else {
                    existing = 0
                    if (body.contentLength() > 0) expectedTotal = body.contentLength()
                }
                RandomAccessFile(file, "rw").use { raf ->
                    if (append) raf.seek(existing) else raf.setLength(0)
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = if (append) existing else 0L
                        var lastNotified = downloaded
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            raf.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastNotified >= 256 * 1024) {
                                lastNotified = downloaded
                                onProgress(downloaded, expectedTotal)
                            }
                        }
                        onProgress(downloaded, expectedTotal)
                    }
                }
                val finished = file.length()
                if (expectedTotal > 0 && finished != expectedTotal) {
                    throw IOException("下载不完整，请重试续传")
                }
                if (finished <= 0) throw IOException("下载内容为空")
                return file
            }
        } finally {
            if (call === activeCall) call = null
        }
    }

    private fun fileFor(release: AppRelease): File {
        val safe = "${release.version}-${release.build}-${release.id}"
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(dir, "mm-admin-$safe.apk")
    }

    private fun parseContentRange(value: String?): Triple<Long, Long, Long>? {
        val match = Regex("bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)").find(value ?: return null) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val end = match.groupValues[2].toLongOrNull() ?: return null
        val total = match.groupValues[3].toLongOrNull() ?: 0L
        return Triple(start, end, total)
    }

    private fun totalFromContentRange(value: String?): Long {
        val match = Regex("bytes\\s+\\*/(\\d+)").find(value ?: return 0L) ?: return 0L
        return match.groupValues[1].toLongOrNull() ?: 0L
    }
}
