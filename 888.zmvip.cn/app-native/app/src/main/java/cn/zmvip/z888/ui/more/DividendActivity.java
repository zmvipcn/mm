package cn.zmvip.z888.ui.more;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;

public class DividendActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextView tvTotalAsset;
    private TextView tvProfit;
    private TextView tvNetValueTotal;
    private TextView tvInvestorTotal;
    private ExecutorService executor;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dividend);
        
        initViews();
        setupNavigation();
        
        executor = Executors.newSingleThreadExecutor();
        loadData();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        tvTotalAsset = findViewById(R.id.tvTotalAsset);
        tvProfit = findViewById(R.id.tvProfit);
        tvNetValueTotal = findViewById(R.id.tvNetValueTotal);
        tvInvestorTotal = findViewById(R.id.tvInvestorTotal);
    }
    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void loadData() {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getMyDividends();
                if (response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    runOnUiThread(() -> {
                        double totalAsset = ((Number) data.getOrDefault("total_asset", 0)).doubleValue();
                        double profit = ((Number) data.getOrDefault("profit", 0)).doubleValue();
                        double netValueTotal = ((Number) data.getOrDefault("net_value_total", 0)).doubleValue();
                        double investorTotal = ((Number) data.getOrDefault("investor_total", 0)).doubleValue();
                        
                        tvTotalAsset.setText(String.format("%.2f", totalAsset));
                        tvProfit.setText((profit >= 0 ? "+" : "") + String.format("%.2f", profit));
                        tvProfit.setTextColor(getResources().getColor(profit >= 0 ? R.color.profit_positive : R.color.profit_negative));
                        tvNetValueTotal.setText(String.format("%.2f", netValueTotal));
                        tvInvestorTotal.setText(String.format("%.2f", investorTotal));
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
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
