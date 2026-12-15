package cn.zmvip.z888.ui.profile;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;


import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.utils.PreferenceManager;

public class ProfileActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextInputEditText etUsername;
    private TextInputEditText etRealName;
    private TextInputEditText etSignature;
    private MaterialButton btnSaveProfile;
    private ProgressBar progressBar;
    
    private ExecutorService executor;
    private Gson gson;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);
        
        executor = Executors.newSingleThreadExecutor();
        gson = new Gson();
        
        initViews();
        setupNavigation();
        loadUserInfo();
        setupListeners();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        etUsername = findViewById(R.id.etUsername);
        etRealName = findViewById(R.id.etRealName);
        etSignature = findViewById(R.id.etSignature);
        btnSaveProfile = findViewById(R.id.btnSaveProfile);
        progressBar = findViewById(R.id.progressBar);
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
                ApiResponse<cn.zmvip.z888.model.User> apiResponse = ApiService.getUserInfo();
                
                if (apiResponse != null && apiResponse.isSuccess() && apiResponse.getData() != null) {
                    cn.zmvip.z888.model.User user = apiResponse.getData();
                    runOnUiThread(() -> {
                        if (etRealName != null && user.getRealName() != null) {
                            etRealName.setText(user.getRealName());
                        }
                        if (etSignature != null && user.getSignature() != null) {
                            etSignature.setText(user.getSignature());
                        }
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("ProfileActivity", "获取用户信息异常", e);
                e.printStackTrace();
            }
        });
    }
    
    private void setupListeners() {
        btnSaveProfile.setOnClickListener(v -> saveProfile());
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
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
