import Foundation
import Combine

@MainActor
final class MMStore: ObservableObject {
    @Published private(set) var booting = true
    @Published private(set) var user: User?
    @Published private(set) var authBusy = false
    @Published var error: String?
    @Published private(set) var conversations: [Conversation] = []
    @Published private(set) var friends: [ContactUser] = []
    @Published private(set) var requests: [FriendRequest] = []
    @Published private(set) var active: Conversation?
    @Published private(set) var messages: [Message] = []
    @Published private(set) var chatLoading = false
    @Published private(set) var sending = false
    @Published private(set) var typingUsers: Set<Int> = []
    @Published private(set) var searchResults: [ContactUser] = []
    @Published private(set) var searchBusy = false
    @Published private(set) var wsConnected = false
    @Published private(set) var avatarBusy = false
    @Published private(set) var wallet: Wallet?
    @Published private(set) var walletTransactions: [WalletTransaction] = []
    @Published private(set) var walletTotal = 0
    @Published private(set) var walletPage = 1
    @Published private(set) var walletLoading = false
    @Published private(set) var walletBusy = false

    private let session = SessionStore()
    private let cache = LocalCache()
    private var wsTask: URLSessionWebSocketTask?
    private var heartbeatTask: Task<Void, Never>?
    private var reconnectTask: Task<Void, Never>?
    private var receiveTask: Task<Void, Never>?
    private var typingTasks: [Int: Task<Void, Never>] = [:]
    private var manualClose = false
    private var lastTypingAt: TimeInterval = 0

    init() {
        if let token = session.token, let saved = session.user() {
            APIClient.token = token
            user = saved
            Task { await loadInitial() }
        } else {
            booting = false
        }
    }

    private func loadInitial() async {
        defer { booting = false }
        do {
            let me: MeResult = try await APIClient.get("/auth/me")
            user = me.user
            session.saveUser(me.user)
            loadCached()
            await refreshAll()
            connectWS()
        } catch {
            present(error)
        }
    }

    func login(account: String, password: String) async {
        guard !authBusy else { return }
        authBusy = true
        error = nil
        defer { authBusy = false }
        do {
            let result: AuthResult = try await APIClient.post(
                "/auth/login",
                body: ["account": account.trimmingCharacters(in: .whitespacesAndNewlines), "password": password],
                auth: false
            )
            applyAuth(result)
            booting = false
            await refreshAll()
            connectWS()
        } catch {
            present(error)
        }
    }

    func register(username: String, password: String, nickname: String) async {
        guard !authBusy else { return }
        authBusy = true
        error = nil
        defer { authBusy = false }
        do {
            let result: AuthResult = try await APIClient.post(
                "/auth/register",
                body: [
                    "username": username.trimmingCharacters(in: .whitespacesAndNewlines),
                    "password": password,
                    "nickname": nickname.trimmingCharacters(in: .whitespacesAndNewlines)
                ],
                auth: false
            )
            applyAuth(result)
            booting = false
            await refreshAll()
            connectWS()
        } catch {
            present(error)
        }
    }

    private func applyAuth(_ result: AuthResult) {
        APIClient.token = result.token
        session.save(result)
        user = result.user
    }

    func logout() async {
        do {
            let _: EmptyResult = try await APIClient.post("/auth/logout", allowEmpty: true)
        } catch {
        }
        clearLocalSession()
    }

    private func clearLocalSession() {
        if let uid = user?.uid {
            cache.clear(uid: uid)
        }
        disconnectWS()
        APIClient.token = nil
        session.clear()
        user = nil
        conversations = []
        friends = []
        requests = []
        active = nil
        messages = []
        typingUsers = []
        searchResults = []
        wallet = nil
        walletTransactions = []
        walletTotal = 0
        walletPage = 1
        error = nil
        booting = false
    }

    func clearError() {
        error = nil
    }

    private func loadCached() {
        guard let uid = user?.uid else { return }
        conversations = cache.loadConversations(uid: uid)
        friends = cache.loadFriends(uid: uid)
        requests = cache.loadRequests(uid: uid)
    }

    func refreshAll() async {
        await refreshConversations()
        await refreshFriends()
        await refreshRequests()
    }

    func refreshConversations() async {
        do {
            let list: [Conversation] = try await APIClient.get("/conversations")
            conversations = list.sorted { ($0.updatedAt ?? "") > ($1.updatedAt ?? "") }
            if let uid = user?.uid {
                cache.saveConversations(uid: uid, conversations)
            }
        } catch {
            present(error)
        }
    }

    func refreshFriends() async {
        do {
            let list: [ContactUser] = try await APIClient.get("/friends")
            friends = list
            if let uid = user?.uid {
                cache.saveFriends(uid: uid, list)
            }
        } catch {
            present(error)
        }
    }

