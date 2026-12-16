package cn.zmvip.mm.call

enum class CallMode(val key: String, val label: String, val description: String) {
    AUTO("auto", "自动", "优先局域网/热点，否则自动切换云端");

    companion object {
        fun fromKey(key: String?): CallMode = AUTO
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
    CLOUD_RELAY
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
            MediaPath.LAN -> "局域网/热点"
            MediaPath.CLOUD_P2P -> "云端直连"
            MediaPath.CLOUD_RELAY -> "云端中继"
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
