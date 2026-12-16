package cn.zmvip.mm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zmvip.mm.MainViewModel

@Composable
fun ConversationInfoScreen(
    vm: MainViewModel,
    onClose: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val conversation = vm.active ?: return
    BackHandler(onBack = onClose)
    val subscription = conversation.subscription
    val typeLabel = when {
        conversation.isSubscription -> "订阅号"
        conversation.isGroup -> "群聊"
        else -> "用户"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(BrandGradient)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 2.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactIconButton(onClick = onClose, size = 30.dp) {
                    Icon(
                        Icons.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Text(
                    "资料",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    name = conversation.title,
                    avatar = conversation.avatarUrl,
                    uid = subscription?.id?.toInt() ?: conversation.peer?.uid ?: conversation.id.toInt(),
                    size = 76.dp,
                    online = conversation.online,
                    text = conversation.avatarText
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    conversation.title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        typeLabel,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                    )
                }
                if (conversation.isSubscription) {
                    Text(
                        "ID ${subscription?.id ?: conversation.subscriptionId}",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                } else if (conversation.peer != null) {
                    Text(
                        "@${conversation.peer.username} · UID ${conversation.peer.uid}",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            val description = subscription?.description
                ?.takeIf { it.isNotBlank() }
                ?: conversation.announcement?.takeIf { it.isNotBlank() }
                ?: conversation.peer?.bio?.takeIf { it.isNotBlank() }
            if (!description.isNullOrBlank()) {
                InfoCard(title = if (conversation.isGroup) "群公告" else "简介") {
                    Text(
                        description,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (conversation.isSubscription && !subscription?.modules.isNullOrEmpty()) {
                InfoCard(title = "订阅号主页") {
                    SubscriptionModules(account = subscription, onOpenUrl = onOpenUrl)
                }
            }

            if (conversation.isGroup && !conversation.members.isNullOrEmpty()) {
                InfoCard(title = "群成员 · ${conversation.memberCount}") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        conversation.members.forEach { member ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UserAvatar(
                                    name = member.displayName,
                                    avatar = member.avatar,
                                    uid = member.uid,
                                    size = 38.dp,
                                    online = member.online
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        member.displayName,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        "@${member.username}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onOpenChat,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Icon(
                    Icons.Rounded.ChatBubbleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(if (conversation.isSubscription) "进入订阅号" else "发消息")
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}
