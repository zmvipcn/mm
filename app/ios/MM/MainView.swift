import SwiftUI
import UIKit

struct MainView: View {
    @EnvironmentObject private var store: MMStore
    @State private var tab = 0
    @State private var showNewChat = false
    @State private var showAddFriend = false
    @State private var showEditProfile = false
    @State private var showWallet = false
    @State private var showLogout = false

    private var unread: Int {
        store.conversations.reduce(0) { $0 + $1.unreadCount }
    }

    var body: some View {
        VStack(spacing: 0) {
            header

            if let error = store.error {
                ErrorBanner(message: error) {
                    store.clearError()
                }
            }

            ZStack(alignment: .bottomTrailing) {
                content
                if tab != 2 {
                    floatingButton
                        .padding(.trailing, 20)
                        .padding(.bottom, 16)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)

            bottomBar
        }
        .background(MMTheme.background.ignoresSafeArea())
        .sheet(isPresented: $showNewChat) {
            UserSearchSheet(isFriendMode: false)
                .environmentObject(store)
        }
        .sheet(isPresented: $showAddFriend) {
            UserSearchSheet(isFriendMode: true)
                .environmentObject(store)
        }
        .sheet(isPresented: $showEditProfile) {
            EditProfileSheet()
                .environmentObject(store)
        }
        .sheet(isPresented: $showWallet) {
            WalletView()
                .environmentObject(store)
        }
        .alert("退出登录", isPresented: $showLogout) {
            Button("取消", role: .cancel) {}
            Button("退出", role: .destructive) {
                Task { await store.logout() }
            }
        } message: {
            Text("退出后需要重新输入账号和密码。")
        }
    }

    @ViewBuilder
    private var header: some View {
        switch tab {
        case 0:
            GradientHeader(
                "消息",
                subtitle: unread > 0 ? "\(unread) 条未读消息" : "保持联系，随时畅聊"
            ) {
                Button {
                    Task { await store.refreshConversations() }
                } label: {
                    Image(systemName: "arrow.clockwise")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(width: 38, height: 38)
                }
            }
        case 1:
            GradientHeader(
                "通讯录",
                subtitle: "\(store.friends.count) 位好友 · \(store.requests.count) 条新申请"
            ) {
                Button {
                    showAddFriend = true
                } label: {
                    Image(systemName: "person.badge.plus")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(width: 38, height: 38)
                }
            }
        default:
            GradientHeader("我的", subtitle: "账号与个性资料") {
                Button {
                    Task {
                        await store.refreshFriends()
                        await store.refreshConversations()
                    }
                } label: {
                    Image(systemName: "arrow.clockwise")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundColor(.white)
                        .frame(width: 38, height: 38)
                }
            }
        }
    }

    @ViewBuilder
    private var content: some View {
        switch tab {
        case 0:
            ConversationsTab()
        case 1:
            ContactsTab()
        default:
            ProfileTab(
                onEdit: { showEditProfile = true },
                onWallet: { showWallet = true },
                onLogout: { showLogout = true }
            )
        }
    }

    private var floatingButton: some View {
        Button {
            if tab == 0 {
                showNewChat = true
            } else {
                showAddFriend = true
            }
        } label: {
            Image(systemName: tab == 0 ? "plus" : "person.badge.plus")
                .font(.system(size: 22, weight: .semibold))
                .foregroundColor(.white)
                .frame(width: 54, height: 54)
                .background(MMTheme.brandGradient)
                .clipShape(Circle())
                .shadow(color: MMTheme.indigo.opacity(0.35), radius: 12, x: 0, y: 6)
        }
    }

    private var bottomBar: some View {
        HStack(spacing: 0) {
            bottomItem(index: 0, title: "消息", icon: "bubble.left.and.bubble.right.fill", badge: unread)
            bottomItem(index: 1, title: "通讯录", icon: "person.2.fill", badge: store.requests.count)
            bottomItem(index: 2, title: "我的", icon: "person.crop.circle.fill", badge: 0)
        }
        .padding(.top, 8)
        .padding(.bottom, 4)
        .background(Color(uiColor: .systemBackground))
        .overlay(alignment: .top) {
            Rectangle()
                .fill(Color.primary.opacity(0.06))
                .frame(height: 0.5)
        }
    }

    private func bottomItem(index: Int, title: String, icon: String, badge: Int) -> some View {
        Button {
            tab = index
        } label: {
            VStack(spacing: 3) {
                ZStack(alignment: .topTrailing) {
                    Image(systemName: icon)
                        .font(.system(size: 21, weight: .medium))
                    if badge > 0 {
                        Text(badge > 99 ? "99+" : "\(badge)")
                            .font(.system(size: 9, weight: .bold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 4)
                            .padding(.vertical, 1)
                            .background(Color.red)
                            .clipShape(Capsule())
                            .offset(x: 12, y: -7)
                    }
                }
                Text(title)
                    .font(.system(size: 10.5, weight: tab == index ? .semibold : .regular))
            }
            .foregroundColor(tab == index ? MMTheme.indigo : MMTheme.textSecondary)
            .frame(maxWidth: .infinity)
        }
        .buttonStyle(.plain)
    }
}

private struct ConversationsTab: View {
    @EnvironmentObject private var store: MMStore

    var body: some View {
        Group {
            if store.conversations.isEmpty {
                EmptyState(
                    icon: "bubble.left.and.bubble.right",
                    title: "还没有会话",
                    subtitle: "点击右下角按钮，搜索用户开始聊天"
                )
            } else {
                ScrollView {
                    LazyVStack(spacing: 0) {
                        ForEach(store.conversations) { conversation in
                            Button {
                                Task { await store.openConversation(conversation) }
                            } label: {
                                ConversationRow(conversation: conversation)
                            }
                            .buttonStyle(.plain)

                            Divider()
                                .padding(.leading, 78)
                                .padding(.trailing, 16)
                        }
                    }
                    .padding(.top, 4)
                    .padding(.bottom, 96)
                }
            }
        }
    }
}

private struct ConversationRow: View {
    let conversation: Conversation

    private var preview: String {
        guard let last = conversation.lastMessage else { return "还没有消息" }
        if conversation.isGroup, let sender = last.senderName, !sender.isEmpty {
            return "\(sender): \(messagePreview(last))"
        }
        return messagePreview(last)
    }

    var body: some View {
        HStack(spacing: 12) {
            AvatarView(
                name: conversation.title,
                avatar: conversation.avatarURL,
                uid: conversation.peer?.uid ?? Int(conversation.id),
                size: 52,
                online: conversation.isOnline
            )
            VStack(spacing: 5) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(conversation.title)
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(.primary)
                        .lineLimit(1)
                    Spacer(minLength: 4)
                    Text(formatListTime(conversation.lastMessage?.createdAt ?? conversation.updatedAt))
                        .font(.system(size: 10.5))
                        .foregroundColor(.secondary)
                }
                HStack(spacing: 8) {
                    Text(preview)
                        .font(.system(size: 12.5))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                    Spacer(minLength: 4)
                    if conversation.unreadCount > 0 {
                        Text(conversation.unreadCount > 99 ? "99+" : "\(conversation.unreadCount)")
                            .font(.system(size: 10, weight: .semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(MMTheme.indigo)
                            .clipShape(Capsule())
                    }
                }
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .contentShape(Rectangle())
    }
}

private struct ContactsTab: View {
    @EnvironmentObject private var store: MMStore

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 0) {
                if !store.requests.isEmpty {
                    SectionTitle(title: "新的朋友", count: store.requests.count)
                    ForEach(store.requests) { request in
                        FriendRequestRow(request: request)
                        Divider()
                            .padding(.leading, 72)
                            .padding(.trailing, 16)
                    }
                    Spacer().frame(height: 8)
                }

                SectionTitle(title: "好友", count: store.friends.count)

                if store.friends.isEmpty {
                    VStack(spacing: 10) {
                        Image(systemName: "person.2")
                            .font(.system(size: 36))
                            .foregroundColor(.secondary)
                        Text("还没有好友，点击右上角添加")
                            .font(.system(size: 13))
                            .foregroundColor(.secondary)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 40)
                } else {
                    ForEach(store.friends) { friend in
                        Button {
                            Task { await store.startDirect(peerUID: friend.uid) }
                        } label: {
                            FriendRow(friend: friend)
                        }
                        .buttonStyle(.plain)
                        Divider()
                            .padding(.leading, 74)
                            .padding(.trailing, 16)
                    }
                }
            }
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
    }
}

private struct FriendRequestRow: View {
    @EnvironmentObject private var store: MMStore
    let request: FriendRequest

    var body: some View {
        let user = request.fromUser
        HStack(spacing: 12) {
            AvatarView(
                name: user?.displayName ?? "用户\(request.fromUID)",
                avatar: user?.avatar,
                uid: request.fromUID,
                size: 44
            )
            VStack(alignment: .leading, spacing: 3) {
                Text(user?.displayName ?? "用户 \(request.fromUID)")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(.primary)
                Text(request.message?.isEmpty == false ? request.message! : "请求添加你为好友")
                    .font(.system(size: 12))
                    .foregroundColor(.secondary)
                    .lineLimit(1)
            }
            Spacer(minLength: 4)
            Button {
                Task { await store.rejectRequest(request) }
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundColor(.secondary)
                    .frame(width: 32, height: 32)
            }
            Button {
                Task { await store.acceptRequest(request) }
            } label: {
                Text("接受")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(MMTheme.indigo)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 7)
                    .background(MMTheme.indigo.opacity(0.12))
                    .clipShape(Capsule())
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
    }
}

private struct FriendRow: View {
    let friend: ContactUser

    var body: some View {
        HStack(spacing: 12) {
            AvatarView(
                name: friend.displayName,
                avatar: friend.avatar,
                uid: friend.uid,
                size: 46,
                online: friend.online
            )
            VStack(alignment: .leading, spacing: 3) {
                Text(friend.displayName)
                    .font(.system(size: 14.5, weight: .medium))
                    .foregroundColor(.primary)
                Text(friend.bio?.isEmpty == false ? friend.bio! : "UID \(friend.uid)")
                    .font(.system(size: 12))
                    .foregroundColor(.secondary)
                    .lineLimit(1)
            }
            Spacer(minLength: 4)
            Image(systemName: "bubble.left")
                .font(.system(size: 17))
                .foregroundColor(MMTheme.indigo)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 11)
        .contentShape(Rectangle())
    }
}

private struct SectionTitle: View {
    let title: String
    let count: Int

    var body: some View {
        HStack(spacing: 6) {
            Text(title)
                .font(.system(size: 13, weight: .semibold))
            if count > 0 {
                LabelChip(text: "\(count)")
            }
            Spacer()
        }
        .padding(.horizontal, 18)
        .padding(.vertical, 10)
    }
}

private struct ProfileTab: View {
    @EnvironmentObject private var store: MMStore
    let onEdit: () -> Void
    let onWallet: () -> Void
    let onLogout: () -> Void

    var body: some View {
        Group {
            if let me = store.user {
                ScrollView {
                    VStack(spacing: 16) {
                        profileCard(me)
                        settingsCard
                        Text("MM · 安全即时通讯")
                            .font(.system(size: 11))
                            .foregroundColor(.secondary)
                            .padding(.top, 8)
                    }
                    .padding(16)
                    .padding(.bottom, 40)
                }
            } else {
                EmptyState(icon: "person.crop.circle", title: "账号信息加载中")
            }
        }
    }

    private func profileCard(_ me: User) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 16) {
                AvatarView(
                    name: me.displayName,
                    avatar: me.avatar,
                    uid: me.uid,
                    size: 74
                )
                VStack(alignment: .leading, spacing: 4) {
                    Text(me.displayName)
                        .font(.system(size: 20, weight: .bold))
                        .lineLimit(1)
                    Text("@\(me.username) · UID \(me.uid)")
                        .font(.system(size: 12))
                        .foregroundColor(.secondary)
                    HStack(spacing: 6) {
                        LabelChip(text: roleLabel(me.role))
                        LabelChip(text: groupLabel(me.userGroup), tint: MMTheme.violet)
                    }
                    .padding(.top, 4)
                }
                Spacer(minLength: 0)
            }

            Text(me.bio?.isEmpty == false ? me.bio! : "这个人很神秘，什么都没有写。")
                .font(.system(size: 13))
                .foregroundColor(.secondary)

            Button(action: onEdit) {
                HStack(spacing: 6) {
                    Image(systemName: "square.and.pencil")
                    Text("编辑资料")
                }
                .font(.system(size: 13.5, weight: .semibold))
                .foregroundColor(MMTheme.indigo)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 11)
                .background(MMTheme.indigo.opacity(0.1))
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            }
        }
        .padding(20)
        .background(Color(uiColor: .systemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
    }

    private var settingsCard: some View {
        VStack(spacing: 0) {
            profileItem(
                icon: "creditcard",
                title: "M豆钱包",
                subtitle: store.wallet.map { "余额 \($0.balance) M豆 · 转账与账单" } ?? "余额、转账与交易密码"
            ) {
                onWallet()
            }
            Divider().padding(.leading, 52)
            profileItem(icon: "arrow.clockwise", title: "刷新数据", subtitle: "重新加载消息与好友") {
                Task {
                    await store.refreshConversations()
                    await store.refreshFriends()
                    await store.refreshRequests()
                }
            }
            Divider().padding(.leading, 52)
            profileItem(icon: "info.circle", title: "关于 MM", subtitle: "版本 1.0.0") {}
            Divider().padding(.leading, 52)
            profileItem(
                icon: "rectangle.portrait.and.arrow.right",
                title: "退出登录",
                subtitle: "退出当前账号",
                tint: .red,
                action: onLogout
            )
        }
        .background(Color(uiColor: .systemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    private func profileItem(
        icon: String,
        title: String,
        subtitle: String,
        tint: Color = .primary,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: icon)
                    .font(.system(size: 18))
                    .foregroundColor(tint)
                    .frame(width: 22)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.system(size: 14.5))
                        .foregroundColor(tint)
                    Text(subtitle)
                        .font(.system(size: 11.5))
                        .foregroundColor(.secondary)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(.secondary.opacity(0.6))
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}