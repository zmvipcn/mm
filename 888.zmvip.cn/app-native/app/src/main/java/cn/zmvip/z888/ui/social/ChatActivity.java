package cn.zmvip.z888.ui.social;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import cn.zmvip.z888.BaseActivity;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.ChatMessage;
import cn.zmvip.z888.model.WebSocketMessage;
import cn.zmvip.z888.service.WebSocketManager;
import cn.zmvip.z888.ui.adapter.MessageAdapter;
import cn.zmvip.z888.utils.PreferenceManager;
import com.google.gson.Gson;

public class ChatActivity extends BaseActivity {
    
    private ImageView ivBack;
    private ImageView ivMenu;
    private TextView tvTitle;
    private TextView tvUnreadHint;
    private RecyclerView rvMessages;
    private EditText etMessage;
    private ImageButton btnEmoji;
    private ImageButton btnImage;
    private MaterialButton btnSend;
    private View emojiPanel;
    private RecyclerView rvEmoji;
    
    private ExecutorService executor;
    private MessageAdapter messageAdapter;
    private EmojiAdapter emojiAdapter;
    private int friendId;
    private String friendName;
    private int currentUserId;
    private WebSocketManager webSocketManager;
    private WebSocketManager.MessageListener webSocketListener;
    private Gson gson;
    
    private Handler handler;
    private RefreshRunnable refreshRunnable;
    private static final long REFRESH_INTERVAL = 30000; // 30秒刷新一次，避免和WebSocket冲突
    private int lastMessageId = 0;
    private boolean isActivityDestroyed = false;
    private boolean isLoadingMessages = false;
    private boolean userScrolled = false; // 标记用户是否手动滚动过
    
    private Uri cameraImageUri;
    private ActivityResultLauncher<String> requestPermissionLauncher;
    private ActivityResultLauncher<Intent> pickImageLauncher;
    private ActivityResultLauncher<Intent> takePhotoLauncher;
    private ActivityResultLauncher<Intent> friendProfileLauncher;
    
    private static final String[] EMOJIS = {
        "😀", "😂", "🤣", "😃", "😄", "😅", "😆", "😉",
        "😊", "😋", "😎", "😍", "😘", "🥰", "😗", "😙",
        "😚", "🙂", "🤗", "🤩", "😜", "😝", "😛", "🤑",
        "🤪", "😏", "😒", "🙄", "😬", "🤥", "😌", "😔",
        "😪", "🤤", "😴", "😷", "🤒", "🤕", "🤢", "🤮",
        "🤧", "😇", "🥳", "🥺", "😢", "😭", "😤", "😠",
        "😡", "🤬", "😈", "👿", "💀", "☠️", "💩", "🤡",
        "👹", "👺", "👻", "👽", "👾", "🤖", "🎃", "😺"
    };
    
    private static class RefreshRunnable implements Runnable {
        private final WeakReference<ChatActivity> activityRef;
        
        RefreshRunnable(ChatActivity activity) {
            activityRef = new WeakReference<>(activity);
        }
        
