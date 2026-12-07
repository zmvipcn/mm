package cn.zmvip.mm.data

import android.content.Context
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

    fun logoutActive() {
        val uid = user()?.uid
        if (uid != null) {
            persistAccounts(accounts().filterNot { it.user.uid == uid })
        }
        clearActive()
    }

    fun clearActive() {
        ApiClient.token = null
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
