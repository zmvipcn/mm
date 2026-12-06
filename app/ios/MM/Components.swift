import SwiftUI
import PhotosUI
import UIKit

struct AvatarView: View {
    let name: String
    let avatar: String?
    var uid: Int = 0
    var size: CGFloat = 48
    var online: Bool = false

    private var letter: String {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        return String(trimmed.prefix(1)).uppercased().isEmpty ? "?" : String(trimmed.prefix(1)).uppercased()
    }

    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            ZStack {
                Circle()
                    .fill(avatarColor(uid: uid))
                Text(letter)
                    .font(.system(size: size * 0.4, weight: .semibold))
                    .foregroundColor(.white)
                if let url = APIClient.absolute(avatar) {
                    AsyncImage(url: url) { image in
                        image
                            .resizable()
                            .scaledToFill()
                    } placeholder: {
                        Color.clear
                    }
                }
            }
            .frame(width: size, height: size)
            .clipShape(Circle())

            if online {
                Circle()
                    .fill(MMTheme.green)
                    .frame(width: size * 0.28, height: size * 0.28)
                    .overlay(Circle().stroke(Color(uiColor: .systemBackground), lineWidth: 2))
                    .offset(x: 1, y: 1)
            }
        }
        .frame(width: size, height: size)
    }
}

struct ErrorBanner: View {
    let message: String
    let onClose: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            Image(systemName: "exclamationmark.circle.fill")
                .foregroundColor(.red)
            Text(message)
                .font(.system(size: 13))
                .foregroundColor(.primary)
                .frame(maxWidth: .infinity, alignment: .leading)
            Button(action: onClose) {
                Image(systemName: "xmark")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundColor(.secondary)
            }
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .background(Color.red.opacity(0.1))
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        .padding(.horizontal, 16)
        .padding(.vertical, 6)
    }
}

struct EmptyState: View {
    let icon: String
    let title: String
    var subtitle: String? = nil

    var body: some View {
        VStack(spacing: 10) {
            ZStack {
                Circle()
                    .fill(MMTheme.indigo.opacity(0.1))
                    .frame(width: 76, height: 76)
                Image(systemName: icon)
                    .font(.system(size: 30, weight: .medium))
                    .foregroundColor(MMTheme.indigo)
            }
            Text(title)
                .font(.system(size: 16, weight: .semibold))
                .padding(.top, 4)
            if let subtitle {
                Text(subtitle)
                    .font(.system(size: 13))
                    .foregroundColor(MMTheme.textSecondary)
                    .multilineTextAlignment(.center)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(32)
    }
}

struct LabelChip: View {
    let text: String
    var tint: Color = MMTheme.indigo

    var body: some View {
        Text(text)
            .font(.system(size: 11, weight: .medium))
            .foregroundColor(tint)
            .lineLimit(1)
            .padding(.horizontal, 9)
            .padding(.vertical, 3)
            .background(tint.opacity(0.12))
            .clipShape(Capsule())
    }
}

struct GradientHeader<Trailing: View>: View {
    let title: String
    let subtitle: String
    let trailing: Trailing

    init(_ title: String, subtitle: String, @ViewBuilder trailing: () -> Trailing) {
        self.title = title
        self.subtitle = subtitle
        self.trailing = trailing()
    }

    var body: some View {
        HStack(alignment: .center, spacing: 8) {
            VStack(alignment: .leading, spacing: 3) {
                Text(title)
                    .font(.system(size: 23, weight: .bold))
                    .foregroundColor(.white)
                Text(subtitle)
                    .font(.system(size: 12))
                    .foregroundColor(.white.opacity(0.8))
            }
            Spacer(minLength: 8)
            trailing
        }
        .padding(.horizontal, 20)
        .padding(.top, 12)
        .padding(.bottom, 18)
        .background(MMTheme.brandGradient.ignoresSafeArea(edges: .top))
    }
}

extension GradientHeader where Trailing == EmptyView {
    init(_ title: String, subtitle: String) {
        self.init(title, subtitle: subtitle) { EmptyView() }
    }
}

private enum TimeFormatters {
    static let isoFractional: ISO8601DateFormatter = {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return formatter
    }()

    static let iso: ISO8601DateFormatter = {
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime]
        return formatter
    }()

    static func formatter(_ format: String) -> DateFormatter {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "zh_CN")
        formatter.timeZone = .current
        formatter.dateFormat = format
        return formatter
    }

    static let clock = formatter("HH:mm")
    static let monthDay = formatter("MM-dd")
    static let fullDate = formatter("yyyy-MM-dd")
    static let monthDayTime = formatter("MM-dd HH:mm")
    static let fullDateTime = formatter("yyyy-MM-dd HH:mm")
}

func parseTime(_ raw: String?) -> Date? {
    guard let raw, !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
        return nil
    }
    return TimeFormatters.isoFractional.date(from: raw) ?? TimeFormatters.iso.date(from: raw)
}

func formatListTime(_ raw: String?) -> String {
    guard let date = parseTime(raw) else { return "" }
    let calendar = Calendar.current
    if calendar.isDateInToday(date) {
        return TimeFormatters.clock.string(from: date)
    }
    if calendar.isDateInYesterday(date) {
        return "昨天"
    }
    if calendar.component(.year, from: date) == calendar.component(.year, from: Date()) {
        return TimeFormatters.monthDay.string(from: date)
    }
    return TimeFormatters.fullDate.string(from: date)
}

func formatMessageTime(_ raw: String?) -> String {
    guard let date = parseTime(raw) else { return "" }
    let calendar = Calendar.current
    if calendar.isDateInToday(date) {
        return TimeFormatters.clock.string(from: date)
    }
    if calendar.component(.year, from: date) == calendar.component(.year, from: Date()) {
        return TimeFormatters.monthDayTime.string(from: date)
    }
    return TimeFormatters.fullDateTime.string(from: date)
}

func messagePreview(_ message: Message?) -> String {
    guard let message else { return "还没有消息" }
    switch message.type {
    case "image": return "[图片]"
    case "file": return "[文件]"
    default: return message.content
    }
}

func roleLabel(_ role: String?) -> String {
    switch role {
    case "super_admin": return "超级管理员"
    case "admin": return "管理员"
    default: return "普通用户"
    }
}

func groupLabel(_ group: String?) -> String {
    switch group {
    case "trial": return "尝鲜用户"
    case "formal": return "正式用户"
    default: return "测试用户"
    }
}

func loadJPEG(from item: PhotosPickerItem) async -> Data? {
    guard let data = try? await item.loadTransferable(type: Data.self),
          let image = UIImage(data: data) else {
        return nil
    }
    return image.jpegData(compressionQuality: 0.85)
}
