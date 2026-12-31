package cn.zmvip.z888.ui.main;

import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import cn.zmvip.z888.BaseActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.FileProvider;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;

import com.bumptech.glide.Glide;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.api.ApiClient;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.AppVersion;
import cn.zmvip.z888.model.BoundAccount;
import cn.zmvip.z888.ui.add.AddAssetActivity;
import cn.zmvip.z888.ui.add.AddFragment;
import cn.zmvip.z888.ui.add.AddTransferActivity;
import cn.zmvip.z888.ui.login.LoginActivity;
import cn.zmvip.z888.ui.more.MoreFragment;
import cn.zmvip.z888.ui.profile.AboutActivity;
import cn.zmvip.z888.ui.profile.AccountBindingActivity;
import cn.zmvip.z888.ui.profile.DonateActivity;
import cn.zmvip.z888.ui.profile.FeedbackActivity;
import cn.zmvip.z888.ui.profile.OperationLogActivity;
import cn.zmvip.z888.ui.profile.ProfileActivity;
import cn.zmvip.z888.ui.profile.QRCodeActivity;
import cn.zmvip.z888.ui.profile.SettingsNewActivity;
import cn.zmvip.z888.ui.social.NotificationsActivity;
import cn.zmvip.z888.service.MessagePollingService;
import cn.zmvip.z888.utils.AccountSwitcher;
import cn.zmvip.z888.utils.CacheUtils;
import cn.zmvip.z888.utils.AvatarUrls;
import cn.zmvip.z888.utils.PreferenceManager;

public class MainActivity extends BaseActivity {
    
    private Toolbar toolbar;
    private DrawerLayout drawerLayout;
    private View drawerPanel;
    private ImageView drawerAvatar;
    private TextView drawerName;
    private TextView drawerAccount;
    private LinearLayout llDrawerAccounts;
    private TextView tvDrawerBind;
    private TextView drawerVersion;
    private LinearLayout llTabs;
    private TextView tvTabMine;
    private TextView tvTabHoldings;
    private TextView tvTabTrading;
    private LinearLayout llMoreTabs;
    private TextView tvTabFundManage;
    private TextView tvTabOutbound;
    private TextView tvTabStockNotes;
    private LinearLayout llAddTabs;
    private TextView tvTabAddAsset;
    private TextView tvTabAddTransfer;
    private TextView toolbarTitle;
    private View tvMmEntry;
    private ImageView ivAdd;
    private ImageView ivNotification;
    private View ivNotificationBadge;
    private int unreadCount = 0;
    private ImageView ivAccountAvatar;
    private static final int MAX_ACCOUNT_BINDINGS = 2;
    private BottomNavigationView bottomNavigation;
    private Fragment homeFragment;
    private MoreFragment moreFragment;
    private cn.zmvip.z888.ui.add.AddFragment addFragment;
    private Fragment currentFragment;
    private ViewPager2 homeViewPager;
    private int currentTabPosition = 0;
    private int currentMoreTabPosition = 0;
    private int currentAddTabPosition = 0;
    private long lastDrawerNavigationAt = 0;
    private float swipeStartX;
    private float swipeStartY;
    private boolean swipeConsuming = false;
    
    private AppVersion latestVersion;
    private long downloadId = -1;
    private DownloadManager downloadManager;
    private DownloadCompleteReceiver downloadReceiver;
    private ExecutorService executor;
    private File pendingApkFile;
    

    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            android.util.Log.d("MainActivity", "开始创建MainActivity...");
            setContentView(R.layout.activity_main);
            android.util.Log.d("MainActivity", "setContentView完成");
            
            if (!PreferenceManager.isLoggedIn()) {
                Intent loginIntent = new Intent(this, LoginActivity.class);
                loginIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(loginIntent);
                finish();
                return;
            }
            
            android.util.Log.d("MainActivity", "开始initViews...");
            initViews();
            currentAddTabPosition = PreferenceManager.getAddTab();
            if (currentAddTabPosition < 0 || currentAddTabPosition > 1) {
                currentAddTabPosition = 0;
            }
            currentTabPosition = homeTabPosition(PreferenceManager.getHomeTab());
            updateTabUI(currentTabPosition);
            android.util.Log.d("MainActivity", "initViews完成");
            
            android.util.Log.d("MainActivity", "开始setupFragments...");
            setupFragments();
            android.util.Log.d("MainActivity", "setupFragments完成");
            
            android.util.Log.d("MainActivity", "开始setupNavigation...");
            setupNavigation();
            android.util.Log.d("MainActivity", "setupNavigation完成");
            
            handleNotificationIntent(getIntent());
            
            // 初始化更新相关
            executor = Executors.newSingleThreadExecutor();
            downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            downloadReceiver = new DownloadCompleteReceiver();
            IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(downloadReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(downloadReceiver, filter);
            }
            
            // 启动时检查更新
            checkUpdate();
            refreshUnreadCount();

