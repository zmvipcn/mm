import SwiftUI
import UIKit

enum MMTheme {
    static let indigo = Color(hex: 0x4F46E5)
    static let indigoLight = Color(hex: 0x6366F1)
    static let violet = Color(hex: 0x8B5CF6)
    static let violetLight = Color(hex: 0xA78BFA)
    static let green = Color(hex: 0x22C55E)
    static let background = Color(uiColor: .systemGroupedBackground)
    static let surface = Color(uiColor: .secondarySystemGroupedBackground)
    static let textSecondary = Color(uiColor: .secondaryLabel)

    static let brandGradient = LinearGradient(
        colors: [indigoLight, violet],
        startPoint: .topLeading,
        endPoint: .bottomTrailing
    )

    static let softGradient = LinearGradient(
        colors: [Color(hex: 0xEEF0FF), Color(hex: 0xF8EEFF)],
        startPoint: .topLeading,
        endPoint: .bottomTrailing
    )
}

extension Color {
    init(hex: UInt32, alpha: Double = 1) {
        let red = Double((hex >> 16) & 0xFF) / 255
        let green = Double((hex >> 8) & 0xFF) / 255
        let blue = Double(hex & 0xFF) / 255
        self.init(.sRGB, red: red, green: green, blue: blue, opacity: alpha)
    }
}

private let avatarPalette: [Color] = [
    Color(hex: 0x6366F1),
    Color(hex: 0x8B5CF6),
    Color(hex: 0x0EA5E9),
    Color(hex: 0x10B981),
    Color(hex: 0xF59E0B),
    Color(hex: 0xEC4899),
    Color(hex: 0x14B8A6)
]

func avatarColor(uid: Int) -> Color {
    guard !avatarPalette.isEmpty else { return MMTheme.indigo }
    let index = ((uid % avatarPalette.count) + avatarPalette.count) % avatarPalette.count
    return avatarPalette[index]
}