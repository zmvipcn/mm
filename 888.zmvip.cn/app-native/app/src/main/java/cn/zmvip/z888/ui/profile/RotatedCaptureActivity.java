package cn.zmvip.z888.ui.profile;

import android.os.Bundle;

import com.journeyapps.barcodescanner.CaptureActivity;

public class RotatedCaptureActivity extends CaptureActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }
}
