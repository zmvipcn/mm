package cn.zmvip.z888.ui.login;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.ui.main.MainActivity;
import cn.zmvip.z888.utils.PermissionManager;
import cn.zmvip.z888.utils.PreferenceManager;

public class SplashActivity extends BaseActivity {
    
    private static final int SPLASH_DELAY = 500;
    
    private ActivityResultLauncher<String[]> permissionLauncher;
    private boolean hasRequestedPermissions = false;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_splash);
            
            permissionLauncher = registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        try {
                            PreferenceManager.setPermissionRequested(true);
                            hasRequestedPermissions = true;
                            proceedToNextScreen();
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
            );
            
            checkAndRequestPermissions();
        } catch (Exception e) {
            e.printStackTrace();
            proceedToNextScreen();
        }
    }
    
    private void checkAndRequestPermissions() {
        try {
            // 如果已经请求过权限，直接进入下一个界面
            if (PreferenceManager.isPermissionRequested()) {
                proceedToNextScreen();
                return;
            }
            
            // 检查是否所有权限都已授权
            if (PermissionManager.hasAllPermissions(this)) {
                PreferenceManager.setPermissionRequested(true);
                proceedToNextScreen();
                return;
            }
            
            // 获取未授权的权限列表
            List<String> permissionsToRequest = PermissionManager.getDeniedPermissions(this);
            
            if (permissionsToRequest.isEmpty()) {
                PreferenceManager.setPermissionRequested(true);
                proceedToNextScreen();
            } else {
                showPermissionExplanationDialog(permissionsToRequest);
            }
        } catch (Exception e) {
            e.printStackTrace();
            proceedToNextScreen();
        }
    }
    
    private void showPermissionExplanationDialog(List<String> permissionsToRequest) {
        try {
            // 防止重复显示对话框
            if (hasRequestedPermissions) {
                return;
            }
            hasRequestedPermissions = true;
            
            new AlertDialog.Builder(this)
                    .setTitle("权限申请")
                    .setMessage("为了给您提供更好的服务，我们需要以下权限：\n\n" +
                            "• 相机：用于拍照或扫描二维码\n" +
                            "• 存储：用于选择和保存图片\n" +
                            "• 位置信息：用于提供位置相关服务\n" +
                            "• 通知：用于接收新消息通知")
                    .setPositiveButton("继续", (dialog, which) -> {
                        try {
                            permissionLauncher.launch(permissionsToRequest.toArray(new String[0]));
                        } catch (Exception e) {
                            e.printStackTrace();
                            proceedToNextScreen();
                        }
                    })
                    .setNegativeButton("跳过", (dialog, which) -> {
                        try {
                            PreferenceManager.setPermissionRequested(true);
                            proceedToNextScreen();
                        } catch (Exception e) {
                            e.printStackTrace();
                            proceedToNextScreen();
                        }
                    })
                    .setCancelable(false)
                    .show();
        } catch (Exception e) {
            e.printStackTrace();
            proceedToNextScreen();
        }
    }
    
    private void proceedToNextScreen() {
        try {
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                try {
                    Intent intent;
                    if (PreferenceManager.isLoggedIn()) {
                        intent = new Intent(SplashActivity.this, MainActivity.class);
                    } else {
                        intent = new Intent(SplashActivity.this, LoginActivity.class);
                    }
                    startActivity(intent);
                    finish();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }, SPLASH_DELAY);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
