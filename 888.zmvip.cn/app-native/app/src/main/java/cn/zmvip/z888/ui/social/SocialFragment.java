package cn.zmvip.z888.ui.social;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Friend;
import cn.zmvip.z888.ui.adapter.ChatListAdapter;
import cn.zmvip.z888.ui.adapter.FriendAdapter;

public class SocialFragment extends Fragment {
    
    private View cardNotifications;
    private TextView tvUnreadCount;
    
    private View tabChat;
    private View tabContacts;
    private TextView tvTabChat;
    private TextView tvTabContacts;
    private View viewTabChatIndicator;
    private View viewTabContactsIndicator;
    
    private RecyclerView rvChatList;
    private RecyclerView rvContactsList;
    
    private ExecutorService executor;
    private ChatListAdapter chatListAdapter;
    private FriendAdapter friendAdapter;
    
    private int currentTab = 0;
    private boolean isViewDestroyed = false;
    private Handler handler;
    private Runnable refreshRunnable;
    private static final long REFRESH_INTERVAL = 5000; // 5秒刷新一次聊天列表
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        try {
            return inflater.inflate(R.layout.fragment_social, container, false);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        try {
            isViewDestroyed = false;
            executor = Executors.newSingleThreadExecutor();
            handler = new Handler(Looper.getMainLooper());
            
            initViews(view);
            setupListeners();
            setupRecyclerViews();
            loadData();
            startAutoRefresh();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void initViews(View view) {
        if (view == null) return;
        
        cardNotifications = view.findViewById(R.id.cardNotifications);
        tvUnreadCount = view.findViewById(R.id.tvUnreadCount);
        
        tabChat = view.findViewById(R.id.tabChat);
        tabContacts = view.findViewById(R.id.tabContacts);
        tvTabChat = view.findViewById(R.id.tvTabChat);
        tvTabContacts = view.findViewById(R.id.tvTabContacts);
        viewTabChatIndicator = view.findViewById(R.id.viewTabChatIndicator);
        viewTabContactsIndicator = view.findViewById(R.id.viewTabContactsIndicator);
        
        rvChatList = view.findViewById(R.id.rvChatList);
        rvContactsList = view.findViewById(R.id.rvContactsList);
    }
    
    private void setupListeners() {
        if (cardNotifications != null) {
            cardNotifications.setOnClickListener(v -> {
                try {
                    if (getActivity() != null && !isViewDestroyed) {
                        Intent intent = new Intent(getActivity(), NotificationsActivity.class);
                        startActivity(intent);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
        
        if (tabChat != null) {
            tabChat.setOnClickListener(v -> switchTab(0));
        }
        if (tabContacts != null) {
            tabContacts.setOnClickListener(v -> switchTab(1));
        }
    }
    
    private void setupRecyclerViews() {
        if (getActivity() == null || isViewDestroyed) return;
        
        try {
            chatListAdapter = new ChatListAdapter();
            if (rvChatList != null) {
                rvChatList.setLayoutManager(new LinearLayoutManager(getActivity()));
                rvChatList.setAdapter(chatListAdapter);
            }
            
            chatListAdapter.setOnItemClickListener(friend -> {
                try {
                    if (getActivity() != null && !isViewDestroyed) {
                        Intent intent = new Intent(getActivity(), ChatActivity.class);
                        intent.putExtra("friend_id", friend.getId());
                        intent.putExtra("friend_name", friend.getDisplayName());
                        startActivity(intent);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
            
            friendAdapter = new FriendAdapter();
            if (rvContactsList != null) {
                rvContactsList.setLayoutManager(new LinearLayoutManager(getActivity()));
                rvContactsList.setAdapter(friendAdapter);
            }
            
            friendAdapter.setOnItemClickListener(new FriendAdapter.OnItemClickListener() {
                @Override
                public void onItemClick(Friend friend) {
                    try {
                        if (getActivity() != null && !isViewDestroyed) {
                            Intent intent = new Intent(getActivity(), FriendProfileActivity.class);
                            intent.putExtra("friend_id", friend.getId());
                            startActivity(intent);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                
                @Override
                public void onAccept(Friend friend) {
                }
                
                @Override
                public void onReject(Friend friend) {
                }
            });
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void switchTab(int tab) {
        if (getActivity() == null || isViewDestroyed) return;
        
        currentTab = tab;
        
        try {
            if (tab == 0) {
                if (tvTabChat != null) {
                    tvTabChat.setTextColor(ContextCompat.getColor(getActivity(), R.color.primary));
                    tvTabChat.setTypeface(null, android.graphics.Typeface.BOLD);
                }
                if (viewTabChatIndicator != null) {
                    viewTabChatIndicator.setBackgroundColor(ContextCompat.getColor(getActivity(), R.color.primary));
                }
                
                if (tvTabContacts != null) {
                    tvTabContacts.setTextColor(ContextCompat.getColor(getActivity(), R.color.text_secondary));
                    tvTabContacts.setTypeface(null, android.graphics.Typeface.NORMAL);
                }
                if (viewTabContactsIndicator != null) {
                    viewTabContactsIndicator.setBackgroundColor(android.graphics.Color.TRANSPARENT);
                }
                
                if (rvChatList != null) rvChatList.setVisibility(View.VISIBLE);
                if (rvContactsList != null) rvContactsList.setVisibility(View.GONE);
            } else {
                if (tvTabChat != null) {
                    tvTabChat.setTextColor(ContextCompat.getColor(getActivity(), R.color.text_secondary));
                    tvTabChat.setTypeface(null, android.graphics.Typeface.NORMAL);
                }
                if (viewTabChatIndicator != null) {
                    viewTabChatIndicator.setBackgroundColor(android.graphics.Color.TRANSPARENT);
                }
                
                if (tvTabContacts != null) {
                    tvTabContacts.setTextColor(ContextCompat.getColor(getActivity(), R.color.primary));
                    tvTabContacts.setTypeface(null, android.graphics.Typeface.BOLD);
                }
                if (viewTabContactsIndicator != null) {
                    viewTabContactsIndicator.setBackgroundColor(ContextCompat.getColor(getActivity(), R.color.primary));
                }
                
                if (rvChatList != null) rvChatList.setVisibility(View.GONE);
                if (rvContactsList != null) rvContactsList.setVisibility(View.VISIBLE);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void loadData() {
        if (executor == null || executor.isShutdown()) return;
        
        executor.execute(() -> {
            if (isViewDestroyed || getActivity() == null) return;
            
            try {
                ApiResponse<Integer> unreadResponse = ApiService.getUnreadCount();
                if (isViewDestroyed || getActivity() == null) return;
                
                if (unreadResponse != null && unreadResponse.isSuccess() && unreadResponse.getData() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (!isViewDestroyed && tvUnreadCount != null) {
                            tvUnreadCount.setText(unreadResponse.getData() + "条未读");
                        }
                    });
                }
                
                if (isViewDestroyed || getActivity() == null) return;
                
                ApiResponse<List<Friend>> friendsResponse = ApiService.getFriends();
                android.util.Log.d("SocialFragment", "friendsResponse.isSuccess(): " + (friendsResponse != null && friendsResponse.isSuccess()));
                
                if (isViewDestroyed || getActivity() == null) return;
                
                if (friendsResponse != null && friendsResponse.isSuccess() && friendsResponse.getData() != null) {
                    final int count = friendsResponse.getData().size();
                    android.util.Log.d("SocialFragment", "好友数量: " + count);
                    List<Friend> friends = friendsResponse.getData();
                    getActivity().runOnUiThread(() -> {
                        if (!isViewDestroyed) {
                            if (chatListAdapter != null) {
                                chatListAdapter.setData(friends);
                            }
                            if (friendAdapter != null) {
                                friendAdapter.setData(friends);
                            }
                        }
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
                android.util.Log.e("SocialFragment", "加载失败", e);
            }
        });
    }
    
    @Override
    public void onResume() {
        super.onResume();
        loadData();
        startAutoRefresh();
    }
    
    @Override
    public void onPause() {
        super.onPause();
        stopAutoRefresh();
    }
    
    private void startAutoRefresh() {
        if (refreshRunnable == null) {
            refreshRunnable = new Runnable() {
                @Override
                public void run() {
                    if (!isViewDestroyed) {
                        loadData();
                        if (handler != null && !isViewDestroyed) {
                            handler.postDelayed(this, REFRESH_INTERVAL);
                        }
                    }
                }
            };
        }
        if (handler != null && !isViewDestroyed) {
            handler.postDelayed(refreshRunnable, REFRESH_INTERVAL);
        }
    }
    
    private void stopAutoRefresh() {
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
        }
    }
    
    @Override
    public void onDestroyView() {
        isViewDestroyed = true;
        stopAutoRefresh();
        super.onDestroyView();
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
        executor = null;
        handler = null;
        refreshRunnable = null;
    }
}
