import SwiftUI
import UIKit

struct LoginView: View {
    @EnvironmentObject private var store: MMStore
    @State private var registerMode = false
    @State private var account = ""
    @State private var password = ""
    @State private var nickname = ""
    @State private var confirm = ""
    @State private var showPassword = false
    @State private var localError: String?

    private var message: String? { localError ?? store.error }

    var body: some View {
        ZStack {
            MMTheme.brandGradient.ignoresSafeArea()

            Circle()
                .fill(Color.white.opacity(0.07))
                .frame(width: 280, height: 280)
                .offset(x: 150, y: -300)
            Circle()
                .fill(Color.white.opacity(0.05))
                .frame(width: 200, height: 200)
                .offset(x: -160, y: 340)

            ScrollView {
                VStack(spacing: 0) {
                    logo
                    Text("让沟通更简单")
                        .font(.system(size: 26, weight: .bold))
                        .foregroundColor(.white)
                        .padding(.top, 18)
                    Text("安全、即时、跨平台的聊天体验")
                        .font(.system(size: 13))
                        .foregroundColor(.white.opacity(0.82))
                        .padding(.top, 6)

                    card
                        .padding(.top, 28)

                    Text("MM · 安全即时通讯")
                        .font(.system(size: 11.5))
                        .foregroundColor(.white.opacity(0.7))
                        .padding(.top, 22)
                }
                .padding(.horizontal, 24)
                .padding(.top, 44)
                .padding(.bottom, 32)
                .frame(maxWidth: 520)
                .frame(maxWidth: .infinity)
            }
            .scrollDismissesKeyboard(.interactively)
        }
    }

    private var logo: some View {
        Text("MM")
            .font(.system(size: 40, weight: .black))
            .foregroundColor(.white)
            .padding(.horizontal, 26)
            .padding(.vertical, 10)
            .background(Color.white.opacity(0.16))
            .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
    }

    private var card: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 4) {
                authTab("登录", selected: !registerMode) {
                    registerMode = false
                    localError = nil
                    store.clearError()
                }
                authTab("注册", selected: registerMode) {
                    registerMode = true
                    localError = nil
                    store.clearError()
                }
            }
            .padding(4)
            .background(Color(uiColor: .systemGray6))
            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

            Text(registerMode ? "创建新账号" : "欢迎回来")
                .font(.system(size: 21, weight: .bold))
                .padding(.top, 20)
            Text(registerMode ? "注册后自动分配连续用户 ID" : "使用用户名或用户 ID 登录")
                .font(.system(size: 12.5))
                .foregroundColor(MMTheme.textSecondary)
                .padding(.top, 4)

            if registerMode {
                field(icon: "person.text.rectangle", placeholder: "昵称") {
                    TextField("昵称", text: $nickname)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .submitLabel(.next)
                }
                .padding(.top, 16)
            }

            field(icon: "at", placeholder: registerMode ? "用户名" : "账号 / 用户 ID") {
                TextField(registerMode ? "用户名" : "账号 / 用户 ID", text: $account)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .keyboardType(.asciiCapable)
                    .submitLabel(.next)
            }
            .padding(.top, registerMode ? 12 : 18)

            passwordField
                .padding(.top, 12)

            if registerMode {
                field(icon: "lock", placeholder: "确认密码") {
                    Group {
                        if showPassword {
                            TextField("确认密码", text: $confirm)
                        } else {
                            SecureField("确认密码", text: $confirm)
                        }
                    }
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .submitLabel(.done)
                    .onSubmit(submit)
                }
                .padding(.top, 12)
            }

            if let message, !message.isEmpty {
                Text(message)
                    .font(.system(size: 12.5))
                    .foregroundColor(.red)
                    .padding(.top, 12)
            }

            Button(action: submit) {
                HStack(spacing: 10) {
                    if store.authBusy {
                        ProgressView()
                            .tint(.white)
                        Text("请稍候…")
                    } else {
                        Text(registerMode ? "立即注册" : "进入聊天")
                    }
                }
                .font(.system(size: 15, weight: .semibold))
                .foregroundColor(.white)
                .frame(maxWidth: .infinity)
                .frame(height: 52)
                .background(MMTheme.brandGradient)
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            }
            .disabled(store.authBusy)
            .padding(.top, 20)

            if !registerMode {
                Button {
                    registerMode = true
                    localError = nil
                    store.clearError()
                } label: {
                    Text("还没有账号？立即注册")
                        .font(.system(size: 12.5))
                        .foregroundColor(MMTheme.indigo)
                        .frame(maxWidth: .infinity)
                        .padding(.top, 12)
                }
            }
        }
        .padding(22)
        .background(Color(uiColor: .systemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 28, style: .continuous))
        .shadow(color: Color.black.opacity(0.16), radius: 24, x: 0, y: 12)
    }

    private var passwordField: some View {
        field(icon: "lock", placeholder: "密码") {
            HStack(spacing: 8) {
                Group {
                    if showPassword {
                        TextField("密码", text: $password)
                    } else {
                        SecureField("密码", text: $password)
                    }
                }
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .textContentType(registerMode ? .newPassword : .password)
                .submitLabel(registerMode ? .next : .done)
                .onSubmit(submit)

                Button {
                    showPassword.toggle()
                } label: {
                    Image(systemName: showPassword ? "eye.slash" : "eye")
                        .font(.system(size: 15))
                        .foregroundColor(.secondary)
                }
            }
        }
    }

    private func field<Content: View>(
        icon: String,
        placeholder: String,
        @ViewBuilder content: () -> Content
    ) -> some View {
        HStack(spacing: 10) {
            Image(systemName: icon)
                .font(.system(size: 15, weight: .medium))
                .foregroundColor(MMTheme.indigo)
                .frame(width: 20)
            content()
                .font(.system(size: 14))
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 13)
        .background(Color(uiColor: .systemGray6))
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 14, style: .continuous)
                .stroke(Color.black.opacity(0.04), lineWidth: 1)
        )
    }

    private func authTab(_ title: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.system(size: 13.5, weight: selected ? .semibold : .regular))
                .foregroundColor(selected ? MMTheme.indigo : MMTheme.textSecondary)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 9)
                .background(selected ? Color(uiColor: .systemBackground) : Color.clear)
                .clipShape(RoundedRectangle(cornerRadius: 9, style: .continuous))
        }
        .buttonStyle(.plain)
    }

    private func submit() {
        localError = nil
        store.clearError()
        let trimmed = account.trimmingCharacters(in: .whitespacesAndNewlines)

        if registerMode {
            if trimmed.range(of: "^[a-zA-Z0-9_]{3,32}$", options: .regularExpression) == nil {
                localError = "用户名需为 3-32 位字母、数字或下划线"
                return
            }
            if password.count < 6 {
                localError = "密码至少 6 位"
                return
            }
            if password != confirm {
                localError = "两次输入的密码不一致"
                return
            }
            let displayName = nickname.trimmingCharacters(in: .whitespacesAndNewlines)
            Task {
                await store.register(
                    username: trimmed,
                    password: password,
                    nickname: displayName.isEmpty ? trimmed : displayName
                )
            }
        } else {
            if trimmed.isEmpty || password.isEmpty {
                localError = "请输入账号和密码"
                return
            }
            Task {
                await store.login(account: trimmed, password: password)
            }
        }
    }
}