package cn.zmvip.mm.admin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.zmvip.mm.admin.MainViewModel
import cn.zmvip.mm.admin.data.Perm
import cn.zmvip.mm.admin.data.hasPermission
import cn.zmvip.mm.admin.data.SubscriptionAccount
import cn.zmvip.mm.admin.data.SubscriptionLink
import cn.zmvip.mm.admin.data.SubscriptionMenu
import cn.zmvip.mm.admin.data.SubscriptionModule
import cn.zmvip.mm.admin.data.subscriptionModuleLabel

private val accent = Color(0xFF4F46E5)
private val muted = Color(0xFF64748B)
private val faint = Color(0xFF94A3B8)
private val danger = Color(0xFFB91C1C)
private val moduleTypes = listOf(
    "notice" to "公告",
    "rich_text" to "图文",
    "banner" to "横幅",
    "links" to "链接",
    "button" to "按钮"
)

private data class ModuleDraft(
    val type: String = "notice",
    val title: String = "",
    val content: String = "",
    val image: String = "",
    val link: String = "",
    val itemsText: String = "",
    val enabled: Boolean = true
)

private data class MenuChildDraft(
    val title: String = "",
    val type: String = "link",
    val value: String = ""
)

private data class MenuDraft(
    val title: String = "",
    val type: String = "link",
    val value: String = "",
    val children: List<MenuChildDraft> = emptyList()
)

