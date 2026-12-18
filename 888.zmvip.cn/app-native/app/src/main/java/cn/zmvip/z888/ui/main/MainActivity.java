package cn.zmvip.z888.ui.main;

import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import cn.zmvip.z888.BaseActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.FileProvider;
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
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.AppVersion;
import cn.zmvip.z888.model.BoundAccount;
import cn.zmvip.z888.ui.add.AddAssetActivity;
import cn.zmvip.z888.ui.add.AddFragment;
import cn.zmvip.z888.ui.add.AddTransferActivity;
import cn.zmvip.z888.ui.login.LoginActivity;
import cn.zmvip.z888.ui.more.MoreFragment;
import cn.zmvip.z888.ui.profile.ProfileFragment;
import cn.zmvip.z888.ui.social.NotificationsActivity;
import cn.zmvip.z888.utils.AccountSwitcher;
import cn.zmvip.z888.utils.AvatarUrls;
import cn.zmvip.z888.utils.PreferenceManager;

public class MainActivity extends BaseActivity {
    
    private Toolbar toolbar;
    private LinearLayout llTabs;
    private TextView tvTabMine;
    private TextView tvTabHoldings;
    private TextView tvTabFund;
    private LinearLayout llAddTabs;
    private TextView tvTabAddAsset;
    private TextView tvTabAddTransfer;
    private TextView toolbarTitle;
    private View tvMmEntry;
    private ImageView ivAdd;
    private ImageView ivAccountAvatar;
    private PopupWindow accountPopup;
    private static final int MAX_ACCOUNT_BINDINGS = 2;
    private BottomNavigationView bottomNavigation;
    private Fragment homeFragment;
    private Fragment moreFragment;
    private cn.zmvip.z888.ui.add.AddFragment addFragment;
    private Fragment profileFragment;
    private Fragment currentFragment;
    private ViewPager2 homeViewPager;
    private int currentTabPosition = 0;
    private int currentAddTabPosition = 0;
    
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
        if (ivAccountAvatar == null) {
            return;
        }
        String avatar = AvatarUrls.resolve(PreferenceManager.getAvatar());
        if (TextUtils.isEmpty(avatar)) {
            ivAccountAvatar.setPadding(dp(7), dp(7), dp(7), dp(7));
            ivAccountAvatar.setImageTintList(ColorStateList.valueOf(Color.WHITE));
            ivAccountAvatar.setImageResource(R.drawable.ic_profile);
            return;
        }
        ivAccountAvatar.setPadding(0, 0, 0, 0);
        ivAccountAvatar.setImageTintList(null);
        Glide.with(this)
                .load(avatar)
                .placeholder(R.drawable.ic_profile)
                .error(R.drawable.ic_profile)
                .circleCrop()
                .into(ivAccountAvatar);
    }

    private void showAccountPopup() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        View content = LayoutInflater.from(this).inflate(R.layout.popup_account_switch, null);
        accountPopup = new PopupWindow(content,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                true);
        accountPopup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        accountPopup.setOutsideTouchable(true);
        accountPopup.setElevation(dp(8));
        renderAccountItems(content, parseBoundAccounts(PreferenceManager.getAccountBindings()));
        accountPopup.showAsDropDown(ivAccountAvatar, -dp(24), dp(6));
        loadAccountBindings(content);
    }

    private void renderAccountItems(View content, List<BoundAccount> accounts) {
        LinearLayout container = content.findViewById(R.id.llAccountItems);
        if (container == null) {
            return;
        }
        container.removeAllViews();
        for (BoundAccount account : accounts) {
            View item = LayoutInflater.from(this).inflate(R.layout.item_account_switch, container, false);
            ImageView avatar = item.findViewById(R.id.ivAvatar);
            TextView name = item.findViewById(R.id.tvName);
            name.setText(account.displayName());
            loadAccountAvatar(avatar, account.getAvatar());
            item.setOnClickListener(v -> {
                dismissAccountPopup();
                AccountSwitcher.switchAccount(this, account.getUid(), account.getUsername());
            });
            container.addView(item);
        }
        if (accounts.size() < MAX_ACCOUNT_BINDINGS) {
            View addItem = LayoutInflater.from(this).inflate(R.layout.item_account_add, container, false);
            addItem.setOnClickListener(v -> showBindAccountDialog(accounts));
            container.addView(addItem);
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

    private void loadAccountBindings(final View content) {
        new Thread(() -> {
            try {
                ApiResponse<List<BoundAccount>> response = ApiService.getAccountBindings();
                if (response != null && response.isSuccess() && response.getData() != null) {
                    final List<BoundAccount> data = response.getData();
                    PreferenceManager.setAccountBindings(boundAccountsToJson(data));
                    runOnUiThread(() -> {
                        if (accountPopup != null && accountPopup.isShowing()) {
                            renderAccountItems(content, data);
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
        dismissAccountPopup();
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
                        showAccountPopup();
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

    private void dismissAccountPopup() {
        if (accountPopup != null && accountPopup.isShowing()) {
            accountPopup.dismiss();
        }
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
            llTabs = findViewById(R.id.llTabs);
            tvTabMine = findViewById(R.id.tvTabMine);
            tvTabHoldings = findViewById(R.id.tvTabHoldings);
            tvTabFund = findViewById(R.id.tvTabFund);
            llAddTabs = findViewById(R.id.llAddTabs);
            tvTabAddAsset = findViewById(R.id.tvTabAddAsset);
            tvTabAddTransfer = findViewById(R.id.tvTabAddTransfer);
            toolbarTitle = findViewById(R.id.toolbarTitle);
            tvMmEntry = findViewById(R.id.tvMmEntry);
            ivAdd = findViewById(R.id.ivAdd);
            ivAccountAvatar = findViewById(R.id.ivAccountAvatar);
            bottomNavigation = findViewById(R.id.bottomNavigation);

            if (ivAccountAvatar != null) {
                ivAccountAvatar.setOnClickListener(v -> showAccountPopup());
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

            if (tvTabFund != null) {
                tvTabFund.setOnClickListener(v -> switchTab(2));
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
            selectedTab = "fund";
        }
        PreferenceManager.setHomeTab(selectedTab);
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
        if ("fund".equals(homeTab)) {
            return 2;
        }
        return 0;
    }

    private String homeTabName(int position) {
        if (position == 1) {
            return "holdings";
        }
        if (position == 2) {
            return "fund";
        }
        return "mine";
    }

    private void updateTabUI(int position) {
        if (tvTabMine != null) {
            tvTabMine.setAlpha(position == 0 ? 1.0f : 0.6f);
            tvTabMine.setTextColor(position == 0 ? getResources().getColor(R.color.white) : getResources().getColor(R.color.white));
        }
        if (tvTabHoldings != null) {
            tvTabHoldings.setAlpha(position == 1 ? 1.0f : 0.6f);
            tvTabHoldings.setTextColor(getResources().getColor(R.color.white));
        }
        if (tvTabFund != null) {
            tvTabFund.setAlpha(position == 2 ? 1.0f : 0.6f);
            tvTabFund.setTextColor(getResources().getColor(R.color.white));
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
            profileFragment = new ProfileFragment();
            android.util.Log.d("MainActivity", "Fragment实例创建完成");
            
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
                                    }
                                    String selectedTab = "mine";
                                    if (position == 1) {
                                        selectedTab = "holdings";
                                    } else if (position == 2) {
                                        selectedTab = "fund";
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
                    } else if (itemId == R.id.nav_notifications) {
                        startActivity(new Intent(this, NotificationsActivity.class));
                        return false;
                    } else if (itemId == R.id.nav_profile) {
                        selectedFragment = profileFragment;
                        navKey = "profile";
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
                        if (selectedFragment == homeFragment && currentTabPosition == 1
                                && homeFragment instanceof HomeFragment) {
                            ((HomeFragment) homeFragment).refreshHoldings();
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
                } else if ("profile".equals(savedNav)) {
                    restoredItem = R.id.nav_profile;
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
        if (llTabs == null || llAddTabs == null || toolbarTitle == null || tvMmEntry == null || ivAdd == null) return;
        
        if (fragment == homeFragment) {
            llTabs.setVisibility(View.VISIBLE);
            llAddTabs.setVisibility(View.GONE);
            toolbarTitle.setVisibility(View.GONE);
            tvMmEntry.setVisibility(View.GONE);
            ivAdd.setVisibility(View.VISIBLE);
            updateTabUI(currentTabPosition);
        } else if (fragment == addFragment) {
            llTabs.setVisibility(View.GONE);
            llAddTabs.setVisibility(View.VISIBLE);
            toolbarTitle.setVisibility(View.GONE);
            tvMmEntry.setVisibility(View.GONE);
            ivAdd.setVisibility(View.GONE);
            updateAddTabUI(currentAddTabPosition);
        } else {
            llTabs.setVisibility(View.GONE);
            llAddTabs.setVisibility(View.GONE);
            toolbarTitle.setVisibility(View.VISIBLE);
            tvMmEntry.setVisibility(View.GONE);
            ivAdd.setVisibility(View.GONE);
            
            if (fragment == moreFragment) {
                toolbarTitle.setText("更多");
            } else if (fragment == profileFragment) {
                toolbarTitle.setText("我");
            }
        }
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
        } catch (Exception e) {
            e.printStackTrace();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        dismissAccountPopup();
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
    
    private void showNormalUpdateDialog(AppVersion version) {
        new AlertDialog.Builder(this)
                .setTitle("发现新版本")
                .setMessage("版本 " + version.getVersion() + "\n\n" + version.getUpdateContent())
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
                .setMessage("版本 " + version.getVersion() + "\n\n" + version.getUpdateContent())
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
