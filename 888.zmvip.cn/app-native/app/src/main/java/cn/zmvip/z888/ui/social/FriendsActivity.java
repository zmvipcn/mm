package cn.zmvip.z888.ui.social;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import cn.zmvip.z888.BaseActivity;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Friend;
import cn.zmvip.z888.ui.adapter.FriendAdapter;

public class FriendsActivity extends BaseActivity {
    
    private RecyclerView recyclerView;
    private FriendAdapter adapter;
    private ProgressBar progressBar;
    private TextView tvEmpty;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friends);
        
        try {
            initViews();
            loadFriends();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void initViews() {
        try {
            ImageView ivBack = findViewById(R.id.ivBack);
            if (ivBack != null) {
                ivBack.setOnClickListener(v -> {
                    try {
                        finish();
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                });
            }
            
            progressBar = findViewById(R.id.progressBar);
            tvEmpty = findViewById(R.id.tvEmpty);
            
            recyclerView = findViewById(R.id.recyclerView);
            if (recyclerView != null) {
                recyclerView.setLayoutManager(new LinearLayoutManager(this));
                adapter = new FriendAdapter();
                recyclerView.setAdapter(adapter);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void loadFriends() {
        if (progressBar != null) {
            progressBar.setVisibility(View.VISIBLE);
        }
        if (recyclerView != null) {
            recyclerView.setVisibility(View.GONE);
        }
        if (tvEmpty != null) {
            tvEmpty.setVisibility(View.GONE);
        }
        
        executorService.execute(() -> {
            try {
                android.util.Log.d("FriendsActivity", "开始获取好友列表...");
                ApiResponse<List<Friend>> response = ApiService.getFriends();
                android.util.Log.d("FriendsActivity", "API响应: " + (response != null ? "success=" + response.isSuccess() + ", data=" + response.getData() : "null"));
                
                handler.post(() -> {
                    if (progressBar != null) {
                        progressBar.setVisibility(View.GONE);
                    }
                    
                    if (response != null) {
                        if (response.isSuccess()) {
                            List<Friend> friends = response.getData();
                            android.util.Log.d("FriendsActivity", "好友数量: " + (friends != null ? friends.size() : 0));
                            
                            if (friends != null && !friends.isEmpty()) {
                                if (recyclerView != null) {
                                    recyclerView.setVisibility(View.VISIBLE);
                                }
                                if (adapter != null) {
                                    adapter.setData(friends);
                                }
                            } else {
                                if (tvEmpty != null) {
                                    tvEmpty.setVisibility(View.VISIBLE);
                                    tvEmpty.setText("暂无好友");
                                }
                            }
                        } else {
                            String errorMsg = response.getMessage() != null ? response.getMessage() : "加载失败";
                            android.util.Log.e("FriendsActivity", "API失败: " + errorMsg);
                            if (tvEmpty != null) {
                                tvEmpty.setVisibility(View.VISIBLE);
                                tvEmpty.setText("加载失败: " + errorMsg);
                            }
                        }
                    } else {
                        if (tvEmpty != null) {
                            tvEmpty.setVisibility(View.VISIBLE);
                            tvEmpty.setText("加载失败: 响应为空");
                        }
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                android.util.Log.e("FriendsActivity", "异常: ", e);
                handler.post(() -> {
                    if (progressBar != null) {
                        progressBar.setVisibility(View.GONE);
                    }
                    if (tvEmpty != null) {
                        tvEmpty.setVisibility(View.VISIBLE);
                        tvEmpty.setText("加载失败: " + e.getMessage());
                    }
                });
            }
        });
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        loadFriends();
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        executorService.shutdown();
    }
}
