package cn.zmvip.mm

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.zmvip.mm.call.CallManager
import cn.zmvip.mm.call.CallSignal
import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.AppRelease
import cn.zmvip.mm.data.ApiException
import cn.zmvip.mm.data.BoundAccount
import cn.zmvip.mm.data.ContactUser
import cn.zmvip.mm.data.Conversation
import cn.zmvip.mm.data.FriendRequest
import cn.zmvip.mm.data.LocalCache
import cn.zmvip.mm.data.Message
import cn.zmvip.mm.data.MiniApp
import cn.zmvip.mm.data.MmRepository
import cn.zmvip.mm.data.SavedAccount
import cn.zmvip.mm.data.SessionStore
import cn.zmvip.mm.data.SubscriptionAccount
import cn.zmvip.mm.data.UpdateDownloadPhase
import cn.zmvip.mm.data.UpdateDownloadState
import cn.zmvip.mm.data.UpdateDownloader
import cn.zmvip.mm.data.User
import cn.zmvip.mm.data.UserContacts
import cn.zmvip.mm.data.Wallet
import cn.zmvip.mm.data.WalletTransaction
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder

data class ChatRecordItem(
    val conversationId: Long,
    val title: String,
    val count: Int,
    val bytes: Long
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SessionStore(app)
    private val repo = MmRepository(store)
    private val updater = UpdateDownloader(app)
    private val cache = LocalCache(app)
    val callManager = CallManager(
        app.applicationContext,
        store,
        ::emitCallSignal,
        { user?.uid ?: 0 },
        { user?.displayName ?: "MM 用户" },
        { user?.avatar },
        { wsConnected },
        { uid -> store.saveLocalCallKey(uid, repo.localCallKey(uid)) }
    )

    var booting by mutableStateOf(true)
        private set
    var syncing by mutableStateOf(false)
        private set
    var user by mutableStateOf<User?>(null)
        private set
    var authBusy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var conversations by mutableStateOf<List<Conversation>>(emptyList())
        private set
    var friends by mutableStateOf<List<ContactUser>>(emptyList())
        private set
    var subscriptions by mutableStateOf<List<SubscriptionAccount>>(emptyList())
        private set
    var subscriptionsExpanded by mutableStateOf(false)
        private set
    var mainTab by mutableStateOf(0)
        private set
    var requests by mutableStateOf<List<FriendRequest>>(emptyList())
        private set
    var active by mutableStateOf<Conversation?>(null)
        private set
    var infoOpen by mutableStateOf(false)
        private set
    var infoFromContacts by mutableStateOf(false)
        private set
    var messages by mutableStateOf<List<Message>>(emptyList())
        private set
    var chatLoading by mutableStateOf(false)
        private set
    var sending by mutableStateOf(false)
        private set
    var typingUsers by mutableStateOf<Set<Int>>(emptySet())
        private set
    var searchResults by mutableStateOf<List<ContactUser>>(emptyList())
        private set
    var searchBusy by mutableStateOf(false)
        private set
    var friendAddBusyUid by mutableStateOf<Int?>(null)
        private set
    var friendAddResults by mutableStateOf<Map<Int, String>>(emptyMap())
        private set
    var friendAddError by mutableStateOf<String?>(null)
        private set
    var wsConnected by mutableStateOf(false)
        private set
    var localPeerLinked by mutableStateOf(false)
        private set
    var avatarBusy by mutableStateOf(false)
        private set
    var contacts by mutableStateOf<UserContacts?>(null)
        private set
    var contactsBusy by mutableStateOf(false)
        private set
    var passwordBusy by mutableStateOf(false)
        private set
    var accounts by mutableStateOf<List<SavedAccount>>(emptyList())
        private set
    var accountBindings by mutableStateOf<List<BoundAccount>>(emptyList())
        private set
    var bindBusy by mutableStateOf(false)
        private set
    var bindError by mutableStateOf<String?>(null)
        private set
    var miniApps by mutableStateOf<List<MiniApp>>(emptyList())
        private set
    var miniAppsLoading by mutableStateOf(false)
        private set
    var miniAppsError by mutableStateOf<String?>(null)
        private set
    var showLoginScreen by mutableStateOf(false)
        private set
    var addingAccount by mutableStateOf(false)
        private set
    var switchingAccount by mutableStateOf(false)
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
    var feedbackBusy by mutableStateOf(false)
        private set
    var feedbackDone by mutableStateOf(false)
        private set
    var feedbackError by mutableStateOf<String?>(null)
        private set
    var updateDownload by mutableStateOf(UpdateDownloadState())
        private set
    var cacheSizeBytes by mutableStateOf(0L)
        private set
    var chatSyncBusy by mutableStateOf(false)
        private set
    var chatRecords by mutableStateOf<List<ChatRecordItem>>(emptyList())
        private set
    var chatRecordsScanning by mutableStateOf(false)
        private set
    var wallet by mutableStateOf<Wallet?>(null)
        private set
    var walletTransactions by mutableStateOf<List<WalletTransaction>>(emptyList())
        private set
    var walletTotal by mutableStateOf(0)
        private set
    var walletPage by mutableStateOf(1)
        private set
    var walletLoading by mutableStateOf(false)
        private set
    var walletMoreLoading by mutableStateOf(false)
        private set
    var walletBusy by mutableStateOf(false)
        private set
    var walletError by mutableStateOf<String?>(null)
        private set

    private var updateJob: Job? = null
    private var downloadGeneration = 0
    private var conversationsCacheJob: Job? = null
    private var messagesCacheJob: Job? = null
    private var conversationPollJob: Job? = null
    private var localPresenceJob: Job? = null
    private var localPresenceUid = 0
    private var appInForeground = false
    private var lastDeviceState: String? = null
    private var pendingConversationId = 0L
    private var ws: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var manualClose = false
    private var backgroundWsSuspended = false
    private var lastTypingAt = 0L
    private var hasCachedHome = false
    private val typingJobs = mutableMapOf<Int, Job>()
    private val connectivityManager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            viewModelScope.launch { onNetworkAvailable() }
        }
    }

    init {
        MessageNotifier.ensureChannel(app)
        viewModelScope.launch {
            snapshotFlow { callManager.incoming.value }.collect { inc ->
                if (inc != null && !appInForeground) {
                    MessageNotifier.notifyIncomingCall(getApplication(), inc)
                } else {
                    MessageNotifier.cancelIncomingCall(getApplication())
                }
            }
        }
        viewModelScope.launch {
            snapshotFlow {
                callManager.session.value != null || callManager.incoming.value != null
            }.collect { inCall ->
                if (!appInForeground && user != null) {
                    if (inCall) {
                        KeepAliveService.start(getApplication())
                    } else {
                        KeepAliveService.stop(getApplication())
                        suspendWsForBackground()
                    }
                }
            }
        }
        runCatching { connectivityManager?.registerDefaultNetworkCallback(networkCallback) }
        refreshAccounts()
        val savedToken = store.token
        val savedUser = store.user()
        if (!savedToken.isNullOrBlank() && savedUser != null) {
            ApiClient.token = savedToken
            user = savedUser
            viewModelScope.launch {
                try {
                    hasCachedHome = withTimeoutOrNull(CACHE_READ_TIMEOUT_MS) {
                        applyCachedHome(savedUser.uid)
                    } ?: false
                } finally {
                    booting = false
                }
                startOnline()
            }
        } else {
            booting = false
        }
    }

    private fun startOnline() {
        connectWs()
        callManager.startLocal()
        startConversationPolling()
        refreshConversations()
        refreshFriends()
        refreshSubscriptions()
        refreshRequests()
        refreshAccountBindings()
        refreshMiniApps()
        viewModelScope.launch { verifySession() }
    }

    fun onAppForeground() {
        appInForeground = true
        backgroundWsSuspended = false
        MessageNotifier.cancelIncomingCall(getApplication())
        if (user == null) return
        KeepAliveService.stop(getApplication())
        callManager.startLocal()
        active?.takeIf { !it.isGroup && !it.isSubscription }?.let { conversation ->
            directPeerUid(conversation)?.let { startLocalPresence(it) }
        }
        val socket = ws
        if (socket == null) {
            reconnectJob?.cancel()
            connectWs()
        } else if (!socket.send("""{"type":"ping"}""")) {
            socketDown(socket)
        }
        refreshConversations()
        refreshFriends()
        refreshSubscriptions()
        refreshRequests()
        startConversationPolling()
        val deviceState = MessageNotifier.deviceState(getApplication())
        if (deviceState != lastDeviceState) {
            lastDeviceState = deviceState
            reportDeviceDiag(deviceState)
        }
        active?.let { conversation ->
            messages.lastOrNull()?.let { last ->
                viewModelScope.launch { repo.markRead(conversation.id, last.id) }
            }
        }
    }

    private fun reportDeviceDiag(state: String) {
        viewModelScope.launch {
            delay(1_500)
            if (ApiClient.token.isNullOrBlank()) return@launch
            runCatching {
                ApiClient.post<Unit>(
                    "/push/huawei/diag",
                    mapOf("message" to state)
                )
            }
        }
    }

    fun onAppBackground() {
        appInForeground = false
        subscriptionsExpanded = false
        conversationPollJob?.cancel()
        conversationPollJob = null
        stopLocalPresence()
        callManager.incoming.value?.let { MessageNotifier.notifyIncomingCall(getApplication(), it) }
        if (hasActiveCall()) {
            KeepAliveService.start(getApplication())
        } else {
            KeepAliveService.stop(getApplication())
            suspendWsForBackground()
        }
        syncBadge()
    }

    private fun directPeerUid(conversation: Conversation): Int? =
        conversation.peer?.uid
            ?: conversation.members?.firstOrNull { it.uid != user?.uid }?.uid

    private fun startLocalPresence(peerUid: Int) {
        if (peerUid <= 0) return
        if (localPresenceUid == peerUid && localPresenceJob?.isActive == true) return
        localPresenceJob?.cancel()
        localPresenceUid = peerUid
        localPeerLinked = callManager.isLocalLinked(peerUid)
        localPresenceJob = viewModelScope.launch {
            while (isActive && user != null) {
                if (appInForeground) {
                    val linked = callManager.probeLocal(peerUid, 700)
                    if (localPresenceUid != peerUid) return@launch
                    localPeerLinked = linked
                }
                delay(12_000)
            }
        }
    }

    private fun stopLocalPresence() {
        localPresenceJob?.cancel()
        localPresenceJob = null
        localPresenceUid = 0
        localPeerLinked = false
    }

    fun toggleSubscriptions() {
        subscriptionsExpanded = !subscriptionsExpanded
    }

    fun selectMainTab(index: Int) {
        mainTab = index
    }

    private suspend fun verifySession() {
        syncing = true
        try {
            val me = withTimeoutOrNull(SESSION_CHECK_TIMEOUT_MS) { repo.me() } ?: run {
                error = if (hasCachedHome) "网络较弱，已显示本地缓存" else "网络连接超时，请检查网络"
                return
            }
            user = me.user
            store.saveUser(me.user)
            refreshAccounts()
            error = null
        } catch (e: Exception) {
            if (e is ApiException && e.code == 401) {
                clearLocalSession()
            } else {
                error = if (hasCachedHome) "网络较弱，已显示本地缓存" else friendly(e)
            }
        } finally {
            syncing = false
        }
    }

    fun login(account: String, password: String) {
        if (authBusy) return
        authBusy = true
        error = null
        viewModelScope.launch {
            try {
                val result = repo.login(account.trim(), password)
                user = result.user
                booting = false
                showLoginScreen = false
                addingAccount = false
                disconnectWs()
                resetChatData()
                resetUpdateState()
                applyCachedHome(result.user.uid)
                refreshAccounts()
                refreshConversations()
                refreshFriends()
                refreshRequests()
                refreshAccountBindings()
                refreshMiniApps()
                connectWs()
                startConversationPolling()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                authBusy = false
            }
        }
    }

    fun register(username: String, password: String, nickname: String) {
        if (authBusy) return
        authBusy = true
        error = null
        viewModelScope.launch {
            try {
                val result = repo.register(username.trim(), password, nickname.trim())
                user = result.user
                booting = false
                showLoginScreen = false
                addingAccount = false
                disconnectWs()
                resetChatData()
                resetUpdateState()
                applyCachedHome(result.user.uid)
                refreshAccounts()
                refreshConversations()
                refreshFriends()
                refreshRequests()
                refreshAccountBindings()
                refreshMiniApps()
                connectWs()
                startConversationPolling()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                authBusy = false
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repo.logout()
            disconnectWs()
            KeepAliveService.stop(getApplication())
            conversationPollJob?.cancel()
            pendingConversationId = 0L
            MessageNotifier.clearAll(getApplication())
            AppBadge.update(getApplication(), 0)
            store.logoutActive()
            user = null
            showLoginScreen = false
            addingAccount = false
            accountBindings = emptyList()
            miniApps = emptyList()
            resetChatData()
            resetUpdateState()
            refreshAccounts()
            error = null
            booting = false
        }
    }

    fun beginAddAccount() {
        if (user == null) return
        error = null
        addingAccount = true
        showLoginScreen = true
    }

    fun cancelAddAccount() {
        addingAccount = false
        showLoginScreen = false
        error = null
    }

    fun switchAccount(uid: Int) {
        if (switchingAccount || uid == user?.uid) return
        val target = store.account(uid) ?: return
        if (target.token.isBlank()) {
            error = "该账号需要重新登录"
            return
        }
        val previousToken = store.token
        val previousUser = user
        viewModelScope.launch {
            switchingAccount = true
            error = null
            ApiClient.token = target.token
            try {
                val me = repo.me()
                disconnectWs()
                store.activate(uid)
                ApiClient.token = store.token
                user = me.user
                store.saveUser(me.user)
                resetChatData()
                resetUpdateState()
                MessageNotifier.clearAll(getApplication())
                AppBadge.update(getApplication(), 0)
                applyCachedHome(me.user.uid)
                refreshAccounts()
                refreshConversations()
                refreshFriends()
                refreshRequests()
                refreshAccountBindings()
                refreshMiniApps()
                connectWs()
                startConversationPolling()
            } catch (e: Exception) {
                ApiClient.token = previousToken
                if (previousUser != null) user = previousUser
                store.markInvalid(uid)
                refreshAccounts()
                error = friendly(e)
            } finally {
                switchingAccount = false
            }
        }
    }

    fun removeSavedAccount(uid: Int) {
        if (uid == user?.uid) {
            logout()
            return
        }
        store.removeAccount(uid)
        refreshAccounts()
    }

    fun canSwitchTo(uid: Int): Boolean = store.account(uid)?.token?.isNotBlank() == true

    fun clearBindError() {
        bindError = null
    }

    fun refreshAccountBindings() {
        if (user == null) return
        viewModelScope.launch {
            try {
                accountBindings = repo.accountBindings().list
            } catch (_: Exception) {
            }
        }
    }

    fun refreshMiniApps(force: Boolean = false) {
        if (user == null) return
        if (miniAppsLoading && !force) return
        viewModelScope.launch {
            miniAppsLoading = true
            miniAppsError = null
            try {
                miniApps = repo.miniApps().list
            } catch (e: Exception) {
                miniAppsError = friendly(e)
            } finally {
                miniAppsLoading = false
            }
        }
    }

    fun bindAccount(account: String, password: String, onResult: (Boolean) -> Unit = {}) {
        if (bindBusy) return
        if (user == null) {
            onResult(false)
            return
        }
        val trimmed = account.trim()
        if (trimmed.isBlank() || password.isBlank()) {
            bindError = "请输入账号和密码"
            onResult(false)
            return
        }
        viewModelScope.launch {
            bindBusy = true
            bindError = null
            try {
                repo.bindAccount(trimmed, password)
                val auth = repo.loginCredentials(trimmed, password)
                if (auth.token.isBlank() || auth.user.uid <= 0) {
                    throw ApiException(-1, "绑定成功，但获取登录态失败，请稍后重试")
                }
                store.saveAccountOnly(auth)
                refreshAccounts()
                accountBindings = repo.accountBindings().list
                onResult(true)
            } catch (e: Exception) {
                bindError = friendly(e)
                onResult(false)
            } finally {
                bindBusy = false
            }
        }
    }

    fun unbindAccount(uid: Int) {
        if (bindBusy) return
        viewModelScope.launch {
            bindBusy = true
            bindError = null
            try {
                repo.removeAccountBinding(uid)
                accountBindings = repo.accountBindings().list
            } catch (e: Exception) {
                bindError = friendly(e)
            } finally {
                bindBusy = false
            }
        }
    }

    fun checkUpdate() {
        val current = user ?: return
        if (updateChecking) return
        viewModelScope.launch {
            updateChecking = true
            updateError = null
            try {
                val result = repo.latestApp(
                    current.userGroup.ifBlank { "formal" },
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE
                )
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

    fun submitFeedback(type: String, content: String, contact: String) {
        if (feedbackBusy) return
        viewModelScope.launch {
            feedbackBusy = true
            feedbackError = null
            feedbackDone = false
            try {
                repo.submitFeedback(type, content.trim(), contact.trim())
                feedbackDone = true
            } catch (e: Exception) {
                feedbackError = friendly(e)
            } finally {
                feedbackBusy = false
            }
        }
    }

    fun resetFeedbackState() {
        feedbackDone = false
        feedbackError = null
    }

    private fun resetChatData() {
        stopLocalPresence()
        conversations = emptyList()
        friends = emptyList()
        subscriptions = emptyList()
        requests = emptyList()
        active = null
        messages = emptyList()
        typingUsers = emptySet()
        searchResults = emptyList()
        searchBusy = false
        resetFriendAddState()
        conversationsCacheJob?.cancel()
        messagesCacheJob?.cancel()
        cacheSizeBytes = 0
        wsConnected = false
        wallet = null
        walletTransactions = emptyList()
        walletTotal = 0
        walletPage = 1
        walletLoading = false
        walletMoreLoading = false
        walletError = null
    }

    private fun refreshAccounts() {
        accounts = store.accounts()
    }

    private fun resetUpdateState() {
        downloadGeneration += 1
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

    private fun clearLocalSession() {
        disconnectWs()
        KeepAliveService.stop(getApplication())
        conversationPollJob?.cancel()
        pendingConversationId = 0L
        MessageNotifier.clearAll(getApplication())
        AppBadge.update(getApplication(), 0)
        store.logoutActive()
        user = null
        showLoginScreen = false
        addingAccount = false
        accountBindings = emptyList()
        miniApps = emptyList()
        resetChatData()
        resetUpdateState()
        refreshAccounts()
        error = null
        booting = false
    }

    fun clearError() {
        error = null
    }

    private fun isNetworkProblemText(message: String): Boolean {
        val text = message.trim()
        if (text.isEmpty()) return false
        return listOf(
            "网络", "断网", "无网", "离线", "连接超时", "连接失败",
            "无法连接", "暂不可用", "信号弱", "较弱"
        ).any { text.contains(it) }
    }

    private fun clearNetworkErrors() {
        error?.takeIf(::isNetworkProblemText)?.let { error = null }
        walletError?.takeIf(::isNetworkProblemText)?.let { walletError = null }
    }

    private fun onNetworkAvailable() {
        if (user == null) return
        clearNetworkErrors()
        if (!wsConnected && !backgroundWsSuspended) {
            reconnectJob?.cancel()
            reconnectJob = null
            connectWs()
        }
        refreshConversations()
        refreshFriends()
        refreshSubscriptions()
        refreshRequests()
    }

    fun refreshConversations() {
        viewModelScope.launch {
            runCatching { repo.conversations() }
                .onSuccess {
                    clearNetworkErrors()
                    val previous = conversations.associateBy { conv -> conv.id }
                    val updated = it.sortedByDescending { c -> c.updatedAt ?: "" }
                    conversations = updated
                    cacheConversations()
                    syncBadge()
                    MessageNotifier.cancelForRead(getApplication(), conversations)
                    if (!wsConnected) {
                        updated.forEach { conv ->
                            val old = previous[conv.id] ?: return@forEach
                            val last = conv.lastMessage ?: return@forEach
                            val newer = last.id > (old.lastMessage?.id ?: 0L)
                            val viewing = active?.id == conv.id && appInForeground
                            if (newer && conv.unreadCount > old.unreadCount &&
                                last.senderUid != user?.uid && !viewing
                            ) {
                                MessageNotifier.notifyMessage(
                                    getApplication(),
                                    conv,
                                    last,
                                    updated.sumOf { it.unreadCount }
                                )
                            }
                        }
                    }
                    openPendingConversation()
                }
                .onFailure { if (it is ApiException && it.code == 401) clearLocalSession() }
        }
    }

    private fun syncBadge() {
        val total = conversations.sumOf { it.unreadCount }
        if (total <= 0) MessageNotifier.clearAll(getApplication())
        AppBadge.update(getApplication(), total)
    }

    private fun startConversationPolling() {
        if (!appInForeground) return
        if (conversationPollJob?.isActive == true) return
        conversationPollJob = viewModelScope.launch {
            while (isActive && user != null) {
                delay(if (wsConnected) 20_000L else 6_000L)
                if (user == null) break
                refreshConversations()
                if (!wsConnected) {
                    if (ws == null) {
                        reconnectJob?.cancel()
                        connectWs()
                    } else {
                        ws?.let { socket ->
                            if (!socket.send("""{"type":"ping"}""")) socketDown(socket)
                        }
                    }
                }
            }
        }
    }

    fun refreshFriends() {
        viewModelScope.launch {
            runCatching { repo.friends() }.onSuccess {
                clearNetworkErrors()
                friends = it
                cacheFriends()
                runCatching { repo.localCallKeys() }.onSuccess { keys ->
                    store.saveLocalCallKeys(keys)
                }
            }
        }
    }

    fun refreshSubscriptions() {
        viewModelScope.launch {
            runCatching { repo.subscriptions() }.onSuccess {
                clearNetworkErrors()
                subscriptions = it
            }
        }
    }

    fun refreshRequests() {
        viewModelScope.launch {
            runCatching { repo.friendRequests() }.onSuccess {
                clearNetworkErrors()
                requests = it.incoming
                cacheRequests()
            }
        }
    }

    private suspend fun applyCachedHome(uid: Int): Boolean {
        val cachedConversations = cache.loadConversations(uid)
        val cachedFriends = cache.loadFriends(uid)
        val cachedRequests = cache.loadRequests(uid)
        if (conversations.isEmpty() && cachedConversations.isNotEmpty()) {
            conversations = cachedConversations.sortedByDescending { it.updatedAt ?: "" }
        }
        if (friends.isEmpty() && cachedFriends.isNotEmpty()) friends = cachedFriends
        if (requests.isEmpty() && cachedRequests.isNotEmpty()) requests = cachedRequests
        return cachedConversations.isNotEmpty() || cachedFriends.isNotEmpty() || cachedRequests.isNotEmpty()
    }

    private fun cacheConversations() {
        val uid = user?.uid ?: return
        val snapshot = conversations
        conversationsCacheJob?.cancel()
        conversationsCacheJob = viewModelScope.launch {
            delay(300)
            cache.saveConversations(uid, snapshot)
        }
    }

    private fun cacheFriends() {
        val uid = user?.uid ?: return
        val snapshot = friends
        viewModelScope.launch { cache.saveFriends(uid, snapshot) }
    }

    private fun cacheRequests() {
        val uid = user?.uid ?: return
        val snapshot = requests
        viewModelScope.launch { cache.saveRequests(uid, snapshot) }
    }

    private fun cacheMessages(conversationId: Long, list: List<Message>) {
        val uid = user?.uid ?: return
        messagesCacheJob?.cancel()
        messagesCacheJob = viewModelScope.launch {
            delay(250)
            cache.saveMessages(uid, conversationId, list)
        }
    }

    fun refreshCacheSize() {
        val uid = user?.uid ?: return
        viewModelScope.launch { cacheSizeBytes = cache.sizeBytes(uid) }
    }

    fun clearLocalCache() {
        val uid = user?.uid ?: return
        conversationsCacheJob?.cancel()
        viewModelScope.launch {
            cache.clearNonMessages(uid)
            cacheSizeBytes = cache.sizeBytes(uid)
        }
    }

    fun scanChatRecords() {
        val uid = user?.uid ?: return
        chatRecordsScanning = true
        viewModelScope.launch {
            val stats = cache.messageStats(uid)
            chatRecords = stats.map { stat ->
                ChatRecordItem(
                    conversationId = stat.conversationId,
                    title = conversations.firstOrNull { it.id == stat.conversationId }?.title
                        ?: "会话 #${stat.conversationId}",
                    count = stat.count,
                    bytes = stat.bytes
                )
            }
            chatRecordsScanning = false
        }
    }

    fun deleteChatRecords(conversationIds: List<Long>, onDone: (() -> Unit)? = null) {
        val uid = user?.uid ?: return
        if (conversationIds.isEmpty()) return
        messagesCacheJob?.cancel()
        viewModelScope.launch {
            store.markChatAutoSyncDone(uid)
            cache.deleteMessages(uid, conversationIds)
            if (conversationIds.contains(active?.id)) {
                messages = emptyList()
            }
            cacheSizeBytes = cache.sizeBytes(uid)
            val stats = cache.messageStats(uid)
            chatRecords = stats.map { stat ->
                ChatRecordItem(
                    conversationId = stat.conversationId,
                    title = conversations.firstOrNull { it.id == stat.conversationId }?.title
                        ?: "会话 #${stat.conversationId}",
                    count = stat.count,
                    bytes = stat.bytes
                )
            }
            onDone?.invoke()
        }
    }

    fun syncChatHistory(password: String, onResult: (String) -> Unit) {
        val uid = user?.uid ?: return
        if (chatSyncBusy) return
        chatSyncBusy = true
        viewModelScope.launch {
            var err: String? = null
            var total = 0
            try {
                repo.verifyTradePassword(password)
                conversations.forEach { conv ->
                    val loaded = runCatching { repo.recentMessages(conv.id, 3) }.getOrNull() ?: return@forEach
                    val existing = cache.loadMessages(uid, conv.id)
                    val merged = (existing + loaded).associateBy { it.id }.values.sortedBy { it.id }
                    val trimmed = if (merged.size > 500) merged.takeLast(500) else merged
                    cache.saveMessages(uid, conv.id, trimmed)
                    total += loaded.size
                    if (active?.id == conv.id) messages = trimmed
                }
                cacheSizeBytes = cache.sizeBytes(uid)
            } catch (e: Exception) {
                err = friendly(e)
            } finally {
                chatSyncBusy = false
            }
            onResult(err ?: "已同步最近 3 天聊天记录，共 $total 条")
        }
    }

    fun openConversation(conversation: Conversation) {
        MessageNotifier.cancel(getApplication(), conversation.id)
        active = conversation
        if (!conversation.isGroup && !conversation.isSubscription) {
            directPeerUid(conversation)?.let { startLocalPresence(it) } ?: stopLocalPresence()
        } else {
            stopLocalPresence()
        }
        messages = emptyList()
        typingUsers = emptySet()
        chatLoading = true
        val uid = user?.uid
        viewModelScope.launch {
            var cached = emptyList<Message>()
            if (uid != null) {
                cached = cache.loadMessages(uid, conversation.id)
                if (active?.id == conversation.id && cached.isNotEmpty()) {
                    messages = cached
                    chatLoading = false
                }
            }
            try {
                val shouldAutoSync = uid != null && cached.isEmpty() && !store.chatAutoSyncDone(uid)
                if (shouldAutoSync && uid != null) {
                    store.markChatAutoSyncDone(uid)
                    val loaded = repo.recentMessages(conversation.id, 3)
                    cacheMessages(conversation.id, loaded)
                    if (active?.id == conversation.id) {
                        messages = loaded
                        clearNetworkErrors()
                    }
                }
                if (active?.id == conversation.id) {
                    val current = messages
                    val detail = runCatching { repo.conversation(conversation.id) }.getOrNull()
                    if (detail != null && active?.id == conversation.id) active = detail
                    conversations = conversations.map {
                        if (it.id == conversation.id) it.copy(unreadCount = 0) else it
                    }
                    cacheConversations()
                    syncBadge()
                    current.lastOrNull()?.let { repo.markRead(conversation.id, it.id) }
                }
            } catch (e: Exception) {
                if (active?.id == conversation.id) {
                    error = if (messages.isEmpty()) friendly(e) else "网络暂不可用，正在显示本地缓存"
                }
            } finally {
                if (active?.id == conversation.id) chatLoading = false
            }
        }
    }

    fun closeConversation() {
        active = null
        stopLocalPresence()
        messages = emptyList()
        typingUsers = emptySet()
        infoOpen = false
        infoFromContacts = false
    }

    fun openChatInfo() {
        if (active == null) return
        infoFromContacts = false
        infoOpen = true
    }

    fun startCall(video: Boolean) {
        val conversation = active ?: return
        if (conversation.isGroup || conversation.isSubscription) {
            error = "仅支持与好友一对一通话"
            return
        }
        val me = user ?: return
        if (callManager.session.value != null || callManager.incoming.value != null) {
            error = "当前正在通话中"
            return
        }
        val peer = conversation.peer
            ?: conversation.members?.firstOrNull { it.uid != me.uid }
            ?: return
        error = null
        callManager.startOutgoing(
            peerUid = peer.uid,
            conversationId = conversation.id,
            peerName = peer.displayName,
            peerAvatar = peer.avatar,
            selfName = me.displayName,
            selfAvatar = me.avatar,
            video = video
        )
    }

    fun acceptIncomingCall() {
        val call = callManager.incoming.value ?: return
        if (active?.id != call.conversationId) {
            openConversationById(call.conversationId)
        }
        callManager.acceptIncoming()
    }

    fun rejectIncomingCall() {
        callManager.rejectIncoming()
    }

    fun endCall() {
        callManager.hangup()
    }

    fun toggleCallMute(): Boolean = callManager.toggleMute()

    fun toggleCallSpeaker(): Boolean = callManager.toggleSpeaker()

    fun switchCallCamera() {
        callManager.switchCamera()
    }

    private fun emitCallSignal(signal: CallSignal): Boolean {
        val socket = ws ?: return false
        val root = JsonObject().apply {
            addProperty("type", "call")
            addProperty("call_id", signal.callId)
            addProperty("conversation_id", signal.conversationId)
            addProperty("target_uid", signal.targetUid)
            addProperty("action", signal.action)
            addProperty("media", signal.media)
            add("payload", signal.payload)
        }
        return socket.send(root.toString())
    }

    fun closeInfo() {
        if (infoFromContacts) {
            closeConversation()
        } else {
            infoOpen = false
        }
    }

    fun enterChatFromInfo() {
        infoOpen = false
        infoFromContacts = false
    }

    private fun openInfoConversation(conversation: Conversation) {
        upsertConversation(conversation)
        openConversation(conversation)
        infoFromContacts = true
        infoOpen = true
    }

    fun openFriendInfo(friend: ContactUser) {
        viewModelScope.launch {
            try {
                val conversation = repo.createDirect(friend.uid)
                openInfoConversation(conversation)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun openSubscriptionInfo(subscription: SubscriptionAccount) {
        viewModelScope.launch {
            try {
                var id = subscription.conversationId
                if (id <= 0) {
                    val list = repo.subscriptions()
                    subscriptions = list
                    id = list.firstOrNull { it.id == subscription.id }?.conversationId ?: 0L
                }
                if (id <= 0) {
                    error = "订阅号会话暂不可用"
                    return@launch
                }
                val conversation = conversations.firstOrNull { it.id == id }
                    ?: repo.conversation(id)
                openInfoConversation(conversation)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun deleteConversation(conversation: Conversation) {
        viewModelScope.launch {
            try {
                repo.deleteConversation(conversation.id)
                conversations = conversations.filter { it.id != conversation.id }
                if (active?.id == conversation.id) closeConversation()
                cacheConversations()
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun openSubscription(subscription: SubscriptionAccount) {
        if (subscription.conversationId > 0) {
            openConversationById(subscription.conversationId)
            return
        }
        viewModelScope.launch {
            try {
                val list = repo.subscriptions()
                subscriptions = list
                val fresh = list.firstOrNull { it.id == subscription.id }
                if (fresh != null && fresh.conversationId > 0) {
                    openConversationById(fresh.conversationId)
                } else {
                    error = "订阅号会话暂不可用"
                }
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun openConversationById(id: Long) {
        if (id <= 0) return
        if (user == null) {
            pendingConversationId = id
            return
        }
        pendingConversationId = 0L
        conversations.firstOrNull { it.id == id }?.let {
            openConversation(it)
            return
        }
        viewModelScope.launch {
            runCatching { repo.conversation(id) }.onSuccess { conversation ->
                if (user != null) {
                    upsertConversation(conversation)
                    openConversation(conversation)
                }
            }
        }
    }

    private fun openPendingConversation() {
        val id = pendingConversationId
        if (id > 0 && user != null) openConversationById(id)
    }

    fun sendText(text: String) {
        val conversation = active ?: return
        val content = text.trim()
        if (content.isEmpty() || sending) return
        viewModelScope.launch {
            sending = true
            try {
                val msg = repo.sendMessage(conversation.id, "text", content)
                receiveMessage(msg, fromMe = true)
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                sending = false
            }
        }
    }

    fun sendImage(uri: Uri) {
        sendMedia(listOf(uri))
    }

    fun sendSticker(sticker: String) {
        val conversation = active ?: return
        if (sticker.isBlank()) return
        viewModelScope.launch {
            try {
                val msg = repo.sendMessage(conversation.id, "sticker", sticker)
                receiveMessage(msg, fromMe = true)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun sendMedia(uris: List<Uri>) {
        val conversation = active ?: return
        val picked = uris.take(9)
        if (picked.isEmpty() || sending) return
        viewModelScope.launch {
            sending = true
            var failed = 0
            try {
                for (uri in picked) {
                    try {
                        val msg = uploadAndSend(conversation.id, uri, null)
                        receiveMessage(msg, fromMe = true)
                    } catch (e: Exception) {
                        failed += 1
                    }
                }
                if (failed > 0) {
                    error = if (failed == picked.size) "发送失败，请重试" else "${failed} 个文件发送失败"
                }
            } finally {
                sending = false
            }
        }
    }

    fun sendFile(uri: Uri) {
        val conversation = active ?: return
        if (sending) return
        viewModelScope.launch {
            sending = true
            try {
                val msg = uploadAndSend(conversation.id, uri, "file")
                receiveMessage(msg, fromMe = true)
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                sending = false
            }
        }
    }

    private suspend fun uploadAndSend(
        conversationId: Long,
        uri: Uri,
        forcedType: String?
    ): Message {
        val resolver = getApplication<Application>().contentResolver
        val fallbackName = queryDisplayName(uri) ?: "file_${System.currentTimeMillis()}"
        val mime = resolver.getType(uri)
            ?: when {
                fallbackName.endsWith(".mp4", true) || fallbackName.endsWith(".mov", true) -> "video/mp4"
                fallbackName.endsWith(".png", true) -> "image/png"
                fallbackName.endsWith(".heic", true) || fallbackName.endsWith(".heif", true) -> "image/heic"
                else -> "image/jpeg"
            }
        val type = forcedType ?: when {
            mime.startsWith("video/") -> "video"
            mime.startsWith("image/") -> "image"
            else -> "file"
        }
        val bytes = withContext(Dispatchers.IO) {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        } ?: throw ApiException(-1, "无法读取文件")
        if (bytes.size > 200 * 1024 * 1024) throw ApiException(-1, "文件大小不能超过 200MB")
        val uploaded = repo.upload(bytes, fallbackName, mime)
        return repo.sendMessage(
            conversationId,
            type,
            uploaded.url,
            mapOf("name" to uploaded.name, "size" to uploaded.size, "mime" to mime)
        )
    }

    fun uploadAvatar(uri: Uri) {
        if (avatarBusy) return
        viewModelScope.launch {
            avatarBusy = true
            try {
                val resolver = getApplication<Application>().contentResolver
                val mime = resolver.getType(uri) ?: "image/jpeg"
                val name = queryDisplayName(uri) ?: "avatar_${System.currentTimeMillis()}.jpg"
                val bytes = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: throw ApiException(-1, "无法读取图片")
                val uploaded = repo.upload(bytes, name, mime)
                val current = user ?: return@launch
                val updated = repo.updateProfile(
                    current.nickname?.takeIf { it.isNotBlank() } ?: current.username,
                    uploaded.url,
                    current.bio ?: ""
                )
                user = updated
                store.saveUser(updated)
                refreshAccounts()
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                avatarBusy = false
            }
        }
    }

    fun sendTyping() {
        val conversation = active ?: return
        val now = System.currentTimeMillis()
        if (now - lastTypingAt < 2500) return
        lastTypingAt = now
        ws?.send(ApiClient.gson.toJson(mapOf("type" to "typing", "conversation_id" to conversation.id)))
    }

    fun startDirect(peerUid: Int) {
        viewModelScope.launch {
            try {
                val conversation = repo.createDirect(peerUid)
                upsertConversation(conversation)
                openConversation(conversation)
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun addFriend(uid: Int, message: String) {
        if (friendAddBusyUid != null || friendAddResults.containsKey(uid)) return
        friendAddBusyUid = uid
        friendAddError = null
        viewModelScope.launch {
            try {
                val result = repo.sendFriendRequest(uid, message)
                friendAddResults = friendAddResults + (uid to result.status)
                refreshRequests()
                if (result.status == "accepted") {
                    refreshFriends()
                    refreshConversations()
                }
            } catch (e: Exception) {
                friendAddError = friendly(e)
            } finally {
                friendAddBusyUid = null
            }
        }
    }

    fun resetFriendAddState() {
        friendAddBusyUid = null
        friendAddResults = emptyMap()
        friendAddError = null
    }

    fun acceptRequest(id: Long) {
        viewModelScope.launch {
            try {
                repo.acceptFriendRequest(id)
                refreshRequests()
                refreshFriends()
                refreshConversations()
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun rejectRequest(id: Long) {
        viewModelScope.launch {
            try {
                repo.rejectFriendRequest(id)
                refreshRequests()
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun searchUsers(keyword: String) {
        val q = keyword.trim()
        if (q.isEmpty()) {
            searchResults = emptyList()
            return
        }
        viewModelScope.launch {
            searchBusy = true
            try {
                searchResults = repo.searchUsers(q).filter { it.uid != user?.uid }
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                searchBusy = false
            }
        }
    }

    fun clearSearch() {
        searchResults = emptyList()
        searchBusy = false
    }

    fun updateProfile(nickname: String, avatar: String, bio: String) {
        viewModelScope.launch {
            try {
                val updated = repo.updateProfile(nickname.trim(), avatar.trim(), bio.trim())
                user = updated
                store.saveUser(updated)
                refreshAccounts()
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun refreshContacts() {
        viewModelScope.launch {
            try {
                contacts = repo.contacts()
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    fun updateContacts(phone: String, email: String, onResult: (String?) -> Unit) {
        if (contactsBusy) return
        viewModelScope.launch {
            contactsBusy = true
            try {
                contacts = repo.updateContacts(phone.trim(), email.trim())
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            } finally {
                contactsBusy = false
            }
        }
    }

    fun changeLoginPassword(oldPassword: String, newPassword: String, onResult: (String?) -> Unit) {
        if (passwordBusy) return
        viewModelScope.launch {
            passwordBusy = true
            try {
                repo.changePassword(oldPassword, newPassword)
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            } finally {
                passwordBusy = false
            }
        }
    }

    fun refreshWallet(showLoading: Boolean = false) {
        viewModelScope.launch {
            if (showLoading) walletLoading = true
            try {
                wallet = repo.wallet()
                if (walletLoading || walletTransactions.isEmpty()) {
                    val page = repo.walletTransactions(1, 20)
                    walletTransactions = page.list
                    walletTotal = page.total
                    walletPage = page.page
                }
                walletError = null
            } catch (e: Exception) {
                walletError = friendly(e)
            } finally {
                walletLoading = false
            }
        }
    }

    fun loadMoreWalletTransactions() {
        if (walletMoreLoading || walletTransactions.size >= walletTotal) return
        viewModelScope.launch {
            walletMoreLoading = true
            try {
                val page = repo.walletTransactions(walletPage + 1, 20)
                walletTransactions = walletTransactions + page.list
                walletTotal = page.total
                walletPage = page.page
            } catch (e: Exception) {
                walletError = friendly(e)
            } finally {
                walletMoreLoading = false
            }
        }
    }

    fun clearWalletError() {
        walletError = null
    }

    fun transfer(
        toUid: Int,
        amount: Long,
        password: String,
        remark: String,
        onResult: (String?) -> Unit
    ) {
        if (walletBusy) return
        viewModelScope.launch {
            walletBusy = true
            try {
                repo.transfer(toUid, amount, password, remark.trim())
                refreshWallet()
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            } finally {
                walletBusy = false
            }
        }
    }

    fun saveTradePassword(newPassword: String, oldPassword: String, onResult: (String?) -> Unit) {
        if (walletBusy) return
        viewModelScope.launch {
            walletBusy = true
            try {
                repo.setTradePassword(newPassword, oldPassword)
                wallet = repo.wallet()
                onResult(null)
            } catch (e: Exception) {
                onResult(friendly(e))
            } finally {
                walletBusy = false
            }
        }
    }

    private fun receiveMessage(msg: Message, fromMe: Boolean = false) {
        if (active?.id == msg.conversationId) {
            addMessage(msg)
            if (!fromMe && msg.senderUid != user?.uid && appInForeground) {
                viewModelScope.launch { repo.markRead(msg.conversationId, msg.id) }
            }
        }
        val viewingActive = active?.id == msg.conversationId && appInForeground
        conversations = conversations.map { conv ->
            if (conv.id == msg.conversationId) {
                conv.copy(
                    lastMessage = msg,
                    updatedAt = msg.createdAt,
                    unreadCount = if (viewingActive || fromMe) 0 else conv.unreadCount + 1
                )
            } else conv
        }.sortedByDescending { it.updatedAt ?: "" }
        cacheConversations()
        syncBadge()
        if (conversations.none { it.id == msg.conversationId }) refreshConversations()
        if (appInForeground && !fromMe && msg.senderUid != user?.uid && !viewingActive) {
            val conversation = conversations.firstOrNull { it.id == msg.conversationId }
            MessageNotifier.notifyMessage(
                getApplication(),
                conversation,
                msg,
                conversations.sumOf { it.unreadCount }
            )
        }
    }

    private fun addMessage(msg: Message) {
        if (messages.any { it.id == msg.id }) return
        messages = (messages + msg).sortedBy { it.id }
        cacheMessages(msg.conversationId, messages)
    }

    private fun upsertConversation(conversation: Conversation) {
        val existing = conversations.any { it.id == conversation.id }
        conversations = if (existing) {
            conversations.map { if (it.id == conversation.id) conversation else it }
        } else {
            conversations + conversation
        }.sortedByDescending { it.updatedAt ?: "" }
        cacheConversations()
    }

    private fun hasActiveCall(): Boolean =
        callManager.session.value != null || callManager.incoming.value != null

    private fun suspendWsForBackground() {
        backgroundWsSuspended = true
        heartbeatJob?.cancel()
        heartbeatJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        val socket = ws
        ws = null
        wsConnected = false
        socket?.close(1000, "background")
    }

    private fun connectWs() {
        val token = store.token ?: return
        if (ws != null) return
        if (backgroundWsSuspended) return
        PushTokenManager.registerAsync(getApplication())
        callManager.startLocal()
        manualClose = false
        val request = Request.Builder()
            .url("${ApiClient.WS_URL}?token=${URLEncoder.encode(token, "UTF-8")}")
            .build()
        val socket = ApiClient.wsHttp.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (ws != null && ws !== webSocket) {
                    webSocket.close(1000, "stale")
                    return
                }
                if (ws == null) ws = webSocket
                if (ws !== webSocket) return
                wsConnected = true
                clearNetworkErrors()
                reconnectJob?.cancel()
                reconnectJob = null
                heartbeatJob?.cancel()
                heartbeatJob = viewModelScope.launch {
                    while (isActive && ws === webSocket) {
                        delay(30_000)
                        webSocket.send("""{"type":"ping"}""")
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                viewModelScope.launch { handleWs(text) }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                socketDown(webSocket)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                socketDown(webSocket)
            }
        })
        ws = socket
    }

    private fun socketDown(socket: WebSocket) {
        if (ws !== socket) return
        ws = null
        wsConnected = false
        heartbeatJob?.cancel()
        heartbeatJob = null
        if (!manualClose && !backgroundWsSuspended && user != null) scheduleReconnect()
    }

    private fun scheduleReconnect() {
        if (reconnectJob?.isActive == true) return
        reconnectJob = viewModelScope.launch {
            var wait = 2_000L
            while (isActive && !manualClose && !backgroundWsSuspended && user != null) {
                if (wsConnected) break
                if (ws == null) connectWs()
                delay(wait)
                wait = (wait * 2).coerceAtMost(30_000L)
            }
        }
    }

    private fun disconnectWs() {
        callManager.reset()
        callManager.stopLocal()
        manualClose = true
        backgroundWsSuspended = false
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        typingJobs.values.forEach { it.cancel() }
        typingJobs.clear()
        ws?.close(1000, "logout")
        ws = null
        wsConnected = false
    }

    private suspend fun handleWs(text: String) {
        val root = runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull() ?: return
        val type = root.get("type")?.takeIf { !it.isJsonNull }?.asString ?: return
        val data = root.get("data")
        when (type) {
            "message" -> {
                if (data == null || data.isJsonNull) return
                val msg = runCatching {
                    ApiClient.gson.fromJson(data, Message::class.java)
                }.getOrNull() ?: return
                receiveMessage(msg, fromMe = msg.senderUid == user?.uid)
            }

            "ready" -> refreshConversations()

            "conversation", "conversation_updated", "friend_accepted" -> {
                refreshConversations()
                if (type == "friend_accepted") {
                    refreshFriends()
                    refreshRequests()
                }
            }

            "friend_request" -> refreshRequests()

            "conversation_deleted" -> {
                if (data == null || data.isJsonNull) return
                val id = data.asJsonObject.get("conversation_id")?.asLong ?: return
                conversations = conversations.filter { it.id != id }
                if (active?.id == id) closeConversation()
                cacheConversations()
            }

            "call" -> {
                if (data == null || data.isJsonNull || !data.isJsonObject) return
                callManager.onSignal(data.asJsonObject)
            }

            "typing" -> {
                if (data == null || data.isJsonNull) return
                val obj = data.asJsonObject
                val conversationId = obj.get("conversation_id")?.asLong ?: return
                val senderUid = obj.get("user_uid")?.asInt ?: return
                if (active?.id != conversationId || senderUid == user?.uid) return
                typingUsers = typingUsers + senderUid
                typingJobs[senderUid]?.cancel()
                typingJobs[senderUid] = viewModelScope.launch {
                    delay(3500)
                    typingUsers = typingUsers - senderUid
                    typingJobs.remove(senderUid)
                }
            }
        }
    }

    private companion object {
        const val CACHE_READ_TIMEOUT_MS = 1_500L
        const val SESSION_CHECK_TIMEOUT_MS = 10_000L
    }

    private fun friendly(e: Throwable): String = when (e) {
        is ApiException -> e.message
        is java.net.UnknownHostException -> "网络连接失败，请检查网络"
        is java.net.SocketTimeoutException -> "连接超时，请稍后重试"
        else -> e.message ?: "操作失败"
    }

    private fun queryDisplayName(uri: Uri): String? {
        val resolver = getApplication<Application>().contentResolver
        return runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    override fun onCleared() {
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        disconnectWs()
        KeepAliveService.stop(getApplication())
        callManager.dispose()
        super.onCleared()
    }
}