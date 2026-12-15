package cn.zmvip.z888.ui.social;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;

public class AddFriendRequestActivity extends BaseActivity {

    private ImageView ivAvatar;
    private TextView tvUsername;
    private TextView tvUserId;
    private TextView tvSignature;
    private EditText etVerification;
    private Button btnAddFriend;
    
    private int targetUserId;
    private String targetUsername;
    private String targetAvatar;
    private String targetSignature;
    private boolean isFriend;
    
    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_friend_request);
        
        executor = Executors.newSingleThreadExecutor();
        
        initViews();
        setupNavigation();
        getIntentData();
        loadUserData();
    }

    private void initViews() {
        ivAvatar = findViewById(R.id.ivAvatar);
        tvUsername = findViewById(R.id.tvUsername);
        tvUserId = findViewById(R.id.tvUserId);
        tvSignature = findViewById(R.id.tvSignature);
        etVerification = findViewById(R.id.etVerification);
        btnAddFriend = findViewById(R.id.btnAddFriend);
        
        btnAddFriend.setOnClickListener(v -> addFriend());
    }

    private void setupNavigation() {
        ImageView ivBack = findViewById(R.id.ivBack);
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }

    private void getIntentData() {
        Intent intent = getIntent();
        targetUserId = intent.getIntExtra("user_id", 0);
        targetUsername = intent.getStringExtra("username");
        targetAvatar = intent.getStringExtra("avatar");
        targetSignature = intent.getStringExtra("signature");
        isFriend = intent.getBooleanExtra("is_friend", false);
        
        if (isFriend) {
            Intent friendIntent = new Intent(this, FriendProfileActivity.class);
            friendIntent.putExtra("friend_id", targetUserId);
            startActivity(friendIntent);
            finish();
        }
    }

    private void loadUserData() {
        if (targetUserId > 0) {
            executor.execute(() -> {
                try {
                    ApiResponse<Map<String, Object>> response = ApiService.getUserInfo(targetUserId);
                    runOnUiThread(() -> {
                        if (response != null && response.isSuccess() && response.getData() != null) {
                            updateUI(response.getData());
                        } else {
                            updateUIWithIntentData();
                        }
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        updateUIWithIntentData();
                    });
                    e.printStackTrace();
                }
            });
        } else {
            updateUIWithIntentData();
        }
    }

    private void updateUI(Map<String, Object> userData) {
        if (userData.containsKey("username")) {
            targetUsername = (String) userData.get("username");
        }
        if (userData.containsKey("avatar")) {
            targetAvatar = (String) userData.get("avatar");
        }
        if (userData.containsKey("signature")) {
            targetSignature = (String) userData.get("signature");
        }
        updateUIWithIntentData();
    }

    private void updateUIWithIntentData() {
        tvUsername.setText(targetUsername != null ? targetUsername : "");
        tvUserId.setText("ID: " + targetUserId);
        tvSignature.setText(targetSignature != null ? targetSignature : "这个人很懒，什么都没写");
        
        if (ivAvatar != null && targetAvatar != null && !targetAvatar.isEmpty()) {
            String avatarUrl;
            if (targetAvatar.startsWith("http")) {
                avatarUrl = targetAvatar;
            } else {
                avatarUrl = ApiConfig.BASE_URL + targetAvatar;
            }
            Glide.with(this)
                    .load(avatarUrl)
                    .placeholder(R.mipmap.ic_launcher_round)
                    .error(R.mipmap.ic_launcher_round)
                    .centerCrop()
                    .into(ivAvatar);
        }
    }

    private void addFriend() {
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.sendFriendRequest(targetUserId);
                runOnUiThread(() -> {
                    if (response != null && response.isSuccess()) {
                        Toast.makeText(this, "好友申请已发送", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, 
                            response != null && response.getMessage() != null ? 
                                response.getMessage() : "发送失败", 
                            Toast.LENGTH_SHORT).show();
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