    func refreshRequests() async {
        do {
            let result: FriendRequestsResult = try await APIClient.get("/friends/requests")
            requests = result.incoming
            if let uid = user?.uid {
                cache.saveRequests(uid: uid, requests)
            }
        } catch {
            present(error)
        }
    }

    func openConversation(_ conversation: Conversation) async {
        active = conversation
        messages = []
        typingUsers = []
        if let uid = user?.uid {
            messages = cache.loadMessages(uid: uid, conversationID: Int64(conversation.id))
        }
        chatLoading = true
        defer { chatLoading = false }
        do {
            let loaded: [Message] = try await APIClient.get(
                "/conversations/\(conversation.id)/messages",
                query: [
                    URLQueryItem(name: "before_id", value: "0"),
                    URLQueryItem(name: "limit", value: "50")
                ]
            )
            messages = loaded.sorted { $0.id < $1.id }
            if let uid = user?.uid {
                cache.saveMessages(uid: uid, conversationID: Int64(conversation.id), messages)
            }
            if let detail: Conversation = try? await APIClient.get("/conversations/\(conversation.id)"),
               active?.id == conversation.id {
                active = detail
            }
            conversations = conversations.map {
                var item = $0
                if item.id == conversation.id {
                    item.unreadCount = 0
                }
                return item
            }
            if let last = messages.last {
                await markRead(conversation.id, messageID: last.id)
            }
        } catch {
            present(error)
        }
    }

    func closeConversation() {
        active = nil
        messages = []
        typingUsers = []
    }

    func sendText(_ text: String) async {
        guard let conversation = active, !sending else { return }
        let content = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !content.isEmpty else { return }
        sending = true
        defer { sending = false }
        do {
            let message: Message = try await APIClient.post(
                "/conversations/\(conversation.id)/messages",
                body: ["type": "text", "content": content]
            )
            receiveMessage(message, fromMe: true)
        } catch {
            present(error)
        }
    }

    func sendImage(data: Data, fileName: String = "image.jpg", mime: String = "image/jpeg") async {
        guard let conversation = active, !sending else { return }
        sending = true
        defer { sending = false }
        do {
            let uploaded = try await APIClient.upload(data: data, fileName: fileName, mime: mime)
            let message: Message = try await APIClient.post(
                "/conversations/\(conversation.id)/messages",
                body: [
                    "type": "image",
                    "content": uploaded.url,
                    "extra": [
                        "name": uploaded.name ?? fileName,
                        "size": uploaded.size
                    ]
                ]
            )
            receiveMessage(message, fromMe: true)
        } catch {
            present(error)
        }
    }

    func uploadAvatar(data: Data, fileName: String = "avatar.jpg", mime: String = "image/jpeg") async {
        guard let current = user, !avatarBusy else { return }
        avatarBusy = true
        defer { avatarBusy = false }
        do {
            let uploaded = try await APIClient.upload(data: data, fileName: fileName, mime: mime)
            let updated = try await updateProfile(
                nickname: current.nickname?.isEmpty == false ? current.nickname! : current.username,
                avatar: uploaded.url,
                bio: current.bio ?? ""
            )
            if let updated {
                user = updated
                session.saveUser(updated)
            }
        } catch {
            present(error)
        }
    }

    @discardableResult
    func updateProfile(nickname: String, avatar: String, bio: String) async throws -> User? {
        let result: [String: User] = try await APIClient.put(
            "/users/me",
            body: [
                "nickname": nickname.trimmingCharacters(in: .whitespacesAndNewlines),
                "avatar": avatar.trimmingCharacters(in: .whitespacesAndNewlines),
                "bio": bio.trimmingCharacters(in: .whitespacesAndNewlines)
            ]
        )
        guard let updated = result["user"] else {
            throw APIError(status: 0, message: "资料保存失败")
        }
        user = updated
        session.saveUser(updated)
        return updated
    }

    @discardableResult
    func saveProfile(nickname: String, avatar: String, bio: String) async -> Bool {
        do {
            _ = try await updateProfile(nickname: nickname, avatar: avatar, bio: bio)
            return true
        } catch {
            present(error)
            return false
        }
    }

    func refreshWallet() async {
        walletLoading = true
        defer { walletLoading = false }
        do {
            let info: Wallet = try await APIClient.get("/wallet")
            wallet = info
            let page: WalletPage = try await APIClient.get(
                "/wallet/transactions",
                query: [
                    URLQueryItem(name: "page", value: "1"),
                    URLQueryItem(name: "size", value: "20")
                ]
            )
            walletTransactions = page.list
            walletTotal = page.total
            walletPage = page.page
        } catch {
            present(error)
        }
    }

