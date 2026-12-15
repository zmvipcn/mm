package cn.zmvip.z888.ui.profile;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;

public class DonateActivity extends BaseActivity {

    private ImageView ivBack;
    private TextView tvTitle;
    private ProgressBar progressBar;
    private View contentLayout;
    private TextView tvDonateTitle, tvDonateContent, tvEmpty;
    private ImageView ivWechatQr, ivAlipayQr;
    private View wechatArea, alipayArea;

    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_donate);
        } catch (Exception e) {
            finish();
            return;
        }

        executor = Executors.newSingleThreadExecutor();

        initViews();
        setupNavigation();
        loadDonateInfo();
    }

    private void initViews() {
        try {
            ivBack = findViewById(R.id.ivBack);
            tvTitle = findViewById(R.id.tvTitle);
            progressBar = findViewById(R.id.progressBar);
            contentLayout = findViewById(R.id.contentLayout);
            tvDonateTitle = findViewById(R.id.tvDonateTitle);
            tvDonateContent = findViewById(R.id.tvDonateContent);
            tvEmpty = findViewById(R.id.tvEmpty);
            ivWechatQr = findViewById(R.id.ivWechatQr);
            ivAlipayQr = findViewById(R.id.ivAlipayQr);
            wechatArea = findViewById(R.id.wechatArea);
            alipayArea = findViewById(R.id.alipayArea);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void setupNavigation() {
        try {
            if (ivBack != null) {
                ivBack.setOnClickListener(v -> finish());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadDonateInfo() {
        if (executor == null || executor.isShutdown()) return;

        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.getDonateInfo();

                if (isFinishing() || isDestroyed()) return;

                runOnUiThread(() -> {
                    try {
                        if (progressBar != null) progressBar.setVisibility(View.GONE);

                        if (response == null || !response.isSuccess() || response.getData() == null) {
                            showEmpty();
                            return;
                        }

                        Object rawData = response.getData();
                        Map<String, Object> data = new HashMap<>();

                        if (rawData instanceof Map) {
                            data = (Map<String, Object>) rawData;
                        } else {
                            showEmpty();
                            return;
                        }

                        String title = safeString(data.get("title"), "支持作者");
                        String content = safeString(data.get("content"), "");
                        String wechatQr = safeString(data.get("wechat_qr"), "");
                        String alipayQr = safeString(data.get("alipay_qr"), "");

                        boolean hasContent = !TextUtils.isEmpty(title) || !TextUtils.isEmpty(content);
                        boolean hasWechat = !TextUtils.isEmpty(wechatQr);
                        boolean hasAlipay = !TextUtils.isEmpty(alipayQr);

                        if (!hasContent && !hasWechat && !hasAlipay) {
                            showEmpty();
                            return;
                        }

                        if (contentLayout != null) contentLayout.setVisibility(View.VISIBLE);

                        if (tvDonateTitle != null && !TextUtils.isEmpty(title)) {
                            tvDonateTitle.setText(title);
                        }
                        if (tvDonateContent != null) {
                            if (!TextUtils.isEmpty(content)) {
                                tvDonateContent.setText(content);
                                tvDonateContent.setVisibility(View.VISIBLE);
                            } else {
                                tvDonateContent.setVisibility(View.GONE);
                            }
                        }

                        if (hasWechat && wechatArea != null && ivWechatQr != null) {
                            wechatArea.setVisibility(View.VISIBLE);
                            Glide.with(DonateActivity.this)
                                    .load(wechatQr)
                                    .placeholder(android.R.drawable.ic_menu_gallery)
                                    .error(android.R.drawable.ic_menu_report_image)
                                    .into(ivWechatQr);
                        } else if (wechatArea != null) {
                            wechatArea.setVisibility(View.GONE);
                        }

                        if (hasAlipay && alipayArea != null && ivAlipayQr != null) {
                            alipayArea.setVisibility(View.VISIBLE);
                            Glide.with(DonateActivity.this)
                                    .load(alipayQr)
                                    .placeholder(android.R.drawable.ic_menu_gallery)
                                    .error(android.R.drawable.ic_menu_report_image)
                                    .into(ivAlipayQr);
                        } else if (alipayArea != null) {
                            alipayArea.setVisibility(View.GONE);
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                        showEmpty();
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                if (isFinishing() || isDestroyed()) return;
                runOnUiThread(() -> {
                    try {
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                        showEmpty();
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                });
            }
        });
    }

    private String safeString(Object value, String defaultValue) {
        if (value == null) return defaultValue;
        if (value instanceof String) {
            String s = (String) value;
            return s.isEmpty() ? defaultValue : s;
        }
        return String.valueOf(value);
    }

    private void showEmpty() {
        try {
            if (tvEmpty != null) tvEmpty.setVisibility(View.VISIBLE);
            if (contentLayout != null) contentLayout.setVisibility(View.GONE);
            if (progressBar != null) progressBar.setVisibility(View.GONE);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
