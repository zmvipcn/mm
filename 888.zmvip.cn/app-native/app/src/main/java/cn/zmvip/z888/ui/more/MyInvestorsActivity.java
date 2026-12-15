package cn.zmvip.z888.ui.more;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import cn.zmvip.z888.model.Investor;
import cn.zmvip.z888.ui.adapter.InvestorAdapter;

public class MyInvestorsActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private RecyclerView recyclerView;
    private ExecutorService executor;
    private Handler handler;
    private InvestorAdapter investorAdapter;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_investors);
        
        initViews();
        setupNavigation();
        
        executor = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());
        
        investorAdapter = new InvestorAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(investorAdapter);
        
        investorAdapter.setOnEditClickListener(investor -> {
            Intent intent = new Intent(this, EditInvestorActivity.class);
            intent.putExtra("investor", investor);
            startActivity(intent);
        });
        
        loadData();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        recyclerView = findViewById(R.id.recyclerView);
        
        if (tvTitle != null) {
            tvTitle.setText("我的投资人");
        }
    }
    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    @SuppressWarnings("unchecked")
    private void loadData() {
        executor.execute(() -> {
            try {
                ApiResponse<List<Map<String, Object>>> response = ApiService.getMyInvestors();
                
                if (response != null && response.isSuccess() && response.getData() != null) {
                    List<Investor> investors = new ArrayList<>();
                    for (Map<String, Object> item : response.getData()) {
                        Investor investor = new Investor();
                        if (item.containsKey("id")) {
                            Object idObj = item.get("id");
                            if (idObj instanceof Number) {
                                investor.setId(((Number) idObj).intValue());
                            }
                        }
                        if (item.containsKey("investor_id")) {
                            Object investorIdObj = item.get("investor_id");
                            if (investorIdObj instanceof Number) {
                                investor.setInvestorId(((Number) investorIdObj).intValue());
                            }
                        }
                        if (item.containsKey("manager_id")) {
                            Object managerIdObj = item.get("manager_id");
                            if (managerIdObj instanceof Number) {
                                investor.setManagerId(((Number) managerIdObj).intValue());
                            }
                        }
                        if (item.containsKey("username")) {
                            investor.setUsername((String) item.get("username"));
                        }
                        if (item.containsKey("real_name")) {
                            investor.setRealName((String) item.get("real_name"));
                        }
                        if (item.containsKey("phone")) {
                            investor.setPhone((String) item.get("phone"));
                        }
                        if (item.containsKey("email")) {
                            investor.setEmail((String) item.get("email"));
                        }
                        if (item.containsKey("start_date")) {
                            investor.setStartDate((String) item.get("start_date"));
                        }
                        if (item.containsKey("share_ratio")) {
                            Object shareRatioObj = item.get("share_ratio");
                            if (shareRatioObj instanceof Number) {
                                investor.setShareRatio(((Number) shareRatioObj).doubleValue());
                            }
                        }
                        if (item.containsKey("status")) {
                            investor.setStatus((String) item.get("status"));
                        }
                        if (item.containsKey("principal")) {
                            Object principalObj = item.get("principal");
                            if (principalObj instanceof Number) {
                                investor.setPrincipal(((Number) principalObj).doubleValue());
                            }
                        }
                        if (item.containsKey("total_shares")) {
                            Object totalSharesObj = item.get("total_shares");
                            if (totalSharesObj instanceof Number) {
                                investor.setTotalShares(((Number) totalSharesObj).doubleValue());
                            }
                        }
                        if (item.containsKey("total_asset")) {
                            Object totalAssetObj = item.get("total_asset");
                            if (totalAssetObj instanceof Number) {
                                investor.setTotalAsset(((Number) totalAssetObj).doubleValue());
                            }
                        }
                        if (item.containsKey("profit")) {
                            Object profitObj = item.get("profit");
                            if (profitObj instanceof Number) {
                                investor.setProfit(((Number) profitObj).doubleValue());
                            }
                        }
                        investors.add(investor);
                    }
                    
                    handler.post(() -> {
                        if (investorAdapter != null) {
                            investorAdapter.setData(investors);
                        }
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