    func loadMoreWallet() async {
        guard walletTransactions.count < walletTotal, !walletLoading else { return }
        walletLoading = true
        defer { walletLoading = false }
        do {
            let page: WalletPage = try await APIClient.get(
                "/wallet/transactions",
                query: [
                    URLQueryItem(name: "page", value: "\(walletPage + 1)"),
                    URLQueryItem(name: "size", value: "20")
                ]
            )
            walletTransactions += page.list
            walletTotal = page.total
            walletPage = page.page
        } catch {
            present(error)
        }
    }

    func transfer(toUID: Int, amount: Int64, password: String, remark: String) async throws -> TransferResult {
        walletBusy = true
        defer { walletBusy = false }
        let result: TransferResult = try await APIClient.post(
            "/wallet/transfer",
            body: [
                "to_uid": toUID,
                "amount": amount,
                "password": password,
                "remark": remark.trimmingCharacters(in: .whitespacesAndNewlines)
            ]
        )
        await refreshWallet()
        return result
    }

    func setTradePassword(newPassword: String, oldPassword: String) async throws {
        walletBusy = true
        defer { walletBusy = false }
        let _: EmptyResult = try await APIClient.put(
            "/wallet/trade-password",
            body: [
                "new_password": newPassword,
                "old_password": oldPassword
            ]
        )
        let info: Wallet = try await APIClient.get("/wallet")
        wallet = info
    }

    func sendTyping() {
        guard let conversation = active, let task = wsTask else { return }
        let now = Date().timeIntervalSince1970
        guard now - lastTypingAt >= 2.5 else { return }
        lastTypingAt = now
        let payload: [String: Any] = ["type": "typing", "conversation_id": conversation.id]
        guard let data = try? JSONSerialization.data(withJSONObject: payload),
              let text = String(data: data, encoding: .utf8) else { return }
        Task { try? await task.send(.string(text)) }
    }

    func startDirect(peerUID: Int) async {
        do {
            let conversation: Conversation = try await APIClient.post(
                "/conversations/direct",
                body: ["peer_uid": peerUID]
            )
            upsertConversation(conversation)
            await openConversation(conversation)
        } catch {
            present(error)
        }
    }

    func addFriend(uid: Int, message: String) async {
        do {
            let _: EmptyResult = try await APIClient.post(
                "/friends/requests",
                body: ["to_uid": uid, "message": message],
                allowEmpty: true
            )
            await refreshRequests()
        } catch {
            present(error)
        }
    }

    func acceptRequest(_ request: FriendRequest) async {
        do {
            let _: EmptyResult = try await APIClient.post("/friends/requests/\(request.id)/accept", allowEmpty: true)
            await refreshRequests()
            await refreshFriends()
            await refreshConversations()
        } catch {
            present(error)
        }
    }

    func rejectRequest(_ request: FriendRequest) async {
        do {
            let _: EmptyResult = try await APIClient.post("/friends/requests/\(request.id)/reject", allowEmpty: true)
            await refreshRequests()
        } catch {
            present(error)
        }
    }

    func searchUsers(_ keyword: String) async {
        let query = keyword.trimmingCharacters(in: .whitespacesAndNewlines)
        if query.isEmpty {
            searchResults = []
            searchBusy = false
            return
        }
        searchBusy = true
        defer { searchBusy = false }
        do {
            let result: [ContactUser] = try await APIClient.get(
                "/users/search",
                query: [URLQueryItem(name: "q", value: query)]
            )
            if !Task.isCancelled {
                searchResults = result.filter { $0.uid != user?.uid }
            }
        } catch {
            if error is CancellationError { return }
            present(error)
        }
    }

    func clearSearch() {
        searchResults = []
        searchBusy = false
    }

    private func markRead(_ conversationID: Int64, messageID: Int64) async {
        do {
            let _: EmptyResult = try await APIClient.post(
                "/conversations/\(conversationID)/read",
                body: ["message_id": messageID],
                allowEmpty: true
            )
        } catch {
        }
    }

    private func receiveMessage(_ message: Message, fromMe: Bool = false) {
        if active?.id == message.conversationID {
            addMessage(message)
            if !fromMe && message.senderUID != user?.uid {
                Task { await self.markRead(message.conversationID, messageID: message.id) }
            }
        }

        let isActive = active?.id == message.conversationID
        conversations = conversations.map { conversation in
            guard conversation.id == message.conversationID else { return conversation }
            var item = conversation
            item.lastMessage = message
            item.updatedAt = message.createdAt
            item.unreadCount = (isActive || fromMe) ? 0 : conversation.unreadCount + 1
            return item
        }.sorted { ($0.updatedAt ?? "") > ($1.updatedAt ?? "") }

        if !conversations.contains(where: { $0.id == message.conversationID }) {
            Task { await self.refreshConversations() }
        }
    }

    private func addMessage(_ message: Message) {
        if messages.contains(where: { $0.id == message.id }) { return }
        messages = (messages + [message]).sorted { $0.id < $1.id }
        if let uid = user?.uid, let conversation = active {
            cache.saveMessages(uid: uid, conversationID: Int64(conversation.id), messages)
        }
    }

