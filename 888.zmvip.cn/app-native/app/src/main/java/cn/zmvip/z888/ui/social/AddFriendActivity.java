package cn.zmvip.z888.ui.social;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Friend;
import cn.zmvip.z888.ui.adapter.FriendAdapter;

public class AddFriendActivity extends BaseActivity {

    private EditText etSearchKeyword;
    private Button btnSearch;
    private RecyclerView rvSearchResults;
    private FriendAdapter friendAdapter;
    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_friend);

        etSearchKeyword = findViewById(R.id.etSearchKeyword);
        btnSearch = findViewById(R.id.btnSearch);
        rvSearchResults = findViewById(R.id.rvSearchResults);

        executor = Executors.newSingleThreadExecutor();

        setupNavigation();

        friendAdapter = new FriendAdapter();
        friendAdapter.setOnItemClickListener(new FriendAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(Friend friend) {
                openFriendRequest(friend);
            }
            
            @Override
            public void onAccept(Friend friend) {
            }
            
            @Override
            public void onReject(Friend friend) {
            }
        });
        rvSearchResults.setLayoutManager(new LinearLayoutManager(this));
        rvSearchResults.setAdapter(friendAdapter);

        btnSearch.setOnClickListener(v -> searchUsers());
    }

    private void setupNavigation() {
        ImageView ivBack = findViewById(R.id.ivBack);
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }

    private void openFriendRequest(Friend friend) {
        executor.execute(() -> {
            try {
                ApiResponse<List<Map<String, Object>>> response = ApiService.checkFriendStatus(friend.getId());
                runOnUiThread(() -> {
                    boolean isFriend = false;
                    if (response != null && response.isSuccess() && response.getData() != null && !response.getData().isEmpty()) {
                        Map<String, Object> data = response.getData().get(0);
                        isFriend = data.containsKey("is_friend") && 
                            Boolean.TRUE.equals(data.get("is_friend"));
                    }
                    
                    if (isFriend) {
                        Intent intent = new Intent(this, FriendProfileActivity.class);
                        intent.putExtra("friend_id", friend.getId());
                        startActivity(intent);
                    } else {
                        Intent intent = new Intent(this, AddFriendRequestActivity.class);
                        intent.putExtra("user_id", friend.getId());
                        intent.putExtra("username", friend.getUsername());
                        intent.putExtra("avatar", friend.getAvatar());
                        intent.putExtra("signature", friend.getSignature());
                        startActivity(intent);
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    Intent intent = new Intent(this, AddFriendRequestActivity.class);
                    intent.putExtra("user_id", friend.getId());
                    intent.putExtra("username", friend.getUsername());
                    intent.putExtra("avatar", friend.getAvatar());
                    intent.putExtra("signature", friend.getSignature());
                    startActivity(intent);
                });
                e.printStackTrace();
            }
        });
    }

    private void searchUsers() {
        String keyword = etSearchKeyword.getText().toString().trim();
        if (keyword.isEmpty()) {
            Toast.makeText(this, "请输入搜索关键词", Toast.LENGTH_SHORT).show();
            return;
        }

        executor.execute(() -> {
            try {
                ApiResponse<List<Map<String, Object>>> response = ApiService.searchUser(keyword);
                runOnUiThread(() -> {
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        updateSearchResults(response.getData());
                    } else {
                        Toast.makeText(this, "搜索失败：" + (response != null ? response.getMessage() : "未知错误"), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    Toast.makeText(this, "搜索失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void updateSearchResults(List<Map<String, Object>> users) {
        List<cn.zmvip.z888.model.Friend> friendList = new ArrayList<>();
        for (Map<String, Object> item : users) {
            cn.zmvip.z888.model.Friend friend = new cn.zmvip.z888.model.Friend();
            if (item.containsKey("id")) {
                Object idObj = item.get("id");
                if (idObj instanceof Number) {
                    friend.setId(((Number) idObj).intValue());
                }
            }
            if (item.containsKey("username")) {
                friend.setUsername((String) item.get("username"));
            }
            if (item.containsKey("realName")) {
                friend.setRealName((String) item.get("realName"));
            }
            if (item.containsKey("avatar")) {
                friend.setAvatar((String) item.get("avatar"));
            }
            if (item.containsKey("phone")) {
                friend.setPhone((String) item.get("phone"));
            }
            if (item.containsKey("email")) {
                friend.setEmail((String) item.get("email"));
            }
            if (item.containsKey("signature")) {
                friend.setSignature((String) item.get("signature"));
            }
            friendList.add(friend);
        }
        friendAdapter.setData(friendList);
        if (friendList.isEmpty()) {
            Toast.makeText(this, "未找到相关用户", Toast.LENGTH_SHORT).show();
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
