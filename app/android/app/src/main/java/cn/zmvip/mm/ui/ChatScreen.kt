package cn.zmvip.mm.ui

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import cn.zmvip.mm.MainViewModel
import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.Message
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private val quickEmojis = listOf(
    "😀", "😄", "😁", "😆", "😅", "😂", "🙂", "😉", "😊", "😍",
    "🥰", "😘", "😜", "🤔", "🤗", "😎", "😢", "😭", "😡", "🥳",
    "👍", "👏", "🙏", "💪", "🎉", "❤️", "🔥", "🌟", "💯", "☕"
)

private val stickerTabs = listOf(
    "表情" to quickEmojis,
    "可爱" to listOf("🐰", "🐱", "🐶", "🐼", "🦊", "🐻", "🐨", "🐯", "🦁", "🐸", "🐧", "🐳", "🌸", "🌈", "🍓", "🧸"),
    "搞怪" to listOf("🤪", "😜", "🤡", "👻", "💩", "🙈", "🙉", "🙊", "🤣", "😹", "🫠", "🤯", "🥴", "😵‍💫", "🫣", "🤭"),
    "庆祝" to listOf("🎉", "🎊", "🥳", "🎂", "🍾", "🏆", "💯", "🔥", "✨", "🌟", "💖", "🎁", "👏", "🙌", "💪", "🚀")
)

