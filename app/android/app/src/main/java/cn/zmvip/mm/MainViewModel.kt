package cn.zmvip.mm

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.ApiException
import cn.zmvip.mm.data.ContactUser
import cn.zmvip.mm.data.Conversation
import cn.zmvip.mm.data.FriendRequest
import cn.zmvip.mm.data.Message
import cn.zmvip.mm.data.MmRepository
import cn.zmvip.mm.data.SessionStore
import cn.zmvip.mm.data.User
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SessionStore(app)
    private val repo = MmRepository(store)

    var booting by mutableStateOf(true)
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
    var requests by mutableStateOf<List<FriendRequest>>(emptyList())
        private set
    var active by mutableStateOf<Conversation?>(null)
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
    var wsConnected by mutableStateOf(false)
        private set
    var avatarBusy by mutableStateOf(false)
        private set

    private var ws: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var manualClose = false
    private var lastTypingAt = 0L
    private val typingJobs = mutableMapOf<Int, Job>()

    init {
        val savedToken = store.token
        val savedUser = store.user()
        if (!savedToken.isNullOrBlank() && savedUser != null) {
            ApiClient.token = savedToken
            user = savedUser
            viewModelScope.launch { loadInitial() }
        } else {
            booting = false
        }
    }

    private suspend fun loadInitial() {
        try {
            val me = repo.me()
            user = me.user
            store.saveUser(me.user)
            refreshConversations()
            refreshFriends()
            refreshRequests()
            connectWs()
        } catch (e: Exception) {
            if (e is ApiException && e.code == 401) {
                clearLocalSession()
            } else {
                error = friendly(e)
            }
        } finally {
            booting = false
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
                refreshConversations()
                refreshFriends()
                refreshRequests()
                connectWs()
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
                refreshConversations()
                refreshFriends()
                refreshRequests()
                connectWs()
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
            clearLocalSession()
        }
    }

    private fun clearLocalSession() {
        disconnectWs()
        ApiClient.token = null
        user = null
        conversations = emptyList()
        friends = emptyList()
        requests = emptyList()
        active = null
        messages = emptyList()
        typingUsers = emptySet()
        searchResults = emptyList()
        error = null
        booting = false
    }

    fun clearError() {
        error = null
    }

    fun refreshConversations() {
        viewModelScope.launch {
            runCatching { repo.conversations() }
                .onSuccess { conversations = it.sortedByDescending { c -> c.updatedAt ?: "" } }
                .onFailure { if (it is ApiException && it.code == 401) clearLocalSession() }
        }
    }

    fun refreshFriends() {
        viewModelScope.launch {
            runCatching { repo.friends() }.onSuccess { friends = it }
        }
    }

    fun refreshRequests() {
        viewModelScope.launch {
            runCatching { repo.friendRequests() }.onSuccess { requests = it.incoming }
        }
    }

    fun openConversation(conversation: Conversation) {
        active = conversation
        messages = emptyList()
        typingUsers = emptySet()
        chatLoading = true
        viewModelScope.launch {
            try {
                val loaded = repo.messages(conversation.id)
                messages = loaded
                val detail = runCatching { repo.conversation(conversation.id) }.getOrNull()
                if (detail != null) active = detail
                conversations = conversations.map {
                    if (it.id == conversation.id) it.copy(unreadCount = 0) else it
                }
                loaded.lastOrNull()?.let { repo.markRead(conversation.id, it.id) }
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                chatLoading = false
            }
        }
    }

    fun closeConversation() {
        active = null
        messages = emptyList()
        typingUsers = emptySet()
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
        val conversation = active ?: return
        if (sending) return
        viewModelScope.launch {
            sending = true
            try {
                val resolver = getApplication<Application>().contentResolver
                val mime = resolver.getType(uri) ?: "image/jpeg"
                val name = queryDisplayName(uri) ?: "image_${System.currentTimeMillis()}.jpg"
                val bytes = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: throw ApiException(-1, "无法读取图片")
                val uploaded = repo.upload(bytes, name, mime)
                val msg = repo.sendMessage(
                    conversation.id,
                    "image",
                    uploaded.url,
                    mapOf("name" to uploaded.name, "size" to uploaded.size)
                )
                receiveMessage(msg, fromMe = true)
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                sending = false
            }
        }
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
        viewModelScope.launch {
            try {
                repo.sendFriendRequest(uid, message)
                refreshRequests()
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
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
            } catch (e: Exception) {
                error = friendly(e)
            }
        }
    }

    private fun receiveMessage(msg: Message, fromMe: Boolean = false) {
        if (active?.id == msg.conversationId) {
            addMessage(msg)
            if (!fromMe && msg.senderUid != user?.uid) {
                viewModelScope.launch { repo.markRead(msg.conversationId, msg.id) }
            }
        }
        conversations = conversations.map { conv ->
            if (conv.id == msg.conversationId) {
                conv.copy(
                    lastMessage = msg,
                    updatedAt = msg.createdAt,
                    unreadCount = if (active?.id == msg.conversationId || fromMe) 0
                    else conv.unreadCount + 1
                )
            } else conv
        }.sortedByDescending { it.updatedAt ?: "" }
        if (conversations.none { it.id == msg.conversationId }) refreshConversations()
    }

    private fun addMessage(msg: Message) {
        if (messages.any { it.id == msg.id }) return
        messages = (messages + msg).sortedBy { it.id }
    }

    private fun upsertConversation(conversation: Conversation) {
        val existing = conversations.any { it.id == conversation.id }
        conversations = if (existing) {
            conversations.map { if (it.id == conversation.id) conversation else it }
        } else {
            conversations + conversation
        }.sortedByDescending { it.updatedAt ?: "" }
    }

    private fun connectWs() {
        val token = store.token ?: return
        if (ws != null) return
        manualClose = false
        val request = Request.Builder()
            .url("${ApiClient.WS_URL}?token=${URLEncoder.encode(token, "UTF-8")}")
            .build()
        val socket = ApiClient.wsHttp.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                wsConnected = true
                heartbeatJob?.cancel()
                heartbeatJob = viewModelScope.launch {
                    while (isActive) {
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
        if (ws === socket) ws = null
        wsConnected = false
        heartbeatJob?.cancel()
        if (!manualClose && user != null) {
            if (reconnectJob?.isActive != true) {
                reconnectJob = viewModelScope.launch {
                    delay(3000)
                    connectWs()
                }
            }
        }
    }

    private fun disconnectWs() {
        manualClose = true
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

            "conversation", "conversation_updated", "friend_accepted" -> {
                refreshConversations()
                if (type == "friend_accepted") {
                    refreshFriends()
                    refreshRequests()
                }
            }

            "friend_request" -> refreshRequests()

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
        disconnectWs()
        super.onCleared()
    }
}