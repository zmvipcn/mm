package cn.zmvip.mm.data

import android.content.Context

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("mm_session", Context.MODE_PRIVATE)

    var token: String?
        get() = prefs.getString("token", null)
        set(value) {
            prefs.edit().putString("token", value).apply()
        }

    fun save(auth: AuthResult) {
        token = auth.token
        prefs.edit().putString("user", ApiClient.gson.toJson(auth.user)).apply()
    }

    fun user(): User? {
        val raw = prefs.getString("user", null) ?: return null
        return runCatching { ApiClient.gson.fromJson(raw, User::class.java) }.getOrNull()
    }

    fun saveUser(user: User) {
        prefs.edit().putString("user", ApiClient.gson.toJson(user)).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}