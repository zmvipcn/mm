package cn.zmvip.mm.admin

import android.app.Application
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.zmvip.mm.admin.data.AdminApi
import cn.zmvip.mm.admin.data.AdminRepository
import cn.zmvip.mm.admin.data.AdminSession
import cn.zmvip.mm.admin.data.AdminStats
import cn.zmvip.mm.admin.data.AdminUser
import cn.zmvip.mm.admin.data.AdminWallet
import cn.zmvip.mm.admin.data.ApiKeyCreateResult
import cn.zmvip.mm.admin.data.ApiKeyInfo
import cn.zmvip.mm.admin.data.ApiException
import cn.zmvip.mm.admin.data.AppRelease
import cn.zmvip.mm.admin.data.AuthResult
import cn.zmvip.mm.admin.data.CreateUserBody
import cn.zmvip.mm.admin.data.Feedback
import cn.zmvip.mm.admin.data.FileEntry
import cn.zmvip.mm.admin.data.MiniApp
import cn.zmvip.mm.admin.data.Notice
import cn.zmvip.mm.admin.data.Perm
import cn.zmvip.mm.admin.data.SiteAuth
import cn.zmvip.mm.admin.data.SiteSettings
import cn.zmvip.mm.admin.data.SubscriptionAccount
import cn.zmvip.mm.admin.data.SubscriptionMenu
import cn.zmvip.mm.admin.data.SubscriptionModule
import cn.zmvip.mm.admin.data.SystemInfo
import cn.zmvip.mm.admin.data.SystemMessagesConfig
import cn.zmvip.mm.admin.data.SystemPushTask
import cn.zmvip.mm.admin.data.UpdateDownloadPhase
import cn.zmvip.mm.admin.data.UpdateDownloadState
import cn.zmvip.mm.admin.data.UpdateDownloader
import cn.zmvip.mm.admin.data.UpdateFeedbackBody
import cn.zmvip.mm.admin.data.UpdateUserBody
import cn.zmvip.mm.admin.data.hasAnyPermission
import cn.zmvip.mm.admin.data.hasPermission
import cn.zmvip.mm.admin.data.roleRank
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

