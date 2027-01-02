package cn.zmvip.mm.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import cn.zmvip.mm.BuildConfig
import cn.zmvip.mm.PushDemoActivity
import cn.zmvip.mm.MainViewModel
import cn.zmvip.mm.data.SavedAccount
import cn.zmvip.mm.data.UpdateDownloadPhase

@Composable
private fun NotificationSettingsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    val notificationsEnabled = remember(refresh) {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val channel = remember(refresh) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java)?.getNotificationChannel("mm_messages")
        } else {
            null
        }
    }
    val batteryIgnored = remember(refresh) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
    }
    val manufacturer = Build.MANUFACTURER.orEmpty()

    fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        runCatching { context.startActivity(intent) }.onFailure {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }

    fun openBatterySettings() {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }.onFailure {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenTopBar("消息通知", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("当前状态", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    NotificationStatusRow(
                        "通知权限",
                        if (notificationsEnabled) "已允许" else "未允许",
                        notificationsEnabled
                    )
                    NotificationStatusRow(
                        "消息通知渠道",
                        when {
                            channel == null -> "未创建"
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                channel.importance >= NotificationManager.IMPORTANCE_HIGH -> "高重要性（可横幅提醒）"
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                channel.importance >= NotificationManager.IMPORTANCE_DEFAULT -> "默认重要性"
                            else -> "低重要性（可能不提醒）"
                        },
                        channel != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            channel.importance >= NotificationManager.IMPORTANCE_DEFAULT
                    )
                    NotificationStatusRow(
                        "后台电池限制",
                        if (batteryIgnored) "已允许后台运行" else "可能被系统限制",
                        batteryIgnored
                    )
                    Text(
                        "后台消息已接入厂商推送；语音/视频来电需要允许 MM 在后台运行，建议点击下方“电池设置”设为不限制，并在系统“应用启动管理”中允许自启动和后台活动。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { openNotificationSettings() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("通知设置", fontSize = 12.sp)
                        }
                        Button(
                            onClick = { openBatterySettings() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("电池设置", fontSize = 12.sp)
                        }
                    }
                    TextButton(
                        onClick = { refresh += 1 },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("重新检测", fontSize = 12.sp)
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("角标说明", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "桌面数字角标由手机桌面和通知设置共同决定。请在系统通知设置中允许 MM 的通知、角标或桌面图标标记；不支持数字角标的桌面通常只显示红点。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("${manufacturer.ifBlank { "当前手机" }} 后台设置建议", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    vendorGuide(manufacturer).forEachIndexed { index, line ->
                        Row(
                            modifier = Modifier.padding(top = if (index == 0) 9.dp else 7.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                "${index + 1}.",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(20.dp)
                            )
                            Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun NotificationStatusRow(label: String, value: String, ok: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        Text(
            value,
            color = if (ok) Color(0xFF059669) else Color(0xFFDC2626),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun vendorGuide(manufacturer: String): List<String> {
    val m = manufacturer.lowercase()
    return when {
        m.contains("xiaomi") || m.contains("redmi") -> listOf(
            "打开系统设置 → 应用设置 → 应用管理 → MM。",
            "进入“通知管理”，允许通知、横幅和桌面角标。",
            "进入“省电策略”，选择“无限制”。",
            "在“自启动”中允许 MM 自启动。"
        )
        m.contains("huawei") || m.contains("honor") -> listOf(
            "打开系统设置 → 应用 → 应用启动管理 → MM。",
            "关闭“自动管理”，手动允许自启动、关联启动和后台活动。",
            "在通知设置中允许 MM 的通知和角标。",
            "在电池优化中将 MM 设为“不允许优化”。"
        )
        m.contains("oppo") || m.contains("oneplus") || m.contains("realme") -> listOf(
            "打开系统设置 → 电池 → 应用耗电管理 → MM。",
            "允许后台运行和自启动。",
            "在通知管理中允许通知、横幅和桌面角标。",
            "必要时在最近任务中锁定 MM。"
        )
        m.contains("vivo") || m.contains("iqoo") -> listOf(
            "打开系统设置 → 电池 → 后台耗电管理 → MM。",
            "选择“允许后台高耗电”。",
            "在自启动管理中允许 MM 自启动。",
            "在通知设置中允许通知和桌面角标。"
        )
        else -> listOf(
            "打开系统设置 → 应用 → MM → 通知，允许通知和横幅。",
            "在电池设置中允许 MM 后台运行，或设为“不受限制”。",
            "如果桌面支持角标，请在通知设置中允许桌面图标标记。"
        )
    }
}

@Composable
private fun PermissionSettingsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = androidx.compose.ui.platform.LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    val manufacturer = Build.MANUFACTURER.orEmpty()

    fun openIntent(intent: Intent) {
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, "无法打开系统设置", Toast.LENGTH_SHORT).show()
        }
    }

    fun openAppDetails() {
        openIntent(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        )
    }

    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { refresh += 1 }

    fun runtimeMissing(): Array<String> {
        val list = mutableListOf<String>()
        fun add(permission: String, minSdk: Int = 0, maxSdk: Int = Int.MAX_VALUE) {
            if (Build.VERSION.SDK_INT < minSdk || Build.VERSION.SDK_INT > maxSdk) return
            if (ContextCompat.checkSelfPermission(context, permission) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                list.add(permission)
            }
        }
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.POST_NOTIFICATIONS, Build.VERSION_CODES.TIRAMISU)
        add(Manifest.permission.BLUETOOTH_CONNECT, Build.VERSION_CODES.S)
        add(Manifest.permission.READ_MEDIA_IMAGES, Build.VERSION_CODES.TIRAMISU)
        add(Manifest.permission.READ_MEDIA_VIDEO, Build.VERSION_CODES.TIRAMISU)
        add(Manifest.permission.READ_EXTERNAL_STORAGE, 0, Build.VERSION_CODES.S_V2)
        return list.toTypedArray()
    }

    fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    val notificationEnabled = remember(refresh) {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val overlayGranted = remember(refresh) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }
    val dndGranted = remember(refresh) {
        val manager = context.getSystemService(NotificationManager::class.java)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            manager?.isNotificationPolicyAccessGranted == true
    }
    val fullScreenGranted = remember(refresh) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            NotificationManagerCompat.from(context).canUseFullScreenIntent()
    }
    val batteryIgnored = remember(refresh) {
        (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenTopBar("权限管理", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("特殊权限", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    PermissionRow(
                        label = "通知权限",
                        granted = notificationEnabled,
                        hint = "接收消息和来电通知",
                        onOpen = {
                            openIntent(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            )
                        }
                    )
                    PermissionRow(
                        label = "悬浮窗 / 后台弹出",
                        granted = overlayGranted,
                        hint = "锁屏或后台弹出接听界面",
                        onOpen = {
                            openIntent(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    )
                    PermissionRow(
                        label = "勿扰访问权限",
                        granted = dndGranted,
                        hint = "勿扰模式下仍响铃提醒",
                        onOpen = {
                            openIntent(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        }
                    )
                    PermissionRow(
                        label = "全屏通知",
                        granted = fullScreenGranted,
                        hint = "来电时全屏显示接听界面",
                        onOpen = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                openIntent(
                                    Intent(
                                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            } else {
                                openAppDetails()
                            }
                        }
                    )
                    PermissionRow(
                        label = "后台运行（电池优化）",
                        granted = batteryIgnored,
                        hint = "设为不限制以接收来电",
                        onOpen = {
                            openIntent(
                                Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    )
                    PermissionRow(
                        label = "后台弹出界面 / 自启动",
                        granted = null,
                        hint = "在应用信息中开启（${manufacturer.ifBlank { "系统" }}）",
                        onOpen = { openAppDetails() }
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("应用权限", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    PermissionRow(
                        label = "相机",
                        granted = granted(Manifest.permission.CAMERA),
                        hint = "视频通话和拍摄",
                        onOpen = { runtimeLauncher.launch(arrayOf(Manifest.permission.CAMERA)) }
                    )
                    PermissionRow(
                        label = "麦克风",
                        granted = granted(Manifest.permission.RECORD_AUDIO),
                        hint = "语音通话和语音消息",
                        onOpen = { runtimeLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) }
                    )
                    PermissionRow(
                        label = "相册 / 存储",
                        granted = granted(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                Manifest.permission.READ_MEDIA_IMAGES
                            } else {
                                Manifest.permission.READ_EXTERNAL_STORAGE
                            }
                        ),
                        hint = "发送图片和视频",
                        onOpen = {
                            val missing = runtimeMissing()
                            if (missing.isEmpty()) openAppDetails() else runtimeLauncher.launch(missing)
                        }
                    )
                    Button(
                        onClick = {
                            val missing = runtimeMissing()
                            if (missing.isEmpty()) openAppDetails() else runtimeLauncher.launch(missing)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Text("一键申请未授权权限", fontSize = 12.5.sp)
                    }
                    TextButton(
                        onClick = { refresh += 1 },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("重新检测", fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean?,
    hint: String,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(
                hint,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        }
        Text(
            when (granted) {
                true -> "已授权"
                false -> "未授权"
                null -> "去设置"
            },
            color = when (granted) {
                true -> Color(0xFF059669)
                false -> Color(0xFFDC2626)
                null -> MaterialTheme.colorScheme.primary
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ChatHistoryScreen(vm: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.scanChatRecords() }
    val records = vm.chatRecords
    val totalCount = records.sumOf { it.count }
    val allSelected = records.isNotEmpty() && selected.containsAll(records.map { it.conversationId })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenTopBar("聊天记录管理", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "已扫描到 $totalCount 条本地聊天记录。删除后不会自动从服务器重新拉取；如需同步，请到「个人中心 → 同步聊天记录」手动同步（需交易密码）。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (vm.chatRecordsScanning) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp))
                }
            } else if (records.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                    Text("暂无本地聊天记录", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selected = if (allSelected) emptySet() else records.map { it.conversationId }.toSet()
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = allSelected, onCheckedChange = null)
                    Spacer(Modifier.width(8.dp))
                    Text("全选", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column {
                        records.forEachIndexed { index, item ->
                            val checked = selected.contains(item.conversationId)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selected = if (checked) selected - item.conversationId
                                        else selected + item.conversationId
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { on ->
                                        selected = if (on) selected + item.conversationId
                                        else selected - item.conversationId
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${item.count} 条 · ${formatBytes(item.bytes)}",
                                        fontSize = 11.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (index != records.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 52.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                )
                            }
                        }
                    }
                }
                Button(
                    onClick = { confirmDelete = true },
                    enabled = selected.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("删除选中聊天记录（${selected.size} 个会话）")
                }
                TextButton(
                    onClick = { vm.scanChatRecords() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("重新扫描")
                }
            }
        }
    }

    if (confirmDelete) {
        val ids = selected.toList()
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除聊天记录") },
            text = { Text("确定删除选中的本机聊天记录？删除后不会自动重新拉取服务器记录。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteChatRecords(ids) { selected = selected - ids.toSet() }
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            }
        )
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<SavedAccount?>(null) }
    var showNotificationSettings by rememberSaveable { mutableStateOf(false) }
    var showPermissionSettings by rememberSaveable { mutableStateOf(false) }
    var showChatHistory by rememberSaveable { mutableStateOf(false) }

    if (showNotificationSettings) {
        NotificationSettingsScreen(onBack = { showNotificationSettings = false })
        return
    }
    if (showPermissionSettings) {
        PermissionSettingsScreen(onBack = { showPermissionSettings = false })
        return
    }
    if (showChatHistory) {
        ChatHistoryScreen(vm, onBack = { showChatHistory = false })
        return
    }

    LaunchedEffect(vm.user?.uid) { vm.refreshCacheSize() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenTopBar("设置", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CurrentAccountCard(vm)

            vm.error?.let {
                ErrorBanner(it) { vm.clearError() }
            }

            SectionLabel("切换账号", "${vm.accounts.size} 个已保存账号")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column {
                    vm.accounts.forEachIndexed { index, account ->
                        SavedAccountRow(
                            account = account,
                            current = account.user.uid == vm.user?.uid,
                            busy = vm.switchingAccount,
                            onSwitch = { vm.switchAccount(account.user.uid) },
                            onRemove = { removeTarget = account }
                        )
                        if (index != vm.accounts.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 64.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )
                        }
                    }
                    if (vm.accounts.isNotEmpty()) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.beginAddAccount() }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            "添加账号",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp
                        )
                    }
                }
            }

            SectionLabel("消息", "通知与角标")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showNotificationSettings = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("消息通知", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "通知权限、桌面角标与后台运行限制",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp
                        )
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPermissionSettings = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("权限管理", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "通知、悬浮窗、勿扰、全屏通知、电池与相机麦克风权限",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp
                        )
                    }
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            SectionLabel("存储", "缓存与聊天记录")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showChatHistory = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("聊天记录管理", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "扫描本机聊天记录并按会话选择性删除",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.5.sp
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 52.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { confirmClearCache = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("清除本地缓存", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (vm.cacheSizeBytes > 0) "会话、好友、联系人等缓存（不含聊天记录）· ${formatBytes(vm.cacheSizeBytes)}"
                                else "暂无缓存，不影响服务器数据",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.5.sp
                            )
                        }
                        Text("清理", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            }

            Button(
                onClick = { confirmLogout = true },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("退出当前账号", fontWeight = FontWeight.SemiBold)
            }

            Text(
                text = "MM · v${BuildConfig.VERSION_NAME}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("退出登录") },
            text = { Text("确定退出当前账号？本机保存的其他账号仍会保留。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    vm.logout()
                }) {
                    Text("退出", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) { Text("取消") }
            }
        )
    }

    if (confirmClearCache) {
        AlertDialog(
            onDismissRequest = { confirmClearCache = false },
            title = { Text("清除本地缓存") },
            text = { Text("将删除本机缓存的会话、好友与联系人数据，不会清理聊天记录，也不会影响服务器上的数据。") },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearLocalCache()
                    confirmClearCache = false
                }) {
                    Text("清除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearCache = false }) { Text("取消") }
            }
        )
    }

    removeTarget?.let { account ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("移除账号") },
            text = { Text("从本机移除账号 ${account.user.displayName}（UID ${account.user.uid}）？") },
            confirmButton = {
                TextButton(onClick = {
                    vm.removeSavedAccount(account.user.uid)
                    removeTarget = null
                }) {
                    Text("移除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) { Text("取消") }
            }
        )
    }
}


@Composable
fun PersonalCenterScreen(vm: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val me = vm.user ?: return
    val context = LocalContext.current
    var showEditProfile by remember { mutableStateOf(false) }
    var showLoginPassword by remember { mutableStateOf(false) }
    var showTradePassword by remember { mutableStateOf(false) }
    var showSyncChat by remember { mutableStateOf(false) }
    var contactMode by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(me.uid) {
        if (vm.contacts == null) vm.refreshContacts()
        if (vm.wallet == null) vm.refreshWallet()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenTopBar("个人中心", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(
                            name = me.displayName,
                            avatar = me.avatar,
                            uid = me.uid,
                            size = 78.dp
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
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { showEditProfile = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("编辑资料")
                    }
                }
            }

            SectionLabel("聊天记录", "跨设备同步")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                AccountRow(
                    icon = Icons.Rounded.Refresh,
                    title = "同步聊天记录",
                    subtitle = if (vm.chatSyncBusy) "正在同步…" else "手动同步服务器最近 3 天聊天记录（需交易密码）"
                ) { showSyncChat = true }
            }

            SectionLabel("账号与安全", "登录密码与联系方式")
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column {
                    AccountRow(
                        icon = Icons.Rounded.Lock,
                        title = "修改登录密码",
                        subtitle = "定期更换密码，保护账号安全"
                    ) { showLoginPassword = true }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 52.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                    AccountRow(
                        icon = Icons.Rounded.Lock,
                        title = "交易密码",
                        subtitle = if (vm.wallet?.tradePasswordSet == true) "已设置，用于转账等资金操作" else "未设置，建议立即设置"
                    ) { showTradePassword = true }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 52.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                    AccountRow(
                        icon = Icons.Rounded.Phone,
                        title = "绑定手机号",
                        subtitle = vm.contacts?.phone?.takeIf { it.isNotBlank() }?.let { maskPhone(it) } ?: "未绑定"
                    ) { contactMode = "phone" }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 52.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                    AccountRow(
                        icon = Icons.Rounded.Email,
                        title = "绑定邮箱",
                        subtitle = vm.contacts?.email?.takeIf { it.isNotBlank() } ?: "未绑定"
                    ) { contactMode = "email" }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 52.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                    AccountRow(
                        icon = Icons.Rounded.Notifications,
                        title = "推送截图演示",
                        subtitle = "内部使用：订阅号列表 / 详情 / 通知栏"
                    ) { context.startActivity(Intent(context, PushDemoActivity::class.java)) }
                }
            }

            Text(
                text = "MM · v${BuildConfig.VERSION_NAME}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showSyncChat) {
        var password by remember { mutableStateOf("") }
        var result by remember { mutableStateOf<String?>(null) }
        val tradeSet = vm.wallet?.tradePasswordSet == true
        AlertDialog(
            onDismissRequest = { if (!vm.chatSyncBusy) showSyncChat = false },
            title = { Text("同步聊天记录", fontWeight = FontWeight.SemiBold) },
            text = {
                Column {
                    Text(
                        "将从服务器同步最近 3 天的聊天记录，需要验证 6 位交易密码。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    if (!tradeSet) {
                        Text(
                            "还没有设置交易密码，请先在钱包页设置。",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("交易密码（6 位数字）") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    result?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            fontSize = 12.sp,
                            color = if (it.startsWith("已同步")) Color(0xFF059669)
                            else MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!tradeSet) {
                            showSyncChat = false
                        } else if (password.length == 6 && !vm.chatSyncBusy) {
                            vm.syncChatHistory(password) { msg ->
                                password = ""
                                if (msg.startsWith("已同步")) {
                                    result = msg
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    showSyncChat = false
                                } else {
                                    result = msg
                                }
                            }
                        }
                    },
                    enabled = tradeSet && password.length == 6 && !vm.chatSyncBusy
                ) {
                    Text(if (vm.chatSyncBusy) "同步中…" else "开始同步")
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!vm.chatSyncBusy) showSyncChat = false }) { Text("取消") }
            }
        )
    }

    if (showEditProfile) {
        EditProfileDialog(vm) { showEditProfile = false }
    }
    if (showLoginPassword) {
        ChangeLoginPasswordDialog(vm) { showLoginPassword = false }
    }
    if (showTradePassword) {
        TradePasswordDialog(vm) { showTradePassword = false }
    }
    contactMode?.let { mode ->
        ContactBindingDialog(vm, mode) { contactMode = null }
    }
}

@Composable
private fun AccountRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
private fun ChangeLoginPasswordDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var hide by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = { if (!vm.passwordBusy) onDismiss() },
        title = { Text("修改登录密码", fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Text(
                    "新密码长度需为 6-64 位，请勿与交易密码相同。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = oldPassword,
                    onValueChange = { oldPassword = it.take(64) },
                    label = { Text("原登录密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it.take(64) },
                    label = { Text("新登录密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it.take(64) },
                    label = { Text("确认新登录密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.5.sp)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !vm.passwordBusy,
                onClick = {
                    when {
                        oldPassword.isEmpty() -> errorText = "请输入原登录密码"
                        newPassword.length < 6 -> errorText = "新密码至少 6 位"
                        newPassword != confirm -> errorText = "两次输入的新密码不一致"
                        newPassword == oldPassword -> errorText = "新密码不能与原密码相同"
                        else -> {
                            errorText = null
                            vm.changeLoginPassword(oldPassword, newPassword) { err ->
                                if (err == null) {
                                    Toast.makeText(context, "登录密码已修改", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                } else {
                                    errorText = err
                                }
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                if (vm.passwordBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !vm.passwordBusy) { Text("取消") }
        }
    )
}

@Composable
private fun ContactBindingDialog(vm: MainViewModel, mode: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val isPhone = mode == "phone"
    val current = vm.contacts
    var value by remember(mode) {
        mutableStateOf(if (isPhone) current?.phone ?: "" else current?.email ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!vm.contactsBusy) onDismiss() },
        title = { Text(if (isPhone) "绑定手机号" else "绑定邮箱", fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Text(
                    if (isPhone) "绑定后可用于账号找回与安全验证。" else "绑定后可用于账号找回与接收通知。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it.take(if (isPhone) 20 else 120) },
                    label = { Text(if (isPhone) "手机号" else "邮箱") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPhone) KeyboardType.Phone else KeyboardType.Email
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "留空后保存即可解绑。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                errorText?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.5.sp)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !vm.contactsBusy,
                onClick = {
                    val trimmed = value.trim()
                    if (isPhone && trimmed.isNotEmpty() && !trimmed.matches(Regex("^\\+?[0-9]{5,20}$"))) {
                        errorText = "手机号格式不正确"
                        return@Button
                    }
                    if (!isPhone && trimmed.isNotEmpty() && !trimmed.matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))) {
                        errorText = "邮箱格式不正确"
                        return@Button
                    }
                    errorText = null
                    val phone = if (isPhone) trimmed else current?.phone ?: ""
                    val email = if (isPhone) current?.email ?: "" else trimmed
                    vm.updateContacts(phone, email) { err ->
                        if (err == null) {
                            Toast.makeText(
                                context,
                                if (trimmed.isEmpty()) "已解绑" else "绑定成功",
                                Toast.LENGTH_SHORT
                            ).show()
                            onDismiss()
                        } else {
                            errorText = err
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp)
            ) {
                if (vm.contactsBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !vm.contactsBusy) { Text("取消") }
        }
    )
}

private fun maskPhone(phone: String): String =
    if (phone.length >= 7) phone.take(3) + "****" + phone.takeLast(4) else phone

@Composable
fun AboutScreen(vm: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var feedbackType by rememberSaveable { mutableStateOf("bug") }
    var content by rememberSaveable { mutableStateOf("") }
    var contact by rememberSaveable { mutableStateOf("") }
    var openFaq by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        vm.resetFeedbackState()
        if (!vm.updateChecked) vm.checkUpdate()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        ScreenTopBar("关于", onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            BrandCard()
            UpdateCard(vm) { filePath -> installApk(context, filePath) }
            HelpCard(
                type = feedbackType,
                content = content,
                contact = contact,
                openFaq = openFaq,
                busy = vm.feedbackBusy,
                done = vm.feedbackDone,
                error = vm.feedbackError,
                onType = { feedbackType = it; vm.resetFeedbackState() },
                onContent = { content = it; vm.resetFeedbackState() },
                onContact = { contact = it; vm.resetFeedbackState() },
                onToggleFaq = { openFaq = if (openFaq == it) -1 else it },
                onSubmit = { vm.submitFeedback(feedbackType, content, contact) }
            )
            Text(
                text = "MM · v${BuildConfig.VERSION_NAME}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ScreenTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BrandGradient)
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompactIconButton(onClick = onBack, size = 26.dp) {
            Icon(
                Icons.Rounded.ArrowBack,
                contentDescription = "返回",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CurrentAccountCard(vm: MainViewModel) {
    val me = vm.user ?: return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(BrandGradient)
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(
                name = me.displayName,
                avatar = me.avatar,
                uid = me.uid,
                size = 58.dp
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    me.displayName,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "@${me.username} · UID ${me.uid}",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = Color.White.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        "当前使用中",
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(title: String, subtitle: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        if (subtitle != null) {
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SavedAccountRow(
    account: SavedAccount,
    current: Boolean,
    busy: Boolean,
    onSwitch: () -> Unit,
    onRemove: () -> Unit
) {
    val user = account.user
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileAvatar(
            name = user.displayName,
            avatar = user.avatar,
            uid = user.uid,
            size = 44.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                user.displayName,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "UID ${user.uid} · @${user.username}",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (current) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    "使用中",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        } else {
            if (account.token.isBlank()) {
                Text(
                    "需登录",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 11.sp
                )
            } else {
                TextButton(onClick = onSwitch, enabled = !busy) {
                    Text("切换", fontSize = 12.sp)
                }
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "移除账号",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun BrandCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(BrandGradient)
            .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                color = Color.White.copy(alpha = 0.18f),
                shape = RoundedCornerShape(22.dp)
            ) {
                Text(
                    "MM",
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text("安全、即时、跨平台", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                color = Color.White.copy(alpha = 0.76f),
                fontSize = 11.5.sp
            )
        }
    }
}

@Composable
private fun UpdateCard(vm: MainViewModel, onInstall: (String?) -> Unit) {
    val release = vm.latestRelease
    val downloadState = vm.updateDownload.takeIf { it.releaseId == release?.id }
    val phase = downloadState?.phase ?: UpdateDownloadPhase.IDLE
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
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
            Text(
                "当前版本 v${BuildConfig.VERSION_NAME}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )

            if (vm.updateChecking) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            vm.updateError?.let {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                Spacer(Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            "发现新版本 v${release.version}",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (release.changelog.isNotBlank()) {
                            Spacer(Modifier.height(5.dp))
                            Text(
                                release.changelog,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            formatSize(release.fileSize),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                        if (downloadState != null && phase != UpdateDownloadPhase.IDLE) {
                            Spacer(Modifier.height(10.dp))
                            if (downloadState.total > 0) {
                                LinearProgressIndicator(
                                    progress = (downloadState.downloaded.toFloat() / downloadState.total)
                                        .coerceIn(0f, 1f),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${formatBytes(downloadState.downloaded)} / ${formatBytes(downloadState.total)} · ${downloadState.percent}%",
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                                fontSize = 11.sp
                            )
                            when {
                                phase == UpdateDownloadPhase.READY -> Text(
                                    "安装包已下载完成，点击下方立即安装",
                                    color = Color(0xFF16A34A),
                                    fontSize = 11.5.sp
                                )
                                phase == UpdateDownloadPhase.FAILED -> Text(
                                    "下载中断${downloadState.error?.let { "：$it" } ?: ""}，点击可继续续传",
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 11.5.sp
                                )
                                phase == UpdateDownloadPhase.PAUSED -> Text(
                                    "已暂停，点击继续将从断点续传",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                when (phase) {
                                    UpdateDownloadPhase.DOWNLOADING -> vm.pauseUpdateDownload()
                                    UpdateDownloadPhase.READY -> onInstall(downloadState?.filePath)
                                    else -> vm.startUpdateDownload(release)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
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
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "已是最新版本",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun HelpCard(
    type: String,
    content: String,
    contact: String,
    openFaq: Int,
    busy: Boolean,
    done: Boolean,
    error: String?,
    onType: (String) -> Unit,
    onContent: (String) -> Unit,
    onContact: (String) -> Unit,
    onToggleFaq: (Int) -> Unit,
    onSubmit: () -> Unit
) {
    val faqs = listOf(
        "如何添加好友？" to "进入「通讯录」，点击右上角 + 输入用户名或 UID，发送申请，对方同意后即可聊天。",
        "如何切换账号？" to "进入「我的 - 设置 - 切换账号」，可添加多个账号并在本机快速切换。",
        "消息会多端同步吗？" to "同一账号登录 Web、Android、HarmonyOS 或 iOS 后，消息与会话会实时同步。",
        "忘记密码怎么办？" to "请联系管理员重置密码，登录后请在设置中修改为个人密码。"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.HelpOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(9.dp))
                Text("帮助与反馈", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            faqs.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleFaq(index) }
                        .padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        item.first,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        if (openFaq == index) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (openFaq == index) {
                    Text(
                        item.second,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.3.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )
            Text("意见反馈", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FeedbackTypeChip("问题反馈", type == "bug") { onType("bug") }
                FeedbackTypeChip("功能建议", type == "feature") { onType("feature") }
                FeedbackTypeChip("其他", type == "other") { onType("other") }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = content,
                onValueChange = onContent,
                label = { Text("反馈内容") },
                placeholder = { Text("请描述你遇到的问题或建议") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = contact,
                onValueChange = onContact,
                label = { Text("联系方式（选填）") },
                placeholder = { Text("邮箱、手机号或 UID") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
            if (done) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text("反馈已提交，感谢你的建议", color = Color(0xFF16A34A), fontSize = 12.5.sp)
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onSubmit,
                enabled = content.isNotBlank() && !busy,
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("提交中…")
                } else {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("提交反馈")
                }
            }
        }
    }
}

@Composable
private fun FeedbackTypeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Text(
            text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}

private fun installApk(context: Context, filePath: String?) {
    val file = filePath?.let { java.io.File(it) }
    if (file == null || !file.isFile || file.length() <= 0) {
        Toast.makeText(context, "安装包不存在，请重新下载", Toast.LENGTH_SHORT).show()
        return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
        Toast.makeText(context, "请允许 MM 安装未知应用后再次点击安装", Toast.LENGTH_LONG).show()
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
