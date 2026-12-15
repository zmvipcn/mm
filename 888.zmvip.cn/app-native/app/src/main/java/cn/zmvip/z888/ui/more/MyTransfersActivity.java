package cn.zmvip.z888.ui.more;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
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
import cn.zmvip.z888.ui.adapter.TransferAdapter;

public class MyTransfersActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private RecyclerView recyclerView;
    private ExecutorService executor;
    private TransferAdapter adapter;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_transfers);
        
        initViews();
        setupNavigation();
        
        executor = Executors.newSingleThreadExecutor();
        adapter = new TransferAdapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);
        
        loadData();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        recyclerView = findViewById(R.id.recyclerView);
    }
    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void loadData() {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getMyTransfers();
                if (response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    Object transfersObj = data.get("transfers");
                    if (transfersObj instanceof List) {
                        List<Transfer> transferList = parseTransferList((List<?>) transfersObj);
                        runOnUiThread(() -> adapter.setData(transferList));
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private List<Transfer> parseTransferList(List<?> list) {
        List<Transfer> transfers = new ArrayList<>();
        for (Object obj : list) {
            if (obj instanceof Map) {
                Map<String, Object> map = (Map<String, Object>) obj;
                Transfer transfer = new Transfer();
                
                Object idObj = map.get("id");
                if (idObj instanceof Number) {
                    transfer.setId(((Number) idObj).intValue());
                }
                
                Object fromUserIdObj = map.get("fromUserId");
                if (fromUserIdObj instanceof Number) {
                    transfer.setFromUserId(((Number) fromUserIdObj).intValue());
                }
                
                Object toUserIdObj = map.get("toUserId");
                if (toUserIdObj instanceof Number) {
                    transfer.setToUserId(((Number) toUserIdObj).intValue());
                }
                
                Object transferTypeObj = map.get("transferType");
                if (transferTypeObj != null) {
                    transfer.setTransferType(transferTypeObj.toString());
                }
                
                Object amountObj = map.get("amount");
                if (amountObj instanceof Number) {
                    transfer.setAmount(((Number) amountObj).doubleValue());
                }
                
                Object sharesObj = map.get("shares");
                if (sharesObj instanceof Number) {
                    transfer.setShares(((Number) sharesObj).doubleValue());
                }
                
                Object pricePerShareObj = map.get("pricePerShare");
                if (pricePerShareObj instanceof Number) {
                    transfer.setPricePerShare(((Number) pricePerShareObj).doubleValue());
                }
                
                Object remainingSharesObj = map.get("remainingShares");
                if (remainingSharesObj instanceof Number) {
                    transfer.setRemainingShares(((Number) remainingSharesObj).doubleValue());
                }
                
                Object productIdObj = map.get("productId");
                if (productIdObj != null) {
                    transfer.setProductId(productIdObj.toString());
                }
                
                Object transferDateObj = map.get("transferDate");
                if (transferDateObj != null) {
                    transfer.setTransferDate(transferDateObj.toString());
                }
                
                Object notesObj = map.get("notes");
                if (notesObj != null) {
                    transfer.setNotes(notesObj.toString());
                }
                
                Object confirmedObj = map.get("confirmed");
                if (confirmedObj instanceof Number) {
                    transfer.setConfirmed(((Number) confirmedObj).intValue());
                }
                
                Object deleteRequestedObj = map.get("deleteRequested");
                if (deleteRequestedObj instanceof Number) {
                    transfer.setDeleteRequested(((Number) deleteRequestedObj).intValue());
                }
                
                Object toNameObj = map.get("toName");
                if (toNameObj != null) {
                    transfer.setToName(toNameObj.toString());
                }
                
                Object createdAtObj = map.get("createdAt");
                if (createdAtObj != null) {
                    transfer.setCreatedAt(createdAtObj.toString());
                }
                
                transfers.add(transfer);
            }
        }
        return transfers;
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
