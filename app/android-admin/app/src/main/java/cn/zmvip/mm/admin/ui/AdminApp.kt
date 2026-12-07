package cn.zmvip.mm.admin.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import cn.zmvip.mm.admin.BuildConfig
import cn.zmvip.mm.admin.MainViewModel
import cn.zmvip.mm.admin.data.AdminStats
import cn.zmvip.mm.admin.data.AdminUser
import cn.zmvip.mm.admin.data.AppRelease
import cn.zmvip.mm.admin.data.Feedback
import cn.zmvip.mm.admin.data.UpdateDownloadPhase
import cn.zmvip.mm.admin.data.UpdateDownloadState
import cn.zmvip.mm.admin.data.formatTime
import cn.zmvip.mm.admin.data.groupLabel
import cn.zmvip.mm.admin.data.platformLabel
import cn.zmvip.mm.admin.data.roleLabel
import cn.zmvip.mm.admin.data.statusLabel
import java.io.File

private val HeaderBrush = Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF9333EA)))
private val SoftBackground = Color(0xFFF6F6FB)
private val LineColor = Color(0xFFEDEDF4)

@Composable
fun AdminRoot(vm: MainViewModel) {
    when {
        vm.booting -> SplashView()
        vm.user == null -> LoginView(vm)
        else -> MainView(vm)
    }
}

@Composable
private fun SplashView() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HeaderBrush)
            .statusBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(24.dp)) {
                Text(
                    "MM",
                    color = Color.White,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text("管理控制台", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(18.dp))
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
        }
    }
}

