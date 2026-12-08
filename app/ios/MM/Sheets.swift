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
// MARK: - M豆钱包

private func formatCoin(_ value: Int64) -> String {
    let formatter = NumberFormatter()
    formatter.numberStyle = .decimal
    formatter.groupingSeparator = ","
    return formatter.string(from: NSNumber(value: value)) ?? "\(value)"
}

struct WalletView: View {
    @EnvironmentObject private var store: MMStore
    @Environment(\.dismiss) private var dismiss
    @State private var showTransfer = false
    @State private var showTradePassword = false

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    balanceCard
                    HStack {
                        Text("账单明细")
                            .font(.system(size: 15, weight: .bold))
                        Spacer()
                        Text("\(store.walletTotal) 条")
                            .font(.system(size: 11))
                            .foregroundColor(.secondary)
                    }
                    .padding(.top, 2)

                    if store.walletTransactions.isEmpty {
                        EmptyState(
                            icon: store.walletLoading ? "arrow.clockwise" : "creditcard",
                            title: store.walletLoading ? "正在加载账单…" : "暂无账单记录"
                        )
                        .frame(height: 200)
                    } else {
                        LazyVStack(spacing: 8) {
                            ForEach(store.walletTransactions) { item in
                                transactionRow(item)
                            }
                            if store.walletTransactions.count < store.walletTotal {
                                Button {
                                    Task { await store.loadMoreWallet() }
                                } label: {
                                    Text(store.walletLoading ? "加载中…" : "加载更多")
                                        .font(.system(size: 12.5))
                                        .foregroundColor(MMTheme.indigo)
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 12)
                                }
                                .disabled(store.walletLoading)
                            }
                        }
                    }

                    Text("MM · M豆为站内虚拟积分，不可兑换现金")
                        .font(.system(size: 10.5))
                        .foregroundColor(.secondary)
                        .padding(.top, 8)
                }
                .padding(16)
            }
            .background(MMTheme.background)
            .navigationTitle("M豆钱包")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("关闭") { dismiss() }
                }
            }
            .task { await store.refreshWallet() }
            .sheet(isPresented: $showTransfer) {
                TransferSheet().environmentObject(store)
            }
            .sheet(isPresented: $showTradePassword) {
                TradePasswordSheet().environmentObject(store)
            }
        }
    }

    private var balanceCard: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 8) {
                Text("我的 M豆")
                    .font(.system(size: 13))
                    .foregroundColor(.white.opacity(0.86))
                Text(store.wallet?.tradePasswordSet == true ? "交易密码已设置" : "未设置交易密码")
                    .font(.system(size: 10.5, weight: .medium))
                    .foregroundColor(.white)
                    .padding(.horizontal, 9)
                    .padding(.vertical, 3)
                    .background(.white.opacity(0.22))
                    .clipShape(Capsule())
                Spacer()
            }
            HStack(alignment: .lastTextBaseline, spacing: 8) {
                Text(formatCoin(store.wallet?.balance ?? 0))
                    .font(.system(size: 42, weight: .heavy))
                    .foregroundColor(.white)
                Text("M豆")
                    .font(.system(size: 14))
                    .foregroundColor(.white.opacity(0.85))
            }
            HStack(spacing: 10) {
                Button {
                    showTransfer = true
                } label: {
                    actionLabel("转账", icon: "paperplane.fill", filled: true)
                }
                Button {
                    showTradePassword = true
                } label: {
                    actionLabel(
                        store.wallet?.tradePasswordSet == true ? "修改交易密码" : "设置交易密码",
                        icon: "lock.fill",
                        filled: false
                    )
                }
            }
        }
        .padding(22)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            LinearGradient(
                colors: [Color(hex: 0x4F46E5), Color(hex: 0x7C3AED), Color(hex: 0xC026D3)],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
        .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
    }

    private func actionLabel(_ title: String, icon: String, filled: Bool) -> some View {
        HStack(spacing: 6) {
            Image(systemName: icon)
                .font(.system(size: 12, weight: .semibold))
            Text(title)
                .font(.system(size: 12.5, weight: filled ? .semibold : .medium))
        }
        .foregroundColor(filled ? MMTheme.indigo : .white)
        .padding(.horizontal, 14)
        .padding(.vertical, 9)
        .background(filled ? Color.white : Color.white.opacity(0.16))
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    private func transactionRow(_ item: WalletTransaction) -> some View {
        let incoming = item.amount >= 0
        return HStack(spacing: 12) {
            Image(systemName: incoming ? "arrow.down" : "arrow.up")
                .font(.system(size: 16, weight: .bold))
                .foregroundColor(incoming ? Color(hex: 0x059669) : Color(hex: 0xDC2626))
                .frame(width: 42, height: 42)
                .background(incoming ? Color(hex: 0xECFDF5) : Color(hex: 0xFEF2F2))
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            VStack(alignment: .leading, spacing: 2) {
                Text(item.title)
                    .font(.system(size: 13.5, weight: .semibold))
                    .lineLimit(1)
                Text(item.remark.isEmpty ? item.typeText : item.remark)
                    .font(.system(size: 12))
                    .foregroundColor(.secondary)
                    .lineLimit(1)
                Text("\(formatMessageTime(item.createdAt)) · 余额 \(formatCoin(item.balanceAfter))")
                    .font(.system(size: 10.5))
                    .foregroundColor(.secondary.opacity(0.8))
            }
            Spacer(minLength: 4)
            Text("\(incoming ? "+" : "-")\(formatCoin(abs(item.amount)))")
                .font(.system(size: 14.5, weight: .bold))
                .foregroundColor(incoming ? Color(hex: 0x059669) : Color(hex: 0xDC2626))
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(Color(uiColor: .systemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

struct TransferSheet: View {
    @EnvironmentObject private var store: MMStore
    @Environment(\.dismiss) private var dismiss

    @State private var query = ""
    @State private var selected: ContactUser?
    @State private var amount = "100"
    @State private var remark = ""
    @State private var password = ""
    @State private var busy = false
    @State private var errorText: String?

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    if let selected {
                        HStack(spacing: 10) {
                            AvatarView(name: selected.displayName, avatar: selected.avatar, uid: selected.uid, size: 42)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(selected.displayName)
                                    .font(.system(size: 14, weight: .semibold))
                                Text("UID \(selected.uid) · @\(selected.username)")
                                    .font(.system(size: 11))
                                    .foregroundColor(.secondary)
                            }
                            Spacer()
                            Button("更换") {
                                self.selected = nil
                                query = ""
                            }
                            .font(.system(size: 12))
                        }
                        .padding(12)
                        .background(Color(uiColor: .systemGray6))
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                        field("转账数量（M豆）", text: $amount, keyboard: .numberPad)
                        field("备注（选填）", text: $remark)
                        SecureField("交易密码（6 位数字）", text: $password)
                            .keyboardType(.numberPad)
                            .textContentType(.password)
                            .padding(13)
                            .background(Color(uiColor: .systemGray6))
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .onChange(of: password) { value in
                                password = String(value.filter { $0.isNumber }.prefix(6))
                            }
                        if store.wallet?.tradePasswordSet != true {
                            Text("还没有设置交易密码，请先关闭本页在钱包中设置。")
                                .font(.system(size: 11.5))
                                .foregroundColor(.red)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                    } else {
                        HStack(spacing: 8) {
                            Image(systemName: "magnifyingglass")
                                .foregroundColor(.secondary)
                            TextField("搜索用户名 / 昵称 / UID", text: $query)
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                        }
                        .font(.system(size: 14))
                        .padding(12)
                        .background(Color(uiColor: .systemGray6))
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                        if store.searchBusy {
                            ProgressView().padding(.top, 8)
                        }
                        ForEach(store.searchResults.filter { $0.uid != store.user?.uid }) { user in
                            Button {
                                selected = user
                                store.clearSearch()
                            } label: {
                                HStack(spacing: 10) {
                                    AvatarView(name: user.displayName, avatar: user.avatar, uid: user.uid, size: 38)
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(user.displayName)
                                            .font(.system(size: 13.5, weight: .medium))
                                            .foregroundColor(.primary)
                                        Text("UID \(user.uid) · @\(user.username)")
                                            .font(.system(size: 11))
                                            .foregroundColor(.secondary)
                                    }
                                    Spacer()
                                    Text("选择")
                                        .font(.system(size: 12))
                                        .foregroundColor(MMTheme.indigo)
                                }
                                .padding(.vertical, 6)
                            }
                            .buttonStyle(.plain)
                        }
                    }

                    if let errorText {
                        Text(errorText)
                            .font(.system(size: 12))
                            .foregroundColor(.red)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }

                    if selected != nil {
                        Button {
                            submit()
                        } label: {
                            HStack(spacing: 8) {
                                if busy { ProgressView().tint(.white) }
                                Text(busy ? "处理中…" : "确认转账")
                                    .font(.system(size: 14, weight: .semibold))
                            }
                            .foregroundColor(.white)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 13)
                            .background(canSubmit ? MMTheme.indigo : Color.gray.opacity(0.4))
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }
                        .disabled(!canSubmit || busy)
                    }
                }
                .padding(16)
            }
            .background(MMTheme.background)
            .navigationTitle("M豆转账")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
            }
            .task(id: query) {
                let keyword = query.trimmingCharacters(in: .whitespacesAndNewlines)
                if keyword.isEmpty {
                    store.clearSearch()
                    return
                }
                try? await Task.sleep(nanoseconds: 300_000_000)
                guard !Task.isCancelled else { return }
                await store.searchUsers(keyword)
            }
        }
    }

    private var canSubmit: Bool {
        selected != nil
            && (Int64(amount) ?? 0) > 0
            && password.count == 6
            && store.wallet?.tradePasswordSet == true
    }

    private func field(_ placeholder: String, text: Binding<String>, keyboard: UIKeyboardType = .default) -> some View {
        TextField(placeholder, text: text)
            .keyboardType(keyboard)
            .padding(13)
            .background(Color(uiColor: .systemGray6))
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    private func submit() {
        guard let target = selected, let value = Int64(amount), value > 0 else { return }
        busy = true
        errorText = nil
        Task {
            defer { busy = false }
            do {
                _ = try await store.transfer(
                    toUID: target.uid,
                    amount: value,
                    password: password,
                    remark: remark
                )
                dismiss()
            } catch {
                errorText = (error as? APIError)?.message ?? error.localizedDescription
            }
        }
    }
}