data class SharedFile(val name: String, val path: String, val mime: String)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val session = AdminSession(app)
    private val repo = AdminRepository(session)
    private val updater = UpdateDownloader(app)

    var booting by mutableStateOf(true)
        private set
    var user by mutableStateOf<AdminUser?>(null)
        private set
    var tab by mutableStateOf(0)
        private set
    var messagePage by mutableStateOf("notices")
        private set
    var filePage by mutableStateOf("apps")
        private set
    var moreSection by mutableStateOf("api")
        private set

    var account by mutableStateOf("")
    var password by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var browserUrl by mutableStateOf<String?>(null)
        private set

    var stats by mutableStateOf<AdminStats?>(null)
        private set
    var users by mutableStateOf<List<AdminUser>>(emptyList())
        private set
    var userTotal by mutableStateOf(0)
        private set
    var userPage by mutableStateOf(1)
        private set
    var userQuery by mutableStateOf("")
    var userRoleFilter by mutableStateOf("")
    var userGroupFilter by mutableStateOf("")
    var userStatus by mutableStateOf("")
    var usersLoading by mutableStateOf(false)
        private set

    var notices by mutableStateOf<List<Notice>>(emptyList())
        private set
    var noticeTotal by mutableStateOf(0)
        private set
    var noticePage by mutableStateOf(1)
        private set
    var noticesLoading by mutableStateOf(false)
        private set
    var noticeSites by mutableStateOf<List<SiteAuth>>(emptyList())
        private set
    var noticeSending by mutableStateOf(false)
        private set
    var miniApps by mutableStateOf<List<MiniApp>>(emptyList())
        private set
    var miniAppsLoading by mutableStateOf(false)
        private set

    var sites by mutableStateOf<List<SiteAuth>>(emptyList())
        private set
    var sitesLoading by mutableStateOf(false)
        private set
    var siteSavingId by mutableStateOf(0L)
        private set

    var feedback by mutableStateOf<List<Feedback>>(emptyList())
        private set
    var feedbackTotal by mutableStateOf(0)
        private set
    var feedbackPage by mutableStateOf(1)
        private set
    var feedbackStatus by mutableStateOf("")
    var feedbackQuery by mutableStateOf("")
    var feedbackLoading by mutableStateOf(false)
        private set

    var subscriptions by mutableStateOf<List<SubscriptionAccount>>(emptyList())
        private set
    var subscriptionsLoading by mutableStateOf(false)
        private set
    var subscriptionFilter by mutableStateOf("all")
        private set
    var subscriptionSaving by mutableStateOf(false)
        private set
    var subscriptionPushing by mutableStateOf(false)
        private set

    var systemAccountId by mutableStateOf(0L)
        private set
    var systemMessages by mutableStateOf<SystemMessagesConfig?>(null)
        private set
    var systemMessagesLoading by mutableStateOf(false)
        private set
    var systemMessagesSaving by mutableStateOf(false)
        private set
    var systemTestRunning by mutableStateOf(false)
        private set
    var systemTasks by mutableStateOf<List<SystemPushTask>>(emptyList())
        private set
    var systemTaskTotal by mutableStateOf(0)
        private set
    var systemTaskPage by mutableStateOf(1)
        private set
    var systemTaskStatus by mutableStateOf("")
        private set
    var systemTasksLoading by mutableStateOf(false)
        private set

    val visibleSubscriptions: List<SubscriptionAccount>
        get() = when (subscriptionFilter) {
            "system" -> subscriptions.filter { it.isSystem }
            "custom" -> subscriptions.filter { !it.isSystem }
            "enabled" -> subscriptions.filter { it.enabled }
            "disabled" -> subscriptions.filter { !it.enabled }
            else -> subscriptions
        }

    var files by mutableStateOf<List<FileEntry>>(emptyList())
        private set
    var fileTotal by mutableStateOf(0)
        private set
    var fileTotalSize by mutableStateOf(0L)
        private set
    var fileScope by mutableStateOf("uploads")
        private set
    var fileKind by mutableStateOf("")
        private set
    var fileQuery by mutableStateOf("")
    var filesLoading by mutableStateOf(false)
        private set
    var fileUploading by mutableStateOf(false)
        private set
    var fileUploadDone by mutableStateOf(0L)
        private set
    var fileUploadTotal by mutableStateOf(0L)
        private set
    var fileToOpen by mutableStateOf<SharedFile?>(null)
        private set

    var apps by mutableStateOf<List<AppRelease>>(emptyList())
        private set
    var appTotal by mutableStateOf(0)
        private set
    var appPlatformFilter by mutableStateOf("")
    var appStatusFilter by mutableStateOf("")
    var appQuery by mutableStateOf("")
    var appsLoading by mutableStateOf(false)
        private set
    var appUploading by mutableStateOf(false)
        private set
    var appUploadDone by mutableStateOf(0L)
        private set
    var appUploadTotal by mutableStateOf(0L)
        private set

    var settings by mutableStateOf<SiteSettings?>(null)
        private set
    var settingsLoading by mutableStateOf(false)
        private set
    var settingsSaving by mutableStateOf(false)
        private set
    var systemInfo by mutableStateOf<SystemInfo?>(null)
        private set
    var systemInfoLoading by mutableStateOf(false)
        private set

    var actionUid by mutableStateOf(0)
        private set
    var walletTarget by mutableStateOf<AdminUser?>(null)
        private set
    var walletInfo by mutableStateOf<AdminWallet?>(null)
        private set
    var walletLoading by mutableStateOf(false)
        private set
    var walletBusy by mutableStateOf(false)
        private set
    var walletError by mutableStateOf<String?>(null)
        private set
    var selfWallet by mutableStateOf<AdminWallet?>(null)
        private set
    var tradePasswordBusy by mutableStateOf(false)
        private set
    var tradePasswordError by mutableStateOf<String?>(null)
        private set
    var apiKeys by mutableStateOf<List<ApiKeyInfo>>(emptyList())
        private set
    var apiKeyTotal by mutableStateOf(0)
        private set
    var apiKeyPage by mutableStateOf(1)
        private set
    var apiKeyQuery by mutableStateOf("")
    var apiKeysLoading by mutableStateOf(false)
        private set
    var apiKeyBusy by mutableStateOf(false)
        private set
    var apiKeyError by mutableStateOf<String?>(null)
        private set
    var newApiKey by mutableStateOf<String?>(null)
        private set
    var actionFeedbackId by mutableStateOf(0L)
        private set
    var actionAppId by mutableStateOf(0L)
        private set

    var latestRelease by mutableStateOf<AppRelease?>(null)
        private set
    var updateAvailable by mutableStateOf(false)
        private set
    var updateChecked by mutableStateOf(false)
        private set
    var updateChecking by mutableStateOf(false)
        private set
    var updateError by mutableStateOf<String?>(null)
        private set
    var updateDownload by mutableStateOf(UpdateDownloadState())
        private set
    private var updateJob: Job? = null
    private var downloadGeneration = 0

    init {
        val savedToken = session.token
        if (savedToken.isNullOrBlank()) {
            booting = false
        } else {
            AdminApi.token = savedToken
            user = session.user()
            viewModelScope.launch { verifySession() }
        }
    }

    private suspend fun verifySession() {
        val result = withTimeoutOrNull(10_000L) { runCatching { repo.me() }.getOrElse { null } }
        if (result == null) {
            clearLocalSession()
            error = "登录状态校验失败，请重新登录"
            booting = false
            return
        }
        if (!result.user.isAdmin) {
            clearLocalSession()
            error = "当前账号不是管理员，无法进入管理后台"
            booting = false
            return
        }
        user = result.user
        session.saveUser(result.user)
        booting = false
        loadAll()
        checkUpdate()
    }

    fun login() {
        if (busy) return
        error = null
        notice = null
        if (account.isBlank() || password.isEmpty()) {
            error = "请输入管理员账号和密码"
            return
        }
        viewModelScope.launch {
            busy = true
            try {
                val result = repo.login(account.trim(), password)
                AdminApi.token = result.token
                val info = repo.me()
                if (!info.user.isAdmin) {
                    repo.logout()
                    clearLocalSession()
                    error = "该账号没有管理权限，仅管理员可登录"
                    return@launch
                }
                repo.applySession(AuthResult(result.token, result.expiresAt, info.user))
                user = info.user
                password = ""
                booting = false
                loadAll()
                checkUpdate()
            } catch (e: Exception) {
                clearLocalSession()
                error = friendly(e)
            } finally {
                busy = false
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repo.logout()
            clearLocalSession()
            error = null
        }
    }

    private fun clearLocalSession() {
        AdminApi.token = null
        session.clear()
        browserUrl = null
        try {
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        } catch (_: Exception) {
        }
        user = null
        tab = 0
        filePage = "apps"
        moreSection = "api"
        stats = null
        users = emptyList()
        userTotal = 0
        userPage = 1
        userRoleFilter = ""
        userGroupFilter = ""
        userStatus = ""
        messagePage = "notices"
        subscriptions = emptyList()
        subscriptionFilter = "all"
        systemAccountId = 0
        systemMessages = null
        systemTasks = emptyList()
        systemTaskTotal = 0
        systemTaskPage = 1
        systemTaskStatus = ""
        notices = emptyList()
        noticeTotal = 0
        noticePage = 1
        noticeSites = emptyList()
        sites = emptyList()
        feedback = emptyList()
        feedbackTotal = 0
        feedbackPage = 1
        feedbackQuery = ""
        files = emptyList()
        fileTotal = 0
        fileTotalSize = 0
        fileScope = "uploads"
        fileQuery = ""
        fileToOpen = null
        apiKeys = emptyList()
        apiKeyTotal = 0
        apiKeyPage = 1
        apiKeyQuery = ""
        newApiKey = null
        apiKeyError = null
        apps = emptyList()
        appTotal = 0
        appPlatformFilter = ""
        appStatusFilter = ""
        appQuery = ""
        settings = null
        systemInfo = null
        selfWallet = null
        walletTarget = null
        walletInfo = null
        tradePasswordBusy = false
        tradePasswordError = null
        resetUpdateState()
    }

    fun clearMessages() {
        error = null
        notice = null
    }

    fun openBrowser(url: String) {
        if (url.isNotBlank()) browserUrl = url
    }

    fun closeBrowser() {
        browserUrl = null
    }

    fun firstAllowedTab(): Int = (0..4).firstOrNull { canAccessTab(it) } ?: 4

    fun selectTab(index: Int) {
        if (!canAccessTab(index)) return
        tab = index
        error = null
        notice = null
        when (index) {
            2 -> {
                if (!canAccessMessagePage(messagePage)) messagePage = firstMessagePage()
                if (messagePage.isNotBlank()) loadMessagePage(messagePage)
            }
            3 -> {
                if (!canAccessFilePage(filePage)) filePage = firstFilePage()
                if (filePage.isNotBlank()) loadFilePage(filePage)
            }
            4 -> {
                if (!moreSectionAllowed(moreSection)) moreSection = firstMoreSection()
                if (moreSection.isNotBlank()) loadMoreSection(moreSection)
            }
        }
    }

    fun selectMessagePage(page: String) {
        if (!canAccessMessagePage(page)) return
        messagePage = page
        error = null
        notice = null
        loadMessagePage(page)
    }

    fun selectFilePage(page: String) {
        if (!canAccessFilePage(page)) return
        filePage = page
        error = null
        notice = null
        loadFilePage(page)
    }

    fun selectMoreSection(section: String) {
        if (!moreSectionAllowed(section)) return
        moreSection = section
        loadMoreSection(section)
    }

    private fun loadMessagePage(page: String) {
        when (page) {
            "notices" -> viewModelScope.launch { loadNotices(true) }
            "feedback" -> viewModelScope.launch { loadFeedback(true) }
            "subscriptions" -> viewModelScope.launch { loadSubscriptions() }
        }
    }

    private fun loadFilePage(page: String) {
        if (page == "apps") viewModelScope.launch { loadApps() } else viewModelScope.launch { loadFiles() }
    }

    private fun canAccessTab(index: Int): Boolean = when (index) {
        0 -> user?.hasPermission(Perm.DASHBOARD_VIEW) == true
        1 -> user?.hasPermission(Perm.USERS_VIEW) == true
        2 -> user?.hasAnyPermission(listOf(Perm.NOTICES_VIEW, Perm.FEEDBACK_VIEW, Perm.SUBSCRIPTIONS_VIEW)) == true
        3 -> user?.hasAnyPermission(listOf(Perm.APPS_VIEW, Perm.FILES_VIEW)) == true
        else -> true
    }

    private fun canAccessMessagePage(page: String): Boolean = when (page) {
        "notices" -> user?.hasPermission(Perm.NOTICES_VIEW) == true
        "feedback" -> user?.hasPermission(Perm.FEEDBACK_VIEW) == true
        "subscriptions" -> user?.hasPermission(Perm.SUBSCRIPTIONS_VIEW) == true
        else -> false
    }

    private fun firstMessagePage(): String =
        listOf("notices", "feedback", "subscriptions").firstOrNull { canAccessMessagePage(it) } ?: ""

    private fun canAccessFilePage(page: String): Boolean = when (page) {
        "apps" -> user?.hasPermission(Perm.APPS_VIEW) == true
        "files" -> user?.hasPermission(Perm.FILES_VIEW) == true
        else -> false
    }

    private fun firstFilePage(): String =
        listOf("apps", "files").firstOrNull { canAccessFilePage(it) } ?: ""

    private fun moreSectionAllowed(section: String): Boolean = when (section) {
        "mini" -> user?.hasPermission(Perm.MINIAPPS_VIEW) == true
        "push" -> user?.hasPermission(Perm.PUSH_VIEW) == true
        "sites" -> user?.hasPermission(Perm.SITES_VIEW) == true
        "api" -> user?.hasPermission(Perm.API_KEYS_VIEW) == true
        "system", "email", "sms" -> user?.hasPermission(Perm.SETTINGS_VIEW) == true
        "info" -> user?.hasPermission(Perm.SYSTEM_INFO) == true
        else -> false
    }

    private fun firstMoreSection(): String =
        listOf("mini", "push", "sites", "api", "system", "info", "email", "sms")
            .firstOrNull { moreSectionAllowed(it) } ?: ""

    private fun loadMoreSection(section: String) {
        error = null
        notice = null
        when (section) {
            "mini" -> viewModelScope.launch { loadMiniApps() }
            "api" -> viewModelScope.launch { loadApiKeys(true) }
            "sites" -> viewModelScope.launch { loadSites() }
            "system", "email", "sms" -> viewModelScope.launch { loadSettings() }
            "info" -> viewModelScope.launch { loadSystemInfo() }
        }
    }

    private suspend fun loadApiKeys(reset: Boolean) {
        if (apiKeysLoading) return
        apiKeysLoading = true
        apiKeyError = null
        try {
            val target = if (reset) 1 else apiKeyPage + 1
            val result = repo.apiKeys(target, 20, apiKeyQuery)
            apiKeys = if (reset) result.list else apiKeys + result.list
            apiKeyTotal = result.total
            apiKeyPage = result.page
        } catch (e: Exception) {
            apiKeyError = friendly(e)
        } finally {
            apiKeysLoading = false
        }
    }

    fun searchApiKeys(query: String) {
        apiKeyQuery = query
        viewModelScope.launch { loadApiKeys(true) }
    }

    fun loadMoreApiKeys() {
        viewModelScope.launch { loadApiKeys(false) }
    }

    fun createApiKey(
        name: String,
        scopes: List<String>,
        domains: List<String>,
        remark: String,
        tradePassword: String,
        onDone: (String?) -> Unit
    ) {
        if (apiKeyBusy) return
        viewModelScope.launch {
            apiKeyBusy = true
            apiKeyError = null
            try {
                val result: ApiKeyCreateResult = repo.createApiKey(name, scopes, domains, remark, tradePassword)
                newApiKey = result.key
                notice = "API 密钥已创建"
                onDone(null)
                loadApiKeys(true)
            } catch (e: Exception) {
                val message = friendly(e)
                apiKeyError = message
                onDone(message)
            } finally {
                apiKeyBusy = false
            }
        }
    }

    fun updateApiKey(
        id: Long,
        name: String,
        scopes: List<String>,
        domains: List<String>,
        remark: String,
        status: Int,
        tradePassword: String,
        onDone: (String?) -> Unit
    ) {
        if (apiKeyBusy) return
        viewModelScope.launch {
            apiKeyBusy = true
            apiKeyError = null
            try {
                repo.updateApiKey(id, name, scopes, domains, remark, status, tradePassword)
                notice = "API 密钥已更新"
                onDone(null)
                loadApiKeys(true)
            } catch (e: Exception) {
                val message = friendly(e)
                apiKeyError = message
                onDone(message)
            } finally {
                apiKeyBusy = false
            }
        }
    }

    fun rotateApiKey(id: Long, tradePassword: String, onDone: (String?) -> Unit) {
        if (apiKeyBusy) return
        viewModelScope.launch {
            apiKeyBusy = true
            apiKeyError = null
            try {
                val result = repo.rotateApiKey(id, tradePassword)
                newApiKey = result.key
                notice = "API 密钥已轮换"
                onDone(null)
                loadApiKeys(true)
            } catch (e: Exception) {
                val message = friendly(e)
                apiKeyError = message
                onDone(message)
            } finally {
                apiKeyBusy = false
            }
        }
    }

    fun deleteApiKey(id: Long, tradePassword: String, onDone: (String?) -> Unit) {
        if (apiKeyBusy) return
        viewModelScope.launch {
            apiKeyBusy = true
            apiKeyError = null
            try {
                repo.deleteApiKey(id, tradePassword)
                notice = "API 密钥已删除"
                onDone(null)
                loadApiKeys(true)
            } catch (e: Exception) {
                val message = friendly(e)
                apiKeyError = message
                onDone(message)
            } finally {
                apiKeyBusy = false
            }
        }
    }

    fun clearNewApiKey() {
        newApiKey = null
    }

    fun clearApiKeyError() {
        apiKeyError = null
    }

    fun refresh() {
        viewModelScope.launch {
            error = null
            when (tab) {
                1 -> loadUsers(true)
                2 -> when (messagePage) {
                    "notices" -> loadNotices(true)
                    "feedback" -> loadFeedback(true)
                    else -> loadSubscriptions()
                }
                3 -> if (filePage == "apps") loadApps() else loadFiles()
                4 -> when (moreSection) {
                    "api" -> loadApiKeys(true)
                    "system", "email", "sms" -> loadSettings()
                    "info" -> loadSystemInfo()
                }
                else -> loadAll()
            }
        }
    }

    private suspend fun loadAll() {
        try {
            stats = repo.stats()
        } catch (e: Exception) {
            error = friendly(e)
        }
        loadUsers(true)
        loadFeedback(true)
        loadApps()
        runCatching { repo.walletInfo() }.onSuccess { selfWallet = it }
    }

    private suspend fun reloadStats() {
        stats = runCatching { repo.stats() }.getOrNull() ?: stats
    }

    fun searchUsers(query: String) {
        userQuery = query
        viewModelScope.launch { loadUsers(true) }
    }

    fun filterUsers(status: String) {
        userStatus = status
        viewModelScope.launch { loadUsers(true) }
    }

    fun filterUserRole(role: String) {
        userRoleFilter = role
        viewModelScope.launch { loadUsers(true) }
    }

    fun filterUserGroup(group: String) {
        userGroupFilter = group
        viewModelScope.launch { loadUsers(true) }
    }

    fun resetUserFilters() {
        userQuery = ""
        userRoleFilter = ""
        userGroupFilter = ""
        userStatus = ""
        viewModelScope.launch { loadUsers(true) }
    }

    fun loadMoreUsers() {
        if (usersLoading || users.size >= userTotal) return
        viewModelScope.launch { loadUsers(false) }
    }

    private suspend fun loadUsers(reset: Boolean) {
        if (usersLoading) return
        usersLoading = true
        try {
            val target = if (reset) 1 else userPage + 1
            val result = repo.users(
                target, 30, userQuery.trim(), userRoleFilter, userGroupFilter, userStatus
            )
            users = if (reset) result.list else users + result.list
            userTotal = result.total
            userPage = result.page
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            usersLoading = false
        }
    }

    fun createUser(username: String, nickname: String, password: String, role: String, group: String) {
        if (busy) return
        viewModelScope.launch {
            busy = true
            try {
                repo.createUser(CreateUserBody(username.trim(), password, nickname.trim(), role, group))
                notice = "用户已创建"
                loadUsers(true)
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                busy = false
            }
        }
    }

    fun editUser(
        target: AdminUser,
        nickname: String,
        realName: String,
        phone: String,
        email: String,
        signature: String,
        role: String,
        group: String
    ) {
        if (actionUid != 0) return
        viewModelScope.launch {
            actionUid = target.uid
            try {
                repo.updateUser(
                    target.uid,
                    UpdateUserBody(
                        nickname = nickname.trim(),
                        realName = realName.trim(),
                        phone = phone.trim(),
                        email = email.trim(),
                        signature = signature.trim(),
                        role = role,
                        userGroup = group
                    )
                )
                notice = "用户资料已保存"
                loadUsers(true)
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionUid = 0
            }
        }
    }

    fun resetUserPassword(
        target: AdminUser,
        password: String,
        tradePassword: String,
        onDone: (String?) -> Unit
    ) {
        if (actionUid != 0) return
        viewModelScope.launch {
            actionUid = target.uid
            try {
                repo.resetPassword(target.uid, password, tradePassword)
                notice = "密码已重置"
                onDone(null)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                actionUid = 0
            }
        }
    }

    fun openWallet(target: AdminUser) {
        walletTarget = target
        walletInfo = null
        walletError = null
        walletLoading = true
        viewModelScope.launch {
            try {
                walletInfo = repo.wallet(target.uid).wallet
            } catch (e: Exception) {
                walletError = friendly(e)
            } finally {
                walletLoading = false
            }
        }
    }

    fun closeWallet() {
        walletTarget = null
        walletInfo = null
        walletError = null
    }

    fun adjustWallet(amount: Long, remark: String, tradePassword: String, onDone: (String?) -> Unit) {
        val target = walletTarget ?: return
        if (walletBusy) return
        viewModelScope.launch {
            walletBusy = true
            walletError = null
            try {
                walletInfo = repo.adjustWallet(target.uid, amount, remark.trim(), tradePassword)
                notice = "M豆已调整"
                onDone(null)
            } catch (e: Exception) {
                val message = friendly(e)
                walletError = message
                onDone(message)
            } finally {
                walletBusy = false
            }
        }
    }

    fun deleteUser(target: AdminUser, tradePassword: String, onDone: (String?) -> Unit) {
        if (actionUid != 0) return
        viewModelScope.launch {
            actionUid = target.uid
            try {
                repo.deleteUser(target.uid, tradePassword)
                notice = "用户已删除"
                onDone(null)
                loadUsers(true)
                reloadStats()
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                actionUid = 0
            }
        }
    }

    fun saveTradePassword(newPassword: String, oldPassword: String, onDone: (String?) -> Unit) {
        if (tradePasswordBusy) return
        viewModelScope.launch {
            tradePasswordBusy = true
            tradePasswordError = null
            try {
                repo.setTradePassword(newPassword, oldPassword)
                selfWallet = runCatching { repo.walletInfo() }.getOrNull() ?: selfWallet
                notice = "交易密码已更新"
                onDone(null)
            } catch (e: Exception) {
                val message = friendly(e)
                tradePasswordError = message
                onDone(message)
            } finally {
                tradePasswordBusy = false
            }
        }
    }

    fun refreshSelfWallet() {
        viewModelScope.launch {
            runCatching { repo.walletInfo() }.onSuccess { selfWallet = it }
        }
    }

    fun clearTradePasswordError() {
        tradePasswordError = null
    }

    fun toggleUser(target: AdminUser) {
        if (actionUid != 0) return
        viewModelScope.launch {
            actionUid = target.uid
            try {
                val next = if (target.status == 1) 0 else 1
                repo.updateUser(target.uid, UpdateUserBody(status = next))
                notice = if (next == 0) "用户已禁用" else "用户已启用"
                loadUsers(true)
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionUid = 0
            }
        }
    }

    fun toggleRole(target: AdminUser) {
        if (actionUid != 0 || user?.role != "super_admin") return
        if (roleRank(user?.role ?: "") <= roleRank(target.role)) return
        viewModelScope.launch {
            actionUid = target.uid
            try {
                val next = if (target.role == "admin") "user" else "admin"
                repo.updateUser(target.uid, UpdateUserBody(role = next))
                notice = if (next == "admin") "已设为管理员" else "已取消管理员"
                loadUsers(true)
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionUid = 0
            }
        }
    }

    fun filterFeedback(status: String) {
        feedbackStatus = status
        viewModelScope.launch { loadFeedback(true) }
    }

    fun searchFeedback(query: String) {
        feedbackQuery = query
        viewModelScope.launch { loadFeedback(true) }
    }

    fun loadMoreFeedback() {
        if (feedbackLoading || feedback.size >= feedbackTotal) return
        viewModelScope.launch { loadFeedback(false) }
    }

    fun loadSubscriptions() {
        if (subscriptionsLoading) return
        viewModelScope.launch {
            subscriptionsLoading = true
            try {
                subscriptions = repo.subscriptions().list
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                subscriptionsLoading = false
            }
        }
    }

    fun selectSubscriptionFilter(filter: String) {
        subscriptionFilter = filter
    }

    fun createSubscription(
        name: String,
        avatar: String,
        avatarText: String,
        description: String,
        enabled: Boolean,
        onDone: (String?) -> Unit
    ) {
        if (subscriptionSaving) return
        viewModelScope.launch {
            subscriptionSaving = true
            try {
                repo.createSubscription(name.trim(), avatar.trim(), avatarText.trim(), description.trim(), enabled)
                notice = "订阅号已创建"
                onDone(null)
                loadSubscriptions()
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                subscriptionSaving = false
            }
        }
    }

    fun saveSubscription(
        item: SubscriptionAccount,
        name: String,
        avatar: String,
        avatarText: String,
        description: String,
        enabled: Boolean,
        menus: List<SubscriptionMenu>? = null,
        onDone: (String?) -> Unit
    ) {
        if (subscriptionSaving) return
        viewModelScope.launch {
            subscriptionSaving = true
            try {
                val updated = repo.updateSubscription(
                    item.id, name.trim(), avatar.trim(), avatarText.trim(), description.trim(), enabled, item.sort, menus
                )
                subscriptions = subscriptions.map { if (it.id == item.id) updated else it }
                notice = "订阅号已保存"
                onDone(null)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                subscriptionSaving = false
            }
        }
    }

    fun toggleSubscription(item: SubscriptionAccount) {
        viewModelScope.launch {
            try {
                val updated = repo.updateSubscription(
                    item.id, item.name, item.avatar, item.avatarText, item.description, !item.enabled, item.sort
                )
                subscriptions = subscriptions.map { if (it.id == item.id) updated else it }
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun deleteSubscription(item: SubscriptionAccount) {
        viewModelScope.launch {
            try {
                repo.deleteSubscription(item.id)
                subscriptions = subscriptions.filterNot { it.id == item.id }
                notice = "订阅号已删除"
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun fetchSubscription(id: Long, onDone: (SubscriptionAccount?, String?) -> Unit) {
        viewModelScope.launch {
            try {
                onDone(repo.subscription(id), null)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(null, message)
            }
        }
    }

    fun saveSubscriptionModules(
        id: Long,
        modules: List<SubscriptionModule>,
        onDone: (String?) -> Unit
    ) {
        if (subscriptionSaving) return
        viewModelScope.launch {
            subscriptionSaving = true
            try {
                val updated = repo.saveSubscriptionModules(id, modules)
                subscriptions = subscriptions.map {
                    if (it.id == id) it.copy(moduleCount = updated.moduleCount) else it
                }
                notice = "聊天窗口模块已保存"
                onDone(null)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                subscriptionSaving = false
            }
        }
    }

    fun pushSubscription(
        item: SubscriptionAccount,
        title: String,
        content: String,
        onDone: (String?) -> Unit
    ) {
        if (subscriptionPushing) return
        viewModelScope.launch {
            subscriptionPushing = true
            try {
                val result = repo.pushSubscription(item.id, title.trim(), content.trim())
                notice = "已推送给 ${result.sent} 位用户"
                onDone(null)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                subscriptionPushing = false
            }
        }
    }

    private fun resetSystemForAccount(accountId: Long) {
        if (systemAccountId == accountId) return
        systemAccountId = accountId
        systemMessages = null
        systemTasks = emptyList()
        systemTaskTotal = 0
        systemTaskPage = 0
        systemTaskStatus = ""
    }

    fun loadSystemMessages(accountId: Long) {
        resetSystemForAccount(accountId)
        if (systemMessagesLoading) return
        viewModelScope.launch {
            systemMessagesLoading = true
            try {
                systemMessages = repo.systemMessages(accountId)
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                systemMessagesLoading = false
            }
        }
    }

    fun loadSystemTasks(accountId: Long, reset: Boolean = false) {
        resetSystemForAccount(accountId)
        if (systemTasksLoading) return
        if (!reset && systemTasks.size >= systemTaskTotal) return
        val nextPage = if (reset) 1 else systemTaskPage + 1
        viewModelScope.launch {
            systemTasksLoading = true
            try {
                val page = repo.systemTasks(accountId, nextPage, 20, systemTaskStatus)
                systemTaskPage = page.page
                systemTaskTotal = page.total
                systemTasks = if (reset) page.list else systemTasks + page.list
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                systemTasksLoading = false
            }
        }
    }

    fun selectSystemTaskStatus(accountId: Long, status: String) {
        systemTaskStatus = status
        systemTaskPage = 0
        loadSystemTasks(accountId, true)
    }

    fun saveSystemEndpoint(
        accountId: Long,
        id: Long,
        name: String,
        slug: String,
        description: String,
        events: List<String>,
        enabled: Boolean,
        onDone: (String?) -> Unit
    ) {
        if (systemMessagesSaving) return
        viewModelScope.launch {
            systemMessagesSaving = true
            try {
                repo.saveSystemEndpoint(accountId, id, name.trim(), slug.trim(), description.trim(), events, enabled)
                notice = "推送接口已保存"
                onDone(null)
                loadSystemMessages(accountId)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                systemMessagesSaving = false
            }
        }
    }

    fun deleteSystemEndpoint(accountId: Long, id: Long) {
        viewModelScope.launch {
            try {
                repo.deleteSystemEndpoint(accountId, id)
                notice = "推送接口已删除"
                loadSystemMessages(accountId)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun toggleSystemEndpoint(accountId: Long, item: cn.zmvip.mm.admin.data.SystemPushEndpoint) {
        viewModelScope.launch {
            try {
                repo.saveSystemEndpoint(
                    accountId, item.id, item.name, item.slug, item.description, item.eventList, !item.isEnabled
                )
                loadSystemMessages(accountId)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun saveSystemRule(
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
        targetGroup: String,
        onDone: (String?) -> Unit
    ) {
        if (systemMessagesSaving) return
        viewModelScope.launch {
            systemMessagesSaving = true
            try {
                repo.saveSystemRule(
                    accountId, id, name.trim(), endpointId, eventKey.trim(), enabled, mode, delaySeconds,
                    scheduleCron.trim(), titleTemplate, contentTemplate, link.trim(), targetScope,
                    targetUids, targetGroup
                )
                notice = "推送规则已保存"
                onDone(null)
                loadSystemMessages(accountId)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                systemMessagesSaving = false
            }
        }
    }

    fun deleteSystemRule(accountId: Long, id: Long) {
        viewModelScope.launch {
            try {
                repo.deleteSystemRule(accountId, id)
                notice = "推送规则已删除"
                loadSystemMessages(accountId)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun toggleSystemRule(accountId: Long, item: cn.zmvip.mm.admin.data.SystemPushRule) {
        viewModelScope.launch {
            try {
                repo.saveSystemRule(
                    accountId, item.id, item.name, item.endpointId, item.eventKey, !item.isEnabled, item.mode,
                    item.delaySeconds, item.scheduleCron, item.titleTemplate, item.contentTemplate,
                    item.link, item.targetScope, item.uidList, item.targetGroup
                )
                loadSystemMessages(accountId)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun saveSystemWebhook(
        accountId: Long,
        id: Long,
        name: String,
        url: String,
        secret: String,
        events: List<String>,
        enabled: Boolean,
        onDone: (String?) -> Unit
    ) {
        if (systemMessagesSaving) return
        viewModelScope.launch {
            systemMessagesSaving = true
            try {
                repo.saveSystemWebhook(accountId, id, name.trim(), url.trim(), secret.trim(), events, enabled)
                notice = "转发配置已保存"
                onDone(null)
                loadSystemMessages(accountId)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                systemMessagesSaving = false
            }
        }
    }

    fun deleteSystemWebhook(accountId: Long, id: Long) {
        viewModelScope.launch {
            try {
                repo.deleteSystemWebhook(accountId, id)
                notice = "转发配置已删除"
                loadSystemMessages(accountId)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun toggleSystemWebhook(accountId: Long, item: cn.zmvip.mm.admin.data.SystemWebhookTarget) {
        viewModelScope.launch {
            try {
                repo.saveSystemWebhook(
                    accountId, item.id, item.name, item.url, item.secret, item.eventList, !item.isEnabled
                )
                loadSystemMessages(accountId)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun testSystemPush(
        accountId: Long,
        title: String,
        content: String,
        uids: List<Int>,
        scope: String,
        group: String,
        link: String,
        onDone: (Int?, String?) -> Unit
    ) {
        if (systemTestRunning) return
        viewModelScope.launch {
            systemTestRunning = true
            try {
                val result = repo.testSystemPush(accountId, title, content, uids, scope, group, link)
                notice = "测试推送已发送给 ${result.sent} 位用户"
                onDone(result.sent, null)
                loadSystemTasks(accountId, true)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(null, message)
            } finally {
                systemTestRunning = false
            }
        }
    }

    fun retrySystemTask(accountId: Long, id: Long) {
        viewModelScope.launch {
            try {
                repo.retrySystemTask(accountId, id)
                notice = "已重新发送"
                loadSystemTasks(accountId, true)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun loadMoreNotices() {
        if (noticesLoading || notices.size >= noticeTotal) return
        viewModelScope.launch { loadNotices(false) }
    }

    private suspend fun loadNotices(reset: Boolean) {
        if (noticesLoading) return
        noticesLoading = true
        try {
            val target = if (reset) 1 else noticePage + 1
            val result = repo.notices(target, 30)
            notices = if (reset) result.list else notices + result.list
            noticeTotal = result.total
            noticePage = result.page
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            noticesLoading = false
        }
    }

    fun loadNoticeSites() {
        viewModelScope.launch {
            runCatching { repo.sites() }.onSuccess { list ->
                noticeSites = list.filter { it.allowNotice && it.status == 1 }
            }
        }
    }

    fun createNotice(
        title: String,
        content: String,
        targetGroup: String,
        sendUsers: Boolean,
        siteIds: List<Long>,
        onDone: (String?) -> Unit
    ) {
        if (noticeSending) return
        viewModelScope.launch {
            noticeSending = true
            try {
                repo.createNotice(title.trim(), content.trim(), targetGroup, sendUsers, siteIds)
                notice = "通知已发送"
                onDone(null)
                loadNotices(true)
            } catch (e: Exception) {
                val message = friendly(e)
                error = message
                onDone(message)
            } finally {
                noticeSending = false
            }
        }
    }

    fun deleteNotice(item: Notice) {
        viewModelScope.launch {
            try {
                repo.deleteNotice(item.id)
                notice = "通知已删除"
                loadNotices(true)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun refreshSites() {
        viewModelScope.launch { loadSites() }
    }

    private suspend fun loadSites() {
        if (sitesLoading) return
        sitesLoading = true
        try {
            sites = repo.sites()
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            sitesLoading = false
        }
    }

    fun refreshMiniApps() {
        viewModelScope.launch { loadMiniApps() }
    }

    private suspend fun loadMiniApps() {
        if (miniAppsLoading) return
        miniAppsLoading = true
        try {
            miniApps = repo.miniApps()
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            miniAppsLoading = false
        }
    }

    fun toggleSite(site: SiteAuth, allowNotice: Boolean? = null, allowApp: Boolean? = null) {
        if (siteSavingId != 0L) return
        viewModelScope.launch {
            siteSavingId = site.id
            try {
                val updated = repo.updateSite(site.id, allowNotice, allowApp)
                sites = sites.map { if (it.id == updated.id) updated else it }
                notice = "网站授权已更新"
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                siteSavingId = 0L
            }
        }
    }

    private suspend fun loadFeedback(reset: Boolean) {
        if (feedbackLoading) return
        feedbackLoading = true
        try {
            val target = if (reset) 1 else feedbackPage + 1
            val result = repo.feedback(target, 30, feedbackStatus, feedbackQuery.trim())
            feedback = if (reset) result.list else feedback + result.list
            feedbackTotal = result.total
            feedbackPage = result.page
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            feedbackLoading = false
        }
    }

    fun updateFeedback(item: Feedback, status: String, reply: String) {
        if (actionFeedbackId != 0L) return
        viewModelScope.launch {
            actionFeedbackId = item.id
            try {
                repo.updateFeedback(item.id, UpdateFeedbackBody(status = status, reply = reply.trim()))
                notice = "反馈已保存"
                loadFeedback(true)
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionFeedbackId = 0L
            }
        }
    }

    fun setFeedbackStatus(item: Feedback, status: String) {
        updateFeedback(item, status, item.reply)
    }

    fun deleteFeedback(item: Feedback) {
        if (actionFeedbackId != 0L) return
        viewModelScope.launch {
            actionFeedbackId = item.id
            try {
                repo.deleteFeedback(item.id)
                notice = "反馈已删除"
                loadFeedback(true)
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionFeedbackId = 0L
            }
        }
    }

    fun selectFileScope(scope: String) {
        fileScope = scope
        fileKind = ""
        viewModelScope.launch { loadFiles() }
    }

    fun selectFileKind(kind: String) {
        fileKind = kind
        viewModelScope.launch { loadFiles() }
    }

    fun searchFiles(query: String) {
        fileQuery = query
        viewModelScope.launch { loadFiles() }
    }

    private suspend fun loadFiles() {
        if (filesLoading) return
        filesLoading = true
        try {
            val result = repo.files(fileScope, 1, 100, fileQuery.trim(), if (fileScope == "uploads") fileKind else "")
            files = result.list
            fileTotal = result.total
            fileTotalSize = result.totalSize
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            filesLoading = false
        }
    }

    fun uploadFile(scope: String, uri: Uri, fileName: String, mime: String) {
        if (fileUploading) return
        viewModelScope.launch {
            fileUploading = true
            fileUploadDone = 0
            fileUploadTotal = 0
            error = null
            var temp: File? = null
            try {
                val context = getApplication<Application>()
                temp = File(context.cacheDir, "admin-upload-${System.currentTimeMillis()}-${safeName(fileName)}")
                copyUriToFile(context, uri, temp)
                repo.uploadFile(scope, temp, fileName, mime) { done, total ->
                    viewModelScope.launch {
                        fileUploadDone = done
                        fileUploadTotal = total
                    }
                }
                notice = "文件已上传"
                fileQuery = ""
                loadFiles()
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                temp?.delete()
                fileUploading = false
            }
        }
    }

    fun deleteFile(item: FileEntry) {
        viewModelScope.launch {
            try {
                repo.deleteFile(fileScope, item.path)
                notice = "文件已删除"
                loadFiles()
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun downloadFile(item: FileEntry) {
        if (item.private) {
            viewModelScope.launch {
                try {
                    val dir = File(getApplication<Application>().filesDir, "downloads").apply { mkdirs() }
                    val dest = File(dir, safeName(item.name))
                    repo.downloadFile(fileScope, item.path, dest) { _, _ -> }
                    fileToOpen = SharedFile(item.name, dest.absolutePath, mimeFor(item.ext))
                    notice = "已下载，点击文件即可打开"
                } catch (e: Exception) {
                    error = friendly(e)
                }
            }
        }
    }

    fun consumeFileToOpen() {
        fileToOpen = null
    }

    fun filterApps(platform: String, status: String) {
        appPlatformFilter = platform
        appStatusFilter = status
        viewModelScope.launch { loadApps() }
    }

    fun searchApps(query: String) {
        appQuery = query
        viewModelScope.launch { loadApps() }
    }

    private suspend fun loadApps() {
        if (appsLoading) return
        appsLoading = true
        try {
            val result = repo.apps(
                1, 100, appPlatformFilter, appStatusFilter, appQuery.trim()
            )
            apps = result.list
            appTotal = result.total
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            appsLoading = false
        }
    }

    fun uploadApp(
        platform: String,
        version: String,
        build: Int,
        targetGroup: String,
        targetSite: Long,
        changelog: String,
        forceUpdate: Boolean,
        pushNow: Boolean,
        uri: Uri,
        fileName: String
    ) {
        if (appUploading) return
        viewModelScope.launch {
            appUploading = true
            appUploadDone = 0
            appUploadTotal = 0
            error = null
            var temp: File? = null
            try {
                val context = getApplication<Application>()
                temp = File(context.cacheDir, "admin-app-${System.currentTimeMillis()}-${safeName(fileName)}")
                copyUriToFile(context, uri, temp)
                val created = repo.uploadApp(
                    platform, version.trim(), build, targetGroup, targetSite, changelog.trim(), forceUpdate,
                    temp, fileName
                ) { done, total ->
                    viewModelScope.launch {
                        appUploadDone = done
                        appUploadTotal = total
                    }
                }
                if (pushNow) {
                    repo.pushApp(created.id, targetGroup, targetSite)
                    notice = "已上传并推送"
                } else {
                    notice = "已上传，当前为草稿"
                }
                loadApps()
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                temp?.delete()
                appUploading = false
            }
        }
    }

    fun updateApp(
        item: AppRelease,
        version: String,
        build: Int,
        targetGroup: String,
        targetSite: Long,
        status: String,
        changelog: String,
        forceUpdate: Boolean
    ) {
        if (actionAppId != 0L) return
        viewModelScope.launch {
            actionAppId = item.id
            try {
                repo.updateApp(
                    item.id, version.trim(), build, targetGroup, targetSite, status, changelog.trim(), forceUpdate
                )
                notice = "版本已保存"
                loadApps()
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionAppId = 0L
            }
        }
    }

    fun pushApp(item: AppRelease, group: String, targetSite: Long = item.targetSite) {
        if (actionAppId != 0L) return
        viewModelScope.launch {
            actionAppId = item.id
            try {
                repo.pushApp(item.id, group, targetSite)
                notice = "已推送"
                loadApps()
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionAppId = 0L
            }
        }
    }

    fun pushTest(item: AppRelease) {
        pushApp(item, "test")
    }

    fun offlineRelease(item: AppRelease) {
        if (actionAppId != 0L) return
        viewModelScope.launch {
            actionAppId = item.id
            try {
                repo.offlineApp(item.id)
                notice = "版本已下线"
                loadApps()
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionAppId = 0L
            }
        }
    }

    fun deleteApp(item: AppRelease) {
        if (actionAppId != 0L) return
        viewModelScope.launch {
            actionAppId = item.id
            try {
                repo.deleteApp(item.id)
                notice = "版本已删除"
                loadApps()
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionAppId = 0L
            }
        }
    }

    private suspend fun loadSystemInfo() {
        if (systemInfoLoading) return
        systemInfoLoading = true
        try {
            systemInfo = repo.systemInfo()
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            systemInfoLoading = false
        }
    }

    private suspend fun loadSettings() {
        if (settingsLoading) return
        settingsLoading = true
        try {
            settings = repo.settings()
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            settingsLoading = false
        }
    }

    fun saveSettings(values: Map<String, String>) {
        if (settingsSaving) return
        viewModelScope.launch {
            settingsSaving = true
            try {
                settings = repo.saveSettings(values)
                notice = "配置已保存"
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                settingsSaving = false
            }
        }
    }

    fun testEmail(to: String, onResult: (String?, String?) -> Unit) {
        viewModelScope.launch {
            try {
                repo.testEmail(to)
                onResult("测试邮件已发送", null)
            } catch (e: Exception) {
                onResult(null, friendly(e))
            }
        }
    }

    fun testSms(phone: String, onResult: (String?, String?) -> Unit) {
        viewModelScope.launch {
            try {
                repo.testSms(phone)
                onResult("测试短信已发送", null)
            } catch (e: Exception) {
                onResult(null, friendly(e))
            }
        }
    }

    fun checkUpdate() {
        if (updateChecking) return
        viewModelScope.launch {
            updateChecking = true
            updateError = null
            try {
                val result = repo.latestAdminApp(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
                latestRelease = result.release
                updateAvailable = result.updateAvailable
                updateChecked = true
                if (updateJob?.isActive != true) {
                    updateDownload = if (result.updateAvailable) {
                        updater.inspect(result.release) ?: UpdateDownloadState(
                            releaseId = result.release?.id ?: 0,
                            version = result.release?.version.orEmpty(),
                            build = result.release?.build ?: 0,
                            total = result.release?.fileSize ?: 0
                        )
                    } else {
                        UpdateDownloadState()
                    }
                }
            } catch (e: Exception) {
                updateError = friendly(e)
            } finally {
                updateChecking = false
            }
        }
    }

    fun startUpdateDownload(release: AppRelease) {
        if (updateDownload.releaseId == release.id && updateDownload.phase == UpdateDownloadPhase.DOWNLOADING) {
            return
        }
        val existing = updater.inspect(release)
        if (existing?.phase == UpdateDownloadPhase.READY) {
            updateDownload = existing
            return
        }
        val previous = updateJob
        val generation = ++downloadGeneration
        updateDownload = UpdateDownloadState(
            releaseId = release.id,
            version = release.version,
            build = release.build,
            downloaded = existing?.downloaded ?: 0,
            total = release.fileSize,
            phase = UpdateDownloadPhase.DOWNLOADING,
            filePath = existing?.filePath
        )
        updateJob = viewModelScope.launch {
            previous?.cancelAndJoin()
            if (downloadGeneration != generation) return@launch
            try {
                val file = updater.download(release) { done, total ->
                    withContext(Dispatchers.Main) {
                        if (downloadGeneration == generation && updateDownload.releaseId == release.id) {
                            updateDownload = updateDownload.copy(
                                downloaded = done,
                                total = if (total > 0) total else updateDownload.total,
                                phase = UpdateDownloadPhase.DOWNLOADING,
                                error = null
                            )
                        }
                    }
                }
                if (downloadGeneration == generation && updateDownload.releaseId == release.id) {
                    updateDownload = updateDownload.copy(
                        downloaded = file.length(),
                        total = if (release.fileSize > 0) release.fileSize else file.length(),
                        phase = UpdateDownloadPhase.READY,
                        error = null,
                        filePath = file.absolutePath
                    )
                }
            } catch (e: CancellationException) {
                if (downloadGeneration == generation && updateDownload.releaseId == release.id) {
                    updateDownload = (updater.inspect(release) ?: updateDownload)
                        .copy(phase = UpdateDownloadPhase.PAUSED, error = null)
                }
                throw e
            } catch (e: Exception) {
                if (downloadGeneration == generation && updateDownload.releaseId == release.id) {
                    updateDownload = (updater.inspect(release) ?: updateDownload)
                        .copy(phase = UpdateDownloadPhase.FAILED, error = friendly(e))
                }
            }
        }
    }

    fun pauseUpdateDownload() {
        if (updateJob?.isActive != true) return
        downloadGeneration += 1
        updater.cancel()
        updateJob?.cancel()
        latestRelease?.let { release ->
            if (updateDownload.releaseId == release.id) {
                updateDownload = (updater.inspect(release) ?: updateDownload)
                    .copy(phase = UpdateDownloadPhase.PAUSED, error = null)
            }
        }
    }

    private fun resetUpdateState() {
        updateJob?.cancel()
        updater.cancel()
        updateJob = null
        updateDownload = UpdateDownloadState()
        latestRelease = null
        updateAvailable = false
        updateChecked = false
        updateChecking = false
        updateError = null
    }

    private fun copyUriToFile(context: Application, uri: Uri, dest: File) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: throw ApiException(-1, "无法读取所选文件")
        if (dest.length() <= 0) throw ApiException(-1, "所选文件为空")
    }

    private fun safeName(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").takeIf { it.isNotBlank() } ?: "file"

    private fun mimeFor(ext: String): String = when (ext.lowercase()) {
        ".apk" -> "application/vnd.android.package-archive"
        ".zip" -> "application/zip"
        ".png" -> "image/png"
        ".jpg", ".jpeg" -> "image/jpeg"
        ".pdf" -> "application/pdf"
        ".txt" -> "text/plain"
        else -> "application/octet-stream"
    }

    private fun friendly(e: Throwable): String = when (e) {
        is ApiException -> e.message
        is java.net.UnknownHostException -> "网络连接失败，请检查网络"
        is java.net.SocketTimeoutException -> "连接超时，请稍后重试"
        else -> e.message ?: "操作失败"
    }

    override fun onCleared() {
        updater.cancel()
        super.onCleared()
    }
}
