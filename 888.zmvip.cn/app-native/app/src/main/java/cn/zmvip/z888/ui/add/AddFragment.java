package cn.zmvip.z888.ui.add;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Friend;
import cn.zmvip.z888.model.FundRecord;
import cn.zmvip.z888.model.StockQuote;
import cn.zmvip.z888.ui.home.HomeHoldingsFragment;

public class AddFragment extends Fragment {
    
    private View layoutAsset;
    private View layoutStockTrade;
    private View layoutTransfer;
    private TextInputEditText etAssetDate;
    private TextInputEditText etTotalAsset;
    private RadioGroup rgTransferType;
    private RadioButton rbTransferIn;
    private RadioButton rbTransferOut;
    private com.google.android.material.textfield.TextInputLayout tilFriend;
    private TextInputEditText etFriend;
    private TextInputEditText etAmount;
    private TextInputEditText etTransferDate;
    private TextInputEditText etTransferNotes;
    private TextInputEditText etProduct;
    private TextInputEditText etSecondPassword;
    private TextInputEditText etStockCode;
    private TextInputEditText etStockName;
    private TextInputEditText etStockDate;
    private TextInputEditText etStockPrice;
    private TextInputEditText etStockShares;
    private TextInputEditText etStockNotes;
    private RadioGroup rgStockTradeType;
    private MaterialButton btnSave;
    private MaterialButton btnSaveTransfer;
    private MaterialButton btnSaveStock;
    private MaterialButton btnQueryStock;
    private MaterialButton btnTransferAll;
    private View progressBar;
    private TextView tvAmountHint;
    
