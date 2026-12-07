package cn.zmvip.mm.admin.data

import android.content.Context

class AdminSession(context: Context) {
    private val prefs = context.getSharedPreferences("mm_admin_session", Context.MODE_PRIVATE)

    val token: String? get() = prefs.getString("token", null)?.takeIf { it.isNotBlank() }

    fun user(): AdminUser? {
        val raw = prefs.getString("user", null) ?: return null
        return runCatching { AdminApi.gson.fromJson(raw, AdminUser::class.java) }.getOrNull()
    }

    fun save(result: AuthResult) {
        prefs.edit()
            .putString("token", result.token)
            .putString("user", AdminApi.gson.toJson(result.user))
            .apply()
    }

    fun saveUser(user: AdminUser) {
        prefs.edit().putString("user", AdminApi.gson.toJson(user)).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
