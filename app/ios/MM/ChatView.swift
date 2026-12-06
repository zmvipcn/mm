import SwiftUI
import UIKit
import PhotosUI

struct ChatView: View {
    @EnvironmentObject private var store: MMStore
    @State private var text = ""
    @State private var pickerItem: PhotosPickerItem?
    @FocusState private var inputFocused: Bool

    var body: some View {
        if let conversation = store.active {
            VStack(spacing: 0) {
                header(conversation)

                if let error = store.error {
                    ErrorBanner(message: error) {
                        store.clearError()
                    }
                }

                messageArea(conversation)
                inputBar
            }
            .background(MMTheme.background.ignoresSafeArea())
            .onChange(of: pickerItem) { item in
                guard let item else { return }
                Task {
                    defer { pickerItem = nil }
                    guard let jpeg = await loadJPEG(from: item) else { return }
                    let stamp = Int(Date().timeIntervalSince1970)
                    await store.sendImage(data: jpeg, fileName: "image_\(stamp).jpg")
                }
            }
        } else {
            EmptyView()
        }
    }

    private func header(_ conversation: Conversation) -> some View {
        HStack(spacing: 6) {
            Button {
                store.closeConversation()
            } label: {
                Image(systemName: "chevron.left")
                    .font(.system(size: 19, weight: .semibold))
                    .foregroundColor(.white)
                    .frame(width: 38, height: 38)
            }

            AvatarView(
                name: conversation.title,
                avatar: conversation.avatarURL,
                uid: conversation.peer?.uid ?? Int(conversation.id),
                size: 38,
                online: conversation.isOnline
            )
            .padding(.leading, 2)

            VStack(alignment: .leading, spacing: 2) {
                Text(conversation.title)
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundColor(.white)
                    .lineLimit(1)
                Text(subtitle(conversation))
                    .font(.system(size: 11.5))
                    .foregroundColor(.white.opacity(0.8))
            }
            .padding(.leading, 4)

            Spacer()
        }
        .padding(.horizontal, 6)
        .padding(.top, 6)
        .padding(.bottom, 10)
        .background(MMTheme.brandGradient.ignoresSafeArea(edges: .top))
    }

    private func subtitle(_ conversation: Conversation) -> String {
        if !store.typingUsers.isEmpty {
            return "对方正在输入…"
        }
        if conversation.isGroup {
            return "\(conversation.memberCount) 位成员"
        }
        return conversation.isOnline ? "在线" : "离线"
    }

