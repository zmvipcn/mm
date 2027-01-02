package cn.zmvip.mm.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class CachedMessageStat(
    val conversationId: Long,
    val count: Int,
    val bytes: Long
)

internal class LocalCacheDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE cache_entries (
                uid INTEGER NOT NULL,
                kind TEXT NOT NULL,
                conversation_id INTEGER NOT NULL DEFAULT 0,
                position INTEGER NOT NULL,
                payload TEXT NOT NULL,
                PRIMARY KEY (uid, kind, conversation_id, position)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_cache_uid_kind ON cache_entries(uid, kind)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS cache_entries")
        onCreate(db)
    }

    private companion object {
        const val DB_NAME = "mm_cache.db"
        const val DB_VERSION = 1
    }
}
