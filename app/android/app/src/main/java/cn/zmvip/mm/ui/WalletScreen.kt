package cn.zmvip.mm.ui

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zmvip.mm.MainViewModel
import cn.zmvip.mm.data.ContactUser
import cn.zmvip.mm.data.WalletTransaction
import kotlinx.coroutines.delay

private val walletGradient = Brush.linearGradient(
    listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFFC026D3))
)

@Composable
fun WalletScreen(vm: MainViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var showTransfer by remember { mutableStateOf(false) }
    var showTrade by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("all") }

    LaunchedEffect(Unit) { vm.refreshWallet(showLoading = true) }

    val filtered = vm.walletTransactions.filter {
        when (filter) {
            "in" -> it.amount >= 0
            "out" -> it.amount < 0
            else -> true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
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
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                "M豆钱包",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            CompactIconButton(
                onClick = { vm.refreshWallet(showLoading = true) },
                size = 26.dp
            ) {
                if (vm.walletLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                } else {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                BalanceCard(
                    balance = vm.wallet?.balance ?: 0,
                    tradeSet = vm.wallet?.tradePasswordSet == true,
                    onTransfer = { showTransfer = true },
                    onTradePassword = { showTrade = true },
                    onInfo = { showInfo = true }
                )
            }

            vm.walletError?.let { message ->
                item { ErrorBanner(message) { vm.clearWalletError() } }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("账单明细", fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlowChip("全部", filter == "all") { filter = "all" }
                        FlowChip("收入", filter == "in") { filter = "in" }
                        FlowChip("支出", filter == "out") { filter = "out" }
                    }
                }
            }

            if (vm.walletLoading && vm.walletTransactions.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 50.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("暂无账单记录", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    TransactionRow(item)
                }
            }

            if (vm.walletTransactions.size < vm.walletTotal) {
                item {
                    TextButton(
                        onClick = { vm.loadMoreWalletTransactions() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !vm.walletMoreLoading
                    ) {
                        Text(if (vm.walletMoreLoading) "加载中…" else "加载更多", fontSize = 12.sp)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showTransfer) {
        TransferDialog(vm, onDismiss = { showTransfer = false })
    }
    if (showTrade) {
        TradePasswordDialog(vm, onDismiss = { showTrade = false })
    }
    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("如何获取 M豆") },
            text = {
                Column {
                    Text("M豆是 MM 内的虚拟积分，可用于用户之间的转账与互动。", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("· 新用户注册即赠送 1000 M豆", fontSize = 13.sp)
                    Text("· 可邀请好友或联系管理员充值", fontSize = 13.sp)
                    Text("· 转账实时到账，可在账单中查看明细", fontSize = 13.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("知道了") } }
        )
    }
}

@Composable
private fun BalanceCard(
    balance: Long,
    tradeSet: Boolean,
    onTransfer: () -> Unit,
    onTradePassword: () -> Unit,
    onInfo: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(walletGradient)
            .padding(22.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("我的 M豆", color = Color.White.copy(alpha = 0.86f), fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
                Surface(color = Color.White.copy(alpha = 0.22f), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        if (tradeSet) "交易密码已设置" else "未设置交易密码",
                        color = Color.White,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    formatWalletAmount(balance),
                    color = Color.White,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "M豆",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 7.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WalletAction("转账", Color(0xFF4F46E5), filled = true, onClick = onTransfer) {
                    Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                WalletAction(
                    if (tradeSet) "修改交易密码" else "设置交易密码",
                    Color.White,
                    filled = false,
                    onClick = onTradePassword
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                WalletAction("说明", Color.White, filled = false, onClick = onInfo) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun WalletAction(
    label: String,
    color: Color,
    filled: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Surface(
        color = if (filled) Color.White else Color.White.copy(alpha = 0.16f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides color
                ) { icon() }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                color = if (filled) color else Color.White,
                fontSize = 12.5.sp,
                fontWeight = if (filled) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun FlowChip(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (active) Color(0xFFEEF2FF) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(999.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (active) Color(0xFFC7D2FE) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            label,
            color = if (active) Color(0xFF4F46E5) else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun TransactionRow(item: WalletTransaction) {
    val incoming = item.amount >= 0
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (incoming) Color(0xFFECFDF5) else Color(0xFFFEF2F2)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (incoming) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = if (incoming) Color(0xFF059669) else Color(0xFFDC2626),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    transactionTitle(item),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.remark.ifBlank { transactionTypeLabel(item.type) },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${formatMessageTime(item.createdAt)} · 余额 ${formatWalletAmount(item.balanceAfter)}",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
            Text(
                (if (incoming) "+" else "-") + formatWalletAmount(kotlin.math.abs(item.amount)),
                color = if (incoming) Color(0xFF059669) else Color(0xFFDC2626),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun TransferDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<ContactUser?>(null) }
    var amount by remember { mutableStateOf("100") }
    var remark by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        delay(280)
        if (query.isBlank()) vm.clearSearch() else vm.searchUsers(query)
    }

    val canSubmit = selected != null && (amount.toLongOrNull() ?: 0) > 0 &&
        password.length == 6 && vm.wallet?.tradePasswordSet == true

    AlertDialog(
        onDismissRequest = { if (!vm.walletBusy) onDismiss() },
        title = { Text("M豆转账", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (selected == null) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("搜索用户名 / 昵称 / UID") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (query.isNotBlank()) {
                        if (vm.searchBusy) {
                            Spacer(Modifier.height(8.dp))
                            androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        val results = vm.searchResults.filter { it.uid != vm.user?.uid }
                        if (results.isEmpty() && !vm.searchBusy) {
                            Text(
                                "未找到用户",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                        results.forEach { user ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selected = user; vm.clearSearch() }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    name = user.displayName,
                                    avatar = user.avatar,
                                    uid = user.uid,
                                    size = 38.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.displayName, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        "UID ${user.uid} · @${user.username}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text("选择", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        UserAvatar(
                            name = selected!!.displayName,
                            avatar = selected!!.avatar,
                            uid = selected!!.uid,
                            size = 42.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(selected!!.displayName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "UID ${selected!!.uid} · @${selected!!.username}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { selected = null }) { Text("更换", fontSize = 12.sp) }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { input -> amount = input.filter { it.isDigit() }.take(7) },
                        label = { Text("转账数量（M豆）") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = remark,
                        onValueChange = { remark = it.take(60) },
                        label = { Text("备注（选填）") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("交易密码（6 位数字）") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (vm.wallet?.tradePasswordSet != true) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "还没有设置交易密码，请先在钱包页设置。",
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 11.5.sp
                        )
                    }
                    errorText?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, fontSize = 11.5.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSubmit && !vm.walletBusy,
                onClick = {
                    val target = selected ?: return@Button
                    val value = amount.toLongOrNull() ?: return@Button
                    errorText = null
                    vm.transfer(target.uid, value, password, remark) { err ->
                        if (err == null) {
                            Toast.makeText(
                                context,
                                "已向 ${target.displayName} 转账 ${formatWalletAmount(value)} M豆",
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
                if (vm.walletBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("确认转账")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !vm.walletBusy) { Text("取消") }
        }
    )
}

@Composable
private fun TradePasswordDialog(
    vm: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hasPassword = vm.wallet?.tradePasswordSet == true
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!vm.walletBusy) onDismiss() },
        title = { Text(if (hasPassword) "修改交易密码" else "设置交易密码", fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Text(
                    "交易密码为 6 位数字，用于转账等资金操作，请勿与登录密码相同。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                if (hasPassword) {
                    OutlinedTextField(
                        value = oldPassword,
                        onValueChange = { oldPassword = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("原交易密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("新交易密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text("确认新交易密码") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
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
                enabled = !vm.walletBusy,
                onClick = {
                    when {
                        newPassword.length != 6 -> errorText = "交易密码需为 6 位数字"
                        newPassword != confirm -> errorText = "两次输入的交易密码不一致"
                        hasPassword && oldPassword.length != 6 -> errorText = "请输入原交易密码"
                        else -> {
                            errorText = null
                            vm.saveTradePassword(newPassword, if (hasPassword) oldPassword else "") { err ->
                                if (err == null) {
                                    Toast.makeText(
                                        context,
                                        if (hasPassword) "交易密码已修改" else "交易密码已设置",
                                        Toast.LENGTH_SHORT
                                    ).show()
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
                if (vm.walletBusy) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
                Text("确定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !vm.walletBusy) { Text("取消") }
        }
    )
}

private fun formatWalletAmount(value: Long): String =
    value.toString().reversed().chunked(3).joinToString(",").reversed()

private fun transactionTypeLabel(type: String): String = when (type) {
    "welcome" -> "新用户赠送"
    "admin_adjust" -> "管理员调整"
    else -> "M豆转账"
}

private fun transactionTitle(item: WalletTransaction): String {
    if (item.type == "welcome") return "新用户赠送"
    if (item.type == "admin_adjust") return "管理员调整"
    val name = item.counterpartyName?.takeIf { it.isNotBlank() }
    return when {
        item.amount >= 0 && name != null -> "$name 转入"
        item.amount >= 0 -> "转入"
        name != null -> "转给 $name"
        else -> "转出"
    }
}