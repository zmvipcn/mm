package cn.zmvip.mm.admin.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebView
import android.webkit.WebChromeClient
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import cn.zmvip.mm.admin.BuildConfig
import cn.zmvip.mm.admin.MainViewModel
import cn.zmvip.mm.admin.SharedFile
import cn.zmvip.mm.admin.data.AdminApi
import cn.zmvip.mm.admin.data.AdminStats
import cn.zmvip.mm.admin.data.AdminUser
import cn.zmvip.mm.admin.data.ApiKeyInfo
import cn.zmvip.mm.admin.data.AppRelease
import cn.zmvip.mm.admin.data.Feedback
import cn.zmvip.mm.admin.data.FileEntry
import cn.zmvip.mm.admin.data.Notice
import cn.zmvip.mm.admin.data.Perm
import cn.zmvip.mm.admin.data.UpdateDownloadPhase
import cn.zmvip.mm.admin.data.UpdateDownloadState
import cn.zmvip.mm.admin.data.apiScopeLabel
import cn.zmvip.mm.admin.data.canAny
import cn.zmvip.mm.admin.data.hasAnyPermission
import cn.zmvip.mm.admin.data.hasPermission
import coil.compose.AsyncImage
import cn.zmvip.mm.admin.data.formatTime
import cn.zmvip.mm.admin.data.groupLabel
import cn.zmvip.mm.admin.data.platformLabel
import cn.zmvip.mm.admin.data.roleLabel
import cn.zmvip.mm.admin.data.roleRank
import cn.zmvip.mm.admin.data.statusLabel
import kotlinx.coroutines.launch
import java.io.File

private val HeaderBrush = Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF9333EA)))
private val SoftBackground = Color(0xFFF6F6FB)
private val LineColor = Color(0xFFEDEDF4)

private val platformOptions = listOf(
    "android" to "Android",
    "android-admin" to "Android 管理端",
    "harmony" to "HarmonyOS",
    "harmony-admin" to "HarmonyOS 管理端",
    "ios" to "iOS"
)

private val targetOptions = listOf(
    "test" to "测试用户",
    "trial" to "尝鲜用户",
    "formal" to "正式用户",
    "all" to "全部用户"
)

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
                        textAlign = TextAlign.Center,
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
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val permissions: List<String> = emptyList()
) {
    fun allowed(user: AdminUser?): Boolean =
        user != null && (permissions.isEmpty() || user.hasAnyPermission(permissions))
}

private data class MoreSpec(
    val key: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val permissions: List<String>
) {
    fun allowed(user: AdminUser?): Boolean =
        user != null && (permissions.isEmpty() || user.hasAnyPermission(permissions))
}

private const val PUBLIC_API_DOCS = "https://mm.zmvip.cn/api-docs"
private const val WEB_ADMIN_URL = "https://mm.zmvip.cn/admin"
private const val PUBLIC_SITE_URL = "https://mm.zmvip.cn"

private val tabs = listOf(
    TabSpec("概览", "管理概览", Icons.Rounded.Dashboard, listOf(Perm.DASHBOARD_VIEW)),
    TabSpec("用户", "用户管理", Icons.Rounded.People, listOf(Perm.USERS_VIEW)),
    TabSpec("消息", "消息", Icons.Rounded.Email, listOf(Perm.NOTICES_VIEW, Perm.FEEDBACK_VIEW, Perm.SUBSCRIPTIONS_VIEW)),
    TabSpec("文件", "文件", Icons.Rounded.Folder, listOf(Perm.APPS_VIEW, Perm.FILES_VIEW)),
    TabSpec("更多", "更多", Icons.Rounded.Apps)
)

private val moreSections = listOf(
    MoreSpec("mini", "小程序", Icons.Rounded.Apps, listOf(Perm.MINIAPPS_VIEW)),
    MoreSpec("push", "推送配置", Icons.Rounded.Notifications, listOf(Perm.PUSH_VIEW)),
    MoreSpec("sites", "网站授权", Icons.Rounded.VerifiedUser, listOf(Perm.SITES_VIEW)),
    MoreSpec("api", "API", Icons.Rounded.Lock, listOf(Perm.API_KEYS_VIEW)),
    MoreSpec("system", "系统配置", Icons.Rounded.Settings, listOf(Perm.SETTINGS_VIEW)),
    MoreSpec("info", "系统信息", Icons.Rounded.Info, listOf(Perm.SYSTEM_INFO)),
    MoreSpec("email", "邮箱配置", Icons.Rounded.Email, listOf(Perm.SETTINGS_VIEW)),
    MoreSpec("sms", "短信配置", Icons.Rounded.Sms, listOf(Perm.SETTINGS_VIEW))
)

@Composable
private fun MainView(vm: MainViewModel) {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val allowedTabs = tabs.indices.filter { tabs[it].allowed(vm.user) }
    LaunchedEffect(vm.user?.uid, vm.user?.permissions, vm.tab) {
        if (vm.user != null && vm.tab !in allowedTabs) {
            vm.selectTab(allowedTabs.firstOrNull() ?: vm.firstAllowedTab())
        }
    }
    LaunchedEffect(vm.fileToOpen) {
        val shared = vm.fileToOpen ?: return@LaunchedEffect
        openSharedFile(context, shared)
        vm.consumeFileToOpen()
    }
    Box(modifier = Modifier.fillMaxSize()) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = vm.tab == 0,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.fillMaxWidth(0.88f),
                    drawerContainerColor = SoftBackground,
                    windowInsets = WindowInsets(0, 0, 0, 0)
                ) {
                    ProfileTab(vm)
                }
            }
        ) {
            Scaffold(
                containerColor = SoftBackground,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                        allowedTabs.forEach { index ->
                            val spec = tabs[index]
                            NavigationBarItem(
                                selected = vm.tab == index,
                                onClick = { vm.selectTab(index) },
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
                    Header(vm, onOpenProfile = { scope.launch { drawerState.open() } })
                    Banner(vm)
                    Box(modifier = Modifier.weight(1f)) {
                        when (if (vm.tab in allowedTabs) vm.tab else allowedTabs.firstOrNull() ?: -1) {
                            0 -> OverviewTab(vm)
                            1 -> UsersTab(vm)
                            2 -> MessageTab(vm)
                            3 -> FileTab(vm)
                            4 -> MoreTab(vm)
                        }
                    }
                }
            }
        }
        vm.browserUrl?.let { url ->
            InAppBrowserScreen(
                url = url,
                token = AdminApi.token,
                user = vm.user,
                onDismiss = { vm.closeBrowser() }
            )
        }
    }
}

@Composable
private fun FileTab(vm: MainViewModel) {
    val pages = buildList {
        if (vm.user?.hasPermission(Perm.APPS_VIEW) == true) add("apps")
        if (vm.user?.hasPermission(Perm.FILES_VIEW) == true) add("files")
    }
    if (pages.isEmpty()) return
    val current = if (vm.filePage in pages) vm.filePage else pages.first()
    LaunchedEffect(current) {
        if (current != vm.filePage) vm.selectFilePage(current)
    }
    val pageIndex = pages.indexOf(current).coerceAtLeast(0)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .swipeTabs(
                onLeft = { vm.selectFilePage(pages[(pageIndex + 1) % pages.size]) },
                onRight = { vm.selectFilePage(pages[(pageIndex + pages.size - 1) % pages.size]) }
            )
    ) {
        if (pages.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if ("apps" in pages) FilterChip("客户端版本", current == "apps", { vm.selectFilePage("apps") })
                if ("files" in pages) FilterChip("文件管理", current == "files", { vm.selectFilePage("files") })
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            if (current == "apps") AppsTab(vm) else FilesScreen(vm)
        }
    }
}

@Composable
private fun MessageTab(vm: MainViewModel) {
    val pages = buildList {
        if (vm.user?.hasPermission(Perm.NOTICES_VIEW) == true) add("notices")
        if (vm.user?.hasPermission(Perm.FEEDBACK_VIEW) == true) add("feedback")
        if (vm.user?.hasPermission(Perm.SUBSCRIPTIONS_VIEW) == true) add("subscriptions")
    }
    if (pages.isEmpty()) return
    val current = if (vm.messagePage in pages) vm.messagePage else pages.first()
    LaunchedEffect(current) {
        if (current != vm.messagePage) vm.selectMessagePage(current)
    }
    val pageIndex = pages.indexOf(current).coerceAtLeast(0)
    val hasH5Admin = vm.user?.hasPermission(Perm.MINIAPPS_SIGNUP_VIEW) == true
    Column(
        modifier = Modifier
            .fillMaxSize()
            .swipeTabs(
                onLeft = { vm.selectMessagePage(pages[(pageIndex + 1) % pages.size]) },
                onRight = { vm.selectMessagePage(pages[(pageIndex + pages.size - 1) % pages.size]) }
            )
    ) {
        if (pages.size > 1 || hasH5Admin) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasH5Admin) FilterChip("小程序后台", false, { vm.openBrowser("$WEB_ADMIN_URL?menu=minibackends") })
                if ("notices" in pages) FilterChip("通知消息", current == "notices", { vm.selectMessagePage("notices") })
                if ("feedback" in pages) FilterChip("用户反馈", current == "feedback", { vm.selectMessagePage("feedback") })
                if ("subscriptions" in pages) FilterChip("订阅号", current == "subscriptions", { vm.selectMessagePage("subscriptions") })
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            when (current) {
                "feedback" -> FeedbackTab(vm)
                "subscriptions" -> SubscriptionsTab(vm)
                else -> NoticesTab(vm)
            }
        }
    }
}

@Composable
private fun MoreTab(vm: MainViewModel) {
    val sections = moreSections.filter { it.allowed(vm.user) }
    val current = sections.firstOrNull { it.key == vm.moreSection } ?: sections.firstOrNull()
    LaunchedEffect(current?.key) {
        if (current != null && current.key != vm.moreSection) vm.selectMoreSection(current.key)
    }
    if (current == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("当前账号没有更多模块权限", fontSize = 12.sp, color = Color(0xFF9CA3AF))
        }
        return
    }
    Row(modifier = Modifier.fillMaxSize()) {
        Surface(color = Color.White, modifier = Modifier
            .width(96.dp)
            .fillMaxHeight()) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                sections.forEach { spec ->
                    MoreRailItem(
                        label = spec.label,
                        icon = spec.icon,
                        selected = current.key == spec.key,
                        onClick = { vm.selectMoreSection(spec.key) }
                    )
                }
            }
        }
        Box(modifier = Modifier
            .weight(1f)
            .fillMaxHeight()) {
            when (current.key) {
                "mini" -> MiniAppsFrontendScreen(vm)
                "push" -> PushConfigScreen(vm)
                "sites" -> SitesScreen(vm)
                "system" -> SettingsScreen(vm)
                "info" -> SystemInfoScreen(vm)
                "email" -> EmailSettingsScreen(vm)
                "sms" -> SmsSettingsScreen(vm)
                else -> ApiKeysTab(vm)
            }
        }
    }
}

