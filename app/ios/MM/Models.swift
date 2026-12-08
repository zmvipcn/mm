import Foundation

struct User: Codable, Identifiable, Equatable {
    var id: Int64 = 0
    var uid: Int = 0
    var username: String = ""
    var nickname: String? = nil
    var avatar: String? = nil
    var bio: String? = nil
    var role: String = "user"
    var userGroup: String = "test"
    var status: Int = 1
    var createdAt: String? = nil
    var lastSeenAt: String? = nil

    enum CodingKeys: String, CodingKey {
        case id, uid, username, nickname, avatar, bio, role, status
        case userGroup = "user_group"
        case createdAt = "created_at"
        case lastSeenAt = "last_seen_at"
    }

    var displayName: String {
        if let nickname, !nickname.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return nickname
        }
        return username
    }
}

struct ContactUser: Codable, Identifiable, Equatable {
    var uid: Int = 0
    var username: String = ""
    var nickname: String? = nil
    var avatar: String? = nil
    var bio: String? = nil
    var role: String = "user"
    var userGroup: String = "test"
    var online: Bool = false
    var remark: String? = nil

    enum CodingKeys: String, CodingKey {
        case uid, username, nickname, avatar, bio, role, online, remark
        case userGroup = "user_group"
    }

    var id: Int { uid }

    var displayName: String {
        if let remark, !remark.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return remark
        }
        if let nickname, !nickname.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return nickname
        }
        return username
    }
}

struct AuthResult: Codable {
    var token: String = ""
    var expiresAt: String? = nil
    var user: User = User()

    enum CodingKeys: String, CodingKey {
        case token
        case expiresAt = "expires_at"
        case user
    }
}

struct MeResult: Codable {
    var user: User = User()
    var online: Bool = false
}

struct Message: Codable, Identifiable, Equatable {
    var id: Int64 = 0
    var conversationID: Int64 = 0
    var senderUID: Int = 0
    var senderName: String? = nil
    var senderAvatar: String? = nil
    var type: String = "text"
    var content: String = ""
    var createdAt: String? = nil

    enum CodingKeys: String, CodingKey {
        case id, type, content
        case conversationID = "conversation_id"
        case senderUID = "sender_uid"
        case senderName = "sender_name"
        case senderAvatar = "sender_avatar"
        case createdAt = "created_at"
    }
}

struct Conversation: Codable, Identifiable, Equatable {
    var id: Int64 = 0
    var type: String = "direct"
    var name: String? = nil
    var avatar: String? = nil
    var ownerUID: Int = 0
    var announcement: String? = nil
    var createdAt: String? = nil
    var updatedAt: String? = nil
    var memberCount: Int = 0
    var unreadCount: Int = 0
    var lastMessage: Message? = nil
    var members: [ContactUser]? = nil
    var peer: ContactUser? = nil
    var myRole: String? = nil
    var lastReadMessageID: Int64 = 0

    enum CodingKeys: String, CodingKey {
        case id, type, name, avatar, announcement, members, peer
        case ownerUID = "owner_uid"
        case createdAt = "created_at"
        case updatedAt = "updated_at"
        case memberCount = "member_count"
        case unreadCount = "unread_count"
        case lastMessage = "last_message"
        case myRole = "my_role"
        case lastReadMessageID = "last_read_message_id"
    }

    var isGroup: Bool { type == "group" }

    var title: String {
        if isGroup {
            if let name, !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                return name
            }
            return "群聊"
        }
        if let peer, !peer.displayName.isEmpty {
            return peer.displayName
        }
        if let name, !name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return name
        }
        return "聊天"
    }

    var avatarURL: String? {
        if let avatar, !avatar.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return avatar
        }
        return peer?.avatar
    }

    var isOnline: Bool { peer?.online == true }
}

struct FriendRequest: Codable, Identifiable, Equatable {
    var id: Int64 = 0
    var fromUID: Int = 0
    var toUID: Int = 0
    var message: String? = nil
    var status: String = "pending"
    var createdAt: String? = nil
    var fromUser: User? = nil
    var toUser: User? = nil

    enum CodingKeys: String, CodingKey {
        case id, message, status
        case fromUID = "from_uid"
        case toUID = "to_uid"
        case createdAt = "created_at"
        case fromUser = "from_user"
        case toUser = "to_user"
    }

    var user: User? { fromUID != 0 ? fromUser : toUser }
}

struct FriendRequestsResult: Codable {
    var incoming: [FriendRequest] = []
    var outgoing: [FriendRequest] = []
}

struct UploadResult: Codable {
    var url: String = ""
    var fullURL: String? = nil
    var name: String? = nil
    var size: Int64 = 0

    enum CodingKeys: String, CodingKey {
        case url, name, size
        case fullURL = "full_url"
    }
}

struct Wallet: Codable, Equatable {
    var uid: Int = 0
    var balance: Int64 = 0
    var tradePasswordSet: Bool = false
    var tradePasswordSetAt: String? = nil

    enum CodingKeys: String, CodingKey {
        case uid, balance
        case tradePasswordSet = "trade_password_set"
        case tradePasswordSetAt = "trade_password_set_at"
    }
}

struct WalletTransaction: Codable, Identifiable, Equatable {
    var id: Int64 = 0
    var tradeNo: String = ""
    var uid: Int = 0
    var type: String = "transfer"
    var amount: Int64 = 0
    var balanceAfter: Int64 = 0
    var counterpartyUID: Int = 0
    var counterpartyName: String? = nil
    var remark: String = ""
    var createdAt: String? = nil

    enum CodingKeys: String, CodingKey {
        case id, uid, type, amount, remark
        case tradeNo = "trade_no"
        case balanceAfter = "balance_after"
        case counterpartyUID = "counterparty_uid"
        case counterpartyName = "counterparty_name"
        case createdAt = "created_at"
    }

    var title: String {
        if type == "welcome" { return "新用户赠送" }
        if type == "admin_adjust" { return "管理员调整" }
        let name = counterpartyName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if amount >= 0 {
            return name.isEmpty ? "转入" : "\(name) 转入"
        }
        return name.isEmpty ? "转出" : "转给 \(name)"
    }

    var typeText: String {
        switch type {
        case "welcome": return "新用户赠送"
        case "admin_adjust": return "管理员调整"
        default: return "M豆转账"
        }
    }
}

struct WalletPage: Codable {
    var list: [WalletTransaction] = []
    var total: Int = 0
    var page: Int = 1
    var size: Int = 20
}

struct TransferResult: Codable {
    var tradeNo: String = ""
    var balance: Int64 = 0
    var toUID: Int = 0
    var toNickname: String? = nil
    var amount: Int64 = 0
    var remark: String = ""

    enum CodingKeys: String, CodingKey {
        case balance, amount, remark
        case tradeNo = "trade_no"
        case toUID = "to_uid"
        case toNickname = "to_nickname"
    }
}

struct EmptyResult: Codable {}

struct APIError: LocalizedError {
    let status: Int
    let message: String

    var errorDescription: String? { message }
}