        @Override
        public void run() {
            ChatActivity activity = activityRef.get();
            if (activity != null && !activity.isActivityDestroyed) {
                activity.refreshNewMessages();
                if (activity.handler != null && !activity.isActivityDestroyed) {
                    activity.handler.postDelayed(this, REFRESH_INTERVAL);
                }
            }
        }
    }
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);
        
        friendId = getIntent().getIntExtra("friend_id", 0);
        friendName = getIntent().getStringExtra("friend_name");
        currentUserId = PreferenceManager.getUserId();
        isActivityDestroyed = false;
        
        initActivityResultLaunchers();
        executor = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());
        gson = new Gson();
        
        initWebSocket();
        initViews();
        setupRecyclerView();
        setupListeners();
        loadMessages();
        startMessageRefresh();
    }
    
    private void initActivityResultLaunchers() {
        requestPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (isGranted) {
                        showImagePickerDialog();
                    }
                }
        );
        
        pickImageLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri imageUri = result.getData().getData();
                        if (imageUri != null) {
                            sendImage(imageUri);
                        }
                    }
                }
        );
        
        takePhotoLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && cameraImageUri != null) {
                        sendImage(cameraImageUri);
                    }
                }
        );
        
        friendProfileLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        boolean remarkUpdated = result.getData().getBooleanExtra("remark_updated", false);
                        String newRemark = result.getData().getStringExtra("new_remark");
                        if (remarkUpdated && newRemark != null && !newRemark.isEmpty()) {
                            friendName = newRemark;
                            if (tvTitle != null) {
                                tvTitle.setText(friendName);
                            }
                        }
                    }
                }
        );
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        ivMenu = findViewById(R.id.ivMenu);
        tvTitle = findViewById(R.id.tvTitle);
        tvUnreadHint = findViewById(R.id.tvUnreadHint);
        rvMessages = findViewById(R.id.rvMessages);
        etMessage = findViewById(R.id.etMessage);
        btnEmoji = findViewById(R.id.btnEmoji);
        btnImage = findViewById(R.id.btnImage);
        btnSend = findViewById(R.id.btnSend);
        emojiPanel = findViewById(R.id.emojiPanel);
        rvEmoji = findViewById(R.id.rvEmoji);
        
        if (tvTitle != null && friendName != null) {
            tvTitle.setText(friendName);
        }
    }
    
    private List<ChatMessage> allMessages = new ArrayList<>();
    private Set<Integer> messageIdSet = new HashSet<>();
    private LinearLayoutManager layoutManager;
    
    private void setupRecyclerView() {
        try {
            messageAdapter = new MessageAdapter();
            if (rvMessages != null) {
                layoutManager = new LinearLayoutManager(this);
                rvMessages.setLayoutManager(layoutManager);
                rvMessages.setAdapter(messageAdapter);
                
                // 监听用户滚动
                rvMessages.addOnScrollListener(new RecyclerView.OnScrollListener() {
                    @Override
                    public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                        super.onScrollStateChanged(recyclerView, newState);
                        // 标记用户手动滚动过
                        if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                            userScrolled = true;
                        }
                    }
                    
                    @Override
                    public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                        super.onScrolled(recyclerView, dx, dy);
                        // 实时更新未读消息提示
                        updateUnreadHint();
                    }
                });
            }
            
            emojiAdapter = new EmojiAdapter();
            if (rvEmoji != null) {
                rvEmoji.setLayoutManager(new GridLayoutManager(this, 8));
                rvEmoji.setAdapter(emojiAdapter);
            }
            
            if (emojiAdapter != null) {
                emojiAdapter.setOnEmojiClickListener(emoji -> {
                    if (etMessage != null) {
                        etMessage.append(emoji);
                    }
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void setupListeners() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
        
        if (ivMenu != null) {
            ivMenu.setOnClickListener(v -> showMenu());
        }
        
        if (tvUnreadHint != null) {
            tvUnreadHint.setOnClickListener(v -> {
                if (rvMessages != null) {
                    rvMessages.scrollToPosition(0);
                }
            });
        }
        
        if (btnSend != null) {
            btnSend.setOnClickListener(v -> sendMessage());
        }
        
        if (btnEmoji != null && emojiPanel != null) {
            btnEmoji.setOnClickListener(v -> {
                if (emojiPanel.getVisibility() == View.VISIBLE) {
                    emojiPanel.setVisibility(View.GONE);
                } else {
                    emojiPanel.setVisibility(View.VISIBLE);
                }
            });
        }
        
        if (btnImage != null) {
            btnImage.setOnClickListener(v -> checkPermissionAndShowPicker());
        }
        
        if (etMessage != null) {
            etMessage.setOnKeyListener((v, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN) {
                    sendMessage();
                    return true;
                }
                return false;
            });
        }
    }
    
    private void checkPermissionAndShowPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) 
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.READ_MEDIA_IMAGES);
                return;
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) 
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE);
                return;
            }
        }
        
        showImagePickerDialog();
    }
    
    private void showImagePickerDialog() {
        String[] items = {"拍照", "从相册选择"};
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("选择图片");
        builder.setItems(items, (dialog, which) -> {
            if (which == 0) {
                takePhoto();
            } else {
                pickImageFromGallery();
            }
        });
        builder.show();
    }
    
    private void takePhoto() {
        try {
            File photoFile = new File(getExternalFilesDir(null), "photo_" + System.currentTimeMillis() + ".jpg");
            cameraImageUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
            
            Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
            takePhotoLauncher.launch(takePictureIntent);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void pickImageFromGallery() {
        try {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pickImageLauncher.launch(intent);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void sendImage(Uri imageUri) {
        if (imageUri == null || executor == null || executor.isShutdown() || isActivityDestroyed) return;
        
        userScrolled = false; // 重置滚动标记，发送图片后自动滚动到底部
        
        executor.execute(() -> {
            if (isActivityDestroyed) return;
            
            try {
                // 从URI复制文件到应用缓存目录
                File imageFile = null;
                try {
                    android.util.Log.d("ChatActivity", "开始处理图片URI: " + imageUri);
                    
                    // 创建缓存文件
                    String fileName = "chat_image_" + System.currentTimeMillis() + ".jpg";
                    imageFile = new File(getCacheDir(), fileName);
                    
                    // 从URI复制内容到文件
                    java.io.InputStream inputStream = getContentResolver().openInputStream(imageUri);
                    if (inputStream == null) {
                        throw new Exception("无法打开图片输入流");
                    }
                    
                    java.io.OutputStream outputStream = new java.io.FileOutputStream(imageFile);
                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    while ((bytesRead = inputStream.read(buffer)) != -1) {
                        outputStream.write(buffer, 0, bytesRead);
                    }
                    outputStream.flush();
                    outputStream.close();
                    inputStream.close();
                    
                    android.util.Log.d("ChatActivity", "图片文件已保存到: " + imageFile.getAbsolutePath());
                } catch (Exception e) {
                    android.util.Log.e("ChatActivity", "处理图片失败", e);
                    e.printStackTrace();
                }
                
                if (imageFile == null || !imageFile.exists()) {
                    runOnUiThread(() -> {
                    Toast.makeText(ChatActivity.this, "无法获取图片文件", Toast.LENGTH_SHORT).show();
                });
                    return;
                }
                
                ApiResponse<List<ChatMessage>> response = ApiService.uploadImage(friendId, imageFile);
                
                if (response != null && response.isSuccess() && response.getData() != null && !response.getData().isEmpty()) {
                    runOnUiThread(() -> {
                        if (isActivityDestroyed || messageAdapter == null || rvMessages == null) return;
                        
                        for (ChatMessage message : response.getData()) {
                            if (!messageIdSet.contains(message.getId())) {
                                messageAdapter.addMessage(message);
                                allMessages.add(message);
                                messageIdSet.add(message.getId());
                                if (message.getId() > lastMessageId) {
                                    lastMessageId = message.getId();
                                }
                            }
                        }
                        rvMessages.scrollToPosition(messageAdapter.getItemCount() - 1);
                    });
                } else {
                    runOnUiThread(() -> {
                        Toast.makeText(ChatActivity.this, 
                            response != null && response.getMessage() != null ? 
                                response.getMessage() : "图片发送失败", 
                            Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    Toast.makeText(ChatActivity.this, "图片发送失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void showMenu() {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getFriendMute(friendId);
                final boolean isMuted = response != null && response.isSuccess() && response.getData() != null 
                    && ((Number) response.getData().getOrDefault("mute", 0)).intValue() == 1;
                
                runOnUiThread(() -> {
                    String[] items = {"查看聊天记录", isMuted ? "取消消息免打扰" : "消息免打扰", "好友资料"};
                    AlertDialog.Builder builder = new AlertDialog.Builder(this);
                    builder.setTitle("更多选项");
                    builder.setItems(items, (dialog, which) -> {
                        switch (which) {
                            case 0:
                                Toast.makeText(this, "查看聊天记录功能开发中", Toast.LENGTH_SHORT).show();
                                break;
                            case 1:
                                toggleMute(isMuted);
                                break;
                            case 2:
                                try {
                                    Intent intent = new Intent(this, FriendProfileActivity.class);
                                    intent.putExtra("friend_id", friendId);
                                    friendProfileLauncher.launch(intent);
                                } catch (Exception ex) {
                                    ex.printStackTrace();
                                }
                                break;
                        }
                    });
                    builder.show();
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    String[] items = {"查看聊天记录", "消息免打扰", "好友资料"};
                    AlertDialog.Builder builder = new AlertDialog.Builder(this);
                    builder.setTitle("更多选项");
                    builder.setItems(items, (dialog, which) -> {
                        switch (which) {
                            case 0:
                                Toast.makeText(this, "查看聊天记录功能开发中", Toast.LENGTH_SHORT).show();
                                break;
                            case 1:
                                Toast.makeText(this, "获取状态失败", Toast.LENGTH_SHORT).show();
                                break;
                            case 2:
                                try {
                                    Intent intent = new Intent(this, FriendProfileActivity.class);
                                    intent.putExtra("friend_id", friendId);
                                    friendProfileLauncher.launch(intent);
                                } catch (Exception ex) {
                                    ex.printStackTrace();
                                }
                                break;
                        }
                    });
                    builder.show();
                });
            }
        });
    }
    
    private void toggleMute(boolean currentMute) {
        final int newMute = currentMute ? 0 : 1;
        
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.setFriendMute(friendId, newMute);
                runOnUiThread(() -> {
                    if (response != null && response.isSuccess()) {
                        Toast.makeText(this, newMute == 1 ? "已开启消息免打扰" : "已取消消息免打扰", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "操作失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    Toast.makeText(this, "操作失败", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void loadMessages() {
        if (executor == null || executor.isShutdown() || isActivityDestroyed || isLoadingMessages) return;
        
        isLoadingMessages = true;
        userScrolled = false; // 重置滚动标记
        
        executor.execute(() -> {
            if (isActivityDestroyed) return;
            
            try {
                ApiResponse<List<ChatMessage>> response = ApiService.getMessages(friendId, 0);
                if (isActivityDestroyed) return;
                
                if (response != null && response.isSuccess() && response.getData() != null) {
                    runOnUiThread(() -> {
                        if (isActivityDestroyed || messageAdapter == null || rvMessages == null) return;
                        
                        allMessages = response.getData();
                        messageIdSet.clear();
                        int maxId = 0;
                        for (ChatMessage msg : allMessages) {
                            messageIdSet.add(msg.getId());
                            if (msg.getId() > maxId) {
                                maxId = msg.getId();
                            }
                        }
                        lastMessageId = maxId; // 确保lastMessageId是最大的消息ID
                        messageAdapter.setData(allMessages, currentUserId);
                        
                        // 初始显示未读消息提示
                        updateUnreadHint();
                        
                        if (!allMessages.isEmpty()) {
                            // 只有初始加载时才滚动到底部
                            rvMessages.scrollToPosition(allMessages.size() - 1);
                        }
                        isLoadingMessages = false;
                    });
                } else {
                    isLoadingMessages = false;
                }
            } catch (Exception e) {
                e.printStackTrace();
                isLoadingMessages = false;
            }
        });
    }
    
    private void updateUnreadHint() {
        if (layoutManager == null || tvUnreadHint == null || allMessages == null || allMessages.isEmpty()) {
            if (tvUnreadHint != null) {
                tvUnreadHint.setVisibility(View.GONE);
            }
            return;
        }
        
        int firstVisiblePosition = layoutManager.findFirstVisibleItemPosition();
        int lastVisiblePosition = layoutManager.findLastVisibleItemPosition();
        
        int unreadCount = 0;
        for (int i = 0; i < allMessages.size(); i++) {
            ChatMessage msg = allMessages.get(i);
            if (msg.getFromUserId() != currentUserId && msg.getIsRead() == 0) {
                // 只统计在可见区域之上的未读消息
                if (i < firstVisiblePosition) {
                    unreadCount++;
                }
            }
        }
        
        if (unreadCount > 0) {
            tvUnreadHint.setText("还有 " + unreadCount + " 条未读消息");
            tvUnreadHint.setVisibility(View.VISIBLE);
        } else {
            tvUnreadHint.setVisibility(View.GONE);
        }
    }
    
    private void sendMessage() {
        if (etMessage == null || isActivityDestroyed) return;
        
        String content = etMessage.getText() != null ? etMessage.getText().toString().trim() : "";
        
        if (TextUtils.isEmpty(content)) {
            return;
        }
        
        etMessage.setText("");
        userScrolled = false; // 重置滚动标记，发送消息后自动滚动到底部
        
        if (executor == null || executor.isShutdown() || isActivityDestroyed) return;
        
        executor.execute(() -> {
            if (isActivityDestroyed) return;
            
            try {
                ApiResponse<ChatMessage> response = ApiService.sendMessage(friendId, content, "text");
                if (isActivityDestroyed) return;
                
                if (response != null && response.isSuccess() && response.getData() != null) {
                    final ChatMessage message = response.getData();
                    runOnUiThread(() -> {
                        if (isActivityDestroyed || messageAdapter == null || rvMessages == null) return;
                        
                        // 使用Set快速判断消息是否已存在，避免重复添加
                        if (!messageIdSet.contains(message.getId())) {
                            messageAdapter.addMessage(message);
                            allMessages.add(message);
                            messageIdSet.add(message.getId());
                            if (message.getId() > lastMessageId) {
                                lastMessageId = message.getId();
                            }
                            rvMessages.scrollToPosition(messageAdapter.getItemCount() - 1);
                        }
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private void startMessageRefresh() {
        if (refreshRunnable == null) {
            refreshRunnable = new RefreshRunnable(this);
        }
        if (handler != null && !isActivityDestroyed) {
            handler.postDelayed(refreshRunnable, REFRESH_INTERVAL);
        }
    }
    
    private void stopMessageRefresh() {
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
        }
    }
    
    private void refreshNewMessages() {
        if (executor == null || executor.isShutdown() || isActivityDestroyed || lastMessageId <= 0) return;
        
        executor.execute(() -> {
            if (isActivityDestroyed) return;
            
            try {
                android.util.Log.d("ChatActivity", "refreshNewMessages called, lastMessageId=" + lastMessageId);
                ApiResponse<List<ChatMessage>> response = ApiService.getMessages(friendId, lastMessageId);
                if (isActivityDestroyed) return;
                
                if (response != null && response.isSuccess() && response.getData() != null && !response.getData().isEmpty()) {
                    final List<ChatMessage> newMessages = response.getData();
                    android.util.Log.d("ChatActivity", "refreshNewMessages got " + newMessages.size() + " messages");
                    
                    runOnUiThread(() -> {
                        if (isActivityDestroyed || messageAdapter == null || rvMessages == null) return;
                        
                        boolean hasNewMessages = false;
                        int newMaxId = lastMessageId;
                        
                        for (ChatMessage message : newMessages) {
                            android.util.Log.d("ChatActivity", "Checking message id=" + message.getId());
                            
                            // 只添加ID大于lastMessageId的消息，避免添加历史记录
                            if (message.getId() > lastMessageId && !messageIdSet.contains(message.getId())) {
                                android.util.Log.d("ChatActivity", "Adding new message id=" + message.getId());
                                messageAdapter.addMessage(message);
                                allMessages.add(message);
                                messageIdSet.add(message.getId());
                                hasNewMessages = true;
                                if (message.getId() > newMaxId) {
                                    newMaxId = message.getId();
                                }
                            }
                        }
                        
                        // 更新lastMessageId
                        if (newMaxId > lastMessageId) {
                            lastMessageId = newMaxId;
                        }
                        
                        // 只有真正有新消息时才滚动到底部，且只有在用户没有手动滚动过时才滚动
                        if (hasNewMessages && !userScrolled) {
                            rvMessages.scrollToPosition(messageAdapter.getItemCount() - 1);
                        }
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("ChatActivity", "refreshNewMessages error", e);
                e.printStackTrace();
            }
        });
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        if (refreshRunnable == null && !isActivityDestroyed) {
            startMessageRefresh();
        }
        if (webSocketManager != null) {
            webSocketManager.connect();
        }
    }
    
    @Override
    protected void onPause() {
        super.onPause();
        stopMessageRefresh();
    }
    
    private void scrollToBottom() {
        if (rvMessages != null && messageAdapter != null && messageAdapter.getItemCount() > 0) {
            rvMessages.scrollToPosition(messageAdapter.getItemCount() - 1);
        }
    }
    
    @Override
    protected void onDestroy() {
        isActivityDestroyed = true;
        stopMessageRefresh();
        
        if (webSocketManager != null && webSocketListener != null) {
            webSocketManager.setMessageListener(null);
        }
        
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(1, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
            }
        }
        executor = null;
        handler = null;
        refreshRunnable = null;
        
        super.onDestroy();
    }
    
    private void initWebSocket() {
        webSocketManager = WebSocketManager.getInstance(this);
        
        webSocketListener = new WebSocketManager.MessageListener() {
            @Override
            public void onMessage(String message) {
                handleWebSocketMessage(message);
            }
            
            @Override
            public void onConnected() {
                android.util.Log.d("ChatActivity", "WebSocket connected");
            }
            
            @Override
            public void onDisconnected() {
                android.util.Log.d("ChatActivity", "WebSocket disconnected");
            }
            
            @Override
            public void onError(String error) {
                android.util.Log.e("ChatActivity", "WebSocket error: " + error);
            }
        };
        
        webSocketManager.setMessageListener(webSocketListener);
    }
    
    private void handleWebSocketMessage(String messageJson) {
        try {
            WebSocketMessage wsMessage = WebSocketMessage.fromJson(messageJson);
            
            if (WebSocketMessage.TYPE_NEW_MESSAGE.equals(wsMessage.getType())) {
                java.util.Map<String, Object> data = (java.util.Map<String, Object>) wsMessage.getData();
                int receivedFriendId = ((Number) data.get("friend_id")).intValue();
                
                if (receivedFriendId == friendId) {
                    java.util.Map<String, Object> messageData = (java.util.Map<String, Object>) data.get("message");
                    
                    ChatMessage chatMessage = new ChatMessage();
                    chatMessage.setId(((Number) messageData.get("id")).intValue());
                    chatMessage.setFromUserId(((Number) messageData.get("fromUserId")).intValue());
                    chatMessage.setToUserId(((Number) messageData.get("toUserId")).intValue());
                    chatMessage.setMessageType((String) messageData.get("messageType"));
                    chatMessage.setContent((String) messageData.get("content"));
                    chatMessage.setIsRead(((Number) messageData.get("isRead")).intValue());
                    chatMessage.setCreatedAt((String) messageData.get("createdAt"));
                    
                    if (messageAdapter != null) {
                        // 使用Set快速判断消息是否已存在
                        if (!messageIdSet.contains(chatMessage.getId())) {
                            messageAdapter.addMessage(chatMessage);
                            allMessages.add(chatMessage);
                            messageIdSet.add(chatMessage.getId());
                            if (chatMessage.getId() > lastMessageId) {
                                lastMessageId = chatMessage.getId();
                            }
                            // 只有在用户没有滚动过时才滚动到底部
                            if (!userScrolled) {
                                scrollToBottom();
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            android.util.Log.e("ChatActivity", "Failed to handle WebSocket message", e);
        }
    }
    
    private static class EmojiAdapter extends RecyclerView.Adapter<EmojiAdapter.ViewHolder> {
        private List<String> emojis = new ArrayList<>();
        private OnEmojiClickListener listener;
        
        interface OnEmojiClickListener {
            void onEmojiClick(String emoji);
        }
        
        EmojiAdapter() {
            for (String emoji : EMOJIS) {
                emojis.add(emoji);
            }
        }
        
        void setOnEmojiClickListener(OnEmojiClickListener listener) {
            this.listener = listener;
        }
        
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(android.R.layout.simple_list_item_1, parent, false);
            return new ViewHolder(view);
        }
        
        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            String emoji = emojis.get(position);
            holder.textView.setText(emoji);
            holder.textView.setTextSize(24);
            holder.textView.setPadding(16, 16, 16, 16);
            holder.textView.setGravity(android.view.Gravity.CENTER);
            
            holder.itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onEmojiClick(emoji);
                }
            });
        }
        
        @Override
        public int getItemCount() {
            return emojis.size();
        }
        
        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView textView;
            
            ViewHolder(View itemView) {
                super(itemView);
                textView = itemView.findViewById(android.R.id.text1);
            }
        }
    }
}
