package cn.zmvip.z888.ui.profile;

import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;


import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.utils.PreferenceManager;

public class ScreenSettingsActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private RadioGroup rgScreenOrientation;
    private RadioButton rbOrientationAuto;
    private RadioButton rbOrientationPortrait;
    private RadioButton rbOrientationLandscape;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_screen_settings);
        
        initViews();
        setupNavigation();
        initScreenOrientation();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        rgScreenOrientation = findViewById(R.id.rgScreenOrientation);
        rbOrientationAuto = findViewById(R.id.rbOrientationAuto);
        rbOrientationPortrait = findViewById(R.id.rbOrientationPortrait);
        rbOrientationLandscape = findViewById(R.id.rbOrientationLandscape);
    }
    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void initScreenOrientation() {
        String orientation = PreferenceManager.getScreenOrientation();
        if ("portrait".equals(orientation)) {
            rbOrientationPortrait.setChecked(true);
        } else if ("landscape".equals(orientation)) {
            rbOrientationLandscape.setChecked(true);
        } else {
            rbOrientationAuto.setChecked(true);
        }
        
        rgScreenOrientation.setOnCheckedChangeListener((group, checkedId) -> {
            String newOrientation = "auto";
            if (checkedId == R.id.rbOrientationPortrait) {
                newOrientation = "portrait";
            } else if (checkedId == R.id.rbOrientationLandscape) {
                newOrientation = "landscape";
            }
            PreferenceManager.setScreenOrientation(newOrientation);
            applyScreenOrientation(newOrientation);
            Toast.makeText(this, "屏幕设置已保存", Toast.LENGTH_SHORT).show();
        });
    }
    
    private void applyScreenOrientation(String orientation) {
        switch (orientation) {
            case "portrait":
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                break;
            case "landscape":
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                break;
            default:
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER);
                break;
        }
    }
}
