package cn.zmvip.z888.ui.profile;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;


import com.google.android.material.button.MaterialButton;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiClient;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.service.MessagePollingService;
import cn.zmvip.z888.ui.login.LoginActivity;
import cn.zmvip.z888.utils.PreferenceManager;

public class SettingsNewActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private View llProfile;
    private View llChangePassword;
    private View llSecondPassword;
    private View llScreenSettings;
    private MaterialButton btnSwitchAccount;
    private MaterialButton btnLogout;
    private TextView tvSecondPassword;
    
    private ExecutorService executor;
    private Gson gson;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings_new);
        
        executor = Executors.newSingleThreadExecutor();
        gson = new Gson();
        
        initViews();
        setupNavigation();
        setupListeners();
        loadUserInfo();
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        loadUserInfo();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        llProfile = findViewById(R.id.llProfile);
        llChangePassword = findViewById(R.id.llChangePassword);
        llSecondPassword = findViewById(R.id.llSecondPassword);
        llScreenSettings = findViewById(R.id.llScreenSettings);
        btnSwitchAccount = findViewById(R.id.btnSwitchAccount);
        btnLogout = findViewById(R.id.btnLogout);
        tvSecondPassword = findViewById(R.id.tvSecondPassword);
    }
    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void loadUserInfo() {
        executor.execute(() -> {
            try {
                ApiResponse<cn.zmvip.z888.model.User> apiResponse = ApiService.getUserInfo();
                
                if (apiResponse.isSuccess() && apiResponse.getData() != null) {
                    cn.zmvip.z888.model.User user = apiResponse.getData();
                    runOnUiThread(() -> {
                        boolean hasSecondPassword = user.getSecondPassword() != null && !user.getSecondPassword().isEmpty();
                        if (tvSecondPassword != null) {
                            tvSecondPassword.setText(hasSecondPassword ? "修改交易密码" : "设置交易密码");
                        }
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private void setupListeners() {
        if (llProfile != null) {
            llProfile.setOnClickListener(v -> {
                Intent intent = new Intent(this, ProfileActivity.class);
                startActivity(intent);
            });
        }
        
        if (llChangePassword != null) {
            llChangePassword.setOnClickListener(v -> {
                Intent intent = new Intent(this, ChangePasswordActivity.class);
                startActivity(intent);
            });
        }
        
        if (llSecondPassword != null) {
            llSecondPassword.setOnClickListener(v -> {
                Intent intent = new Intent(this, SecondPasswordActivity.class);
                startActivity(intent);
            });
        }
        
        if (llScreenSettings != null) {
            llScreenSettings.setOnClickListener(v -> {
                Intent intent = new Intent(this, ScreenSettingsActivity.class);
                startActivity(intent);
            });
        }
        
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> showLogoutDialog());
        }

        if (btnSwitchAccount != null) {
            btnSwitchAccount.setOnClickListener(v -> {
                PreferenceManager.saveCurrentAccount();
                Intent intent = new Intent(this, SwitchAccountActivity.class);
                startActivity(intent);
            });
        }
    }
    
    private void showLogoutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("退出登录")
                .setMessage("确定要退出登录吗？")
                .setPositiveButton("退出", (dialog, which) -> logout())
                .setNegativeButton("取消", null)
                .show();
    }
    
    private void logout() {
        final int userId = PreferenceManager.getUserId();
        executor.execute(() -> {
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
        });
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
