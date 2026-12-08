package cn.zmvip.mm.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cn.zmvip.mm.MainViewModel
import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.Message
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

@Composable
fun ChatScreen(vm: MainViewModel) {
    val conversation = vm.active ?: return
    val me = vm.user
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    var text by rememberSaveable(conversation.id) { mutableStateOf("") }
    var previewImage by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) vm.sendImage(uri)
    }

    BackHandler { vm.closeConversation() }

    LaunchedEffect(vm.messages.size) {
        if (vm.messages.isNotEmpty()) {
            delay(30)
            runCatching { listState.animateScrollToItem(vm.messages.lastIndex) }
        }
    }

    fun send() {
        val value = text.trim()
        if (value.isEmpty() || vm.sending) return
        text = ""
        focusManager.clearFocus()
        vm.sendText(value)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BrandGradient)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 2.dp, end = 6.dp, top = 1.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactIconButton(onClick = { vm.closeConversation() }, size = 28.dp) {
                        Icon(
                            Icons.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    UserAvatar(
                        name = conversation.title,
                        avatar = conversation.avatarUrl,
                        uid = conversation.peer?.uid ?: conversation.id.toInt(),
                        size = 24.dp,
                        online = conversation.online
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            conversation.title,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when {
                            vm.typingUsers.isNotEmpty() -> "对方正在输入…"
                            conversation.isGroup -> "${conversation.memberCount} 位成员"
                            conversation.online -> "在线"
                            else -> "离线"
                        }
                        Text(
                            subtitle,
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 9.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.imePadding()) {
                vm.error?.let { ErrorBanner(it) { vm.clearError() } }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 6.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        IconButton(onClick = { imagePicker.launch("image/*") }) {
                            Icon(
                                Icons.Rounded.Image,
                                contentDescription = "发送图片",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedTextField(
                            value = text,
                            onValueChange = {
                                text = it
                                vm.sendTyping()
                            },
                            placeholder = { Text("发消息…", fontSize = 14.sp) },
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { send() }),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    if (text.isBlank() || vm.sending) {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                                .clickable(enabled = text.isNotBlank() && !vm.sending) { send() },
                            contentAlignment = Alignment.Center
                        ) {
                            if (vm.sending) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Icon(
                                    Icons.Rounded.Send,
                                    contentDescription = "发送",
                                    tint = if (text.isBlank()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                vm.chatLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                vm.messages.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Rounded.ChatBubbleOutline,
                        title = "开始聊天吧",
                        subtitle = "发送第一条消息，打破沉默"
                    )
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 14.dp,
                            bottom = 12.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(vm.messages.size, key = { vm.messages[it].id }) { index ->
                            val msg = vm.messages[index]
                            MessageRow(
                                message = msg,
                                mine = msg.senderUid == me?.uid,
                                showSender = conversation.isGroup && msg.senderUid != me?.uid,
                                onImageClick = { previewImage = it }
                            )
                        }
                        if (vm.typingUsers.isNotEmpty()) {
                            item {
                                Text(
                                    "对方正在输入…",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    previewImage?.let { url ->
        FullScreenImageDialog(url = url, onDismiss = { previewImage = null })
    }
}

@Composable
private fun MessageRow(
    message: Message,
    mine: Boolean,
    showSender: Boolean,
    onImageClick: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!mine) {
            UserAvatar(
                name = message.senderName ?: "用户${message.senderUid}",
                avatar = message.senderAvatar,
                uid = message.senderUid,
                size = 34.dp
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            if (showSender) {
                Text(
                    text = message.senderName ?: "用户 ${message.senderUid}",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
                )
            }
            Surface(
                color = if (mine) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(
                    topStart = if (mine) 16.dp else 4.dp,
                    topEnd = if (mine) 4.dp else 16.dp,
                    bottomStart = 16.dp,
                    bottomEnd = 16.dp
                )
            ) {
                when (message.type) {
                    "image" -> {
                        val url = ApiClient.absolute(message.content)
                        if (!url.isNullOrBlank()) {
                            AsyncImage(
                                model = url,
                                contentDescription = "图片消息",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(220.dp)
                                    .height(170.dp)
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = if (mine) 16.dp else 4.dp,
                                            topEnd = if (mine) 4.dp else 16.dp,
                                            bottomStart = 16.dp,
                                            bottomEnd = 16.dp
                                        )
                                    )
                                    .clickable { onImageClick(url) }
                            )
                        } else {
                            Text(
                                "[图片]",
                                color = bubbleTextColor(mine),
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                            )
                        }
                    }

                    "file" -> {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.InsertDriveFile,
                                contentDescription = null,
                                tint = bubbleTextColor(mine)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = fileName(message),
                                color = bubbleTextColor(mine),
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = message.content,
                            color = bubbleTextColor(mine),
                            fontSize = 14.5.sp,
                            lineHeight = 21.sp,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                        )
                    }
                }
            }
            Text(
                text = formatMessageTime(message.createdAt),
                fontSize = 9.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp)
            )
        }
        if (mine) {
            Spacer(Modifier.width(8.dp))
            UserAvatar(
                name = message.senderName ?: "我",
                avatar = message.senderAvatar,
                uid = message.senderUid,
                size = 34.dp
            )
        }
    }
}

@Composable
private fun FullScreenImageDialog(url: String, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 5f)
        scale = next
        offset = if (next > 1f) offset + panChange else Offset.Zero
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            AsyncImage(
                model = url,
                contentDescription = "查看图片",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
                    .transformable(transformState)
            )
            CompactIconButton(
                onClick = onDismiss,
                size = 36.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp)
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "关闭",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun bubbleTextColor(mine: Boolean): Color =
    if (mine) Color.White else MaterialTheme.colorScheme.onSurface

private fun fileName(message: Message): String {
    val extra = message.extra
    if (extra != null && extra.isJsonObject) {
        val name = extra.asJsonObject.get("name")
        if (name != null && !name.isJsonNull) return name.asString
    }
    return message.content.substringAfterLast('/').ifBlank { "文件" }
}