package cn.zmvip.mm.admin.data

import com.google.gson.annotations.SerializedName

data class AdminUser(
    val id: Long = 0,
    val uid: Int = 0,
    val username: String = "",
    val nickname: String? = null,
    val avatar: String? = null,
    val bio: String? = null,
    @SerializedName("real_name") val realName: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val signature: String? = null,
    val role: String = "user",
    @SerializedName("user_group") val userGroup: String = "test",
    val status: Int = 1,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("last_seen_at") val lastSeenAt: String? = null,
    val permissions: List<String>? = null,
    @SerializedName("is_super") val isSuper: Boolean = false
) {
    val displayName: String get() = nickname?.takeIf { it.isNotBlank() } ?: username
    val isAdmin: Boolean get() = role == "admin" || role == "super_admin"
}

data class AuthResult(
    val token: String = "",
    @SerializedName("expires_at") val expiresAt: String? = null,
    val user: AdminUser = AdminUser()
)

data class MeResult(val user: AdminUser = AdminUser(), val online: Boolean = false)

data class AdminStats(
    val users: Int = 0,
    val disabled: Int = 0,
    val admins: Int = 0,
    val messages: Int = 0,
    val conversations: Int = 0,
    val online: Int = 0,
    val groups: Map<String, Int> = emptyMap(),
    val apps: Int = 0,
    @SerializedName("feedback_pending") val feedbackPending: Int = 0
)

data class PageResult<T>(
    val list: List<T> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val size: Int = 20
)

data class Feedback(
    val id: Long = 0,
    @SerializedName("user_uid") val userUid: Int = 0,
    val type: String = "other",
    val content: String = "",
    val contact: String = "",
    @SerializedName("source_type") val sourceType: String = "app",
    @SerializedName("source_name") val sourceName: String = "",
    @SerializedName("source_domain") val sourceDomain: String = "",
    val status: String = "pending",
    val reply: String = "",
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    val nickname: String? = null,
    val username: String? = null
)

data class AppRelease(
    val id: Long = 0,
    val platform: String = "android-admin",
    val version: String = "",
    val build: Int = 0,
    @SerializedName("file_name") val fileName: String = "",
    @SerializedName("file_url") val fileUrl: String = "",
    @SerializedName("file_size") val fileSize: Long = 0,
    val changelog: String = "",
    @SerializedName("force_update") val forceUpdate: Boolean = false,
    @SerializedName("target_group") val targetGroup: String = "all",
    @SerializedName("target_site") val targetSite: Long = 0,
    val status: String = "draft",
    val downloads: Int = 0,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("published_at") val publishedAt: String? = null
)

data class LatestAppResult(
    val release: AppRelease? = null,
    @SerializedName("update_available") val updateAvailable: Boolean = false
)

data class CreateUserBody(
    val username: String = "",
    val password: String = "",
    val nickname: String = "",
    val role: String = "user",
    @SerializedName("user_group") val userGroup: String = "test"
)

data class UpdateUserBody(
    val nickname: String? = null,
    @SerializedName("real_name") val realName: String? = null,
    val phone: String? = null,
    val email: String? = null,
    val signature: String? = null,
    val role: String? = null,
    @SerializedName("user_group") val userGroup: String? = null,
    val status: Int? = null
)

data class UpdateFeedbackBody(val status: String? = null, val reply: String? = null)

data class AdminWallet(
    val uid: Int = 0,
    val balance: Long = 0,
    @SerializedName("trade_password_set") val tradePasswordSet: Boolean = false
)

data class AdminWalletResult(
    val wallet: AdminWallet? = null,
    val user: AdminUser? = null
)

data class TradePasswordResult(
    @SerializedName("trade_password_set") val tradePasswordSet: Boolean = false
)

