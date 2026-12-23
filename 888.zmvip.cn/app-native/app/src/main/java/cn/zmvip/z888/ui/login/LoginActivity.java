package cn.zmvip.z888.ui.login;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import cn.zmvip.z888.BaseActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.LoginResponse;
import cn.zmvip.z888.model.User;
import cn.zmvip.z888.ui.main.MainActivity;
import cn.zmvip.z888.ui.main.WebViewActivity;
import cn.zmvip.z888.utils.PreferenceManager;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginActivity extends BaseActivity {

    private TextInputLayout tilUsername;
    private TextInputLayout tilPassword;
    private TextInputEditText etUsername;
    private TextInputEditText etPassword;
    private CheckBox cbRemember;
    private Button btnLogin;
    private TextView tvForgotPassword;
    private ProgressBar progressBar;
    private TextView tvCopyright;
    private TextView tvIcp;
    private ImageView ivAvatar;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        tilUsername = findViewById(R.id.tilUsername);
        tilPassword = findViewById(R.id.tilPassword);
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        cbRemember = findViewById(R.id.cbRemember);
        btnLogin = findViewById(R.id.btnLogin);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        progressBar = findViewById(R.id.progressBar);
        tvCopyright = findViewById(R.id.tvCopyright);
        tvIcp = findViewById(R.id.tvIcp);
        ivAvatar = findViewById(R.id.ivAvatar);

        loadSavedCredentials();
        loadSystemConfig();
        setupUsernameWatcher();

        String targetUsername = getIntent().getStringExtra("target_username");
        if (!TextUtils.isEmpty(targetUsername) && etUsername != null) {
            etUsername.setText(targetUsername);
            loadUserAvatar(targetUsername);
            if (etPassword != null) {
                etPassword.requestFocus();
            }
        }

        btnLogin.setOnClickListener(v -> attemptLogin());
        tvForgotPassword.setOnClickListener(v -> openForgotPassword());
    }

    private void loadSavedCredentials() {
        if (PreferenceManager.isRememberPassword()) {
            String savedUsername = PreferenceManager.getSavedUsername();
            String savedPassword = PreferenceManager.getSavedPassword();
            if (etUsername != null) {
                etUsername.setText(savedUsername);
                if (!TextUtils.isEmpty(savedUsername)) {
                    loadUserAvatar(savedUsername);
                }
            }
            if (etPassword != null) {
                etPassword.setText(savedPassword);
            }
            if (cbRemember != null) {
                cbRemember.setChecked(true);
            }
        } else {
            resetAvatar();
        }
    }

    private void setupUsernameWatcher() {
        if (etUsername != null) {
            etUsername.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    String username = s != null ? s.toString().trim() : "";
                    if (TextUtils.isEmpty(username)) {
                        resetAvatar();
                    } else {
                        loadUserAvatar(username);
                    }
                }
            });
        }
    }

    private void resetAvatar() {
        if (ivAvatar != null) {
            ivAvatar.setImageResource(R.mipmap.ic_launcher_round);
        }
    }

    private void loadUserAvatar(String username) {
        executor.execute(() -> {
            try {
                ApiResponse<java.util.Map<String, Object>> response = ApiService.getUserInfoByUsername(username);
                runOnUiThread(() -> {
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        java.util.Map<String, Object> data = response.getData();
                        Object avatarObj = data.get("avatar");
                        if (avatarObj != null && !avatarObj.toString().isEmpty()) {
                            String avatarUrl;
                            String avatar = avatarObj.toString();
                            if (avatar.startsWith("http")) {
                                avatarUrl = avatar;
                            } else {
                                avatarUrl = ApiConfig.BASE_URL + avatar;
                            }
                            if (ivAvatar != null && getApplicationContext() != null) {
                                Glide.with(getApplicationContext())
                                        .load(avatarUrl)
                                        .placeholder(R.mipmap.ic_launcher_round)
                                        .error(R.mipmap.ic_launcher_round)
                                        .centerCrop()
                                        .into(ivAvatar);
                            }
                        } else {
                            resetAvatar();
                        }
                    } else {
                        resetAvatar();
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(this::resetAvatar);
            }
        });
    }

    private void saveCredentials(String username, String password) {
        if (cbRemember != null && cbRemember.isChecked()) {
            PreferenceManager.setSavedUsername(username);
            PreferenceManager.setSavedPassword(password);
            PreferenceManager.setRememberPassword(true);
        } else {
            PreferenceManager.clearSavedCredentials();
            PreferenceManager.setRememberPassword(false);
        }
    }

    private void attemptLogin() {
        String username = "";
        String password = "";

        if (tilUsername != null && tilUsername.getEditText() != null) {
            username = tilUsername.getEditText().getText() != null ? 
                tilUsername.getEditText().getText().toString().trim() : "";
        }
        if (tilPassword != null && tilPassword.getEditText() != null) {
            password = tilPassword.getEditText().getText() != null ? 
                tilPassword.getEditText().getText().toString().trim() : "";
        }

        if (tilUsername != null) {
            tilUsername.setError(null);
        }
        if (tilPassword != null) {
            tilPassword.setError(null);
        }

        if (TextUtils.isEmpty(username)) {
            if (tilUsername != null) {
                tilUsername.setError("请输入账号");
            }
            if (etUsername != null) {
                etUsername.requestFocus();
            }
            return;
        }

        if (TextUtils.isEmpty(password)) {
            if (tilPassword != null) {
                tilPassword.setError("请输入密码");
            }
            if (etPassword != null) {
                etPassword.requestFocus();
            }
            return;
        }

        if (progressBar != null) {
            progressBar.setVisibility(View.VISIBLE);
        }
        if (btnLogin != null) {
            btnLogin.setEnabled(false);
        }

        final String finalUsername = username;
        final String finalPassword = password;

        executor.execute(() -> {
            try {
                ApiResponse<LoginResponse> response = ApiService.login(finalUsername, finalPassword);

                runOnUiThread(() -> {
                    if (progressBar != null) {
                        progressBar.setVisibility(View.GONE);
                    }
                    if (btnLogin != null) {
                        btnLogin.setEnabled(true);
                    }

                    if (response != null && response.isSuccess()) {
                        LoginResponse loginResponse = response.getData();
                        if (loginResponse != null && loginResponse.getUser() != null) {
                            User user = loginResponse.getUser();
                            PreferenceManager.setUserId(user.getId());
                            PreferenceManager.setUsername(user.getUsername());
                            PreferenceManager.setRealName(user.getRealName());
                            PreferenceManager.setUserRole(user.getRole());
                            if (user.getAvatar() != null) {
                                PreferenceManager.setAvatar(user.getAvatar());
                            }
                            PreferenceManager.setLoggedIn(true);
                            saveCredentials(finalUsername, finalPassword);
                            PreferenceManager.saveCurrentAccount();
                            PreferenceManager.setAccountPassword(user.getId(), finalPassword);

                            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        }
                    } else {
                        String msg = response.getMessage() != null ? response.getMessage() : "登录失败";
                        Toast.makeText(LoginActivity.this, msg, Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                android.util.Log.e("LoginDebug", "登录异常", e);
                runOnUiThread(() -> {
                    if (progressBar != null) {
                        progressBar.setVisibility(View.GONE);
                    }
                    if (btnLogin != null) {
                        btnLogin.setEnabled(true);
                    }
                    Toast.makeText(LoginActivity.this, "登录失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void openForgotPassword() {
        try {
            Intent intent = new Intent(LoginActivity.this, WebViewActivity.class);
            intent.putExtra("url", "https://mm.zmvip.cn");
            intent.putExtra("title", "找回密码");
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "打开失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void loadSystemConfig() {
        executor.execute(() -> {
            try {
                ApiResponse<java.util.Map<String, Object>> response = ApiService.getSystemConfig();
                
                if (response != null && response.isSuccess() && response.getData() != null) {
                    java.util.Map<String, Object> data = response.getData();
                    java.util.Map<String, String> settings = null;
                    try {
                        Object settingsObj = data.get("settings");
                        if (settingsObj != null && settingsObj instanceof java.util.Map) {
                            java.util.Map<?, ?> tempSettings = (java.util.Map<?, ?>) settingsObj;
                            settings = new java.util.HashMap<>();
                            for (java.util.Map.Entry<?, ?> entry : tempSettings.entrySet()) {
                                Object key = entry.getKey();
                                Object value = entry.getValue();
                                if (key instanceof String && value instanceof String) {
                                    settings.put((String) key, (String) value);
                                }
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    
                    String yearRange = null;
                    try {
                        Object yearRangeObj = data.get("year_range");
                        if (yearRangeObj != null) {
                            yearRange = yearRangeObj.toString();
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    
                    final java.util.Map<String, String> finalSettings = settings;
                    final String finalYearRange = yearRange;
                    
                    runOnUiThread(() -> {
                        if (finalSettings != null) {
                            try {
                                StringBuilder copyrightText = new StringBuilder();
                                String copyrightOwner = finalSettings.get("copyright_owner");
                                if (copyrightOwner == null || copyrightOwner.isEmpty()) {
                                    copyrightOwner = "逐梦股票复盘管理系统";
                                }
                                copyrightText.append("Copyright © ").append(finalYearRange != null ? finalYearRange : "2024").append(" ").append(copyrightOwner).append(" All Rights Reserved.");
                                
                                tvCopyright.setText(copyrightText.toString());
                                
                                StringBuilder icpText = new StringBuilder();
                                String icpNumber = finalSettings.get("icp_number");
                                if (icpNumber != null && !icpNumber.isEmpty()) {
                                    icpText.append(icpNumber);
                                }
                                
                                String policeIcpNumber = finalSettings.get("police_icp_number");
                                if (policeIcpNumber != null && !policeIcpNumber.isEmpty()) {
                                    if (icpNumber != null && !icpNumber.isEmpty()) {
                                        icpText.append(" | ");
                                    }
                                    icpText.append(policeIcpNumber);
                                }
                                
                                tvIcp.setText(icpText.toString());
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        }
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
