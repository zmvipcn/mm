package cn.zmvip.z888.ui.more;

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
import cn.zmvip.z888.model.Transfer;
import cn.zmvip.z888.ui.adapter.AssetRecordAdapter;
import cn.zmvip.z888.ui.adapter.TransferAdapter;
import cn.zmvip.z888.utils.FormatUtils;

public class FundDetailActivity extends BaseActivity {
    
    private int investorId;
    private String investorName;
    private ExecutorService executor;
    private TransferAdapter transferAdapter;
    private AssetRecordAdapter assetRecordAdapter;
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextView tvInvestorName;
    private TextView tvTotalAsset;
    private TextView tvPrincipal;
    private TextView tvProfit;
    private TextView tvDailyProfit;
    private TextView tvDailyRate;
    private TextView tvShares;
    private TextView tvCurrentNetValue;
    private TextView tvShareRatio;
    private TextView tvStartDate;
    private RecyclerView rvTransfers;
    private RecyclerView rvAssetRecords;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fund_detail);
        
        investorId = getIntent().getIntExtra("investor_id", 0);
        investorName = getIntent().getStringExtra("investor_name");
        
        initViews();
        setupNavigation();
        
        executor = Executors.newSingleThreadExecutor();
        transferAdapter = new TransferAdapter();
        assetRecordAdapter = new AssetRecordAdapter();
        rvTransfers.setLayoutManager(new LinearLayoutManager(this));
        rvTransfers.setAdapter(transferAdapter);
        rvAssetRecords.setLayoutManager(new LinearLayoutManager(this));
        rvAssetRecords.setAdapter(assetRecordAdapter);
        
        if (investorName != null && !investorName.isEmpty()) {
            tvInvestorName.setText(investorName);
        }
        
        loadData();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        tvInvestorName = findViewById(R.id.tvInvestorName);
        tvTotalAsset = findViewById(R.id.tvTotalAsset);
        tvPrincipal = findViewById(R.id.tvPrincipal);
        tvProfit = findViewById(R.id.tvProfit);
        tvDailyProfit = findViewById(R.id.tvDailyProfit);
        tvDailyRate = findViewById(R.id.tvDailyRate);
        tvShares = findViewById(R.id.tvShares);
        tvCurrentNetValue = findViewById(R.id.tvCurrentNetValue);
        tvShareRatio = findViewById(R.id.tvShareRatio);
        tvStartDate = findViewById(R.id.tvStartDate);
        rvTransfers = findViewById(R.id.rvTransfers);
        rvAssetRecords = findViewById(R.id.rvAssetRecords);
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
                ApiResponse<Map<String, Object>> response = ApiService.getFundDetail(investorId, 1, 1);
                if (response != null && response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    runOnUiThread(() -> {
                        updateUI(data);
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    @SuppressWarnings("unchecked")
    private void updateUI(Map<String, Object> data) {
        try {
            if (data.containsKey("investor")) {
                Object investorObj = data.get("investor");
                if (investorObj instanceof Map) {
                    Map<String, Object> investor = (Map<String, Object>) investorObj;
                    if (investor.containsKey("share_ratio")) {
                        Object shareRatioObj = investor.get("share_ratio");
                        if (shareRatioObj instanceof Number) {
                            double shareRatio = ((Number) shareRatioObj).doubleValue();
                            tvShareRatio.setText(String.format("%.0f%%", shareRatio));
                        }
                    }
                    if (investor.containsKey("start_date")) {
                        Object startDateObj = investor.get("start_date");
                        if (startDateObj != null) {
                            tvStartDate.setText(startDateObj.toString());
                        }
                    }
                }
            }
            
            if (data.containsKey("total_asset")) {
                Object totalAssetObj = data.get("total_asset");
                if (totalAssetObj instanceof Number) {
                    double totalAsset = ((Number) totalAssetObj).doubleValue();
                    tvTotalAsset.setText("¥" + FormatUtils.formatMoney(totalAsset));
                }
            }
            
            if (data.containsKey("principal")) {
                Object principalObj = data.get("principal");
                if (principalObj instanceof Number) {
                    double principal = ((Number) principalObj).doubleValue();
                    tvPrincipal.setText("¥" + FormatUtils.formatMoney(principal));
                }
            }
            
            if (data.containsKey("profit")) {
                Object profitObj = data.get("profit");
                if (profitObj instanceof Number) {
                    double profit = ((Number) profitObj).doubleValue();
                    tvProfit.setText(FormatUtils.formatMoneyWithSign(profit));
                    tvProfit.setTextColor((int) FormatUtils.getColorByValue(profit));
                }
            }
            
            if (data.containsKey("daily_profit")) {
                Object dailyProfitObj = data.get("daily_profit");
                if (dailyProfitObj != null && dailyProfitObj instanceof Number) {
                    double dailyProfit = ((Number) dailyProfitObj).doubleValue();
                    tvDailyProfit.setText(FormatUtils.formatMoneyWithSign(dailyProfit));
                    tvDailyProfit.setTextColor((int) FormatUtils.getColorByValue(dailyProfit));
                } else {
                    tvDailyProfit.setText("-");
                }
            }
            
            if (data.containsKey("daily_rate")) {
                Object dailyRateObj = data.get("daily_rate");
                if (dailyRateObj != null && dailyRateObj instanceof Number) {
                    double dailyRate = ((Number) dailyRateObj).doubleValue();
                    tvDailyRate.setText(FormatUtils.formatPercentWithSign(dailyRate));
                    tvDailyRate.setTextColor((int) FormatUtils.getColorByValue(dailyRate));
                } else {
                    tvDailyRate.setText("-");
                }
            }
            
            if (data.containsKey("shares")) {
                Object sharesObj = data.get("shares");
                if (sharesObj instanceof Number) {
                    double shares = ((Number) sharesObj).doubleValue();
                    tvShares.setText(FormatUtils.formatShares(shares) + "份");
                }
            }
            
            if (data.containsKey("current_net_value")) {
                Object currentNetValueObj = data.get("current_net_value");
                if (currentNetValueObj instanceof Number) {
                    double currentNetValue = ((Number) currentNetValueObj).doubleValue();
                    tvCurrentNetValue.setText(String.format("%.5f", currentNetValue));
                }
            }
            
            if (data.containsKey("asset_records")) {
                Object assetRecordsObj = data.get("asset_records");
                if (assetRecordsObj instanceof List) {
                    List<?> assetRecordsRaw = (List<?>) assetRecordsObj;
                    List<Map<String, Object>> assetRecords = new ArrayList<>();
                    for (Object item : assetRecordsRaw) {
                        if (item instanceof Map) {
                            assetRecords.add((Map<String, Object>) item);
                        }
                    }
                    assetRecordAdapter.setData(assetRecords);
                }
            }
            
            if (data.containsKey("transfers")) {
                Object transfersObj = data.get("transfers");
                if (transfersObj instanceof List) {
                    List<?> transfersRaw = (List<?>) transfersObj;
                    List<Transfer> transfers = new ArrayList<>();
                    for (Object item : transfersRaw) {
                        if (item instanceof Map) {
                            Map<String, Object> itemMap = (Map<String, Object>) item;
                            Transfer transfer = new Transfer();
                            
                            if (itemMap.containsKey("id")) {
                                Object idObj = itemMap.get("id");
                                if (idObj instanceof Number) {
                                    transfer.setId(((Number) idObj).intValue());
                                }
                            }
                            if (itemMap.containsKey("transfer_type")) {
                                Object transferTypeObj = itemMap.get("transfer_type");
                                if (transferTypeObj != null) {
                                    transfer.setTransferType(transferTypeObj.toString());
                                }
                            }
                            if (itemMap.containsKey("amount")) {
                                Object amountObj = itemMap.get("amount");
                                if (amountObj instanceof Number) {
                                    transfer.setAmount(((Number) amountObj).doubleValue());
                                }
                            }
                            if (itemMap.containsKey("transfer_date")) {
                                Object transferDateObj = itemMap.get("transfer_date");
                                if (transferDateObj != null) {
                                    transfer.setTransferDate(transferDateObj.toString());
                                }
                            }
                            
                            transfers.add(transfer);
                        }
                    }
                    transferAdapter.setData(transfers);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
