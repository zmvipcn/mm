package cn.zmvip.mm.data

import android.content.Context
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalCache(context: Context) {
    private val db = LocalCacheDb(context)

    suspend fun loadConversations(uid: Int): List<Conversation> = readList(uid, "conversations")

    suspend fun saveConversations(uid: Int, list: List<Conversation>) = writeList(uid, "conversations", list)

    suspend fun loadFriends(uid: Int): List<ContactUser> = readList(uid, "friends")

    suspend fun saveFriends(uid: Int, list: List<ContactUser>) = writeList(uid, "friends", list)

    suspend fun loadRequests(uid: Int): List<FriendRequest> = readList(uid, "requests")

    suspend fun saveRequests(uid: Int, list: List<FriendRequest>) = writeList(uid, "requests", list)

    suspend fun loadMessages(uid: Int, conversationId: Long): List<Message> =
        readList(uid, "messages", conversationId)

    suspend fun saveMessages(uid: Int, conversationId: Long, list: List<Message>) {
        val keep = if (list.size > MAX_MESSAGES) list.takeLast(MAX_MESSAGES) else list
        writeList(uid, "messages", keep, conversationId)
    }

    suspend fun sizeBytes(uid: Int): Long = withContext(Dispatchers.IO) {
        db.readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(LENGTH(payload)), 0) FROM cache_entries WHERE uid = ?",
            arrayOf(uid.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    suspend fun clear(uid: Int) = withContext(Dispatchers.IO) {
        db.writableDatabase.delete("cache_entries", "uid = ?", arrayOf(uid.toString()))
    }

    suspend fun clearNonMessages(uid: Int) = withContext(Dispatchers.IO) {
        db.writableDatabase.delete(
            "cache_entries",
            "uid = ? AND kind <> 'messages'",
            arrayOf(uid.toString())
        )
    }

    suspend fun deleteMessages(uid: Int, conversationIds: List<Long>) = withContext(Dispatchers.IO) {
        if (conversationIds.isEmpty()) return@withContext
        val database = db.writableDatabase
        database.beginTransaction()
        try {
            conversationIds.forEach { convId ->
                database.delete(
                    "cache_entries",
                    "uid = ? AND kind = 'messages' AND conversation_id = ?",
                    arrayOf(uid.toString(), convId.toString())
                )
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    suspend fun messageStats(uid: Int): List<CachedMessageStat> = withContext(Dispatchers.IO) {
        val out = mutableListOf<CachedMessageStat>()
        db.readableDatabase.rawQuery(
            "SELECT conversation_id, COUNT(*), COALESCE(SUM(LENGTH(payload)), 0) FROM cache_entries " +
                "WHERE uid = ? AND kind = 'messages' GROUP BY conversation_id ORDER BY conversation_id",
            arrayOf(uid.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(CachedMessageStat(cursor.getLong(0), cursor.getInt(1), cursor.getLong(2)))
            }
        }
        out
    }

    private suspend inline fun <reified T> readList(
        uid: Int,
        kind: String,
        conversationId: Long = 0L
    ): List<T> = withContext(Dispatchers.IO) {
        val type = object : TypeToken<T>() {}.type
        val out = mutableListOf<T>()
        db.readableDatabase.rawQuery(
            "SELECT payload FROM cache_entries WHERE uid = ? AND kind = ? AND conversation_id = ? ORDER BY position",
            arrayOf(uid.toString(), kind, conversationId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                runCatching { ApiClient.gson.fromJson<T>(cursor.getString(0), type) }
                    .getOrNull()?.let { out.add(it) }
            }
        }
        out
    }

    private suspend inline fun <reified T> writeList(
        uid: Int,
        kind: String,
        list: List<T>,
        conversationId: Long = 0L
    ) = withContext(Dispatchers.IO) {
        val database = db.writableDatabase
        database.beginTransaction()
        try {
            database.delete(
                "cache_entries",
                "uid = ? AND kind = ? AND conversation_id = ?",
                arrayOf(uid.toString(), kind, conversationId.toString())
            )
            val statement = database.compileStatement(
                "INSERT INTO cache_entries (uid, kind, conversation_id, position, payload) VALUES (?, ?, ?, ?, ?)"
            )
            list.forEachIndexed { index, item ->
                statement.clearBindings()
                statement.bindLong(1, uid.toLong())
                statement.bindString(2, kind)
                statement.bindLong(3, conversationId)
                statement.bindLong(4, index.toLong())
                statement.bindString(5, ApiClient.gson.toJson(item))
                statement.executeInsert()
            }
            database.setTransactionSuccessful()
        } finally {
            database.endTransaction()
        }
    }

    private companion object {
        const val MAX_MESSAGES = 500
    }
}
