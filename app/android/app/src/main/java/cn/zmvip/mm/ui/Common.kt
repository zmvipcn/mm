package cn.zmvip.mm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.Message
import coil.compose.AsyncImage
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

private val avatarPalette = listOf(
    Color(0xFF6366F1),
    Color(0xFF8B5CF6),
    Color(0xFF0EA5E9),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFFEC4899),
    Color(0xFF14B8A6)
)

fun avatarColor(uid: Int): Color = avatarPalette[Math.floorMod(uid, avatarPalette.size)]

@Composable
fun CompactIconButton(
    onClick: () -> Unit,
    size: Dp = 30.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun UserAvatar(
    name: String,
    avatar: String?,
    uid: Int = 0,
    size: Dp = 48.dp,
    online: Boolean = false,
    text: String? = null
) {
    val letter = name.trim().take(1).ifBlank { "?" }
    val label = text?.trim()?.take(9)?.takeIf { it.isNotBlank() }
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(avatarColor(uid)),
            contentAlignment = Alignment.Center
        ) {
            if (label == null) {
                Text(
                    text = letter.uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = (size.value * 0.4f).sp
                )
            } else {
                AvatarTextContent(label, size)
            }
        }
        val url = ApiClient.absolute(avatar)
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
        if (online) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .background(Color(0xFF22C55E), CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
private fun AvatarTextContent(text: String, size: Dp) {
    val chars = text.toList()
    val rowCount = when {
        chars.size <= 3 -> 1
        chars.size <= 6 -> 2
        else -> 3
    }
    val perRow = (chars.size + rowCount - 1) / rowCount
    val rows = text.chunked(perRow)
    val unit = size.value
    val fontSize = minOf(
        unit * 0.78f / perRow.coerceAtLeast(1),
        unit * 0.74f / rows.size.coerceAtLeast(1),
        unit * 0.46f
    ).sp
    Column(
        modifier = Modifier.fillMaxSize().padding(size * 0.06f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        rows.forEach { row ->
            Text(
                text = row,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = fontSize,
                lineHeight = (fontSize.value * 1.05f).sp,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun ProfileAvatar(name: String, avatar: String?, uid: Int, size: Dp = 72.dp, text: String? = null) {
    UserAvatar(name = name, avatar = avatar, uid = uid, size = size, text = text)
}

private fun isNetworkProblemText(message: String): Boolean {
    val text = message.trim()
    if (text.isEmpty()) return false
    return listOf(
        "网络", "断网", "无网", "离线", "连接超时", "连接失败",
        "无法连接", "暂不可用", "信号弱", "较弱"
    ).any { text.contains(it) }
}

@Composable
fun ErrorBanner(message: String, onClose: (() -> Unit)? = null) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
                fontSize = 13.sp
            )
            if (onClose != null && !isNetworkProblemText(message)) {
                IconButton(onClick = onClose) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "关闭",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String? = null) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

fun parseTime(raw: String?): OffsetDateTime? {
    if (raw.isNullOrBlank()) return null
    return runCatching { OffsetDateTime.parse(raw) }.getOrNull()
}

fun formatListTime(raw: String?): String {
    val time = parseTime(raw) ?: return ""
    val date = time.toLocalDate()
    val today = LocalDate.now()
    return when {
        date == today -> time.format(DateTimeFormatter.ofPattern("HH:mm"))
        date == today.minusDays(1) -> "昨天"
        date.year == today.year -> time.format(DateTimeFormatter.ofPattern("MM-dd"))
        else -> time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
    }
}

fun formatMessageTime(raw: String?): String {
    val time = parseTime(raw) ?: return ""
    val date = time.toLocalDate()
    val today = LocalDate.now()
    return if (date == today) {
        time.format(DateTimeFormatter.ofPattern("HH:mm"))
    } else if (date.year == today.year) {
        time.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
    } else {
        time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }
}

fun messagePreview(message: Message?): String {
    if (message == null) return "还没有消息"
    return when (message.type) {
        "image" -> "[图片]"
        "video" -> "[视频]"
        "audio" -> "[语音]"
        "sticker" -> message.content
        "file" -> "[文件]"
        "system" -> message.content
        else -> message.content
    }
}

fun roleLabel(role: String?): String = when (role) {
    "super_admin" -> "超级管理员"
    "admin" -> "管理员"
    else -> "普通用户"
}

fun groupLabel(group: String?): String = when (group) {
    "trial" -> "尝鲜用户"
    "formal" -> "正式用户"
    else -> "测试用户"
}

@Composable
fun LabelChip(text: String, tint: Color = MaterialTheme.colorScheme.primary) {
    Surface(
        color = tint.copy(alpha = 0.12f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun OnlineLabel(online: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(if (online) Color(0xFF22C55E) else Color(0xFF9CA3AF), CircleShape)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = if (online) "在线" else "离线",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}