    private func messageArea(_ conversation: Conversation) -> some View {
        ZStack {
            if store.chatLoading {
                ProgressView()
                    .tint(MMTheme.indigo)
            } else if store.messages.isEmpty {
                EmptyState(
                    icon: "bubble.left.and.bubble.right",
                    title: "开始聊天吧",
                    subtitle: "发送第一条消息，打破沉默"
                )
            } else {
                ScrollViewReader { proxy in
                    ScrollView {
                        LazyVStack(spacing: 10) {
                            ForEach(store.messages) { message in
                                MessageBubble(
                                    message: message,
                                    mine: message.senderUID == store.user?.uid,
                                    showSender: conversation.isGroup && message.senderUID != store.user?.uid
                                )
                                .id(message.id)
                            }
                            if !store.typingUsers.isEmpty {
                                HStack {
                                    Text("对方正在输入…")
                                        .font(.system(size: 11.5))
                                        .foregroundColor(.secondary)
                                    Spacer()
                                }
                                .padding(.leading, 8)
                            }
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 14)
                    }
                    .scrollDismissesKeyboard(.interactively)
                    .onAppear {
                        scrollToBottom(proxy)
                    }
                    .onChange(of: store.messages.last?.id) { _ in
                        scrollToBottom(proxy)
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private var inputBar: some View {
        VStack(spacing: 0) {
            Divider()
            HStack(alignment: .bottom, spacing: 8) {
                PhotosPicker(selection: $pickerItem, matching: .images, photoLibrary: .shared()) {
                    Image(systemName: "photo.on.rectangle")
                        .font(.system(size: 21))
                        .foregroundColor(MMTheme.indigo)
                        .frame(width: 36, height: 40)
                }
                .disabled(store.sending)

                TextField("发消息…", text: $text, axis: .vertical)
                    .font(.system(size: 14))
                    .lineLimit(1...4)
                    .padding(.horizontal, 13)
                    .padding(.vertical, 10)
                    .background(Color(uiColor: .systemGray6))
                    .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                    .focused($inputFocused)
                    .onChange(of: text) { _ in
                        store.sendTyping()
                    }

                Button {
                    send()
                } label: {
                    ZStack {
                        Circle()
                            .fill(canSend ? MMTheme.indigo : Color(uiColor: .systemGray5))
                        if store.sending {
                            ProgressView()
                                .tint(MMTheme.indigo)
                                .scaleEffect(0.8)
                        } else {
                            Image(systemName: "arrow.up")
                                .font(.system(size: 18, weight: .bold))
                                .foregroundColor(canSend ? .white : .secondary)
                        }
                    }
                    .frame(width: 42, height: 42)
                }
                .disabled(!canSend)
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 8)
        }
        .background(Color(uiColor: .systemBackground))
    }

    private var canSend: Bool {
        !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && !store.sending
    }

    private func send() {
        let value = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !value.isEmpty, !store.sending else { return }
        text = ""
        inputFocused = false
        Task {
            await store.sendText(value)
        }
    }

    private func scrollToBottom(_ proxy: ScrollViewProxy) {
        guard let id = store.messages.last?.id else { return }
        Task {
            try? await Task.sleep(nanoseconds: 50_000_000)
            withAnimation(.easeOut(duration: 0.2)) {
                proxy.scrollTo(id, anchor: .bottom)
            }
        }
    }
}

private struct MessageBubble: View {
    let message: Message
    let mine: Bool
    let showSender: Bool

    var body: some View {
        HStack(alignment: .top, spacing: 8) {
            if mine { Spacer(minLength: 40) }

            if !mine {
                AvatarView(
                    name: message.senderName ?? "用户\(message.senderUID)",
                    avatar: message.senderAvatar,
                    uid: message.senderUID,
                    size: 34
                )
            }

            VStack(alignment: mine ? .trailing : .leading, spacing: 4) {
                if showSender {
                    Text(message.senderName ?? "用户 \(message.senderUID)")
                        .font(.system(size: 10.5))
                        .foregroundColor(.secondary)
                        .padding(.leading, 4)
                }
                bubble
                Text(formatMessageTime(message.createdAt))
                    .font(.system(size: 9.5))
                    .foregroundColor(.secondary)
                    .padding(.horizontal, 5)
            }
            .frame(maxWidth: 280, alignment: mine ? .trailing : .leading)

            if mine {
                AvatarView(
                    name: message.senderName ?? "我",
                    avatar: message.senderAvatar,
                    uid: message.senderUID,
                    size: 34
                )
            }

            if !mine { Spacer(minLength: 40) }
        }
        .frame(maxWidth: .infinity)
    }

    @ViewBuilder
    private var bubble: some View {
        switch message.type {
        case "image":
            if let url = APIClient.absolute(message.content) {
                AsyncImage(url: url) { phase in
                    switch phase {
                    case .success(let image):
                        image
                            .resizable()
                            .scaledToFill()
                    case .failure:
                        imagePlaceholder
                    default:
                        ZStack {
                            Color(uiColor: .systemGray5)
                            ProgressView()
                        }
                    }
                }
                .frame(width: 220, height: 170)
                .clipped()
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            } else {
                textBubble("[图片]")
            }

        case "file":
            HStack(spacing: 8) {
                Image(systemName: "doc.fill")
                Text(fileName)
                    .font(.system(size: 13))
                    .lineLimit(2)
            }
            .foregroundColor(mine ? .white : .primary)
            .padding(.horizontal, 13)
            .padding(.vertical, 10)
            .background(mine ? MMTheme.indigo : Color(uiColor: .systemBackground))
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))

        default:
            textBubble(message.content)
        }
    }

    private func textBubble(_ value: String) -> some View {
        Text(value)
            .font(.system(size: 14.5))
            .foregroundColor(mine ? .white : .primary)
            .padding(.horizontal, 13)
            .padding(.vertical, 9)
            .background(mine ? MMTheme.indigo : Color(uiColor: .systemBackground))
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }

    private var imagePlaceholder: some View {
        ZStack {
            Color(uiColor: .systemGray5)
            Image(systemName: "photo")
                .font(.system(size: 28))
                .foregroundColor(.secondary)
        }
    }

    private var fileName: String {
        if let name = message.content.split(separator: "/").last, !name.isEmpty {
            return String(name)
        }
        return "文件"
    }
}