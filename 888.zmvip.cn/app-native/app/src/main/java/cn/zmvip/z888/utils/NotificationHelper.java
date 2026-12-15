package cn.zmvip.z888.utils;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import cn.zmvip.z888.R;
import cn.zmvip.z888.ui.main.MainActivity;

public class NotificationHelper {
    
    private static final String CHANNEL_ID_MESSAGES = "messages_channel";
    private static final String CHANNEL_ID_DEFAULT = "default_channel";
    private static final int NOTIFICATION_ID_MESSAGE = 1001;
    private static final int NOTIFICATION_ID_DEFAULT = 1002;
    
    private Context context;
    private NotificationManagerCompat notificationManager;
    
    public NotificationHelper(Context context) {
        this.context = context.getApplicationContext();
        try {
            this.notificationManager = NotificationManagerCompat.from(this.context);
            createNotificationChannels();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                NotificationChannel messagesChannel = new NotificationChannel(
                        CHANNEL_ID_MESSAGES,
                        "消息通知",
                        NotificationManager.IMPORTANCE_HIGH
                );
                messagesChannel.setDescription("接收聊天消息通知");
                messagesChannel.enableVibration(true);
                messagesChannel.enableLights(true);
                
                NotificationChannel defaultChannel = new NotificationChannel(
                        CHANNEL_ID_DEFAULT,
                        "默认通知",
                        NotificationManager.IMPORTANCE_DEFAULT
                );
                defaultChannel.setDescription("其他系统通知");
                
                NotificationManager manager = context.getSystemService(NotificationManager.class);
                if (manager != null) {
                    manager.createNotificationChannel(messagesChannel);
                    manager.createNotificationChannel(defaultChannel);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
    
    public boolean areNotificationsEnabled() {
        try {
            return notificationManager != null && notificationManager.areNotificationsEnabled();
        } catch (Exception e) {
            return false;
        }
    }
    
    public void showMessageNotification(String title, String message, int friendId, String friendName) {
        try {
            if (context == null || notificationManager == null) {
                return;
            }
            
            // 检查通知权限（仅Android 13+需要）
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    java.lang.reflect.Field field = Manifest.permission.class.getField("POST_NOTIFICATIONS");
                    String permission = (String) field.get(null);
                    if (ActivityCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                        return;
                    }
                } catch (Exception e) {
                    // 如果无法获取该权限，继续执行
                }
            }
            
            if (!areNotificationsEnabled()) {
                return;
            }
            
            Intent intent = new Intent(context, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            intent.putExtra("open_chat", true);
            intent.putExtra("friend_id", friendId);
            intent.putExtra("friend_name", friendName != null ? friendName : "好友");
            
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    context,
                    friendId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            
            Notification notification = new NotificationCompat.Builder(context, CHANNEL_ID_MESSAGES)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title != null ? title : "新消息")
                    .setContentText(message != null ? message : "您有新消息")
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .setDefaults(Notification.DEFAULT_ALL)
                    .build();
            
            notificationManager.notify(friendId, notification);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public void showDefaultNotification(String title, String message) {
        try {
            if (context == null || notificationManager == null) {
                return;
            }
            
            // 检查通知权限（仅Android 13+需要）
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    java.lang.reflect.Field field = Manifest.permission.class.getField("POST_NOTIFICATIONS");
                    String permission = (String) field.get(null);
                    if (ActivityCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                        return;
                    }
                } catch (Exception e) {
                    // 如果无法获取该权限，继续执行
                }
            }
            
            if (!areNotificationsEnabled()) {
                return;
            }
            
            Intent intent = new Intent(context, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );
            
            Notification notification = new NotificationCompat.Builder(context, CHANNEL_ID_DEFAULT)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title != null ? title : "通知")
                    .setContentText(message != null ? message : "")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .build();
            
            notificationManager.notify(NOTIFICATION_ID_DEFAULT, notification);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public void cancelAllNotifications() {
        try {
            if (notificationManager != null) {
                notificationManager.cancelAll();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public void cancelMessageNotification(int friendId) {
        try {
            if (notificationManager != null) {
                notificationManager.cancel(friendId);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
