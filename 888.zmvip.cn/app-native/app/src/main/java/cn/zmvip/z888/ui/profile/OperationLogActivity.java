package cn.zmvip.z888.ui.profile;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.OperationLog;

public class OperationLogActivity extends BaseActivity {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private ProgressBar progressBar;
    private TextView tvEmpty;
    private LinearLayout llLogs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_operation_log);
        progressBar = findViewById(R.id.progressBar);
        tvEmpty = findViewById(R.id.tvEmpty);
        llLogs = findViewById(R.id.llLogs);
        ImageView ivBack = findViewById(R.id.ivBack);
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
        loadLogs();
    }

    private void loadLogs() {
        executor.execute(() -> {
            try {
                ApiResponse<List<OperationLog>> result = ApiService.getOperationLogs(100);
                handler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    if (result != null && result.isSuccess() && result.getData() != null) {
                        render(result.getData());
                    } else {
                        tvEmpty.setVisibility(View.VISIBLE);
                        Toast.makeText(this, result == null ? "读取失败" : result.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                handler.post(() -> {
                    progressBar.setVisibility(View.GONE);
                    tvEmpty.setVisibility(View.VISIBLE);
                    Toast.makeText(this, "读取失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void render(List<OperationLog> logs) {
        llLogs.removeAllViews();
        List<OperationLog> list = logs == null ? new ArrayList<>() : logs;
        if (list.isEmpty()) {
            tvEmpty.setVisibility(View.VISIBLE);
            return;
        }
        tvEmpty.setVisibility(View.GONE);
        int pad = (int) (14 * getResources().getDisplayMetrics().density);
        int gap = (int) (10 * getResources().getDisplayMetrics().density);
        for (OperationLog log : list) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundColor(getColor(R.color.white));
            card.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = gap;
            card.setLayoutParams(cardParams);

            TextView title = new TextView(this);
            title.setText(log.action == null || log.action.isEmpty() ? "操作" : log.action);
            title.setTextSize(14);
            title.setTextColor(getColor(R.color.text_primary));
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            card.addView(title);

            TextView time = new TextView(this);
            time.setText(formatTime(log.createdAt));
            time.setTextSize(12);
            time.setTextColor(getColor(R.color.text_secondary));
            time.setPadding(0, gap / 2, 0, 0);
            card.addView(time);

            if (log.detail != null && !log.detail.trim().isEmpty()) {
                TextView detail = new TextView(this);
                detail.setText(log.detail.trim());
                detail.setTextSize(12);
                detail.setTextColor(getColor(R.color.text_secondary));
                detail.setPadding(0, gap / 2, 0, 0);
                card.addView(detail);
            }
            llLogs.addView(card);
        }
    }

    private static String formatTime(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String formatted = value.replace('T', ' ');
        if (formatted.length() >= 16) {
            return formatted.substring(0, 16);
        }
        return formatted;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