@Composable
private fun LoginView(vm: MainViewModel) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HeaderBrush)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(color = Color.White.copy(alpha = 0.16f), shape = RoundedCornerShape(24.dp)) {
                Text(
                    "MM",
                    color = Color.White,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 10.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("管理控制台", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(
                "仅限管理员账号登录管理",
                color = Color.White.copy(alpha = 0.86f),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 7.dp)
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp),
                shape = RoundedCornerShape(28.dp),
                color = Color.White
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Text("管理员登录", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "用户、反馈与客户端版本统一管理",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                    OutlinedTextField(
                        value = vm.account,
                        onValueChange = { vm.account = it },
                        placeholder = { Text("管理员账号 / UID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp)
                    )
                    OutlinedTextField(
                        value = vm.password,
                        onValueChange = { vm.password = it },
                        placeholder = { Text("密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    )
                    vm.error?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                    Button(
                        onClick = { vm.login() },
                        enabled = !vm.busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(top = 20.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (vm.busy) "正在验证…" else "进入管理后台", fontSize = 15.sp)
                    }
                    Text(
                        "普通用户账号无法登录，如无权限请联系超级管理员",
                        fontSize = 10.sp,
                        color = Color(0xFF9CA3AF),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    )
                }
            }
            Text(
                "MM 管理端 v${BuildConfig.VERSION_NAME}",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 24.dp, bottom = 20.dp)
            )
        }
    }
}

private data class TabSpec(
    val label: String,
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val tabs = listOf(
    TabSpec("概览", "管理概览", Icons.Rounded.Dashboard),
    TabSpec("用户", "用户管理", Icons.Rounded.People),
    TabSpec("反馈", "用户反馈", Icons.Rounded.Email),
    TabSpec("版本", "客户端版本", Icons.Rounded.Apps),
    TabSpec("我的", "我的账号", Icons.Rounded.Person)
)

@Composable
private fun MainView(vm: MainViewModel) {
    Scaffold(
        containerColor = SoftBackground,
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                tabs.forEachIndexed { index, spec ->
                    NavigationBarItem(
                        selected = vm.tab == index,
                        onClick = { vm.tab = index },
                        icon = { Icon(spec.icon, contentDescription = spec.label) },
                        label = { Text(spec.label, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Header(vm)
            Banner(vm)
            Box(modifier = Modifier.weight(1f)) {
                when (vm.tab) {
                    0 -> OverviewTab(vm)
                    1 -> UsersTab(vm)
                    2 -> FeedbackTab(vm)
                    3 -> AppsTab(vm)
                    else -> ProfileTab(vm)
                }
            }
        }
    }
}

@Composable
private fun Header(vm: MainViewModel) {
    Box(modifier = Modifier.background(HeaderBrush)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tabs[vm.tab].title,
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle(vm),
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            IconButton(onClick = { vm.refresh() }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = Color.White)
            }
        }
    }
}

private fun subtitle(vm: MainViewModel): String {
    val stats = vm.stats ?: return "仅限管理员访问"
    return when (vm.tab) {
        0 -> "共 ${stats.users} 位用户 · ${stats.online} 人在线"
        1 -> "用户总数 ${vm.userTotal}"
        2 -> "待处理 ${stats.feedbackPending} 条"
        3 -> "已登记 ${stats.apps} 个版本"
        else -> roleLabel(vm.user?.role ?: "admin")
    }
}

@Composable
private fun Banner(vm: MainViewModel) {
    val message = vm.error ?: vm.notice
    if (message.isNullOrBlank()) return
    val isError = vm.error != null
    Surface(
        color = if (isError) Color(0xFFFEF2F2) else Color(0xFFECFDF5),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { vm.clearMessages() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (isError) Color(0xFFB91C1C) else Color(0xFF047857),
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                message,
                color = if (isError) Color(0xFFB91C1C) else Color(0xFF047857),
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Text("关闭", fontSize = 10.sp, color = Color(0xFF9CA3AF))
        }
    }
}

@Composable
private fun OverviewTab(vm: MainViewModel) {
    val stats = vm.stats
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("用户总数", "${stats?.users ?: 0}", "全部注册用户", Color(0xFF4F46E5), Modifier.weight(1f))
                StatCard("当前在线", "${stats?.online ?: 0}", "实时在线连接", Color(0xFF10B981), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("消息总数", "${stats?.messages ?: 0}", "全部聊天消息", Color(0xFF0EA5E9), Modifier.weight(1f))
                StatCard("会话总数", "${stats?.conversations ?: 0}", "单聊与群聊", Color(0xFF8B5CF6), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("管理员", "${stats?.admins ?: 0}", "含超级管理员", Color(0xFFF59E0B), Modifier.weight(1f))
                StatCard("待处理反馈", "${stats?.feedbackPending ?: 0}", "需要尽快处理", Color(0xFFEF4444), Modifier.weight(1f))
            }
        }
        item {
            SectionCard {
                Text("用户分组", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GroupPill("测试用户", stats?.groups?.get("test") ?: 0, Color(0xFFEEF0FF), Color(0xFF4F46E5), Modifier.weight(1f))
                    GroupPill("尝鲜用户", stats?.groups?.get("trial") ?: 0, Color(0xFFF3E8FF), Color(0xFF8B5CF6), Modifier.weight(1f))
                    GroupPill("正式用户", stats?.groups?.get("formal") ?: 0, Color(0xFFECFDF5), Color(0xFF059669), Modifier.weight(1f))
                }
                HorizontalDivider(color = LineColor, modifier = Modifier.padding(vertical = 14.dp))
                InfoLine("已禁用账号", "${stats?.disabled ?: 0}", Color(0xFFEF4444))
                InfoLine("客户端版本", "${stats?.apps ?: 0}", Color(0xFF4F46E5))
            }
        }
        item {
            SectionCard {
                Text("管理提示", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    "管理端安装包不对外公开，仅可在 Web 管理后台的「文件管理 → 管理端安装包」中上传与下载。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    "禁用用户后其登录会被拒绝；调整管理员角色仅超级管理员可操作。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, tip: String, color: Color, modifier: Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = Color.White) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.padding(top = 6.dp))
            Text(tip, fontSize = 10.sp, color = Color(0xFF9CA3AF), modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun GroupPill(name: String, count: Int, background: Color, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .background(background, RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("$count", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Text(name, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun InfoLine(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
        Column(modifier = Modifier.padding(18.dp), content = content)
    }
}

@Composable
private fun UsersTab(vm: MainViewModel) {
    var query by remember { mutableStateOf(vm.userQuery) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索用户名 / 昵称 / UID", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { vm.searchUsers(query) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("全部", vm.userStatus == "", { vm.filterUsers("") })
            FilterChip("正常", vm.userStatus == "1", { vm.filterUsers("1") })
            FilterChip("已禁用", vm.userStatus == "0", { vm.filterUsers("0") })
        }
        if (vm.usersLoading && vm.users.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.users, key = { it.uid }) { item -> UserCard(vm, item) }
                if (vm.users.size < vm.userTotal) {
                    item {
                        TextButton(
                            onClick = { vm.loadMoreUsers() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (vm.usersLoading) "加载中…" else "加载更多", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserCard(vm: MainViewModel, item: AdminUser) {
    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(avatarColor(item.uid), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    item.displayName.take(1),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.displayName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.status == 0) {
                        Spacer(Modifier.width(6.dp))
                        Tag("已禁用", Color(0xFFB91C1C), Color(0xFFFEE2E2))
                    }
                }
                Text(
                    "UID ${item.uid} · @${item.username}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Row(modifier = Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Tag(roleLabel(item.role), Color(0xFF4F46E5), Color(0xFFEEF0FF))
                    Tag(groupLabel(item.userGroup), Color(0xFF8B5CF6), Color(0xFFF3E8FF))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                SmallAction(
                    if (item.status == 1) "禁用" else "启用",
                    if (item.status == 1) Color(0xFFB91C1C) else Color(0xFF047857),
                    if (item.status == 1) Color(0xFFFEE2E2) else Color(0xFFECFDF5),
                    vm.actionUid != item.uid
                ) { vm.toggleUser(item) }
                if (vm.user?.role == "super_admin" && item.uid != 1000) {
                    Spacer(Modifier.height(6.dp))
                    SmallAction(
                        if (item.role == "admin") "取消管理" else "设为管理",
                        Color(0xFF4F46E5),
                        Color(0xFFEEF0FF),
                        vm.actionUid != item.uid
                    ) { vm.toggleRole(item) }
                }
            }
        }
    }
}

@Composable
private fun FeedbackTab(vm: MainViewModel) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("待处理", vm.feedbackStatus == "pending", { vm.filterFeedback("pending") })
            FilterChip("处理中", vm.feedbackStatus == "processing", { vm.filterFeedback("processing") })
            FilterChip("已完成", vm.feedbackStatus == "done", { vm.filterFeedback("done") })
        }
        if (vm.feedbackLoading && vm.feedback.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.feedback, key = { it.id }) { item -> FeedbackCard(vm, item) }
                if (vm.feedback.size < vm.feedbackTotal) {
                    item {
                        TextButton(onClick = { vm.loadMoreFeedback() }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (vm.feedbackLoading) "加载中…" else "加载更多", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackCard(vm: MainViewModel, item: Feedback) {
    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(
                    when (item.type) {
                        "bug" -> "问题反馈"
                        "feature" -> "功能建议"
                        else -> "其他反馈"
                    },
                    Color(0xFF4F46E5),
                    Color(0xFFEEF0FF)
                )
                Spacer(Modifier.width(6.dp))
                Tag(
                    statusLabel(item.status),
                    if (item.status == "done") Color(0xFF047857) else Color(0xFFB45309),
                    if (item.status == "done") Color(0xFFECFDF5) else Color(0xFFFEF3C7)
                )
                Spacer(Modifier.weight(1f))
                Text(formatTime(item.createdAt), fontSize = 10.sp, color = Color(0xFF9CA3AF))
            }
            Text(
                item.content,
                fontSize = 13.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
            Row(modifier = Modifier.padding(top = 6.dp)) {
                Text(
                    "UID ${item.userUid}${item.nickname?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (item.contact.isNotBlank()) {
                    Text(item.contact, fontSize = 10.sp, color = Color(0xFF8B5CF6))
                }
            }
            Row(modifier = Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.status != "processing" && item.status != "done") {
                    SmallAction("开始处理", Color(0xFFB45309), Color(0xFFFEF3C7), vm.actionFeedbackId != item.id) {
                        vm.setFeedbackStatus(item, "processing")
                    }
                }
                if (item.status != "done") {
                    SmallAction("标记完成", Color(0xFF047857), Color(0xFFECFDF5), vm.actionFeedbackId != item.id) {
                        vm.setFeedbackStatus(item, "done")
                    }
                }
                Spacer(Modifier.weight(1f))
                SmallAction("删除", Color(0xFFB91C1C), Color(0xFFFEE2E2), vm.actionFeedbackId != item.id) {
                    vm.deleteFeedback(item)
                }
            }
        }
    }
}

@Composable
private fun AppsTab(vm: MainViewModel) {
    if (vm.appsLoading && vm.apps.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Text(
                    "共 ${vm.appTotal} 个版本 · 管理端更新在「我的」中检查",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(vm.apps, key = { it.id }) { item -> AppCard(vm, item) }
        }
    }
}

@Composable
private fun AppCard(vm: MainViewModel, item: AppRelease) {
    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(platformLabel(item.platform), Color(0xFF4F46E5), Color(0xFFEEF0FF))
                Text(
                    "v${item.version}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .weight(1f)
                )
                Tag(
                    when (item.status) {
                        "published" -> "已发布"
                        "draft" -> "草稿"
                        else -> "已下线"
                    },
                    if (item.status == "published") Color(0xFF047857) else Color(0xFF6B7280),
                    if (item.status == "published") Color(0xFFECFDF5) else Color(0xFFF0F0F7)
                )
            }
            Text(
                "推送分组 ${item.targetGroup} · 下载 ${item.downloads} 次 · ${formatTime(item.createdAt)}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            if (item.changelog.isNotBlank()) {
                Text(
                    item.changelog,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 5.dp)
                )
            }
            Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.status != "published" || item.targetGroup != "test") {
                    SmallAction("推送 test", Color(0xFF4F46E5), Color(0xFFEEF0FF), vm.actionAppId != item.id) {
                        vm.pushTest(item)
                    }
                }
                if (item.status == "published") {
                    SmallAction("下线", Color(0xFFB91C1C), Color(0xFFFEE2E2), vm.actionAppId != item.id) {
                        vm.offlineRelease(item)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTab(vm: MainViewModel) {
    val context = LocalContext.current
    val me = vm.user ?: return
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
                Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(Color(0xFF4F46E5), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            me.displayName.take(1),
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp)) {
                        Text(me.displayName, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "@${me.username} · UID ${me.uid}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 3.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Tag(roleLabel(me.role), Color(0xFF4F46E5), Color(0xFFEEF0FF))
                    }
                }
            }
        }
        item {
            SectionCard {
                ProfileLine("管理权限", roleLabel(me.role))
                ProfileLine("客户端版本", "管理端 v${BuildConfig.VERSION_NAME}")
                ProfileLine("安装包下载", "仅 Web 管理后台文件管理")
                ProfileLine("登录限制", "仅管理员可登录")
            }
        }
        item { UpdateCard(vm) { path -> installApk(context, path) } }
        item {
            Button(
                onClick = { vm.logout() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFEE2E2),
                    contentColor = Color(0xFFB91C1C)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text("退出登录", fontSize = 14.sp)
            }
        }
        item {
            Text(
                "MM 管理端 · 仅限授权管理员使用",
                fontSize = 10.sp,
                color = Color(0xFF9CA3AF),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 16.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun ProfileLine(label: String, value: String) {
    Row(modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 9.dp)) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.sp)
    }
}

@Composable
private fun UpdateCard(vm: MainViewModel, onInstall: (String?) -> Unit) {
    val release = vm.latestRelease
    val downloadState = vm.updateDownload.takeIf { it.releaseId == release?.id }
    val phase = downloadState?.phase ?: UpdateDownloadPhase.IDLE
    Surface(shape = RoundedCornerShape(20.dp), color = Color.White) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(9.dp))
                Text("软件更新", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.checkUpdate() }, enabled = !vm.updateChecking) {
                    Text(if (vm.updateChecking) "检查中" else "检查更新", fontSize = 12.sp)
                }
            }
            Text("当前版本 v${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            if (vm.updateChecking) {
                LinearProgressIndicator(modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp))
            }
            vm.updateError?.let {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
            if (vm.updateAvailable && release != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "发现新版本 v${release.version}",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (release.changelog.isNotBlank()) {
                            Text(
                                release.changelog,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 5.dp)
                            )
                        }
                        Text(
                            formatSize(release.fileSize),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        if (downloadState != null && phase != UpdateDownloadPhase.IDLE) {
                            if (downloadState.total > 0) {
                                LinearProgressIndicator(
                                    progress = (downloadState.downloaded.toFloat() / downloadState.total).coerceIn(0f, 1f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp)
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp))
                            }
                            Text(
                                "${formatBytes(downloadState.downloaded)} / ${formatBytes(downloadState.total)} · ${downloadState.percent}%",
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            when (phase) {
                                UpdateDownloadPhase.READY -> Text(
                                    "安装包已下载完成，点击下方立即安装",
                                    color = Color(0xFF16A34A),
                                    fontSize = 11.5.sp
                                )
                                UpdateDownloadPhase.FAILED -> Text(
                                    "下载中断${downloadState.error?.let { "：$it" } ?: ""}，点击可继续续传",
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 11.5.sp
                                )
                                UpdateDownloadPhase.PAUSED -> Text(
                                    "已暂停，点击继续将从断点续传",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                    fontSize = 11.5.sp
                                )
                                else -> Unit
                            }
                        }
                        Button(
                            onClick = {
                                when (phase) {
                                    UpdateDownloadPhase.DOWNLOADING -> vm.pauseUpdateDownload()
                                    UpdateDownloadPhase.READY -> onInstall(downloadState?.filePath)
                                    else -> vm.startUpdateDownload(release)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            when (phase) {
                                UpdateDownloadPhase.DOWNLOADING -> {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("暂停下载")
                                }
                                UpdateDownloadPhase.READY -> {
                                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("立即安装")
                                }
                                UpdateDownloadPhase.PAUSED -> {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("继续下载")
                                }
                                UpdateDownloadPhase.FAILED -> {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("重新下载")
                                }
                                else -> {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("下载并安装")
                                }
                            }
                        }
                    }
                }
            } else if (vm.updateChecked && !vm.updateChecking && vm.updateError == null) {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text("已是最新版本", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp)
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Color(0xFF4F46E5) else Color.White,
        contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun Tag(text: String, color: Color, background: Color) {
    Text(
        text,
        fontSize = 9.sp,
        color = color,
        modifier = Modifier
            .background(background, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun SmallAction(
    text: String,
    color: Color,
    background: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = color),
        modifier = Modifier.height(28.dp)
    ) {
        Text(text, fontSize = 10.sp)
    }
}

private fun avatarColor(uid: Int): Color {
    val palette = listOf(
        Color(0xFF6366F1),
        Color(0xFF8B5CF6),
        Color(0xFF0EA5E9),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFFEC4899)
    )
    return palette[Math.abs(uid) % palette.size]
}

private fun installApk(context: Context, filePath: String?) {
    val file = filePath?.let { File(it) }
    if (file == null || !file.isFile || file.length() <= 0) {
        Toast.makeText(context, "安装包不存在，请重新下载", Toast.LENGTH_SHORT).show()
        return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        Toast.makeText(context, "请允许 MM 管理 安装未知应用后再次点击安装", Toast.LENGTH_LONG).show()
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        return
    }
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toast.makeText(context, "无法启动安装程序", Toast.LENGTH_SHORT).show()
    }
}

private fun formatBytes(size: Long): String {
    if (size <= 0) return "0 B"
    if (size < 1024) return "$size B"
    if (size < 1024 * 1024) return "${size / 1024} KB"
    return String.format("%.1f MB", size / 1024f / 1024f)
}

private fun formatSize(size: Long): String {
    if (size <= 0) return "大小未知"
    if (size < 1024 * 1024) return "${size / 1024} KB"
    return String.format("%.1f MB", size / 1024f / 1024f)
}
