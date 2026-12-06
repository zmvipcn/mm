import SwiftUI

@main
struct MMApp: App {
    @StateObject private var store = MMStore()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(store)
        }
    }
}

struct RootView: View {
    @EnvironmentObject private var store: MMStore

    var body: some View {
        Group {
            if store.booting {
                SplashView()
            } else if store.user == nil {
                LoginView()
            } else if store.active != nil {
                ChatView()
            } else {
                MainView()
            }
        }
    }
}

private struct SplashView: View {
    var body: some View {
        ZStack {
            MMTheme.brandGradient.ignoresSafeArea()
            VStack(spacing: 24) {
                Text("MM")
                    .font(.system(size: 44, weight: .black))
                    .foregroundColor(.white)
                    .padding(.horizontal, 28)
                    .padding(.vertical, 12)
                    .background(Color.white.opacity(0.16))
                    .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                ProgressView()
                    .tint(.white)
            }
        }
    }
}