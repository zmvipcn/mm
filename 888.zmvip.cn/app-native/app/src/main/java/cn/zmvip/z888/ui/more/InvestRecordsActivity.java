package cn.zmvip.z888.ui.more;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.FundRecord;
import cn.zmvip.z888.ui.adapter.FundAdapter;
import cn.zmvip.z888.ui.home.InvestFundDetailActivity;

public class InvestRecordsActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private RecyclerView recyclerView;
    private ExecutorService executor;
    private FundAdapter adapter;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invest_records);
        
        initViews();
        setupNavigation();
        
        executor = Executors.newSingleThreadExecutor();
        adapter = new FundAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
        
        setupAdapterListeners();
        loadData();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        recyclerView = findViewById(R.id.recyclerView);
        
        if (tvTitle != null) {
            tvTitle.setText("投资记录");
        }
    }
    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void setupAdapterListeners() {
        adapter.setOnItemClickListener(record -> {
            openInvestorDetail(record);
        });
    }
    
    private void openInvestorDetail(FundRecord record) {
        Intent intent = new Intent(this, InvestFundDetailActivity.class);
        intent.putExtra("manager_id", record.getManagerId());
        intent.putExtra("manager_name", record.getDisplayName());
        intent.putExtra("product_id", record.getProductId());
        intent.putExtra("fund_side", true);
        startActivity(intent);
    }
    
    private void loadData() {
        executor.execute(() -> {
            try {
                ApiResponse<List<Map<String, Object>>> response = ApiService.getInvestRecords();
                if (response.isSuccess() && response.getData() != null) {
                    List<FundRecord> fundRecords = new ArrayList<>();
                    for (Map<String, Object> item : response.getData()) {
                        FundRecord record = new FundRecord();
                        if (item.containsKey("investor_id")) {
                            Object idObj = item.get("investor_id");
                            if (idObj instanceof Number) {
                                record.setInvestorId(((Number) idObj).intValue());
                                record.setManagerId(((Number) idObj).intValue());
                            }
                        }
                        if (item.containsKey("username")) {
                            record.setUsername((String) item.get("username"));
                        }
                        if (item.containsKey("real_name")) {
                            record.setRealName((String) item.get("real_name"));
                        }
                        if (item.containsKey("product_id")) {
                            record.setProductId((String) item.get("product_id"));
                            record.setProductName((String) item.get("product_id"));
                        }
                        if (item.containsKey("principal")) {
                            Object principalObj = item.get("principal");
                            if (principalObj instanceof Number) {
                                record.setPrincipal(((Number) principalObj).doubleValue());
                            }
                        }
                        if (item.containsKey("shares")) {
                            Object sharesObj = item.get("shares");
                            if (sharesObj instanceof Number) {
                                record.setShares(((Number) sharesObj).doubleValue());
                            }
                        }
                        if (item.containsKey("total_asset")) {
                            Object totalAssetObj = item.get("total_asset");
                            if (totalAssetObj instanceof Number) {
                                record.setTotalAsset(((Number) totalAssetObj).doubleValue());
                            }
                        }
                        if (item.containsKey("profit")) {
                            Object profitObj = item.get("profit");
                            if (profitObj instanceof Number) {
                                record.setProfit(((Number) profitObj).doubleValue());
                            }
                        }
                        fundRecords.add(record);
                    }
                    runOnUiThread(() -> adapter.setData(fundRecords));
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
