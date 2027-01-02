package cn.zmvip.mm.data

import android.content.Context
import android.util.Base64
import com.google.gson.reflect.TypeToken

data class SavedAccount(
    val token: String = "",
    val user: User = User(),
    val savedAt: Long = 0L
)

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("mm_session", Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString("token", null)
        set(value) {
            prefs.edit().putString("token", value).apply()
        }

    fun save(auth: AuthResult) {
        setActive(auth.token, auth.user)
        upsertAccount(SavedAccount(auth.token, auth.user, System.currentTimeMillis()))
    }

    fun saveAccountOnly(auth: AuthResult) {
        if (auth.token.isBlank() || auth.user.uid <= 0) return
        upsertAccount(SavedAccount(auth.token, auth.user, System.currentTimeMillis()))
    }

    fun user(): User? {
        val raw = prefs.getString("user", null) ?: return null
        return runCatching { ApiClient.gson.fromJson(raw, User::class.java) }.getOrNull()
    }

    fun saveUser(user: User) {
        prefs.edit().putString("user", ApiClient.gson.toJson(user)).apply()
        val activeToken = token
        if (!activeToken.isNullOrBlank()) {
            upsertAccount(SavedAccount(activeToken, user, System.currentTimeMillis()))
        }
    }

    fun accounts(): List<SavedAccount> {
        val raw = prefs.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        return runCatching {
            val type = object : TypeToken<List<SavedAccount>>() {}.type
            ApiClient.gson.fromJson<List<SavedAccount>>(raw, type)
        }.getOrDefault(emptyList()).filter { it.user.uid != 0 }
    }

    fun account(uid: Int): SavedAccount? = accounts().firstOrNull { it.user.uid == uid }

    fun activate(uid: Int): SavedAccount? {
        val account = account(uid) ?: return null
        if (account.token.isBlank()) return null
        setActive(account.token, account.user)
        return account
    }

    fun markInvalid(uid: Int) {
        val list = accounts().map {
            if (it.user.uid == uid) it.copy(token = "") else it
        }
        persistAccounts(list)
    }

    fun removeAccount(uid: Int) {
        persistAccounts(accounts().filterNot { it.user.uid == uid })
        if (user()?.uid == uid) {
            clearActive()
        }
    }

    fun chatAutoSyncDone(uid: Int): Boolean =
        prefs.getBoolean("chat_auto_sync_$uid", false)

    fun markChatAutoSyncDone(uid: Int) {
        prefs.edit().putBoolean("chat_auto_sync_$uid", true).apply()
    }

    fun logoutActive() {
        val uid = user()?.uid
        if (uid != null) {
            persistAccounts(accounts().filterNot { it.user.uid == uid })
        }
        clearActive()
    }

    fun saveLocalCallKey(peerUid: Int, key: String) {
        if (peerUid <= 0 || key.isBlank()) return
        prefs.edit().putString("local_call_key_$peerUid", key).apply()
    }

    fun saveLocalCallKeys(keys: Map<String, String>) {
        if (keys.isEmpty()) return
        val editor = prefs.edit()
        keys.forEach { (uid, key) ->
            val peerUid = uid.toIntOrNull() ?: return@forEach
            if (peerUid > 0 && key.isNotBlank()) {
                editor.putString("local_call_key_$peerUid", key)
            }
        }
        editor.apply()
    }

    fun localCallKey(peerUid: Int): ByteArray? {
        val raw = prefs.getString("local_call_key_$peerUid", null) ?: return null
        return runCatching { Base64.decode(raw, Base64.NO_WRAP) }.getOrNull()
    }

    fun clearLocalCallKeys() {
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith("local_call_key_") }.forEach { editor.remove(it) }
        editor.apply()
    }

    fun clearActive() {
        ApiClient.token = null
        clearLocalCallKeys()
        prefs.edit().remove("token").remove("user").apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
        ApiClient.token = null
    }

    private fun setActive(token: String, user: User) {
        prefs.edit()
            .putString("token", token)
            .putString("user", ApiClient.gson.toJson(user))
            .apply()
    }

    private fun upsertAccount(account: SavedAccount) {
        val list = accounts().toMutableList()
        val idx = list.indexOfFirst { it.user.uid == account.user.uid }
        if (idx >= 0) list[idx] = account else list.add(account)
        persistAccounts(list.sortedByDescending { it.savedAt })
    }

    private fun persistAccounts(list: List<SavedAccount>) {
        prefs.edit().putString(KEY_ACCOUNTS, ApiClient.gson.toJson(list)).apply()
    }

    private companion object {
        const val KEY_ACCOUNTS = "accounts"
    }
}
