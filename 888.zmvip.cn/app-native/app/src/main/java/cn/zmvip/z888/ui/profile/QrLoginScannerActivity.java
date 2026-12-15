package cn.zmvip.z888.ui.profile;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.ui.social.AddFriendRequestActivity;

public class QrLoginScannerActivity extends BaseActivity {
    
    private static final int CAMERA_PERMISSION_REQUEST_CODE = 100;
    
    private String currentSessionId = null;
    private String scanMode = "login";
    private ExecutorService executor;
    
    private final androidx.activity.result.ActivityResultLauncher<ScanOptions> scanLauncher =
            registerForActivityResult(new ScanContract(), result -> {
                if (result.getContents() != null) {
                    handleScanResult(result.getContents());
                } else {
                    finish();
                }
            });
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qr_login_scanner);
        
        executor = Executors.newSingleThreadExecutor();
        
        if (getIntent() != null && getIntent().hasExtra("scan_mode")) {
            scanMode = getIntent().getStringExtra("scan_mode");
        }
        
        initViews();
        setupNavigation();
        if (!"add_friend".equals(scanMode)) {
            startScan();
        }
    }
    
    private void initViews() {
        Button btnScan = findViewById(R.id.btnScan);
        LinearLayout llConfirm = findViewById(R.id.llConfirm);
        Button btnCancel = findViewById(R.id.btnCancel);
        Button btnConfirm = findViewById(R.id.btnConfirm);
        TextView tvTitle = findViewById(R.id.tvTitle);
        
        if (tvTitle != null) {
            if ("add_friend".equals(scanMode)) {
                tvTitle.setText("扫一扫");
            } else {
                tvTitle.setText("扫码登录网站");
            }
        }
        
        if ("add_friend".equals(scanMode)) {
            // 如果是添加好友模式，直接开始扫描
            startScan();
        } else {
            // 否则显示中间页面
            if (btnScan != null) {
                btnScan.setOnClickListener(v -> startScan());
            }
        }
        
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> cancelConfirm());
        }
        
        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> confirmLogin());
        }
    }
    
    private void setupNavigation() {
        ImageView ivBack = findViewById(R.id.ivBack);
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void startScan() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) 
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, 
                    new String[]{Manifest.permission.CAMERA}, 
                    CAMERA_PERMISSION_REQUEST_CODE);
        } else {
            launchScanner();
        }
    }
    
    private void launchScanner() {
        ScanOptions options = new ScanOptions();
        options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
        if ("add_friend".equals(scanMode)) {
            options.setPrompt("扫描二维码");
        } else {
            options.setPrompt("扫描网站登录二维码");
        }
        options.setCameraId(0);
        options.setBeepEnabled(true);
        options.setBarcodeImageEnabled(true);
        options.setOrientationLocked(true);
        options.setCaptureActivity(RotatedCaptureActivity.class);
        scanLauncher.launch(options);
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, 
            @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchScanner();
            } else {
                Toast.makeText(this, "需要相机权限才能扫描二维码", Toast.LENGTH_SHORT).show();
                finish();
            }
        }
    }
    
    private void handleScanResult(String content) {
        try {
            if (content.startsWith("qr-login:") || content.startsWith("qr_login:")) {
                String prefix = content.startsWith("qr-login:") ? "qr-login:" : "qr_login:";
                currentSessionId = content.substring(prefix.length());
                showConfirmDialog();
            } else if (content.startsWith("user:")) {
                String userIdStr = content.substring("user:".length());
                int userId = Integer.parseInt(userIdStr);
                checkAndOpenAddFriend(userId);
            } else {
                Toast.makeText(this, "无效的二维码", Toast.LENGTH_SHORT).show();
                finish();
            }
        } catch (Exception e) {
            Toast.makeText(this, "二维码解析失败", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
            finish();
        }
    }
    
    private void checkAndOpenAddFriend(int userId) {
        executor.execute(() -> {
            try {
                ApiResponse<List<Map<String, Object>>> response = ApiService.checkFriendStatus(userId);
                runOnUiThread(() -> {
                    boolean isFriend = false;
                    if (response != null && response.isSuccess() && response.getData() != null && !response.getData().isEmpty()) {
                        Map<String, Object> data = response.getData().get(0);
                        isFriend = data.containsKey("is_friend") && 
                            Boolean.TRUE.equals(data.get("is_friend"));
                    }
                    
                    if (isFriend) {
                        Intent intent = new Intent(this, cn.zmvip.z888.ui.social.FriendProfileActivity.class);
                        intent.putExtra("friend_id", userId);
                        startActivity(intent);
                    } else {
                        Intent intent = new Intent(this, AddFriendRequestActivity.class);
                        intent.putExtra("user_id", userId);
                        startActivity(intent);
                    }
                    finish();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    Intent intent = new Intent(this, AddFriendRequestActivity.class);
                    intent.putExtra("user_id", userId);
                    startActivity(intent);
                    finish();
                });
                e.printStackTrace();
            }
        });
    }
    
    private void showConfirmDialog() {
        LinearLayout llConfirm = findViewById(R.id.llConfirm);
        TextView tvSessionId = findViewById(R.id.tvSessionId);
        Button btnScan = findViewById(R.id.btnScan);
        
        if (tvSessionId != null) {
            tvSessionId.setText("会话ID: " + currentSessionId);
        }
        
        if (llConfirm != null) {
            llConfirm.setVisibility(View.VISIBLE);
        }
        
        if (btnScan != null) {
            btnScan.setVisibility(View.GONE);
        }
    }
    
    private void cancelConfirm() {
        currentSessionId = null;
        LinearLayout llConfirm = findViewById(R.id.llConfirm);
        Button btnScan = findViewById(R.id.btnScan);
        
        if (llConfirm != null) {
            llConfirm.setVisibility(View.GONE);
        }
        
        if (btnScan != null) {
            btnScan.setVisibility(View.VISIBLE);
        }
        finish();
    }
    
    private void confirmLogin() {
        if (currentSessionId == null) {
            Toast.makeText(this, "请先扫描二维码", Toast.LENGTH_SHORT).show();
            return;
        }
        
        executor.execute(() -> {
            try {
                int userId = cn.zmvip.z888.utils.PreferenceManager.getUserId();
                ApiResponse<Object> response = ApiService.confirmQrLogin(currentSessionId, userId);
                
                runOnUiThread(() -> {
                    if (response.isSuccess()) {
                        Toast.makeText(this, "登录确认成功", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, response.getMessage() != null ? 
                                response.getMessage() : "确认登录失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "网络错误: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
                e.printStackTrace();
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
