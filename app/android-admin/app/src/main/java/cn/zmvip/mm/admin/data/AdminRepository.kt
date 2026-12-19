package cn.zmvip.mm.admin.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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

    suspend fun users(
        page: Int,
        size: Int,
        q: String,
        role: String,
        group: String,
        status: String
    ): PageResult<AdminUser> = io {
        val params = buildMap {
            put("page", page.toString())
            put("size", size.toString())
            if (q.isNotBlank()) put("q", q)
            if (role.isNotBlank()) put("role", role)
            if (group.isNotBlank()) put("group", group)
            if (status.isNotBlank()) put("status", status)
        }
        AdminApi.get("/admin/users", params)
    }

    suspend fun createUser(body: CreateUserBody): AdminUser = io {
        AdminApi.post("/admin/users", body)
    }

    suspend fun updateUser(uid: Int, body: UpdateUserBody): AdminUser = io {
        AdminApi.put("/admin/users/$uid", body)
    }

    suspend fun resetPassword(uid: Int, password: String, tradePassword: String) {
        io {
            AdminApi.post<Unit>(
                "/admin/users/$uid/reset-password",
                mapOf("password" to password),
                extraHeaders = tradeHeader(tradePassword)
            )
        }
    }

    suspend fun deleteUser(uid: Int, tradePassword: String) {
        io { AdminApi.delete<Unit>("/admin/users/$uid", extraHeaders = tradeHeader(tradePassword)) }
    }

    private fun tradeHeader(tradePassword: String): Map<String, String> =
        mapOf("X-Trade-Password" to tradePassword)

    suspend fun wallet(uid: Int): AdminWalletResult = io {
        AdminApi.get("/admin/wallets/$uid")
    }

    suspend fun adjustWallet(uid: Int, amount: Long, remark: String, tradePassword: String): AdminWallet = io {
        AdminApi.post(
            "/admin/wallets/$uid/adjust",
            mapOf("amount" to amount, "remark" to remark),
            extraHeaders = tradeHeader(tradePassword)
        )
    }

    suspend fun walletInfo(): AdminWallet = io { AdminApi.get("/wallet") }

    suspend fun apiKeys(page: Int, size: Int, q: String): PageResult<ApiKeyInfo> = io {
        val params = buildMap {
            put("page", page.toString())
            put("size", size.toString())
            if (q.isNotBlank()) put("q", q)
        }
        AdminApi.get("/admin/api-keys", params)
    }

    suspend fun createApiKey(
        name: String,
        scopes: List<String>,
        domains: List<String>,
        remark: String,
        tradePassword: String
    ): ApiKeyCreateResult = io {
        AdminApi.post(
            "/admin/api-keys",
            mapOf(
                "name" to name,
                "scopes" to scopes,
                "domains" to domains,
                "remark" to remark,
                "trade_password" to tradePassword
            )
        )
    }

    suspend fun updateApiKey(
        id: Long,
        name: String,
        scopes: List<String>,
        domains: List<String>,
        remark: String,
        status: Int,
        tradePassword: String
    ): ApiKeyInfo = io {
        AdminApi.put(
            "/admin/api-keys/$id",
            mapOf(
                "name" to name,
                "scopes" to scopes,
                "domains" to domains,
                "remark" to remark,
                "status" to status,
                "trade_password" to tradePassword
            )
        )
    }

    suspend fun deleteApiKey(id: Long, tradePassword: String) {
        io {
            AdminApi.delete<Unit>(
                "/admin/api-keys/$id",
                extraHeaders = mapOf("X-Trade-Password" to tradePassword)
            )
        }
    }

    suspend fun rotateApiKey(id: Long, tradePassword: String): ApiKeyCreateResult = io {
        AdminApi.post(
            "/admin/api-keys/$id/rotate",
            null,
            extraHeaders = mapOf("X-Trade-Password" to tradePassword)
        )
    }

    suspend fun setTradePassword(newPassword: String, oldPassword: String): TradePasswordResult = io {
        AdminApi.put(
            "/wallet/trade-password",
            mapOf("new_password" to newPassword, "old_password" to oldPassword)
        )
    }

    suspend fun feedback(page: Int, size: Int, status: String, q: String): PageResult<Feedback> = io {
        val params = buildMap {
            put("page", page.toString())
            put("size", size.toString())
            if (status.isNotBlank()) put("status", status)
            if (q.isNotBlank()) put("q", q)
        }
        AdminApi.get("/admin/feedback", params)
    }

    suspend fun updateFeedback(id: Long, body: UpdateFeedbackBody) {
        io { AdminApi.put<Unit>("/admin/feedback/$id", body) }
    }

    suspend fun deleteFeedback(id: Long) {
        io { AdminApi.delete<Unit>("/admin/feedback/$id") }
    }

    suspend fun files(scope: String, page: Int, size: Int, q: String, kind: String = ""): FilePage = io {
        val params = buildMap {
            put("scope", scope)
            put("page", page.toString())
            put("size", size.toString())
            if (q.isNotBlank()) put("q", q)
            if (kind.isNotBlank()) put("kind", kind)
        }
        AdminApi.get("/admin/files", params)
    }

    suspend fun uploadFile(
        scope: String,
        file: File,
        fileName: String,
        mime: String,
        onProgress: (Long, Long) -> Unit
    ): FileEntry = io {
        AdminApi.uploadFile<FileEntry>(scope, file, fileName, mime, onProgress)
    }

    suspend fun deleteFile(scope: String, path: String) {
        io {
            AdminApi.delete<Unit>(
                "/admin/files?scope=" + java.net.URLEncoder.encode(scope, "UTF-8") +
                    "&path=" + java.net.URLEncoder.encode(path, "UTF-8")
            )
        }
    }

    suspend fun downloadFile(scope: String, path: String, dest: File, onProgress: (Long, Long) -> Unit) = io {
        AdminApi.downloadAdminFile(scope, path, dest, onProgress)
    }

    suspend fun apps(page: Int, size: Int, platform: String, status: String, q: String): PageResult<AppRelease> = io {
        val params = buildMap {
            put("page", page.toString())
            put("size", size.toString())
            if (platform.isNotBlank()) put("platform", platform)
            if (status.isNotBlank()) put("status", status)
            if (q.isNotBlank()) put("q", q)
        }
        AdminApi.get("/admin/apps", params)
    }

    suspend fun uploadApp(
        platform: String,
        version: String,
        build: Int,
        targetGroup: String,
        targetSite: Long,
        changelog: String,
        forceUpdate: Boolean,
        file: File,
        fileName: String,
        onProgress: (Long, Long) -> Unit
    ): AppRelease = io {
        AdminApi.uploadApp<AppRelease>(
            platform, version, build, targetGroup, targetSite, changelog, forceUpdate, file, fileName, onProgress
        )
    }

    suspend fun updateApp(
        id: Long,
        version: String,
        build: Int,
        targetGroup: String,
        targetSite: Long,
        status: String,
        changelog: String,
        forceUpdate: Boolean
    ): AppRelease = io {
        AdminApi.put(
            "/admin/apps/$id",
            mapOf(
                "version" to version,
                "build" to build,
                "target_group" to targetGroup,
                "target_site" to targetSite,
                "status" to status,
                "changelog" to changelog,
                "force_update" to forceUpdate
            )
        )
    }

    suspend fun deleteApp(id: Long) {
        io { AdminApi.delete<Unit>("/admin/apps/$id") }
    }

    suspend fun notices(page: Int, size: Int): PageResult<Notice> = io {
        AdminApi.get("/admin/notices", mapOf("page" to page.toString(), "size" to size.toString()))
    }

    suspend fun createNotice(
        title: String,
        content: String,
        targetGroup: String,
        sendUsers: Boolean,
        siteIds: List<Long>
    ) = io {
        AdminApi.post<Unit>(
            "/admin/notices",
            mapOf(
                "title" to title,
                "content" to content,
                "target_group" to targetGroup,
                "send_users" to sendUsers,
                "site_ids" to siteIds
            )
        )
    }

    suspend fun deleteNotice(id: Long) {
        io { AdminApi.delete<Unit>("/admin/notices/$id") }
    }

    suspend fun subscriptions(): PageResult<SubscriptionAccount> = io {
        AdminApi.get("/admin/subscriptions")
    }

    suspend fun subscription(id: Long): SubscriptionAccount = io {
        AdminApi.get("/admin/subscriptions/$id")
    }

    suspend fun createSubscription(
        name: String,
        avatar: String,
        avatarText: String,
        description: String,
        enabled: Boolean,
        sort: Int = 0
    ): SubscriptionAccount = io {
        AdminApi.post(
            "/admin/subscriptions",
            mapOf(
                "name" to name,
                "avatar" to avatar,
                "avatar_text" to avatarText,
                "description" to description,
                "status" to if (enabled) 1 else 0,
                "sort" to sort
            )
        )
    }

    suspend fun updateSubscription(
        id: Long,
        name: String,
        avatar: String,
        avatarText: String,
        description: String,
        enabled: Boolean,
        sort: Int,
        menus: List<SubscriptionMenu>? = null
    ): SubscriptionAccount = io {
        val body = mutableMapOf<String, Any>(
            "name" to name,
            "avatar" to avatar,
            "avatar_text" to avatarText,
            "description" to description,
            "status" to if (enabled) 1 else 0,
            "sort" to sort
        )
        if (menus != null) body["menus"] = menus
        AdminApi.put("/admin/subscriptions/$id", body)
    }

    suspend fun deleteSubscription(id: Long) {
        io { AdminApi.delete<Unit>("/admin/subscriptions/$id") }
    }

    suspend fun saveSubscriptionModules(id: Long, modules: List<SubscriptionModule>): SubscriptionAccount = io {
        AdminApi.put("/admin/subscriptions/$id/modules", mapOf("modules" to modules))
    }

    suspend fun pushSubscription(id: Long, title: String, content: String): SubscriptionPushResult = io {
        AdminApi.post("/admin/subscriptions/$id/push", mapOf("title" to title, "content" to content))
    }

    suspend fun miniApps(): List<MiniApp> = io {
        AdminApi.get<MiniAppListResult>("/miniapps").list
    }

    suspend fun sites(): List<SiteAuth> = io {
        AdminApi.get<SiteList>("/admin/sites").list
    }

    suspend fun updateSite(id: Long, allowNotice: Boolean? = null, allowApp: Boolean? = null): SiteAuth = io {
        val body = mutableMapOf<String, Any>()
        allowNotice?.let { body["allow_notice"] = it }
        allowApp?.let { body["allow_app"] = it }
        AdminApi.put("/admin/sites/$id", body)
    }

    suspend fun settings(): SiteSettings = io { AdminApi.get("/admin/settings") }

    suspend fun systemInfo(): SystemInfo = io { AdminApi.get("/admin/system-info") }

    suspend fun testEmail(to: String) {
        io { AdminApi.post<Unit>("/admin/settings/test-email", mapOf("to" to to)) }
    }

    suspend fun testSms(phone: String) {
        io { AdminApi.post<Unit>("/admin/settings/test-sms", mapOf("phone" to phone)) }
    }

    suspend fun saveSettings(values: Map<String, String>): SiteSettings = io {
        AdminApi.put("/admin/settings", values)
    }

    suspend fun pushApp(id: Long, group: String, targetSite: Long = 0) {
        io {
            AdminApi.post<Unit>(
                "/admin/apps/$id/push",
                mapOf("target_group" to group, "target_site" to targetSite)
            )
        }
    }

    suspend fun offlineApp(id: Long) {
        io { AdminApi.post<Unit>("/admin/apps/$id/offline") }
    }

    private fun acct(accountId: Long): String =
        if (accountId > 0) "?account_id=$accountId" else ""

    suspend fun systemMessages(accountId: Long): SystemMessagesConfig = io {
        AdminApi.get("/admin/system-messages", mapOf("account_id" to accountId.toString()))
    }

    suspend fun saveSystemEndpoint(
        accountId: Long,
        id: Long,
        name: String,
        slug: String,
        description: String,
        events: List<String>,
        enabled: Boolean
    ): Long = io {
        val body = mapOf(
            "name" to name,
            "slug" to slug,
            "description" to description,
            "events" to events,
            "enabled" to if (enabled) 1 else 0
        )
        if (id == 0L) {
            AdminApi.post<Map<String, Long>>("/admin/system-messages/endpoints" + acct(accountId), body)["id"] ?: 0
        } else {
            AdminApi.put<Map<String, Long>>("/admin/system-messages/endpoints/$id" + acct(accountId), body)["id"] ?: 0
        }
    }

    suspend fun deleteSystemEndpoint(accountId: Long, id: Long) {
        io { AdminApi.delete<Unit>("/admin/system-messages/endpoints/$id" + acct(accountId)) }
    }

    suspend fun saveSystemRule(
        accountId: Long,
        id: Long,
        name: String,
        endpointId: Long,
        eventKey: String,
        enabled: Boolean,
        mode: String,
        delaySeconds: Int,
        scheduleCron: String,
        titleTemplate: String,
        contentTemplate: String,
        link: String,
        targetScope: String,
        targetUids: List<Int>,
        targetGroup: String
    ): Long = io {
        val body = mapOf(
            "name" to name,
            "endpoint_id" to endpointId,
            "event_key" to eventKey,
            "enabled" to if (enabled) 1 else 0,
            "mode" to mode,
            "delay_seconds" to delaySeconds,
            "schedule_cron" to scheduleCron,
            "title_template" to titleTemplate,
            "content_template" to contentTemplate,
            "link" to link,
            "target_scope" to targetScope,
            "target_uids" to targetUids,
            "target_group" to targetGroup
        )
        if (id == 0L) {
            AdminApi.post<Map<String, Long>>("/admin/system-messages/rules" + acct(accountId), body)["id"] ?: 0
        } else {
            AdminApi.put<Map<String, Long>>("/admin/system-messages/rules/$id" + acct(accountId), body)["id"] ?: 0
        }
    }

    suspend fun deleteSystemRule(accountId: Long, id: Long) {
        io { AdminApi.delete<Unit>("/admin/system-messages/rules/$id" + acct(accountId)) }
    }

    suspend fun saveSystemWebhook(
        accountId: Long,
        id: Long,
        name: String,
        url: String,
        secret: String,
        events: List<String>,
        enabled: Boolean
    ): Long = io {
        val body = mapOf(
            "name" to name,
            "url" to url,
            "secret" to secret,
            "events" to events,
            "enabled" to if (enabled) 1 else 0
        )
        if (id == 0L) {
            AdminApi.post<Map<String, Long>>("/admin/system-messages/webhooks" + acct(accountId), body)["id"] ?: 0
        } else {
            AdminApi.put<Map<String, Long>>("/admin/system-messages/webhooks/$id" + acct(accountId), body)["id"] ?: 0
        }
    }

    suspend fun deleteSystemWebhook(accountId: Long, id: Long) {
        io { AdminApi.delete<Unit>("/admin/system-messages/webhooks/$id" + acct(accountId)) }
    }

    suspend fun systemTasks(accountId: Long, page: Int, size: Int, status: String): SystemTaskPage = io {
        val params = buildMap {
            put("account_id", accountId.toString())
            put("page", page.toString())
            put("size", size.toString())
            if (status.isNotBlank()) put("status", status)
        }
        AdminApi.get("/admin/system-messages/tasks", params)
    }

    suspend fun retrySystemTask(accountId: Long, id: Long) {
        io { AdminApi.post<Unit>("/admin/system-messages/tasks/$id/retry" + acct(accountId)) }
    }

    suspend fun testSystemPush(
        accountId: Long,
        title: String,
        content: String,
        uids: List<Int>,
        scope: String,
        group: String,
        link: String
    ): SystemTestPushResult = io {
        AdminApi.post(
            "/admin/system-messages/test" + acct(accountId),
            mapOf(
                "title" to title,
                "content" to content,
                "uids" to uids,
                "scope" to scope,
                "group" to group,
                "link" to link
            )
        )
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
