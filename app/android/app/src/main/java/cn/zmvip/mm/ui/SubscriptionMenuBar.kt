package cn.zmvip.mm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zmvip.mm.data.SubscriptionAccount
import cn.zmvip.mm.data.SubscriptionMenu

@Composable
fun SubscriptionMenuBar(
    account: SubscriptionAccount?,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val menus = account?.menus.orEmpty().filter { it.title.isNotBlank() }
    if (menus.isEmpty()) return
    var openIndex by remember { mutableStateOf(-1) }
    var textDialog by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(menus.size) {
        if (openIndex >= menus.size) openIndex = -1
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            menus.getOrNull(openIndex)?.let { active ->
                val children = active.children.orEmpty().filter { it.title.isNotBlank() }
                if (children.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        children.chunked(3).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                row.forEach { child ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clickable {
                                                openIndex = -1
                                                executeMenu(child, onOpenUrl) { textDialog = it }
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                child.title,
                                                fontSize = 12.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(horizontal = 6.dp)
                                            )
                                        }
                                    }
                                }
                                repeat(3 - row.size) {
                                    Box(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                menus.forEachIndexed { index, menu ->
                    val selected = index == openIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .height(50.dp)
                            .clickable {
                                val children = menu.children.orEmpty().filter { it.title.isNotBlank() }
                                if (children.isNotEmpty()) {
                                    openIndex = if (selected) -1 else index
                                } else {
                                    openIndex = -1
                                    executeMenu(menu, onOpenUrl) { textDialog = it }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                menu.title,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 3.dp)
                                        .size(width = 18.dp, height = 2.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(1.dp)
                                        )
                                )
                            }
                        }
                    }
                    if (index < menus.size - 1) {
                        VerticalDivider(
                            modifier = Modifier.height(20.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }
    }

    textDialog?.let { content ->
        AlertDialog(
            onDismissRequest = { textDialog = null },
            title = { Text("订阅号菜单", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    content,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    color = Color(0xFF334155)
                )
            },
            confirmButton = {
                TextButton(onClick = { textDialog = null }) { Text("知道了") }
            }
        )
    }
}

private fun executeMenu(
    item: SubscriptionMenu,
    onOpenUrl: (String) -> Unit,
    onShowText: (String) -> Unit
) {
    val value = item.value.trim()
    when (item.type) {
        "link" -> if (value.isNotEmpty()) onOpenUrl(value)
        "text" -> onShowText(value.ifBlank { item.title })
    }
}
