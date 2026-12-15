package cn.zmvip.z888.service;

import android.content.Context;
import android.util.Log;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.TimeUnit;

import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.utils.PreferenceManager;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import okio.ByteString;

public class WebSocketManager {
    
    private static final String TAG = "WebSocketManager";
    private static final String WS_URL = ApiConfig.BASE_URL.replace("http", "ws") + "/ws";
    
    private static WebSocketManager instance;
    private OkHttpClient client;
    private WebSocket webSocket;
    private boolean isConnected = false;
    private WebSocketListener listener;
    private Context context;
    
    public interface MessageListener {
        void onMessage(String message);
        void onConnected();
        void onDisconnected();
        void onError(String error);
    }
    
    private MessageListener messageListener;
    
    private WebSocketManager(Context context) {
        this.context = context.getApplicationContext();
        this.client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .pingInterval(30, TimeUnit.SECONDS)
                .build();
    }
    
    public static synchronized WebSocketManager getInstance(Context context) {
        if (instance == null) {
            instance = new WebSocketManager(context);
        }
        return instance;
    }
    
    public void setMessageListener(MessageListener listener) {
        this.messageListener = listener;
    }
    
    public void connect() {
        if (isConnected || webSocket != null) {
            Log.d(TAG, "WebSocket already connected or connecting");
            return;
        }
        
        if (!PreferenceManager.isLoggedIn()) {
            Log.d(TAG, "User not logged in, cannot connect WebSocket");
            return;
        }
        
        String url = WS_URL + "?token=" + PreferenceManager.getCsrfToken();
        Log.d(TAG, "Connecting to WebSocket: " + url);
        
        Request request = new Request.Builder()
                .url(url)
                .build();
        
        listener = new WebSocketListener() {
            @Override
            public void onOpen(@NotNull WebSocket webSocket, @NotNull Response response) {
                Log.d(TAG, "WebSocket connected");
                isConnected = true;
                WebSocketManager.this.webSocket = webSocket;
                
                if (messageListener != null) {
                    messageListener.onConnected();
                }
            }
            
            @Override
            public void onMessage(@NotNull WebSocket webSocket, @NotNull String text) {
                Log.d(TAG, "WebSocket message received: " + text);
                
                if (messageListener != null) {
                    messageListener.onMessage(text);
                }
            }
            
            @Override
            public void onMessage(@NotNull WebSocket webSocket, @NotNull ByteString bytes) {
                Log.d(TAG, "WebSocket binary message received");
            }
            
            @Override
            public void onClosing(@NotNull WebSocket webSocket, int code, @NotNull String reason) {
                Log.d(TAG, "WebSocket closing: " + reason);
            }
            
            @Override
            public void onClosed(@NotNull WebSocket webSocket, int code, @NotNull String reason) {
                Log.d(TAG, "WebSocket closed: " + reason);
                isConnected = false;
                WebSocketManager.this.webSocket = null;
                
                if (messageListener != null) {
                    messageListener.onDisconnected();
                }
                
                // 尝试重连
                tryReconnect();
            }
            
            @Override
            public void onFailure(@NotNull WebSocket webSocket, @NotNull Throwable t, @Nullable Response response) {
                Log.e(TAG, "WebSocket error", t);
                isConnected = false;
                WebSocketManager.this.webSocket = null;
                
                if (messageListener != null) {
                    messageListener.onError(t.getMessage());
                }
                
                // 尝试重连
                tryReconnect();
            }
        };
        
        client.newWebSocket(request, listener);
    }
    
    private void tryReconnect() {
        if (!PreferenceManager.isLoggedIn()) {
            return;
        }
        
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (!isConnected) {
                Log.d(TAG, "Trying to reconnect WebSocket");
                connect();
            }
        }, 5000);
    }
    
    public void sendMessage(String message) {
        if (webSocket != null && isConnected) {
            Log.d(TAG, "Sending WebSocket message: " + message);
            webSocket.send(message);
        } else {
            Log.w(TAG, "WebSocket not connected, cannot send message");
        }
    }
    
    public void disconnect() {
        if (webSocket != null) {
            webSocket.close(1000, "User disconnected");
            webSocket = null;
        }
        isConnected = false;
    }
    
    public boolean isConnected() {
        return isConnected;
    }
}