struct TradePasswordSheet: View {
    @EnvironmentObject private var store: MMStore
    @Environment(\.dismiss) private var dismiss

    @State private var oldPassword = ""
    @State private var newPassword = ""
    @State private var confirm = ""
    @State private var busy = false
    @State private var errorText: String?

    private var hasPassword: Bool { store.wallet?.tradePasswordSet == true }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 14) {
                    Text("交易密码为 6 位数字，用于转账等资金操作，请勿与登录密码相同。")
                        .font(.system(size: 12))
                        .foregroundColor(.secondary)
                        .frame(maxWidth: .infinity, alignment: .leading)

                    if hasPassword {
                        secureField("原交易密码", text: $oldPassword)
                    }
                    secureField("新交易密码", text: $newPassword)
                    secureField("确认新交易密码", text: $confirm)

                    if let errorText {
                        Text(errorText)
                            .font(.system(size: 12))
                            .foregroundColor(.red)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }

                    Button {
                        submit()
                    } label: {
                        HStack(spacing: 8) {
                            if busy { ProgressView().tint(.white) }
                            Text(busy ? "处理中…" : "确定")
                                .font(.system(size: 14, weight: .semibold))
                        }
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 13)
                        .background(MMTheme.indigo)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                    .disabled(busy)
                }
                .padding(16)
            }
            .background(MMTheme.background)
            .navigationTitle(hasPassword ? "修改交易密码" : "设置交易密码")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
            }
        }
    }

    private func secureField(_ placeholder: String, text: Binding<String>) -> some View {
        SecureField(placeholder, text: text)
            .keyboardType(.numberPad)
            .textContentType(.password)
            .padding(13)
            .background(Color(uiColor: .systemGray6))
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
            .onChange(of: text.wrappedValue) { value in
                text.wrappedValue = String(value.filter { $0.isNumber }.prefix(6))
            }
    }

    private func submit() {
        errorText = nil
        guard newPassword.count == 6 else {
            errorText = "交易密码需为 6 位数字"
            return
        }
        guard newPassword == confirm else {
            errorText = "两次输入的交易密码不一致"
            return
        }
        guard !hasPassword || oldPassword.count == 6 else {
            errorText = "请输入原交易密码"
            return
        }
        busy = true
        Task {
            defer { busy = false }
            do {
                try await store.setTradePassword(
                    newPassword: newPassword,
                    oldPassword: hasPassword ? oldPassword : ""
                )
                dismiss()
            } catch {
                errorText = (error as? APIError)?.message ?? error.localizedDescription
            }
        }
    }
}