    private func upsertConversation(_ conversation: Conversation) {
        if let index = conversations.firstIndex(where: { $0.id == conversation.id }) {
            conversations[index] = conversation
        } else {
            conversations.append(conversation)
        }
        conversations.sort { ($0.updatedAt ?? "") > ($1.updatedAt ?? "") }
    }

    private func connectWS() {
        guard let token = session.token, wsTask == nil else { return }
        manualClose = false
        var components = URLComponents(string: APIClient.wsURL)
        components?.queryItems = [URLQueryItem(name: "token", value: token)]
        guard let url = components?.url else { return }

        var request = URLRequest(url: url)
        request.timeoutInterval = 60
        let task = URLSession.shared.webSocketTask(with: request)
        wsTask = task
        task.resume()
        wsConnected = true

        receiveTask = Task { [weak self] in
            await self?.receiveLoop(task)
        }
        heartbeatTask = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 30_000_000_000)
                guard !Task.isCancelled, let self else { return }
                try? await self.wsTask?.send(.string("{\"type\":\"ping\"}"))
            }
        }
    }

    private func receiveLoop(_ task: URLSessionWebSocketTask) async {
        while !Task.isCancelled {
            do {
                let message = try await task.receive()
                switch message {
                case .string(let text):
                    handleWS(text)
                case .data(let data):
                    if let text = String(data: data, encoding: .utf8) {
                        handleWS(text)
                    }
                @unknown default:
                    break
                }
            } catch {
                socketDown(task)
                return
            }
        }
    }

    private func handleWS(_ text: String) {
        guard let data = text.data(using: .utf8),
              let object = try? JSONSerialization.jsonObject(with: data),
              let root = object as? [String: Any],
              let type = root["type"] as? String else { return }
        let payload = root["data"]

        switch type {
        case "message":
            guard let payload,
                  JSONSerialization.isValidJSONObject(payload),
                  let json = try? JSONSerialization.data(withJSONObject: payload),
                  let message = try? JSONDecoder().decode(Message.self, from: json) else { return }
            receiveMessage(message, fromMe: message.senderUID == user?.uid)

        case "conversation", "conversation_updated":
            Task { await self.refreshConversations() }

        case "friend_accepted":
            Task {
                await self.refreshConversations()
                await self.refreshFriends()
                await self.refreshRequests()
            }

        case "friend_request":
            Task { await self.refreshRequests() }

        case "typing":
            guard let object = payload as? [String: Any],
                  let conversationID = (object["conversation_id"] as? NSNumber)?.int64Value,
                  let senderUID = (object["user_uid"] as? NSNumber)?.intValue,
                  active?.id == conversationID,
                  senderUID != user?.uid else { return }
            typingUsers.insert(senderUID)
            typingTasks[senderUID]?.cancel()
            typingTasks[senderUID] = Task { [weak self] in
                try? await Task.sleep(nanoseconds: 3_500_000_000)
                guard !Task.isCancelled, let self else { return }
                self.typingUsers.remove(senderUID)
                self.typingTasks.removeValue(forKey: senderUID)
            }

        default:
            break
        }
    }

    private func socketDown(_ task: URLSessionWebSocketTask) {
        if wsTask === task {
            wsTask = nil
        }
        wsConnected = false
        heartbeatTask?.cancel()
        heartbeatTask = nil
        receiveTask = nil

        guard !manualClose, user != nil else { return }
        guard reconnectTask == nil else { return }
        reconnectTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 3_000_000_000)
            guard !Task.isCancelled, let self else { return }
            self.reconnectTask = nil
            self.connectWS()
        }
    }

    private func disconnectWS() {
        manualClose = true
        heartbeatTask?.cancel()
        heartbeatTask = nil
        reconnectTask?.cancel()
        reconnectTask = nil
        receiveTask = nil
        typingTasks.values.forEach { $0.cancel() }
        typingTasks.removeAll()
        wsTask?.cancel(with: .normalClosure, reason: nil)
        wsTask = nil
        wsConnected = false
    }

    private func present(_ error: Error) {
        if error is CancellationError { return }
        if let api = error as? APIError {
            if api.status == 401, user != nil {
                clearLocalSession()
                return
            }
            self.error = api.message
            return
        }
        self.error = friendly(error)
    }

    private func friendly(_ error: Error) -> String {
        if let urlError = error as? URLError {
            switch urlError.code {
            case .notConnectedToInternet:
                return "网络连接失败，请检查网络"
            case .timedOut:
                return "连接超时，请稍后重试"
            case .cannotFindHost, .cannotConnectToHost:
                return "无法连接服务器"
            default:
                break
            }
        }
        return error.localizedDescription
    }
}