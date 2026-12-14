package cn.zmvip.mm.admin.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.zmvip.mm.admin.MainViewModel
import cn.zmvip.mm.admin.data.Perm
import cn.zmvip.mm.admin.data.SystemEventDef
import cn.zmvip.mm.admin.data.SystemPushEndpoint
import cn.zmvip.mm.admin.data.SystemPushRule
import cn.zmvip.mm.admin.data.SystemPushTask
import cn.zmvip.mm.admin.data.SystemWebhookTarget
import cn.zmvip.mm.admin.data.formatTime
import cn.zmvip.mm.admin.data.hasPermission
import cn.zmvip.mm.admin.data.systemModeLabel
import cn.zmvip.mm.admin.data.systemTargetScopeLabel
import cn.zmvip.mm.admin.data.systemTaskStatusLabel

private val smAccent = Color(0xFF4F46E5)
private val smMuted = Color(0xFF64748B)
private val smFaint = Color(0xFF94A3B8)
private val smDanger = Color(0xFFB91C1C)
private val smGreen = Color(0xFF047857)

private val modeOptions = listOf("immediate" to "即时", "delayed" to "延迟", "scheduled" to "定时")
private val scopeOptions = listOf(
    "all" to "全部用户",
    "uids" to "指定用户",
    "group" to "用户分组",
    "request" to "请求指定"
)
private val groupOptions = listOf("test" to "测试用户", "trial" to "尝鲜用户", "formal" to "正式用户")

