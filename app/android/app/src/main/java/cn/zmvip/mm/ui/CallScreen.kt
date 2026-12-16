package cn.zmvip.mm.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import cn.zmvip.mm.MainViewModel
import cn.zmvip.mm.call.CallChannelState
import cn.zmvip.mm.call.CallMode
import cn.zmvip.mm.call.CallSession
import cn.zmvip.mm.call.IncomingCall
import cn.zmvip.mm.call.MediaPath
import kotlinx.coroutines.delay
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

fun requiredCallPermissions(
    context: Context,
    video: Boolean,
    mode: CallMode = CallMode.AUTO
): Array<String> {
    val required = mutableListOf(Manifest.permission.RECORD_AUDIO)
    if (video) required.add(Manifest.permission.CAMERA)
    if (mode == CallMode.P2P) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            required.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            required.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    return required.filter {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }.toTypedArray()
}

@Composable
fun CallOverlay(vm: MainViewModel) {
    val incoming = vm.callManager.incoming.value
    val call = vm.callManager.session.value
    if (incoming != null) {
        IncomingCallDialog(vm, incoming)
        return
    }
    if (call != null) {
        ActiveCallScreen(vm, call)
    }
}

@Composable
private fun IncomingCallDialog(vm: MainViewModel, call: IncomingCall) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.all { it }
        if (pending && granted) {
            vm.acceptIncomingCall()
        } else if (pending) {
            Toast.makeText(context, "需要麦克风或摄像头权限才能接听", Toast.LENGTH_SHORT).show()
        }
        pending = false
    }

    Dialog(onDismissRequest = {}) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(
                    name = call.peerName,
                    avatar = call.peerAvatar,
                    uid = call.fromUid,
                    size = 74.dp
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    call.peerName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (call.video) "邀请你进行视频通话" else "邀请你进行语音通话",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "连接方式：${call.mode.label}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
                Spacer(Modifier.height(28.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        onClick = { vm.rejectIncomingCall() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text("拒绝", color = Color.White)
                    }
                    Button(
                        onClick = {
                            val missing = requiredCallPermissions(context, call.video)
                            if (missing.isEmpty()) {
                                vm.acceptIncomingCall()
                            } else {
                                pending = true
                                permissionLauncher.launch(missing)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        shape = CircleShape
                    ) {
                        Icon(
                            if (call.video) Icons.Rounded.Videocam else Icons.Rounded.Call,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("接听", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveCallScreen(vm: MainViewModel, call: CallSession) {
    val connectedAt = call.connectedAt
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(connectedAt) {
        if (connectedAt <= 0) {
            elapsed = 0
            return@LaunchedEffect
        }
        while (true) {
            elapsed = ((System.currentTimeMillis() - connectedAt) / 1000).coerceAtLeast(0)
            delay(1000)
        }
    }
    BackHandler { }

    val remoteVideo = vm.callManager.hasRemoteVideo.value
    val micMuted = vm.callManager.micMuted.value
    val speaker = vm.callManager.speakerOn.value
    val channel = vm.callManager.channel.value
    var showModePicker by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF10131A))) {
        if (call.video) {
            if (remoteVideo) {
                CallVideoRenderer(vm, local = false, modifier = Modifier.fillMaxSize())
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UserAvatar(
                        name = call.peerName,
                        avatar = call.peerAvatar,
                        uid = call.peerUid,
                        size = 104.dp
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(call.peerName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (call.connected) formatCallDuration(elapsed) else call.status,
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 13.sp
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 10.dp, end = 14.dp)
                    .size(width = 108.dp, height = 156.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
            ) {
                CallVideoRenderer(vm, local = true, modifier = Modifier.fillMaxSize())
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BrandGradient),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.weight(0.22f))
                UserAvatar(
                    name = call.peerName,
                    avatar = call.peerAvatar,
                    uid = call.peerUid,
                    size = 104.dp
                )
                Spacer(Modifier.height(18.dp))
                Text(call.peerName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (call.connected) formatCallDuration(elapsed) else call.status,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(10.dp))
                CallChannelChip(channel, enabled = call.connected) { showModePicker = true }
                Spacer(Modifier.weight(1f))
            }
        }

        if (call.video) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 18.dp, top = 14.dp)
            ) {
                Text(call.peerName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (call.connected) formatCallDuration(elapsed) else call.status,
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(6.dp))
                CallChannelChip(channel, enabled = call.connected) { showModePicker = true }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 26.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CallActionButton(
                icon = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                label = if (micMuted) "取消静音" else "静音",
                active = micMuted,
                onClick = { vm.toggleCallMute() }
            )
            CallActionButton(
                icon = if (speaker) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                label = if (speaker) "扬声器" else "听筒",
                active = speaker,
                onClick = { vm.toggleCallSpeaker() }
            )
            if (call.video) {
                CallActionButton(
                    icon = Icons.Rounded.Cameraswitch,
                    label = "翻转",
                    active = false,
                    onClick = { vm.switchCallCamera() }
                )
            }
            CallActionButton(
                icon = Icons.Rounded.CallEnd,
                label = "挂断",
                active = false,
                background = Color(0xFFEF4444),
                onClick = { vm.endCall() }
            )
        }
    }

    if (showModePicker) {
        CallModePickerDialog(
            title = "切换连接方式",
            selected = vm.callManager.mode.value,
            hint = "切换会短暂中断通话，自动模式会优先选择局域网",
            onDismiss = { showModePicker = false },
            onConfirm = { mode ->
                showModePicker = false
                vm.switchCallMode(mode)
            }
        )
    }
}

@Composable
fun CallModePickerDialog(
    title: String,
    selected: CallMode,
    hint: String,
    onDismiss: () -> Unit,
    onConfirm: (CallMode) -> Unit
) {
    var choice by remember(selected) { mutableStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                CallMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { choice = mode }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = choice == mode, onClick = { choice = mode })
                        Column(modifier = Modifier.padding(start = 4.dp)) {
                            Text(mode.label, fontSize = 14.sp)
                            Text(
                                mode.description,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (hint.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        hint,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(choice) }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun CallChannelChip(
    channel: CallChannelState,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val color = when (channel.media) {
        MediaPath.LAN -> Color(0xFF10B981)
        MediaPath.CLOUD_P2P -> Color(0xFF3B82F6)
        MediaPath.CLOUD_RELAY -> Color(0xFFF59E0B)
        MediaPath.P2P -> Color(0xFF8B5CF6)
        MediaPath.UNKNOWN -> Color(0xFF6B7280)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            channel.summary,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 11.5.sp
        )
        if (enabled) {
            Spacer(Modifier.width(6.dp))
            Text("切换", color = Color.White.copy(alpha = 0.6f), fontSize = 10.5.sp)
        }
    }
}

@Composable
private fun CallActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    background: Color = if (active) Color.White else Color.White.copy(alpha = 0.16f),
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(background)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) Color(0xFF10131A) else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Color.White.copy(alpha = 0.8f), fontSize = 10.5.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CallVideoRenderer(vm: MainViewModel, local: Boolean, modifier: Modifier = Modifier) {
    val rendererRef = remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    AndroidView(
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                init(vm.callManager.eglContext(), null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                if (local) {
                    setMirror(true)
                    vm.callManager.attachLocalRenderer(this)
                } else {
                    setMirror(false)
                    vm.callManager.attachRemoteRenderer(this)
                }
                rendererRef.value = this
            }
        },
        modifier = modifier
    )
    DisposableEffect(Unit) {
        onDispose {
            rendererRef.value?.let { renderer ->
                if (local) vm.callManager.detachLocalRenderer(renderer) else vm.callManager.detachRemoteRenderer(renderer)
                renderer.release()
            }
            rendererRef.value = null
        }
    }
}

private fun formatCallDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    val minutes = safe / 60
    val remain = safe % 60
    return "%02d:%02d".format(minutes, remain)
}
