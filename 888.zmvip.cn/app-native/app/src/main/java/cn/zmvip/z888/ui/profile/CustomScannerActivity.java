package cn.zmvip.z888.ui.profile;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.BarcodeView;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.ui.social.AddFriendRequestActivity;

public class CustomScannerActivity extends BaseActivity {
    
    private static final int CAMERA_PERMISSION_REQUEST_CODE = 100;
    
    private String scanMode = "login";
    private ExecutorService executor;
    private BarcodeView barcodeView;
    private String currentSessionId = null;
    
    private BarcodeCallback callback = new BarcodeCallback() {
        @Override
        public void barcodeResult(BarcodeResult result) {
            if (result.getText() != null) {
                barcodeView.pause();
                handleScanResult(result.getText());
            }
        }
        
        @Override
        public void possibleResultPoints(java.util.List resultPoints) {
        }
    };
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_custom_scanner);
        
        executor = Executors.newSingleThreadExecutor();
        
        if (getIntent() != null && getIntent().hasExtra("scan_mode")) {
            scanMode = getIntent().getStringExtra("scan_mode");
        }
        
        initViews();
        setupNavigation();
        startScan();
    }
    
    private void initViews() {
        TextView tvTitle = findViewById(R.id.tvTitle);
        barcodeView = findViewById(R.id.barcode_view);
        
        if (tvTitle != null) {
            if ("add_friend".equals(scanMode)) {
                tvTitle.setText("扫一扫");
            } else {
                tvTitle.setText("扫码登录网站");
            }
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
            barcodeView.decodeContinuous(callback);
        }
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, 
            @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                barcodeView.decodeContinuous(callback);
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
                resumeScan();
            }
        } catch (Exception e) {
            Toast.makeText(this, "二维码解析失败", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
            resumeScan();
        }
    }
    
    private void showConfirmDialog() {
        finish();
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
    
    private void resumeScan() {
        currentSessionId = null;
        if (barcodeView != null) {
            barcodeView.resume();
            barcodeView.decodeContinuous(callback);
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        if (barcodeView != null) {
            barcodeView.resume();
        }
    }
    
    @Override
    protected void onPause() {
        super.onPause();
        if (barcodeView != null) {
            barcodeView.pause();
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
