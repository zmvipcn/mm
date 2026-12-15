package cn.zmvip.mm.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import cn.zmvip.mm.MainViewModel
import cn.zmvip.mm.data.ContactUser
import cn.zmvip.mm.data.Conversation
import cn.zmvip.mm.data.FriendRequest
import cn.zmvip.mm.data.SubscriptionAccount
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MainScreen(vm: MainViewModel, onOpenUrl: (String) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    var showNewChat by rememberSaveable { mutableStateOf(false) }
    var showAddFriend by rememberSaveable { mutableStateOf(false) }
    var showPersonalCenter by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showWallet by rememberSaveable { mutableStateOf(false) }
    val unread = vm.conversations.sumOf { it.unreadCount }

    if (showPersonalCenter) {
        PersonalCenterScreen(vm, onBack = { showPersonalCenter = false })
        return
    }
    if (showSettings) {
        SettingsScreen(vm, onBack = { showSettings = false })
        return
    }
    if (showAbout) {
        AboutScreen(vm, onBack = { showAbout = false })
        return
    }
    if (showWallet) {
        WalletScreen(vm, onBack = { showWallet = false })
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                NavigationItem(
                    label = "消息",
                    icon = Icons.Rounded.Message,
                    selected = tab == 0,
                    badge = unread
                ) { tab = 0 }
                NavigationItem(
                    label = "通讯录",
                    icon = Icons.Rounded.Contacts,
                    selected = tab == 1,
                    badge = vm.requests.size
                ) { tab = 1 }
                NavigationItem(
                    label = "我的",
                    icon = Icons.Rounded.Person,
                    selected = tab == 2
                ) { tab = 2 }
            }
        },
        floatingActionButton = {
            when (tab) {
                0 -> FloatingActionButton(
                    onClick = { showNewChat = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "发起聊天")
                }

                1 -> FloatingActionButton(
                    onClick = { showAddFriend = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = "添加好友")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (tab) {
                0 -> {
                    GradientHeader(
                        title = "消息",
                        subtitle = when {
                            vm.syncing -> "正在同步消息…"
                            unread > 0 -> "$unread 条未读消息"
                            else -> "保持联系，随时畅聊"
                        },
                        actions = {
                            CompactIconButton(onClick = { vm.refreshConversations() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    )
                    vm.error?.let { ErrorBanner(it) { vm.clearError() } }
                    ConversationsTab(vm)
                }

                1 -> {
                    GradientHeader(
                        title = "通讯录",
                        subtitle = if (vm.syncing) {
                            "正在同步联系人…"
                        } else {
                            "${vm.friends.size} 位好友 · ${vm.subscriptions.size} 个订阅号 · ${vm.requests.size} 条新申请"
                        },
                        actions = {
                            CompactIconButton(onClick = { showAddFriend = true }) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = "添加好友", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    )
                    vm.error?.let { ErrorBanner(it) { vm.clearError() } }
                    ContactsTab(vm)
                }

                else -> {
                    GradientHeader(
                        title = "我的",
                        subtitle = "账号与个性资料",
                        actions = {
                            CompactIconButton(onClick = { vm.refreshFriends() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    )
                    vm.error?.let { ErrorBanner(it) { vm.clearError() } }
                    ProfileTab(
                        vm = vm,
                        onPersonalCenter = { showPersonalCenter = true },
                        onWallet = { showWallet = true },
                        onSettings = { showSettings = true },
                        onAbout = { showAbout = true },
                        onBrowser = { onOpenUrl("https://mm.zmvip.cn/") }
                    )
                }
            }
        }
    }

    if (showNewChat) {
        UserSearchDialog(
            vm = vm,
            title = "发起聊天",
            actionLabel = "发消息",
            onDismiss = { showNewChat = false },
            onSelect = { user ->
                showNewChat = false
                vm.startDirect(user.uid)
            }
        )
    }

    if (showAddFriend) {
        AddFriendDialog(vm) { showAddFriend = false }
    }

}

@Composable
private fun RowScope.NavigationItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badge: Int = 0,
    onClick: () -> Unit
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = {
            if (badge > 0) {
                BadgedBox(badge = {
                    Badge { Text(if (badge > 99) "99+" else "$badge") }
                }) {
                    Icon(icon, contentDescription = label)
                }
            } else {
                Icon(icon, contentDescription = label)
            }
        },
        label = { Text(label, fontSize = 11.sp) },
        colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        )
    )
}

@Composable
private fun GradientHeader(
    title: String,
    subtitle: String,
    actions: @Composable RowScope.() -> Unit = {}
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
                .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            actions()
        }
    }
}

@Composable
private fun ConversationsTab(vm: MainViewModel) {
    val visible = vm.conversations.filter { it.lastMessage != null }
    if (visible.isEmpty()) {
        EmptyState(
            icon = Icons.Rounded.ChatBubbleOutline,
            title = "还没有会话",
            subtitle = "在通讯录选择好友或订阅号开始聊天"
        )
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(visible, key = { it.id }) { conversation ->
            ConversationRow(
                conversation = conversation,
                onClick = { vm.openConversation(conversation) },
                onDelete = { vm.deleteConversation(conversation) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 78.dp, end = 16.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )
        }
        item { Spacer(Modifier.height(88.dp)) }
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val density = LocalDensity.current
    val actionWidth = 88.dp
    val actionWidthPx = with(density) { actionWidth.toPx() }
    val offsetX = remember(conversation.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val last = conversation.lastMessage
    val preview = when {
        last == null -> "还没有消息"
        conversation.isGroup && last.senderName != null ->
            "${last.senderName}: ${messagePreview(last)}"

        else -> messagePreview(last)
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .matchParentSize()
                .background(Color(0xFFE53935))
                .clickable {
                    scope.launch { offsetX.snapTo(0f) }
                    onDelete()
                },
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .width(actionWidth)
                    .fillMaxHeight()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "删除",
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(Modifier.height(3.dp))
                Text("删除", color = Color.White, fontSize = 12.sp)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX.value }
                .background(MaterialTheme.colorScheme.surface)
                .pointerInput(conversation.id) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (offsetX.value + dragAmount).coerceIn(-actionWidthPx, 0f)
                            scope.launch { offsetX.snapTo(next) }
                        },
                        onDragEnd = {
                            scope.launch {
                                val target = if (offsetX.value < -actionWidthPx / 2) -actionWidthPx else 0f
                                offsetX.animateTo(target)
                            }
                        },
                        onDragCancel = {
                            scope.launch { offsetX.animateTo(0f) }
                        }
                    )
                }
                .clickable {
                    if (offsetX.value < -1f) {
                        scope.launch { offsetX.animateTo(0f) }
                    } else {
                        onClick()
                    }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = conversation.title,
                avatar = conversation.avatarUrl,
                uid = conversation.peer?.uid ?: conversation.id.toInt(),
                size = 52.dp,
                online = conversation.online
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = conversation.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatListTime(conversation.lastMessage?.createdAt ?: conversation.updatedAt),
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = preview,
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (conversation.unreadCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Badge(containerColor = MaterialTheme.colorScheme.primary) {
                            Text(
                                text = if (conversation.unreadCount > 99) "99+"
                                else conversation.unreadCount.toString(),
                                color = Color.White,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactsTab(vm: MainViewModel) {
    var selectedFriend by remember { mutableStateOf<ContactUser?>(null) }
    var selectedSubscription by remember { mutableStateOf<SubscriptionAccount?>(null) }
    LaunchedEffect(Unit) { vm.refreshSubscriptions() }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            if (vm.requests.isNotEmpty()) {
                item {
                    SectionTitle("新的朋友", vm.requests.size)
                }
                items(vm.requests, key = { "req-${it.id}" }) { request ->
                    FriendRequestRow(vm, request)
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
            item {
                SectionTitle("订阅号", vm.subscriptions.size)
            }
            if (vm.subscriptions.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "暂无订阅号",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            } else {
                items(vm.subscriptions, key = { "sub-${it.id}" }) { subscription ->
                    SubscriptionRow(subscription) { selectedSubscription = subscription }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                    )
                }
            }
            item {
                SectionTitle("好友", vm.friends.size)
            }
            if (vm.friends.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(42.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "还没有好友，点击右上角添加",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            } else {
                items(vm.friends, key = { "friend-${it.uid}" }) { friend ->
                    FriendRow(friend) { selectedFriend = friend }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                    )
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
        selectedFriend?.let { friend ->
            FriendProfileDialog(
                friend = friend,
                onDismiss = { selectedFriend = null },
                onChat = {
                    selectedFriend = null
                    vm.startDirect(friend.uid)
                }
            )
        }
        selectedSubscription?.let { subscription ->
            SubscriptionProfileDialog(
                subscription = subscription,
                onDismiss = { selectedSubscription = null },
                onOpen = {
                    selectedSubscription = null
                    vm.openSubscription(subscription)
                }
            )
        }
    }
}

@Composable
private fun SubscriptionRow(subscription: SubscriptionAccount, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            name = subscription.name,
            avatar = subscription.avatar.takeIf { it.isNotBlank() },
            uid = (200000 + subscription.id).toInt(),
            size = 46.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(subscription.name, fontWeight = FontWeight.Medium, fontSize = 14.5.sp)
            Text(
                text = subscription.description.takeIf { it.isNotBlank() }
                    ?: if (subscription.type == "system") "系统订阅号" else "订阅号",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun FriendProfileDialog(friend: ContactUser, onDismiss: () -> Unit, onChat: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    name = friend.displayName,
                    avatar = friend.avatar,
                    uid = friend.uid,
                    size = 78.dp,
                    online = friend.online
                )
                Spacer(Modifier.height(12.dp))
                Text(friend.displayName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    "UID ${friend.uid} · @${friend.username}${if (friend.online) " · 在线" else ""}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = friend.bio?.takeIf { it.isNotBlank() } ?: "还没有个性签名",
                        modifier = Modifier.padding(14.dp),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("关闭")
                    }
                    Button(onClick = onChat, modifier = Modifier.weight(1f)) {
                        Text("发消息")
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionProfileDialog(
    subscription: SubscriptionAccount,
    onDismiss: () -> Unit,
    onOpen: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    name = subscription.name,
                    avatar = subscription.avatar.takeIf { it.isNotBlank() },
                    uid = (200000 + subscription.id).toInt(),
                    size = 78.dp
                )
                Spacer(Modifier.height(12.dp))
                Text(subscription.name, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(4.dp))
                LabelChip(if (subscription.type == "system") "系统订阅号" else "订阅号")
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = subscription.description.takeIf { it.isNotBlank() } ?: "暂无简介",
                        modifier = Modifier.padding(14.dp),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("关闭")
                    }
                    Button(onClick = onOpen, modifier = Modifier.weight(1f)) {
                        Text("进入订阅号")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        if (count > 0) {
            Spacer(Modifier.width(6.dp))
            LabelChip("$count")
        }
    }
}

@Composable
private fun FriendRequestRow(vm: MainViewModel, request: FriendRequest) {
    val from = request.fromUser
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            name = from?.displayName ?: "用户${request.fromUid}",
            avatar = from?.avatar,
            uid = request.fromUid,
            size = 44.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = from?.displayName ?: "用户 ${request.fromUid}",
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp
            )
            Text(
                text = request.message?.takeIf { it.isNotBlank() } ?: "请求添加你为好友",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = { vm.rejectRequest(request.id) }) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "拒绝",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalButton(
            onClick = { vm.acceptRequest(request.id) },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)
        ) {
            Text("接受", fontSize = 12.sp)
        }
    }
}

@Composable
private fun FriendRow(friend: ContactUser, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            name = friend.displayName,
            avatar = friend.avatar,
            uid = friend.uid,
            size = 46.dp,
            online = friend.online
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(friend.displayName, fontWeight = FontWeight.Medium, fontSize = 14.5.sp)
            Text(
                text = friend.bio?.takeIf { it.isNotBlank() } ?: "UID ${friend.uid}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            Icons.Rounded.ChatBubbleOutline,
            contentDescription = "聊天",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ProfileTab(
    vm: MainViewModel,
    onPersonalCenter: () -> Unit,
    onWallet: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    onBrowser: () -> Unit
) {
    val me = vm.user ?: return
    LaunchedEffect(Unit) { if (vm.wallet == null) vm.refreshWallet() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 90.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clickable(onClick = onPersonalCenter),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(
                        name = me.displayName,
                        avatar = me.avatar,
                        uid = me.uid,
                        size = 74.dp
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            me.displayName,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "@${me.username} · UID ${me.uid}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LabelChip(roleLabel(me.role))
                            LabelChip(groupLabel(me.userGroup), MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = me.bio?.takeIf { it.isNotBlank() } ?: "这个人很神秘，什么都没有写。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "点击进入个人中心 · 账号与资料管理",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column {
                ProfileItem(
                    Icons.Rounded.AccountBalanceWallet,
                    "M豆钱包",
                    vm.wallet?.let { "余额 ${it.balance} M豆 · 转账与账单" } ?: "余额、转账与交易密码"
                ) {
                    onWallet()
                }
                HorizontalDivider(
                    modifier = Modifier.padding(start = 52.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
                ProfileItem(Icons.Rounded.Refresh, "刷新会话", "重新加载消息与好友") {
                    vm.refreshConversations()
                    vm.refreshFriends()
                    vm.refreshRequests()
                }
                HorizontalDivider(
                    modifier = Modifier.padding(start = 52.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
                ProfileItem(Icons.Rounded.Settings, "设置", "账号、切换账号与退出") {
                    onSettings()
                }
                HorizontalDivider(
                    modifier = Modifier.padding(start = 52.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
                ProfileItem(Icons.Rounded.Public, "内置浏览器", "在 APP 内打开网页") {
                    onBrowser()
                }
                HorizontalDivider(
                    modifier = Modifier.padding(start = 52.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
                ProfileItem(Icons.Rounded.Info, "关于 MM", "软件更新、帮助与反馈") {
                    onAbout()
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text = "MM · 安全即时通讯",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun ProfileItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontSize = 14.5.sp, color = tint)
            Text(subtitle, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UserSearchDialog(
    vm: MainViewModel,
    title: String,
    actionLabel: String,
    onDismiss: () -> Unit,
    onSelect: (ContactUser) -> Unit,
    actionBusyUid: Int? = null,
    actionResults: Map<Int, String> = emptyMap(),
    actionError: String? = null
) {
    var query by remember { mutableStateOf("") }

    LaunchedEffect(query) {
        delay(280)
        if (query.isBlank()) vm.clearSearch() else vm.searchUsers(query)
    }

    AlertDialog(
        onDismissRequest = {
            vm.clearSearch()
            onDismiss()
        },
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("用户名 / 昵称 / UID") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (vm.searchBusy) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                actionError?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                if (actionResults.isNotEmpty()) {
                    Text(
                        if (actionResults.values.any { status -> status == "accepted" }) {
                            "已成功添加好友，可在通讯录查看"
                        } else {
                            "好友申请已发送，等待对方通过"
                        },
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (vm.searchResults.isEmpty() && query.isNotBlank() && !vm.searchBusy) {
                    Text(
                        "未找到匹配的用户",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 14.dp)
                    )
                }
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(vm.searchResults, key = { it.uid }) { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                name = user.displayName,
                                avatar = user.avatar,
                                uid = user.uid,
                                size = 42.dp,
                                online = user.online
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    user.displayName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "UID ${user.uid} · @${user.username}",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val result = actionResults[user.uid]
                            Button(
                                onClick = { onSelect(user) },
                                enabled = actionBusyUid != user.uid && result == null,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 13.dp,
                                    vertical = 6.dp
                                )
                            ) {
                                when {
                                    result == "accepted" -> Text("已添加", fontSize = 12.sp)
                                    result == "pending" -> Text("已发送", fontSize = 12.sp)
                                    actionBusyUid == user.uid -> CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    else -> Text(actionLabel, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.clearSearch()
                onDismiss()
            }) { Text("关闭") }
        }
    )
}

@Composable
private fun AddFriendDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { vm.resetFriendAddState() }
    UserSearchDialog(
        vm = vm,
        title = "添加好友",
        actionLabel = "添加",
        onDismiss = {
            vm.resetFriendAddState()
            onDismiss()
        },
        onSelect = { user -> vm.addFriend(user.uid, "你好，我想加你为好友") },
        actionBusyUid = vm.friendAddBusyUid,
        actionResults = vm.friendAddResults,
        actionError = vm.friendAddError
    )
}

@Composable
fun EditProfileDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val me = vm.user ?: return
    var nickname by remember(me.uid) { mutableStateOf(me.nickname ?: "") }
    var bio by remember(me.uid) { mutableStateOf(me.bio ?: "") }
    var avatar by remember(me.uid) { mutableStateOf(me.avatar ?: "") }

    LaunchedEffect(me.avatar) {
        if (!me.avatar.isNullOrBlank()) avatar = me.avatar
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.uploadAvatar(uri)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑资料", fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileAvatar(
                        name = nickname.ifBlank { me.displayName },
                        avatar = avatar,
                        uid = me.uid,
                        size = 64.dp
                    )
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("头像", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "从相册选择并自动上传",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = { picker.launch("image/*") },
                            enabled = !vm.avatarBusy
                        ) {
                            if (vm.avatarBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("上传头像")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("昵称") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("个性签名") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "UID ${me.uid} · @${me.username}",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    vm.updateProfile(nickname, avatar, bio)
                    onDismiss()
                },
                enabled = nickname.isNotBlank(),
                shape = RoundedCornerShape(10.dp)
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}