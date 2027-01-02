package cn.zmvip.mm.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MmRepository(private val store: SessionStore) {

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    private fun applyAuth(result: AuthResult) {
        ApiClient.token = result.token
        store.save(result)
    }

    suspend fun login(account: String, password: String): AuthResult = io {
        ApiClient.post<AuthResult>(
            "/auth/login",
            mapOf("account" to account, "password" to password),
            auth = false
        )
    }.also { applyAuth(it) }

    suspend fun register(username: String, password: String, nickname: String): AuthResult = io {
        ApiClient.post<AuthResult>(
            "/auth/register",
            mapOf("username" to username, "password" to password, "nickname" to nickname),
            auth = false
        )
    }.also { applyAuth(it) }

    suspend fun me(): MeResult = io { ApiClient.get<MeResult>("/auth/me") }

    suspend fun loginCredentials(account: String, password: String): AuthResult = io {
        ApiClient.post<AuthResult>(
            "/auth/login",
            mapOf("account" to account, "password" to password),
            auth = false
        )
    }

    suspend fun accountBindings(): AccountBindingsResult = io {
        ApiClient.get<AccountBindingsResult>("/account/bindings")
    }

    suspend fun bindAccount(account: String, password: String) {
        io {
            ApiClient.post<Unit>(
                "/account/bindings",
                mapOf("account" to account, "password" to password)
            )
        }
    }

    suspend fun removeAccountBinding(uid: Int) {
        io {
            ApiClient.post<Unit>("/account/bindings/$uid/remove", emptyMap<String, String>())
        }
    }

    suspend fun miniApps(): MiniAppListResult = io {
        ApiClient.get<MiniAppListResult>("/miniapps")
    }

    suspend fun logout() {
        runCatching { io { ApiClient.post<Unit>("/auth/logout") } }
        ApiClient.token = null
    }

    suspend fun updateProfile(nickname: String, avatar: String, bio: String): User = io {
        ApiClient.put<Map<String, User>>(
            "/users/me",
            mapOf("nickname" to nickname, "avatar" to avatar, "bio" to bio)
        )["user"] ?: throw ApiException(-1, "资料保存失败")
    }

    suspend fun contacts(): UserContacts = io { ApiClient.get("/users/me/contacts") }

    suspend fun updateContacts(phone: String, email: String): UserContacts = io {
        ApiClient.put(
            "/users/me/contacts",
            mapOf("phone" to phone, "email" to email)
        )
    }

    suspend fun changePassword(oldPassword: String, newPassword: String) {
        io {
            ApiClient.put<Unit>(
                "/auth/password",
                mapOf("old_password" to oldPassword, "new_password" to newPassword)
            )
        }
    }

    suspend fun conversations(): List<Conversation> = io {
        ApiClient.get<List<Conversation>>("/conversations")
    }

    suspend fun conversation(id: Long): Conversation = io {
        ApiClient.get<Conversation>("/conversations/$id")
    }

    suspend fun deleteConversation(id: Long) {
        io { ApiClient.delete<Unit>("/conversations/$id") }
    }

    suspend fun subscriptions(): List<SubscriptionAccount> = io {
        ApiClient.get("/subscriptions")
    }

    suspend fun messages(id: Long, beforeId: Long = 0, limit: Int = 50): List<Message> = io {
        ApiClient.get(
            "/conversations/$id/messages",
            mapOf("before_id" to beforeId.toString(), "limit" to limit.toString())
        )
    }

    suspend fun recentMessages(id: Long, days: Int = 3): List<Message> = io {
        ApiClient.get(
            "/conversations/$id/messages",
            mapOf("days" to days.toString())
        )
    }

    suspend fun verifyTradePassword(password: String): Unit = io {
        ApiClient.post<Unit>(
            "/wallet/trade-password/verify",
            mapOf("password" to password)
        )
    }

    suspend fun sendMessage(
        id: Long,
        type: String,
        content: String,
        extra: Map<String, Any?>? = null
    ): Message = io {
        ApiClient.post(
            "/conversations/$id/messages",
            buildMap {
                put("type", type)
                put("content", content)
                if (extra != null) put("extra", extra)
            }
        )
    }

    suspend fun markRead(id: Long, messageId: Long) {
        runCatching {
            io { ApiClient.post<Unit>("/conversations/$id/read", mapOf("message_id" to messageId)) }
        }
    }

    suspend fun friends(): List<ContactUser> = io { ApiClient.get("/friends") }

    suspend fun localCallKey(peerUid: Int): String = io {
        ApiClient.get<Map<String, String>>("/calls/local-key", mapOf("peer_uid" to peerUid.toString()))["key"]
            ?: throw ApiException(-1, "本地通话密钥不可用")
    }

    suspend fun localCallKeys(): Map<String, String> = io {
        ApiClient.get("/friends/local-keys")
    }

    suspend fun friendRequests(): FriendRequestsResult = io {
        ApiClient.get("/friends/requests")
    }

    suspend fun sendFriendRequest(toUid: Int, message: String): FriendRequestResult = io {
        ApiClient.post("/friends/requests", mapOf("to_uid" to toUid, "message" to message))
    }

    suspend fun acceptFriendRequest(id: Long) {
        io { ApiClient.post<Unit>("/friends/requests/$id/accept") }
    }

    suspend fun rejectFriendRequest(id: Long) {
        io { ApiClient.post<Unit>("/friends/requests/$id/reject") }
    }

    suspend fun deleteFriend(uid: Int) {
        io { ApiClient.delete<Unit>("/friends/$uid") }
    }

    suspend fun searchUsers(keyword: String): List<ContactUser> = io {
        ApiClient.get("/users/search", mapOf("q" to keyword))
    }

    suspend fun createDirect(peerUid: Int): Conversation = io {
        ApiClient.post("/conversations/direct", mapOf("peer_uid" to peerUid))
    }

    suspend fun createGroup(name: String, memberUids: List<Int>): Conversation = io {
        ApiClient.post(
            "/conversations/group",
            mapOf("name" to name, "member_uids" to memberUids)
        )
    }

    suspend fun upload(bytes: ByteArray, fileName: String, mime: String): UploadResult = io {
        ApiClient.upload(bytes, fileName, mime)
    }

    suspend fun presence(uids: List<Int>): Map<String, Boolean> = io {
        if (uids.isEmpty()) emptyMap()
        else ApiClient.get("/presence", mapOf("uids" to uids.joinToString(",")))
    }

    suspend fun latestApp(group: String, version: String, build: Int): LatestAppResult = io {
        ApiClient.get(
            "/app/latest",
            mapOf(
                "platform" to "android",
                "group" to group,
                "version" to version,
                "build" to build.toString()
            ),
            auth = false
        )
    }

    suspend fun submitFeedback(type: String, content: String, contact: String): FeedbackResult = io {
        ApiClient.post(
            "/feedback",
            mapOf("type" to type, "content" to content, "contact" to contact)
        )
    }

    suspend fun wallet(): Wallet = io { ApiClient.get("/wallet") }

    suspend fun walletTransactions(page: Int, size: Int): WalletPage = io {
        ApiClient.get(
            "/wallet/transactions",
            mapOf("page" to page.toString(), "size" to size.toString())
        )
    }

    suspend fun setTradePassword(newPassword: String, oldPassword: String): Unit = io {
        ApiClient.put<Unit>(
            "/wallet/trade-password",
            mapOf("new_password" to newPassword, "old_password" to oldPassword)
        )
    }

    suspend fun transfer(toUid: Int, amount: Long, password: String, remark: String): TransferResult = io {
        ApiClient.post(
            "/wallet/transfer",
            mapOf(
                "to_uid" to toUid,
                "amount" to amount,
                "password" to password,
                "remark" to remark
            )
        )
    }
}