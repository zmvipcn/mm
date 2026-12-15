package cn.zmvip.z888.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Friend;
import cn.zmvip.z888.ui.main.MainActivity;
import cn.zmvip.z888.utils.NotificationHelper;
import cn.zmvip.z888.utils.PreferenceManager;

public class MessagePollingService extends Service {
    
    private static final String CHANNEL_ID = "message_polling_service";
    private static final int NOTIFICATION_ID = 10001;
    private static final long POLLING_INTERVAL = 30000; // 30秒轮询一次，减少频率
    
    private Handler handler;
    private PollingRunnable pollingRunnable;
    private ExecutorService executor;
    private NotificationHelper notificationHelper;
    private int lastUnreadCount = 0;
    private Map<Integer, Integer> friendUnreadCounts = new HashMap<>();
    private boolean isRunning = false;
    
    private static class PollingRunnable implements Runnable {
        private final WeakReference<MessagePollingService> serviceRef;
        
        PollingRunnable(MessagePollingService service) {
            serviceRef = new WeakReference<>(service);
        }
        
        @Override
        public void run() {
            MessagePollingService service = serviceRef.get();
            if (service != null && service.isRunning) {
                service.checkForNewMessages();
                if (service.handler != null && service.isRunning) {
                    service.handler.postDelayed(this, POLLING_INTERVAL);
                }
            }
        }
    }
    
    @Override
    public void onCreate() {
        super.onCreate();
        try {
            handler = new Handler(Looper.getMainLooper());
            executor = Executors.newSingleThreadExecutor();
            notificationHelper = new NotificationHelper(this);
            isRunning = true;
            
            createNotificationChannel();
            Notification foregroundNotification = createForegroundNotification();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, foregroundNotification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(NOTIFICATION_ID, foregroundNotification);
            }
            
            startPolling();
        } catch (Exception e) {
            e.printStackTrace();
            stopSelf();
        }
    }
    
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID,
                        "消息轮询服务",
                        NotificationManager.IMPORTANCE_LOW
                );
                channel.setDescription("后台检查新消息");
                
                NotificationManager manager = getSystemService(NotificationManager.class);
                if (manager != null) {
                    manager.createNotificationChannel(channel);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
    
    private Notification createForegroundNotification() {
        Intent intent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("888投资")
                .setContentText("后台运行中")
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .build();
    }
    
    private void startPolling() {
        if (pollingRunnable == null) {
            pollingRunnable = new PollingRunnable(this);
        }
        if (handler != null) {
            handler.postDelayed(pollingRunnable, POLLING_INTERVAL);
        }
    }
    
    private void checkForNewMessages() {
        if (!isRunning) {
            return;
        }
        
        if (!PreferenceManager.isLoggedIn()) {
            return;
        }
        
        if (executor == null || executor.isShutdown()) {
            return;
        }
        
        executor.execute(() -> {
            if (!isRunning) {
                return;
            }
            
            try {
                ApiResponse<List<Friend>> response = ApiService.getFriends();
                if (response != null && response.isSuccess() && response.getData() != null && isRunning) {
                    int totalUnreadCount = 0;
                    
                    for (Friend friend : response.getData()) {
                        if (!isRunning) {
                            return;
                        }
                        
                        if (friend == null) {
                            continue;
                        }
                        
                        int currentUnread = friend.getUnreadCount();
                        if (currentUnread > 0) {
                            totalUnreadCount += currentUnread;
                            
                            Integer previousUnread = friendUnreadCounts.get(friend.getId());
                            if (previousUnread == null || currentUnread > previousUnread) {
                                String title = friend.getDisplayName();
                                String message = friend.getStatus();
                                if (title == null) {
                                    title = "好友";
                                }
                                if (message == null || message.isEmpty()) {
                                    message = "您有新消息";
                                }
                                
                                if (notificationHelper != null && isRunning) {
                                    try {
                                        notificationHelper.showMessageNotification(
                                                title,
                                                message,
                                                friend.getId(),
                                                friend.getDisplayName()
                                        );
                                    } catch (Exception e) {
                                        e.printStackTrace();
                                    }
                                }
                            }
                        }
                        
                        friendUnreadCounts.put(friend.getId(), currentUnread);
                    }
                    
                    if (totalUnreadCount != lastUnreadCount) {
                        lastUnreadCount = totalUnreadCount;
                        updateBadge(totalUnreadCount);
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private void updateBadge(int count) {
        // 这里可以实现APP图标角标功能
    }
    
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }
    
    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
    
    @Override
    public void onDestroy() {
        isRunning = false;
        
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
            handler = null;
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
            executor = null;
        }
        
        pollingRunnable = null;
        notificationHelper = null;
        
        super.onDestroy();
    }
}
