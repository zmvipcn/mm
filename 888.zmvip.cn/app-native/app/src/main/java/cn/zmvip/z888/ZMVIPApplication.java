package cn.zmvip.z888;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import cn.zmvip.z888.api.ApiClient;
import cn.zmvip.z888.utils.PreferenceManager;

public class ZMVIPApplication extends Application {
    
    private static final String TAG = "ZMVIPApplication";
    private static ZMVIPApplication instance;
    
    @Override
    public void onCreate() {
        super.onCreate();
        try {
            instance = this;
            Log.d(TAG, "开始初始化应用...");
            
            PreferenceManager.init(this);
            Log.d(TAG, "PreferenceManager 初始化完成");
            
            ApiClient.init();
            Log.d(TAG, "ApiClient 初始化完成");
            
            Log.d(TAG, "应用初始化完成");
        } catch (Exception e) {
            Log.e(TAG, "应用初始化失败", e);
        }
    }
    
    public static ZMVIPApplication getInstance() {
        return instance;
    }
    
    public static Context getContext() {
        if (instance != null) {
            return instance.getApplicationContext();
        }
        return null;
    }
}