@Composable
private fun MiniAppsFrontendScreen(vm: MainViewModel) {
    LaunchedEffect(Unit) { if (vm.miniApps.isEmpty()) vm.refreshMiniApps() }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("小程序前台", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    "所有小程序的前台入口，点卡片直接打开",
                    fontSize = 10.sp,
                    color = Color(0xFF9CA3AF)
                )
            }
            TextButton(onClick = { vm.refreshMiniApps() }) { Text("刷新", fontSize = 12.sp) }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFEEF2FF),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("小程序后台", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4338CA))
                    Text(
                        "带后台的小程序独立列在一个页面，进入各自后台",
                        fontSize = 10.sp,
                        color = Color(0xFF6366F1)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { vm.openBrowser("$WEB_ADMIN_URL?menu=minibackends") },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) { Text("进入", fontSize = 12.sp) }
            }
        }
        if (vm.miniAppsLoading && vm.miniApps.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (vm.miniApps.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无已发布的小程序", fontSize = 12.sp, color = Color(0xFF9CA3AF))
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.miniApps, key = { it.id }) { app ->
                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    app.name.ifBlank { app.appId },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Tag("v${app.version}", Color(0xFF4F46E5), Color(0xFFEEF2FF))
                            }
                            Text(
                                app.appId,
                                fontSize = 10.sp,
                                color = Color(0xFF9CA3AF),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            if (app.description.isNotBlank()) {
                                Text(
                                    app.description,
                                    fontSize = 11.sp,
                                    color = Color(0xFF4B5563),
                                    modifier = Modifier.padding(top = 6.dp),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                modifier = Modifier.padding(top = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    app.entryUrl,
                                    fontSize = 9.5.sp,
                                    color = Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { if (app.entryUrl.isNotBlank()) vm.openBrowser(app.entryUrl) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    enabled = app.entryUrl.isNotBlank()
                                ) { Text("打开", fontSize = 12.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreRailItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) Color(0xFFEEF0FF) else Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) Color(0xFF4F46E5) else Color(0xFF94A3B8),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) Color(0xFF4F46E5) else Color(0xFF64748B),
            maxLines = 1
        )
    }
}

private fun headerTitle(vm: MainViewModel): String = when (vm.tab) {
    2 -> when (vm.messagePage) {
        "feedback" -> "用户反馈"
        "subscriptions" -> "订阅号"
        else -> "通知消息"
    }
    3 -> if (vm.filePage == "files") "文件管理" else "客户端版本"
    4 -> "更多"
    else -> tabs[vm.tab].title
}

private fun moreSectionTitle(section: String): String =
    moreSections.firstOrNull { it.key == section }?.label ?: "更多"

@Composable
private fun HeaderIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun Header(vm: MainViewModel, onOpenProfile: () -> Unit) {
    val me = vm.user
    Box(modifier = Modifier.background(HeaderBrush)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (vm.tab == 0 && me != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenProfile)
                        .padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AdminAvatar(me.displayName, me.avatar, me.uid, 32.dp, 14)
                    Spacer(Modifier.width(7.dp))
                    Column {
                        Text(
                            me.displayName,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "UID ${me.uid} · ${roleLabel(me.role)}",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    subtitle(vm),
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 9.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Text(
                    headerTitle(vm),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    subtitle(vm),
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            HeaderIconButton(onClick = { vm.refresh() }) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "刷新",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

private fun subtitle(vm: MainViewModel): String {
    val stats = vm.stats
    return when (vm.tab) {
        0 -> if (stats != null) "管理概览 · ${stats.users} 位用户 · ${stats.online} 人在线" else "管理概览"
        1 -> "用户总数 ${vm.userTotal}"
        2 -> if (vm.messagePage == "feedback") "待处理 ${stats?.feedbackPending ?: 0} 条" else "系统通知与第三方网站推送"
        3 -> if (vm.filePage == "files") {
            "共 ${vm.fileTotal} 个文件 · ${formatSize(vm.fileTotalSize)}"
        } else {
            "已登记 ${stats?.apps ?: 0} 个版本"
        }
        4 -> when (vm.moreSection) {
            "push" -> "厂商推送与桌面角标配置"
            "sites" -> "网站授权 · 共 ${vm.sites.size} 个接入网站"
            "api" -> "API 密钥 · 共 ${vm.apiKeyTotal} 个"
            "system" -> "站点信息与功能开关"
            "info" -> "运行状态与数据统计"
            "email" -> "SMTP 发件服务"
            else -> "阿里云 / 腾讯云短信"
        }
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
                    "管理端安装包不对外公开，仅可在「我的 → 文件管理 → 管理端安装包」中上传与下载。",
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

/* ---------------------------------- Users ---------------------------------- */

@Composable
private fun UsersTab(vm: MainViewModel) {
    var query by remember { mutableStateOf(vm.userQuery) }
    var showCreate by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<AdminUser?>(null) }
    var resetTarget by remember { mutableStateOf<AdminUser?>(null) }
    var deleteTarget by remember { mutableStateOf<AdminUser?>(null) }
    val canCreate = vm.user?.hasPermission(Perm.USERS_CREATE) == true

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
        if (canCreate) {
            Button(
                onClick = { showCreate = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(42.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("新建用户", fontSize = 13.sp)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("全部状态", vm.userStatus == "", { vm.filterUsers("") })
            FilterChip("正常", vm.userStatus == "1", { vm.filterUsers("1") })
            FilterChip("已禁用", vm.userStatus == "0", { vm.filterUsers("0") })
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("全部角色", vm.userRoleFilter == "", { vm.filterUserRole("") })
            FilterChip("普通用户", vm.userRoleFilter == "user", { vm.filterUserRole("user") })
            FilterChip("管理员", vm.userRoleFilter == "admin", { vm.filterUserRole("admin") })
            FilterChip("超管", vm.userRoleFilter == "super_admin", { vm.filterUserRole("super_admin") })
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("全部分组", vm.userGroupFilter == "", { vm.filterUserGroup("") })
            FilterChip("测试", vm.userGroupFilter == "test", { vm.filterUserGroup("test") })
            FilterChip("尝鲜", vm.userGroupFilter == "trial", { vm.filterUserGroup("trial") })
            FilterChip("正式", vm.userGroupFilter == "formal", { vm.filterUserGroup("formal") })
            TextButton(onClick = { query = ""; vm.resetUserFilters() }) {
                Text("重置", fontSize = 11.sp)
            }
        }
        if (vm.usersLoading && vm.users.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.users, key = { it.uid }) { item ->
                    UserCard(
                        vm, item,
                        onEdit = { editTarget = item },
                        onWallet = { vm.openWallet(item) },
                        onReset = { resetTarget = item },
                        onDelete = { deleteTarget = item }
                    )
                }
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

    if (showCreate) {
        CreateUserDialog(vm) { showCreate = false }
    }
    editTarget?.let { target ->
        EditUserDialog(vm, target) { editTarget = null }
    }
    resetTarget?.let { target ->
        ResetPasswordDialog(vm, target) { resetTarget = null }
    }
    deleteTarget?.let { target ->
        DeleteUserDialog(vm, target) { deleteTarget = null }
    }
    vm.walletTarget?.let { target ->
        AdminWalletDialog(vm, target)
    }
}

@Composable
private fun UserCard(
    vm: MainViewModel,
    item: AdminUser,
    onEdit: () -> Unit,
    onWallet: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    val me = vm.user
    val viewerRank = roleRank(me?.role ?: "")
    val canManage = viewerRank > roleRank(item.role)
    val canEdit = (canManage || item.uid == me?.uid) && me?.hasPermission(Perm.USERS_EDIT) == true
    val canToggle = canManage && me?.hasPermission(Perm.USERS_STATUS) == true
    val canWallet = canManage && me?.hasPermission(Perm.USERS_WALLET_VIEW) == true
    val canReset = (item.uid == me?.uid || canManage) && me?.hasPermission(Perm.USERS_RESET_PASSWORD) == true
    val canDelete = canManage && item.uid != 1000 && me?.hasPermission(Perm.USERS_DELETE) == true
    val canChangeRole = me?.role == "super_admin" && canManage
    val hasActions = canToggle || canEdit || canWallet || canReset || canChangeRole || canDelete
    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AdminAvatar(item.displayName, item.avatar, item.uid, 44.dp, 18)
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
            }
            if (hasActions) {
                HorizontalDivider(color = LineColor, modifier = Modifier.padding(vertical = 10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (canToggle) {
                        SmallAction(
                            if (item.status == 1) "禁用" else "启用",
                            if (item.status == 1) Color(0xFFB91C1C) else Color(0xFF047857),
                            if (item.status == 1) Color(0xFFFEE2E2) else Color(0xFFECFDF5),
                            vm.actionUid != item.uid
                        ) { vm.toggleUser(item) }
                    }
                    if (canEdit) {
                        SmallAction("编辑", Color(0xFF4F46E5), Color(0xFFEEF0FF), vm.actionUid != item.uid, onEdit)
                    }
                    if (canWallet) {
                        SmallAction("M豆", Color(0xFFB45309), Color(0xFFFEF3C7), !vm.walletBusy, onWallet)
                    }
                    if (canReset) {
                        SmallAction("重置密码", Color(0xFF0EA5E9), Color(0xFFE0F2FE), vm.actionUid != item.uid, onReset)
                    }
                    if (canChangeRole) {
                        SmallAction(
                            if (item.role == "admin") "取消管理" else "设为管理",
                            Color(0xFF8B5CF6),
                            Color(0xFFF3E8FF),
                            vm.actionUid != item.uid
                        ) { vm.toggleRole(item) }
                    }
                    if (canDelete) {
                        SmallAction("删除", Color(0xFFB91C1C), Color(0xFFFEE2E2), vm.actionUid != item.uid, onDelete)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminWalletDialog(vm: MainViewModel, target: AdminUser) {
    val context = LocalContext.current
    var mode by remember(target.uid) { mutableStateOf("add") }
    var amount by remember(target.uid) { mutableStateOf("") }
    var remark by remember(target.uid) { mutableStateOf("") }
    var tradePassword by remember(target.uid) { mutableStateOf("") }
    var errorText by remember(target.uid) { mutableStateOf<String?>(null) }
    val canAdjust = vm.user?.hasPermission(Perm.USERS_WALLET_ADJUST) == true

    AlertDialog(
        onDismissRequest = { vm.closeWallet() },
        title = { Text("M豆管理 · ${target.displayName}", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Surface(shape = RoundedCornerShape(14.dp), color = Color(0xFFFEF3C7)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("当前余额", fontSize = 11.5.sp, color = Color(0xFF92400E))
                            Text(
                                "UID ${target.uid} · @${target.username}",
                                fontSize = 10.5.sp,
                                color = Color(0xFFB45309).copy(alpha = 0.8f)
                            )
                        }
                        Text(
                            "${vm.walletInfo?.balance ?: 0} M豆",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF92400E)
                        )
                    }
                }
                if (vm.walletLoading) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (canAdjust) {
                    DialogLabel("调整方式")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip("增加", mode == "add") { mode = "add" }
                        FilterChip("扣除", mode == "deduct") { mode = "deduct" }
                    }
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { input -> amount = input.filter { it.isDigit() }.take(10) },
                        label = { Text("数量（M豆）") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                    OutlinedTextField(
                        value = remark,
                        onValueChange = { remark = it.take(60) },
                        label = { Text("备注（选填）") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                    OutlinedTextField(
                        value = tradePassword,
                        onValueChange = { input -> tradePassword = input.filter { it.isDigit() }.take(6) },
                        label = { Text("交易密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                    Text(
                        "敏感操作需验证交易密码，可在「我的 - 交易密码」设置或修改。",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                } else {
                    Text(
                        "当前账号仅有查看 M豆 的权限，不能调整余额。",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
                val message = errorText ?: vm.walletError
                if (message != null) {
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (canAdjust) {
                TextButton(
                    enabled = !vm.walletLoading && !vm.walletBusy,
                    onClick = {
                        val value = amount.toLongOrNull()
                        if (value == null || value <= 0) {
                            errorText = "请输入大于 0 的数量"
                            return@TextButton
                        }
                        if (tradePassword.length != 6) {
                            errorText = "请输入 6 位数字交易密码"
                            return@TextButton
                        }
                        val signed = if (mode == "add") value else -value
                        vm.adjustWallet(signed, remark, tradePassword) { err ->
                            if (err == null) {
                                Toast.makeText(context, "M豆已调整", Toast.LENGTH_SHORT).show()
                                vm.closeWallet()
                            } else {
                                errorText = err
                            }
                        }
                    }
                ) { Text(if (vm.walletBusy) "处理中…" else "确认调整") }
            } else {
                TextButton(onClick = { vm.closeWallet() }) { Text("关闭") }
            }
        },
        dismissButton = {
            TextButton(onClick = { vm.closeWallet() }) { Text("取消") }
        }
    )
}

@Composable
private fun CreateUserDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("user") }
    var group by remember { mutableStateOf("test") }
    val isSuper = vm.user?.role == "super_admin"
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建用户") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("用户名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("昵称（可选）") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("初始密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                DialogLabel("角色")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("普通用户", role == "user", { role = "user" })
                    if (isSuper) {
                        FilterChip("管理员", role == "admin", { role = "admin" })
                    }
                }
                DialogLabel("分组")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("测试", group == "test", { group = "test" })
                    FilterChip("尝鲜", group == "trial", { group = "trial" })
                    FilterChip("正式", group == "formal", { group = "formal" })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !vm.busy,
                onClick = {
                    if (username.isBlank() || password.length < 6) {
                        Toast.makeText(context, "请填写用户名和至少 6 位密码", Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    vm.createUser(username, nickname, password, role, group)
                    onDismiss()
                }
            ) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun EditUserDialog(vm: MainViewModel, target: AdminUser, onDismiss: () -> Unit) {
    var nickname by remember { mutableStateOf(target.nickname ?: "") }
    var realName by remember { mutableStateOf(target.realName ?: "") }
    var phone by remember { mutableStateOf(target.phone ?: "") }
    var email by remember { mutableStateOf(target.email ?: "") }
    var signature by remember { mutableStateOf(target.signature ?: "") }
    var role by remember { mutableStateOf(target.role) }
    var group by remember { mutableStateOf(target.userGroup) }
    val canAdjustRole = vm.user?.role == "super_admin" &&
        roleRank(vm.user?.role ?: "") > roleRank(target.role)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑用户 · UID ${target.uid}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("昵称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = realName,
                    onValueChange = { realName = it },
                    label = { Text("真实姓名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("手机号") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("邮箱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = signature,
                    onValueChange = { signature = it },
                    label = { Text("个性签名") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (canAdjustRole) {
                    DialogLabel("角色")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip("普通用户", role == "user", { role = "user" })
                        FilterChip("管理员", role == "admin", { role = "admin" })
                    }
                }
                DialogLabel("分组")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("测试", group == "test", { group = "test" })
                    FilterChip("尝鲜", group == "trial", { group = "trial" })
                    FilterChip("正式", group == "formal", { group = "formal" })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = vm.actionUid == 0,
                onClick = {
                    vm.editUser(target, nickname, realName, phone, email, signature, role, group)
                    onDismiss()
                }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ResetPasswordDialog(vm: MainViewModel, target: AdminUser, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var tradePassword by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("重置密码 · ${target.displayName}") },
        text = {
            Column {
                Text(
                    "将给该用户设置新的登录密码，请输入两次；最后一项是你自己的交易密码，用于验证管理员身份。",
                    fontSize = 11.sp,
                    color = Color(0xFF64748B),
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("新登录密码（给该用户）") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("确认新登录密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = tradePassword,
                    onValueChange = { input -> tradePassword = input.filter { it.isDigit() }.take(6) },
                    label = { Text("你的交易密码（6 位数字）") },
                    supportingText = { Text("不是给用户设置的新密码，请勿填错", fontSize = 10.sp) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                errorText?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = vm.actionUid == 0,
                onClick = {
                    if (password.length < 6 || password != confirm) {
                        Toast.makeText(context, "两次密码需一致且不少于 6 位", Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    if (tradePassword.length != 6) {
                        errorText = "请输入 6 位数字交易密码"
                        return@TextButton
                    }
                    vm.resetUserPassword(target, password, tradePassword) { err ->
                        if (err == null) onDismiss() else errorText = err
                    }
                }
            ) { Text("重置") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun DeleteUserDialog(vm: MainViewModel, target: AdminUser, onDismiss: () -> Unit) {
    var tradePassword by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("删除用户") },
        text = {
            Column {
                Text(
                    "确定删除用户 ${target.displayName}（UID ${target.uid}）？删除后不可恢复。",
                    fontSize = 12.5.sp
                )
                OutlinedTextField(
                    value = tradePassword,
                    onValueChange = { input -> tradePassword = input.filter { it.isDigit() }.take(6) },
                    label = { Text("交易密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                )
                Text(
                    "请输入你的 6 位交易密码以确认此操作。",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
                errorText?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = vm.actionUid == 0,
                onClick = {
                    if (tradePassword.length != 6) {
                        errorText = "请输入 6 位数字交易密码"
                        return@TextButton
                    }
                    vm.deleteUser(target, tradePassword) { err ->
                        if (err == null) onDismiss() else errorText = err
                    }
                }
            ) { Text("删除", color = Color(0xFFB91C1C)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun TradePasswordDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val hasPassword = vm.selfWallet?.tradePasswordSet == true
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { vm.clearTradePasswordError() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hasPassword) "修改交易密码" else "设置交易密码") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "交易密码为 6 位数字，用于删除用户、重置密码、调整 M豆等敏感操作。",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasPassword) {
                    OutlinedTextField(
                        value = oldPassword,
                        onValueChange = { input -> oldPassword = input.filter { it.isDigit() }.take(6) },
                        label = { Text("原交易密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    )
                }
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { input -> newPassword = input.filter { it.isDigit() }.take(6) },
                    label = { Text("新交易密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { input -> confirm = input.filter { it.isDigit() }.take(6) },
                    label = { Text("确认新交易密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                val message = errorText ?: vm.tradePasswordError
                if (message != null) {
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !vm.tradePasswordBusy,
                onClick = {
                    if (newPassword.length != 6) {
                        errorText = "交易密码需为 6 位数字"
                        return@TextButton
                    }
                    if (newPassword != confirm) {
                        errorText = "两次输入的交易密码不一致"
                        return@TextButton
                    }
                    if (hasPassword && oldPassword.length != 6) {
                        errorText = "请输入原交易密码"
                        return@TextButton
                    }
                    vm.saveTradePassword(newPassword, if (hasPassword) oldPassword else "") { err ->
                        if (err == null) onDismiss() else errorText = err
                    }
                }
            ) { Text(if (vm.tradePasswordBusy) "处理中…" else "确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/* -------------------------------- Messages --------------------------------- */

@Composable
private fun NoticesTab(vm: MainViewModel) {
    var compose by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Notice?>(null) }
    val canCreate = vm.user?.hasPermission(Perm.NOTICES_CREATE) == true
    val canDelete = vm.user?.hasPermission(Perm.NOTICES_DELETE) == true

    Column(modifier = Modifier.fillMaxSize()) {
        if (canCreate) {
            Button(
                onClick = { compose = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(42.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("新建通知消息", fontSize = 13.sp)
            }
        }
        if (vm.noticesLoading && vm.notices.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (vm.notices.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无通知消息", fontSize = 12.sp, color = Color(0xFF9CA3AF))
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.notices, key = { it.id }) { item ->
                    NoticeCard(item, canDelete = canDelete, onDelete = { deleteTarget = item })
                }
                if (vm.notices.size < vm.noticeTotal) {
                    item {
                        TextButton(onClick = { vm.loadMoreNotices() }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (vm.noticesLoading) "加载中…" else "加载更多", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    if (compose) {
        NoticeComposeDialog(vm) { compose = false }
    }
    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "删除通知",
            message = "确定删除「${target.title}」？已发送到用户会话的消息不会被撤回。",
            confirmLabel = "删除",
            onConfirm = { vm.deleteNotice(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun NoticeCard(item: Notice, canDelete: Boolean, onDelete: () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(
                    groupLabel(item.targetGroup).ifEmpty { item.targetGroup },
                    Color(0xFF4F46E5),
                    Color(0xFFEEF0FF)
                )
                Text(
                    "${item.userCount} 人",
                    fontSize = 10.sp,
                    color = Color(0xFF9CA3AF),
                    modifier = Modifier.padding(start = 8.dp)
                )
                Spacer(Modifier.weight(1f))
                Text(formatTime(item.createdAt), fontSize = 10.sp, color = Color(0xFF9CA3AF))
            }
            Text(
                item.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                item.content,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (item.sites.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF8FAFC),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(
                        "同步网站：${item.sites}",
                        fontSize = 10.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
            if (canDelete) {
                Row(modifier = Modifier.padding(top = 8.dp)) {
                    Spacer(Modifier.weight(1f))
                    SmallAction("删除", Color(0xFFB91C1C), Color(0xFFFEE2E2), true, onDelete)
                }
            }
        }
    }
}

@Composable
private fun NoticeComposeDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var group by remember { mutableStateOf("all") }
    var sendUsers by remember { mutableStateOf(true) }
    val siteIds = remember { mutableStateListOf<Long>() }
    LaunchedEffect(Unit) { vm.loadNoticeSites() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建通知消息") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("内容") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
                DialogLabel("本站用户分组")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    targetOptions.forEach { (value, label) ->
                        FilterChip(label, group == value, { group = value })
                    }
                }
                SwitchRow("发送给本站用户", "以系统通知会话推送到消息列表", sendUsers) { sendUsers = it }
                DialogLabel("同步推送到第三方网站")
                if (vm.noticeSites.isEmpty()) {
                    Text(
                        "暂无获得系统消息授权的网站，请先在「更多 → 网站授权」中开启。",
                        fontSize = 11.sp,
                        color = Color(0xFF9CA3AF)
                    )
                } else {
                    vm.noticeSites.forEach { site ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (siteIds.contains(site.id)) siteIds.remove(site.id) else siteIds.add(site.id)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(site.name, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    site.domains,
                                    fontSize = 10.sp,
                                    color = Color(0xFF9CA3AF),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = siteIds.contains(site.id),
                                onCheckedChange = { checked ->
                                    if (checked) siteIds.add(site.id) else siteIds.remove(site.id)
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !vm.noticeSending,
                onClick = {
                    if (title.isBlank() || content.isBlank()) {
                        Toast.makeText(context, "请填写标题和内容", Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    vm.createNotice(title, content, group, sendUsers, siteIds.toList()) { error ->
                        if (error == null) onDismiss()
                    }
                }
            ) { Text(if (vm.noticeSending) "发送中…" else "发送通知") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/* -------------------------------- Site Auth -------------------------------- */

@Composable
private fun SitesScreen(vm: MainViewModel) {
    val canEdit = vm.user?.hasPermission(Perm.SITES_EDIT) == true
    LaunchedEffect(Unit) { vm.refreshSites() }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("接入本站 API 的网站", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(
                    "勾选后允许对应网站接收系统消息或获取 APP 推送",
                    fontSize = 10.sp,
                    color = Color(0xFF9CA3AF)
                )
            }
            TextButton(onClick = { vm.refreshSites() }) { Text("刷新", fontSize = 12.sp) }
        }
        if (vm.sitesLoading && vm.sites.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (vm.sites.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "暂无接入网站，请先在「API」中创建密钥并配置安全域名",
                    fontSize = 12.sp,
                    color = Color(0xFF9CA3AF)
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.sites, key = { it.id }) { site ->
                    Surface(shape = RoundedCornerShape(18.dp), color = Color.White) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    site.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Tag(
                                    if (site.status == 1) "已接入" else "已停用",
                                    if (site.status == 1) Color(0xFF047857) else Color(0xFF6B7280),
                                    if (site.status == 1) Color(0xFFECFDF5) else Color(0xFFF0F0F7)
                                )
                            }
                            Text(
                                site.domains.ifBlank { "未配置安全域名" },
                                fontSize = 10.sp,
                                color = Color(0xFF4F46E5),
                                modifier = Modifier.padding(top = 3.dp)
                            )
                            Text(
                                "最近调用：${site.lastUsedAt?.let { formatTime(it) } ?: "暂无"}",
                                fontSize = 10.sp,
                                color = Color(0xFF9CA3AF),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            if (canEdit) {
                                SwitchRow(
                                    "系统消息推送",
                                    "允许本站向该网站推送定向通知",
                                    site.allowNotice
                                ) { vm.toggleSite(site, allowNotice = it) }
                                SwitchRow(
                                    "APP 推送",
                                    "允许该网站获取本站上传的客户端",
                                    site.allowApp
                                ) { vm.toggleSite(site, allowApp = it) }
                            } else {
                                Text(
                                    "系统消息推送：${if (site.allowNotice) "已允许" else "未允许"} · APP 推送：${if (site.allowApp) "已允许" else "未允许"}",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF64748B),
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/* -------------------------------- Feedback --------------------------------- */

@Composable
private fun FeedbackTab(vm: MainViewModel) {
    var query by remember { mutableStateOf(vm.feedbackQuery) }
    var replyTarget by remember { mutableStateOf<Feedback?>(null) }
    var deleteTarget by remember { mutableStateOf<Feedback?>(null) }
    val canEdit = vm.user?.hasPermission(Perm.FEEDBACK_EDIT) == true
    val canDelete = vm.user?.hasPermission(Perm.FEEDBACK_DELETE) == true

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
                placeholder = { Text("搜索反馈内容 / 用户", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { vm.searchFeedback(query) },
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
            FilterChip("全部", vm.feedbackStatus == "", { vm.filterFeedback("") })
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
                items(vm.feedback, key = { it.id }) { item ->
                    FeedbackCard(
                        vm, item,
                        canEdit = canEdit,
                        canDelete = canDelete,
                        onReply = { replyTarget = item },
                        onDelete = { deleteTarget = item }
                    )
                }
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

    replyTarget?.let { target ->
        FeedbackReplyDialog(vm, target) { replyTarget = null }
    }
    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "删除反馈",
            message = "确定删除该条反馈？删除后不可恢复。",
            confirmLabel = "删除",
            onConfirm = { vm.deleteFeedback(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun FeedbackCard(
    vm: MainViewModel,
    item: Feedback,
    canEdit: Boolean,
    canDelete: Boolean,
    onReply: () -> Unit,
    onDelete: () -> Unit
) {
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
            val source = buildString {
                append("来源：")
                append(item.sourceName.ifBlank { when (item.sourceType) { "api" -> "第三方网站"; "web" -> "Web 端"; else -> "客户端" } })
                if (item.sourceDomain.isNotBlank()) append(" · ").append(item.sourceDomain)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFF8FAFC),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Text(
                    source,
                    fontSize = 10.sp,
                    color = Color(0xFF64748B),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            if (item.reply.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF6F6FB),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("回复", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6366F1))
                        Text(item.reply, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            }
            if (canEdit || canDelete) {
                Row(modifier = Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (canEdit) {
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
                        SmallAction("回复与编辑", Color(0xFF4F46E5), Color(0xFFEEF0FF), vm.actionFeedbackId != item.id, onReply)
                    }
                    if (canDelete) {
                        Spacer(Modifier.weight(1f))
                        SmallAction("删除", Color(0xFFB91C1C), Color(0xFFFEE2E2), vm.actionFeedbackId != item.id, onDelete)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackReplyDialog(vm: MainViewModel, item: Feedback, onDismiss: () -> Unit) {
    var status by remember { mutableStateOf(item.status) }
    var reply by remember { mutableStateOf(item.reply) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("处理反馈") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(item.content, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DialogLabel("状态")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("待处理", status == "pending", { status = "pending" })
                    FilterChip("处理中", status == "processing", { status = "processing" })
                    FilterChip("已完成", status == "done", { status = "done" })
                }
                DialogLabel("回复内容")
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    placeholder = { Text("给用户的回复（可选）", fontSize = 12.sp) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = vm.actionFeedbackId == 0L,
                onClick = {
                    vm.updateFeedback(item, status, reply)
                    onDismiss()
                }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun siteLabel(vm: MainViewModel, id: Long): String {
    if (id <= 0L) return "全部网站"
    return vm.sites.firstOrNull { it.id == id }?.name ?: "网站 #$id"
}

/* ---------------------------------- Apps ----------------------------------- */

@Composable
private fun AppsTab(vm: MainViewModel) {
    var query by remember { mutableStateOf(vm.appQuery) }
    var showUpload by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<AppRelease?>(null) }
    var pushTarget by remember { mutableStateOf<AppRelease?>(null) }
    var deleteTarget by remember { mutableStateOf<AppRelease?>(null) }
    val context = LocalContext.current
    val canUpload = vm.user?.hasPermission(Perm.APPS_UPLOAD) == true
    val canEdit = vm.user?.hasPermission(Perm.APPS_EDIT) == true
    val canPublish = vm.user?.hasPermission(Perm.APPS_PUBLISH) == true
    val canOffline = vm.user?.hasPermission(Perm.APPS_OFFLINE) == true
    val canDelete = vm.user?.hasPermission(Perm.APPS_DELETE) == true
    LaunchedEffect(Unit) {
        if (vm.user?.hasPermission(Perm.SITES_VIEW) == true) vm.refreshSites()
    }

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
                placeholder = { Text("搜索版本 / 更新说明", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { vm.searchApps(query) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        if (canUpload) {
            Button(
                onClick = { showUpload = true },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(42.dp)
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("上传客户端", fontSize = 13.sp)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("全部平台", vm.appPlatformFilter == "", { vm.filterApps("", vm.appStatusFilter) })
            platformOptions.forEach { (value, label) ->
                FilterChip(label, vm.appPlatformFilter == value, { vm.filterApps(value, vm.appStatusFilter) })
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("全部状态", vm.appStatusFilter == "", { vm.filterApps(vm.appPlatformFilter, "") })
            FilterChip("草稿", vm.appStatusFilter == "draft", { vm.filterApps(vm.appPlatformFilter, "draft") })
            FilterChip("已推送", vm.appStatusFilter == "published", { vm.filterApps(vm.appPlatformFilter, "published") })
            FilterChip("已下线", vm.appStatusFilter == "offline", { vm.filterApps(vm.appPlatformFilter, "offline") })
            TextButton(onClick = { query = ""; vm.searchApps(""); vm.filterApps("", "") }) {
                Text("重置", fontSize = 11.sp)
            }
        }
        if (vm.appsLoading && vm.apps.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.apps, key = { it.id }) { item ->
                    AppCard(
                        vm, item,
                        canEdit = canEdit,
                        canPublish = canPublish,
                        canOffline = canOffline,
                        canDelete = canDelete,
                        onEdit = { editTarget = item },
                        onPush = { pushTarget = item },
                        onDelete = { deleteTarget = item },
                        onDownload = {
                            AdminApi.absolute(item.fileUrl)?.let { openUrl(context, it) }
                                ?: Toast.makeText(context, "暂无下载地址", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showUpload) {
        UploadAppDialog(vm) { showUpload = false }
    }
    editTarget?.let { target ->
        EditAppDialog(vm, target) { editTarget = null }
    }
    pushTarget?.let { target ->
        PushAppDialog(vm, target) { pushTarget = null }
    }
    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "删除版本",
            message = "确定删除 v${target.version}？安装包文件也会一并删除。",
            confirmLabel = "删除",
            onConfirm = { vm.deleteApp(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun AppCard(
    vm: MainViewModel,
    item: AppRelease,
    canEdit: Boolean,
    canPublish: Boolean,
    canOffline: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onPush: () -> Unit,
    onDelete: () -> Unit,
    onDownload: () -> Unit
) {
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
                        "published" -> "已推送"
                        "draft" -> "草稿"
                        else -> "已下线"
                    },
                    if (item.status == "published") Color(0xFF047857) else Color(0xFF6B7280),
                    if (item.status == "published") Color(0xFFECFDF5) else Color(0xFFF0F0F7)
                )
            }
            Text(
                "build ${item.build} · 分组 ${groupLabel(item.targetGroup).ifEmpty { item.targetGroup }} · " +
                    "${if (item.targetSite == 0L) "仅本站" else "网站 " + siteLabel(vm, item.targetSite)} · 下载 ${item.downloads} 次",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            if (item.fileName.isNotBlank()) {
                Text(
                    "${item.fileName} · ${formatSize(item.fileSize)}",
                    fontSize = 10.sp,
                    color = Color(0xFF9CA3AF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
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
            if (canEdit || canPublish || canOffline || canDelete || item.status == "published") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (canEdit) {
                        SmallAction("编辑", Color(0xFF4F46E5), Color(0xFFEEF0FF), vm.actionAppId != item.id, onEdit)
                    }
                    if (canPublish) {
                        SmallAction("推送", Color(0xFF059669), Color(0xFFECFDF5), vm.actionAppId != item.id, onPush)
                    }
                    if (item.status == "published") {
                        SmallAction("下载", Color(0xFF0EA5E9), Color(0xFFE0F2FE), vm.actionAppId != item.id, onDownload)
                        if (canOffline) {
                            SmallAction("下线", Color(0xFFB45309), Color(0xFFFEF3C7), vm.actionAppId != item.id) {
                                vm.offlineRelease(item)
                            }
                        }
                    }
                    if (canDelete) {
                        SmallAction("删除", Color(0xFFB91C1C), Color(0xFFFEE2E2), vm.actionAppId != item.id, onDelete)
                    }
                }
            }
        }
    }
}

@Composable
private fun UploadAppDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var platform by remember { mutableStateOf("android") }
    var version by remember { mutableStateOf("") }
    var build by remember { mutableStateOf("1") }
    var group by remember { mutableStateOf("test") }
    var siteId by remember { mutableStateOf(0L) }
    var changelog by remember { mutableStateOf("") }
    var force by remember { mutableStateOf(false) }
    val canPublish = vm.user?.hasPermission(Perm.APPS_PUBLISH) == true
    var pushNow by remember { mutableStateOf(canPublish) }
    var fileUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = queryDisplayName(context, uri)
        if (!extAllowed(platform, name)) {
            Toast.makeText(context, "文件格式与平台不匹配", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        fileUri = uri
        fileName = name
        if (version.isBlank()) {
            Regex("(\\d+\\.\\d+(?:\\.\\d+)?)").find(name)?.let { version = it.value }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("上传客户端") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DialogLabel("平台")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    platformOptions.forEach { (value, label) ->
                        FilterChip(label, platform == value, { platform = value })
                    }
                }
                Row(modifier = Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = version,
                        onValueChange = { version = it },
                        label = { Text("版本号") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = build,
                        onValueChange = { build = it.filter { ch -> ch.isDigit() } },
                        label = { Text("构建号") },
                        singleLine = true,
                        modifier = Modifier.width(110.dp)
                    )
                }
                DialogLabel("推送分组")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    targetOptions.forEach { (value, label) ->
                        FilterChip(label, group == value, { group = value })
                    }
                }
                DialogLabel("推送去向（单选）")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip("仅本站（APP 内更新）", siteId == 0L, { siteId = 0L })
                    vm.sites.forEach { site ->
                        FilterChip(site.name, siteId == site.id, { siteId = site.id })
                    }
                }
                Text(
                    "单选：仅本站，或某一个合作网站；不会同时推送到所有网站。",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 5.dp)
                )
                DialogLabel("更新说明")
                OutlinedTextField(
                    value = changelog,
                    onValueChange = { changelog = it },
                    placeholder = { Text("本次更新内容", fontSize = 12.sp) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                SwitchRow("强制更新", "客户端必须更新后才能继续使用", force) { force = it }
                if (canPublish) {
                    SwitchRow("上传后立即推送", "上传后推送到所选分组", pushNow) { pushNow = it }
                }
                DialogLabel("安装包")
                OutlinedButton(
                    onClick = { picker.launch("*/*") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(fileName.ifBlank { "选择安装包" }, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (vm.appUploading) {
                    LinearProgressIndicator(
                        progress = if (vm.appUploadTotal > 0) (vm.appUploadDone.toFloat() / vm.appUploadTotal).coerceIn(0f, 1f) else 0f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                    Text(
                        "${formatBytes(vm.appUploadDone)} / ${formatBytes(vm.appUploadTotal)}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !vm.appUploading,
                onClick = {
                    val uri = fileUri
                    val b = build.toIntOrNull() ?: 1
                    if (version.isBlank() || uri == null) {
                        Toast.makeText(context, "请填写版本号并选择安装包", Toast.LENGTH_SHORT).show()
                        return@TextButton
                    }
                    vm.uploadApp(platform, version, b, group, siteId, changelog, force, pushNow, uri, fileName)
                    onDismiss()
                }
            ) { Text(if (pushNow) "上传并推送" else "上传保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun EditAppDialog(vm: MainViewModel, target: AppRelease, onDismiss: () -> Unit) {
    var version by remember { mutableStateOf(target.version) }
    var build by remember { mutableStateOf(target.build.toString()) }
    var group by remember { mutableStateOf(target.targetGroup) }
    var siteId by remember { mutableStateOf(target.targetSite) }
    var status by remember { mutableStateOf(target.status) }
    var changelog by remember { mutableStateOf(target.changelog) }
    var force by remember { mutableStateOf(target.forceUpdate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑版本 · ${platformLabel(target.platform)}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = version,
                        onValueChange = { version = it },
                        label = { Text("版本号") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = build,
                        onValueChange = { build = it.filter { ch -> ch.isDigit() } },
                        label = { Text("构建号") },
                        singleLine = true,
                        modifier = Modifier.width(110.dp)
                    )
                }
                DialogLabel("推送分组")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    targetOptions.forEach { (value, label) ->
                        FilterChip(label, group == value, { group = value })
                    }
                }
                DialogLabel("推送去向（单选）")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip("仅本站（APP 内更新）", siteId == 0L, { siteId = 0L })
                    vm.sites.forEach { site ->
                        FilterChip(site.name, siteId == site.id, { siteId = site.id })
                    }
                }
                Text(
                    "单选：仅本站，或某一个合作网站；不会同时推送到所有网站。",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 5.dp)
                )
                DialogLabel("状态")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip("草稿", status == "draft", { status = "draft" })
                    FilterChip("已推送", status == "published", { status = "published" })
                    FilterChip("已下线", status == "offline", { status = "offline" })
                }
                DialogLabel("更新说明")
                OutlinedTextField(
                    value = changelog,
                    onValueChange = { changelog = it },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                SwitchRow("强制更新", "客户端必须更新后才能继续使用", force) { force = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = vm.actionAppId == 0L,
                onClick = {
                    vm.updateApp(target, version, build.toIntOrNull() ?: target.build, group, siteId, status, changelog, force)
                    onDismiss()
                }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun PushAppDialog(vm: MainViewModel, target: AppRelease, onDismiss: () -> Unit) {
    var group by remember { mutableStateOf(target.targetGroup.ifBlank { "test" }) }
    var siteId by remember { mutableStateOf(target.targetSite) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("推送版本") },
        text = {
            Column {
                Text(
                    "正在推送 ${target.fileName.ifBlank { "v${target.version}" }}（v${target.version}）",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                DialogLabel("目标分组")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    targetOptions.forEach { (value, label) ->
                        FilterChip(label, group == value, { group = value })
                    }
                }
                DialogLabel("推送去向（单选）")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip("仅本站（APP 内更新）", siteId == 0L, { siteId = 0L })
                    vm.sites.forEach { site ->
                        FilterChip(site.name, siteId == site.id, { siteId = site.id })
                    }
                }
                Text(
                    "单选：仅本站，或某一个合作网站；不会同时推送到所有网站。",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 5.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = vm.actionAppId == 0L,
                onClick = {
                    vm.pushApp(target, group, siteId)
                    onDismiss()
                }
            ) { Text("确认推送") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/* ---------------------------------- API Keys -------------------------------- */

@Composable
private fun ApiKeysTab(vm: MainViewModel) {
    val context = LocalContext.current
    var query by remember { mutableStateOf(vm.apiKeyQuery) }
    var showCreate by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<ApiKeyInfo?>(null) }
    var rotateTarget by remember { mutableStateOf<ApiKeyInfo?>(null) }
    var deleteTarget by remember { mutableStateOf<ApiKeyInfo?>(null) }
    var showDocs by remember { mutableStateOf(false) }
    val canCreate = vm.user?.hasPermission(Perm.API_KEYS_CREATE) == true
    val canEdit = vm.user?.hasPermission(Perm.API_KEYS_EDIT) == true
    val canRotate = vm.user?.hasPermission(Perm.API_KEYS_ROTATE) == true
    val canDelete = vm.user?.hasPermission(Perm.API_KEYS_DELETE) == true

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
                placeholder = { Text("搜索名称 / 备注 / 前缀", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { vm.searchApiKeys(query) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(start = 8.dp)
            ) { Text("查询", fontSize = 12.sp) }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (canCreate) {
                Button(
                    onClick = { showCreate = true },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("新建密钥", fontSize = 11.5.sp, maxLines = 1, softWrap = false)
                }
            }
            OutlinedButton(
                onClick = { showDocs = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            ) { Text("部署说明", fontSize = 11.5.sp, maxLines = 1, softWrap = false) }
        }
        Surface(
            color = Color(0xFFEEF2FF),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("公开部署说明", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6366F1))
                    Text(PUBLIC_API_DOCS, fontSize = 10.sp, color = Color(0xFF4F46E5), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = {
                    copyToClipboard(context, "公开部署说明", PUBLIC_API_DOCS)
                    Toast.makeText(context, "文档地址已复制", Toast.LENGTH_SHORT).show()
                }) { Text("复制地址", fontSize = 11.sp) }
                TextButton(onClick = { vm.openBrowser(PUBLIC_API_DOCS) }) { Text("打开", fontSize = 11.sp) }
            }
        }
        Text(
            "API 密钥用于第三方服务端接入，完整密钥仅创建/轮换时显示一次。",
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
        )
        if (vm.apiKeysLoading && vm.apiKeys.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.apiKeys, key = { it.id }) { item ->
                    ApiKeyCard(
                        item = item,
                        busy = vm.apiKeyBusy,
                        canEdit = canEdit,
                        canRotate = canRotate,
                        canDelete = canDelete,
                        onEdit = { editTarget = item },
                        onRotate = { rotateTarget = item },
                        onDelete = { deleteTarget = item }
                    )
                }
                if (vm.apiKeys.isEmpty() && !vm.apiKeysLoading) {
                    item {
                        SectionCard {
                            Text(
                                "还没有 API 密钥，点击上方「新建密钥」开始接入。",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (vm.apiKeys.size < vm.apiKeyTotal) {
                    item {
                        TextButton(
                            onClick = { vm.loadMoreApiKeys() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (vm.apiKeysLoading) "加载中…" else "加载更多", fontSize = 12.sp) }
                    }
                }
                item {
                    SectionCard {
                        Text("快速接入", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("1. 新建密钥并选择权限；2. 在第三方服务端保存密钥；3. 调用 /api/open/login 获取用户 token；4. 携带 X-Api-Key 与 Authorization 调用聊天、钱包、联系方式与反馈接口。", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 17.sp)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { showDocs = true }) { Text("查看完整接入文档", fontSize = 11.sp) }
                    }
                }
            }
        }
        vm.apiKeyError?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
            )
        }
    }

    if (showCreate) {
        ApiKeyFormDialog(vm, null) { showCreate = false }
    }
    editTarget?.let { target ->
        ApiKeyFormDialog(vm, target) { editTarget = null }
    }
    rotateTarget?.let { target ->
        ApiKeyPasswordDialog(vm, target, mode = "rotate") { rotateTarget = null }
    }
    deleteTarget?.let { target ->
        ApiKeyPasswordDialog(vm, target, mode = "delete") { deleteTarget = null }
    }
    if (showDocs) {
        ApiDocsDialog(vm) { showDocs = false }
    }
    vm.newApiKey?.let { key ->
        ApiKeyResultDialog(
            key = key,
            onCopy = {
                copyToClipboard(context, "API 密钥", key)
                Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { vm.clearNewApiKey() }
        )
    }
}

@Composable
private fun ApiKeyCard(
    item: ApiKeyInfo,
    busy: Boolean,
    canEdit: Boolean,
    canRotate: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onRotate: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (item.remark.isNotBlank()) {
                        Text(item.remark, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Tag(
                    if (item.enabled) "启用" else "停用",
                    if (item.enabled) Color(0xFF047857) else Color(0xFF64748B),
                    if (item.enabled) Color(0xFFECFDF5) else Color(0xFFF1F5F9)
                )
            }
            Text(
                item.keyPrefix + "…",
                fontSize = 11.sp,
                color = Color(0xFF475569),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .background(Color(0xFFF1F5F9), RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                item.scopeList.forEach { scope ->
                    Tag(apiScopeLabel(scope), Color(0xFF4F46E5), Color(0xFFEEF0FF))
                }
            }
            Text(
                if (item.domainList.isEmpty()) "安全域名：未配置，禁止调用" else "安全域名：" + item.domainList.joinToString("、"),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                "最近使用：" + (item.lastUsedAt?.let { formatTime(it) } ?: "从未使用"),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (canEdit || canRotate || canDelete) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 10.dp)
                ) {
                    if (canEdit) {
                        SmallAction("编辑", Color(0xFF4F46E5), Color(0xFFEEF0FF), !busy, onEdit)
                    }
                    if (canRotate) {
                        SmallAction("轮换", Color(0xFFB45309), Color(0xFFFEF3C7), !busy, onRotate)
                    }
                    if (canDelete) {
                        SmallAction("删除", Color(0xFFB91C1C), Color(0xFFFEE2E2), !busy, onDelete)
                    }
                }
            }
        }
    }
}

@Composable
private fun ApiKeyFormDialog(vm: MainViewModel, target: ApiKeyInfo?, onDismiss: () -> Unit) {
    var name by remember(target?.id) { mutableStateOf(target?.name ?: "") }
    var scopes by remember(target?.id) {
        mutableStateOf(target?.scopeList ?: listOf("user:read", "login", "chat", "wallet", "feedback"))
    }
    var domains by remember(target?.id) {
        mutableStateOf(target?.domainList?.joinToString(", ") ?: "")
    }
    var remark by remember(target?.id) { mutableStateOf(target?.remark ?: "") }
    var enabled by remember(target?.id) { mutableStateOf(target?.enabled ?: true) }
    var tradePassword by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val options = listOf(
        "user:read" to "用户资料",
        "login" to "用户登录",
        "chat" to "聊天",
        "wallet" to "M豆钱包",
        "feedback" to "用户反馈",
        "notice" to "系统通知",
        "app" to "APP 推送"
    )
    fun toggle(scope: String) {
        scopes = if (scopes.contains(scope)) scopes - scope else scopes + scope
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (target == null) "新建 API 密钥" else "编辑 API 密钥") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(32) },
                    label = { Text("名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("权限")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.chunked(4).forEach { rowOptions ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowOptions.forEach { option ->
                                FilterChip(option.second, scopes.contains(option.first)) { toggle(option.first) }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = domains,
                    onValueChange = { domains = it.take(1000) },
                    label = { Text("安全域名（必填）") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                )
                Text(
                    "必填：所有接口调用必须携带 Origin/Referer 且命中这些域名，未填写无法创建密钥。",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 5.dp)
                )
                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it.take(120) },
                    label = { Text("备注（选填）") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                )
                if (target != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("启用密钥", fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
                OutlinedTextField(
                    value = tradePassword,
                    onValueChange = { input -> tradePassword = input.filter { it.isDigit() }.take(6) },
                    label = { Text("交易密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                )
                Text(
                    "新建、编辑、轮换、删除密钥均需交易密码。",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 5.dp)
                )
                val message = errorText ?: vm.apiKeyError
                if (message != null) {
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !vm.apiKeyBusy,
                onClick = {
                    if (name.isBlank()) { errorText = "请输入密钥名称"; return@TextButton }
                    if (scopes.isEmpty()) { errorText = "请至少选择一个权限"; return@TextButton }
                    val domainList = domains.split(",", "\n")
                        .map { it.trim() }.filter { it.isNotEmpty() }
                    if (domainList.isEmpty()) { errorText = "请至少填写一个安全域名"; return@TextButton }
                    if (tradePassword.length != 6) { errorText = "请输入 6 位数字交易密码"; return@TextButton }
                    if (target == null) {
                        vm.createApiKey(name.trim(), scopes, domainList, remark.trim(), tradePassword) { err ->
                            if (err == null) onDismiss() else errorText = err
                        }
                    } else {
                        vm.updateApiKey(
                            target.id, name.trim(), scopes, domainList, remark.trim(),
                            if (enabled) 1 else 0, tradePassword
                        ) { err -> if (err == null) onDismiss() else errorText = err }
                    }
                }
            ) { Text(if (vm.apiKeyBusy) "处理中…" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ApiKeyPasswordDialog(
    vm: MainViewModel,
    target: ApiKeyInfo,
    mode: String,
    onDismiss: () -> Unit
) {
    var tradePassword by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val rotate = mode == "rotate"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rotate) "轮换 API 密钥" else "删除 API 密钥") },
        text = {
            Column {
                Text(
                    if (rotate) "轮换后旧密钥会立即失效。请输入交易密码确认。" else "删除后使用该密钥的第三方应用会立即失效。请输入交易密码确认。",
                    fontSize = 12.sp
                )
                Text(target.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                OutlinedTextField(
                    value = tradePassword,
                    onValueChange = { input -> tradePassword = input.filter { it.isDigit() }.take(6) },
                    label = { Text("交易密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                )
                val message = errorText ?: vm.apiKeyError
                if (message != null) {
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !vm.apiKeyBusy,
                onClick = {
                    if (tradePassword.length != 6) { errorText = "请输入 6 位数字交易密码"; return@TextButton }
                    val done: (String?) -> Unit = { err -> if (err == null) onDismiss() else errorText = err }
                    if (rotate) vm.rotateApiKey(target.id, tradePassword, done)
                    else vm.deleteApiKey(target.id, tradePassword, done)
                }
            ) {
                Text(
                    if (vm.apiKeyBusy) "处理中…" else if (rotate) "确认轮换" else "删除",
                    color = if (!rotate) Color(0xFFB91C1C) else Color.Unspecified
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ApiKeyResultDialog(key: String, onCopy: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("API 密钥已生成") },
        text = {
            Column {
                Text("请立即复制保存，关闭后无法再次查看完整密钥。", fontSize = 11.5.sp, color = Color(0xFFB45309))
                SelectionContainer {
                    Text(
                        key,
                        fontSize = 11.5.sp,
                        color = Color(0xFF0F172A),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .background(Color(0xFFF8FAFC), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onCopy) { Text("复制密钥") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("我已保存") } }
    )
}

@Composable
private fun ApiDocsDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("部署与接入说明") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Surface(
                    color = Color(0xFFEEF2FF),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("公开文档（无需登录）", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6366F1))
                        Text(PUBLIC_API_DOCS, fontSize = 10.5.sp, color = Color(0xFF4F46E5), modifier = Modifier.padding(top = 2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = {
                                copyToClipboard(context, "公开部署说明", PUBLIC_API_DOCS)
                                Toast.makeText(context, "文档地址已复制", Toast.LENGTH_SHORT).show()
                            }) { Text("复制地址", fontSize = 11.sp) }
                            TextButton(onClick = { vm.openBrowser(PUBLIC_API_DOCS) }) { Text("应用内打开", fontSize = 11.sp) }
                        }
                    }
                }
                Text("接口地址", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text("https://mm.zmvip.cn/api/open", fontSize = 11.5.sp, color = Color(0xFF4F46E5), modifier = Modifier.padding(top = 3.dp))
                Text("请求头", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
                Text("X-Api-Key: mm_xxxxxxxx\nAuthorization: Bearer <登录返回的 token>", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
                Text("接入步骤", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text(
                    "1. 新建密钥并按需勾选权限。\n" +
                        "2. 把完整密钥保存到第三方服务端环境变量，禁止写入前端或仓库。\n" +
                        "3. 调用 POST /api/open/login（账号 + 密码 + X-Api-Key）获取用户 token。\n" +
                        "4. 聊天、钱包、反馈与联系方式接口需同时携带 X-Api-Key 和 Authorization。\n" +
                        "5. 所有接口调用必须携带 Origin / Referer，且主机名命中密钥配置的安全域名或其子域名；未携带或未命中一律拒绝，服务端调用也需显式设置 Origin。\n" +
                        "6. 怀疑泄露时立即轮换密钥，旧密钥会立即失效。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text("接口清单", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text(
                    "POST /api/open/login                     登录\n" +
                        "GET  /api/open/users/:uid                用户资料（含手机/邮箱）\n" +
                        "GET  /api/open/me                        当前用户（含手机/邮箱）\n" +
                        "GET  /api/open/me/contacts               读取手机号/邮箱\n" +
                        "PUT  /api/open/me/contacts               更新手机号/邮箱\n" +
                        "GET  /api/open/friends                   好友列表\n" +
                        "GET  /api/open/conversations             会话列表\n" +
                        "GET  /api/open/conversations/:id/messages\n" +
                        "POST /api/open/conversations/:id/messages\n" +
                        "GET  /api/open/wallet                    钱包\n" +
                        "GET  /api/open/wallet/transactions       账单\n" +
                        "POST /api/open/wallet/transfer           转账\n" +
                        "POST /api/open/feedback                  提交用户反馈\n" +
                        "GET  /api/open/notices                   拉取系统通知\n" +
                        "GET  /api/open/app/latest                获取推送客户端",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text("联系方式示例：PUT /api/open/me/contacts\n{\"phone\":\"13800138000\",\"email\":\"user@example.com\"}\n\n反馈示例：POST /api/open/feedback\n{\"type\":\"bug\",\"content\":\"页面打不开\",\"contact\":\"user@example.com\",\"source_name\":\"合作站点\"}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
                Text("权限范围：用户资料 / 用户登录 / 聊天 / M豆钱包 / 用户反馈。请遵循最小权限原则。", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 10.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("知道了") } }
    )
}

/* --------------------------------- Profile --------------------------------- */

@Composable
private fun ProfileTab(vm: MainViewModel) {
    val context = LocalContext.current
    val me = vm.user ?: return
    var showTradePassword by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refreshSelfWallet() }

    Column(modifier = Modifier
        .fillMaxSize()
        .background(SoftBackground)) {
        ProfileHero(vm, me)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .navigationBarsPadding()
        ) {
        item { SectionTitle("快捷操作") }
        item {
            SectionCard {
                MenuRow(
                    icon = Icons.Rounded.Language,
                    title = "访问官网",
                    subtitle = "在应用内浏览器打开 MM 官网",
                    onClick = { vm.openBrowser(PUBLIC_SITE_URL) }
                )
                HorizontalDivider(color = LineColor, modifier = Modifier.padding(vertical = 4.dp))
                MenuRow(
                    icon = Icons.Rounded.Dashboard,
                    title = "访问管理后台",
                    subtitle = "在应用内浏览器打开 Web 管理控制台",
                    onClick = { vm.openBrowser(WEB_ADMIN_URL) }
                )
                HorizontalDivider(color = LineColor, modifier = Modifier.padding(vertical = 4.dp))
                MenuRow(
                    icon = Icons.Rounded.Lock,
                    title = "交易密码",
                    subtitle = if (vm.selfWallet?.tradePasswordSet == true) "已设置 · 敏感操作验证" else "未设置 · 敏感操作前请先设置",
                    onClick = { showTradePassword = true }
                )
            }
        }

        item { SectionTitle("账户信息") }
        item {
            SectionCard {
                ProfileLine("M豆余额", "${vm.selfWallet?.balance ?: 0} M豆")
                HorizontalDivider(color = LineColor.copy(alpha = 0.6f))
                ProfileLine("交易密码", if (vm.selfWallet?.tradePasswordSet == true) "已设置" else "未设置")
                HorizontalDivider(color = LineColor.copy(alpha = 0.6f))
                ProfileLine("管理权限", roleLabel(me.role))
                HorizontalDivider(color = LineColor.copy(alpha = 0.6f))
                ProfileLine("客户端版本", "管理端 v${BuildConfig.VERSION_NAME}")
                HorizontalDivider(color = LineColor.copy(alpha = 0.6f))
                ProfileLine("安装包下载", "文件 → 文件管理 → 管理端安装包")
                HorizontalDivider(color = LineColor.copy(alpha = 0.6f))
                ProfileLine("登录限制", "仅管理员可登录")
            }
        }

        item { SectionTitle("客户端") }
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
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(7.dp))
                Text("退出登录", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }
        item {
            Text(
                "MM 管理端 · 仅限授权管理员使用",
                fontSize = 10.sp,
                color = Color(0xFF9CA3AF),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 20.dp),
                textAlign = TextAlign.Center
            )
        }
        }
    }
    if (showTradePassword) {
        TradePasswordDialog(vm) { showTradePassword = false }
    }
}

@Composable
private fun ProfileHero(vm: MainViewModel, me: AdminUser) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFFA855F7))))
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AdminAvatar(me.displayName, me.avatar, me.uid, 64.dp, 28)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp)
                ) {
                    Text(
                        me.displayName,
                        color = Color.White,
                        fontSize = 20.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "@${me.username} · UID ${me.uid}",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.padding(top = 7.dp)
                    ) {
                        Text(
                            roleLabel(me.role),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileHeroStat("M豆", "${vm.selfWallet?.balance ?: 0}", Modifier.weight(1f))
                ProfileHeroStat("权限", roleLabel(me.role), Modifier.weight(1f))
                ProfileHeroStat("版本", "v${BuildConfig.VERSION_NAME}", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProfileHeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 9.dp)
    ) {
        Text(
            value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(label, color = Color.White.copy(alpha = 0.66f), fontSize = 9.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF64748B),
        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
    )
}

@Composable
private fun MenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(Color(0xFFEEF0FF)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(21.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = Color(0xFFCBD5E1),
            modifier = Modifier.size(20.dp)
        )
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

/* -------------------------------- More pages -------------------------------- */

@Composable
private fun FilesScreen(vm: MainViewModel) {
    val context = LocalContext.current
    var query by remember { mutableStateOf(vm.fileQuery) }
    var deleteTarget by remember { mutableStateOf<FileEntry?>(null) }
    var viewer by remember { mutableStateOf<FileEntry?>(null) }
    val canUpload = vm.user?.hasPermission(Perm.FILES_UPLOAD) == true
    val canDownload = vm.user?.hasPermission(Perm.FILES_DOWNLOAD) == true
    val canDelete = vm.user?.hasPermission(Perm.FILES_DELETE) == true

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = queryDisplayName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext != "apk" && ext != "hap" && ext != "zip") {
            Toast.makeText(context, "仅支持 .apk / .hap / .zip", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        val mime = context.contentResolver.getType(uri) ?: appMimeFor(ext)
        vm.uploadFile("private", uri, name, mime)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("聊天上传文件", vm.fileScope == "uploads", { vm.selectFileScope("uploads") })
            FilterChip("安装包 / 下载", vm.fileScope == "downloads", { vm.selectFileScope("downloads") })
            FilterChip("管理端安装包", vm.fileScope == "private", { vm.selectFileScope("private") })
        }
        if (vm.fileScope == "uploads") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "" to "全部",
                    "image" to "图片",
                    "audio" to "音乐",
                    "video" to "视频",
                    "document" to "文档",
                    "archive" to "压缩包",
                    "other" to "其它"
                ).forEach { (key, label) ->
                    FilterChip(label, vm.fileKind == key, { vm.selectFileKind(key) })
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索文件名 / 路径", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { vm.searchFiles(query) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
        if (vm.fileScope == "private") {
            if (canUpload) {
                Button(
                    onClick = { picker.launch("*/*") },
                    enabled = !vm.fileUploading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(42.dp)
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (vm.fileUploading) "上传中…" else "上传管理端安装包", fontSize = 13.sp)
                }
            }
            if (vm.fileUploading) {
                LinearProgressIndicator(
                    progress = if (vm.fileUploadTotal > 0) (vm.fileUploadDone.toFloat() / vm.fileUploadTotal).coerceIn(0f, 1f) else 0f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                )
            }
            Surface(
                color = Color(0xFFFFFBEB),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    "管理端安装包存放在私有目录，仅登录管理员可下载，不会出现在首页或公共下载页。",
                    fontSize = 11.sp,
                    color = Color(0xFF92400E),
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
        if (vm.filesLoading && vm.files.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (vm.files.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无文件", fontSize = 12.sp, color = Color(0xFF9CA3AF))
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.files, key = { it.path }) { item ->
                    FileCard(
                        vm, item,
                        canDownload = canDownload,
                        canDelete = canDelete,
                        onOpen = {
                            if (item.private) {
                                vm.downloadFile(item)
                            } else {
                                viewer = item
                            }
                        },
                        onCopy = {
                            AdminApi.absolute(item.url)?.let {
                                copyToClipboard(context, "文件链接", it)
                                Toast.makeText(context, "链接已复制", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDelete = { deleteTarget = item }
                    )
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "删除文件",
            message = "确定删除 ${target.name}？删除后不可恢复。",
            confirmLabel = "删除",
            onConfirm = { vm.deleteFile(target); deleteTarget = null },
            onDismiss = { deleteTarget = null }
        )
    }
    viewer?.let { item ->
        FileViewerDialog(item) { viewer = null }
    }
}

private fun isMmHost(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return try {
        Uri.parse(url).host == "mm.zmvip.cn"
    } catch (_: Exception) {
        false
    }
}

private fun buildWebAutoLoginJs(token: String?, user: AdminUser?): String? {
    if (token.isNullOrBlank() || user == null) return null
    val webUser = user.copy(
        nickname = user.nickname ?: user.username,
        avatar = user.avatar ?: "",
        bio = user.bio ?: "",
        realName = user.realName ?: "",
        phone = user.phone ?: "",
        email = user.email ?: "",
        signature = user.signature ?: "",
        createdAt = user.createdAt ?: "",
        lastSeenAt = user.lastSeenAt ?: ""
    )
    val tokenJson = AdminApi.gson.toJson(token)
    val userJson = AdminApi.gson.toJson(webUser)
    return """(function(){try{var u=$userJson;localStorage.setItem('mm_token',$tokenJson);localStorage.setItem('mm_user',JSON.stringify(u));var a=[];try{a=JSON.parse(localStorage.getItem('mm_accounts')||'[]')}catch(e){};if(!Array.isArray(a))a=[];a=a.filter(function(x){return x&&x.uid!==${user.uid}});a.push({uid:u.uid,username:u.username,nickname:u.nickname||u.username,avatar:u.avatar||'',role:u.role,user_group:u.user_group,token:$tokenJson,user:u,saved_at:Date.now()});localStorage.setItem('mm_accounts',JSON.stringify(a));}catch(e){}})();"""
}

private fun webDiagnosticJs(stage: String): String {
    val stageJson = AdminApi.gson.toJson(stage)
    return """(function(){try{
var a=document.getElementById('app'),r=a&&a.firstElementChild,c=r?getComputedStyle(r):null;
var d={stage:$stageJson,appChildren:a?a.children.length:-1,appH:a?Math.round(a.getBoundingClientRect().height):-1,rootH:r?Math.round(r.getBoundingClientRect().height):-1,rootW:r?Math.round(r.getBoundingClientRect().width):-1,varH:(getComputedStyle(document.documentElement).getPropertyValue('--app-height')||'').trim(),opacity:c?c.opacity:'',visibility:c?c.visibility:'',display:c?c.display:'',transform:c?c.transform:'',text:(document.body.innerText||'').length,innerW:innerWidth,innerH:innerHeight,dpr:devicePixelRatio,scrollW:document.documentElement.scrollWidth,scrollH:document.documentElement.scrollHeight,url:location.pathname};
try{var q=Object.keys(d).map(function(k){return k+'='+encodeURIComponent(d[k])}).join('&');navigator.sendBeacon('/__webview_diag?'+q)}catch(e){}
return JSON.stringify(d);
}catch(e){return JSON.stringify({stage:$stageJson,error:String(e)})}})()"""
}

private fun webVisibleRepairJs(): String = """(function(){try{
var a=document.getElementById('app');if(!a)return 0;var n=0;
for(var i=0;i<a.children.length;i++){var e=a.children[i];if(!e||!e.style)continue;e.style.setProperty('opacity','1','important');e.style.setProperty('visibility','visible','important');e.style.setProperty('transform','none','important');n++}
return n;
}catch(e){return -1}})()"""

private fun webHeightRepairJs(): String = """(function(){try{
var h=window.innerHeight||document.documentElement.clientHeight||0;if(h<=0)return 0;
document.documentElement.style.setProperty('--app-height',h+'px','important');
var a=document.getElementById('app');if(!a)return h;
a.style.setProperty('height',h+'px','important');a.style.setProperty('min-height',h+'px','important');
for(var i=0;i<a.children.length;i++){var e=a.children[i];if(!e||!e.style)continue;e.style.setProperty('height',h+'px','important');e.style.setProperty('min-height',h+'px','important')}
return h}catch(e){return -1}})()"""

@Composable
private fun InAppBrowserScreen(
    url: String,
    token: String?,
    user: AdminUser?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var title by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf(url) }
    var progress by remember { mutableStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var fileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val autoLoginJs = remember(token, user) { buildWebAutoLoginJs(token, user) }
    val fileChooser = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        fileCallback?.onReceiveValue(if (uris.isNullOrEmpty()) null else uris.toTypedArray())
        fileCallback = null
    }

    BackHandler {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else onDismiss()
    }

    DisposableEffect(Unit) {
        onDispose { webView?.destroy() }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(Color(0xFFF8FAFC))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        val view = webView
                        if (canGoBack && view != null) view.goBack() else onDismiss()
                    }) {
                        if (canGoBack) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = Color(0xFF334155)
                            )
                        } else {
                            Text("关闭", fontSize = 12.sp, color = Color(0xFF334155))
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            title.ifBlank { "内置浏览器" },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            currentUrl,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    IconButton(onClick = {
                        failed = false
                        webView?.reload()
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = Color(0xFF334155))
                    }
                }
                if (progress in 1..99 && !failed) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = Color(0xFF4F46E5),
                        trackColor = Color(0xFFE2E8F0)
                    )
                }
            }
            if (failed) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(28.dp)
                    ) {
                        Text("页面加载失败", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                        Text(
                            "当前系统 WebView 渲染异常，可重试，或改用系统浏览器打开。",
                            fontSize = 12.sp,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 18.dp)
                        ) {
                            Button(
                                onClick = {
                                    failed = false
                                    webView?.reload()
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("重新加载") }
                            OutlinedButton(
                                onClick = { openUrl(context, url) },
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("系统浏览器") }
                        }
                    }
                }
            } else {
                AndroidView(
                    factory = { viewContext ->
                        WebView(viewContext).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                            settings.userAgentString = settings.userAgentString.replace("; wv)", ")")
                            setBackgroundColor(android.graphics.Color.WHITE)
                            var reloadedForLogin = false
                            var reloadedForRender = false
                            var softTried = false
                            var repaired = false
                            var heightRepaired = false
                            var verifyPending = true

                            fun injectLogin(view: WebView?) {
                                if (view == null || autoLoginJs == null) return
                                view.evaluateJavascript(autoLoginJs, null)
                            }

                            fun verifyRendered(view: WebView) {
                                if (!verifyPending) return
                                view.postDelayed({
                                    if (!verifyPending) return@postDelayed
                                    view.evaluateJavascript(webDiagnosticJs("verify")) { raw ->
                                        val jsonText = runCatching {
                                            AdminApi.gson.fromJson(raw, String::class.java)
                                        }.getOrNull()
                                        val obj = runCatching { JSONObject(jsonText ?: "") }.getOrNull()
                                        val children = obj?.optInt("appChildren", -1) ?: -1
                                        val rootH = obj?.optDouble("rootH", 0.0) ?: 0.0
                                        val opacity = obj?.optString("opacity").orEmpty()
                                        val visibility = obj?.optString("visibility").orEmpty()
                                        val display = obj?.optString("display").orEmpty()
                                        val textLen = obj?.optInt("text", 0) ?: 0
                                        if (children < 0) {
                                            verifyPending = false
                                            failed = false
                                            return@evaluateJavascript
                                        }
                                        val visible = children > 0 && rootH > 8.0 && textLen > 0 &&
                                            opacity != "0" && visibility != "hidden" && display != "none"
                                        if (visible) {
                                            verifyPending = false
                                            failed = false
                                            return@evaluateJavascript
                                        }
                                        if (!repaired && (opacity == "0" || visibility == "hidden")) {
                                            repaired = true
                                            view.evaluateJavascript(webVisibleRepairJs(), null)
                                            verifyRendered(view)
                                            return@evaluateJavascript
                                        }
                                        if (!heightRepaired && rootH <= 8.0 && textLen > 0) {
                                            heightRepaired = true
                                            view.evaluateJavascript(webHeightRepairJs(), null)
                                            verifyRendered(view)
                                            return@evaluateJavascript
                                        }
                                        if (!reloadedForRender) {
                                            reloadedForRender = true
                                            view.reload()
                                            return@evaluateJavascript
                                        }
                                        if (!softTried) {
                                            softTried = true
                                            reloadedForRender = false
                                            view.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                            view.reload()
                                            return@evaluateJavascript
                                        }
                                        verifyPending = false
                                        failed = true
                                    }
                                }, 2200)
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                    verifyPending = true
                                    repaired = false
                                    if (view != null && isMmHost(url)) injectLogin(view)
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    canGoBack = view?.canGoBack() == true
                                    progress = 100
                                    if (view == null || !isMmHost(url)) return
                                    if (autoLoginJs != null) {
                                        injectLogin(view)
                                        view.evaluateJavascript(
                                            "(function(){try{return localStorage.getItem('mm_token')?'1':'0'}catch(e){return '0'}})()"
                                        ) { has ->
                                            if (has != null && has.contains("1")) {
                                                verifyRendered(view)
                                            } else if (!reloadedForLogin) {
                                                reloadedForLogin = true
                                                view.reload()
                                            } else {
                                                verifyRendered(view)
                                            }
                                        }
                                    } else {
                                        verifyRendered(view)
                                    }
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: android.webkit.WebResourceRequest
                                ): Boolean {
                                    val target = request.url.toString()
                                    if (!target.startsWith("http://") && !target.startsWith("https://")) {
                                        openUrl(view.context, target)
                                        return true
                                    }
                                    if (isMmHost(target)) return false
                                    openUrl(view.context, target)
                                    return true
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, t: String?) {
                                    if (!t.isNullOrBlank()) title = t
                                }

                                override fun onShowFileChooser(
                                    view: WebView?,
                                    callback: ValueCallback<Array<Uri>>?,
                                    params: FileChooserParams?
                                ): Boolean {
                                    fileCallback?.onReceiveValue(null)
                                    fileCallback = callback
                                    val accept = params?.acceptTypes
                                        ?.firstOrNull { it.contains("/") }
                                        ?.substringBefore(",")
                                        ?: "*/*"
                                    fileChooser.launch(accept)
                                    return true
                                }
                            }
                            loadUrl(url)
                            webView = this
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FileViewerDialog(item: FileEntry, onDismiss: () -> Unit) {
    val url = AdminApi.absolute(item.url).orEmpty()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0F172A)) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (item.kind == "image") {
                    var scale by remember { mutableStateOf(1f) }
                    var offsetX by remember { mutableStateOf(0f) }
                    var offsetY by remember { mutableStateOf(0f) }
                    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                        scale = (scale * zoomChange).coerceIn(1f, 5f)
                        if (scale > 1f) {
                            offsetX += panChange.x
                            offsetY += panChange.y
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                    AsyncImage(
                        model = url,
                        contentDescription = item.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offsetX,
                                translationY = offsetY
                            )
                            .transformable(transformState)
                    )
                } else {
                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                webViewClient = WebViewClient()
                                settings.javaScriptEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                setBackgroundColor(android.graphics.Color.BLACK)
                                if (item.kind == "audio" || item.kind == "video") {
                                    val tag = if (item.kind == "video") "video" else "audio"
                                    val html = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"></head>
<body style="margin:0;background:#000;display:flex;align-items:center;justify-content:center;height:100vh">
<$tag src="$url" controls autoplay playsinline style="max-width:100%;max-height:100%"></$tag></body></html>"""
                                    loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
                                } else {
                                    loadUrl(url)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        item.name,
                        color = Color.White,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) { Text("关闭", color = Color.White) }
                }
            }
        }
    }
}

@Composable
private fun FileCard(
    vm: MainViewModel,
    item: FileEntry,
    canDownload: Boolean,
    canDelete: Boolean,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = item.ext.trimStart('.').ifBlank { "file" }.uppercase()
    Surface(shape = RoundedCornerShape(16.dp), color = Color.White) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color(0xFFEEF2FF), RoundedCornerShape(11.dp))
                        .clip(RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val thumb = if (item.kind == "image" && !item.private) AdminApi.absolute(item.url) else null
                    if (!thumb.isNullOrBlank()) {
                        AsyncImage(
                            model = thumb,
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(ext, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6366F1), maxLines = 1)
                    }
                }
                Column(modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)) {
                    Text(item.name, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.path, fontSize = 10.sp, color = Color(0xFF9CA3AF), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(formatSize(item.size), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (canDownload || canDelete) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (canDownload) {
                        SmallAction(if (item.private) "下载" else "查看", Color(0xFF4F46E5), Color(0xFFEEF0FF), true, onOpen)
                        if (!item.private) {
                            SmallAction("复制链接", Color(0xFF0EA5E9), Color(0xFFE0F2FE), true, onCopy)
                        }
                    }
                    if (canDelete) {
                        SmallAction("删除", Color(0xFFB91C1C), Color(0xFFFEE2E2), true, onDelete)
                    }
                }
            }
        }
    }
}

@Composable
private fun PushConfigScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val appPackage = "cn.zmvip.mm"
    val signature = "3ac2c51af2b56187bbfdfc72d0e4faedb305a944b80d85fc125d2a7ba33eba88"
    val vendors = listOf(
        "小米 Mi Push" to "小米/Redmi 设备优先",
        "华为 HMS Push" to "华为设备，需 HMS Core",
        "荣耀 Push" to "荣耀新机优先",
        "OPPO Push" to "OPPO/一加/realme",
        "vivo Push" to "vivo/iQOO",
        "FCM" to "海外 GMS 设备"
    )
    fun copy(label: String, value: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "已复制$label", Toast.LENGTH_SHORT).show()
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SectionCard {
                Text("消息推送与角标", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                Text(
                    "这里用于登记各手机厂商推送参数和查看配置步骤。当前用户端尚未集成厂商推送 SDK，配置会先保存，后续接入 SDK 的版本会自动读取。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                    lineHeight = 19.sp
                )
                Button(
                    onClick = { vm.openBrowser("$WEB_ADMIN_URL?menu=push") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .height(46.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("打开完整推送配置", fontSize = 13.sp)
                }
            }
        }
        item {
            SectionCard {
                Text("应用基础信息", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                PushInfoRow("应用名称", "MM")
                PushInfoRow("应用包名", appPackage) { copy("包名", appPackage) }
                PushInfoRow("签名 SHA-256", signature, mono = true) { copy("签名", signature) }
                Text(
                    "厂商后台要求填写的签名请使用正式签名，不要使用调试签名。",
                    fontSize = 10.5.sp,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
        item {
            SectionCard {
                Text("厂商通道", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                vendors.forEach { (name, desc) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(name, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1E293B))
                            Text(desc, fontSize = 10.5.sp, color = Color(0xFF94A3B8), modifier = Modifier.padding(top = 2.dp))
                        }
                        Tag("待配置", Color(0xFF64748B), Color(0xFFF1F5F9))
                    }
                }
                Text(
                    "完整步骤、字段说明和角标配置请在 Web 管理后台「推送配置」中查看。",
                    fontSize = 10.5.sp,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
        item {
            SectionCard {
                Text("配置顺序", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                Text("1. 在厂商开放平台注册应用，填写包名和签名。", fontSize = 12.sp, color = Color(0xFF475569), modifier = Modifier.padding(top = 8.dp))
                Text("2. 开通推送服务，获取 AppID / AppKey / Secret。", fontSize = 12.sp, color = Color(0xFF475569), modifier = Modifier.padding(top = 5.dp))
                Text("3. 在 Web 后台填写参数并启用对应通道。", fontSize = 12.sp, color = Color(0xFF475569), modifier = Modifier.padding(top = 5.dp))
                Text("4. 发布包含对应厂商 SDK 的用户端版本后生效。", fontSize = 12.sp, color = Color(0xFF475569), modifier = Modifier.padding(top = 5.dp))
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun PushInfoRow(label: String, value: String, mono: Boolean = false, onCopy: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 11.sp, color = Color(0xFF64748B), modifier = Modifier.width(80.dp))
        Text(
            value,
            fontSize = if (mono) 9.5.sp else 12.sp,
            color = Color(0xFF1E293B),
            fontFamily = if (mono) androidx.compose.ui.text.font.FontFamily.Monospace else null,
            modifier = Modifier.weight(1f)
        )
        if (onCopy != null) {
            TextButton(onClick = onCopy) { Text("复制", fontSize = 10.sp) }
        }
    }
}

@Composable
private fun SettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val canEdit = vm.user?.hasPermission(Perm.SETTINGS_EDIT) == true
    val s = vm.settings
    var siteName by remember(s) { mutableStateOf(s?.siteName ?: "MM") }
    var siteDesc by remember(s) { mutableStateOf(s?.siteDescription ?: "") }
    var announcement by remember(s) { mutableStateOf(s?.announcement ?: "") }
    var supportEmail by remember(s) { mutableStateOf(s?.supportEmail ?: "") }
    var registerEnabled by remember(s) { mutableStateOf(s?.registerEnabled != "0") }
    var feedbackEnabled by remember(s) { mutableStateOf(s?.feedbackEnabled != "0") }
    var maintenance by remember(s) { mutableStateOf(s?.maintenanceMode == "1") }
    var downloadNote by remember(s) { mutableStateOf(s?.appDownloadNote ?: "") }

    if (vm.settingsLoading && s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SectionCard {
                Text("站点信息", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                SettingsField("站点名称", siteName, 40) { siteName = it }
                SettingsField("站点描述", siteDesc, 120) { siteDesc = it }
                SettingsField("支持邮箱", supportEmail, 128) { supportEmail = it }
                DialogLabel("公告")
                OutlinedTextField(
                    value = announcement,
                    onValueChange = { if (it.length <= 500) announcement = it },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            SectionCard {
                Text("功能开关", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                SwitchRow("开放注册", "关闭后新用户无法注册", registerEnabled) { registerEnabled = it }
                SwitchRow("允许意见反馈", "关闭后客户端不能提交新反馈", feedbackEnabled) { feedbackEnabled = it }
                SwitchRow("维护模式", "开启后仅管理员可访问", maintenance) { maintenance = it }
            }
        }
        item {
            SectionCard {
                Text("下载提示", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                DialogLabel("APP 下载页提示")
                OutlinedTextField(
                    value = downloadNote,
                    onValueChange = { if (it.length <= 500) downloadNote = it },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            Button(
                onClick = {
                    if (siteName.isBlank()) {
                        Toast.makeText(context, "站点名称不能为空", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    vm.saveSettings(
                        mapOf(
                            "site_name" to siteName.trim(),
                            "site_description" to siteDesc.trim(),
                            "announcement" to announcement.trim(),
                            "support_email" to supportEmail.trim(),
                            "register_enabled" to if (registerEnabled) "1" else "0",
                            "feedback_enabled" to if (feedbackEnabled) "1" else "0",
                            "maintenance_mode" to if (maintenance) "1" else "0",
                            "app_download_note" to downloadNote.trim()
                        )
                    )
                },
                enabled = canEdit && !vm.settingsSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (!canEdit) "无保存权限" else if (vm.settingsSaving) "保存中…" else "保存配置", fontSize = 14.sp)
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}


@Composable
private fun SystemInfoScreen(vm: MainViewModel) {
    val info = vm.systemInfo
    if (vm.systemInfoLoading && info == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SectionCard {
                Text("服务状态", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                Row(modifier = Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tag(
                        if (info?.dbOk == true) "数据库正常" else "数据库异常",
                        if (info?.dbOk == true) Color(0xFF047857) else Color(0xFFB91C1C),
                        if (info?.dbOk == true) Color(0xFFECFDF5) else Color(0xFFFEF2F2)
                    )
                    Tag(
                        if (info?.redisOk == true) "Redis 正常" else "Redis 异常",
                        if (info?.redisOk == true) Color(0xFF047857) else Color(0xFFB91C1C),
                        if (info?.redisOk == true) Color(0xFFECFDF5) else Color(0xFFFEF2F2)
                    )
                }
            }
        }
        if (info != null) {
            item {
                SectionCard {
                    Text("运行环境", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                    ProfileLine("环境", info.appEnv)
                    ProfileLine("服务端口", info.port)
                    ProfileLine("站点地址", info.publicBaseUrl)
                    ProfileLine("Go 版本", info.goVersion)
                    ProfileLine("系统架构", "${info.os} / ${info.arch}")
                    ProfileLine("CPU 核心", "${info.cpu} 核")
                    ProfileLine("协程数量", "${info.goroutines}")
                    ProfileLine("已运行", formatUptime(info.uptimeSeconds))
                    ProfileLine("服务器时间", info.serverTime)
                }
            }
            item {
                SectionCard {
                    Text("数据统计", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                    ProfileLine("用户总数", "${info.users}")
                    ProfileLine("会话总数", "${info.conversations}")
                    ProfileLine("消息总数", "${info.messages}")
                    ProfileLine("API 密钥", "${info.apiKeys}")
                    ProfileLine("客户端版本", "${info.appReleases}")
                }
            }
            item {
                SectionCard {
                    Text("存储目录", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                    ProfileLine("上传目录", info.uploadDir)
                    ProfileLine("下载目录", info.downloadDir)
                    ProfileLine("私有目录", info.privateDir)
                }
            }
        }
        item {
            Button(
                onClick = { vm.selectMoreSection("info") },
                enabled = !vm.systemInfoLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text(if (vm.systemInfoLoading) "读取中…" else "刷新系统信息", fontSize = 13.sp) }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

private fun formatUptime(seconds: Long): String {
    val days = seconds / 86400
    val hours = (seconds % 86400) / 3600
    val minutes = (seconds % 3600) / 60
    return buildString {
        if (days > 0) append("${days} 天 ")
        if (hours > 0 || days > 0) append("${hours} 小时 ")
        append("${minutes} 分钟")
    }
}

@Composable
private fun EmailSettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val canEdit = vm.user?.hasPermission(Perm.SETTINGS_EDIT) == true
    val canTest = vm.user?.hasPermission(Perm.SETTINGS_TEST_EMAIL) == true
    val s = vm.settings
    var enabled by remember(s) { mutableStateOf(s?.smtpEnabled == "1") }
    var host by remember(s) { mutableStateOf(s?.smtpHost ?: "") }
    var port by remember(s) { mutableStateOf(s?.smtpPort ?: "465") }
    var username by remember(s) { mutableStateOf(s?.smtpUsername ?: "") }
    var password by remember(s) { mutableStateOf("") }
    var secure by remember(s) { mutableStateOf(s?.smtpSecure ?: "ssl") }
    var from by remember(s) { mutableStateOf(s?.smtpFrom ?: "") }
    var fromName by remember(s) { mutableStateOf(s?.smtpFromName ?: "MM") }
    var testTo by remember { mutableStateOf("") }

    if (vm.settingsLoading && s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SectionCard {
                SwitchRow("启用邮箱服务", "用于发送验证码、通知等邮件", enabled) { enabled = it }
                SettingsField("SMTP 服务器", host, 128) { host = it }
                SettingsField("SMTP 端口", port, 5) { port = it.filter { ch -> ch.isDigit() } }
                DialogLabel("加密方式")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("SSL", secure == "ssl", { secure = "ssl" })
                    FilterChip("STARTTLS", secure == "starttls", { secure = "starttls" })
                    FilterChip("不加密", secure == "none", { secure = "none" })
                }
                SettingsField("发件账号", username, 128) { username = it }
                DialogLabel("SMTP 密码 / 授权码")
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it.take(200) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = {
                        Text(if (s?.smtpPasswordSet == "1") "已设置，留空不修改" else "请输入密码或授权码", fontSize = 12.sp)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SettingsField("发件邮箱", from, 128) { from = it }
                SettingsField("发件人名称", fromName, 64) { fromName = it }
            }
        }
        item {
            SectionCard {
                Text("测试发送", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                Text(
                    "先保存配置，再向下方邮箱发送一封测试邮件以验证 SMTP 是否可用。",
                    fontSize = 10.5.sp,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
                OutlinedTextField(
                    value = testTo,
                    onValueChange = { testTo = it },
                    label = { Text("收件邮箱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    enabled = canTest,
                    onClick = {
                        if (testTo.isBlank()) {
                            Toast.makeText(context, "请填写收件邮箱", Toast.LENGTH_SHORT).show()
                            return@OutlinedButton
                        }
                        vm.testEmail(testTo.trim()) { ok, err ->
                            Toast.makeText(context, ok ?: (err ?: "发送失败"), Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("发送测试邮件", fontSize = 12.sp) }
            }
        }
        item {
            Button(
                onClick = {
                    if (enabled) {
                        if (host.isBlank() || username.isBlank() || from.isBlank()) {
                            Toast.makeText(context, "启用邮箱服务需填写服务器、账号和发件邮箱", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (port.toIntOrNull() == null) {
                            Toast.makeText(context, "SMTP 端口不正确", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                    }
                    val values = mutableMapOf(
                        "smtp_enabled" to if (enabled) "1" else "0",
                        "smtp_host" to host.trim(),
                        "smtp_port" to port.trim(),
                        "smtp_username" to username.trim(),
                        "smtp_secure" to secure,
                        "smtp_from" to from.trim(),
                        "smtp_from_name" to fromName.trim()
                    )
                    if (password.isNotBlank()) values["smtp_password"] = password
                    vm.saveSettings(values)
                },
                enabled = canEdit && !vm.settingsSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text(if (!canEdit) "无保存权限" else if (vm.settingsSaving) "保存中…" else "保存邮箱配置", fontSize = 14.sp) }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SmsSettingsScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val canEdit = vm.user?.hasPermission(Perm.SETTINGS_EDIT) == true
    val canTest = vm.user?.hasPermission(Perm.SETTINGS_TEST_SMS) == true
    val s = vm.settings
    var enabled by remember(s) { mutableStateOf(s?.smsEnabled == "1") }
    var provider by remember(s) { mutableStateOf(s?.smsProvider ?: "aliyun") }
    var aliyunId by remember(s) { mutableStateOf(s?.aliyunAccessKeyId ?: "") }
    var aliyunSecret by remember(s) { mutableStateOf("") }
    var aliyunSign by remember(s) { mutableStateOf(s?.aliyunSignName ?: "") }
    var aliyunTemplate by remember(s) { mutableStateOf(s?.aliyunTemplateCode ?: "") }
    var tencentId by remember(s) { mutableStateOf(s?.tencentSecretId ?: "") }
    var tencentKey by remember(s) { mutableStateOf("") }
    var tencentAppId by remember(s) { mutableStateOf(s?.tencentSdkAppId ?: "") }
    var tencentSign by remember(s) { mutableStateOf(s?.tencentSignName ?: "") }
    var tencentTemplate by remember(s) { mutableStateOf(s?.tencentTemplateId ?: "") }
    var testPhone by remember { mutableStateOf("") }

    if (vm.settingsLoading && s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SectionCard {
                SwitchRow("启用短信服务", "用于发送验证码等短信通知", enabled) { enabled = it }
                DialogLabel("短信服务商")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("阿里云短信", provider == "aliyun", { provider = "aliyun" })
                    FilterChip("腾讯云短信", provider == "tencent", { provider = "tencent" })
                }
            }
        }
        item {
            SectionCard {
                Text("阿里云短信", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                SettingsField("AccessKey ID", aliyunId, 128) { aliyunId = it }
                DialogLabel("AccessKey Secret")
                OutlinedTextField(
                    value = aliyunSecret,
                    onValueChange = { aliyunSecret = it.take(200) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = {
                        Text(if (s?.aliyunAccessKeySecretSet == "1") "已设置，留空不修改" else "请输入 AccessKey Secret", fontSize = 12.sp)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SettingsField("短信签名", aliyunSign, 64) { aliyunSign = it }
                SettingsField("模板 CODE", aliyunTemplate, 64) { aliyunTemplate = it }
            }
        }
        item {
            SectionCard {
                Text("腾讯云短信", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                SettingsField("SecretId", tencentId, 128) { tencentId = it }
                DialogLabel("SecretKey")
                OutlinedTextField(
                    value = tencentKey,
                    onValueChange = { tencentKey = it.take(200) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = {
                        Text(if (s?.tencentSecretKeySet == "1") "已设置，留空不修改" else "请输入 SecretKey", fontSize = 12.sp)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                SettingsField("SDK AppID", tencentAppId, 64) { tencentAppId = it }
                SettingsField("短信签名", tencentSign, 64) { tencentSign = it }
                SettingsField("模板 ID", tencentTemplate, 64) { tencentTemplate = it }
            }
        }
        item {
            SectionCard {
                Text("测试发送", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                Text(
                    "先保存配置，再向下方手机号发送一条包含验证码的测试短信。",
                    fontSize = 10.5.sp,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
                OutlinedTextField(
                    value = testPhone,
                    onValueChange = { testPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15) },
                    label = { Text("手机号") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    enabled = canTest,
                    onClick = {
                        if (testPhone.isBlank()) {
                            Toast.makeText(context, "请填写手机号", Toast.LENGTH_SHORT).show()
                            return@OutlinedButton
                        }
                        vm.testSms(testPhone.trim()) { ok, err ->
                            Toast.makeText(context, ok ?: (err ?: "发送失败"), Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("发送测试短信", fontSize = 12.sp) }
            }
        }
        item {
            Button(
                onClick = {
                    if (enabled) {
                        val missing = if (provider == "aliyun") {
                            aliyunId.isBlank() || aliyunSign.isBlank() || aliyunTemplate.isBlank()
                        } else {
                            tencentId.isBlank() || tencentAppId.isBlank() || tencentSign.isBlank() || tencentTemplate.isBlank()
                        }
                        if (missing) {
                            Toast.makeText(context, "请填写当前服务商必填配置", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                    }
                    val values = mutableMapOf(
                        "sms_enabled" to if (enabled) "1" else "0",
                        "sms_provider" to provider,
                        "aliyun_access_key_id" to aliyunId.trim(),
                        "aliyun_sign_name" to aliyunSign.trim(),
                        "aliyun_template_code" to aliyunTemplate.trim(),
                        "tencent_secret_id" to tencentId.trim(),
                        "tencent_sdk_app_id" to tencentAppId.trim(),
                        "tencent_sign_name" to tencentSign.trim(),
                        "tencent_template_id" to tencentTemplate.trim()
                    )
                    if (aliyunSecret.isNotBlank()) values["aliyun_access_key_secret"] = aliyunSecret
                    if (tencentKey.isNotBlank()) values["tencent_secret_key"] = tencentKey
                    vm.saveSettings(values)
                },
                enabled = canEdit && !vm.settingsSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text(if (!canEdit) "无保存权限" else if (vm.settingsSaving) "保存中…" else "保存短信配置", fontSize = 14.sp) }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SettingsField(
    label: String,
    value: String,
    maxLength: Int,
    onChange: (String) -> Unit
) {
    DialogLabel(label)
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= maxLength) onChange(it) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

/* --------------------------------- Update ---------------------------------- */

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

/* ------------------------------- Small parts ------------------------------- */

private fun Modifier.swipeTabs(onLeft: () -> Unit, onRight: () -> Unit): Modifier = pointerInput(Unit) {
    var total = 0f
    detectHorizontalDragGestures(
        onDragStart = { total = 0f },
        onHorizontalDrag = { _, amount -> total += amount },
        onDragEnd = {
            if (total < -90f) onLeft() else if (total > 90f) onRight()
        }
    )
}

@Composable
internal fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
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
internal fun DialogLabel(text: String) {
    Text(
        text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF64748B),
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
    )
}

@Composable
internal fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 10.5.sp, color = Color(0xFF9CA3AF), modifier = Modifier.padding(top = 2.dp))
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
internal fun Tag(text: String, color: Color, background: Color) {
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
internal fun SmallAction(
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

@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, fontSize = 13.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = Color(0xFFB91C1C))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/* --------------------------------- helpers --------------------------------- */

@Composable
internal fun AdminAvatar(
    name: String,
    avatar: String?,
    uid: Int,
    size: Dp,
    fontSize: Int = 16,
    text: String? = null
) {
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(avatarColor(uid)),
            contentAlignment = Alignment.Center
        ) {
            val label = text?.trim()?.take(9)?.takeIf { it.isNotBlank() }
            if (label == null) {
                Text(
                    name.trim().take(1).ifBlank { "?" }.uppercase(),
                    color = Color.White,
                    fontSize = fontSize.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                AdminTextAvatar(label, size)
            }
        }
        val url = AdminApi.absolute(avatar)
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
    }
}

@Composable
private fun AdminTextAvatar(text: String, size: Dp) {
    val chars = text.toList()
    val rowCount = when {
        chars.size <= 3 -> 1
        chars.size <= 6 -> 2
        else -> 3
    }
    val perRow = (chars.size + rowCount - 1) / rowCount
    val rows = text.chunked(perRow)
    val unit = size.value
    val labelSize = minOf(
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
                fontWeight = FontWeight.Bold,
                fontSize = labelSize,
                lineHeight = (labelSize.value * 1.05f).sp,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center
            )
        }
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

private fun queryDisplayName(context: Context, uri: Uri): String {
    var name = uri.lastPathSegment ?: "file"
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                val value = cursor.getString(idx)
                if (!value.isNullOrBlank()) name = value
            }
        }
    }
    return name
}

private fun extAllowed(platform: String, name: String): Boolean {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (platform) {
        "android", "android-admin" -> ext == "apk"
        "harmony", "harmony-admin" -> ext == "hap" || ext == "zip"
        "ios" -> ext == "ipa" || ext == "zip"
        else -> true
    }
}

private fun appMimeFor(ext: String): String = when (ext.lowercase()) {
    "apk" -> "application/vnd.android.package-archive"
    "hap", "zip" -> "application/zip"
    "ipa" -> "application/octet-stream"
    else -> "application/octet-stream"
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure { Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show() }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun openSharedFile(context: Context, shared: SharedFile) {
    val file = File(shared.path)
    if (!file.isFile || file.length() <= 0) {
        Toast.makeText(context, "文件不存在或已损坏", Toast.LENGTH_SHORT).show()
        return
    }
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, shared.mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toast.makeText(context, "已下载到本地：${file.name}", Toast.LENGTH_LONG).show()
    }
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