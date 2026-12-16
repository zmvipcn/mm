package cn.zmvip.z888.ui.home;

import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputEditText;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.ui.adapter.InvestorAssetAdapter;
import cn.zmvip.z888.ui.adapter.InvestorTransferAdapter;
import cn.zmvip.z888.utils.FormatUtils;

public class InvestFundDetailActivity extends BaseActivity {
    
    private int investorId;
    private String investorName;
    private String productId;
    private boolean fundSide;
    private ExecutorService executor;
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextView tvManagerName;
    private TextView tvTotalAsset;
    private TextView tvPrincipal;
    private TextView tvProfit;
    private TextView tvDailyProfit;
    private TextView tvDailyRate;
    private TextView tvShares;
    private TextView tvCurrentNetValue;
    private TextView tvShareRatio;
    private RecyclerView rvTransfers;
    private RecyclerView rvAssetRecords;
    private ProgressBar progressBar;
    
    private LinearLayout llAssetPagination;
    private TextView tvAssetPrevPage;
    private TextView tvAssetPageInfo;
    private TextView tvAssetNextPage;
    private TextView tvAssetGoToPage;
    private TextInputEditText etAssetGoToPage;
    
    private LinearLayout llTransferPagination;
    private TextView tvTransferPrevPage;
    private TextView tvTransferPageInfo;
    private TextView tvTransferNextPage;
    private TextView tvTransferGoToPage;
    private TextInputEditText etTransferGoToPage;
    
    private InvestorAssetAdapter assetAdapter;
    private InvestorTransferAdapter transferAdapter;
    