            android.util.Log.d("MainActivity", "MainActivity创建完成");
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "MainActivity创建异常", e);
            e.printStackTrace();
            // 即使出错也尽量显示界面
            try {
                if (homeFragment == null) {
                    homeFragment = new HomeFragment();
                    getSupportFragmentManager().beginTransaction()
                            .add(R.id.fragmentContainer, homeFragment)
                            .commit();
                }
            } catch (Exception e2) {
                android.util.Log.e("MainActivity", "恢复Fragment失败", e2);
            }
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        refreshToolbarAvatar();
        refreshUnreadCount();
    }

    private void refreshUnreadCount() {
        if (executor == null) {
            return;
        }
        executor.execute(() -> {
            try {
                ApiResponse<Integer> resp = ApiService.getUnreadCount();
                final int count = resp != null && resp.isSuccess() && resp.getData() != null ? resp.getData() : 0;
                runOnUiThread(() -> {
                    unreadCount = count;
                    updateNotificationBadge();
                });
            } catch (Exception ignored) {
            }
        });
    }

    private void updateNotificationBadge() {
        if (ivNotificationBadge == null) {
            return;
        }
        boolean show = unreadCount > 0
                && ivNotification != null
                && ivNotification.getVisibility() == View.VISIBLE;
        ivNotificationBadge.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void navigateFromDrawer(Intent intent) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastDrawerNavigationAt < 700) {
            return;
        }
        lastDrawerNavigationAt = now;
        // 保持抽屉打开，页面返回后直接回到左侧菜单，避免关闭/重开造成二次闪烁
        startActivity(intent);
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleNotificationIntent(intent);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void refreshToolbarAvatar() {
        if (ivAccountAvatar != null) {
            applyAvatar(ivAccountAvatar, PreferenceManager.getAvatar(), dp(7));
        }
        if (drawerAvatar != null) {
            applyAvatar(drawerAvatar, PreferenceManager.getAvatar(), 0);
        }
        if (drawerName != null) {
            String realName = PreferenceManager.getRealName();
            String username = PreferenceManager.getUsername();
            String display = !TextUtils.isEmpty(realName) ? realName
                    : (!TextUtils.isEmpty(username) ? username : "用户");
            drawerName.setText(display);
        }
        if (drawerAccount != null) {
            String username = PreferenceManager.getUsername();
            int uid = PreferenceManager.getUserId();
            StringBuilder sb = new StringBuilder();
            if (uid > 0) {
                sb.append("UID ").append(uid);
            }
            if (!TextUtils.isEmpty(username)) {
                if (sb.length() > 0) {
                    sb.append(" · ");
                }
                sb.append("@").append(username);
            }
            drawerAccount.setText(sb.toString());
        }
        if (drawerVersion != null) {
            try {
                String version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
                drawerVersion.setText("MM股票复盘 v" + version);
            } catch (Exception ignored) {
            }
        }
    }

    private void applyAvatar(ImageView view, String avatar, int emptyPadding) {
        String url = AvatarUrls.resolve(avatar);
        if (TextUtils.isEmpty(url)) {
            view.setPadding(emptyPadding, emptyPadding, emptyPadding, emptyPadding);
            view.setImageTintList(ColorStateList.valueOf(Color.WHITE));
            view.setImageResource(R.drawable.ic_profile);
            return;
        }
        view.setPadding(0, 0, 0, 0);
        view.setImageTintList(null);
        Glide.with(this)
                .load(url)
                .placeholder(R.drawable.ic_profile)
                .error(R.drawable.ic_profile)
                .circleCrop()
                .into(view);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                swipeStartX = ev.getX();
                swipeStartY = ev.getY();
                swipeConsuming = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (swipeConsuming) {
                    return true;
                }
                float dx = ev.getX() - swipeStartX;
                float dy = ev.getY() - swipeStartY;
                int slop = ViewConfiguration.get(this).getScaledTouchSlop() * 2;
                boolean horizontal = Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.5f;
                if (horizontal) {
                    int width = getResources().getDisplayMetrics().widthPixels;
                    boolean drawerClosed = drawerLayout != null && drawerPanel != null
                            && !drawerLayout.isDrawerOpen(drawerPanel);
                    if (drawerClosed && swipeStartX < width / 4f && dx > 0) {
                        openDrawer();
                        swipeConsuming = true;
                        return true;
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (swipeConsuming) {
                    swipeConsuming = false;
                    return true;
                }
                break;
        }
        return super.dispatchTouchEvent(ev);
    }

    private void openDrawer() {
        if (drawerLayout != null && drawerPanel != null) {
            drawerLayout.openDrawer(drawerPanel);
        }
    }

    private void closeDrawer() {
        if (drawerLayout != null && drawerPanel != null && drawerLayout.isDrawerOpen(drawerPanel)) {
            drawerLayout.closeDrawer(drawerPanel);
        }
    }

    private void refreshDrawer() {
        refreshToolbarAvatar();
        View drawerAdmin = findViewById(R.id.drawerAdmin);
        if (drawerAdmin != null) {
            drawerAdmin.setVisibility(PreferenceManager.isAdmin() ? View.VISIBLE : View.GONE);
        }
        renderDrawerAccounts(parseBoundAccounts(PreferenceManager.getAccountBindings()));
        loadAccountBindings();
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("退出登录")
                .setMessage("确定要退出登录吗？")
                .setPositiveButton("退出", (dialog, which) -> logout())
                .setNegativeButton("取消", null)
                .show();
    }

    private void logout() {
        final int userId = PreferenceManager.getUserId();
        Toast.makeText(this, "正在退出…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                ApiService.logout();
            } catch (Exception e) {
                e.printStackTrace();
            }
            ApiClient.clearCookies();
            cn.zmvip.z888.ui.main.WebViewActivity.clearMmWebStorage(this);
            stopService(new Intent(this, MessagePollingService.class));
            PreferenceManager.markAccountLoggedOut(userId);
            runOnUiThread(() -> {
                PreferenceManager.clearUserData();
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            });
        }).start();
    }

    private void renderDrawerAccounts(List<BoundAccount> accounts) {
        if (llDrawerAccounts == null) {
            return;
        }
        llDrawerAccounts.removeAllViews();
        int currentUid = PreferenceManager.getUserId();
        for (BoundAccount account : accounts) {
            View item = LayoutInflater.from(this).inflate(R.layout.item_drawer_account, llDrawerAccounts, false);
            ImageView avatar = item.findViewById(R.id.ivAvatar);
            TextView name = item.findViewById(R.id.tvName);
            TextView sub = item.findViewById(R.id.tvSub);
            TextView current = item.findViewById(R.id.tvCurrent);
            name.setText(account.displayName());
            sub.setText("UID " + account.getUid());
            loadAccountAvatar(avatar, account.getAvatar());
            current.setVisibility(account.getUid() == currentUid ? View.VISIBLE : View.GONE);
            item.setOnClickListener(v -> {
                closeDrawer();
                if (account.getUid() == currentUid) {
                    return;
                }
                AccountSwitcher.switchAccount(this, account.getUid(), account.getUsername());
            });
            llDrawerAccounts.addView(item);
        }
        if (accounts.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("暂无绑定账号，可在下方绑定");
            empty.setTextColor(getResources().getColor(R.color.text_secondary));
            empty.setTextSize(12);
            int pad = dp(16);
            empty.setPadding(pad, pad / 2, pad, pad / 2);
            llDrawerAccounts.addView(empty);
        }
        if (tvDrawerBind != null) {
            tvDrawerBind.setVisibility(accounts.size() < MAX_ACCOUNT_BINDINGS ? View.VISIBLE : View.GONE);
        }
    }

    private void loadAccountAvatar(ImageView view, String avatar) {
        String url = AvatarUrls.resolve(avatar);
        if (TextUtils.isEmpty(url)) {
            view.setImageTintList(ColorStateList.valueOf(Color.WHITE));
            view.setImageResource(R.drawable.ic_profile);
            return;
        }
        view.setImageTintList(null);
        Glide.with(this)
                .load(url)
                .placeholder(R.drawable.ic_profile)
                .error(R.drawable.ic_profile)
                .circleCrop()
                .into(view);
    }

    private void loadAccountBindings() {
        new Thread(() -> {
            try {
                ApiResponse<List<BoundAccount>> response = ApiService.getAccountBindings();
                if (response != null && response.isSuccess() && response.getData() != null) {
                    final List<BoundAccount> data = response.getData();
                    PreferenceManager.setAccountBindings(boundAccountsToJson(data));
                    runOnUiThread(() -> {
                        if (drawerLayout != null && drawerPanel != null
                                && drawerLayout.isDrawerOpen(drawerPanel)) {
                            renderDrawerAccounts(data);
                        }
                    });
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    private List<BoundAccount> parseBoundAccounts(String json) {
        List<BoundAccount> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(TextUtils.isEmpty(json) ? "[]" : json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                BoundAccount account = new BoundAccount();
                account.setUid(item.optInt("uid"));
                account.setUsername(item.optString("username"));
                account.setNickname(item.optString("nickname"));
                account.setAvatar(item.optString("avatar"));
                if (account.getUid() > 0) {
                    result.add(account);
                }
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    private String boundAccountsToJson(List<BoundAccount> accounts) {
        JSONArray array = new JSONArray();
        for (BoundAccount account : accounts) {
            JSONObject item = new JSONObject();
            try {
                item.put("uid", account.getUid());
                item.put("username", account.getUsername() == null ? "" : account.getUsername());
                item.put("nickname", account.getNickname() == null ? "" : account.getNickname());
                item.put("avatar", account.getAvatar() == null ? "" : account.getAvatar());
            } catch (Exception ignored) {
            }
            array.put(item);
        }
        return array.toString();
    }

    private void showBindAccountDialog(final List<BoundAccount> currentBindings) {
        int currentUid = PreferenceManager.getUserId();
        Set<Integer> boundUids = new HashSet<>();
        for (BoundAccount account : currentBindings) {
            boundUids.add(account.getUid());
        }

        final List<JSONObject> candidates = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        JSONArray savedAccounts = PreferenceManager.getAccountList();
        for (int i = 0; i < savedAccounts.length(); i++) {
            JSONObject account = savedAccounts.optJSONObject(i);
            if (account == null) {
                continue;
            }
            int uid = account.optInt("user_id");
            if (uid <= 0 || uid == currentUid || boundUids.contains(uid)) {
                continue;
            }
            String username = account.optString("username");
            candidates.add(account);
            names.add(TextUtils.isEmpty(username) ? String.valueOf(uid) : username + " (" + uid + ")");
        }

        if (candidates.isEmpty()) {
            Toast.makeText(this, "没有可绑定的账号，请先在本机登录其他账号", Toast.LENGTH_LONG).show();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle("选择要绑定的账号")
                .setItems(names.toArray(new String[0]), (dialog, which) -> bindAccount(candidates.get(which)))
                .setNegativeButton("取消", null)
                .show();
    }

    private void bindAccount(JSONObject account) {
        final int uid = account.optInt("user_id");
        final String username = account.optString("username");
        if (uid <= 0) {
            return;
        }
        Toast.makeText(this, "正在绑定…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                ApiResponse<Object> response = ApiService.bindAccount(uid);
                boolean success = response != null && response.isSuccess();
                String message = response != null && !TextUtils.isEmpty(response.getMessage())
                        ? response.getMessage() : (success ? "绑定成功" : "绑定失败");
                runOnUiThread(() -> {
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                    if (success) {
                        refreshDrawer();
                    }
                });
            } catch (Exception e) {
                String message = e.getMessage();
                runOnUiThread(() -> Toast.makeText(MainActivity.this,
                        TextUtils.isEmpty(message) ? "绑定失败" : "绑定失败: " + message,
                        Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void handleNotificationIntent(Intent intent) {
        try {
            if (intent != null && intent.getBooleanExtra("open_notifications", false)) {
                startActivity(new Intent(this, NotificationsActivity.class));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void initViews() {
        try {
            toolbar = findViewById(R.id.toolbar);
            drawerLayout = findViewById(R.id.drawerLayout);
            drawerPanel = findViewById(R.id.drawerPanel);
            drawerAvatar = findViewById(R.id.drawerAvatar);
            drawerName = findViewById(R.id.drawerName);
            drawerAccount = findViewById(R.id.drawerAccount);
            llDrawerAccounts = findViewById(R.id.llDrawerAccounts);
            tvDrawerBind = findViewById(R.id.tvDrawerBind);
            drawerVersion = findViewById(R.id.drawerVersion);
            llTabs = findViewById(R.id.llTabs);
            tvTabMine = findViewById(R.id.tvTabMine);
            tvTabHoldings = findViewById(R.id.tvTabHoldings);
            tvTabTrading = findViewById(R.id.tvTabTrading);
            llMoreTabs = findViewById(R.id.llMoreTabs);
            tvTabFundManage = findViewById(R.id.tvTabFundManage);
            tvTabOutbound = findViewById(R.id.tvTabOutbound);
            tvTabStockNotes = findViewById(R.id.tvTabStockNotes);
            llAddTabs = findViewById(R.id.llAddTabs);
            tvTabAddAsset = findViewById(R.id.tvTabAddAsset);
            tvTabAddTransfer = findViewById(R.id.tvTabAddTransfer);
            toolbarTitle = findViewById(R.id.toolbarTitle);
            tvMmEntry = findViewById(R.id.tvMmEntry);
            ivAdd = findViewById(R.id.ivAdd);
            ivNotification = findViewById(R.id.ivNotification);
            ivNotificationBadge = findViewById(R.id.ivNotificationBadge);
            ivAccountAvatar = findViewById(R.id.ivAccountAvatar);
            bottomNavigation = findViewById(R.id.bottomNavigation);

            if (ivAccountAvatar != null) {
                ivAccountAvatar.setOnClickListener(v -> openDrawer());
            }

            if (ivNotification != null) {
                ivNotification.setOnClickListener(v ->
                        startActivity(new Intent(this, NotificationsActivity.class)));
            }

            if (drawerLayout != null) {
                drawerLayout.setScrimColor(0x99000000);
                drawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
                    @Override
                    public void onDrawerOpened(View drawerView) {
                        refreshDrawer();
                    }
                });
            }

            View drawerHeader = findViewById(R.id.drawerHeader);
            if (drawerHeader != null) {
                drawerHeader.setOnClickListener(v ->
                        navigateFromDrawer(new Intent(this, ProfileActivity.class)));
            }

            if (tvDrawerBind != null) {
                tvDrawerBind.setOnClickListener(v ->
                        showBindAccountDialog(parseBoundAccounts(PreferenceManager.getAccountBindings())));
            }

            View drawerProfile = findViewById(R.id.drawerProfile);
            if (drawerProfile != null) {
                drawerProfile.setOnClickListener(v ->
                        navigateFromDrawer(new Intent(this, ProfileActivity.class)));
            }

            View drawerQrCode = findViewById(R.id.drawerQrCode);
            if (drawerQrCode != null) {
                drawerQrCode.setOnClickListener(v ->
                        navigateFromDrawer(new Intent(this, QRCodeActivity.class)));
            }

            View drawerFeedback = findViewById(R.id.drawerFeedback);
            if (drawerFeedback != null) {
                drawerFeedback.setOnClickListener(v ->
                        navigateFromDrawer(new Intent(this, FeedbackActivity.class)));
            }

            View drawerOperationLog = findViewById(R.id.drawerOperationLog);
            if (drawerOperationLog != null) {
                drawerOperationLog.setOnClickListener(v ->
                        navigateFromDrawer(new Intent(this, OperationLogActivity.class)));
            }

            View drawerClearCache = findViewById(R.id.drawerClearCache);
            if (drawerClearCache != null) {
                drawerClearCache.setOnClickListener(v -> {
                    closeDrawer();
                    try {
                        String cacheSize = CacheUtils.getTotalCacheSize();
                        new MaterialAlertDialogBuilder(this)
                                .setTitle("清理缓存")
                                .setMessage("当前缓存 " + cacheSize + "，确定清理吗？")
                                .setPositiveButton("清理", (dialog, which) -> {
                                    CacheUtils.clearAllCache();
                                    Toast.makeText(this, "缓存已清理", Toast.LENGTH_SHORT).show();
                                })
                                .setNegativeButton("取消", null)
                                .show();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }

            View drawerDonate = findViewById(R.id.drawerDonate);
            if (drawerDonate != null) {
                drawerDonate.setOnClickListener(v ->
                        navigateFromDrawer(new Intent(this, DonateActivity.class)));
            }

            View drawerAdmin = findViewById(R.id.drawerAdmin);
            if (drawerAdmin != null) {
                drawerAdmin.setVisibility(PreferenceManager.isAdmin() ? View.VISIBLE : View.GONE);
                drawerAdmin.setOnClickListener(v -> {
                    Intent intent = new Intent(this, cn.zmvip.z888.ui.main.WebViewActivity.class);
                    intent.putExtra("url", "https://888.zmvip.cn/admin");
                    intent.putExtra("title", "管理后台");
                    intent.putExtra("inject_storage_key", "mm888_token");
                    intent.putExtra("inject_storage_value", PreferenceManager.getToken());
                    navigateFromDrawer(intent);
                });
            }

            View drawerLogout = findViewById(R.id.drawerLogout);
            if (drawerLogout != null) {
                drawerLogout.setOnClickListener(v -> {
                    closeDrawer();
                    confirmLogout();
                });
            }

            View drawerAccountSettings = findViewById(R.id.drawerAccountSettings);
            if (drawerAccountSettings != null) {
                drawerAccountSettings.setOnClickListener(v ->
                        navigateFromDrawer(new Intent(this, AccountBindingActivity.class)));
            }

            View drawerSettings = findViewById(R.id.drawerSettings);
            if (drawerSettings != null) {
                drawerSettings.setOnClickListener(v ->
                        navigateFromDrawer(new Intent(this, SettingsNewActivity.class)));
            }

            View drawerAbout = findViewById(R.id.drawerAbout);
            if (drawerAbout != null) {
                drawerAbout.setOnClickListener(v ->
                        navigateFromDrawer(new Intent(this, AboutActivity.class)));
            }
            
            if (toolbar != null) {
                setSupportActionBar(toolbar);
                if (getSupportActionBar() != null) {
                    getSupportActionBar().setDisplayShowTitleEnabled(false);
                }
            }
            
            if (ivAdd != null) {
                ivAdd.setOnClickListener(v -> showAddMenu());
            }
            
            if (tvMmEntry != null) {
                tvMmEntry.setOnClickListener(v -> openMmCenter());
            }
            
            if (tvTabMine != null) {
                tvTabMine.setOnClickListener(v -> switchTab(0));
            }
            
            if (tvTabHoldings != null) {
                tvTabHoldings.setOnClickListener(v -> switchTab(1));
            }

            if (tvTabTrading != null) {
                tvTabTrading.setOnClickListener(v -> switchTab(2));
            }

            if (tvTabFundManage != null) {
                tvTabFundManage.setOnClickListener(v -> switchMoreTopTab(0));
            }

            if (tvTabOutbound != null) {
                tvTabOutbound.setOnClickListener(v -> switchMoreTopTab(1));
            }

            if (tvTabStockNotes != null) {
                tvTabStockNotes.setOnClickListener(v -> switchMoreTopTab(2));
            }
            
            if (tvTabAddAsset != null) {
                tvTabAddAsset.setOnClickListener(v -> switchAddTab(0));
            }
            
            if (tvTabAddTransfer != null) {
                tvTabAddTransfer.setOnClickListener(v -> switchAddTab(1));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void openMmCenter() {
        cn.zmvip.z888.ui.profile.MmCenter.open(this, "MM 用户中心");
    }
    
    private void showAddMenu() {
        PopupMenu popup = new PopupMenu(this, ivAdd);
        popup.getMenu().add(0, 1, 0, "添加资产资金记录");
        popup.getMenu().add(0, 2, 1, "添加投资/转让记录");
        
        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();
            if (itemId == 1) {
                bottomNavigation.setSelectedItemId(R.id.nav_add);
            } else if (itemId == 2) {
                bottomNavigation.setSelectedItemId(R.id.nav_add);
            }
            return true;
        });
        
        popup.show();
    }
    
    private void switchTab(int position) {
        if (homeViewPager != null) {
            homeViewPager.setCurrentItem(position, true);
        }
        currentTabPosition = position;
        updateTabUI(position);
        if (position == 1 && homeFragment instanceof HomeFragment) {
            ((HomeFragment) homeFragment).refreshHoldings();
        }
        
        String selectedTab = "mine";
        if (position == 1) {
            selectedTab = "holdings";
        } else if (position == 2) {
            selectedTab = "trading";
        }
        PreferenceManager.setHomeTab(selectedTab);
    }

    private void switchMoreTopTab(int position) {
        currentMoreTabPosition = position;
        updateMoreTabUI(position);
        PreferenceManager.setMoreTopTab(position == 1 ? "outbound" : (position == 2 ? "notes" : "fund"));
        if (moreFragment != null) {
            moreFragment.switchTopTab(position);
        }
    }
    
    private void switchAddTab(int position) {
        currentAddTabPosition = position;
        updateAddTabUI(position);
        PreferenceManager.setAddTab(position);

        if (addFragment != null) {
            addFragment.switchTab(position);
        }
    }
    
    private int homeTabPosition(String homeTab) {
        if ("holdings".equals(homeTab)) {
            return 1;
        }
        if ("trading".equals(homeTab) || "fund".equals(homeTab)) {
            return 2;
        }
        return 0;
    }

    private String homeTabName(int position) {
        if (position == 1) {
            return "holdings";
        }
        if (position == 2) {
            return "trading";
        }
        return "mine";
    }

    private void updateTabUI(int position) {
        if (tvTabMine != null) {
            tvTabMine.setAlpha(position == 0 ? 1.0f : 0.6f);
            tvTabMine.setTextColor(getResources().getColor(R.color.white));
        }
        if (tvTabHoldings != null) {
            tvTabHoldings.setAlpha(position == 1 ? 1.0f : 0.6f);
            tvTabHoldings.setTextColor(getResources().getColor(R.color.white));
        }
        if (tvTabTrading != null) {
            tvTabTrading.setAlpha(position == 2 ? 1.0f : 0.6f);
            tvTabTrading.setTextColor(getResources().getColor(R.color.white));
        }
    }

    private void updateMoreTabUI(int position) {
        if (tvTabFundManage != null) {
            tvTabFundManage.setAlpha(position == 0 ? 1.0f : 0.6f);
            tvTabFundManage.setTextColor(getResources().getColor(R.color.white));
        }
        if (tvTabOutbound != null) {
            tvTabOutbound.setAlpha(position == 1 ? 1.0f : 0.6f);
            tvTabOutbound.setTextColor(getResources().getColor(R.color.white));
        }
        if (tvTabStockNotes != null) {
            tvTabStockNotes.setAlpha(position == 2 ? 1.0f : 0.6f);
            tvTabStockNotes.setTextColor(getResources().getColor(R.color.white));
        }
    }
    
    private void updateAddTabUI(int position) {
        if (tvTabAddAsset != null) {
            tvTabAddAsset.setAlpha(position == 0 ? 1.0f : 0.6f);
            tvTabAddAsset.setTextColor(position == 0 ? getResources().getColor(R.color.white) : getResources().getColor(R.color.white));
        }
        if (tvTabAddTransfer != null) {
            tvTabAddTransfer.setAlpha(position == 1 ? 1.0f : 0.6f);
            tvTabAddTransfer.setTextColor(position == 1 ? getResources().getColor(R.color.white) : getResources().getColor(R.color.white));
        }
    }
    
    private void setupFragments() {
        try {
            android.util.Log.d("MainActivity", "开始创建Fragment实例...");
            homeFragment = new HomeFragment();
            moreFragment = new MoreFragment();
            addFragment = new cn.zmvip.z888.ui.add.AddFragment();
            android.util.Log.d("MainActivity", "Fragment实例创建完成");

            String savedMoreTab = PreferenceManager.getMoreTopTab();
            currentMoreTabPosition = "outbound".equals(savedMoreTab) ? 1 : ("notes".equals(savedMoreTab) ? 2 : 0);
            moreFragment.setOnTopTabChangedListener(position -> {
                currentMoreTabPosition = position;
                updateMoreTabUI(position);
                PreferenceManager.setMoreTopTab(position == 1 ? "outbound" : (position == 2 ? "notes" : "fund"));
            });

            try {
                ((HomeFragment) homeFragment).setOnViewPagerReadyListener(viewPager -> {
                    try {
                        android.util.Log.d("MainActivity", "ViewPager准备就绪");
                        homeViewPager = viewPager;
                        homeViewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
                            @Override
                            public void onPageSelected(int position) {
                                try {
                                    currentTabPosition = position;
                                    updateTabUI(position);
                                    if (position == 1 && homeFragment instanceof HomeFragment) {
                                        ((HomeFragment) homeFragment).refreshHoldings();
                                    } else if (position == 2 && homeFragment instanceof HomeFragment) {
                                        ((HomeFragment) homeFragment).refreshTrading();
                                    }
                                    String selectedTab = "mine";
                                    if (position == 1) {
                                        selectedTab = "holdings";
                                    } else if (position == 2) {
                                        selectedTab = "trading";
                                    }
                                    PreferenceManager.setHomeTab(selectedTab);
                                } catch (Exception e) {
                                    android.util.Log.e("MainActivity", "页面切换异常", e);
                                }
                            }
                        });
                        
                        int initialPosition = homeTabPosition(PreferenceManager.getHomeTab());
                        currentTabPosition = initialPosition;
                        homeViewPager.setCurrentItem(initialPosition, false);
                        updateTabUI(initialPosition);
                        PreferenceManager.setHomeTab(homeTabName(initialPosition));
                    } catch (Exception e) {
                        android.util.Log.e("MainActivity", "ViewPager设置异常", e);
                    }
                });
            } catch (Exception e) {
                android.util.Log.e("MainActivity", "设置ViewPager监听异常", e);
            }
            
            android.util.Log.d("MainActivity", "开始添加Fragment到容器...");
            getSupportFragmentManager().beginTransaction()
                    .add(R.id.fragmentContainer, homeFragment)
                    .commit();
            currentFragment = homeFragment;
            
            updateToolbarForFragment(homeFragment);
            android.util.Log.d("MainActivity", "setupFragments完成");
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "setupFragments异常", e);
            e.printStackTrace();
            // 尝试最小化初始化
            try {
                if (homeFragment == null) {
                    homeFragment = new HomeFragment();
                }
                getSupportFragmentManager().beginTransaction()
                        .add(R.id.fragmentContainer, homeFragment)
                        .commit();
                currentFragment = homeFragment;
            } catch (Exception e2) {
                android.util.Log.e("MainActivity", "最小化初始化失败", e2);
            }
        }
    }
    
    private void setupNavigation() {
        try {
            if (bottomNavigation != null) {
                bottomNavigation.setOnItemSelectedListener(item -> {
                    Fragment selectedFragment = null;
                    int itemId = item.getItemId();
                    String navKey = null;

                    if (itemId == R.id.nav_home) {
                        selectedFragment = homeFragment;
                        navKey = "home";
                    } else if (itemId == R.id.nav_more) {
                        selectedFragment = moreFragment;
                        navKey = "more";
                    } else if (itemId == R.id.nav_add) {
                        selectedFragment = addFragment;
                        navKey = "add";
                    }

                    if (selectedFragment == null) {
                        return false;
                    }
                    if (navKey != null) {
                        PreferenceManager.setMainNav(navKey);
                    }
                    if (selectedFragment != currentFragment) {
                        switchFragment(currentFragment, selectedFragment);
                        currentFragment = selectedFragment;
                        updateToolbarForFragment(selectedFragment);
                        if (selectedFragment == addFragment && addFragment != null) {
                            addFragment.switchTab(currentAddTabPosition);
                        }
                        if (selectedFragment == moreFragment && moreFragment != null) {
                            moreFragment.switchTopTab(currentMoreTabPosition);
                        }
                        if (selectedFragment == homeFragment && homeFragment instanceof HomeFragment) {
                            if (currentTabPosition == 1) {
                                ((HomeFragment) homeFragment).refreshHoldings();
                            } else if (currentTabPosition == 2) {
                                ((HomeFragment) homeFragment).refreshTrading();
                            }
                        }
                        return true;
                    }

                    return false;
                });

                String savedNav = PreferenceManager.getMainNav();
                int restoredItem = R.id.nav_home;
                if ("more".equals(savedNav)) {
                    restoredItem = R.id.nav_more;
                } else if ("add".equals(savedNav)) {
                    restoredItem = R.id.nav_add;
                }
                if (restoredItem != R.id.nav_home) {
                    bottomNavigation.setSelectedItemId(restoredItem);
                    if (restoredItem == R.id.nav_add && addFragment != null) {
                        addFragment.switchTab(currentAddTabPosition);
                    }
                }
                
                bottomNavigation.setOnItemReselectedListener(item -> {
                    int itemId = item.getItemId();
                    // 当再次点击已选中的项时，刷新数据
                    if (itemId == R.id.nav_home && currentFragment instanceof HomeFragment) {
                        ((HomeFragment) currentFragment).refreshData();
                        Toast.makeText(this, "已刷新数据", Toast.LENGTH_SHORT).show();
                    } else if (itemId == R.id.nav_more && currentFragment instanceof MoreFragment) {
                        ((MoreFragment) currentFragment).refreshData();
                        Toast.makeText(this, "已刷新数据", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void updateToolbarForFragment(Fragment fragment) {
        if (llTabs == null || llAddTabs == null || llMoreTabs == null
                || toolbarTitle == null || tvMmEntry == null || ivAdd == null) return;

        llTabs.setVisibility(View.GONE);
        llMoreTabs.setVisibility(View.GONE);
        llAddTabs.setVisibility(View.GONE);
        toolbarTitle.setVisibility(View.GONE);
        tvMmEntry.setVisibility(View.GONE);
        ivAdd.setVisibility(View.GONE);
        if (ivNotification != null) {
            ivNotification.setVisibility(View.GONE);
        }

        if (fragment == homeFragment) {
            llTabs.setVisibility(View.VISIBLE);
            ivAdd.setVisibility(View.VISIBLE);
            if (ivNotification != null) {
                ivNotification.setVisibility(View.VISIBLE);
            }
            updateTabUI(currentTabPosition);
        } else if (fragment == addFragment) {
            llAddTabs.setVisibility(View.VISIBLE);
            updateAddTabUI(currentAddTabPosition);
        } else if (fragment == moreFragment) {
            llMoreTabs.setVisibility(View.VISIBLE);
            updateMoreTabUI(currentMoreTabPosition);
        }
        updateNotificationBadge();
    }
    
    private void switchFragment(Fragment from, Fragment to) {
        if (to.isAdded()) {
            getSupportFragmentManager().beginTransaction()
                    .hide(from)
                    .show(to)
                    .commit();
        } else {
            getSupportFragmentManager().beginTransaction()
                    .hide(from)
                    .add(R.id.fragmentContainer, to)
                    .commit();
        }
    }
    
    public void selectNavigationItem(int itemId) {
        bottomNavigation.setSelectedItemId(itemId);
    }
    
    @Override
    public void onBackPressed() {
        if (drawerLayout != null && drawerPanel != null
                && drawerLayout.isDrawerOpen(drawerPanel)) {
            drawerLayout.closeDrawer(drawerPanel);
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("退出应用")
                .setMessage("确定要退出应用吗？")
                .setPositiveButton("退出", (dialog, which) -> finish())
                .setNegativeButton("取消", null)
                .show();
    }
    
    @Override
    protected void onPause() {
        try {
            PreferenceManager.setHomeTab(homeTabName(currentTabPosition));
            PreferenceManager.setAddTab(currentAddTabPosition);
            PreferenceManager.setMoreTopTab(currentMoreTabPosition == 1 ? "outbound" : (currentMoreTabPosition == 2 ? "notes" : "fund"));
        } catch (Exception e) {
            e.printStackTrace();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // 不再停止消息轮询服务，让服务继续在后台运行
        // 用户退出应用时服务仍然可以接收新消息通知
        
        if (downloadReceiver != null) {
            try {
                unregisterReceiver(downloadReceiver);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if (executor != null) {
            executor.shutdown();
        }
    }
    
    private void checkUpdate() {
        executor.execute(() -> {
            try {
                android.util.Log.d("MainActivity", "开始检查更新...");
                ApiResponse<AppVersion> response = ApiService.getAppInfo();
                
                android.util.Log.d("MainActivity", "更新检查响应: " + (response != null ? "code=" + response.getCode() + ", message=" + response.getMessage() : "null"));
                
                if (response != null && response.isSuccess() && response.getData() != null) {
                    latestVersion = response.getData();
                    android.util.Log.d("MainActivity", "最新版本信息: version=" + latestVersion.getVersion() + 
                        ", versionCode=" + latestVersion.getVersionCode() + 
                        ", forceUpdate=" + latestVersion.getForceUpdate());
                    handleUpdateCheck(latestVersion);
                }
            } catch (Exception e) {
                android.util.Log.e("MainActivity", "检查更新异常", e);
                e.printStackTrace();
            }
        });
    }
    
    private void handleUpdateCheck(AppVersion version) {
        try {
            if (version == null) {
                android.util.Log.d("MainActivity", "版本信息为空");
                return;
            }
            
            String currentVersionName = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            String serverVersionStr = version.getVersion() != null ? version.getVersion() : "";
            
            android.util.Log.d("MainActivity", "当前版本: " + currentVersionName + ", 服务器版本: " + serverVersionStr);
            android.util.Log.d("MainActivity", "是否需要更新: " + isNewerVersion(currentVersionName, serverVersionStr));
            android.util.Log.d("MainActivity", "该版本是否被忽略: " + cn.zmvip.z888.utils.PreferenceManager.isVersionIgnored(serverVersionStr));
            
            if (isNewerVersion(currentVersionName, serverVersionStr)) {
                if (version.getForceUpdate() == 1) {
                    android.util.Log.d("MainActivity", "显示强制更新对话框");
                    runOnUiThread(() -> showForceUpdateDialog(version));
                } else {
                    if (!cn.zmvip.z888.utils.PreferenceManager.isVersionIgnored(serverVersionStr)) {
                        android.util.Log.d("MainActivity", "显示普通更新对话框");
                        runOnUiThread(() -> showNormalUpdateDialog(version));
                    } else {
                        android.util.Log.d("MainActivity", "该版本已被用户忽略，不显示更新对话框");
                    }
                }
            }
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "处理更新检查异常", e);
            e.printStackTrace();
        }
    }
    
    private boolean isNewerVersion(String currentVersion, String serverVersion) {
        try {
            String[] currentParts = currentVersion.split("\\.");
            String[] serverParts = serverVersion.split("\\.");
            
            int major1 = currentParts.length > 0 ? Integer.parseInt(currentParts[0]) : 0;
            int minor1 = currentParts.length > 1 ? Integer.parseInt(currentParts[1]) : 0;
            int patch1 = currentParts.length > 2 ? Integer.parseInt(currentParts[2]) : 0;
            
            int major2 = serverParts.length > 0 ? Integer.parseInt(serverParts[0]) : 0;
            int minor2 = serverParts.length > 1 ? Integer.parseInt(serverParts[1]) : 0;
            int patch2 = serverParts.length > 2 ? Integer.parseInt(serverParts[2]) : 0;
            
            if (major2 > major1) return true;
            if (major2 == major1 && minor2 > minor1) return true;
            if (major2 == major1 && minor2 == minor1 && patch2 > patch1) return true;
            
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }
    
    private String sizeLine(AppVersion version) {
        long size = version != null ? version.getFileSize() : 0;
        if (size <= 0) {
            return "";
        }
        return String.format(java.util.Locale.CHINA, "\n安装包大小：%.2f MB", size / 1024.0 / 1024.0);
    }

    private void showNormalUpdateDialog(AppVersion version) {
        new AlertDialog.Builder(this)
                .setTitle("发现新版本")
                .setMessage("版本 " + version.getVersion() + sizeLine(version) + "\n\n" + version.getUpdateContent())
                .setCancelable(true)
                .setPositiveButton("立即更新", (dialog, which) -> downloadUpdate())
                .setNegativeButton("以后再说", (dialog, which) -> {
                    cn.zmvip.z888.utils.PreferenceManager.setIgnoredVersion(version.getVersion());
                    android.util.Log.d("MainActivity", "用户选择忽略该版本: " + version.getVersion());
                })
                .show();
    }
    
    private void showForceUpdateDialog(AppVersion version) {
        new AlertDialog.Builder(this)
                .setTitle("发现新版本")
                .setMessage("版本 " + version.getVersion() + sizeLine(version) + "\n\n" + version.getUpdateContent())
                .setCancelable(false)
                .setPositiveButton("立即更新", (dialog, which) -> downloadUpdate())
                .show();
    }
    
    private void downloadUpdate() {
        if (latestVersion == null) {
            Toast.makeText(this, "请先检查更新", Toast.LENGTH_SHORT).show();
            return;
        }
        
        startDownload();
    }
    
    private void startDownload() {
        String downloadUrl = ApiConfig.BASE_URL + ApiConfig.API_DOWNLOAD_APP;
        if (latestVersion != null && latestVersion.getFilePath() != null && !latestVersion.getFilePath().isEmpty()) {
            String path = latestVersion.getFilePath();
            downloadUrl = path.startsWith("http") ? path : ApiConfig.BASE_URL + path;
        } else if (latestVersion != null && latestVersion.getId() > 0) {
            downloadUrl += "?id=" + latestVersion.getId();
        }
        android.util.Log.d("MainActivity", "开始下载，URL: " + downloadUrl);
        
        File apkFile = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "zmvip_app_update.apk");
        if (apkFile.exists()) {
            apkFile.delete();
        }
        
        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(downloadUrl));
        request.setTitle("下载更新");
        request.setDescription("正在下载新版本...");
        request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "zmvip_app_update.apk");
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        request.setMimeType("application/vnd.android.package-archive");
        request.setAllowedOverMetered(true);
        request.setAllowedOverRoaming(true);
        
        try {
            downloadId = downloadManager.enqueue(request);
            Toast.makeText(this, "开始下载", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "下载失败", e);
            Toast.makeText(this, "下载失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void installApk(File apkFile) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            Uri apkUri;
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                apkUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", apkFile);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } else {
                apkUri = Uri.fromFile(apkFile);
            }
            
            intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            android.util.Log.e("MainActivity", "安装失败", e);
            Toast.makeText(this, "安装失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private class DownloadCompleteReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
            
            if (id == downloadId) {
                DownloadManager.Query query = new DownloadManager.Query();
                query.setFilterById(downloadId);
                android.database.Cursor cursor = downloadManager.query(query);
                
                if (cursor != null && cursor.moveToFirst()) {
                    int statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                    int status = cursor.getInt(statusIndex);
                    
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        File apkFile = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "zmvip_app_update.apk");
                        
                        if (apkFile.exists() && apkFile.length() > 0) {
                            Toast.makeText(context, "下载完成，开始安装", Toast.LENGTH_SHORT).show();
                            installApk(apkFile);
                        } else {
                            Toast.makeText(context, "下载完成但文件不存在或为空", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        int reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                        int reason = cursor.getInt(reasonIndex);
                        Toast.makeText(context, "下载失败，错误代码: " + reason, Toast.LENGTH_SHORT).show();
                    }
                }
                
                if (cursor != null) {
                    cursor.close();
                }
            }
        }
    }
}
