package cn.zmvip.z888.ui.profile;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import cn.zmvip.z888.BaseActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiClient;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.service.MessagePollingService;
import cn.zmvip.z888.ui.login.LoginActivity;
import cn.zmvip.z888.utils.PreferenceManager;

public class SettingsActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextInputEditText etUsername;
    private TextInputEditText etRealName;
    private TextInputEditText etSignature;
    private TextInputEditText etCurrentPassword;
    private TextInputEditText etNewPassword;
    private TextInputEditText etConfirmPassword;
    private TextInputEditText etSecondPassword;
    private TextInputEditText etConfirmSecondPassword;
    private MaterialButton btnSaveProfile;
    private MaterialButton btnChangePassword;
    private MaterialButton btnSetSecondPassword;
    private MaterialButton btnLogout;
    private View progressBar;
    private RadioGroup rgScreenOrientation;
    private RadioButton rbOrientationAuto;
    private RadioButton rbOrientationPortrait;
    private RadioButton rbOrientationLandscape;
    private TextInputEditText etCurrentSecondPassword;
    private View tilCurrentSecondPassword;
    private TextView tvSecondPasswordTitle;
    
    private ExecutorService executor;
    private Gson gson;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        
        executor = Executors.newSingleThreadExecutor();
        gson = new Gson();
        
        initViews();
        setupNavigation();
        loadUserInfo();
        setupListeners();
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        loadUserInfo();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        etUsername = findViewById(R.id.etUsername);
        etRealName = findViewById(R.id.etRealName);
        etSignature = findViewById(R.id.etSignature);
        etCurrentPassword = findViewById(R.id.etCurrentPassword);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        etSecondPassword = findViewById(R.id.etSecondPassword);
        etConfirmSecondPassword = findViewById(R.id.etConfirmSecondPassword);
        btnSaveProfile = findViewById(R.id.btnSaveProfile);
        btnChangePassword = findViewById(R.id.btnChangePassword);
        btnSetSecondPassword = findViewById(R.id.btnSetSecondPassword);
        btnLogout = findViewById(R.id.btnLogout);
        progressBar = findViewById(R.id.progressBar);
        rgScreenOrientation = findViewById(R.id.rgScreenOrientation);
        rbOrientationAuto = findViewById(R.id.rbOrientationAuto);
        rbOrientationPortrait = findViewById(R.id.rbOrientationPortrait);
        rbOrientationLandscape = findViewById(R.id.rbOrientationLandscape);
        etCurrentSecondPassword = findViewById(R.id.etCurrentSecondPassword);
        tilCurrentSecondPassword = findViewById(R.id.tilCurrentSecondPassword);
        tvSecondPasswordTitle = findViewById(R.id.tvSecondPasswordTitle);
        
        initScreenOrientation();
    }
    
    private void initScreenOrientation() {
        String orientation = PreferenceManager.getScreenOrientation();
        if ("portrait".equals(orientation)) {
            rbOrientationPortrait.setChecked(true);
        } else if ("landscape".equals(orientation)) {
            rbOrientationLandscape.setChecked(true);
        } else {
            rbOrientationAuto.setChecked(true);
        }
        
        rgScreenOrientation.setOnCheckedChangeListener((group, checkedId) -> {
            String newOrientation = "auto";
            if (checkedId == R.id.rbOrientationPortrait) {
                newOrientation = "portrait";
            } else if (checkedId == R.id.rbOrientationLandscape) {
                newOrientation = "landscape";
            }
            PreferenceManager.setScreenOrientation(newOrientation);
            applyScreenOrientation();
            Toast.makeText(this, "屏幕设置已保存", Toast.LENGTH_SHORT).show();
        });
    }
    

    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void loadUserInfo() {
        if (etUsername != null) {
            etUsername.setText(PreferenceManager.getUsername());
        }
        if (etRealName != null) {
            etRealName.setText(PreferenceManager.getRealName());
        }
        
        executor.execute(() -> {
            try {
                String response = ApiService.get(ApiConfig.API_USER_INFO);
                Type type = new TypeToken<ApiResponse<cn.zmvip.z888.model.User>>(){}.getType();
                ApiResponse<cn.zmvip.z888.model.User> apiResponse = gson.fromJson(response, type);
                
                if (apiResponse != null && apiResponse.isSuccess() && apiResponse.getData() != null) {
                    cn.zmvip.z888.model.User user = apiResponse.getData();
                    runOnUiThread(() -> {
                        if (etRealName != null && user.getRealName() != null) {
                            etRealName.setText(user.getRealName());
                        }
                        if (etSignature != null && user.getSignature() != null) {
                            etSignature.setText(user.getSignature());
                        }
                        
                        boolean hasSecondPassword = user.getSecondPassword() != null && !user.getSecondPassword().isEmpty();
                        if (hasSecondPassword) {
                            tilCurrentSecondPassword.setVisibility(View.VISIBLE);
                            tvSecondPasswordTitle.setText("修改交易密码");
                            btnSetSecondPassword.setText("修改交易密码");
                        } else {
                            tilCurrentSecondPassword.setVisibility(View.GONE);
                            tvSecondPasswordTitle.setText("设置交易密码");
                            btnSetSecondPassword.setText("设置交易密码");
                        }
                    });
                } else {
                    android.util.Log.d("SettingsActivity", "获取用户信息失败：" + (apiResponse != null ? apiResponse.getMessage() : "null"));
                }
            } catch (Exception e) {
                android.util.Log.e("SettingsActivity", "获取用户信息异常", e);
                e.printStackTrace();
            }
        });
    }
    
    private void setupListeners() {
        btnSaveProfile.setOnClickListener(v -> saveProfile());
        btnChangePassword.setOnClickListener(v -> changePassword());
        btnSetSecondPassword.setOnClickListener(v -> setSecondPassword());
        btnLogout.setOnClickListener(v -> showLogoutDialog());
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
    
    private void saveProfile() {
        String realName = etRealName.getText() != null ? etRealName.getText().toString().trim() : "";
        String signature = etSignature.getText() != null ? etSignature.getText().toString().trim() : "";
        
        progressBar.setVisibility(View.VISIBLE);
        btnSaveProfile.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.updateProfile(realName, signature);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveProfile.setEnabled(true);
                    
                    if (response.isSuccess()) {
                        PreferenceManager.setRealName(realName);
                        PreferenceManager.setSignature(signature);
                        Toast.makeText(this, "保存成功", Toast.LENGTH_SHORT).show();
                        
                        executor.execute(() -> {
                            try {
                                ApiResponse<cn.zmvip.z888.model.User> userResponse = ApiService.getUserInfo();
                                if (userResponse.isSuccess() && userResponse.getData() != null) {
                                    cn.zmvip.z888.model.User user = userResponse.getData();
                                    PreferenceManager.setSignature(user.getSignature());
                                }
                            } catch (Exception e) {
                                e.printStackTrace();
                            }
                        });
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveProfile.setEnabled(true);
                    Toast.makeText(this, "保存失败", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void changePassword() {
        String currentPassword = etCurrentPassword.getText() != null ? etCurrentPassword.getText().toString().trim() : "";
        String newPassword = etNewPassword.getText() != null ? etNewPassword.getText().toString().trim() : "";
        String confirmPassword = etConfirmPassword.getText() != null ? etConfirmPassword.getText().toString().trim() : "";
        
        if (TextUtils.isEmpty(currentPassword)) {
            Toast.makeText(this, "请输入当前密码", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(newPassword)) {
            Toast.makeText(this, "请输入新密码", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (!newPassword.equals(confirmPassword)) {
            Toast.makeText(this, "两次密码输入不一致", Toast.LENGTH_SHORT).show();
            return;
        }
        
        progressBar.setVisibility(View.VISIBLE);
        btnChangePassword.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.changePassword(currentPassword, newPassword, confirmPassword);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnChangePassword.setEnabled(true);
                    
                    if (response.isSuccess()) {
                        Toast.makeText(this, "密码修改成功", Toast.LENGTH_SHORT).show();
                        etCurrentPassword.setText("");
                        etNewPassword.setText("");
                        etConfirmPassword.setText("");
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnChangePassword.setEnabled(true);
                    Toast.makeText(this, "修改失败", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void setSecondPassword() {
        String currentSecondPassword = etCurrentSecondPassword.getText() != null ? etCurrentSecondPassword.getText().toString().trim() : "";
        String secondPassword = etSecondPassword.getText() != null ? etSecondPassword.getText().toString().trim() : "";
        String confirmSecondPassword = etConfirmSecondPassword.getText() != null ? etConfirmSecondPassword.getText().toString().trim() : "";
        
        boolean hasSecondPassword = tilCurrentSecondPassword.getVisibility() == View.VISIBLE;
        
        if (hasSecondPassword) {
            if (TextUtils.isEmpty(currentSecondPassword) || currentSecondPassword.length() != 6) {
                Toast.makeText(this, "请输入6位当前交易密码", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        
        if (TextUtils.isEmpty(secondPassword) || secondPassword.length() != 6) {
            Toast.makeText(this, "请输入6位交易密码", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (!secondPassword.equals(confirmSecondPassword)) {
            Toast.makeText(this, "两次密码输入不一致", Toast.LENGTH_SHORT).show();
            return;
        }
        
        progressBar.setVisibility(View.VISIBLE);
        btnSetSecondPassword.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response;
                if (hasSecondPassword) {
                    response = ApiService.changeSecondPassword(currentSecondPassword, secondPassword, confirmSecondPassword);
                } else {
                    response = ApiService.setSecondPassword(secondPassword, confirmSecondPassword);
                }
                
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSetSecondPassword.setEnabled(true);
                    
                    if (response.isSuccess()) {
                        Toast.makeText(this, hasSecondPassword ? "交易密码修改成功" : "交易密码设置成功", Toast.LENGTH_SHORT).show();
                        etCurrentSecondPassword.setText("");
                        etSecondPassword.setText("");
                        etConfirmSecondPassword.setText("");
                        loadUserInfo();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSetSecondPassword.setEnabled(true);
                    Toast.makeText(this, "设置失败", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
