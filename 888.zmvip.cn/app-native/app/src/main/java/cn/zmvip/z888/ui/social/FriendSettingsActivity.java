package cn.zmvip.z888.ui.social;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;


import com.google.android.material.textfield.TextInputEditText;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;

public class FriendSettingsActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextInputEditText etRemark;
    private com.google.android.material.button.MaterialButton btnSave;
    
    private ExecutorService executor;
    private int friendId;
    private String currentRemark;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_settings);
        
        executor = Executors.newSingleThreadExecutor();
        
        friendId = getIntent().getIntExtra("friend_id", 0);
        currentRemark = getIntent().getStringExtra("friend_remark");
        
        initViews();
        setupListeners();
        
        if (currentRemark != null && !currentRemark.isEmpty()) {
            etRemark.setText(currentRemark);
        }
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        etRemark = findViewById(R.id.etRemark);
        btnSave = findViewById(R.id.btnSave);
    }
    
    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());
        
        btnSave.setOnClickListener(v -> saveRemark());
    }
    
    private void saveRemark() {
        String remark = etRemark.getText() != null ? etRemark.getText().toString().trim() : "";
        
        btnSave.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.updateFriendRemark(friendId, remark);
                runOnUiThread(() -> {
                    btnSave.setEnabled(true);
                    if (response.isSuccess()) {
                        Toast.makeText(this, "保存成功", Toast.LENGTH_SHORT).show();
                        Intent resultIntent = new Intent();
                        resultIntent.putExtra("remark_updated", true);
                        resultIntent.putExtra("new_remark", remark);
                        setResult(RESULT_OK, resultIntent);
                        finish();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    btnSave.setEnabled(true);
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
