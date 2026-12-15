package cn.zmvip.z888;

import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;

import cn.zmvip.z888.utils.PreferenceManager;

public class BaseActivity extends AppCompatActivity {
    
    private static final String TAG = "BaseActivity";
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            applyScreenOrientation();
        } catch (Exception e) {
            Log.e(TAG, "应用屏幕方向失败", e);
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        try {
            applyScreenOrientation();
        } catch (Exception e) {
            Log.e(TAG, "应用屏幕方向失败", e);
        }
    }
    
    protected void applyScreenOrientation() {
        try {
            String orientation = PreferenceManager.getScreenOrientation();
            if ("portrait".equals(orientation)) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            } else if ("landscape".equals(orientation)) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            } else {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            }
        } catch (Exception e) {
            Log.e(TAG, "获取或设置屏幕方向失败", e);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }
    }
}
