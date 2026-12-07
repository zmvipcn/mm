package cn.zmvip.mm.admin.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AdminRepository(private val session: AdminSession) {

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    suspend fun login(account: String, password: String): AuthResult = io {
        AdminApi.post<AuthResult>(
            "/auth/login",
            mapOf("account" to account, "password" to password),
            auth = false
        )
    }

    suspend fun me(): MeResult = io { AdminApi.get<MeResult>("/auth/me") }

    suspend fun logout() {
        runCatching { io { AdminApi.post<Unit>("/auth/logout") } }
        AdminApi.token = null
    }

    fun applySession(result: AuthResult) {
        AdminApi.token = result.token
        session.save(result)
    }

    suspend fun stats(): AdminStats = io { AdminApi.get<AdminStats>("/admin/stats") }

    suspend fun users(page: Int, size: Int, q: String, status: String): PageResult<AdminUser> = io {
        val params = buildMap {
            put("page", page.toString())
            put("size", size.toString())
            if (q.isNotBlank()) put("q", q)
            if (status.isNotBlank()) put("status", status)
        }
        AdminApi.get("/admin/users", params)
    }

    suspend fun updateUser(uid: Int, body: UpdateUserBody): AdminUser = io {
        AdminApi.put("/admin/users/$uid", body)
    }

    suspend fun feedback(page: Int, size: Int, status: String): PageResult<Feedback> = io {
        val params = buildMap {
            put("page", page.toString())
            put("size", size.toString())
            if (status.isNotBlank()) put("status", status)
        }
        AdminApi.get("/admin/feedback", params)
    }

    suspend fun updateFeedback(id: Long, body: UpdateFeedbackBody) {
        io { AdminApi.put<Unit>("/admin/feedback/$id", body) }
    }

    suspend fun deleteFeedback(id: Long) {
        io { AdminApi.delete<Unit>("/admin/feedback/$id") }
    }

    suspend fun apps(page: Int, size: Int): PageResult<AppRelease> = io {
        AdminApi.get("/admin/apps", mapOf("page" to page.toString(), "size" to size.toString()))
    }

    suspend fun pushApp(id: Long, group: String) {
        io { AdminApi.post<Unit>("/admin/apps/$id/push", mapOf("target_group" to group)) }
    }

    suspend fun offlineApp(id: Long) {
        io { AdminApi.post<Unit>("/admin/apps/$id/offline") }
    }

    suspend fun latestAdminApp(version: String, build: Int): LatestAppResult = io {
        AdminApi.get(
            "/app/latest",
            mapOf(
                "platform" to "android-admin",
                "group" to "all",
                "version" to version,
                "build" to build.toString()
            ),
            auth = false
        )
    }
}
