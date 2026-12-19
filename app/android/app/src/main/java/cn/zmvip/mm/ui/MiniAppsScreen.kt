package cn.zmvip.mm.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import cn.zmvip.mm.MainViewModel
import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.MiniApp
import coil.compose.AsyncImage
import org.json.JSONObject

private const val MINI_HOST = "mm.zmvip.cn"
private const val MINI_ORIGIN = "https://mm.zmvip.cn"

private const val MINI_BRIDGE_JS = """
(function () {
  if (window.MM && window.MM.__mm) return;
  var seq = 0;
  var pending = {};
  function parse(text) {
    try { return typeof text === 'string' ? JSON.parse(text) : text; } catch (e) { return null; }
  }
  function deliver(raw) {
    var msg = parse(raw);
    if (!msg || !msg.id) return;
    var p = pending[msg.id];
    if (!p) return;
    delete pending[msg.id];
    if (msg.ok) { p.resolve(msg.data); } else { p.reject(new Error(msg.message || '调用失败')); }
  }
  var MM = {
    __mm: true,
    version: '1.0',
    invoke: function (api, params) {
      return new Promise(function (resolve, reject) {
        if (!window.MMChannel) { reject(new Error('原生桥不可用')); return; }
        var id = ++seq;
        pending[id] = { resolve: resolve, reject: reject };
        window.MMChannel.postMessage(JSON.stringify({ id: id, api: api, params: params || {} }));
        setTimeout(function () {
          if (pending[id]) { delete pending[id]; reject(new Error('调用超时: ' + api)); }
        }, 12000);
      });
    }
  };
  window.MM = MM;
  function bind() {
    if (window.MMChannel) {
      window.MMChannel.onmessage = function (event) { deliver(event.data); };
      return true;
    }
    return false;
  }
  if (!bind()) {
    var timer = setInterval(function () { if (bind()) clearInterval(timer); }, 50);
    setTimeout(function () { clearInterval(timer); }, 3000);
  }
})();
"""

@Composable
fun MiniAppsScreen(vm: MainViewModel, onBack: () -> Unit) {
    var selected by remember { mutableStateOf<MiniApp?>(null) }
    LaunchedEffect(Unit) { vm.refreshMiniApps() }

    val current = selected
    if (current != null) {
        MiniAppWebViewScreen(vm, current, onClose = { selected = null })
        return
    }

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f)) {
                    Text("小程序", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${vm.miniApps.size} 个可用 · H5 容器",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (vm.miniAppsLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = { vm.refreshMiniApps(true) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        vm.miniAppsError?.let { message ->
            ErrorBanner(message) { vm.refreshMiniApps(true) }
        }

        MiniAppListContent(
            vm = vm,
            onSelect = { selected = it },
            contentPadding = PaddingValues(12.dp)
        )
    }
}

@Composable
fun MiniAppListContent(
    vm: MainViewModel,
    onSelect: (MiniApp) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(12.dp)
) {
    when {
        vm.miniAppsLoading && vm.miniApps.isEmpty() -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        vm.miniApps.isEmpty() -> {
            EmptyState(
                icon = Icons.Rounded.Apps,
                title = "暂无小程序",
                subtitle = "管理员在后台发布后会显示在这里"
            )
        }
        else -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(vm.miniApps, key = { it.id }) { app ->
                    MiniAppCard(app) { onSelect(app) }
                }
            }
        }
    }
}

@Composable
private fun MiniAppCard(app: MiniApp, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniAppIcon(app = app, size = 48)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    app.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (app.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        app.description,
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "v${app.version} · ${app.appId}",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
private fun MiniAppIcon(app: MiniApp, size: Int) {
    val url = ApiClient.absolute(app.icon)
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size * 0.28f).dp))
            .background(avatarColor(app.id)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = (app.name.trim().take(1).ifBlank { "M" }).uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size * 0.4f).sp
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = app.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape((size * 0.28f).dp))
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MiniAppWebViewScreen(vm: MainViewModel, app: MiniApp, onClose: () -> Unit) {
    val context = LocalContext.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var title by rememberSaveable { mutableStateOf(app.name) }
    var progress by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var bridgeReady by remember { mutableStateOf(false) }

    fun handleBack() {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else onClose()
    }

    BackHandler { handleBack() }

    DisposableEffect(Unit) {
        onDispose {
            webView?.let { view ->
                runCatching { WebViewCompat.removeWebMessageListener(view, "MMChannel") }
                view.stopLoading()
                view.loadUrl("about:blank")
                view.destroy()
            }
            webView = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { handleBack() }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "v${app.version} · ${if (bridgeReady) "原生桥已连接" else "原生桥连接中"}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { webView?.reload() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
        }

        Box(Modifier.fillMaxSize()) {
            if (failed) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "页面加载失败",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        app.entryUrl,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(16.dp))
                    IconButton(onClick = {
                        failed = false
                        webView?.reload()
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "重试", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.setSupportZoom(false)
                        settings.builtInZoomControls = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }

                            override fun onReceivedTitle(view: WebView?, value: String?) {
                                if (!value.isNullOrBlank()) title = value
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                failed = false
                                if (view != null && !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                                    view.evaluateJavascript(MINI_BRIDGE_JS, null)
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (view != null) view.evaluateJavascript(MINI_BRIDGE_JS, null)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) failed = true
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return false
                                val scheme = uri.scheme?.lowercase()
                                if (scheme == "http" || scheme == "https") {
                                    if (uri.host == MINI_HOST) return false
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    return true
                                }
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                return true
                            }
                        }

                        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                            WebViewCompat.addWebMessageListener(
                                this,
                                "MMChannel",
                                setOf(MINI_ORIGIN),
                                object : WebViewCompat.WebMessageListener {
                                    override fun onPostMessage(
                                        view: WebView,
                                        message: WebMessageCompat,
                                        sourceOrigin: Uri,
                                        isMainFrame: Boolean,
                                        replyProxy: JavaScriptReplyProxy
                                    ) {
                                        val payload = message.data ?: return
                                        val reply = handleMiniBridge(app, vm, ctx, view, payload, onClose)
                                        runCatching { replyProxy.postMessage(reply) }
                                    }
                                }
                            )
                            bridgeReady = true
                        }

                        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                            runCatching {
                                WebViewCompat.addDocumentStartJavaScript(this, MINI_BRIDGE_JS, setOf(MINI_ORIGIN))
                            }
                        }

                        loadUrl(app.entryUrl)
                        webView = this
                    }
                }
            )
        }
    }
}

