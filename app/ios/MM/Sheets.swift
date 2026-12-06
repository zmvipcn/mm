import SwiftUI
import UIKit
import PhotosUI

struct UserSearchSheet: View {
    @EnvironmentObject private var store: MMStore
    @Environment(\.dismiss) private var dismiss
    let isFriendMode: Bool

    @State private var query = ""
    @State private var sent: Set<Int> = []

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                HStack(spacing: 8) {
                    Image(systemName: "magnifyingglass")
                        .foregroundColor(.secondary)
                    TextField("用户名 / 昵称 / UID", text: $query)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .submitLabel(.search)
                    if !query.isEmpty {
                        Button {
                            query = ""
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundColor(.secondary)
                        }
                    }
                }
                .font(.system(size: 14))
                .padding(.horizontal, 13)
                .padding(.vertical, 11)
                .background(Color(uiColor: .systemGray6))
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                .padding(.horizontal, 16)
                .padding(.top, 8)

                if store.searchBusy {
                    ProgressView()
                        .padding(.top, 14)
                }

                ScrollView {
                    LazyVStack(spacing: 0) {
                        if query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            hint("输入用户名、昵称或 UID 搜索")
                        } else if store.searchResults.isEmpty, !store.searchBusy {
                            hint("未找到匹配的用户")
                        } else {
                            ForEach(store.searchResults) { user in
                                resultRow(user)
                                Divider()
                                    .padding(.leading, 70)
                                    .padding(.trailing, 16)
                            }
                        }
                    }
                    .padding(.top, 10)
                }
            }
            .background(MMTheme.background)
            .navigationTitle(isFriendMode ? "添加好友" : "发起聊天")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { dismiss() }
                }
            }
        }
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .task(id: query) {
            let keyword = query.trimmingCharacters(in: .whitespacesAndNewlines)
            if keyword.isEmpty {
                store.clearSearch()
                return
            }
            try? await Task.sleep(nanoseconds: 300_000_000)
            if Task.isCancelled { return }
            await store.searchUsers(keyword)
        }
        .onDisappear {
            store.clearSearch()
        }
    }

    private func hint(_ text: String) -> some View {
        Text(text)
            .font(.system(size: 13))
            .foregroundColor(.secondary)
            .frame(maxWidth: .infinity)
            .padding(.top, 46)
    }

    private func resultRow(_ user: ContactUser) -> some View {
        let alreadySent = sent.contains(user.uid)
        return HStack(spacing: 11) {
            AvatarView(
                name: user.displayName,
                avatar: user.avatar,
                uid: user.uid,
                size: 44,
                online: user.online
            )
            VStack(alignment: .leading, spacing: 3) {
                Text(user.displayName)
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(.primary)
                Text("UID \(user.uid) · @\(user.username)")
                    .font(.system(size: 11.5))
                    .foregroundColor(.secondary)
            }
            Spacer(minLength: 4)
            Button {
                select(user)
            } label: {
                Text(alreadySent ? "已添加" : (isFriendMode ? "添加" : "发消息"))
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(alreadySent ? Color.secondary : Color.white)
                    .padding(.horizontal, 13)
                    .padding(.vertical, 7)
                    .background(alreadySent ? Color(uiColor: .systemGray5) : MMTheme.indigo)
                    .clipShape(Capsule())
            }
            .disabled(alreadySent)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 9)
    }

    private func select(_ user: ContactUser) {
        if isFriendMode {
            guard !sent.contains(user.uid) else { return }
            sent.insert(user.uid)
            Task {
                await store.addFriend(uid: user.uid, message: "你好，我想加你为好友")
            }
        } else {
            Task {
                await store.startDirect(peerUID: user.uid)
                dismiss()
            }
        }
    }
}

struct EditProfileSheet: View {
    @EnvironmentObject private var store: MMStore
    @Environment(\.dismiss) private var dismiss

    @State private var nickname = ""
    @State private var bio = ""
    @State private var avatar = ""
    @State private var pickerItem: PhotosPickerItem?
    @State private var saving = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 18) {
                    HStack(spacing: 16) {
                        AvatarView(
                            name: nickname.isEmpty ? (store.user?.displayName ?? "我") : nickname,
                            avatar: avatar,
                            uid: store.user?.uid ?? 0,
                            size: 72
                        )
                        VStack(alignment: .leading, spacing: 5) {
                            Text("头像")
                                .font(.system(size: 13, weight: .medium))
                            Text("从相册选择并自动上传")
                                .font(.system(size: 11.5))
                                .foregroundColor(.secondary)
                            PhotosPicker(selection: $pickerItem, matching: .images, photoLibrary: .shared()) {
                                HStack(spacing: 6) {
                                    if store.avatarBusy {
                                        ProgressView()
                                            .scaleEffect(0.8)
                                    }
                                    Text(store.avatarBusy ? "上传中…" : "更换头像")
                                        .font(.system(size: 13, weight: .semibold))
                                        .foregroundColor(MMTheme.indigo)
                                }
                            }
                            .disabled(store.avatarBusy)
                        }
                        Spacer(minLength: 0)
                    }
                    .padding(16)
                    .background(Color(uiColor: .systemBackground))
                    .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))

                    VStack(alignment: .leading, spacing: 8) {
                        Text("昵称")
                            .font(.system(size: 12.5, weight: .medium))
                            .foregroundColor(.secondary)
                        TextField("昵称", text: $nickname)
                            .font(.system(size: 14))
                            .padding(.horizontal, 13)
                            .padding(.vertical, 12)
                            .background(Color(uiColor: .systemGray6))
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                        Text("个性签名")
                            .font(.system(size: 12.5, weight: .medium))
                            .foregroundColor(.secondary)
                            .padding(.top, 6)
                        TextField("介绍一下自己", text: $bio, axis: .vertical)
                            .font(.system(size: 14))
                            .lineLimit(2...4)
                            .padding(.horizontal, 13)
                            .padding(.vertical, 12)
                            .background(Color(uiColor: .systemGray6))
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }

                    if let me = store.user {
                        Text("UID \(me.uid) · @\(me.username)")
                            .font(.system(size: 11.5))
                            .foregroundColor(.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }

                    if let error = store.error {
                        Text(error)
                            .font(.system(size: 12.5))
                            .foregroundColor(.red)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
                .padding(16)
            }
            .background(MMTheme.background)
            .navigationTitle("编辑资料")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(saving ? "保存中…" : "保存") {
                        save()
                    }
                    .disabled(saving || nickname.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
        }
        .presentationDetents([.medium, .large])
        .onAppear {
            if let me = store.user {
                nickname = me.nickname ?? ""
                bio = me.bio ?? ""
                avatar = me.avatar ?? ""
            }
        }
        .onChange(of: pickerItem) { item in
            guard let item else { return }
            Task {
                guard let jpeg = await loadJPEG(from: item) else { return }
                let stamp = Int(Date().timeIntervalSince1970)
                await store.uploadAvatar(data: jpeg, fileName: "avatar_\(stamp).jpg")
            }
        }
        .onChange(of: store.user?.avatar) { value in
            if let value, !value.isEmpty {
                avatar = value
            }
        }
    }

    private func save() {
        saving = true
        Task {
            let ok = await store.saveProfile(nickname: nickname, avatar: avatar, bio: bio)
            saving = false
            if ok {
                dismiss()
            }
        }
    }
}