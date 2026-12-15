package cn.zmvip.z888.ui.login;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.View;
import android.widget.Toast;


import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;

public class ForgotPasswordActivity extends BaseActivity {
    
    private TextInputLayout tilAccount;
    private TextInputLayout tilVerifyCode;
    private TextInputLayout tilNewPassword;
    private TextInputLayout tilConfirmPassword;
    private TextInputEditText etAccount;
    private TextInputEditText etVerifyCode;
    private TextInputEditText etNewPassword;
    private TextInputEditText etConfirmPassword;
    private MaterialButton btnSendCode;
    private MaterialButton btnReset;
    private MaterialButton btnBack;
    private View progressBar;
    
    private CountDownTimer countDownTimer;
    private ExecutorService executor;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);
        
        executor = Executors.newSingleThreadExecutor();
        
        initViews();
        setupListeners();
    }
    
    private void initViews() {
        tilAccount = findViewById(R.id.tilAccount);
        tilVerifyCode = findViewById(R.id.tilVerifyCode);
        tilNewPassword = findViewById(R.id.tilNewPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);
        etAccount = findViewById(R.id.etAccount);
        etVerifyCode = findViewById(R.id.etVerifyCode);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnSendCode = findViewById(R.id.btnSendCode);
        btnReset = findViewById(R.id.btnReset);
        btnBack = findViewById(R.id.btnBack);
        progressBar = findViewById(R.id.progressBar);
    }
    
    private void setupListeners() {
        btnSendCode.setOnClickListener(v -> sendVerifyCode());
        btnReset.setOnClickListener(v -> resetPassword());
        btnBack.setOnClickListener(v -> finish());
    }
    
    private void sendVerifyCode() {
        String account = etAccount.getText() != null ? etAccount.getText().toString().trim() : "";
        
        if (TextUtils.isEmpty(account)) {
            tilAccount.setError("请输入账号/手机号/邮箱");
            return;
        }
        tilAccount.setError(null);
        
        progressBar.setVisibility(View.VISIBLE);
        btnSendCode.setEnabled(false);
        
        executor.execute(() -> {
            try {
                String type = isPhoneNumber(account) ? "phone" : "email";
                ApiResponse<Object> response = ApiService.sendVerifyCode(account, type);
                
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    
                    if (response.isSuccess()) {
                        Toast.makeText(this, "验证码已发送", Toast.LENGTH_SHORT).show();
                        startCountDown();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                        btnSendCode.setEnabled(true);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSendCode.setEnabled(true);
                    Toast.makeText(this, "发送失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void startCountDown() {
        countDownTimer = new CountDownTimer(60000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                btnSendCode.setText((millisUntilFinished / 1000) + "s");
            }
            
            @Override
            public void onFinish() {
                btnSendCode.setText("发送验证码");
                btnSendCode.setEnabled(true);
            }
        }.start();
    }
    
    private boolean isPhoneNumber(String account) {
        return account.matches("^1[3-9]\\d{9}$");
    }
    
    private void resetPassword() {
        String account = etAccount.getText() != null ? etAccount.getText().toString().trim() : "";
        String verifyCode = etVerifyCode.getText() != null ? etVerifyCode.getText().toString().trim() : "";
        String newPassword = etNewPassword.getText() != null ? etNewPassword.getText().toString().trim() : "";
        String confirmPassword = etConfirmPassword.getText() != null ? etConfirmPassword.getText().toString().trim() : "";
        
        if (TextUtils.isEmpty(account)) {
            tilAccount.setError("请输入账号/手机号/邮箱");
            return;
        }
        tilAccount.setError(null);
        
        if (TextUtils.isEmpty(verifyCode)) {
            tilVerifyCode.setError("请输入验证码");
            return;
        }
        tilVerifyCode.setError(null);
        
        if (TextUtils.isEmpty(newPassword)) {
            tilNewPassword.setError("请输入新密码");
            return;
        }
        tilNewPassword.setError(null);
        
        if (!newPassword.equals(confirmPassword)) {
            tilConfirmPassword.setError("两次密码输入不一致");
            return;
        }
        tilConfirmPassword.setError(null);
        
        progressBar.setVisibility(View.VISIBLE);
        btnReset.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> verifyResponse = ApiService.verifyCode(verifyCode);
                
                if (!verifyResponse.isSuccess()) {
                    runOnUiThread(() -> {
                        progressBar.setVisibility(View.GONE);
                        btnReset.setEnabled(true);
                        Toast.makeText(this, verifyResponse.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                    return;
                }
                
                ApiResponse<Object> resetResponse = ApiService.resetPassword(newPassword, confirmPassword);
                
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnReset.setEnabled(true);
                    
                    if (resetResponse.isSuccess()) {
                        Toast.makeText(this, "密码重置成功，请使用新密码登录", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, resetResponse.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnReset.setEnabled(true);
                    Toast.makeText(this, "重置失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        if (executor != null) {
            executor.shutdown();
        }
    }
}