    private ExecutorService executor;
    private Calendar calendar = Calendar.getInstance();
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private Calendar stockCalendar = Calendar.getInstance();
    private int selectedFriendId = 0;
    private int currentTab = 0;
    private String selectedTransferType = "";
    private String selectedProductId = "";
    private String selectedProductName = "";
    private String stockTradeType = "buy";
    private String stockName = "";
    private double maxAmount = 0;
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_add, container, false);
        
        executor = Executors.newSingleThreadExecutor();
        
        initViews(view);
        setupListeners(view);
        
        etAssetDate.setText(dateFormat.format(calendar.getTime()));
        etTransferDate.setText(dateFormat.format(calendar.getTime()));
        etStockDate.setText(dateFormat.format(stockCalendar.getTime()));
        
        return view;
    }
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
    }
    
    private void initViews(View view) {
        layoutAsset = view.findViewById(R.id.layoutAsset);
        layoutStockTrade = view.findViewById(R.id.layoutStockTrade);
        layoutTransfer = view.findViewById(R.id.layoutTransfer);
        etAssetDate = view.findViewById(R.id.etAssetDate);
        etTotalAsset = view.findViewById(R.id.etTotalAsset);
        rgTransferType = view.findViewById(R.id.rgTransferType);
        rbTransferIn = view.findViewById(R.id.rbTransferIn);
        rbTransferOut = view.findViewById(R.id.rbTransferOut);
        tilFriend = view.findViewById(R.id.tilFriend);
        etFriend = view.findViewById(R.id.etFriend);
        etAmount = view.findViewById(R.id.etAmount);
        etTransferDate = view.findViewById(R.id.etTransferDate);
        etTransferNotes = view.findViewById(R.id.etTransferNotes);
        etProduct = view.findViewById(R.id.etProduct);
        etSecondPassword = view.findViewById(R.id.etSecondPassword);
        etStockCode = view.findViewById(R.id.etStockCode);
        etStockName = view.findViewById(R.id.etStockName);
        etStockDate = view.findViewById(R.id.etStockDate);
        etStockPrice = view.findViewById(R.id.etStockPrice);
        etStockShares = view.findViewById(R.id.etStockShares);
        etStockNotes = view.findViewById(R.id.etStockNotes);
        rgStockTradeType = view.findViewById(R.id.rgStockTradeType);
        btnSave = view.findViewById(R.id.btnSave);
        btnSaveTransfer = view.findViewById(R.id.btnSaveTransfer);
        btnSaveStock = view.findViewById(R.id.btnSaveStock);
        btnQueryStock = view.findViewById(R.id.btnQueryStock);
        btnTransferAll = view.findViewById(R.id.btnTransferAll);
        progressBar = view.findViewById(R.id.progressBar);
        tvAmountHint = view.findViewById(R.id.tvAmountHint);
        
        rgTransferType.clearCheck();
        selectedTransferType = "";
    }
    
    private void setupListeners(View view) {
        etAssetDate.setOnClickListener(v -> showDatePicker(etAssetDate));
        etTransferDate.setOnClickListener(v -> showDatePicker(etTransferDate));
        etFriend.setOnClickListener(v -> showFriendPicker());
        btnSave.setOnClickListener(v -> saveAsset());
        btnSaveTransfer.setOnClickListener(v -> saveTransfer());
        btnSaveStock.setOnClickListener(v -> saveStockTrade());
        btnQueryStock.setOnClickListener(v -> queryStock());
        etStockDate.setOnClickListener(v -> showStockDatePicker());
        etStockCode.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus && etStockCode.getText() != null
                    && !TextUtils.isEmpty(etStockCode.getText().toString().trim())) {
                queryStock();
            }
        });
        rgStockTradeType.setOnCheckedChangeListener((group, checkedId) -> {
            stockTradeType = checkedId == R.id.rbStockSell ? "sell" : "buy";
            btnSaveStock.setText(stockTradeType.equals("sell") ? "提交卖出" : "提交买入");
        });
        btnTransferAll.setOnClickListener(v -> fillTransferAll());
        rgTransferType.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbTransferIn) {
                selectedTransferType = "in";
                handleTransferTypeChange();
            } else if (checkedId == R.id.rbTransferOut) {
                selectedTransferType = "out";
                handleTransferTypeChange();
            }
        });
        etProduct.setOnClickListener(v -> showProductPicker());
    }
    
    private void handleTransferTypeChange() {
        maxAmount = 0;
        etAmount.setText("");
        btnTransferAll.setVisibility(View.GONE);
        if (tilFriend != null) {
            tilFriend.setHint(selectedTransferType.equals("in") ? "点击选择好友" : "点击选择基金经理");
        }
        
        if (selectedTransferType.equals("in")) {
            maxAmount = 100000;
            tvAmountHint.setText("单笔买入最高 10万元");
        } else if (selectedTransferType.equals("out")) {
            if (selectedFriendId > 0) {
                loadInvestorAsset();
            } else {
                tvAmountHint.setText("out".equals(selectedTransferType) ? "请先选择基金经理" : "请先选择好友");
            }
        } else {
            tvAmountHint.setText("请先选择类型");
        }
    }
    
    private void loadInvestorAsset() {
        tvAmountHint.setText("正在获取产品资产...");

        executor.execute(() -> {
            try {
                String date = etTransferDate.getText() != null ?
                    etTransferDate.getText().toString().trim() : "";
                ApiResponse<Map<String, Object>> response =
                    ApiService.getMyFundAsset(selectedFriendId, date, selectedProductId);
                
                requireActivity().runOnUiThread(() -> {
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        Map<String, Object> data = response.getData();
                        Object totalAssetObj = data.get("total_asset");
                        if (totalAssetObj instanceof Number) {
                            maxAmount = ((Number) totalAssetObj).doubleValue();
                            maxAmount = Math.round(maxAmount * 100) / 100.0;
                            
                            Object previousDateObj = data.get("previous_date");
                            String dateInfo = previousDateObj != null ? 
                                " (上一交易日 " + previousDateObj.toString() + ")" : "";
                            if (maxAmount > 0) {
                                tvAmountHint.setText("该产品上一交易日总资产: ¥" +
                                    String.format("%.2f", maxAmount) + dateInfo + "，赎回不能超过此金额");
                                    btnTransferAll.setVisibility(View.VISIBLE);
                            } else {
                                tvAmountHint.setText("该产品上一交易日总资产为 0，无法赎回");
                                btnTransferAll.setVisibility(View.GONE);
                            }
                        }
                    } else {
                        tvAmountHint.setText("获取用户资产失败");
                    }
                });
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    tvAmountHint.setText("获取用户资产失败: " + e.getMessage());
                });
            }
        });
    }
    
    private void fillTransferAll() {
        etAmount.setText(String.format("%.2f", maxAmount));
    }
    
    public void switchTab(int position) {
        currentTab = position;
        if (layoutAsset != null && layoutTransfer != null && layoutStockTrade != null) {
            if (position == 0) {
                layoutAsset.setVisibility(View.VISIBLE);
                layoutStockTrade.setVisibility(View.VISIBLE);
                layoutTransfer.setVisibility(View.GONE);
            } else {
                layoutAsset.setVisibility(View.GONE);
                layoutStockTrade.setVisibility(View.GONE);
                layoutTransfer.setVisibility(View.VISIBLE);
            }
        }
    }

    private void showStockDatePicker() {
        new DatePickerDialog(requireContext(),
                (view, year, month, dayOfMonth) -> {
                    stockCalendar.set(year, month, dayOfMonth);
                    etStockDate.setText(dateFormat.format(stockCalendar.getTime()));
                },
                stockCalendar.get(Calendar.YEAR),
                stockCalendar.get(Calendar.MONTH),
                stockCalendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void queryStock() {
        String code = etStockCode.getText() != null ? etStockCode.getText().toString().trim() : "";
        if (TextUtils.isEmpty(code)) {
            Toast.makeText(requireContext(), "请输入股票代码", Toast.LENGTH_SHORT).show();
            return;
        }
        btnQueryStock.setEnabled(false);
        executor.execute(() -> {
            try {
                ApiResponse<StockQuote> response = ApiService.getStockQuote(code.toUpperCase(Locale.ROOT));
                requireActivity().runOnUiThread(() -> {
                    btnQueryStock.setEnabled(true);
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        StockQuote quote = response.getData();
                        stockName = quote.name == null ? "" : quote.name;
                        etStockName.setText(stockName);
                        if (quote.currentPrice > 0 && (etStockPrice.getText() == null
                                || TextUtils.isEmpty(etStockPrice.getText().toString().trim()))) {
                            etStockPrice.setText(String.format(Locale.getDefault(), "%.2f", quote.currentPrice));
                        }
                        if (!TextUtils.isEmpty(quote.code)) {
                            etStockCode.setText(quote.code);
                        }
                    } else {
                        Toast.makeText(requireContext(), response != null ? response.getMessage() : "查询失败",
                                Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    btnQueryStock.setEnabled(true);
                    Toast.makeText(requireContext(), "查询失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void saveStockTrade() {
        String code = etStockCode.getText() != null ? etStockCode.getText().toString().trim() : "";
        String date = etStockDate.getText() != null ? etStockDate.getText().toString().trim() : "";
        String priceStr = etStockPrice.getText() != null ? etStockPrice.getText().toString().trim() : "";
        String sharesStr = etStockShares.getText() != null ? etStockShares.getText().toString().trim() : "";
        String notes = etStockNotes.getText() != null ? etStockNotes.getText().toString().trim() : "";

        if (TextUtils.isEmpty(code)) {
            Toast.makeText(requireContext(), "请输入股票代码", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(priceStr)) {
            Toast.makeText(requireContext(), "请输入成交价", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(sharesStr)) {
            Toast.makeText(requireContext(), "请输入数量", Toast.LENGTH_SHORT).show();
            return;
        }
        final double price;
        final double shares;
        try {
            price = Double.parseDouble(priceStr);
            shares = Double.parseDouble(sharesStr);
        } catch (NumberFormatException e) {
            Toast.makeText(requireContext(), "价格或数量格式不正确", Toast.LENGTH_SHORT).show();
            return;
        }
        if (price <= 0 || shares <= 0) {
            Toast.makeText(requireContext(), "价格和数量必须大于 0", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnSaveStock.setEnabled(false);
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.addStockTransaction(
                        stockTradeType, code.toUpperCase(Locale.ROOT), date, price, shares, notes);
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveStock.setEnabled(true);
                    if (response != null && response.isSuccess()) {
                        HomeHoldingsFragment.notifyHoldingsChanged();
                        Toast.makeText(requireContext(), stockTradeType.equals("sell")
                                ? "卖出成功，持仓已更新" : "买入成功，持仓已更新", Toast.LENGTH_SHORT).show();
                        clearStockForm();
                    } else {
                        Toast.makeText(requireContext(), response != null ? response.getMessage() : "提交失败",
                                Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveStock.setEnabled(true);
                    Toast.makeText(requireContext(), "提交失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void clearStockForm() {
        etStockCode.setText("");
        etStockName.setText("");
        etStockPrice.setText("");
        etStockShares.setText("");
        etStockNotes.setText("");
        stockName = "";
        stockTradeType = "buy";
        rgStockTradeType.check(R.id.rbStockBuy);
        btnSaveStock.setText("提交买入");
    }
    
    private void showDatePicker(TextInputEditText editText) {
        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth);
                    editText.setText(dateFormat.format(calendar.getTime()));
                    
                    if (editText == etTransferDate && selectedTransferType.equals("out") && selectedFriendId > 0) {
                        loadInvestorAsset();
                    }
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }
    
    private void showFriendPicker() {
        if (selectedTransferType.isEmpty()) {
            Toast.makeText(requireContext(), "请先选择类型", Toast.LENGTH_SHORT).show();
            return;
        }
        
        executor.execute(() -> {
            try {
                if (selectedTransferType.equals("in")) {
                    ApiResponse<List<Friend>> friendResponse = ApiService.getFriends();
                    if (friendResponse != null && friendResponse.isSuccess() && friendResponse.getData() != null && !friendResponse.getData().isEmpty()) {
                        requireActivity().runOnUiThread(() -> {
                            List<Friend> allFriends = new java.util.ArrayList<>(friendResponse.getData());
                            boolean hasSelf = false;
                            for (Friend f : allFriends) {
                                if (f.getId() == cn.zmvip.z888.utils.PreferenceManager.getUserId()) {
                                    hasSelf = true;
                                    break;
                                }
                            }
                            if (!hasSelf) {
                                Friend selfFriend = new Friend();
                                selfFriend.setId(cn.zmvip.z888.utils.PreferenceManager.getUserId());
                                selfFriend.setUsername(cn.zmvip.z888.utils.PreferenceManager.getUsername());
                                selfFriend.setRealName(cn.zmvip.z888.utils.PreferenceManager.getRealName());
                                allFriends.add(0, selfFriend);
                            }
                            FriendPickerDialog.show(requireContext(), allFriends, cn.zmvip.z888.utils.PreferenceManager.getUserId(), "选择好友（买入）", friend -> {
                                selectedFriendId = friend.getId();
                                etFriend.setText(friend.getDisplayName());
                                handleTransferTypeChange();
                                loadProducts(selectedFriendId, selectedTransferType);
                            });
                        });
                    } else {
                        requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "暂无好友", Toast.LENGTH_SHORT).show());
                    }
                } else {
                    ApiResponse<List<FundRecord>> fundResponse = ApiService.getMyInvestFunds();
                    if (fundResponse != null && fundResponse.isSuccess() && fundResponse.getData() != null && !fundResponse.getData().isEmpty()) {
                        requireActivity().runOnUiThread(() -> {
                            String[] names = new String[fundResponse.getData().size()];
                            for (int i = 0; i < fundResponse.getData().size(); i++) {
                                FundRecord fund = fundResponse.getData().get(i);
                                names[i] = fund.getDisplayName() + " (ID:" + fund.getManagerId() + ")";
                            }

                            new AlertDialog.Builder(requireContext())
                                    .setTitle("选择我的基金经理（赎回）")
                                    .setItems(names, (dialog, which) -> {
                                        FundRecord fund = fundResponse.getData().get(which);
                                        selectedFriendId = fund.getManagerId();
                                        etFriend.setText(fund.getDisplayName());
                                        loadInvestorAsset();
                                        loadProducts(selectedFriendId, selectedTransferType);
                                    })
                                    .show();
                        });
                    } else {
                        requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "暂无对外投资基金", Toast.LENGTH_SHORT).show());
                    }
                }
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "获取列表失败", Toast.LENGTH_SHORT).show());
            }
        });
    }
    
    private List<Map<String, Object>> productList = new java.util.ArrayList<>();
    
    private void loadProducts(int managerId, String transferType) {
        selectedProductId = "";
        selectedProductName = "";
        if (etProduct != null) {
            etProduct.setText("");
        }
        
        executor.execute(() -> {
            try {
                ApiResponse<List<Map<String, Object>>> response = cn.zmvip.z888.api.ApiService.getManagerProducts(managerId, transferType);
                requireActivity().runOnUiThread(() -> {
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        productList = response.getData();
                        
                        if (managerId == cn.zmvip.z888.utils.PreferenceManager.getUserId() && !productList.isEmpty()) {
                            Map<String, Object> product = productList.get(0);
                            selectedProductId = (String) product.get("product_id");
                            selectedProductName = (String) product.get("product_name");
                            if (etProduct != null) {
                                etProduct.setText(selectedProductName);
                            }
                        }
                    }
                });
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    productList.clear();
                });
            }
        });
    }
    
    private void showProductPicker() {
        if (selectedFriendId == 0) {
            Toast.makeText(requireContext(), "请先选择好友或基金经理", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (productList.isEmpty()) {
            Toast.makeText(requireContext(), "暂无可用产品", Toast.LENGTH_SHORT).show();
            return;
        }
        
        String[] productNames = new String[productList.size()];
        for (int i = 0; i < productList.size(); i++) {
            Map<String, Object> product = productList.get(i);
            productNames[i] = (String) product.get("product_name");
        }
        
        new AlertDialog.Builder(requireContext())
                .setTitle("选择产品")
                .setItems(productNames, (dialog, which) -> {
                    Map<String, Object> product = productList.get(which);
                    selectedProductId = (String) product.get("product_id");
                    selectedProductName = (String) product.get("product_name");
                    if (etProduct != null) {
                        etProduct.setText(selectedProductName);
                    }
                    if (selectedTransferType.equals("out")) {
                        loadInvestorAsset();
                    }
                })
                .show();
    }
    
    private void save() {
        if (currentTab == 0) {
            saveAsset();
        } else {
            saveTransfer();
        }
    }
    
    private void saveAsset() {
        String assetDate = etAssetDate.getText() != null ? etAssetDate.getText().toString().trim() : "";
        String totalAssetStr = etTotalAsset.getText() != null ? etTotalAsset.getText().toString().trim() : "";
        
        if (TextUtils.isEmpty(assetDate)) {
            Toast.makeText(requireContext(), "请选择日期", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(totalAssetStr)) {
            Toast.makeText(requireContext(), "请输入总资产", Toast.LENGTH_SHORT).show();
            return;
        }
        
        double totalAsset = Double.parseDouble(totalAssetStr);
        double cash = 0;
        double stockValue = 0;
        
        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.addAsset(assetDate, totalAsset, cash, stockValue, false);
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    
                    if (response != null && response.isSuccess()) {
                        Map<String, Object> data = response.getData();
                        if (data != null && data.containsKey("exists") && (Boolean) data.get("exists")) {
                            double existingAsset = ((Number) data.get("existing_asset")).doubleValue();
                            double newAsset = ((Number) data.get("new_asset")).doubleValue();
                            
                            new AlertDialog.Builder(requireContext())
                                .setTitle("日期已存在")
                                .setMessage("该日期已有记录：¥" + String.format("%.2f", existingAsset) + 
                                            "\n是否要累加：¥" + String.format("%.2f", newAsset))
                                .setPositiveButton("确认累加", (dialog, which) -> {
                                    saveAssetWithForce(assetDate, totalAsset);
                                })
                                .setNegativeButton("取消", null)
                                .show();
                        } else {
                            Toast.makeText(requireContext(), response.getMessage() != null ? response.getMessage() : "添加成功", Toast.LENGTH_SHORT).show();
                            clearAssetForm();
                        }
                    } else {
                        Toast.makeText(requireContext(), response != null ? response.getMessage() : "添加失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Toast.makeText(requireContext(), "添加失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void saveAssetWithForce(String assetDate, double totalAsset) {
        double cash = 0;
        double stockValue = 0;
        
        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.addAsset(assetDate, totalAsset, cash, stockValue, true);
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    
                    if (response != null && response.isSuccess()) {
                        Toast.makeText(requireContext(), response.getMessage() != null ? response.getMessage() : "添加成功", Toast.LENGTH_SHORT).show();
                        clearAssetForm();
                    } else {
                        Toast.makeText(requireContext(), response != null ? response.getMessage() : "添加失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Toast.makeText(requireContext(), "添加失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void saveTransfer() {
        if (TextUtils.isEmpty(selectedTransferType)) {
            Toast.makeText(requireContext(), "请选择类型", Toast.LENGTH_SHORT).show();
            return;
        }
        String transferType = selectedTransferType;
        String amountStr = etAmount.getText() != null ? etAmount.getText().toString().trim() : "";
        String transferDate = etTransferDate.getText() != null ? etTransferDate.getText().toString().trim() : "";
        String notes = etTransferNotes.getText() != null ? etTransferNotes.getText().toString().trim() : "";
        String secondPassword = etSecondPassword.getText() != null ? etSecondPassword.getText().toString().trim() : "";
        
        if (selectedFriendId == 0) {
            Toast.makeText(requireContext(), "out".equals(transferType) ? "请选择基金经理" : "请选择好友", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(selectedProductId) || TextUtils.isEmpty(selectedProductName)) {
            Toast.makeText(requireContext(), "请选择产品", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(amountStr)) {
            Toast.makeText(requireContext(), "请输入金额", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(transferDate)) {
            Toast.makeText(requireContext(), "请选择日期", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(secondPassword)) {
            Toast.makeText(requireContext(), "请输入交易密码", Toast.LENGTH_SHORT).show();
            return;
        }
        
        double amount = Double.parseDouble(amountStr);
        
        Calendar transferCal = Calendar.getInstance();
        transferCal.setTime(calendar.getTime());
        int dayOfWeek = transferCal.get(Calendar.DAY_OF_WEEK);
        if (dayOfWeek == Calendar.SUNDAY || dayOfWeek == Calendar.SATURDAY) {
            Toast.makeText(requireContext(), "请选择周一至周五的日期！", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (transferType.equals("in") && amount > 100000) {
            Toast.makeText(requireContext(), "买入金额不能超过10万元！", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (transferType.equals("out") && maxAmount > 0 && amount > maxAmount) {
            Toast.makeText(requireContext(), "赎回金额不能超过该用户的总资产！", Toast.LENGTH_SHORT).show();
            return;
        }
        
        progressBar.setVisibility(View.VISIBLE);
        btnSaveTransfer.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.addTransferRequest(transferType, selectedFriendId, amount, transferDate, notes, secondPassword, selectedProductId, selectedProductName);
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveTransfer.setEnabled(true);

                    if (response != null && response.isSuccess()) {
                        Toast.makeText(requireContext(), "申请已提交，等待确认", Toast.LENGTH_SHORT).show();
                        clearTransferForm();
                    } else {
                        Toast.makeText(requireContext(), response != null ? response.getMessage() : "申请失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveTransfer.setEnabled(true);
                    Toast.makeText(requireContext(), "申请失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void clearAssetForm() {
        etTotalAsset.setText("");
    }
    
    private void clearTransferForm() {
        rgTransferType.clearCheck();
        etFriend.setText("");
        etAmount.setText("");
        etTransferNotes.setText("");
        etProduct.setText("");
        etSecondPassword.setText("");
        tvAmountHint.setText("请先选择类型");
        btnTransferAll.setVisibility(View.GONE);
        selectedFriendId = 0;
        selectedTransferType = "";
        selectedProductId = "";
        selectedProductName = "";
        maxAmount = 0;
    }
    
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
