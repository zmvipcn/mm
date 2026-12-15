package cn.zmvip.z888.ui.social;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.bumptech.glide.Glide;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Friend;

public class FriendProfileActivity extends BaseActivity {
    
    private ImageView ivBack;
    private ImageView ivSettings;
    private ImageView ivAvatar;
    private TextView tvName;
    private TextView tvUsername;
    private TextView tvSignature;
    private TextView tvId;
    private TextView tvRealName;
    private TextView tvUsernameDisplay;
    private TextView tvPhone;
    private TextView tvEmail;
    private com.google.android.material.button.MaterialButton btnSendMessage;
    
    private ExecutorService executor;
    private int friendId;
    private Friend friend;
    
    private ActivityResultLauncher<Intent> friendSettingsLauncher;
    private boolean remarkUpdated = false;
    private String newRemarkValue = null;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_profile);
        
        executor = Executors.newSingleThreadExecutor();
        
        friendId = getIntent().getIntExtra("friend_id", 0);
        
        initViews();
        initActivityLaunchers();
        setupListeners();
        loadFriendInfo();
    }
    
    @Override
    public void finish() {
        if (remarkUpdated && newRemarkValue != null) {
            Intent resultIntent = new Intent();
            resultIntent.putExtra("remark_updated", true);
            resultIntent.putExtra("new_remark", newRemarkValue);
            setResult(RESULT_OK, resultIntent);
        }
        super.finish();
    }
    
    private void initActivityLaunchers() {
        friendSettingsLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    boolean updated = result.getData().getBooleanExtra("remark_updated", false);
                    String newRemark = result.getData().getStringExtra("new_remark");
                    if (updated && friend != null) {
                        friend.setRemark(newRemark);
                        updateUI(friend);
                        remarkUpdated = true;
                        newRemarkValue = newRemark;
                    }
                }
            }
        );
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        ivSettings = findViewById(R.id.ivSettings);
        ivAvatar = findViewById(R.id.ivAvatar);
        tvName = findViewById(R.id.tvName);
        tvUsername = findViewById(R.id.tvUsername);
        tvSignature = findViewById(R.id.tvSignature);
        tvId = findViewById(R.id.tvId);
        tvRealName = findViewById(R.id.tvRealName);
        tvUsernameDisplay = findViewById(R.id.tvUsernameDisplay);
        tvPhone = findViewById(R.id.tvPhone);
        tvEmail = findViewById(R.id.tvEmail);
        btnSendMessage = findViewById(R.id.btnSendMessage);
    }
    
    private void setupListeners() {
        ivBack.setOnClickListener(v -> finish());
        
        ivSettings.setOnClickListener(v -> {
            if (friend != null) {
                Intent intent = new Intent(this, FriendSettingsActivity.class);
                intent.putExtra("friend_id", friendId);
                intent.putExtra("friend_name", friend.getDisplayName());
                intent.putExtra("friend_remark", friend.getRemark());
                friendSettingsLauncher.launch(intent);
            }
        });
        
        btnSendMessage.setOnClickListener(v -> {
            if (friend != null) {
                Intent intent = new Intent(this, ChatActivity.class);
                intent.putExtra("friend_id", friendId);
                intent.putExtra("friend_name", friend.getDisplayName());
                startActivity(intent);
                finish();
            }
        });
    }
    
    private void loadFriendInfo() {
        executor.execute(() -> {
            try {
                ApiResponse<java.util.List<Friend>> response = ApiService.getFriends();
                if (response.isSuccess() && response.getData() != null) {
                    for (Friend f : response.getData()) {
                        if (f.getId() == friendId) {
                            friend = f;
                            break;
                        }
                    }
                    
                    if (friend != null) {
                        runOnUiThread(() -> updateUI(friend));
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "加载失败", Toast.LENGTH_SHORT).show());
            }
        });
    }
    
    private void updateUI(Friend friend) {
        if (friend.getAvatar() != null && !friend.getAvatar().isEmpty()) {
            try {
                String avatarUrl = friend.getAvatar();
                if (!avatarUrl.startsWith("http")) {
                    avatarUrl = cn.zmvip.z888.api.ApiConfig.BASE_URL + avatarUrl;
                }
                Glide.with(this)
                        .load(avatarUrl)
                        .placeholder(R.mipmap.ic_launcher_round)
                        .error(R.mipmap.ic_launcher_round)
                        .circleCrop()
                        .into(ivAvatar);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        
        tvName.setText(friend.getDisplayName());
        
        String usernameText = friend.getUsername();
        if (friend.getRealName() != null && !friend.getRealName().isEmpty()) {
            usernameText = friend.getUsername();
        }
        tvUsername.setText(usernameText);
        
        if (friend.getSignature() != null && !friend.getSignature().isEmpty()) {
            tvSignature.setText(friend.getSignature());
            tvSignature.setVisibility(android.view.View.VISIBLE);
        } else {
            tvSignature.setVisibility(android.view.View.GONE);
        }
        
        tvId.setText(String.valueOf(friend.getId()));
        
        if (tvRealName != null) {
            if (friend.getRealName() != null && !friend.getRealName().isEmpty()) {
                tvRealName.setText(friend.getRealName());
            } else {
                tvRealName.setText("未设置");
            }
        }
        
        if (tvUsernameDisplay != null) {
            tvUsernameDisplay.setText(friend.getUsername());
        }
        
        if (friend.getPhone() != null && !friend.getPhone().isEmpty()) {
            tvPhone.setText(friend.getPhone());
        } else {
            tvPhone.setText("未设置");
        }
        
        if (friend.getEmail() != null && !friend.getEmail().isEmpty()) {
            tvEmail.setText(friend.getEmail());
        } else {
            tvEmail.setText("未设置");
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