private fun miniPrefs(context: Context, app: MiniApp) =
    context.getSharedPreferences("mm_mini_${app.appId}", Context.MODE_PRIVATE)

private fun miniBridgeAllowed(app: MiniApp, api: String): Boolean {
    if (api == "getAppInfo") return true
    val required = when (api) {
        "getUserInfo" -> "getUserInfo"
        "getToken" -> "getToken"
        "toast" -> "toast"
        "storageSet", "storageGet", "storageRemove" -> "storage"
        "openPage" -> "openPage"
        "close" -> "close"
        else -> return false
    }
    return app.permissions.contains(required)
}

private fun miniUserJson(vm: MainViewModel): JSONObject {
    val user = vm.user
    return JSONObject().apply {
        put("uid", user?.uid ?: 0)
        put("username", user?.username ?: "")
        put("nickname", user?.nickname ?: "")
        put("avatar", ApiClient.absolute(user?.avatar) ?: "")
        put("bio", user?.bio ?: "")
    }
}

private fun handleMiniBridge(
    app: MiniApp,
    vm: MainViewModel,
    context: Context,
    view: WebView,
    raw: String,
    onClose: () -> Unit
): String {
    val resp = JSONObject()
    var id: Any? = null
    try {
        val msg = JSONObject(raw)
        id = msg.opt("id")
        val api = msg.optString("api")
        val params = msg.optJSONObject("params") ?: JSONObject()
        resp.put("id", id ?: JSONObject.NULL)

        if (!miniBridgeAllowed(app, api)) {
            resp.put("ok", false)
            resp.put("message", "未授权的能力：$api")
            return resp.toString()
        }

        val data: Any? = when (api) {
            "getUserInfo" -> miniUserJson(vm)
            "getToken" -> ApiClient.token ?: ""
            "getAppInfo" -> JSONObject().put("app_id", app.appId).put("version", app.version)
            "toast" -> {
                val text = params.optString("text", "").take(80)
                Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                JSONObject().put("shown", true)
            }
            "storageSet" -> {
                miniPrefs(context, app).edit()
                    .putString(params.optString("key", "default"), params.optString("value", ""))
                    .apply()
                JSONObject().put("saved", true)
            }
            "storageGet" -> {
                val value = miniPrefs(context, app)
                    .getString(params.optString("key", "default"), null)
                JSONObject().put("value", value ?: JSONObject.NULL)
            }
            "storageRemove" -> {
                miniPrefs(context, app).edit().remove(params.optString("key", "default")).apply()
                JSONObject().put("removed", true)
            }
            "openPage" -> {
                val url = params.optString("url", "")
                val uri = runCatching { Uri.parse(url) }.getOrNull()
                if (uri != null && (params.optBoolean("external", false) || uri.host != MINI_HOST)) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                } else if (uri != null) {
                    view.loadUrl(url)
                }
                JSONObject().put("opened", true)
            }
            "close" -> {
                onClose()
                JSONObject().put("closed", true)
            }
            else -> {
                resp.put("ok", false)
                resp.put("message", "不支持的 API：$api")
                return resp.toString()
            }
        }

        resp.put("ok", true)
        resp.put("data", data ?: JSONObject.NULL)
    } catch (e: Exception) {
        resp.put("id", id ?: JSONObject.NULL)
        resp.put("ok", false)
        resp.put("message", e.message ?: "调用失败")
    }
    return resp.toString()
}