@Composable
fun ChatScreen(vm: MainViewModel, onOpenUrl: (String) -> Unit, onOpenInfo: () -> Unit) {
    val conversation = vm.active ?: return
    val me = vm.user
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    var text by rememberSaveable(conversation.id) { mutableStateOf("") }
    var previewImage by remember { mutableStateOf<String?>(null) }
    var previewVideo by remember { mutableStateOf<String?>(null) }
    var showAttach by remember(conversation.id) { mutableStateOf(false) }
    var showStickerPanel by remember(conversation.id) { mutableStateOf(false) }
    var showAlbum by remember(conversation.id) { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) pendingCameraUri?.let { vm.sendImage(it) }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.sendFile(uri)
    }
    val systemMediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) vm.sendMedia(uris)
    }
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        showAlbum = true
    }
    var pendingVideoCall by remember { mutableStateOf<Boolean?>(null) }
    val callPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val video = pendingVideoCall
        pendingVideoCall = null
        if (video != null) {
            if (result.values.all { it }) {
                vm.startCall(video)
            } else {
                Toast.makeText(context, "需要麦克风或摄像头权限才能通话", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun startCall(video: Boolean) {
        val missing = requiredCallPermissions(context, video)
        if (missing.isEmpty()) {
            vm.startCall(video)
        } else {
            pendingVideoCall = video
            callPermissionLauncher.launch(missing)
        }
    }

    fun openAlbum() {
        showAttach = false
        showStickerPanel = false
        if (hasMediaPermission(context)) {
            showAlbum = true
        } else {
            mediaPermissionLauncher.launch(requiredMediaPermissions())
        }
    }

    fun takePhoto() {
        showAttach = false
        showStickerPanel = false
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    BackHandler {
        when {
            showAlbum -> showAlbum = false
            showAttach -> showAttach = false
            showStickerPanel -> showStickerPanel = false
            else -> vm.closeConversation()
        }
    }

    LaunchedEffect(conversation.id) {
        runCatching { listState.scrollToItem(0) }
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
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { onOpenInfo() }
                    ) {
                        UserAvatar(
                            name = conversation.title,
                            avatar = conversation.avatarUrl,
                            uid = conversation.peer?.uid ?: conversation.id.toInt(),
                            size = 24.dp,
                            online = conversation.online,
                            text = conversation.avatarText
                        )
                    }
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
                            !conversation.isSubscription && vm.localPeerLinked -> "局域网在线"
                            else -> "离线"
                        }
                        Text(
                            subtitle,
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 9.5.sp,
                            maxLines = 1
                        )
                    }
                    if (!conversation.isGroup && !conversation.isSubscription) {
                        CompactIconButton(onClick = { startCall(false) }, size = 30.dp) {
                            Icon(
                                Icons.Rounded.Call,
                                contentDescription = "语音通话",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        CompactIconButton(onClick = { startCall(true) }, size = 30.dp) {
                            Icon(
                                Icons.Rounded.Videocam,
                                contentDescription = "视频通话",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    CompactIconButton(onClick = onOpenInfo, size = 30.dp) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = "聊天资料",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(modifier = Modifier.imePadding()) {
                vm.error?.let { ErrorBanner(it) { vm.clearError() } }
                if (conversation.isSubscription) {
                    if (conversation.subscription?.menus.orEmpty().any { it.title.isNotBlank() }) {
                        SubscriptionMenuBar(
                            account = conversation.subscription,
                            onOpenUrl = onOpenUrl
                        )
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            Text(
                                "订阅号消息，仅可浏览",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 15.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                } else {
                if (showStickerPanel) {
                    StickerPanel(
                        onEmoji = { text += it },
                        onSticker = { vm.sendSticker(it) }
                    )
                }
                if (showAttach) {
                    AttachPanel(
                        onAlbum = { openAlbum() },
                        onCamera = { takePhoto() },
                        onFile = {
                            showAttach = false
                            filePicker.launch("*/*")
                        },
                        onSticker = {
                            showAttach = false
                            showStickerPanel = true
                        },
                        onPaste = {
                            showAttach = false
                            val clip = clipboard.getText()?.text
                            if (!clip.isNullOrEmpty()) text += clip
                        }
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        IconButton(onClick = {
                            showAttach = !showAttach
                            if (showAttach) showStickerPanel = false
                        }) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = "更多功能",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = {
                            showStickerPanel = !showStickerPanel
                            if (showStickerPanel) showAttach = false
                        }) {
                            Icon(
                                Icons.Rounded.EmojiEmotions,
                                contentDescription = "表情贴纸",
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

                else -> {
                    val subscription = conversation.subscription
                    val hasModules = subscription?.modules?.any { it.enabled != 0 } == true
                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 14.dp,
                            bottom = 12.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (vm.typingUsers.isNotEmpty()) {
                            item(key = "typing") {
                                Text(
                                    "对方正在输入…",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                        }
                        items(vm.messages.size, key = { vm.messages[vm.messages.size - 1 - it].id }) { index ->
                            val msg = vm.messages[vm.messages.size - 1 - index]
                            val isSubscription = conversation.isSubscription
                            MessageRow(
                                message = msg,
                                mine = msg.senderUid == me?.uid,
                                showSender = conversation.isGroup && msg.senderUid != me?.uid,
                                onImageClick = { previewImage = it },
                                onVideoClick = { previewVideo = it },
                                onOpenUrl = onOpenUrl,
                                onAvatarClick = if (!conversation.isGroup && !conversation.isSubscription) {
                                    onOpenInfo
                                } else {
                                    null
                                },
                                senderNameOverride = if (isSubscription) conversation.title else null,
                                senderAvatarOverride = if (isSubscription) conversation.avatarUrl else null,
                                senderAvatarTextOverride = if (isSubscription) conversation.avatarText else null,
                                senderUidOverride = if (isSubscription) {
                                    conversation.subscription?.id?.let { 200000 + it.toInt() }
                                        ?: conversation.id.toInt()
                                } else null
                            )
                        }
                        if (hasModules) {
                            item(key = "subscription-modules") {
                                SubscriptionModules(
                                    account = subscription,
                                    onOpenUrl = onOpenUrl
                                )
                            }
                        }
                        if (vm.messages.isEmpty()) {
                            item(key = "empty-hint") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (conversation.isSubscription) "暂无订阅消息" else
                                            "暂无本地聊天记录，可在「个人中心 → 同步聊天记录」手动同步",
                                        fontSize = 12.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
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
    previewVideo?.let { url ->
        FullScreenVideoDialog(url = url, onDismiss = { previewVideo = null })
    }
    if (showAlbum) {
        MediaAlbumDialog(
            sending = vm.sending,
            onDismiss = { showAlbum = false },
            onSend = { uris ->
                showAlbum = false
                vm.sendMedia(uris)
            },
            onSystemPicker = {
                showAlbum = false
                systemMediaPicker.launch("image/*")
            }
        )
    }
}

@Composable
private fun AttachPanel(
    onAlbum: () -> Unit,
    onCamera: () -> Unit,
    onFile: () -> Unit,
    onSticker: () -> Unit,
    onPaste: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            AttachAction(Icons.Rounded.PhotoLibrary, "相册", Color(0xFF6366F1), onAlbum)
            AttachAction(Icons.Rounded.CameraAlt, "拍照", Color(0xFF0EA5E9), onCamera)
            AttachAction(Icons.Rounded.Folder, "文件", Color(0xFFF59E0B), onFile)
            AttachAction(Icons.Rounded.EmojiEmotions, "表情", Color(0xFFEC4899), onSticker)
            AttachAction(Icons.Rounded.ContentPaste, "粘贴", Color(0xFF10B981), onPaste)
        }
    }
}

@Composable
private fun AttachAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StickerPanel(onEmoji: (String) -> Unit, onSticker: (String) -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Column(modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                stickerTabs.forEachIndexed { index, (name, _) ->
                    val active = tab == index
                    Surface(
                        color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable { tab = index }
                    ) {
                        Text(
                            name,
                            fontSize = 12.sp,
                            color = if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            val entries = stickerTabs[tab].second
            LazyVerticalGrid(
                columns = GridCells.Fixed(8),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 230.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                itemsIndexed(entries) { _, emoji ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (tab == 0) onEmoji(emoji) else onSticker(emoji)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(emoji, fontSize = if (tab == 0) 24.sp else 28.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaAlbumDialog(
    sending: Boolean,
    onDismiss: () -> Unit,
    onSend: (List<Uri>) -> Unit,
    onSystemPicker: () -> Unit
) {
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var media by remember { mutableStateOf<List<LocalMedia>>(emptyList()) }
    val selected = remember { mutableStateListOf<Uri>() }

    LaunchedEffect(Unit) {
        media = loadLocalMedia(context)
        loading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭")
                    }
                    Text(
                        "选择照片 / 视频",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = selected.isNotEmpty() && !sending,
                        onClick = { onSend(selected.toList()) }
                    ) {
                        Text(if (selected.isEmpty()) "发送" else "发送(${selected.size})")
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    when {
                        loading -> CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.primary
                        )

                        media.isEmpty() -> Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("相册里还没有照片或视频", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = onSystemPicker) { Text("从系统相册选择") }
                        }

                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            itemsIndexed(media, key = { _, item -> item.uri.toString() }) { _, item ->
                                val pickedIndex = selected.indexOf(item.uri)
                                MediaTile(
                                    item = item,
                                    selectedIndex = if (pickedIndex >= 0) pickedIndex + 1 else 0,
                                    onClick = {
                                        if (pickedIndex >= 0) {
                                            selected.removeAt(pickedIndex)
                                        } else if (selected.size < 9) {
                                            selected.add(item.uri)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
                Text(
                    if (selected.isEmpty()) "最多选择 9 个，支持图片和视频" else "已选 ${selected.size}/9",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun MediaTile(item: LocalMedia, selectedIndex: Int, onClick: () -> Unit) {
    val context = LocalContext.current
    var frame by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.uri) {
        if (item.isVideo) frame = loadVideoFrame(context, item.uri)
    }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick)
    ) {
        val bitmap = frame
        when {
            item.isVideo && bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            item.isVideo -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E293B)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
            }

            else -> AsyncImage(
                model = item.uri,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (item.isVideo) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            if (item.durationMs > 0) {
                Text(
                    formatDuration(item.durationMs),
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        if (selectedIndex > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.18f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(selectedIndex.toString(), color = Color.White, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: Message,
    mine: Boolean,
    showSender: Boolean,
    onImageClick: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onAvatarClick: (() -> Unit)?,
    senderNameOverride: String? = null,
    senderAvatarOverride: String? = null,
    senderAvatarTextOverride: String? = null,
    senderUidOverride: Int? = null
) {
    val senderName = senderNameOverride ?: message.senderName ?: "用户${message.senderUid}"
    val senderAvatar = if (senderNameOverride != null) senderAvatarOverride else message.senderAvatar
    val senderAvatarText = if (senderNameOverride != null) senderAvatarTextOverride else null
    val senderUid = senderUidOverride ?: message.senderUid
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!mine) {
            if (onAvatarClick != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onAvatarClick)
                ) {
                    UserAvatar(
                        name = senderName,
                        avatar = senderAvatar,
                        uid = senderUid,
                        size = 34.dp,
                        text = senderAvatarText
                    )
                }
            } else {
                UserAvatar(
                    name = senderName,
                    avatar = senderAvatar,
                    uid = senderUid,
                    size = 34.dp,
                    text = senderAvatarText
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            if (showSender) {
                Text(
                    text = senderName,
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
                )
            }
            if (message.type == "sticker") {
                Text(
                    text = message.content,
                    fontSize = 56.sp,
                    lineHeight = 62.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            } else {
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

                        "video" -> {
                            val url = ApiClient.absolute(message.content)
                            VideoBubble(
                                url = url,
                                mine = mine,
                                onClick = { if (!url.isNullOrBlank()) onVideoClick(url) }
                            )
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
                            val textColor = bubbleTextColor(mine)
                            LinkText(
                                text = message.content,
                                fontSize = 14.5.sp,
                                lineHeight = 21.sp,
                                color = textColor,
                                linkColor = if (mine) Color.White else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                onOpenUrl = onOpenUrl
                            )
                        }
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
private fun VideoBubble(url: String?, mine: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    var frame by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        frame = url?.let { loadVideoFrame(context, Uri.parse(it), remote = true) }
    }
    Box(
        modifier = Modifier
            .width(220.dp)
            .height(170.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = frame
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "视频消息",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (mine) Color(0xFF4F46E5) else Color(0xFFCBD5E1)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.VideoLibrary,
                    contentDescription = null,
                    tint = if (mine) Color.White.copy(alpha = 0.85f) else Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.4f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = "播放",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun FullScreenVideoDialog(url: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val videoView = remember(url) {
        VideoView(context).apply {
            setVideoURI(Uri.parse(url))
            setOnPreparedListener { player ->
                player.isLooping = false
                start()
            }
            val controller = MediaController(context)
            setMediaController(controller)
            controller.setAnchorView(this)
        }
    }
    DisposableEffect(url) {
        onDispose { videoView.stopPlayback() }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { videoView },
                modifier = Modifier.fillMaxSize()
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

private suspend fun loadVideoFrame(context: Context, uri: Uri, remote: Boolean = false): Bitmap? =
    withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            if (remote) {
                retriever.setDataSource(uri.toString(), emptyMap())
            } else {
                retriever.setDataSource(context, uri)
            }
            retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }