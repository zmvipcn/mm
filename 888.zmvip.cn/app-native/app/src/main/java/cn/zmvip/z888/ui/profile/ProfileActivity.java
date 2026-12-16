package cn.zmvip.z888.ui.profile;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.utils.PreferenceManager;

public class ProfileActivity extends BaseActivity {

    private ImageView ivBack;
    private TextView tvTitle;
    private TextInputEditText etUsername;
    private TextInputEditText etRealName;
    private TextInputEditText etSignature;
    private MaterialButton btnOpenMmCenter;

    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        executor = Executors.newSingleThreadExecutor();

        initViews();
        setupNavigation();
        loadUserInfo();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        etUsername = findViewById(R.id.etUsername);
        etRealName = findViewById(R.id.etRealName);
        etSignature = findViewById(R.id.etSignature);
        btnOpenMmCenter = findViewById(R.id.btnOpenMmCenter);
        btnOpenMmCenter.setOnClickListener(v -> MmCenter.open(this, "个人资料"));
    }

    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }

    private void loadUserInfo() {
        if (etUsername != null) {
            etUsername.setText(PreferenceManager.getUsername());
        }
        if (etRealName != null) {
            etRealName.setText(PreferenceManager.getRealName());
        }
        if (etSignature != null) {
            etSignature.setText(PreferenceManager.getSignature());
        }

        executor.execute(() -> {
            try {
                ApiResponse<cn.zmvip.z888.model.User> apiResponse = ApiService.getUserInfo();
                if (apiResponse != null && apiResponse.isSuccess() && apiResponse.getData() != null) {
                    cn.zmvip.z888.model.User user = apiResponse.getData();
                    runOnUiThread(() -> {
                        if (etRealName != null && user.getRealName() != null) {
                            etRealName.setText(user.getRealName());
                        }
                        if (etSignature != null && user.getSignature() != null) {
                            etSignature.setText(user.getSignature());
                        }
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("ProfileActivity", "获取用户信息异常", e);
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
