package cn.zmvip.mm.admin

import android.app.Application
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
import cn.zmvip.mm.admin.data.ApiException
import cn.zmvip.mm.admin.data.AppRelease
import cn.zmvip.mm.admin.data.AuthResult
import cn.zmvip.mm.admin.data.Feedback
import cn.zmvip.mm.admin.data.UpdateDownloadPhase
import cn.zmvip.mm.admin.data.UpdateDownloadState
import cn.zmvip.mm.admin.data.UpdateDownloader
import cn.zmvip.mm.admin.data.UpdateFeedbackBody
import cn.zmvip.mm.admin.data.UpdateUserBody
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val session = AdminSession(app)
    private val repo = AdminRepository(session)
    private val updater = UpdateDownloader(app)

    var booting by mutableStateOf(true)
        private set
    var user by mutableStateOf<AdminUser?>(null)
        private set
    var tab by mutableStateOf(0)

    var account by mutableStateOf("")
    var password by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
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
    var userStatus by mutableStateOf("")
    var usersLoading by mutableStateOf(false)
        private set

    var feedback by mutableStateOf<List<Feedback>>(emptyList())
        private set
    var feedbackTotal by mutableStateOf(0)
        private set
    var feedbackPage by mutableStateOf(1)
        private set
    var feedbackStatus by mutableStateOf("pending")
    var feedbackLoading by mutableStateOf(false)
        private set

    var apps by mutableStateOf<List<AppRelease>>(emptyList())
        private set
    var appTotal by mutableStateOf(0)
        private set
    var appsLoading by mutableStateOf(false)
        private set

    var actionUid by mutableStateOf(0)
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
        user = null
        tab = 0
        stats = null
        users = emptyList()
        userTotal = 0
        userPage = 1
        feedback = emptyList()
        feedbackTotal = 0
        feedbackPage = 1
        apps = emptyList()
        appTotal = 0
        resetUpdateState()
    }

    fun clearMessages() {
        error = null
        notice = null
    }

    fun refresh() {
        viewModelScope.launch {
            error = null
            loadAll()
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

    fun loadMoreUsers() {
        if (usersLoading || users.size >= userTotal) return
        viewModelScope.launch { loadUsers(false) }
    }

    private suspend fun loadUsers(reset: Boolean) {
        if (usersLoading) return
        usersLoading = true
        try {
            val target = if (reset) 1 else userPage + 1
            val result = repo.users(target, 30, userQuery.trim(), userStatus)
            users = if (reset) result.list else users + result.list
            userTotal = result.total
            userPage = result.page
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            usersLoading = false
        }
    }

    fun filterFeedback(status: String) {
        feedbackStatus = status
        viewModelScope.launch { loadFeedback(true) }
    }

    fun loadMoreFeedback() {
        if (feedbackLoading || feedback.size >= feedbackTotal) return
        viewModelScope.launch { loadFeedback(false) }
    }

    private suspend fun loadFeedback(reset: Boolean) {
        if (feedbackLoading) return
        feedbackLoading = true
        try {
            val target = if (reset) 1 else feedbackPage + 1
            val result = repo.feedback(target, 30, feedbackStatus)
            feedback = if (reset) result.list else feedback + result.list
            feedbackTotal = result.total
            feedbackPage = result.page
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            feedbackLoading = false
        }
    }

    private suspend fun loadApps() {
        if (appsLoading) return
        appsLoading = true
        try {
            val result = repo.apps(1, 100)
            apps = result.list
            appTotal = result.total
        } catch (e: Exception) {
            error = friendly(e)
        } finally {
            appsLoading = false
        }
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
        if (actionUid != 0 || user?.role != "super_admin" || target.uid == 1000) return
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

    fun setFeedbackStatus(item: Feedback, status: String) {
        if (actionFeedbackId != 0L) return
        viewModelScope.launch {
            actionFeedbackId = item.id
            try {
                repo.updateFeedback(item.id, UpdateFeedbackBody(status = status))
                notice = if (status == "done") "反馈已标记完成" else "反馈已更新"
                loadFeedback(true)
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionFeedbackId = 0L
            }
        }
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

    fun pushTest(item: AppRelease) {
        if (actionAppId != 0L) return
        viewModelScope.launch {
            actionAppId = item.id
            try {
                repo.pushApp(item.id, "test")
                notice = "已推送到 test 分组"
                loadApps()
                reloadStats()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                actionAppId = 0L
            }
        }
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