@Composable
internal fun SubscriptionsTab(vm: MainViewModel) {
    var creating by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf<SubscriptionAccount?>(null) }
    var pushing by remember { mutableStateOf<SubscriptionAccount?>(null) }
    var deleting by remember { mutableStateOf<SubscriptionAccount?>(null) }
    val canCreate = vm.user?.hasPermission(Perm.SUBSCRIPTIONS_CREATE) == true
    val canEdit = vm.user?.hasPermission(Perm.SUBSCRIPTIONS_EDIT) == true
    val canModules = vm.user?.hasPermission(Perm.SUBSCRIPTIONS_MODULES) == true
    val canPush = vm.user?.hasPermission(Perm.SUBSCRIPTIONS_PUSH) == true
    val canDelete = vm.user?.hasPermission(Perm.SUBSCRIPTIONS_DELETE) == true

    LaunchedEffect(Unit) {
        if (vm.subscriptions.isEmpty()) vm.loadSubscriptions()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("订阅号", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "共 ${vm.subscriptions.size} 个 · 系统与普通订阅号",
                    fontSize = 10.5.sp,
                    color = faint,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            TextButton(onClick = { vm.loadSubscriptions() }, enabled = !vm.subscriptionsLoading) {
                Text("刷新", fontSize = 12.sp)
            }
            if (canCreate) {
                Button(
                    onClick = { creating = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Text("新建", fontSize = 11.sp)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val systemCount = vm.subscriptions.count { it.isSystem }
            FilterChip("全部 ${vm.subscriptions.size}", vm.subscriptionFilter == "all") {
                vm.selectSubscriptionFilter("all")
            }
            FilterChip("系统 $systemCount", vm.subscriptionFilter == "system") {
                vm.selectSubscriptionFilter("system")
            }
            FilterChip(
                "普通 ${vm.subscriptions.size - systemCount}",
                vm.subscriptionFilter == "custom"
            ) { vm.selectSubscriptionFilter("custom") }
            FilterChip("已停用 ${vm.subscriptions.count { !it.enabled }}", vm.subscriptionFilter == "disabled") {
                vm.selectSubscriptionFilter("disabled")
            }
        }

        when {
            vm.subscriptionsLoading && vm.subscriptions.isEmpty() -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
            vm.visibleSubscriptions.isEmpty() -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        if (vm.subscriptions.isEmpty()) "还没有订阅号" else "当前筛选下没有订阅号",
                        fontSize = 12.sp,
                        color = faint
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(vm.visibleSubscriptions, key = { it.id }) { item ->
                        SubscriptionCard(
                            item = item,
                            canEdit = canEdit,
                            canModules = canModules,
                            canPush = canPush,
                            canDelete = canDelete,
                            onManage = { managing = item },
                            onPush = { pushing = item },
                            onDelete = { deleting = item },
                            onToggle = { vm.toggleSubscription(item) }
                        )
                    }
                }
            }
        }
    }

    if (creating) {
        CreateSubscriptionDialog(
            vm = vm,
            onDismiss = { creating = false }
        )
    }
    managing?.let { item ->
        ManageSubscriptionDialog(vm = vm, item = item, onDismiss = { managing = null })
    }
    pushing?.let { item ->
        PushSubscriptionDialog(vm = vm, item = item, onDismiss = { pushing = null })
    }
    deleting?.let { item ->
        ConfirmDialog(
            title = "删除订阅号",
            message = "确定删除「${item.name}」？该订阅号的会话与消息会一并清除，且无法恢复。",
            confirmLabel = "删除",
            onConfirm = {
                vm.deleteSubscription(item)
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun SubscriptionCard(
    item: SubscriptionAccount,
    canEdit: Boolean,
    canModules: Boolean,
    canPush: Boolean,
    canDelete: Boolean,
    onManage: () -> Unit,
    onPush: () -> Unit,
    onDelete: () -> Unit,
    onToggle: () -> Unit
) {
    val canManage = canEdit || canModules
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canManage) Modifier.clickable(onClick = onManage) else Modifier),
        shape = RoundedCornerShape(14.dp),
        color = Color.White
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AdminAvatar(item.name, item.avatar, item.id.toInt(), 44.dp, text = item.avatarText)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        if (item.isSystem) {
                            Tag("系统订阅号", Color(0xFF6D28D9), Color(0xFFF3E8FF))
                        } else {
                            Tag("普通订阅号", accent, Color(0xFFEEF2FF))
                        }
                        if (!item.enabled) {
                            Spacer(Modifier.width(4.dp))
                            Tag("已停用", Color(0xFFB45309), Color(0xFFFEF3C7))
                        }
                    }
                    Text(
                        item.description.ifBlank { "暂无简介" },
                        fontSize = 11.sp,
                        color = muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                    Text(
                        "模块 ${item.moduleCount} · 用户 ${item.userCount}",
                        fontSize = 10.sp,
                        color = faint,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (canEdit) {
                    Switch(checked = item.enabled, onCheckedChange = { onToggle() })
                } else {
                    Tag(if (item.enabled) "已启用" else "已停用", muted, Color(0xFFF1F5F9))
                }
            }
            if (canManage || canPush || (canDelete && !item.isSystem) || item.isSystem) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canManage) {
                        SmallAction("管理", accent, Color(0xFFEEF2FF), true, onManage)
                    }
                    if (canPush) {
                        SmallAction("推送", Color(0xFF047857), Color(0xFFECFDF5), true, onPush)
                    }
                    if (canDelete && !item.isSystem) {
                        SmallAction("删除", danger, Color(0xFFFEF2F2), true, onDelete)
                    } else if (item.isSystem) {
                        Text("系统订阅号不可删除", fontSize = 9.5.sp, color = faint)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateSubscriptionDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf("") }
    var avatarText by remember { mutableStateOf("") }
    var enabled by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建普通订阅号", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                DialogLabel("名称")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(64); errorText = null },
                    singleLine = true,
                    placeholder = { Text("如：产品动态", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("简介")
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(512) },
                    minLines = 2,
                    maxLines = 3,
                    placeholder = { Text("向用户介绍这个订阅号", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("头像地址（可选）")
                OutlinedTextField(
                    value = avatar,
                    onValueChange = { avatar = it },
                    singleLine = true,
                    placeholder = { Text("https://…", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("文字头像（无图片时显示，最多 9 字）")
                OutlinedTextField(
                    value = avatarText,
                    onValueChange = { avatarText = it.take(9) },
                    singleLine = true,
                    placeholder = { Text("如：产品更新", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "3 字以内一排，4-6 字两排，7-9 字三排，自动均分缩放",
                    fontSize = 10.sp,
                    color = faint,
                    modifier = Modifier.padding(top = 4.dp)
                )
                SwitchRow("启用订阅号", "启用后用户会话列表可见", enabled, { enabled = it })
                errorText?.let {
                    Text(it, fontSize = 11.sp, color = danger, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting,
                onClick = {
                    if (name.isBlank()) {
                        errorText = "请输入订阅号名称"
                        return@TextButton
                    }
                    submitting = true
                    vm.createSubscription(name, avatar, avatarText, description, enabled) { err ->
                        submitting = false
                        if (err == null) onDismiss() else errorText = err
                    }
                }
            ) { Text(if (submitting) "创建中…" else "创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ManageSubscriptionDialog(vm: MainViewModel, item: SubscriptionAccount, onDismiss: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<SubscriptionAccount?>(null) }
    var name by remember { mutableStateOf(item.name) }
    var description by remember { mutableStateOf(item.description) }
    var avatar by remember { mutableStateOf(item.avatar) }
    var avatarText by remember { mutableStateOf(item.avatarText) }
    var enabled by remember { mutableStateOf(item.enabled) }
    var modules by remember { mutableStateOf<List<ModuleDraft>>(emptyList()) }
    var menus by remember { mutableStateOf<List<MenuDraft>>(emptyList()) }
    var savingMeta by remember { mutableStateOf(false) }
    var savingModules by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var pushOpen by remember { mutableStateOf(false) }
    var systemOpen by remember { mutableStateOf(false) }
    val canEdit = vm.user?.hasPermission(Perm.SUBSCRIPTIONS_EDIT) == true
    val canModules = vm.user?.hasPermission(Perm.SUBSCRIPTIONS_MODULES) == true
    val canPush = vm.user?.hasPermission(Perm.SUBSCRIPTIONS_PUSH) == true
    val canSystem = vm.user?.hasPermission(Perm.SYSTEM_MESSAGES_VIEW) == true

    LaunchedEffect(item.id) {
        vm.fetchSubscription(item.id) { data, err ->
            loading = false
            loadError = err
            if (data != null) {
                detail = data
                name = data.name
                description = data.description
                avatar = data.avatar
                avatarText = data.avatarText
                enabled = data.enabled
                modules = data.modules.orEmpty().map { it.toDraft() }
                menus = data.menus.orEmpty().map { it.toDraft() }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.92f),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFFF8FAFC)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("管理订阅号", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (item.isSystem) "系统订阅号" else "普通订阅号",
                            fontSize = 10.5.sp,
                            color = muted
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }

                when {
                    loading -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                    loadError != null -> {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(loadError ?: "加载失败", fontSize = 12.sp, color = danger)
                        }
                    }
                    else -> {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp)
                        ) {
                            DialogLabel("名称")
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it.take(64); errorText = null },
                                singleLine = true,
                                enabled = canEdit,
                                modifier = Modifier.fillMaxWidth()
                            )
                            DialogLabel("简介")
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it.take(512) },
                                minLines = 2,
                                maxLines = 3,
                                enabled = canEdit,
                                modifier = Modifier.fillMaxWidth()
                            )
                            DialogLabel("头像地址")
                            OutlinedTextField(
                                value = avatar,
                                onValueChange = { avatar = it },
                                singleLine = true,
                                enabled = canEdit,
                                placeholder = { Text("https://…", fontSize = 12.sp) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            DialogLabel("文字头像（无图片时显示，最多 9 字）")
                            OutlinedTextField(
                                value = avatarText,
                                onValueChange = { avatarText = it.take(9) },
                                singleLine = true,
                                enabled = canEdit,
                                placeholder = { Text("如：产品更新", fontSize = 12.sp) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "3 字以内一排，4-6 字两排，7-9 字三排，自动均分缩放",
                                fontSize = 10.sp,
                                color = faint,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            if (canEdit) {
                                SwitchRow("启用订阅号", "停用后从用户会话列表隐藏", enabled, { enabled = it })
                            } else {
                                Text(
                                    if (enabled) "当前状态：已启用" else "当前状态：已停用",
                                    fontSize = 11.sp,
                                    color = muted,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                            if (canEdit || canPush) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (canEdit) {
                                        Button(
                                            onClick = {
                                                if (name.isBlank()) {
                                                    errorText = "请输入订阅号名称"
                                                    return@Button
                                                }
                                                savingMeta = true
                                                vm.saveSubscription(
                                                    item, name, avatar, avatarText, description, enabled,
                                                    menus.map { it.toModel() }
                                                ) { err ->
                                                    savingMeta = false
                                                    if (err == null) errorText = null else errorText = err
                                                }
                                            },
                                            enabled = !savingMeta,
                                            shape = RoundedCornerShape(10.dp)
                                        ) { Text(if (savingMeta) "保存中…" else "保存基础信息", fontSize = 11.sp) }
                                    }
                                    if (canPush) {
                                        OutlinedButton(
                                            onClick = { errorText = null; pushOpen = true },
                                            shape = RoundedCornerShape(10.dp)
                                        ) { Text("推送消息", fontSize = 11.sp) }
                                    }
                                }
                            }

                            if (item.isSystem && canSystem) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFEEF2FF)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("系统消息推送", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                            Text(
                                                "888 等项目的推送接口、规则、定时与 Webhook 转发",
                                                fontSize = 10.sp,
                                                color = muted,
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                        }
                                        Button(
                                            onClick = { systemOpen = true },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) { Text("配置", fontSize = 11.sp) }
                                    }
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("聊天窗口模块", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        "用户打开订阅号后按顺序展示，最多 50 个",
                                        fontSize = 10.sp,
                                        color = faint,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                if (canModules) {
                                    Button(
                                        onClick = { modules = modules + ModuleDraft() },
                                        enabled = modules.size < 50,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) { Text("添加模块", fontSize = 11.sp) }
                                }
                            }

                            if (modules.isEmpty()) {
                                Text(
                                    "还没有模块，添加后用户可在聊天窗口查看。",
                                    fontSize = 11.sp,
                                    color = faint,
                                    modifier = Modifier.padding(vertical = 14.dp)
                                )
                            } else {
                                modules.forEachIndexed { index, draft ->
                                    ModuleEditorCard(
                                        index = index,
                                        total = modules.size,
                                        draft = draft,
                                        onChange = { updated ->
                                            modules = modules.toMutableList().also { it[index] = updated }
                                        },
                                        onUp = {
                                            if (index > 0) {
                                                modules = modules.toMutableList().also {
                                                    val tmp = it[index - 1]
                                                    it[index - 1] = it[index]
                                                    it[index] = tmp
                                                }
                                            }
                                        },
                                        onDown = {
                                            if (index < modules.size - 1) {
                                                modules = modules.toMutableList().also {
                                                    val tmp = it[index + 1]
                                                    it[index + 1] = it[index]
                                                    it[index] = tmp
                                                }
                                            }
                                        },
                                        onDelete = {
                                            modules = modules.filterIndexed { i, _ -> i != index }
                                        }
                                    )
                                }
                            }
                            errorText?.let {
                                Text(it, fontSize = 11.sp, color = danger, modifier = Modifier.padding(top = 8.dp))
                            }
                            Spacer(Modifier.height(12.dp))
                            if (canModules) {
                                Button(
                                    onClick = {
                                        savingModules = true
                                        vm.saveSubscriptionModules(
                                            item.id,
                                            modules.mapIndexed { index, draft ->
                                                SubscriptionModule(
                                                    type = draft.type,
                                                    title = draft.title,
                                                    content = draft.content,
                                                    image = draft.image,
                                                    link = draft.link,
                                                    items = parseLinks(draft.itemsText),
                                                    sort = index,
                                                    enabled = if (draft.enabled) 1 else 0
                                                )
                                            }
                                        ) { err ->
                                            savingModules = false
                                            if (err == null) errorText = null else errorText = err
                                        }
                                    },
                                    enabled = !savingModules,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                ) { Text(if (savingModules) "保存中…" else "保存聊天窗口", fontSize = 12.sp) }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("底部自定义菜单", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    Text(
                                        "最多 3 个主菜单，每个主菜单最多 5 个子菜单",
                                        fontSize = 10.sp,
                                        color = faint,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                if (canEdit) {
                                    Button(
                                        onClick = { menus = menus + MenuDraft() },
                                        enabled = menus.size < 3,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) { Text("添加主菜单", fontSize = 11.sp) }
                                }
                            }

                            if (menus.isEmpty()) {
                                Text(
                                    "还没有底部菜单，用户打开订阅号时底部不显示菜单。",
                                    fontSize = 11.sp,
                                    color = faint,
                                    modifier = Modifier.padding(vertical = 14.dp)
                                )
                            } else {
                                menus.forEachIndexed { index, menu ->
                                    MenuEditorCard(
                                        index = index,
                                        total = menus.size,
                                        menu = menu,
                                        onChange = { updated ->
                                            menus = menus.toMutableList().also { it[index] = updated }
                                        },
                                        onUp = {
                                            if (index > 0) {
                                                menus = menus.toMutableList().also {
                                                    val tmp = it[index - 1]
                                                    it[index - 1] = it[index]
                                                    it[index] = tmp
                                                }
                                            }
                                        },
                                        onDown = {
                                            if (index < menus.size - 1) {
                                                menus = menus.toMutableList().also {
                                                    val tmp = it[index + 1]
                                                    it[index + 1] = it[index]
                                                    it[index] = tmp
                                                }
                                            }
                                        },
                                        onDelete = {
                                            menus = menus.filterIndexed { i, _ -> i != index }
                                        }
                                    )
                                }
                            }
                            if (canEdit) {
                                Button(
                                    onClick = {
                                        errorText = null
                                        if (name.isBlank()) {
                                            errorText = "请输入订阅号名称"
                                            return@Button
                                        }
                                        if (!validMenus(menus)) {
                                            errorText = "请完善主菜单/子菜单名称与链接"
                                            return@Button
                                        }
                                        savingMeta = true
                                        vm.saveSubscription(
                                            item, name, avatar, avatarText, description, enabled,
                                            menus.map { it.toModel() }
                                        ) { err ->
                                            savingMeta = false
                                            if (err == null) errorText = null else errorText = err
                                        }
                                    },
                                    enabled = !savingMeta,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                ) { Text(if (savingMeta) "保存中…" else "保存底部菜单", fontSize = 12.sp) }
                            }
                            Spacer(Modifier.height(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (pushOpen) {
        PushSubscriptionDialog(
            vm = vm,
            item = detail ?: item,
            onDismiss = { pushOpen = false }
        )
    }

    if (systemOpen) {
        SystemMessagesDialog(vm = vm, accountId = item.id, onDismiss = { systemOpen = false })
    }
}

@Composable
private fun ModuleEditorCard(
    index: Int,
    total: Int,
    draft: ModuleDraft,
    onChange: (ModuleDraft) -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color.White
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "#${index + 1} ${subscriptionModuleLabel(draft.type)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                SmallAction("上移", muted, Color(0xFFF1F5F9), index > 0, onUp)
                Spacer(Modifier.width(4.dp))
                SmallAction("下移", muted, Color(0xFFF1F5F9), index < total - 1, onDown)
                Spacer(Modifier.width(4.dp))
                SmallAction("删除", danger, Color(0xFFFEF2F2), true, onDelete)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                moduleTypes.forEach { (type, label) ->
                    FilterChip(label, draft.type == type) { onChange(draft.copy(type = type)) }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("显示此模块", fontSize = 11.5.sp, color = muted, modifier = Modifier.weight(1f))
                Switch(checked = draft.enabled, onCheckedChange = { onChange(draft.copy(enabled = it)) })
            }
            OutlinedTextField(
                value = draft.title,
                onValueChange = { onChange(draft.copy(title = it.take(128))) },
                singleLine = true,
                label = { Text("标题", fontSize = 11.sp) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
            if (draft.type != "links") {
                OutlinedTextField(
                    value = draft.content,
                    onValueChange = { onChange(draft.copy(content = it.take(4000))) },
                    minLines = if (draft.type == "notice" || draft.type == "rich_text") 2 else 1,
                    maxLines = 5,
                    label = { Text(if (draft.type == "button") "按钮文字" else "内容", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
            }
            if (draft.type == "banner" || draft.type == "rich_text") {
                OutlinedTextField(
                    value = draft.image,
                    onValueChange = { onChange(draft.copy(image = it)) },
                    singleLine = true,
                    label = { Text("图片地址", fontSize = 11.sp) },
                    placeholder = { Text("https://…", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
            }
            if (draft.type == "banner" || draft.type == "button") {
                OutlinedTextField(
                    value = draft.link,
                    onValueChange = { onChange(draft.copy(link = it)) },
                    singleLine = true,
                    label = { Text("跳转链接", fontSize = 11.sp) },
                    placeholder = { Text("https://…", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
            }
            if (draft.type == "links") {
                OutlinedTextField(
                    value = draft.itemsText,
                    onValueChange = { onChange(draft.copy(itemsText = it)) },
                    minLines = 3,
                    maxLines = 8,
                    label = { Text("链接列表", fontSize = 11.sp) },
                    placeholder = { Text("每行一个：标题|链接|说明", fontSize = 11.sp) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun MenuEditorCard(
    index: Int,
    total: Int,
    menu: MenuDraft,
    onChange: (MenuDraft) -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color.White
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "#${index + 1} 主菜单",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                SmallAction("上移", muted, Color(0xFFF1F5F9), index > 0, onUp)
                Spacer(Modifier.width(4.dp))
                SmallAction("下移", muted, Color(0xFFF1F5F9), index < total - 1, onDown)
                Spacer(Modifier.width(4.dp))
                SmallAction("删除", danger, Color(0xFFFEF2F2), true, onDelete)
            }
            OutlinedTextField(
                value = menu.title,
                onValueChange = { onChange(menu.copy(title = it.take(32))) },
                singleLine = true,
                label = { Text("主菜单名称", fontSize = 11.sp) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
            if (menu.children.isEmpty()) {
                Text(
                    "无子菜单时，点击主菜单直接执行动作",
                    fontSize = 10.5.sp,
                    color = faint,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip("打开链接", menu.type == "link") { onChange(menu.copy(type = "link")) }
                    FilterChip("展示文本", menu.type == "text") { onChange(menu.copy(type = "text")) }
                }
                MenuValueField(
                    type = menu.type,
                    value = menu.value,
                    onValue = { onChange(menu.copy(value = it)) }
                )
                OutlinedButton(
                    onClick = {
                        if (menu.children.size < 5) {
                            onChange(menu.copy(children = menu.children + MenuChildDraft()))
                        }
                    },
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp).padding(top = 6.dp)
                ) { Text("添加子菜单", fontSize = 10.5.sp) }
            } else {
                Text(
                    "包含子菜单时，点击主菜单展开下方菜单",
                    fontSize = 10.5.sp,
                    color = faint,
                    modifier = Modifier.padding(top = 8.dp)
                )
                menu.children.forEachIndexed { childIndex, child ->
                    MenuChildEditor(
                        index = childIndex,
                        total = menu.children.size,
                        child = child,
                        onChange = { updated ->
                            onChange(
                                menu.copy(
                                    children = menu.children.toMutableList().also {
                                        it[childIndex] = updated
                                    }
                                )
                            )
                        },
                        onUp = {
                            if (childIndex > 0) {
                                onChange(
                                    menu.copy(
                                        children = menu.children.toMutableList().also {
                                            val tmp = it[childIndex - 1]
                                            it[childIndex - 1] = it[childIndex]
                                            it[childIndex] = tmp
                                        }
                                    )
                                )
                            }
                        },
                        onDown = {
                            if (childIndex < menu.children.size - 1) {
                                onChange(
                                    menu.copy(
                                        children = menu.children.toMutableList().also {
                                            val tmp = it[childIndex + 1]
                                            it[childIndex + 1] = it[childIndex]
                                            it[childIndex] = tmp
                                        }
                                    )
                                )
                            }
                        },
                        onDelete = {
                            onChange(
                                menu.copy(
                                    children = menu.children.filterIndexed { i, _ -> i != childIndex }
                                )
                            )
                        }
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (menu.children.size < 5) {
                            onChange(menu.copy(children = menu.children + MenuChildDraft()))
                        }
                    },
                    enabled = menu.children.size < 5,
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp).padding(top = 6.dp)
                ) { Text("添加子菜单（${menu.children.size}/5）", fontSize = 10.5.sp) }
            }
        }
    }
}

@Composable
private fun MenuChildEditor(
    index: Int,
    total: Int,
    child: MenuChildDraft,
    onChange: (MenuChildDraft) -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("子菜单 ${index + 1}", fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                SmallAction("上移", muted, Color(0xFFFFFFFF), index > 0, onUp)
                Spacer(Modifier.width(4.dp))
                SmallAction("下移", muted, Color(0xFFFFFFFF), index < total - 1, onDown)
                Spacer(Modifier.width(4.dp))
                SmallAction("删除", danger, Color(0xFFFFFFFF), true, onDelete)
            }
            OutlinedTextField(
                value = child.title,
                onValueChange = { onChange(child.copy(title = it.take(32))) },
                singleLine = true,
                label = { Text("子菜单名称", fontSize = 11.sp) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip("打开链接", child.type == "link") { onChange(child.copy(type = "link")) }
                FilterChip("展示文本", child.type == "text") { onChange(child.copy(type = "text")) }
            }
            MenuValueField(
                type = child.type,
                value = child.value,
                onValue = { onChange(child.copy(value = it)) }
            )
        }
    }
}

@Composable
private fun MenuValueField(type: String, value: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValue(it.take(2048)) },
        singleLine = type == "link",
        minLines = if (type == "text") 2 else 1,
        maxLines = if (type == "text") 4 else 1,
        label = { Text(if (type == "link") "跳转链接" else "展示文本", fontSize = 11.sp) },
        placeholder = { Text(if (type == "link") "https://…" else "点击菜单后展示的内容", fontSize = 11.sp) },
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    )
}

private fun validMenus(menus: List<MenuDraft>): Boolean {
    if (menus.size > 3) return false
    return menus.all { menu ->
        if (menu.title.trim().isEmpty()) return@all false
        if (menu.children.size > 5) return@all false
        if (menu.children.isEmpty()) {
            menu.type == "text" || menu.value.trim().isNotEmpty()
        } else {
            menu.children.all { child ->
                child.title.trim().isNotEmpty() &&
                    (child.type == "text" || child.value.trim().isNotEmpty())
            }
        }
    }
}

private fun SubscriptionMenu.toDraft(): MenuDraft = MenuDraft(
    title = title,
    type = if (type == "text") "text" else "link",
    value = value,
    children = children.orEmpty().map {
        MenuChildDraft(
            title = it.title,
            type = if (it.type == "text") "text" else "link",
            value = it.value
        )
    }
)

private fun MenuDraft.toModel(): SubscriptionMenu {
    val kids = children.map { SubscriptionMenu(it.title.trim(), it.type, it.value.trim()) }
    return if (kids.isNotEmpty()) {
        SubscriptionMenu(title = title.trim(), children = kids)
    } else {
        SubscriptionMenu(title = title.trim(), type = type, value = value.trim(), children = emptyList())
    }
}

@Composable
private fun PushSubscriptionDialog(vm: MainViewModel, item: SubscriptionAccount, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("推送消息 · ${item.name}", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text("将向全部正常用户发送一条订阅号消息。", fontSize = 11.sp, color = muted)
                DialogLabel("标题（可选）")
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("内容")
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(4000) },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, fontSize = 11.sp, color = danger, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting,
                onClick = {
                    if (content.isBlank()) {
                        errorText = "请输入推送内容"
                        return@TextButton
                    }
                    submitting = true
                    vm.pushSubscription(item, title, content) { err ->
                        submitting = false
                        if (err == null) onDismiss() else errorText = err
                    }
                }
            ) { Text(if (submitting) "推送中…" else "推送") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun SubscriptionModule.toDraft(): ModuleDraft = ModuleDraft(
    type = type,
    title = title,
    content = content,
    image = image,
    link = link,
    itemsText = items.orEmpty().joinToString("\n") { listOf(it.title, it.url, it.desc).joinToString("|") },
    enabled = isEnabled
)

private fun parseLinks(text: String): List<SubscriptionLink> =
    text.lines().mapNotNull { line ->
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return@mapNotNull null
        val parts = trimmed.split("|")
        val title = parts.getOrNull(0)?.trim().orEmpty()
        val url = parts.getOrNull(1)?.trim().orEmpty()
        val desc = parts.getOrNull(2)?.trim().orEmpty()
        if (title.isEmpty() && url.isEmpty()) null else SubscriptionLink(title, url, desc)
    }
