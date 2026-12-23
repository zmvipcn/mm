package cn.zmvip.z888.ui.main;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebStorage;
import android.webkit.WebViewDatabase;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;


import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.PersistentCookieJar;

public class WebViewActivity extends BaseActivity {
    
    private WebView webView;
    private ProgressBar progressBar;
    private ImageView ivClose;
    private ImageView ivMore;
    private TextView tvTitle;
    private String currentUrl;
    private String mmToken;
    private String mmUser;
    private boolean isMmSso;
    private boolean mmInjected;
    private boolean mmCleared;
    private String injectStorageKey;
    private String injectStorageValue;
    private boolean storageInjected;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        try {
            setContentView(R.layout.activity_webview);
            
            String title = getIntent().getStringExtra("title");
            String url = getIntent().getStringExtra("url");
            currentUrl = url;
            mmToken = getIntent().getStringExtra("mm_token");
            mmUser = getIntent().getStringExtra("mm_user");
            injectStorageKey = getIntent().getStringExtra("inject_storage_key");
            injectStorageValue = getIntent().getStringExtra("inject_storage_value");
            isMmSso = url != null && url.startsWith("https://mm.zmvip.cn");
            
            android.util.Log.d("WebViewActivity", "标题: " + title + ", URL: " + url);
            
            initViews();
            
            if (tvTitle != null && title != null) {
                tvTitle.setText(title);
            }
            
            if (ivClose != null) {
                ivClose.setOnClickListener(v -> closeWithMmCleanup());
            }
            
            if (ivMore != null) {
                ivMore.setOnClickListener(v -> showMoreMenu());
            }
            
            setupWebView(url);
        } catch (Exception e) {
            android.util.Log.e("WebViewActivity", "初始化失败", e);
            Toast.makeText(this, "页面加载失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
    }
    
    private void initViews() {
        webView = findViewById(R.id.webView);
        progressBar = findViewById(R.id.progressBar);
        ivClose = findViewById(R.id.ivClose);
        ivMore = findViewById(R.id.ivMore);
        tvTitle = findViewById(R.id.tvTitle);
    }
    
    private void showMoreMenu() {
        PopupMenu popup = new PopupMenu(this, ivMore);
        popup.getMenu().add(0, 1, 0, "复制链接");
        popup.getMenu().add(0, 2, 1, "在浏览器中打开");
        popup.getMenu().add(0, 3, 2, "刷新页面");
        
        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == 1) {
                copyUrl();
            } else if (itemId == 2) {
                openInBrowser();
            } else if (itemId == 3) {
                refreshPage();
            }
            return true;
        });
        
        popup.show();
    }
    
    private void copyUrl() {
        try {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("URL", webView.getUrl());
            if (clipboard != null) {
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this, "链接已复制", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "复制失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void openInBrowser() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(webView.getUrl()));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "打开失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void refreshPage() {
        try {
            webView.reload();
            Toast.makeText(this, "页面已刷新", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "刷新失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void setupWebView(String url) {
        try {
            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setSupportZoom(true);
            settings.setBuiltInZoomControls(true);
            settings.setDisplayZoomControls(false);
            settings.setCacheMode(WebSettings.LOAD_DEFAULT);
            settings.setDomStorageEnabled(true);
            settings.setDatabaseEnabled(true);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);
            
            CookieManager cookieManager = CookieManager.getInstance();
            cookieManager.setAcceptCookie(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                cookieManager.setAcceptThirdPartyCookies(webView, true);
            }
            
            String cookieString = PersistentCookieJar.getCookieStringForUrl(url);
            if (!cookieString.isEmpty()) {
                android.util.Log.d("WebViewActivity", "设置 Cookie: " + cookieString);
                String domain = Uri.parse(url).getHost();
                if (domain != null) {
                    String[] cookies = cookieString.split("; ");
                    for (String cookie : cookies) {
                        cookieManager.setCookie(domain, cookie);
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        cookieManager.flush();
                    }
                }
            }
            
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    view.loadUrl(request.getUrl().toString());
                    return true;
                }
                
                @Override
                public void onPageFinished(WebView view, String url) {
                    super.onPageFinished(view, url);
                    if (isMmSso && !mmInjected && mmToken != null && !mmToken.isEmpty()) {
                        injectMmSession(view);
                    }
                    if (!storageInjected && injectStorageKey != null && !injectStorageKey.isEmpty()
                            && injectStorageValue != null && !injectStorageValue.isEmpty()) {
                        injectStorageSession(view);
                    }
                }

                @Override
                public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                    android.util.Log.e("WebViewActivity", "加载错误: " + errorCode + ", " + description);
                    Toast.makeText(WebViewActivity.this, "加载失败: " + description, Toast.LENGTH_LONG).show();
                }
            });
            
            webView.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onProgressChanged(WebView view, int newProgress) {
                    if (newProgress == 100) {
                        progressBar.setVisibility(View.GONE);
                    } else {
                        progressBar.setVisibility(View.VISIBLE);
                        progressBar.setProgress(newProgress);
                    }
                }
            });
            
            if (url != null && !url.isEmpty()) {
                android.util.Log.d("WebViewActivity", "开始加载: " + url);
                webView.loadUrl(url);
            } else {
                Toast.makeText(this, "URL 无效", Toast.LENGTH_SHORT).show();
                finish();
            }
        } catch (Exception e) {
            android.util.Log.e("WebViewActivity", "设置 WebView 失败", e);
            Toast.makeText(this, "初始化失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
    }
    
    private void injectStorageSession(WebView view) {
        try {
            storageInjected = true;
            String key = JSONObject.quote(injectStorageKey);
            String value = JSONObject.quote(injectStorageValue);
            String js = "(function(){try{localStorage.setItem(" + key + "," + value +
                    ");window.location.reload();}catch(e){}})();";
            view.evaluateJavascript(js, null);
        } catch (Exception e) {
            android.util.Log.e("WebViewActivity", "注入本地登录态失败", e);
        }
    }

    private void injectMmSession(WebView view) {
        try {
            mmInjected = true;
            String token = JSONObject.quote(mmToken);
            String user = JSONObject.quote(mmUser != null && !mmUser.isEmpty() ? mmUser : "{}");
            String js = "(function(){try{localStorage.setItem('mm_token'," + token +
                    ");localStorage.setItem('mm_user'," + user +
                    ");window.location.replace('/me');}catch(e){}})();";
            view.evaluateJavascript(js, null);
        } catch (Exception e) {
            android.util.Log.e("WebViewActivity", "注入 MM 登录态失败", e);
        }
    }

    private void closeWithMmCleanup() {
        if (!isMmSso || webView == null || mmCleared) {
            finish();
            return;
        }
        mmCleared = true;
        try {
            String js = "(function(){try{localStorage.removeItem('mm_token');localStorage.removeItem('mm_user');localStorage.removeItem('mm_accounts');}catch(e){}})();";
            webView.evaluateJavascript(js, value -> finish());
        } catch (Exception e) {
            finish();
        }
    }

    public static void clearMmWebStorage(Context context) {
        try {
            WebStorage.getInstance().deleteAllData();
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
            WebViewDatabase.getInstance(context).clearFormData();
        } catch (Exception e) {
            android.util.Log.e("WebViewActivity", "清理 MM Web 登录态失败", e);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (webView != null && webView.canGoBack()) {
                webView.goBack();
                return true;
            }
            if (isMmSso) {
                closeWithMmCleanup();
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }
    
    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}