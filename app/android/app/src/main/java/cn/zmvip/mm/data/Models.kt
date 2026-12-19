package cn.zmvip.mm.data

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class User(
    val id: Long = 0,
    val uid: Int = 0,
    val username: String = "",
    val nickname: String? = null,
    val avatar: String? = null,
    val bio: String? = null,
    val role: String = "user",
    @SerializedName("user_group") val userGroup: String = "test",
    val status: Int = 1,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("last_seen_at") val lastSeenAt: String? = null
) {
    val displayName: String get() = nickname?.takeIf { it.isNotBlank() } ?: username
}

data class ContactUser(
    val uid: Int = 0,
    val username: String = "",
    val nickname: String? = null,
    val avatar: String? = null,
    val bio: String? = null,
    val role: String = "user",
    @SerializedName("user_group") val userGroup: String = "test",
    val online: Boolean = false,
    val remark: String? = null
) {
    val displayName: String get() = remark?.takeIf { it.isNotBlank() }
        ?: nickname?.takeIf { it.isNotBlank() } ?: username
}

data class AuthResult(
    val token: String = "",
    @SerializedName("expires_at") val expiresAt: String? = null,
    val user: User = User()
)

data class MeResult(val user: User = User(), val online: Boolean = false)

data class BoundAccount(
    val uid: Int = 0,
    val username: String = "",
    val nickname: String = "",
    val avatar: String = ""
) {
    val displayName: String get() = nickname.takeIf { it.isNotBlank() } ?: username
}

data class AccountBindingsResult(
    val list: List<BoundAccount> = emptyList(),
    val max: Int = 2
)

data class MiniApp(
    val id: Int = 0,
    @SerializedName("app_id") val appId: String = "",
    val name: String = "",
    val description: String = "",
    val icon: String = "",
    @SerializedName("entry_url") val entryUrl: String = "",
    val version: String = "1.0.0",
    val permissions: List<String> = emptyList(),
    @SerializedName("target_group") val targetGroup: String = "all",
    val sort: Int = 0,
    val enabled: Boolean = true
)

data class MiniAppListResult(val list: List<MiniApp> = emptyList())

data class UserContacts(
    val phone: String = "",
    val email: String = ""
) {
    val phoneBound: Boolean get() = phone.isNotBlank()
    val emailBound: Boolean get() = email.isNotBlank()
}

data class Message(
    val id: Long = 0,
    @SerializedName("conversation_id") val conversationId: Long = 0,
    @SerializedName("sender_uid") val senderUid: Int = 0,
    @SerializedName("sender_name") val senderName: String? = null,
    @SerializedName("sender_avatar") val senderAvatar: String? = null,
    val type: String = "text",
    val content: String = "",
    val extra: JsonElement? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

data class SubscriptionModule(
    val id: Long = 0,
    @SerializedName("account_id") val accountId: Long = 0,
    val type: String = "notice",
    val title: String = "",
    val content: String = "",
    val image: String = "",
    val link: String = "",
    val items: JsonElement? = null,
    val sort: Int = 0,
    val enabled: Int = 1
)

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
    @SerializedName("avatar_text") val avatarText: String = "",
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
    val modules: List<SubscriptionModule>? = null,
    @SerializedName("conversation_id") val conversationId: Long = 0
)

