import Foundation
import SQLite3

final class LocalCache {
    private var db: OpaquePointer?
    private let queue = DispatchQueue(label: "cn.zmvip.mm.cache")
    private static let transient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

    init() {
        queue.sync { open() }
    }

    deinit {
        sqlite3_close(db)
    }

    func loadConversations(uid: Int) -> [Conversation] {
        read(uid: uid, kind: "conversations")
    }

    func saveConversations(uid: Int, _ list: [Conversation]) {
        write(uid: uid, kind: "conversations", list: list)
    }

    func loadFriends(uid: Int) -> [ContactUser] {
        read(uid: uid, kind: "friends")
    }

    func saveFriends(uid: Int, _ list: [ContactUser]) {
        write(uid: uid, kind: "friends", list: list)
    }

    func loadRequests(uid: Int) -> [FriendRequest] {
        read(uid: uid, kind: "requests")
    }

    func saveRequests(uid: Int, _ list: [FriendRequest]) {
        write(uid: uid, kind: "requests", list: list)
    }

    func loadMessages(uid: Int, conversationID: Int64) -> [Message] {
        read(uid: uid, kind: "messages", conversationID: conversationID)
    }

    func saveMessages(uid: Int, conversationID: Int64, _ list: [Message]) {
        let keep = list.count > Self.maxMessages ? Array(list.suffix(Self.maxMessages)) : list
        write(uid: uid, kind: "messages", conversationID: conversationID, list: keep)
    }

    func sizeBytes(uid: Int) -> Int64 {
        queue.sync {
            guard let stmt = prepare(
                "SELECT COALESCE(SUM(LENGTH(payload)), 0) FROM cache_entries WHERE uid = ?"
            ) else { return 0 }
            defer { sqlite3_finalize(stmt) }
            sqlite3_bind_int64(stmt, 1, Int64(uid))
            return sqlite3_step(stmt) == SQLITE_ROW ? sqlite3_column_int64(stmt, 0) : 0
        }
    }

    func clear(uid: Int) {
        queue.sync {
            guard let stmt = prepare("DELETE FROM cache_entries WHERE uid = ?") else { return }
            defer { sqlite3_finalize(stmt) }
            sqlite3_bind_int64(stmt, 1, Int64(uid))
            sqlite3_step(stmt)
        }
    }

    private func open() {
        let fm = FileManager.default
        guard let base = fm.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else {
            return
        }
        try? fm.createDirectory(at: base, withIntermediateDirectories: true)
        let path = base.appendingPathComponent("mm_cache.db").path
        guard sqlite3_open(path, &db) == SQLITE_OK else {
            sqlite3_close(db)
            db = nil
            return
        }
        sqlite3_exec(db, "PRAGMA journal_mode=WAL", nil, nil, nil)
        sqlite3_exec(
            db,
            """
            CREATE TABLE IF NOT EXISTS cache_entries (
                uid INTEGER NOT NULL,
                kind TEXT NOT NULL,
                conversation_id INTEGER NOT NULL DEFAULT 0,
                position INTEGER NOT NULL,
                payload TEXT NOT NULL,
                PRIMARY KEY (uid, kind, conversation_id, position)
            )
            """,
            nil,
            nil,
            nil
        )
    }

    private func read<T: Decodable>(uid: Int, kind: String, conversationID: Int64 = 0) -> [T] {
        queue.sync {
            guard let stmt = prepare(
                "SELECT payload FROM cache_entries WHERE uid = ? AND kind = ? AND conversation_id = ? ORDER BY position"
            ) else { return [] }
            defer { sqlite3_finalize(stmt) }
            sqlite3_bind_int64(stmt, 1, Int64(uid))
            sqlite3_bind_text(stmt, 2, kind, -1, Self.transient)
            sqlite3_bind_int64(stmt, 3, conversationID)
            var result: [T] = []
            let decoder = JSONDecoder()
            while sqlite3_step(stmt) == SQLITE_ROW {
                guard let raw = sqlite3_column_text(stmt, 0) else { continue }
                let data = Data(bytes: raw, count: Int(sqlite3_column_bytes(stmt, 0)))
                if let item = try? decoder.decode(T.self, from: data) {
                    result.append(item)
                }
            }
            return result
        }
    }

    private func write<T: Encodable>(
        uid: Int,
        kind: String,
        conversationID: Int64 = 0,
        list: [T]
    ) {
        queue.sync {
            guard let database = db else { return }
            sqlite3_exec(database, "BEGIN IMMEDIATE", nil, nil, nil)
            defer { sqlite3_exec(database, "COMMIT", nil, nil, nil) }
            if let del = prepare(
                "DELETE FROM cache_entries WHERE uid = ? AND kind = ? AND conversation_id = ?"
            ) {
                sqlite3_bind_int64(del, 1, Int64(uid))
                sqlite3_bind_text(del, 2, kind, -1, Self.transient)
                sqlite3_bind_int64(del, 3, conversationID)
                sqlite3_step(del)
                sqlite3_finalize(del)
            }
            guard let ins = prepare(
                "INSERT INTO cache_entries (uid, kind, conversation_id, position, payload) VALUES (?, ?, ?, ?, ?)"
            ) else { return }
            defer { sqlite3_finalize(ins) }
            let encoder = JSONEncoder()
            for (index, item) in list.enumerated() {
                guard let data = try? encoder.encode(item),
                      let payload = String(data: data, encoding: .utf8) else { continue }
                sqlite3_reset(ins)
                sqlite3_clear_bindings(ins)
                sqlite3_bind_int64(ins, 1, Int64(uid))
                sqlite3_bind_text(ins, 2, kind, -1, Self.transient)
                sqlite3_bind_int64(ins, 3, conversationID)
                sqlite3_bind_int64(ins, 4, Int64(index))
                sqlite3_bind_text(ins, 5, payload, -1, Self.transient)
                sqlite3_step(ins)
            }
        }
    }

    private func prepare(_ sql: String) -> OpaquePointer? {
        guard let database = db else { return nil }
        var stmt: OpaquePointer?
        guard sqlite3_prepare_v2(database, sql, -1, &stmt, nil) == SQLITE_OK else {
            sqlite3_finalize(stmt)
            return nil
        }
        return stmt
    }

    private static let maxMessages = 200
}
