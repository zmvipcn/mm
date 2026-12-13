package cn.zmvip.mm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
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
import androidx.compose.runtime.LaunchedEffect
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
import cn.zmvip.mm.ui.ChatScreen
import cn.zmvip.mm.ui.ConversationInfoScreen
import cn.zmvip.mm.ui.LoginScreen
import cn.zmvip.mm.ui.MMTheme
import cn.zmvip.mm.ui.MainScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        MessageNotifier.ensureChannel(this)
        requestNotificationPermission()
        handleConversationIntent(intent)
        setContent {
            MMTheme {
                MMApp(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        stopService(Intent(this, MessageWatchService::class.java))
    }

    override fun onPause() {
        if (vm.user != null) {
            val intent = Intent(this, MessageWatchService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        vm.onAppForeground()
    }

    override fun onStop() {
        vm.onAppBackground()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleConversationIntent(intent)
    }

    private fun handleConversationIntent(intent: Intent?) {
        val conversationId = intent?.getLongExtra("conversation_id", 0L) ?: 0L
        if (conversationId > 0) {
            intent?.removeExtra("conversation_id")
            vm.openConversationById(conversationId)
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun MMApp(vm: MainViewModel) {
    var browserUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    val activeId = vm.active?.id
    LaunchedEffect(activeId) {
        if (activeId == null) showInfo = false
    }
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

    val currentUrl = browserUrl
    if (currentUrl != null) {
        BrowserScreen(initialUrl = currentUrl, onClose = { browserUrl = null })
        return
    }

    when {
        vm.booting -> SplashScreen()
        vm.showLoginScreen || vm.user == null -> LoginScreen(
            vm = vm,
            adding = vm.addingAccount,
            onCancel = { vm.cancelAddAccount() }
        )
        vm.active != null && showInfo -> ConversationInfoScreen(
            vm = vm,
            onClose = { showInfo = false },
            onOpenUrl = openUrl
        )
        vm.active != null -> ChatScreen(
            vm,
            onOpenUrl = openUrl,
            onOpenInfo = { showInfo = true }
        )
        else -> MainScreen(vm, onOpenUrl = openUrl)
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