@Composable
internal fun SystemMessagesTab(vm: MainViewModel, accountId: Long) {
    var page by remember { mutableStateOf("rules") }
    var ruleOpen by remember { mutableStateOf(false) }
    var ruleTarget by remember { mutableStateOf<SystemPushRule?>(null) }
    var endpointOpen by remember { mutableStateOf(false) }
    var endpointTarget by remember { mutableStateOf<SystemPushEndpoint?>(null) }
    var webhookOpen by remember { mutableStateOf(false) }
    var webhookTarget by remember { mutableStateOf<SystemWebhookTarget?>(null) }
    var testOpen by remember { mutableStateOf(false) }
    var deleteRule by remember { mutableStateOf<SystemPushRule?>(null) }
    var deleteEndpoint by remember { mutableStateOf<SystemPushEndpoint?>(null) }
    var deleteWebhook by remember { mutableStateOf<SystemWebhookTarget?>(null) }

    val config = vm.systemMessages
    val canEdit = vm.user?.hasPermission(Perm.SYSTEM_MESSAGES_EDIT) == true
    val canPush = vm.user?.hasPermission(Perm.SYSTEM_MESSAGES_PUSH) == true

    LaunchedEffect(accountId) {
        vm.loadSystemMessages(accountId)
    }
    LaunchedEffect(accountId, page) {
        if (page == "tasks" && !vm.systemTasksLoading) {
            vm.loadSystemTasks(accountId, true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("系统消息", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "888 等项目推送 · 规则、接口、转发与记录",
                    fontSize = 10.5.sp,
                    color = smFaint,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            TextButton(onClick = { vm.loadSystemMessages(accountId) }, enabled = !vm.systemMessagesLoading) {
                Text("刷新", fontSize = 12.sp)
            }
            if (canPush) {
                Button(
                    onClick = { testOpen = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(32.dp)
                ) { Text("测试", fontSize = 11.sp) }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip("规则 ${config?.rules?.size ?: 0}", page == "rules") { page = "rules" }
            FilterChip("接口 ${config?.endpoints?.size ?: 0}", page == "endpoints") { page = "endpoints" }
            FilterChip("转发 ${config?.webhooks?.size ?: 0}", page == "webhooks") { page = "webhooks" }
            FilterChip("记录", page == "tasks") { page = "tasks" }
        }

        if (config != null) {
            Surface(
                color = Color(0xFFEEF2FF),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text("开放接口", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = smAccent)
                    Text(
                        "POST ${config.openPath} 或 /{接口标识}",
                        fontSize = 11.sp,
                        color = smMuted,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        "使用 MM API 密钥调用，需网站授权「系统消息推送」",
                        fontSize = 10.sp,
                        color = smFaint,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        when {
            vm.systemMessagesLoading && config == null -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
            config == null -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("加载系统消息配置失败", fontSize = 12.sp, color = smDanger)
                }
            }
            page == "rules" -> RulesList(
                vm = vm,
                accountId = accountId,
                rules = config.rules,
                endpoints = config.endpoints,
                canEdit = canEdit,
                onAdd = { ruleTarget = null; ruleOpen = true },
                onEdit = { ruleTarget = it; ruleOpen = true },
                onDelete = { deleteRule = it }
            )
            page == "endpoints" -> EndpointsList(
                vm = vm,
                accountId = accountId,
                endpoints = config.endpoints,
                canEdit = canEdit,
                onAdd = { endpointTarget = null; endpointOpen = true },
                onEdit = { endpointTarget = it; endpointOpen = true },
                onDelete = { deleteEndpoint = it }
            )
            page == "webhooks" -> WebhooksList(
                vm = vm,
                accountId = accountId,
                webhooks = config.webhooks,
                canEdit = canEdit,
                onAdd = { webhookTarget = null; webhookOpen = true },
                onEdit = { webhookTarget = it; webhookOpen = true },
                onDelete = { deleteWebhook = it }
            )
            else -> TasksList(vm = vm, accountId = accountId)
        }
    }

    if (ruleOpen) {
        RuleDialog(
            vm = vm,
            accountId = accountId,
            initial = ruleTarget,
            endpoints = config?.endpoints.orEmpty(),
            events = config?.events.orEmpty(),
            onDismiss = { ruleOpen = false }
        )
    }
    if (endpointOpen) {
        EndpointDialog(
            vm = vm,
            accountId = accountId,
            initial = endpointTarget,
            events = config?.events.orEmpty(),
            onDismiss = { endpointOpen = false }
        )
    }
    if (webhookOpen) {
        WebhookDialog(
            vm = vm,
            accountId = accountId,
            initial = webhookTarget,
            events = config?.events.orEmpty(),
            onDismiss = { webhookOpen = false }
        )
    }
    if (testOpen) {
        TestPushDialog(vm = vm, accountId = accountId, onDismiss = { testOpen = false })
    }
    deleteRule?.let { item ->
        ConfirmDialog(
            title = "删除推送规则",
            message = "确定删除「${item.name}」？已生成的任务不会回滚。",
            confirmLabel = "删除",
            onConfirm = { vm.deleteSystemRule(accountId, item.id); deleteRule = null },
            onDismiss = { deleteRule = null }
        )
    }
    deleteEndpoint?.let { item ->
        ConfirmDialog(
            title = "删除推送接口",
            message = "确定删除「${item.name}」？删除后旧接口标识将不可用。",
            confirmLabel = "删除",
            onConfirm = { vm.deleteSystemEndpoint(accountId, item.id); deleteEndpoint = null },
            onDismiss = { deleteEndpoint = null }
        )
    }
    deleteWebhook?.let { item ->
        ConfirmDialog(
            title = "删除转发配置",
            message = "确定删除「${item.name}」？",
            confirmLabel = "删除",
            onConfirm = { vm.deleteSystemWebhook(accountId, item.id); deleteWebhook = null },
            onDismiss = { deleteWebhook = null }
        )
    }
}

@Composable
internal fun SystemMessagesDialog(vm: MainViewModel, accountId: Long, onDismiss: () -> Unit) {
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("系统订阅号 · 系统消息", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("推送接口、规则、转发与发送记录", fontSize = 10.5.sp, color = smMuted)
                    }
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
                SystemMessagesTab(vm, accountId)
            }
        }
    }
}

@Composable
private fun RulesList(
    vm: MainViewModel,
    accountId: Long,
    rules: List<SystemPushRule>,
    endpoints: List<SystemPushEndpoint>,
    canEdit: Boolean,
    onAdd: () -> Unit,
    onEdit: (SystemPushRule) -> Unit,
    onDelete: (SystemPushRule) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            if (canEdit) {
                Surface(
                    onClick = onAdd,
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEEF2FF),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "+ 新增推送规则",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = smAccent,
                        modifier = Modifier.padding(vertical = 11.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
        if (rules.isEmpty()) {
            item { EmptyHint("还没有推送规则，新增后即可按事件自动推送") }
        }
        items(rules, key = { it.id }) { rule ->
            RuleCard(
                rule = rule,
                endpointName = endpoints.firstOrNull { it.id == rule.endpointId }?.name ?: "接口 ${rule.endpointId}",
                canEdit = canEdit,
                onToggle = { vm.toggleSystemRule(accountId, rule) },
                onEdit = { onEdit(rule) },
                onDelete = { onDelete(rule) }
            )
        }
    }
}

@Composable
private fun RuleCard(
    rule: SystemPushRule,
    endpointName: String,
    canEdit: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    rule.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = rule.isEnabled, onCheckedChange = { onToggle() }, enabled = canEdit)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Tag(rule.eventKey, smAccent, Color(0xFFEEF2FF))
                Tag(systemModeLabel(rule.mode), Color(0xFF92400E), Color(0xFFFEF3C7))
                Tag(systemTargetScopeLabel(rule.targetScope), Color(0xFF075985), Color(0xFFE0F2FE))
                Tag(endpointName, Color(0xFF374151), Color(0xFFF1F5F9))
            }
            Text(
                text = "${rule.titleTemplate.ifBlank { "(默认标题)" }} · ${rule.contentTemplate.ifBlank { "未设置内容模板" }}",
                fontSize = 11.sp,
                color = smMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
            if (rule.mode == "delayed") {
                Text("延迟 ${rule.delaySeconds} 秒", fontSize = 10.sp, color = smFaint, modifier = Modifier.padding(top = 4.dp))
            } else if (rule.mode == "scheduled") {
                Text("Cron ${rule.scheduleCron}", fontSize = 10.sp, color = smFaint, modifier = Modifier.padding(top = 4.dp))
            }
            if (rule.targetScope == "uids") {
                Text(
                    "UID: ${rule.uidList.joinToString(",")}",
                    fontSize = 10.sp,
                    color = smFaint,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (canEdit) {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SmallAction("编辑", smAccent, Color(0xFFEEF2FF), true, onEdit)
                    SmallAction("删除", smDanger, Color(0xFFFEF2F2), true, onDelete)
                }
            }
        }
    }
}

@Composable
private fun EndpointsList(
    vm: MainViewModel,
    accountId: Long,
    endpoints: List<SystemPushEndpoint>,
    canEdit: Boolean,
    onAdd: () -> Unit,
    onEdit: (SystemPushEndpoint) -> Unit,
    onDelete: (SystemPushEndpoint) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            if (canEdit) {
                Surface(
                    onClick = onAdd,
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEEF2FF),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "+ 新增推送接口",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = smAccent,
                        modifier = Modifier.padding(vertical = 11.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
        if (endpoints.isEmpty()) {
            item { EmptyHint("还没有推送接口") }
        }
        items(endpoints, key = { it.id }) { item ->
            Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "/api/open/system-push/${item.slug}",
                                fontSize = 10.5.sp,
                                color = smMuted,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Switch(checked = item.isEnabled, onCheckedChange = { vm.toggleSystemEndpoint(accountId, item) }, enabled = canEdit)
                    }
                    if (item.description.isNotBlank()) {
                        Text(
                            item.description,
                            fontSize = 11.sp,
                            color = smMuted,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    Text(
                        if (item.eventList.isEmpty()) "允许全部事件" else "允许 ${item.eventList.size} 类事件",
                        fontSize = 10.sp,
                        color = smFaint,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    if (canEdit) {
                        Row(
                            modifier = Modifier.padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SmallAction("编辑", smAccent, Color(0xFFEEF2FF), true) { onEdit(item) }
                            SmallAction("删除", smDanger, Color(0xFFFEF2F2), true) { onDelete(item) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebhooksList(
    vm: MainViewModel,
    accountId: Long,
    webhooks: List<SystemWebhookTarget>,
    canEdit: Boolean,
    onAdd: () -> Unit,
    onEdit: (SystemWebhookTarget) -> Unit,
    onDelete: (SystemWebhookTarget) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            if (canEdit) {
                Surface(
                    onClick = onAdd,
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEEF2FF),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "+ 新增转发 Webhook",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = smAccent,
                        modifier = Modifier.padding(vertical = 11.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
        if (webhooks.isEmpty()) {
            item { EmptyHint("还没有转发 Webhook") }
        }
        items(webhooks, key = { it.id }) { item ->
            Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = item.isEnabled, onCheckedChange = { vm.toggleSystemWebhook(accountId, item) }, enabled = canEdit)
                    }
                    Text(
                        item.url,
                        fontSize = 10.5.sp,
                        color = smMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Tag(
                            if (item.eventList.isEmpty()) "全部事件" else "${item.eventList.size} 类事件",
                            Color(0xFF374151),
                            Color(0xFFF1F5F9)
                        )
                        if (item.lastStatus.isNotBlank()) {
                            Tag(
                                item.lastStatus,
                                if (item.lastStatus == "ok") smGreen else smDanger,
                                if (item.lastStatus == "ok") Color(0xFFECFDF5) else Color(0xFFFEF2F2)
                            )
                        }
                    }
                    if (item.lastSentAt != null) {
                        Text(
                            "上次转发 ${formatTime(item.lastSentAt)}",
                            fontSize = 10.sp,
                            color = smFaint,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    if (item.lastError.isNotBlank()) {
                        Text(
                            item.lastError,
                            fontSize = 10.sp,
                            color = smDanger,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    if (canEdit) {
                        Row(
                            modifier = Modifier.padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SmallAction("编辑", smAccent, Color(0xFFEEF2FF), true) { onEdit(item) }
                            SmallAction("删除", smDanger, Color(0xFFFEF2F2), true) { onDelete(item) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksList(vm: MainViewModel, accountId: Long) {
    val filters = listOf(
        "" to "全部",
        "failed" to "失败",
        "pending" to "待发送",
        "sent" to "已发送"
    )
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.forEach { (value, label) ->
                FilterChip(label, vm.systemTaskStatus == value) { vm.selectSystemTaskStatus(accountId, value) }
            }
        }
        if (vm.systemTasks.isEmpty() && !vm.systemTasksLoading) {
            EmptyBlock("暂无发送记录")
            return
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(vm.systemTasks, key = { it.id }) { task ->
                TaskCard(task = task, onRetry = { vm.retrySystemTask(accountId, task.id) })
            }
            if (vm.systemTasks.size < vm.systemTaskTotal) {
                item {
                    TextButton(
                        onClick = { vm.loadSystemTasks(accountId, false) },
                        enabled = !vm.systemTasksLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (vm.systemTasksLoading) "加载中…" else "加载更多", fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
private fun TaskCard(task: SystemPushTask, onRetry: () -> Unit) {
    val color = when (task.status) {
        "sent" -> smGreen
        "failed" -> smDanger
        "pending" -> Color(0xFFB45309)
        else -> smMuted
    }
    val background = when (task.status) {
        "sent" -> Color(0xFFECFDF5)
        "failed" -> Color(0xFFFEF2F2)
        "pending" -> Color(0xFFFFFBEB)
        else -> Color(0xFFF1F5F9)
    }
    Surface(shape = RoundedCornerShape(12.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(systemTaskStatusLabel(task.status), color, background)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    task.eventKey,
                    fontSize = 10.5.sp,
                    color = smMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (task.status == "failed") {
                    SmallAction("重试", smDanger, Color(0xFFFEF2F2), true, onRetry)
                }
            }
            Text(
                task.title.ifBlank { "(无标题)" },
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                task.content,
                fontSize = 11.sp,
                color = smMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
            Row(modifier = Modifier.padding(top = 6.dp)) {
                Text(
                    "送达 ${task.sentCount} 人",
                    fontSize = 10.sp,
                    color = smFaint,
                    modifier = Modifier.weight(1f)
                )
                Text(formatTime(task.createdAt), fontSize = 10.sp, color = smFaint)
            }
            if (task.lastError.isNotBlank()) {
                Text(
                    task.lastError,
                    fontSize = 10.sp,
                    color = smDanger,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyBlock(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 12.sp, color = smFaint)
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        color = smFaint,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
    )
}

@Composable
private fun RuleDialog(
    vm: MainViewModel,
    accountId: Long,
    initial: SystemPushRule?,
    endpoints: List<SystemPushEndpoint>,
    events: List<SystemEventDef>,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var endpointId by remember {
        mutableStateOf(initial?.endpointId ?: endpoints.firstOrNull()?.id ?: 0L)
    }
    var eventKey by remember { mutableStateOf(initial?.eventKey ?: "") }
    var enabled by remember { mutableStateOf(initial?.isEnabled ?: true) }
    var mode by remember { mutableStateOf(initial?.mode ?: "immediate") }
    var delaySeconds by remember { mutableStateOf((initial?.delaySeconds ?: 0).toString()) }
    var cron by remember { mutableStateOf(initial?.scheduleCron ?: "") }
    var titleTemplate by remember { mutableStateOf(initial?.titleTemplate ?: "") }
    var contentTemplate by remember { mutableStateOf(initial?.contentTemplate ?: "") }
    var link by remember { mutableStateOf(initial?.link ?: "") }
    var targetScope by remember { mutableStateOf(initial?.targetScope ?: "all") }
    var uidsText by remember { mutableStateOf(initial?.uidList?.joinToString(",") ?: "") }
    var targetGroup by remember { mutableStateOf(initial?.targetGroup?.ifBlank { "test" } ?: "test") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (initial == null) "新增推送规则" else "编辑推送规则",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onDismiss) { Text("关闭") }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                ) {
                    DialogLabel("规则名称")
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(64); errorText = null },
                        singleLine = true,
                        placeholder = { Text("如：基金分红通知", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    DialogLabel("推送接口")
                    if (endpoints.isEmpty()) {
                        Text("请先创建推送接口", fontSize = 11.sp, color = smDanger)
                    } else {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            endpoints.forEach { endpoint ->
                                FilterChip(endpoint.name, endpointId == endpoint.id) { endpointId = endpoint.id }
                            }
                        }
                    }

                    DialogLabel("触发事件")
                    OutlinedTextField(
                        value = eventKey,
                        onValueChange = { eventKey = it.take(128); errorText = null },
                        singleLine = true,
                        placeholder = { Text("如：fund.dividend 或 *", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        events.forEach { event ->
                            FilterChip(event.label, eventKey == event.key) { eventKey = event.key }
                        }
                    }

                    SwitchRow("启用规则", "关闭后该规则不再触发", enabled, { enabled = it })

                    DialogLabel("推送方式")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modeOptions.forEach { (value, label) ->
                            FilterChip(label, mode == value) { mode = value }
                        }
                    }
                    if (mode == "delayed") {
                        DialogLabel("延迟秒数（0-2592000）")
                        OutlinedTextField(
                            value = delaySeconds,
                            onValueChange = { delaySeconds = it.filter { ch -> ch.isDigit() }.take(7) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (mode == "scheduled") {
                        DialogLabel("Cron 表达式（分 时 日 月 周）")
                        OutlinedTextField(
                            value = cron,
                            onValueChange = { cron = it.take(64); errorText = null },
                            singleLine = true,
                            placeholder = { Text("如：0 9 * * *", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    DialogLabel("接收范围")
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        scopeOptions.forEach { (value, label) ->
                            FilterChip(label, targetScope == value) { targetScope = value }
                        }
                    }
                    if (targetScope == "uids") {
                        DialogLabel("接收人 UID（逗号分隔）")
                        OutlinedTextField(
                            value = uidsText,
                            onValueChange = { uidsText = it; errorText = null },
                            singleLine = true,
                            placeholder = { Text("如：1000,1001", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (targetScope == "group") {
                        DialogLabel("用户分组")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            groupOptions.forEach { (value, label) ->
                                FilterChip(label, targetGroup == value) { targetGroup = value }
                            }
                        }
                    }

                    DialogLabel("标题模板（可选）")
                    OutlinedTextField(
                        value = titleTemplate,
                        onValueChange = { titleTemplate = it.take(200) },
                        minLines = 1,
                        maxLines = 2,
                        placeholder = { Text("支持 {title} 等请求变量", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DialogLabel("内容模板（可选）")
                    OutlinedTextField(
                        value = contentTemplate,
                        onValueChange = { contentTemplate = it.take(4000) },
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text("留空则使用请求中的内容", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DialogLabel("跳转链接（可选）")
                    OutlinedTextField(
                        value = link,
                        onValueChange = { link = it.take(1024) },
                        singleLine = true,
                        placeholder = { Text("https://…", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    errorText?.let {
                        Text(it, fontSize = 11.sp, color = smDanger, modifier = Modifier.padding(top = 8.dp))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, enabled = !submitting) { Text("取消") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        enabled = !submitting,
                        onClick = {
                            if (name.isBlank()) {
                                errorText = "请输入规则名称"
                                return@Button
                            }
                            if (eventKey.isBlank()) {
                                errorText = "请输入触发事件"
                                return@Button
                            }
                            val uids = uidsText.split(',', '，', ' ')
                                .mapNotNull { it.trim().toIntOrNull() }
                                .distinct()
                            if (targetScope == "uids" && uids.isEmpty()) {
                                errorText = "请填写接收人 UID"
                                return@Button
                            }
                            submitting = true
                            vm.saveSystemRule(
                                accountId = accountId,
                                id = initial?.id ?: 0L,
                                name = name,
                                endpointId = endpointId,
                                eventKey = eventKey,
                                enabled = enabled,
                                mode = mode,
                                delaySeconds = delaySeconds.toIntOrNull() ?: 0,
                                scheduleCron = cron,
                                titleTemplate = titleTemplate,
                                contentTemplate = contentTemplate,
                                link = link,
                                targetScope = targetScope,
                                targetUids = uids,
                                targetGroup = targetGroup
                            ) { err ->
                                submitting = false
                                if (err == null) onDismiss() else errorText = err
                            }
                        }
                    ) { Text(if (submitting) "保存中…" else "保存") }
                }
            }
        }
    }
}

@Composable
private fun EndpointDialog(
    vm: MainViewModel,
    accountId: Long,
    initial: SystemPushEndpoint?,
    events: List<SystemEventDef>,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var slug by remember { mutableStateOf(initial?.slug ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var selectedEvents by remember { mutableStateOf(initial?.eventList?.toSet() ?: emptySet()) }
    var enabled by remember { mutableStateOf(initial?.isEnabled ?: true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增推送接口" else "编辑推送接口", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                DialogLabel("名称")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(64); errorText = null },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("接口标识（slug）")
                OutlinedTextField(
                    value = slug,
                    onValueChange = {
                        slug = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '-' }.take(64)
                        errorText = null
                    },
                    singleLine = true,
                    placeholder = { Text("如：888", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("说明（可选）")
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(512) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("允许的消息类型（留空为全部）")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    events.forEach { event ->
                        FilterChip(event.label, selectedEvents.contains(event.key)) {
                            selectedEvents = if (selectedEvents.contains(event.key)) {
                                selectedEvents - event.key
                            } else {
                                selectedEvents + event.key
                            }
                        }
                    }
                }
                SwitchRow("启用接口", "停用后该 slug 无法推送", enabled, { enabled = it })
                errorText?.let {
                    Text(it, fontSize = 11.sp, color = smDanger, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting,
                onClick = {
                    if (name.isBlank()) {
                        errorText = "请输入接口名称"
                        return@TextButton
                    }
                    if (slug.isBlank()) {
                        errorText = "请输入接口标识"
                        return@TextButton
                    }
                    submitting = true
                    vm.saveSystemEndpoint(
                        accountId,
                        initial?.id ?: 0L,
                        name,
                        slug,
                        description,
                        selectedEvents.toList(),
                        enabled
                    ) { err ->
                        submitting = false
                        if (err == null) onDismiss() else errorText = err
                    }
                }
            ) { Text(if (submitting) "保存中…" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun WebhookDialog(
    vm: MainViewModel,
    accountId: Long,
    initial: SystemWebhookTarget?,
    events: List<SystemEventDef>,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var url by remember { mutableStateOf(initial?.url ?: "") }
    var secret by remember { mutableStateOf(initial?.secret ?: "") }
    var selectedEvents by remember { mutableStateOf(initial?.eventList?.toSet() ?: emptySet()) }
    var enabled by remember { mutableStateOf(initial?.isEnabled ?: true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增转发 Webhook" else "编辑转发 Webhook", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                DialogLabel("名称")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(64); errorText = null },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("转发地址")
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it.take(1024); errorText = null },
                    singleLine = true,
                    placeholder = { Text("https://…", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("签名密钥（可选）")
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it.take(256) },
                    singleLine = true,
                    placeholder = { Text("用于 HMAC-SHA256 签名", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("转发事件（留空为全部）")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    events.forEach { event ->
                        FilterChip(event.label, selectedEvents.contains(event.key)) {
                            selectedEvents = if (selectedEvents.contains(event.key)) {
                                selectedEvents - event.key
                            } else {
                                selectedEvents + event.key
                            }
                        }
                    }
                }
                SwitchRow("启用转发", "停用后不再回调", enabled, { enabled = it })
                errorText?.let {
                    Text(it, fontSize = 11.sp, color = smDanger, modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !submitting,
                onClick = {
                    if (name.isBlank()) {
                        errorText = "请输入名称"
                        return@TextButton
                    }
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        errorText = "地址需以 http:// 或 https:// 开头"
                        return@TextButton
                    }
                    submitting = true
                    vm.saveSystemWebhook(
                        accountId,
                        initial?.id ?: 0L,
                        name,
                        url,
                        secret,
                        selectedEvents.toList(),
                        enabled
                    ) { err ->
                        submitting = false
                        if (err == null) onDismiss() else errorText = err
                    }
                }
            ) { Text(if (submitting) "保存中…" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun TestPushDialog(vm: MainViewModel, accountId: Long, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("系统消息测试") }
    var content by remember { mutableStateOf("这是一条来自 MM 管理端的测试推送") }
    var scope by remember { mutableStateOf("uids") }
    var group by remember { mutableStateOf("test") }
    var uidText by remember { mutableStateOf(vm.user?.uid?.toString() ?: "1000") }
    var link by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("测试系统推送", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                DialogLabel("标题")
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(200) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("内容")
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(4000); errorText = null },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                DialogLabel("接收范围")
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip("指定用户", scope == "uids") { scope = "uids" }
                    FilterChip("用户分组", scope == "group") { scope = "group" }
                    FilterChip("全部用户", scope == "all") { scope = "all" }
                }
                if (scope == "uids") {
                    DialogLabel("接收人 UID（逗号分隔）")
                    OutlinedTextField(
                        value = uidText,
                        onValueChange = { uidText = it; errorText = null },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (scope == "group") {
                    DialogLabel("用户分组")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        groupOptions.forEach { (value, label) ->
                            FilterChip(label, group == value) { group = value }
                        }
                    }
                }
                DialogLabel("跳转链接（可选）")
                OutlinedTextField(
                    value = link,
                    onValueChange = { link = it.take(1024) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                errorText?.let {
                    Text(it, fontSize = 11.sp, color = smDanger, modifier = Modifier.padding(top = 8.dp))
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
                    val uids = uidText.split(',', '，', ' ').mapNotNull { it.trim().toIntOrNull() }.distinct()
                    if (scope == "uids" && uids.isEmpty()) {
                        errorText = "请填写接收人 UID"
                        return@TextButton
                    }
                    submitting = true
                    vm.testSystemPush(accountId, title, content, uids, scope, group, link) { _, err ->
                        submitting = false
                        if (err == null) onDismiss() else errorText = err
                    }
                }
            ) { Text(if (submitting) "发送中…" else "发送") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