data class ApiKeyInfo(
    val id: Long = 0,
    val name: String = "",
    @SerializedName("key_prefix") val keyPrefix: String = "",
    val scopes: String = "",
    val domains: String = "",
    val status: Int = 1,
    val remark: String = "",
    @SerializedName("last_used_at") val lastUsedAt: String? = null,
    @SerializedName("created_by") val createdBy: Int = 0,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null
) {
    val enabled: Boolean get() = status == 1
    val scopeList: List<String>
        get() = scopes.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    val domainList: List<String>
        get() = domains.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

data class ApiKeyCreateResult(
    val key: String = "",
    val item: ApiKeyInfo? = null
)

fun apiScopeLabel(scope: String): String = when (scope) {
    "user:read" -> "用户资料"
    "login" -> "用户登录"
    "chat" -> "聊天"
    "wallet" -> "M豆钱包"
    "feedback" -> "用户反馈"
    "notice" -> "系统通知"
    "app" -> "APP 推送"
    else -> scope
}

data class FileEntry(
    val name: String = "",
    val path: String = "",
    val url: String = "",
    val ext: String = "",
    val size: Long = 0,
    @SerializedName("mod_time") val modTime: String? = null,
    val private: Boolean = false,
    val kind: String = "other"
)

data class FilePage(
    val list: List<FileEntry> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val size: Int = 30,
    @SerializedName("total_size") val totalSize: Long = 0
)

data class SiteSettings(
    @SerializedName("site_name") val siteName: String = "MM",
    @SerializedName("site_description") val siteDescription: String = "",
    val announcement: String = "",
    @SerializedName("support_email") val supportEmail: String = "",
    @SerializedName("register_enabled") val registerEnabled: String = "1",
    @SerializedName("maintenance_mode") val maintenanceMode: String = "0",
    @SerializedName("feedback_enabled") val feedbackEnabled: String = "1",
    @SerializedName("app_download_note") val appDownloadNote: String = "",
    @SerializedName("smtp_enabled") val smtpEnabled: String = "0",
    @SerializedName("smtp_host") val smtpHost: String = "",
    @SerializedName("smtp_port") val smtpPort: String = "465",
    @SerializedName("smtp_username") val smtpUsername: String = "",
    @SerializedName("smtp_password_set") val smtpPasswordSet: String = "0",
    @SerializedName("smtp_secure") val smtpSecure: String = "ssl",
    @SerializedName("smtp_from") val smtpFrom: String = "",
    @SerializedName("smtp_from_name") val smtpFromName: String = "MM",
    @SerializedName("sms_enabled") val smsEnabled: String = "0",
    @SerializedName("sms_provider") val smsProvider: String = "aliyun",
    @SerializedName("aliyun_access_key_id") val aliyunAccessKeyId: String = "",
    @SerializedName("aliyun_access_key_secret_set") val aliyunAccessKeySecretSet: String = "0",
    @SerializedName("aliyun_sign_name") val aliyunSignName: String = "",
    @SerializedName("aliyun_template_code") val aliyunTemplateCode: String = "",
    @SerializedName("tencent_secret_id") val tencentSecretId: String = "",
    @SerializedName("tencent_secret_key_set") val tencentSecretKeySet: String = "0",
    @SerializedName("tencent_sdk_app_id") val tencentSdkAppId: String = "",
    @SerializedName("tencent_sign_name") val tencentSignName: String = "",
    @SerializedName("tencent_template_id") val tencentTemplateId: String = ""
)

data class SystemInfo(
    @SerializedName("app_env") val appEnv: String = "",
    val port: String = "",
    @SerializedName("public_base_url") val publicBaseUrl: String = "",
    @SerializedName("go_version") val goVersion: String = "",
    val os: String = "",
    val arch: String = "",
    val cpu: Int = 0,
    val goroutines: Int = 0,
    @SerializedName("uptime_seconds") val uptimeSeconds: Long = 0,
    @SerializedName("server_time") val serverTime: String = "",
    @SerializedName("db_ok") val dbOk: Boolean = false,
    @SerializedName("redis_ok") val redisOk: Boolean = false,
    val users: Int = 0,
    val conversations: Int = 0,
    val messages: Int = 0,
    @SerializedName("api_keys") val apiKeys: Int = 0,
    @SerializedName("app_releases") val appReleases: Int = 0,
    @SerializedName("upload_dir") val uploadDir: String = "",
    @SerializedName("download_dir") val downloadDir: String = "",
    @SerializedName("private_dir") val privateDir: String = ""
)

class ApiException(val code: Int, override val message: String) : Exception(message)

fun roleRank(role: String): Int = when (role) {
    "super_admin" -> 3
    "admin" -> 2
    "user" -> 1
    else -> 0
}

fun roleLabel(role: String): String = when (role) {
    "super_admin" -> "超级管理员"
    "admin" -> "管理员"
    else -> "普通用户"
}

fun groupLabel(group: String): String = when (group) {
    "trial" -> "尝鲜用户"
    "formal" -> "正式用户"
    else -> "测试用户"
}

fun statusLabel(status: String): String = when (status) {
    "processing" -> "处理中"
    "done" -> "已完成"
    else -> "待处理"
}

fun platformLabel(platform: String): String = when (platform) {
    "android" -> "Android"
    "android-admin" -> "Android 管理端"
    "harmony" -> "HarmonyOS"
    "harmony-admin" -> "HarmonyOS 管理端"
    "ios" -> "iOS"
    "windows" -> "Windows"
    else -> platform
}

fun formatTime(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    val date = runCatching { java.time.OffsetDateTime.parse(iso) }.getOrNull() ?: return iso
    val local = date.atZoneSameInstant(java.time.ZoneId.systemDefault())
    return String.format("%04d-%02d-%02d %02d:%02d", local.year, local.monthValue, local.dayOfMonth, local.hour, local.minute)
}


data class Notice(
    val id: Long = 0,
    val title: String = "",
    val content: String = "",
    @SerializedName("target_group") val targetGroup: String = "all",
    @SerializedName("user_count") val userCount: Int = 0,
    @SerializedName("created_by") val createdBy: Int = 0,
    @SerializedName("created_at") val createdAt: String? = null,
    val sites: String = ""
)

data class SiteList(val list: List<SiteAuth> = emptyList(), val total: Int = 0)

data class SiteAuth(
    val id: Long = 0,
    val name: String = "",
    val domains: String = "",
    val status: Int = 1,
    @SerializedName("allow_notice") val allowNotice: Boolean = false,
    @SerializedName("allow_app") val allowApp: Boolean = false,
    @SerializedName("last_used_at") val lastUsedAt: String? = null
)

data class SubscriptionLink(
    val title: String = "",
    val url: String = "",
    val desc: String = ""
)

data class SubscriptionModule(
    val id: Long = 0,
    @SerializedName("account_id") val accountId: Long = 0,
    val type: String = "notice",
    val title: String = "",
    val content: String = "",
    val image: String = "",
    val link: String = "",
    val items: List<SubscriptionLink>? = null,
    val sort: Int = 0,
    val enabled: Int = 1
) {
    val isEnabled: Boolean get() = enabled != 0
}

data class SubscriptionMenu(
    val title: String = "",
    val type: String = "",
    val value: String = "",
    val children: List<SubscriptionMenu>? = null
)

data class SubscriptionAccount(
    val id: Long = 0,
    val name: String = "",
    val avatar: String = "",
    val description: String = "",
    val type: String = "custom",
    val status: Int = 1,
    val sort: Int = 0,
    @SerializedName("created_by") val createdBy: Int = 0,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("user_count") val userCount: Int = 0,
    @SerializedName("module_count") val moduleCount: Int = 0,
    val menus: List<SubscriptionMenu>? = null,
    val modules: List<SubscriptionModule>? = null
) {
    val isSystem: Boolean get() = type == "system"
    val enabled: Boolean get() = status == 1
}

data class SubscriptionPushResult(val sent: Int = 0)

fun subscriptionModuleLabel(type: String): String = when (type) {
    "banner" -> "横幅图片"
    "notice" -> "公告文本"
    "rich_text" -> "图文内容"
    "links" -> "链接列表"
    "button" -> "按钮"
    else -> type
}
