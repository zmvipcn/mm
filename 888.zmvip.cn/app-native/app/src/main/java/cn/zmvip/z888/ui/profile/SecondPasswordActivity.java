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

public class SecondPasswordActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextInputEditText etCurrentSecondPassword;
    private TextInputEditText etSecondPassword;
    private TextInputEditText etConfirmSecondPassword;
    private MaterialButton btnSetSecondPassword;
    private ProgressBar progressBar;
    private View tilCurrentSecondPassword;
    
    private ExecutorService executor;
    private Gson gson;
    private boolean hasSecondPassword = false;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_second_password);
        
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
        etCurrentSecondPassword = findViewById(R.id.etCurrentSecondPassword);
        etSecondPassword = findViewById(R.id.etSecondPassword);
        etConfirmSecondPassword = findViewById(R.id.etConfirmSecondPassword);
        btnSetSecondPassword = findViewById(R.id.btnSetSecondPassword);
        progressBar = findViewById(R.id.progressBar);
        tilCurrentSecondPassword = findViewById(R.id.tilCurrentSecondPassword);
    }
    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void loadUserInfo() {
        executor.execute(() -> {
            try {
                String response = ApiService.get(ApiConfig.API_USER_INFO);
                Type type = new TypeToken<ApiResponse<cn.zmvip.z888.model.User>>(){}.getType();
                ApiResponse<cn.zmvip.z888.model.User> apiResponse = gson.fromJson(response, type);
                
                if (apiResponse.isSuccess() && apiResponse.getData() != null) {
                    cn.zmvip.z888.model.User user = apiResponse.getData();
                    runOnUiThread(() -> {
                        hasSecondPassword = user.getSecondPassword() != null && !user.getSecondPassword().isEmpty();
                        if (hasSecondPassword) {
                            tilCurrentSecondPassword.setVisibility(View.VISIBLE);
                            tvTitle.setText("修改交易密码");
                            btnSetSecondPassword.setText("修改交易密码");
                        } else {
                            tilCurrentSecondPassword.setVisibility(View.GONE);
                            tvTitle.setText("设置交易密码");
                            btnSetSecondPassword.setText("设置交易密码");
                        }
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private void setupListeners() {
        btnSetSecondPassword.setOnClickListener(v -> setSecondPassword());
    }
    
    private void setSecondPassword() {
        String currentSecondPassword = etCurrentSecondPassword.getText() != null ? etCurrentSecondPassword.getText().toString().trim() : "";
        String secondPassword = etSecondPassword.getText() != null ? etSecondPassword.getText().toString().trim() : "";
        String confirmSecondPassword = etConfirmSecondPassword.getText() != null ? etConfirmSecondPassword.getText().toString().trim() : "";
        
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
                        finish();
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
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
