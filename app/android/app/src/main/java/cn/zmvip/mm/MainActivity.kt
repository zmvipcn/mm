package cn.zmvip.mm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.zmvip.mm.ui.BrandGradient
import cn.zmvip.mm.ui.BrowserScreen
import cn.zmvip.mm.ui.CallOverlay
import cn.zmvip.mm.ui.ChatScreen
import cn.zmvip.mm.ui.ConversationInfoScreen
import cn.zmvip.mm.ui.LoginScreen
import cn.zmvip.mm.ui.MMTheme
import cn.zmvip.mm.ui.MainScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val permissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            requestSpecialPermissions()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        MessageNotifier.ensureChannel(this)
        requestStartupPermissions()
        applyIncomingCallIntent(intent)
        handleConversationIntent(intent)
        setContent {
            MMTheme {
                MMApp(vm)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        MessageNotifier.ensureChannel(this)
        vm.onAppForeground()
    }

    override fun onStop() {
        vm.onAppBackground()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIncomingCallIntent(intent)
        handleConversationIntent(intent)
    }

    private fun applyIncomingCallIntent(intent: Intent?) {
        val incoming = intent?.getBooleanExtra("call_incoming", false) == true ||
            (intent?.data?.scheme == "mm" && intent.data?.getQueryParameter("action") == "incoming")
        if (!incoming || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
        setShowWhenLocked(true)
        setTurnScreenOn(true)
    }

    private fun handleConversationIntent(intent: Intent?) {
        val extraId = intent?.getLongExtra("conversation_id", 0L) ?: 0L
        val dataId = intent?.data
            ?.takeIf { it.scheme == "mm" }
            ?.getQueryParameter("conversation_id")
            ?.toLongOrNull()
            ?: 0L
        val conversationId = if (extraId > 0) extraId else dataId
        if (conversationId > 0) {
            if (extraId > 0) intent?.removeExtra("conversation_id")
            vm.openConversationById(conversationId)
        }
    }

    private fun requestStartupPermissions() {
        val missing = mutableListOf<String>()
        fun add(permission: String, minSdk: Int = 0, maxSdk: Int = Int.MAX_VALUE) {
            if (Build.VERSION.SDK_INT < minSdk || Build.VERSION.SDK_INT > maxSdk) return
            if (ContextCompat.checkSelfPermission(this, permission) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(permission)
            }
        }
        add(Manifest.permission.CAMERA)
        add(Manifest.permission.RECORD_AUDIO)
        add(Manifest.permission.POST_NOTIFICATIONS, Build.VERSION_CODES.TIRAMISU)
        add(Manifest.permission.BLUETOOTH_CONNECT, Build.VERSION_CODES.S)
        add(Manifest.permission.READ_MEDIA_IMAGES, Build.VERSION_CODES.TIRAMISU)
        add(Manifest.permission.READ_MEDIA_VIDEO, Build.VERSION_CODES.TIRAMISU)
        add(
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        )
        add(Manifest.permission.READ_EXTERNAL_STORAGE, 0, Build.VERSION_CODES.S_V2)
        if (missing.isEmpty()) {
            requestSpecialPermissions()
        } else {
            permissionsLauncher.launch(missing.toTypedArray())
        }
    }

    private fun requestSpecialPermissions() {
        val power = getSystemService(PowerManager::class.java)
        if (power != null && !power.isIgnoringBatteryOptimizations(packageName)) {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            !NotificationManagerCompat.from(this).canUseFullScreenIntent()
        ) {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
        val notificationManager = getSystemService(android.app.NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            notificationManager != null && !notificationManager.isNotificationPolicyAccessGranted
        ) {
            runCatching {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        }
    }
}

@Composable
private fun MMApp(vm: MainViewModel) {
    var browserUrl by rememberSaveable { mutableStateOf<String?>(null) }
    val openUrl: (String) -> Unit = { raw ->
        val value = raw.trim()
        if (value.isNotEmpty()) {
            browserUrl = if (value.startsWith("http://", true) || value.startsWith("https://", true)) {
                value
            } else {
                "https://$value"
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val currentUrl = browserUrl
        if (currentUrl != null) {
            BrowserScreen(initialUrl = currentUrl, onClose = { browserUrl = null })
        } else {
            when {
                vm.booting -> SplashScreen()
                vm.showLoginScreen || vm.user == null -> LoginScreen(
                    vm = vm,
                    adding = vm.addingAccount,
                    onCancel = { vm.cancelAddAccount() }
                )
                vm.active != null && vm.infoOpen -> ConversationInfoScreen(
                    vm = vm,
                    onClose = { vm.closeInfo() },
                    onOpenChat = { vm.enterChatFromInfo() },
                    onOpenUrl = openUrl
                )
                vm.active != null -> ChatScreen(
                    vm,
                    onOpenUrl = openUrl,
                    onOpenInfo = { vm.openChatInfo() }
                )
                else -> MainScreen(vm, onOpenUrl = openUrl)
            }
        }
        CallOverlay(vm)
    }
}

@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandGradient)
            .statusBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = ComposeColor.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(
                    "MM",
                    color = ComposeColor.White,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp)
                )
            }
            Spacer(Modifier.height(24.dp))
            CircularProgressIndicator(
                color = ComposeColor.White,
                strokeWidth = 2.5.dp
            )
        }
    }
}