    private int currentAssetPage = 1;
    private int currentTransferPage = 1;
    private int assetTotalPages = 1;
    private int transferTotalPages = 1;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_invest_fund_detail);
        
        investorId = getIntent().getIntExtra("manager_id", 0);
        investorName = getIntent().getStringExtra("manager_name");
        productId = getIntent().getStringExtra("product_id");
        fundSide = getIntent().getBooleanExtra("fund_side", false);
        
        executor = Executors.newSingleThreadExecutor();
        
        initViews();
        setupRecyclerViews();
        loadData();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        tvManagerName = findViewById(R.id.tvManagerName);
        tvTotalAsset = findViewById(R.id.tvTotalAsset);
        tvPrincipal = findViewById(R.id.tvPrincipal);
        tvProfit = findViewById(R.id.tvProfit);
        tvDailyProfit = findViewById(R.id.tvDailyProfit);
        tvDailyRate = findViewById(R.id.tvDailyRate);
        tvShares = findViewById(R.id.tvShares);
        tvCurrentNetValue = findViewById(R.id.tvCurrentNetValue);
        tvShareRatio = findViewById(R.id.tvShareRatio);
        rvTransfers = findViewById(R.id.rvTransfers);
        rvAssetRecords = findViewById(R.id.rvAssetRecords);
        progressBar = findViewById(R.id.progressBar);
        
        llAssetPagination = findViewById(R.id.llAssetPagination);
        tvAssetPrevPage = findViewById(R.id.tvAssetPrevPage);
        tvAssetPageInfo = findViewById(R.id.tvAssetPageInfo);
        tvAssetNextPage = findViewById(R.id.tvAssetNextPage);
        tvAssetGoToPage = findViewById(R.id.tvAssetGoToPage);
        etAssetGoToPage = findViewById(R.id.etAssetGoToPage);
        
        llTransferPagination = findViewById(R.id.llTransferPagination);
        tvTransferPrevPage = findViewById(R.id.tvTransferPrevPage);
        tvTransferPageInfo = findViewById(R.id.tvTransferPageInfo);
        tvTransferNextPage = findViewById(R.id.tvTransferNextPage);
        tvTransferGoToPage = findViewById(R.id.tvTransferGoToPage);
        etTransferGoToPage = findViewById(R.id.etTransferGoToPage);
        
        ivBack.setOnClickListener(v -> finish());
        
        if (investorName != null && !investorName.isEmpty()) {
            tvManagerName.setText(investorName);
        }
        
        tvAssetPrevPage.setOnClickListener(v -> {
            if (currentAssetPage > 1) {
                currentAssetPage--;
                loadData();
            }
        });
        
        tvAssetNextPage.setOnClickListener(v -> {
            if (currentAssetPage < assetTotalPages) {
                currentAssetPage++;
                loadData();
            }
        });
        
        tvAssetGoToPage.setOnClickListener(v -> {
            String pageStr = etAssetGoToPage.getText() != null ? 
                etAssetGoToPage.getText().toString().trim() : "";
            if (TextUtils.isEmpty(pageStr)) {
                Toast.makeText(this, "请输入页码", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                int page = Integer.parseInt(pageStr);
                if (page < 1 || page > assetTotalPages) {
                    Toast.makeText(this, "页码必须在 1-" + assetTotalPages + " 之间", Toast.LENGTH_SHORT).show();
                    return;
                }
                currentAssetPage = page;
                loadData();
            } catch (NumberFormatException e) {
                Toast.makeText(this, "请输入有效的页码", Toast.LENGTH_SHORT).show();
            }
        });
        
        tvTransferPrevPage.setOnClickListener(v -> {
            if (currentTransferPage > 1) {
                currentTransferPage--;
                loadData();
            }
        });
        
        tvTransferNextPage.setOnClickListener(v -> {
            if (currentTransferPage < transferTotalPages) {
                currentTransferPage++;
                loadData();
            }
        });
        
        tvTransferGoToPage.setOnClickListener(v -> {
            String pageStr = etTransferGoToPage.getText() != null ? 
                etTransferGoToPage.getText().toString().trim() : "";
            if (TextUtils.isEmpty(pageStr)) {
                Toast.makeText(this, "请输入页码", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                int page = Integer.parseInt(pageStr);
                if (page < 1 || page > transferTotalPages) {
                    Toast.makeText(this, "页码必须在 1-" + transferTotalPages + " 之间", Toast.LENGTH_SHORT).show();
                    return;
                }
                currentTransferPage = page;
                loadData();
            } catch (NumberFormatException e) {
                Toast.makeText(this, "请输入有效的页码", Toast.LENGTH_SHORT).show();
            }
        });
    }
    
    private void setupRecyclerViews() {
        assetAdapter = new InvestorAssetAdapter();
        rvAssetRecords.setLayoutManager(new LinearLayoutManager(this));
        rvAssetRecords.setAdapter(assetAdapter);
        
        transferAdapter = new InvestorTransferAdapter();
        rvTransfers.setLayoutManager(new LinearLayoutManager(this));
        rvTransfers.setAdapter(transferAdapter);
    }
    
    private void loadData() {
        progressBar.setVisibility(View.VISIBLE);
        
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = fundSide
                    ? ApiService.getFundInvestorDetail(investorId, productId)
                    : ApiService.getInvestFundDetail(investorId, productId);
                
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    if (response.isSuccess() && response.getData() != null) {
                        updateUI(response.getData());
                    } else {
                        Toast.makeText(this, response.getMessage() != null ? 
                            response.getMessage() : "加载失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "加载失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    @SuppressWarnings("unchecked")
    private void updateUI(Map<String, Object> data) {
        Map<String, Object> investor = (Map<String, Object>) data.get("investor");
        if (investor != null) {
            String name = getString(investor, "real_name");
            if (name == null || name.isEmpty()) {
                name = getString(investor, "username");
            }
            tvManagerName.setText(name + " (ID: " + getInt(investor, "investor_id") + ")");
            tvShareRatio.setText(getInt(investor, "share_ratio") + "%");
        }
        
        double principal = getDouble(data, "principal");
        double shares = getDouble(data, "shares");
        double totalAsset = getDouble(data, "totalAsset");
        double profit = getDouble(data, "profit");
        
        tvPrincipal.setText("¥" + FormatUtils.formatMoney(principal));
        tvShares.setText(FormatUtils.formatShares(shares) + "份");
        tvTotalAsset.setText("¥" + FormatUtils.formatMoney(totalAsset));
        tvProfit.setText(FormatUtils.formatMoneyWithSign(profit));
        tvProfit.setTextColor((int) FormatUtils.getColorByValue(profit));
        
        Object dailyProfitObj = data.get("dailyProfit");
        Object dailyRateObj = data.get("dailyRate");
        Object currentNetValueObj = data.get("currentNetValue");
        
        if (dailyProfitObj != null && dailyProfitObj instanceof Number) {
            double dailyProfit = ((Number) dailyProfitObj).doubleValue();
            tvDailyProfit.setText(FormatUtils.formatMoneyWithSign(dailyProfit));
            tvDailyProfit.setTextColor((int) FormatUtils.getColorByValue(dailyProfit));
        } else {
            tvDailyProfit.setText("-");
        }
        
        if (dailyRateObj != null && dailyRateObj instanceof Number) {
            double dailyRate = ((Number) dailyRateObj).doubleValue();
            tvDailyRate.setText(FormatUtils.formatPercentWithSign(dailyRate));
            tvDailyRate.setTextColor((int) FormatUtils.getColorByValue(dailyRate));
        } else {
            tvDailyRate.setText("-");
        }
        
        if (currentNetValueObj != null && currentNetValueObj instanceof Number) {
            double currentNetValue = ((Number) currentNetValueObj).doubleValue();
            tvCurrentNetValue.setText(String.format("%.5f", currentNetValue));
        } else {
            tvCurrentNetValue.setText("-");
        }
        
        List<Map<String, Object>> assetRecords = (List<Map<String, Object>>) data.get("assetRecords");
        if (assetRecords != null) {
            assetAdapter.setData(assetRecords);
        }
        
        Map<String, Object> assetPagination = (Map<String, Object>) data.get("assetPagination");
        if (assetPagination != null) {
            assetTotalPages = getInt(assetPagination, "total_pages");
            boolean hasPrev = getBoolean(assetPagination, "has_prev");
            boolean hasNext = getBoolean(assetPagination, "has_next");
            
            if (assetTotalPages > 1) {
                llAssetPagination.setVisibility(View.VISIBLE);
                tvAssetPageInfo.setText("第 " + currentAssetPage + "/" + assetTotalPages + " 页");
                tvAssetPrevPage.setEnabled(hasPrev);
                tvAssetPrevPage.setTextColor(hasPrev ? 
                    getResources().getColor(R.color.primary) : Color.parseColor("#CCCCCC"));
                tvAssetNextPage.setEnabled(hasNext);
                tvAssetNextPage.setTextColor(hasNext ? 
                    getResources().getColor(R.color.primary) : Color.parseColor("#CCCCCC"));
            } else {
                llAssetPagination.setVisibility(View.GONE);
            }
        }
        
        List<Map<String, Object>> transfers = (List<Map<String, Object>>) data.get("transfers");
        if (transfers != null) {
            transferAdapter.setData(transfers);
        }
        
        Map<String, Object> transferSharesCalc = (Map<String, Object>) data.get("transferSharesCalc");
        if (transferSharesCalc != null) {
            transferAdapter.setTransferSharesCalc(transferSharesCalc);
        }
        
        Map<String, Object> transferPagination = (Map<String, Object>) data.get("transferPagination");
        if (transferPagination != null) {
            transferTotalPages = getInt(transferPagination, "total_pages");
            boolean hasPrev = getBoolean(transferPagination, "has_prev");
            boolean hasNext = getBoolean(transferPagination, "has_next");
            
            if (transferTotalPages > 1) {
                llTransferPagination.setVisibility(View.VISIBLE);
                tvTransferPageInfo.setText("第 " + currentTransferPage + "/" + transferTotalPages + " 页");
                tvTransferPrevPage.setEnabled(hasPrev);
                tvTransferPrevPage.setTextColor(hasPrev ? 
                    getResources().getColor(R.color.primary) : Color.parseColor("#CCCCCC"));
                tvTransferNextPage.setEnabled(hasNext);
                tvTransferNextPage.setTextColor(hasNext ? 
                    getResources().getColor(R.color.primary) : Color.parseColor("#CCCCCC"));
            } else {
                llTransferPagination.setVisibility(View.GONE);
            }
        }
    }
    
    private String getString(Map<String, Object> map, String key) {
        Object obj = map.get(key);
        return obj != null ? obj.toString() : "";
    }
    
    private int getInt(Map<String, Object> map, String key) {
        Object obj = map.get(key);
        if (obj instanceof Number) {
            return ((Number) obj).intValue();
        }
        return 0;
    }
    
    private double getDouble(Map<String, Object> map, String key) {
        Object obj = map.get(key);
        if (obj instanceof Number) {
            return ((Number) obj).doubleValue();
        }
        return 0;
    }
    
    private boolean getBoolean(Map<String, Object> map, String key) {
        Object obj = map.get(key);
        if (obj instanceof Boolean) {
            return (Boolean) obj;
        }
        return false;
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
    }
}
