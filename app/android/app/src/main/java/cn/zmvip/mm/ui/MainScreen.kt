package cn.zmvip.mm.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zmvip.mm.MainViewModel
import cn.zmvip.mm.data.BoundAccount
import cn.zmvip.mm.data.ContactUser
import cn.zmvip.mm.data.Conversation
import cn.zmvip.mm.data.FriendRequest
import cn.zmvip.mm.data.MiniApp
import cn.zmvip.mm.data.SubscriptionAccount
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun MainScreen(vm: MainViewModel, onOpenUrl: (String) -> Unit) {
    var showAddFriend by rememberSaveable { mutableStateOf(false) }
    var showPersonalCenter by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showWallet by rememberSaveable { mutableStateOf(false) }
    var showMiniApps by rememberSaveable { mutableStateOf(false) }
    var discoverApp by remember { mutableStateOf<MiniApp?>(null) }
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
    if (showMiniApps) {
        MiniAppsScreen(vm, onBack = { showMiniApps = false })
        return
    }
    val openedDiscoverApp = discoverApp
    if (openedDiscoverApp != null) {
        MiniAppWebViewScreen(vm, openedDiscoverApp, onClose = { discoverApp = null })
        return
    }

    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    var showBindAccount by remember { mutableStateOf(false) }
    var showBindingsManager by remember { mutableStateOf(false) }
    val openThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }

    BackHandler(enabled = drawerOpen) { drawerOpen = false }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!drawerOpen) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            var totalX = 0f
                            var totalY = 0f
                            var fired = false
                            var change = down
                            while (change.pressed) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val next = event.changes.firstOrNull { it.id == down.id } ?: break
                                change = next
                                val delta = next.positionChange()
                                totalX = (totalX + delta.x).coerceAtLeast(0f)
                                totalY += delta.y
                                if (!fired &&
                                    totalX > openThresholdPx &&
                                    totalX > abs(totalY) * 1.5f
                                ) {
                                    fired = true
                                    drawerOpen = true
                                }
                                if (fired) next.consume()
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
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
                    selected = vm.mainTab == 0,
                    badge = unread
                ) { vm.selectMainTab(0) }
                NavigationItem(
                    label = "通讯录",
                    icon = Icons.Rounded.Contacts,
                    selected = vm.mainTab == 1,
                    badge = vm.requests.size
                ) { vm.selectMainTab(1) }
                NavigationItem(
                    label = "发现",
                    icon = Icons.Rounded.Apps,
                    selected = vm.mainTab == 2
                ) { vm.selectMainTab(2) }
                NavigationItem(
                    label = "我的",
                    icon = Icons.Rounded.Person,
                    selected = vm.mainTab == 3
                ) { vm.selectMainTab(3) }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (vm.mainTab) {
                0 -> {
                    GradientHeader(
                        title = "消息",
                        subtitle = when {
                            vm.syncing -> "正在同步消息…"
                            unread > 0 -> "$unread 条未读消息"
                            else -> "保持联系，随时畅聊"
                        },
                        leading = { AccountHeaderAvatar(vm) { drawerOpen = true } },
                        onSwipeRight = { drawerOpen = true },
                        actions = {
                            CompactIconButton(onClick = { vm.refreshConversations() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    )
                    vm.error?.let { ErrorBanner(it) { vm.clearError() } }
                    ConversationsTab(vm)
                }

                2 -> {
                    GradientHeader(
                        title = "发现",
                        subtitle = "轻应用与更多能力",
                        leading = { AccountHeaderAvatar(vm) { drawerOpen = true } },
                        onSwipeRight = { drawerOpen = true },
                        actions = {
                            CompactIconButton(onClick = { vm.refreshMiniApps(true) }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    )
                    vm.error?.let { ErrorBanner(it) { vm.clearError() } }
                    MiniAppListContent(
                        vm = vm,
                        onSelect = { discoverApp = it },
                        contentPadding = PaddingValues(12.dp)
                    )
                }

                1 -> {
                    GradientHeader(
                        title = "通讯录",
                        subtitle = if (vm.syncing) {
                            "正在同步联系人…"
                        } else {
                            "${vm.friends.size} 位好友 · ${vm.subscriptions.size} 个订阅号 · ${vm.requests.size} 条新申请"
                        },
                        leading = { AccountHeaderAvatar(vm) { drawerOpen = true } },
                        onSwipeRight = { drawerOpen = true },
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
                        onMiniApps = { showMiniApps = true },
                        onSettings = { showSettings = true },
                        onAbout = { showAbout = true },
                        onBrowser = { onOpenUrl("https://mm.zmvip.cn/") }
                    )
                }
            }
        }
    }

        if (!drawerOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(30.dp)
                    .systemGestureExclusion()
                    .pointerInput(Unit) {
                        var total = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = { if (total > openThresholdPx) drawerOpen = true },
                            onHorizontalDrag = { change, drag ->
                                change.consume()
                                total = (total + drag).coerceAtLeast(0f)
                                if (total > openThresholdPx) drawerOpen = true
                            }
                        )
                    }
            )
        }

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut()
        ) {
            AccountDrawer(
                vm = vm,
                onClose = { drawerOpen = false },
                onBindAccount = { showBindAccount = true },
                onManageBindings = { showBindingsManager = true },
                onPersonalCenter = { drawerOpen = false; showPersonalCenter = true },
                onWallet = { drawerOpen = false; showWallet = true },
                onMiniApps = { drawerOpen = false; showMiniApps = true },
                onSettings = { drawerOpen = false; showSettings = true },
                onAbout = { drawerOpen = false; showAbout = true },
                onLogout = { drawerOpen = false; vm.logout() }
            )
        }
    }

    if (showAddFriend) {
        AddFriendDialog(vm) { showAddFriend = false }
    }
    if (showBindAccount) {
        BindAccountDialog(vm) { showBindAccount = false }
    }
    if (showBindingsManager) {
        ManageBindingsDialog(vm) { showBindingsManager = false }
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
    leading: (@Composable () -> Unit)? = null,
    onSwipeRight: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val swipe = onSwipeRight
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(BrandGradient)
            .then(
                if (swipe != null) {
                    Modifier.pointerInput(Unit) {
                        var total = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = { if (total > 40.dp.toPx()) swipe() },
                            onHorizontalDrag = { change, drag ->
                                total = (total + drag).coerceAtLeast(0f)
                                if (total > 40.dp.toPx()) {
                                    change.consume()
                                    swipe()
                                }
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                    .padding(start = if (leading != null) 8.dp else 16.dp, end = 4.dp, top = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(8.dp))
            }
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
private fun AccountHeaderAvatar(vm: MainViewModel, onClick: () -> Unit) {
    val me = vm.user ?: return
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        UserAvatar(name = me.displayName, avatar = me.avatar, uid = me.uid, size = 31.dp)
    }
}

@Composable
private fun AccountDrawer(
    vm: MainViewModel,
    onClose: () -> Unit,
    onBindAccount: () -> Unit,
    onManageBindings: () -> Unit,
    onPersonalCenter: () -> Unit,
    onWallet: () -> Unit,
    onMiniApps: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    onLogout: () -> Unit
) {
    val me = vm.user
    Row(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.82f)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrandGradient)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                if (me != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(name = me.displayName, avatar = me.avatar, uid = me.uid, size = 52.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                me.displayName,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "@${me.username} · UID ${me.uid}",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CompactIconButton(onClick = onClose) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "关闭",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "快速切换账号",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    vm.accountBindings.forEach { account ->
                        BoundAccountChip(account = account, active = false) {
                            if (account.uid != me?.uid) vm.switchAccount(account.uid)
                            onClose()
                        }
                    }
                    if (vm.accountBindings.size < 2) {
                        AddAccountChip {
                            onClose()
                            onBindAccount()
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp)
            ) {
                DrawerNavRow(
                    Icons.Rounded.ManageAccounts,
                    "绑定账号管理",
                    onClick = {
                        onClose()
                        onManageBindings()
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
                DrawerNavRow(Icons.Rounded.Person, "个人中心", onPersonalCenter)
                DrawerNavRow(Icons.Rounded.AccountBalanceWallet, "我的钱包", onWallet)
                DrawerNavRow(Icons.Rounded.Apps, "小程序", onMiniApps)
                DrawerNavRow(Icons.Rounded.Settings, "设置", onSettings)
                DrawerNavRow(Icons.Rounded.Info, "关于我们", onAbout)
            }

            HorizontalDivider()
            DrawerNavRow(Icons.Rounded.Logout, "退出登录", onLogout, tint = MaterialTheme.colorScheme.error)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(onClick = onClose)
        )
    }
}

@Composable
private fun BoundAccountChip(account: BoundAccount, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(58.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .border(2.dp, if (active) Color.White else Color.White.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            UserAvatar(name = account.displayName, avatar = account.avatar, uid = account.uid, size = 42.dp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            account.displayName,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AddAccountChip(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(58.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.PersonAdd,
                contentDescription = "绑定账号",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text("添加", color = Color.White.copy(alpha = 0.9f), fontSize = 10.sp)
    }
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = tint, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = tint.copy(alpha = 0.35f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun BindAccountDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.clearBindError() }
    AlertDialog(
        onDismissRequest = { if (!vm.bindBusy) onDismiss() },
        title = { Text("绑定账号") },
        text = {
            Column {
                Text(
                    "输入对方账号与密码完成校验，绑定后可在左侧抽屉快速切换。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    label = { Text("账号 / UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                vm.bindError?.let { message ->
                    Spacer(Modifier.height(10.dp))
                    Text(message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { vm.bindAccount(account, password) { ok -> if (ok) onDismiss() } },
                enabled = !vm.bindBusy
            ) {
                if (vm.bindBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("绑定")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !vm.bindBusy) { Text("取消") }
        }
    )
}

@Composable
private fun ManageBindingsDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("绑定账号管理") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (vm.accountBindings.isEmpty()) {
                    Text(
                        "暂无绑定账号",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    vm.accountBindings.forEach { account ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                name = account.displayName,
                                avatar = account.avatar,
                                uid = account.uid,
                                size = 34.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    account.displayName,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "@${account.username} · UID ${account.uid}",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { vm.unbindAccount(account.uid) },
                                enabled = !vm.bindBusy
                            ) {
                                Text("解除", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                            }
                        }
                    }
                }
                vm.bindError?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } }
    )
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
                online = conversation.online,
                text = conversation.avatarText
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
                CollapsibleSectionTitle(
                    title = "订阅号",
                    count = vm.subscriptions.size,
                    expanded = vm.subscriptionsExpanded,
                    onToggle = { vm.toggleSubscriptions() }
                )
            }
            if (vm.subscriptionsExpanded) {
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
                        SubscriptionRow(subscription) { vm.openSubscriptionInfo(subscription) }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                        )
                    }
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
                    FriendRow(friend) { vm.openFriendInfo(friend) }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                    )
                }
            }
            item { Spacer(Modifier.height(88.dp)) }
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
            size = 46.dp,
            text = subscription.avatarText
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
private fun CollapsibleSectionTitle(
    title: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        if (count > 0) {
            Spacer(Modifier.width(6.dp))
            LabelChip("$count")
        }
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "收起" else "展开",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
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
    onMiniApps: () -> Unit,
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
                ProfileItem(Icons.Rounded.Apps, "小程序", "H5 应用与轻量服务") {
                    onMiniApps()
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