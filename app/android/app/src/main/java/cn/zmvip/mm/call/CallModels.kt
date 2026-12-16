package cn.zmvip.mm.call

enum class CallMode(val key: String, val label: String, val description: String) {
    AUTO("auto", "自动", "优先局域网，失败自动切换云端"),
    LAN("lan", "仅局域网/热点", "不经过云端，同一网络内直连"),
    CLOUD("cloud", "仅云端", "通过服务器建立连接，适合异地通话"),
    P2P("p2p", "仅 Wi-Fi 直连", "不连路由器，双方靠近后直连");

    companion object {
        fun fromKey(key: String?): CallMode = entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class SignalRoute {
    CLOUD,
    LOCAL
}

enum class MediaPath {
    UNKNOWN,
    LAN,
    CLOUD_P2P,
    CLOUD_RELAY,
    P2P
}

enum class SignalingPath {
    NONE,
    CLOUD,
    LOCAL
}

data class CallChannelState(
    val media: MediaPath = MediaPath.UNKNOWN,
    val signaling: SignalingPath = SignalingPath.NONE,
    val rttMs: Int? = null,
    val switching: Boolean = false
) {
    val mediaLabel: String
        get() = when (media) {
            MediaPath.LAN -> "局域网直连"
            MediaPath.CLOUD_P2P -> "云端 P2P"
            MediaPath.CLOUD_RELAY -> "云端中继"
            MediaPath.P2P -> "Wi-Fi 直连"
            MediaPath.UNKNOWN -> "正在连接"
        }

    val signalingLabel: String
        get() = when (signaling) {
            SignalingPath.CLOUD -> "云端"
            SignalingPath.LOCAL -> "本地"
            SignalingPath.NONE -> "未建立"
        }

    val summary: String
        get() = when {
            switching -> "正在切换连接方式…"
            media == MediaPath.UNKNOWN -> "正在连接…"
            rttMs != null -> "$mediaLabel · $rttMs ms · 信令：$signalingLabel"
            else -> "$mediaLabel · 信令：$signalingLabel"
        }
}
