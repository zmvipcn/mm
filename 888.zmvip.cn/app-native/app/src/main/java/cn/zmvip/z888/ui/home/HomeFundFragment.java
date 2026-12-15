package cn.zmvip.z888.ui.home;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.FundRecord;
import cn.zmvip.z888.model.PersonalInvestStats;
import cn.zmvip.z888.model.PersonalInvestTransfer;
import cn.zmvip.z888.ui.adapter.FundAdapter;
import cn.zmvip.z888.ui.adapter.PersonalInvestTransferAdapter;
import cn.zmvip.z888.utils.FormatUtils;

public class HomeFundFragment extends Fragment {
    
    private ExecutorService executor;
    private FundAdapter investFundAdapter;
    private PersonalInvestTransferAdapter transferAdapter;
    
    // 筛选相关变量
    private String filterDate = "";
    private String filterProduct = "";
    private String filterManager = "";
    private String filterType = "";
    
    private List<String> dateList = new ArrayList<>();
    private List<String> productList = new ArrayList<>();
    private List<String> managerList = new ArrayList<>();
    private List<String> managerIdList = new ArrayList<>();
    private List<String> typeList = new ArrayList<>();
    
    // 分页相关变量
    private int currentPage = 1;
    private int totalPages = 1;
    private int totalRecords = 0;
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home_fund_new, container, false);
    }
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        try {
            android.util.Log.d("HomeFundFragment", "HomeFundFragment onViewCreated开始");
            executor = Executors.newSingleThreadExecutor();
            
            android.util.Log.d("HomeFundFragment", "开始setupRecyclerViews...");
            setupRecyclerViews(view);
            android.util.Log.d("HomeFundFragment", "setupRecyclerViews完成");
            
            android.util.Log.d("HomeFundFragment", "开始loadData...");
            loadData(view);
            android.util.Log.d("HomeFundFragment", "loadData已启动");
            
            android.util.Log.d("HomeFundFragment", "HomeFundFragment onViewCreated完成");
        } catch (Exception e) {
            android.util.Log.e("HomeFundFragment", "HomeFundFragment初始化异常", e);
            e.printStackTrace();
        }
    }
    
    private void setupRecyclerViews(View view) {
        try {
            RecyclerView rvInvestFunds = view.findViewById(R.id.rvInvestFunds);
            if (rvInvestFunds != null) {
                investFundAdapter = new FundAdapter();
                investFundAdapter.setOnItemClickListener(record -> {
                    Intent intent = new Intent(requireActivity(), InvestFundDetailActivity.class);
                    intent.putExtra("manager_id", record.getManagerId());
                    intent.putExtra("manager_name", record.getDisplayName());
                    intent.putExtra("product_id", record.getProductId());
                    startActivity(intent);
                });
                rvInvestFunds.setLayoutManager(new LinearLayoutManager(requireContext()));
                rvInvestFunds.setAdapter(investFundAdapter);
            }
            
            RecyclerView rvTransferRecords = view.findViewById(R.id.rvTransferRecords);
            if (rvTransferRecords != null) {
                transferAdapter = new PersonalInvestTransferAdapter();
                rvTransferRecords.setLayoutManager(new LinearLayoutManager(requireContext()));
                rvTransferRecords.setAdapter(transferAdapter);
            }
            
            // 初始化所有筛选列表
            dateList.clear();
            dateList.add("全部");
            
            typeList.clear();
            typeList.add("全部");
            typeList.add("买入");
            typeList.add("赎回");
            
            // 设置所有Spinner的适配器和监听
            setupAllSpinners(view);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void setupAllSpinners(View view) {
        try {
            // 日期筛选
            Spinner spFilterDate = view.findViewById(R.id.spFilterDate);
            if (spFilterDate != null) {
                ArrayAdapter<String> dateAdapter = new ArrayAdapter<>(
                    requireContext(),
                    android.R.layout.simple_spinner_item,
                    dateList
                );
                dateAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spFilterDate.setAdapter(dateAdapter);
                spFilterDate.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(android.widget.AdapterView<?> parent, View v, int position, long id) {
                        if (position > 0) {
                            filterDate = dateList.get(position);
                        } else {
                            filterDate = "";
                        }
                        currentPage = 1;
                        loadTransfers(view);
                    }
                    
                    @Override
                    public void onNothingSelected(android.widget.AdapterView<?> parent) {}
                });
            }
            
            // 类型筛选
            Spinner spFilterType = view.findViewById(R.id.spFilterType);
            if (spFilterType != null) {
                ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(
                    requireContext(),
                    android.R.layout.simple_spinner_item,
                    typeList
                );
                typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spFilterType.setAdapter(typeAdapter);
                spFilterType.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(android.widget.AdapterView<?> parent, View v, int position, long id) {
                        if (position == 1) {
                            filterType = "in";
                        } else if (position == 2) {
                            filterType = "out";
                        } else {
                            filterType = "";
                        }
                        currentPage = 1;
                        loadTransfers(view);
                    }
                    
                    @Override
                    public void onNothingSelected(android.widget.AdapterView<?> parent) {}
                });
            }
            
            // 产品筛选
            Spinner spFilterProduct = view.findViewById(R.id.spFilterProduct);
            if (spFilterProduct != null) {
                ArrayAdapter<String> productAdapter = new ArrayAdapter<>(
                    requireContext(),
                    android.R.layout.simple_spinner_item,
                    productList
                );
                productAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spFilterProduct.setAdapter(productAdapter);
                spFilterProduct.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(android.widget.AdapterView<?> parent, View v, int position, long id) {
                        if (position > 0) {
                            filterProduct = productList.get(position);
                        } else {
                            filterProduct = "";
                        }
                        currentPage = 1;
                        loadTransfers(view);
                    }
                    
                    @Override
                    public void onNothingSelected(android.widget.AdapterView<?> parent) {}
                });
            }
            
            // 经理筛选
            Spinner spFilterManager = view.findViewById(R.id.spFilterManager);
            if (spFilterManager != null) {
                ArrayAdapter<String> managerAdapter = new ArrayAdapter<>(
                    requireContext(),
                    android.R.layout.simple_spinner_item,
                    managerList
                );
                managerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spFilterManager.setAdapter(managerAdapter);
                spFilterManager.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(android.widget.AdapterView<?> parent, View v, int position, long id) {
                        if (position > 0) {
                            filterManager = managerIdList.get(position);
                        } else {
                            filterManager = "";
                        }
                        currentPage = 1;
                        loadTransfers(view);
                    }
                    
                    @Override
                    public void onNothingSelected(android.widget.AdapterView<?> parent) {}
                });
            }
            
            // 上一页
            TextView tvPrevPage = view.findViewById(R.id.tvPrevPage);
            if (tvPrevPage != null) {
                tvPrevPage.setOnClickListener(v -> goToPrevPage(view));
            }
            
            // 下一页
            TextView tvNextPage = view.findViewById(R.id.tvNextPage);
            if (tvNextPage != null) {
                tvNextPage.setOnClickListener(v -> goToNextPage(view));
            }
            
            // 跳转页码
            TextView tvGoPage = view.findViewById(R.id.tvGoPage);
            EditText etPageNum = view.findViewById(R.id.etPageNum);
            if (tvGoPage != null && etPageNum != null) {
                tvGoPage.setOnClickListener(v -> {
                    String pageStr = etPageNum.getText().toString().trim();
                    if (!pageStr.isEmpty()) {
                        try {
                            int page = Integer.parseInt(pageStr);
                            if (page >= 1 && page <= totalPages) {
                                currentPage = page;
                                loadTransfers(view);
                            }
                        } catch (NumberFormatException e) {
                            e.printStackTrace();
                        }
                    }
                });
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void goToPrevPage(View view) {
        if (currentPage > 1) {
            currentPage--;
            loadTransfers(view);
        }
    }
    
    private void goToNextPage(View view) {
        if (currentPage < totalPages) {
            currentPage++;
            loadTransfers(view);
        }
    }
    
    private void updatePaginationUI(View view) {
        try {
            EditText etPageNum = view.findViewById(R.id.etPageNum);
            TextView tvTotalPages = view.findViewById(R.id.tvTotalPages);
            TextView tvPrevPage = view.findViewById(R.id.tvPrevPage);
            TextView tvNextPage = view.findViewById(R.id.tvNextPage);
            
            if (etPageNum != null) {
                etPageNum.setText(String.valueOf(currentPage));
            }
            
            if (tvTotalPages != null) {
                tvTotalPages.setText(String.valueOf(totalPages));
            }
            
            if (tvPrevPage != null) {
                tvPrevPage.setEnabled(currentPage > 1);
                tvPrevPage.setTextColor(currentPage > 1 ? 
                    getResources().getColor(R.color.text_secondary) : 
                    getResources().getColor(android.R.color.darker_gray));
            }
            
            if (tvNextPage != null) {
                tvNextPage.setEnabled(currentPage < totalPages);
                tvNextPage.setTextColor(currentPage < totalPages ? 
                    getResources().getColor(R.color.text_secondary) : 
                    getResources().getColor(android.R.color.darker_gray));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void refreshAllSpinners(View view) {
        try {
            // 刷新日期Spinner
            Spinner spFilterDate = view.findViewById(R.id.spFilterDate);
            if (spFilterDate != null) {
                ArrayAdapter<String> dateAdapter = (ArrayAdapter<String>) spFilterDate.getAdapter();
                if (dateAdapter != null) {
                    dateAdapter.notifyDataSetChanged();
                }
            }
            
            // 刷新产品Spinner
            Spinner spFilterProduct = view.findViewById(R.id.spFilterProduct);
            if (spFilterProduct != null) {
                ArrayAdapter<String> productAdapter = (ArrayAdapter<String>) spFilterProduct.getAdapter();
                if (productAdapter != null) {
                    productAdapter.notifyDataSetChanged();
                }
            }
            
            // 刷新经理Spinner
            Spinner spFilterManager = view.findViewById(R.id.spFilterManager);
            if (spFilterManager != null) {
                ArrayAdapter<String> managerAdapter = (ArrayAdapter<String>) spFilterManager.getAdapter();
                if (managerAdapter != null) {
                    managerAdapter.notifyDataSetChanged();
                }
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void loadData(View view) {
        try {
            loadStats(view);
            loadInvestFunds(view);
            loadTransfers(view);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    public void refreshData() {
        if (getView() != null) {
            currentPage = 1;
            loadData(getView());
        }
    }
    
    private void loadStats(View view) {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getPersonalInvestStats();
                if (response != null && response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    PersonalInvestStats stats = new PersonalInvestStats();
                    if (data.containsKey("total_asset")) {
                        stats.setTotalAsset(((Number) data.get("total_asset")).doubleValue());
                    }
                    if (data.containsKey("total_principal")) {
                        stats.setTotalPrincipal(((Number) data.get("total_principal")).doubleValue());
                    }
                    if (data.containsKey("total_profit")) {
                        stats.setTotalProfit(((Number) data.get("total_profit")).doubleValue());
                    }
                    if (data.containsKey("total_daily_profit")) {
                        stats.setTotalDailyProfit(((Number) data.get("total_daily_profit")).doubleValue());
                    }
                    requireActivity().runOnUiThread(() -> {
                        updateStatsUI(view, stats);
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private void updateStatsUI(View view, PersonalInvestStats stats) {
        try {
            TextView tvTotalAsset = view.findViewById(R.id.tvTotalAsset);
            if (tvTotalAsset != null) {
                tvTotalAsset.setText("¥" + FormatUtils.formatMoney(stats.getTotalAsset()));
            }
            
            TextView tvTotalPrincipal = view.findViewById(R.id.tvTotalPrincipal);
            if (tvTotalPrincipal != null) {
                tvTotalPrincipal.setText("¥" + FormatUtils.formatMoney(stats.getTotalPrincipal()));
            }
            
            TextView tvTotalProfit = view.findViewById(R.id.tvTotalProfit);
            if (tvTotalProfit != null) {
                double profit = stats.getTotalProfit();
                tvTotalProfit.setText(FormatUtils.formatMoneyWithSign(profit));
                tvTotalProfit.setTextColor((int) FormatUtils.getColorByValue(profit));
            }
            
            TextView tvDailyProfit = view.findViewById(R.id.tvDailyProfit);
            if (tvDailyProfit != null) {
                double dailyProfit = stats.getTotalDailyProfit();
                tvDailyProfit.setText(FormatUtils.formatMoneyWithSign(dailyProfit));
                tvDailyProfit.setTextColor((int) FormatUtils.getColorByValue(dailyProfit));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void loadInvestFunds(View view) {
        executor.execute(() -> {
            try {
                ApiResponse<List<FundRecord>> response = ApiService.getMyInvestFunds();
                if (response != null && response.isSuccess() && response.getData() != null) {
                    requireActivity().runOnUiThread(() -> {
                        if (investFundAdapter != null) {
                            investFundAdapter.setData(response.getData());
                        }
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private void loadTransfers(View view) {
        executor.execute(() -> {
            try {
                android.util.Log.d("HomeFundFragment", "开始加载资金流水记录...页: " + currentPage);
                ApiResponse<Map<String, Object>> response = ApiService.getPersonalInvestTransfers(filterDate, filterProduct, filterManager, filterType, currentPage);
                android.util.Log.d("HomeFundFragment", "资金流水API响应: " + (response != null));
                if (response != null) {
                    android.util.Log.d("HomeFundFragment", "资金流水API响应成功: " + response.isSuccess());
                    android.util.Log.d("HomeFundFragment", "资金流水数据: " + (response.getData() != null));
                }
                if (response != null && response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    
                    // 处理分页信息
                    if (data.containsKey("pagination")) {
                        Object paginationObj = data.get("pagination");
                        if (paginationObj instanceof Map) {
                            Map<String, Object> pagination = (Map<String, Object>) paginationObj;
                            if (pagination.containsKey("page")) {
                                Object pageObj = pagination.get("page");
                                if (pageObj instanceof Number) {
                                    currentPage = ((Number) pageObj).intValue();
                                }
                            }
                            if (pagination.containsKey("total_pages")) {
                                Object totalPagesObj = pagination.get("total_pages");
                                if (totalPagesObj instanceof Number) {
                                    totalPages = ((Number) totalPagesObj).intValue();
                                }
                            }
                            if (pagination.containsKey("total")) {
                                Object totalObj = pagination.get("total");
                                if (totalObj instanceof Number) {
                                    totalRecords = ((Number) totalObj).intValue();
                                }
                            }
                        }
                    }
                    
                    // 处理筛选选项
                    if (data.containsKey("filter_options")) {
                        Object filterOptionsObj = data.get("filter_options");
                        if (filterOptionsObj instanceof Map) {
                            Map<String, Object> filterOptions = (Map<String, Object>) filterOptionsObj;
                            
                            // 处理日期列表
                            dateList.clear();
                            dateList.add("全部");
                            if (filterOptions.containsKey("dates")) {
                                Object datesObj = filterOptions.get("dates");
                                if (datesObj instanceof List) {
                                    List<String> dates = (List<String>) datesObj;
                                    for (String date : dates) {
                                        dateList.add(date);
                                    }
                                }
                            }
                            
                            // 处理产品列表
                            productList.clear();
                            productList.add("全部");
                            if (filterOptions.containsKey("products")) {
                                Object productsObj = filterOptions.get("products");
                                if (productsObj instanceof List) {
                                    List<Map<String, Object>> products = (List<Map<String, Object>>) productsObj;
                                    for (Map<String, Object> product : products) {
                                        if (product.containsKey("product_id")) {
                                            productList.add((String) product.get("product_id"));
                                        }
                                    }
                                }
                            }
                            
                            // 处理经理列表
                            managerList.clear();
                            managerIdList.clear();
                            managerList.add("全部");
                            managerIdList.add("");
                            if (filterOptions.containsKey("managers")) {
                                Object managersObj = filterOptions.get("managers");
                                if (managersObj instanceof List) {
                                    List<Map<String, Object>> managers = (List<Map<String, Object>>) managersObj;
                                    for (Map<String, Object> manager : managers) {
                                        String managerName = "";
                                        String managerIdStr = "";
                                        if (manager.containsKey("real_name") && manager.get("real_name") != null) {
                                            managerName = (String) manager.get("real_name");
                                        } else if (manager.containsKey("username")) {
                                            managerName = (String) manager.get("username");
                                        }
                                        if (manager.containsKey("id")) {
                                            Object managerIdObj = manager.get("id");
                                            managerIdStr = String.valueOf(managerIdObj);
                                        }
                                        managerList.add(managerName);
                                        managerIdList.add(managerIdStr);
                                    }
                                }
                            }
                        }
                    }
                    
                    // 处理转账记录
                    List<PersonalInvestTransfer> transferRecords = new ArrayList<>();
                    if (data.containsKey("transfers")) {
                        Object transfersObj = data.get("transfers");
                        if (transfersObj instanceof List) {
                            List<Map<String, Object>> transfers = (List<Map<String, Object>>) transfersObj;
                            for (Map<String, Object> item : transfers) {
                                PersonalInvestTransfer record = new PersonalInvestTransfer();
                                
                                Object idObj = getValueByKeys(item, "id");
                                if (idObj instanceof Number) {
                                    record.setId(((Number) idObj).intValue());
                                }
                                
                                Object fromUserIdObj = getValueByKeys(item, "from_user_id", "fromUserId");
                                if (fromUserIdObj instanceof Number) {
                                    record.setFromUserId(((Number) fromUserIdObj).intValue());
                                }
                                
                                Object toUserIdObj = getValueByKeys(item, "to_user_id", "toUserId");
                                if (toUserIdObj instanceof Number) {
                                    record.setToUserId(((Number) toUserIdObj).intValue());
                                }
                                
                                String transferType = (String) getValueByKeys(item, "transfer_type", "transferType", "type");
                                record.setTransferType(transferType);
                                record.setDisplayType(transferType); // 设置displayType为transferType
                                
                                Object amountObj = getValueByKeys(item, "amount");
                                if (amountObj instanceof Number) {
                                    record.setAmount(((Number) amountObj).doubleValue());
                                }
                                
                                Object sharesObj = getValueByKeys(item, "shares");
                                if (sharesObj instanceof Number) {
                                    record.setShares(((Number) sharesObj).doubleValue());
                                }
                                
                                Object pricePerShareObj = getValueByKeys(item, "price_per_share", "pricePerShare");
                                if (pricePerShareObj instanceof Number) {
                                    record.setPricePerShare(((Number) pricePerShareObj).doubleValue());
                                }
                                
                                Object remainingSharesObj = getValueByKeys(item, "remaining_shares", "remainingShares");
                                if (remainingSharesObj instanceof Number) {
                                    record.setRemainingShares(((Number) remainingSharesObj).doubleValue());
                                }
                                
                                record.setTransferDate((String) getValueByKeys(item, "transfer_date", "transferDate", "date"));
                                record.setNotes((String) getValueByKeys(item, "notes", "note", "remark"));
                                
                                Object confirmedObj = getValueByKeys(item, "confirmed");
                                if (confirmedObj instanceof Number) {
                                    record.setConfirmed(((Number) confirmedObj).intValue());
                                }
                                
                                record.setConfirmedAt((String) getValueByKeys(item, "confirmed_at", "confirmedAt"));
                                record.setFromName((String) getValueByKeys(item, "from_name", "fromName", "from_real_name", "manager_name", "username"));
                                record.setToName((String) getValueByKeys(item, "to_name", "toName"));
                                
                                record.setCreatedAt((String) getValueByKeys(item, "created_at", "createdAt"));
                                record.setProductId((String) getValueByKeys(item, "product_id"));
                                // 优先使用product_name字段，如果没有则使用product_id
                                Object productNameObj = getValueByKeys(item, "product_name");
                                if (productNameObj != null && !productNameObj.toString().isEmpty()) {
                                    record.setProductName((String) productNameObj);
                                } else {
                                    record.setProductName((String) getValueByKeys(item, "product_id"));
                                }
                                
                                transferRecords.add(record);
                            }
                        }
                    }
                    
                    requireActivity().runOnUiThread(() -> {
                        try {
                            android.util.Log.d("HomeFundFragment", "设置资金流水数据到适配器，数据数量: " + transferRecords.size());
                            
                            // 刷新所有筛选下拉列表
                            refreshAllSpinners(view);
                            
                            if (transferAdapter != null) {
                                transferAdapter.setData(transferRecords);
                                android.util.Log.d("HomeFundFragment", "资金流水适配器项目数量: " + transferAdapter.getItemCount());
                            }
                            
                            // 更新分页UI
                            updatePaginationUI(view);
                            
                        } catch (Exception e) {
                            android.util.Log.e("HomeFundFragment", "更新UI异常", e);
                            e.printStackTrace();
                        }
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("HomeFundFragment", "加载资金流水异常", e);
                e.printStackTrace();
            }
        });
    }
    
    private Object getValueByKeys(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            if (map.containsKey(key)) {
                return map.get(key);
            }
        }
        return null;
    }
    
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