data class Conversation(
    val id: Long = 0,
    val type: String = "direct",
    val name: String? = null,
    val avatar: String? = null,
    @SerializedName("owner_uid") val ownerUid: Int = 0,
    val announcement: String? = null,
    @SerializedName("subscription_id") val subscriptionId: Long = 0,
    val subscription: SubscriptionAccount? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("member_count") val memberCount: Int = 0,
    @SerializedName("unread_count") val unreadCount: Int = 0,
    @SerializedName("last_message") val lastMessage: Message? = null,
    val members: List<ContactUser>? = null,
    val peer: ContactUser? = null,
    @SerializedName("my_role") val myRole: String? = null,
    @SerializedName("last_read_message_id") val lastReadMessageId: Long = 0
) {
    val isGroup: Boolean get() = type == "group"
    val isSubscription: Boolean get() = subscriptionId > 0 || subscription != null || type == "subscription" || type == "system"
    val title: String
        get() = when {
            isGroup -> name?.takeIf { it.isNotBlank() } ?: "群聊"
            else -> subscription?.name?.takeIf { it.isNotBlank() }
                ?: peer?.displayName
                ?: name?.takeIf { it.isNotBlank() }
                ?: "聊天"
        }
    val avatarUrl: String? get() = subscription?.avatar?.takeIf { it.isNotBlank() }
        ?: avatar?.takeIf { it.isNotBlank() }
        ?: peer?.avatar
    val avatarText: String? get() = subscription?.avatarText?.takeIf { it.isNotBlank() }
    val online: Boolean get() = peer?.online == true
}

data class FriendRequest(
    val id: Long = 0,
    @SerializedName("from_uid") val fromUid: Int = 0,
    @SerializedName("to_uid") val toUid: Int = 0,
    val message: String? = null,
    val status: String = "pending",
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("from_user") val fromUser: User? = null,
    @SerializedName("to_user") val toUser: User? = null
) {
    val user: User? get() = if (fromUid != 0) fromUser else toUser
}

data class FriendRequestsResult(
    val incoming: List<FriendRequest> = emptyList(),
    val outgoing: List<FriendRequest> = emptyList()
)

data class FriendRequestResult(val status: String = "pending")

data class UploadResult(
    val url: String = "",
    @SerializedName("full_url") val fullUrl: String? = null,
    val name: String? = null,
    val size: Long = 0
)

data class AdminStats(
    val users: Int = 0,
    val disabled: Int = 0,
    val admins: Int = 0,
    val messages: Int = 0,
    val conversations: Int = 0,
    val online: Int = 0
)

data class PageResult<T>(
    val list: List<T> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val size: Int = 20
)

data class Wallet(
    val uid: Int = 0,
    val balance: Long = 0,
    @SerializedName("trade_password_set") val tradePasswordSet: Boolean = false,
    @SerializedName("trade_password_set_at") val tradePasswordSetAt: String? = null
)

data class WalletTransaction(
    val id: Long = 0,
    @SerializedName("trade_no") val tradeNo: String = "",
    val uid: Int = 0,
    val type: String = "transfer",
    val amount: Long = 0,
    @SerializedName("balance_after") val balanceAfter: Long = 0,
    @SerializedName("counterparty_uid") val counterpartyUid: Int = 0,
    @SerializedName("counterparty_name") val counterpartyName: String? = null,
    val remark: String = "",
    @SerializedName("created_at") val createdAt: String? = null
)

data class WalletPage(
    val list: List<WalletTransaction> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val size: Int = 20
)

data class TransferResult(
    @SerializedName("trade_no") val tradeNo: String = "",
    val balance: Long = 0,
    @SerializedName("to_uid") val toUid: Int = 0,
    @SerializedName("to_nickname") val toNickname: String? = null,
    val amount: Long = 0,
    val remark: String = ""
)

class ApiException(val code: Int, override val message: String) : Exception(message)

data class AppRelease(
    val id: Long = 0,
    val platform: String = "android",
    val version: String = "",
    val build: Int = 0,
    @SerializedName("file_name") val fileName: String = "",
    @SerializedName("file_url") val fileUrl: String = "",
    @SerializedName("file_size") val fileSize: Long = 0,
    val changelog: String = "",
    @SerializedName("force_update") val forceUpdate: Boolean = false,
    @SerializedName("target_group") val targetGroup: String = "test",
    val status: String = "draft"
)

data class LatestAppResult(
    val release: AppRelease? = null,
    @SerializedName("update_available") val updateAvailable: Boolean = false
)

data class FeedbackResult(
    val status: String = "pending"
)
