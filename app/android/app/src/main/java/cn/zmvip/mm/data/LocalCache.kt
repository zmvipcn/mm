package cn.zmvip.mm.data

import android.content.Context
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LocalCache(context: Context) {
    private val root = File(context.filesDir, "local_cache")

    suspend fun loadConversations(uid: Int): List<Conversation> = readList(uid, "conversations")

    suspend fun saveConversations(uid: Int, list: List<Conversation>) = writeList(uid, "conversations", list)

    suspend fun loadFriends(uid: Int): List<ContactUser> = readList(uid, "friends")

    suspend fun saveFriends(uid: Int, list: List<ContactUser>) = writeList(uid, "friends", list)

    suspend fun loadRequests(uid: Int): List<FriendRequest> = readList(uid, "requests")

    suspend fun saveRequests(uid: Int, list: List<FriendRequest>) = writeList(uid, "requests", list)

    suspend fun loadMessages(uid: Int, conversationId: Long): List<Message> =
        readList(uid, "messages_$conversationId")

    suspend fun saveMessages(uid: Int, conversationId: Long, list: List<Message>) {
        val keep = if (list.size > MAX_MESSAGES) list.takeLast(MAX_MESSAGES) else list
        writeList(uid, "messages_$conversationId", keep)
    }

    suspend fun sizeBytes(uid: Int): Long = withContext(Dispatchers.IO) {
        val dir = userDir(uid)
        if (!dir.exists()) 0L else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clear(uid: Int) = withContext(Dispatchers.IO) {
        userDir(uid).deleteRecursively()
    }

    private suspend inline fun <reified T> readList(uid: Int, name: String): List<T> =
        withContext(Dispatchers.IO) {
            val file = File(userDir(uid), "$name.json")
            if (!file.isFile) return@withContext emptyList()
            runCatching {
                val type = object : TypeToken<List<T>>() {}.type
                ApiClient.gson.fromJson<List<T>>(file.readText(), type)
            }.getOrDefault(emptyList())
        }

    private suspend inline fun <reified T> writeList(uid: Int, name: String, list: List<T>) =
        withContext(Dispatchers.IO) {
            val dir = userDir(uid)
            val file = File(dir, "$name.json")
            val tmp = File(dir, "$name.json.tmp")
            runCatching {
                tmp.writeText(ApiClient.gson.toJson(list))
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText())
                    tmp.delete()
                }
            }
        }

    private fun userDir(uid: Int): File = File(root, uid.toString()).apply { mkdirs() }

    private companion object {
        const val MAX_MESSAGES = 200
    }
}
