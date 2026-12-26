package cn.zmvip.z888.ui.add;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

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
import cn.zmvip.z888.model.DailyAsset;
import cn.zmvip.z888.model.Friend;
import cn.zmvip.z888.model.FundRecord;
import cn.zmvip.z888.model.StockSuggestion;
import cn.zmvip.z888.model.TTradingPlan;
import cn.zmvip.z888.model.TTradingPlansResult;
import cn.zmvip.z888.ui.home.HomeHoldingsFragment;
import cn.zmvip.z888.ui.home.HomeTradingFragment;
import cn.zmvip.z888.ui.more.MoreFragment;
import cn.zmvip.z888.utils.TradingDayUtils;

public class AddFragment extends Fragment {
    
    private View layoutAsset;
    private View layoutStockTrade;
    private View layoutTransfer;
    private TextView tvAssetSummary;
    private MaterialButton btnEditAsset;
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
    private TextInputLayout tilStockSearch;
    private TextInputLayout tilStockPrice;
    private TextInputLayout tilStockShares;
    private TextInputLayout tilStockFee;
    private TextInputEditText etStockSearch;
    private TextView tvStockSelected;
    private LinearLayout llStockSuggestions;
    private ImageButton btnStockFeeSettings;
    private TextInputEditText etStockDate;
    private TextInputEditText etStockPrice;
    private TextInputEditText etStockShares;
    private TextInputEditText etStockFee;
    private TextInputEditText etStockNotes;
    private RadioGroup rgStockTradeType;
    private MaterialButton btnSaveTransfer;
    private MaterialButton btnSaveStock;
    private MaterialButton btnTransferAll;
    private View progressBar;
    private TextView tvAmountHint;
    
    private ExecutorService executor;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingStockSearch;
    private StockSuggestion selectedStock;
    private Map<String, Object> cachedStockSettings;
    private boolean feeDialogLoading;
    private Calendar calendar = Calendar.getInstance();
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private Calendar stockCalendar = Calendar.getInstance();
    private int selectedFriendId = 0;
    private int currentTab = 0;
    private String selectedTransferType = "";
    private String selectedProductId = "";
    private String selectedProductName = "";
    private String stockTradeType = "buy";
    private double maxAmount = 0;
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_add, container, false);
        
        executor = Executors.newSingleThreadExecutor();
        
        initViews(view);
        setupListeners(view);
        loadTradingDates();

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
        View editCash = view.findViewById(R.id.tvEditCash);
        if (editCash != null) {
            editCash.setOnClickListener(v -> {
                try {
                    startActivity(new android.content.Intent(requireContext(),
                            cn.zmvip.z888.ui.home.AssetRecordsActivity.class));
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
        tvAssetSummary = view.findViewById(R.id.tvAssetSummary);
        btnEditAsset = view.findViewById(R.id.btnEditAsset);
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
        tilStockSearch = view.findViewById(R.id.tilStockSearch);
        tilStockPrice = view.findViewById(R.id.tilStockPrice);
        tilStockShares = view.findViewById(R.id.tilStockShares);
        tilStockFee = view.findViewById(R.id.tilStockFee);
        etStockSearch = view.findViewById(R.id.etStockSearch);
        tvStockSelected = view.findViewById(R.id.tvStockSelected);
        llStockSuggestions = view.findViewById(R.id.llStockSuggestions);
        btnStockFeeSettings = view.findViewById(R.id.btnStockFeeSettings);
        etStockDate = view.findViewById(R.id.etStockDate);
        etStockPrice = view.findViewById(R.id.etStockPrice);
        etStockShares = view.findViewById(R.id.etStockShares);
        etStockFee = view.findViewById(R.id.etStockFee);
        etStockNotes = view.findViewById(R.id.etStockNotes);
        rgStockTradeType = view.findViewById(R.id.rgStockTradeType);
        btnSaveTransfer = view.findViewById(R.id.btnSaveTransfer);
        btnSaveStock = view.findViewById(R.id.btnSaveStock);
        btnTransferAll = view.findViewById(R.id.btnTransferAll);
        progressBar = view.findViewById(R.id.progressBar);
        tvAmountHint = view.findViewById(R.id.tvAmountHint);
        
        rgTransferType.clearCheck();
        selectedTransferType = "";
    }
    
    private void setupListeners(View view) {
        etTransferDate.setOnClickListener(v -> showDatePicker(etTransferDate));
        etFriend.setOnClickListener(v -> showFriendPicker());
        btnEditAsset.setOnClickListener(v -> openEditAssetDialog());
        btnSaveTransfer.setOnClickListener(v -> saveTransfer());
        btnSaveStock.setOnClickListener(v -> saveStockTrade());
        btnStockFeeSettings.setOnClickListener(v -> showFeeSettingsDialog());
        etStockDate.setOnClickListener(v -> showStockDatePicker());
        setupTradeSteppers(view);
        setupStockSearch();
        rgStockTradeType.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbStockSell) {
                stockTradeType = "sell";
            } else if (checkedId == R.id.rbStockDividend) {
                stockTradeType = "dividend";
            } else {
                stockTradeType = "buy";
            }
            btnSaveStock.setText(stockTradeType.equals("sell") ? "提交卖出"
                    : stockTradeType.equals("dividend") ? "提交股息" : "提交买入");
            updateStockTradeMode();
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

    private void setupTradeSteppers(View view) {
        View priceMinus = view.findViewById(R.id.tvStockPriceMinus);
        View pricePlus = view.findViewById(R.id.tvStockPricePlus);
        View sharesMinus = view.findViewById(R.id.tvStockSharesMinus);
        View sharesPlus = view.findViewById(R.id.tvStockSharesPlus);
        if (priceMinus != null) {
            priceMinus.setOnClickListener(v -> adjustTradePrice(-0.01));
        }
        if (pricePlus != null) {
            pricePlus.setOnClickListener(v -> adjustTradePrice(0.01));
        }
        if (sharesMinus != null) {
            sharesMinus.setOnClickListener(v -> adjustTradeShares(-100));
        }
        if (sharesPlus != null) {
            sharesPlus.setOnClickListener(v -> adjustTradeShares(100));
        }
        LinearLayout quick = view.findViewById(R.id.llStockQtyQuick);
        if (quick != null) {
            int[] presets = {500, 1000, 1500, 2000, 3000, 5000};
            for (int preset : presets) {
                TextView chip = new TextView(requireContext());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMarginEnd(dp(4));
                chip.setLayoutParams(lp);
                chip.setText(String.valueOf(preset));
                chip.setTextSize(12f);
                chip.setGravity(android.view.Gravity.CENTER);
                chip.setPadding(0, dp(6), 0, dp(6));
                chip.setTextColor(0xFF3B6FE0);
                chip.setBackgroundResource(R.drawable.bg_qty_chip);
                chip.setOnClickListener(v -> etStockShares.setText(String.valueOf(preset)));
                quick.addView(chip);
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void adjustTradePrice(double delta) {
        double current = 0;
        String text = etStockPrice.getText() != null ? etStockPrice.getText().toString().trim() : "";
        try {
            if (!text.isEmpty()) {
                current = Double.parseDouble(text);
            }
        } catch (NumberFormatException ignored) {
        }
        double next = Math.max(0, current + delta);
        etStockPrice.setText(String.format(Locale.getDefault(), "%.2f", next));
        etStockPrice.setSelection(etStockPrice.getText() != null ? etStockPrice.getText().length() : 0);
    }

    private void adjustTradeShares(int delta) {
        int current = 0;
        String text = etStockShares.getText() != null ? etStockShares.getText().toString().trim() : "";
        try {
            if (!text.isEmpty()) {
                current = Integer.parseInt(text);
            }
        } catch (NumberFormatException ignored) {
        }
        int next = Math.max(0, current + delta);
        etStockShares.setText(String.valueOf(next));
        etStockShares.setSelection(etStockShares.getText() != null ? etStockShares.getText().length() : 0);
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

    private void setupStockSearch() {
        etStockSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!stockTradeType.equals("buy")) {
                    return;
                }
                String keyword = s.toString().trim();
                if (selectedStock != null && keyword.equals(selectedStock.toString())) {
                    return;
                }
                if (selectedStock != null) {
                    selectedStock = null;
                    tvStockSelected.setText("请从搜索结果中选择股票");
                }
                if (pendingStockSearch != null) {
                    handler.removeCallbacks(pendingStockSearch);
                }
                clearStockSuggestions();
                if (keyword.isEmpty()) {
                    return;
                }
                pendingStockSearch = () -> executor.execute(() -> {
                    try {
                        ApiResponse<List<StockSuggestion>> result = ApiService.searchStocks(keyword);
                        handler.post(() -> {
                            if (!isAdded() || !etStockSearch.getText().toString().trim().equals(keyword)) {
                                return;
                            }
                            clearStockSuggestions();
                            if (result == null || !result.isSuccess() || result.getData() == null) {
                                return;
                            }
                            int pad = (int) (requireContext().getResources().getDisplayMetrics().density * 10);
                            int count = 0;
                            for (StockSuggestion item : result.getData()) {
                                if (count++ >= 8) {
                                    break;
                                }
                                TextView row = new TextView(requireContext());
                                row.setText(item.toString());
                                row.setTextSize(14);
                                row.setTextColor(requireContext().getResources().getColor(R.color.text_primary));
                                row.setPadding(pad, pad, pad, pad);
                                row.setBackgroundResource(android.R.drawable.list_selector_background);
                                row.setOnClickListener(v -> selectBuyStock(item));
                                llStockSuggestions.addView(row);
                            }
                            if (llStockSuggestions.getChildCount() > 0) {
                                llStockSuggestions.setVisibility(View.VISIBLE);
                            }
                        });
                    } catch (Exception ignored) {
                    }
                });
                handler.postDelayed(pendingStockSearch, 300);
            }
        });
        etStockSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (llStockSuggestions.getChildCount() > 0) {
                llStockSuggestions.getChildAt(0).performClick();
            }
            return true;
        });
        updateStockTradeMode();
    }

    private void selectBuyStock(StockSuggestion item) {
        selectedStock = item;
        etStockSearch.setText(item.toString());
        etStockSearch.setSelection(etStockSearch.getText().length());
        clearStockSuggestions();
        tvStockSelected.setText("已选择：" + item.name + "（" + item.code + "）");
        if (stockTradeType.equals("buy")) {
            loadStockPrice(item.code);
        }
    }

    private void updateStockTradeMode() {
        selectedStock = null;
        clearStockSuggestions();
        boolean pickFromHoldings = !stockTradeType.equals("buy");
        if (pickFromHoldings) {
            etStockSearch.setText("");
            etStockSearch.setFocusable(false);
            etStockSearch.setFocusableInTouchMode(false);
            etStockSearch.setClickable(true);
            etStockSearch.setOnClickListener(v -> showHoldingPicker());
            tilStockSearch.setHint("点击选择持仓股票");
            tvStockSelected.setText("仅可选择当前持仓股票");
        } else {
            etStockSearch.setText("");
            etStockSearch.setFocusableInTouchMode(true);
            etStockSearch.setFocusable(true);
            etStockSearch.setClickable(true);
            etStockSearch.setOnClickListener(null);
            tilStockSearch.setHint("搜索股票代码/名称");
            tvStockSelected.setText("请输入股票代码或名称搜索");
        }
        if (stockTradeType.equals("dividend")) {
            tilStockPrice.setHint("每股股息（元）");
            tilStockShares.setHint("持股数量（股）");
            tilStockFee.setHint("手续费（合计，默认0）");
            etStockPrice.setText("");
        } else {
            tilStockPrice.setHint("成交价");
            tilStockShares.setHint("数量（股）");
            tilStockFee.setHint("手续费（合计，留空自动计算，含过户/印花）");
        }
        etStockFee.setText("");
    }

    private void clearStockSuggestions() {
        if (llStockSuggestions != null) {
            llStockSuggestions.removeAllViews();
            llStockSuggestions.setVisibility(View.GONE);
        }
    }

    private void loadStockPrice(String code) {
        executor.execute(() -> {
            try {
                ApiResponse<cn.zmvip.z888.model.StockQuote> response = ApiService.getStockQuote(code);
                handler.post(() -> {
                    if (!isAdded() || !stockTradeType.equals("buy") || selectedStock == null) {
                        return;
                    }
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        cn.zmvip.z888.model.StockQuote quote = response.getData();
                        if (quote.currentPrice > 0) {
                            etStockPrice.setText(String.format(Locale.getDefault(), "%.2f", quote.currentPrice));
                        }
                    }
                });
            } catch (Exception ignored) {
            }
        });
    }

    private void showHoldingPicker() {
        executor.execute(() -> {
            try {
                ApiResponse<List<Map<String, Object>>> holdingsResponse = ApiService.getHoldings();
                ApiResponse<TTradingPlansResult> plansResponse = null;
                try {
                    plansResponse = ApiService.getTTradingPlans(null, "1");
                } catch (Exception ignored) {
                }

                List<StockSuggestion> options = new java.util.ArrayList<>();
                List<Double> prices = new java.util.ArrayList<>();
                List<Double> shares = new java.util.ArrayList<>();
                List<Boolean> tFlags = new java.util.ArrayList<>();
                Map<String, Integer> indexByCode = new java.util.HashMap<>();

                if (holdingsResponse != null && holdingsResponse.isSuccess() && holdingsResponse.getData() != null) {
                    for (Map<String, Object> row : holdingsResponse.getData()) {
                        String code = row.get("stock_code") instanceof String ? (String) row.get("stock_code") : "";
                        if (TextUtils.isEmpty(code)) {
                            continue;
                        }
                        double qty = row.get("quantity") instanceof Number
                                ? ((Number) row.get("quantity")).doubleValue() : 0;
                        if (qty <= 0) {
                            continue;
                        }
                        StockSuggestion option = new StockSuggestion();
                        option.code = code;
                        option.name = row.get("stock_name") instanceof String
                                ? (String) row.get("stock_name") : code;
                        indexByCode.put(code.toUpperCase(Locale.ROOT), options.size());
                        options.add(option);
                        prices.add(row.get("current_price") instanceof Number
                                ? ((Number) row.get("current_price")).doubleValue() : 0);
                        shares.add(qty);
                        tFlags.add(false);
                    }
                }

                if (plansResponse != null && plansResponse.isSuccess() && plansResponse.getData() != null
                        && plansResponse.getData().plans != null) {
                    for (TTradingPlan plan : plansResponse.getData().plans) {
                        if (plan == null || TextUtils.isEmpty(plan.stockCode)) {
                            continue;
                        }
                        String code = plan.stockCode.toUpperCase(Locale.ROOT);
                        Integer existing = indexByCode.get(code);
                        if (existing != null) {
                            tFlags.set(existing, true);
                            if (prices.get(existing) <= 0 && plan.currentPrice > 0) {
                                prices.set(existing, plan.currentPrice);
                            }
                            if (shares.get(existing) <= 0 && plan.positionQty > 0) {
                                shares.set(existing, (double) plan.positionQty);
                            }
                            continue;
                        }
                        StockSuggestion option = new StockSuggestion();
                        option.code = plan.stockCode;
                        option.name = TextUtils.isEmpty(plan.stockName) ? plan.stockCode : plan.stockName;
                        indexByCode.put(code, options.size());
                        options.add(option);
                        prices.add(plan.currentPrice);
                        shares.add((double) Math.max(plan.positionQty, 0));
                        tFlags.add(true);
                    }
                }

                requireActivity().runOnUiThread(() -> {
                    if (options.isEmpty()) {
                        Toast.makeText(requireContext(), "暂无持仓或做T股票", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String[] labels = new String[options.size()];
                    for (int i = 0; i < options.size(); i++) {
                        String qtyText = shares.get(i) > 0
                                ? " 持仓" + String.format(Locale.getDefault(), "%.0f", shares.get(i)) + "股"
                                : " 做T计划";
                        labels[i] = options.get(i).name + "（" + options.get(i).code + "）"
                                + qtyText + (tFlags.get(i) ? " · 做T" : "");
                    }
                    new AlertDialog.Builder(requireContext())
                            .setTitle("选择持仓/做T股票")
                            .setItems(labels, (dialog, which) -> {
                                selectedStock = options.get(which);
                                etStockSearch.setText(selectedStock.toString());
                                etStockSearch.setSelection(etStockSearch.getText().length());
                                tvStockSelected.setText("已选择：" + selectedStock.name + "（" + selectedStock.code + "）"
                                        + (tFlags.get(which) ? " · 已关联做T" : ""));
                                if (!stockTradeType.equals("dividend") && prices.get(which) > 0) {
                                    etStockPrice.setText(String.format(Locale.getDefault(), "%.2f", prices.get(which)));
                                }
                                if (stockTradeType.equals("dividend") && shares.get(which) > 0) {
                                    etStockShares.setText(String.format(Locale.getDefault(), "%.0f", shares.get(which)));
                                }
                            })
                            .show();
                });
            } catch (Exception e) {
                try {
                    requireActivity().runOnUiThread(() ->
                            Toast.makeText(requireContext(), "读取持仓/做T失败: " + e.getMessage(),
                                    Toast.LENGTH_SHORT).show());
                } catch (Exception ignored) {
                }
            }
        });
    }

    private void showFeeSettingsDialog() {
        if (cachedStockSettings != null) {
            displayFeeSettingsDialog(cachedStockSettings);
            return;
        }
        if (feeDialogLoading) {
            return;
        }
        feeDialogLoading = true;
        executor.execute(() -> {
            Map<String, Object> data = null;
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getStockSettings();
                if (response != null && response.isSuccess()) {
                    data = response.getData();
                }
            } catch (Exception ignored) {
            }
            Map<String, Object> finalData = data;
            handler.post(() -> {
                feeDialogLoading = false;
                if (!isAdded()) {
                    return;
                }
                cachedStockSettings = finalData;
                displayFeeSettingsDialog(finalData);
            });
        });
    }

    private void displayFeeSettingsDialog(Map<String, Object> data) {
        View content = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_stock_fee_settings, null);
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        EditText etCommission = content.findViewById(R.id.etFeeCommissionRate);
        EditText etMin = content.findViewById(R.id.etFeeMinCommission);
        EditText etStamp = content.findViewById(R.id.etFeeStampDuty);
        EditText etTransfer = content.findViewById(R.id.etFeeTransfer);
        Button btnCancel = content.findViewById(R.id.btnCancelFeeSettings);
        Button btnSave = content.findViewById(R.id.btnSaveFeeSettings);

        double commissionPerMyriad = data == null ? 2.5 : doubleValue(data.get("commission_rate")) * 10000;
        double minCommission = data == null ? 5 : doubleValue(data.get("min_commission"));
        double stampPercent = data == null ? 0.05 : doubleValue(data.get("stamp_duty_rate")) * 100;
        double transferPercent = data == null ? 0.001 : doubleValue(data.get("transfer_fee_rate")) * 100;
        etCommission.setText(trimRate(commissionPerMyriad));
        etMin.setText(trimRate(minCommission));
        etStamp.setText(trimRate(stampPercent));
        etTransfer.setText(trimRate(transferPercent));

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            double commissionValue = parseDouble(etCommission.getText().toString());
            double minValue = parseDouble(etMin.getText().toString());
            double stampValue = parseDouble(etStamp.getText().toString());
            double transferValue = parseDouble(etTransfer.getText().toString());
            if (commissionValue < 0 || minValue < 0 || stampValue < 0 || transferValue < 0) {
                Toast.makeText(requireContext(), "费用参数不能为负数", Toast.LENGTH_SHORT).show();
                return;
            }
            btnSave.setEnabled(false);
            executor.execute(() -> {
                try {
                    ApiResponse<Object> result = ApiService.saveStockSettings(
                            commissionValue, minValue, stampValue * 10, transferValue * 100);
                    handler.post(() -> {
                        if (!isAdded()) {
                            return;
                        }
                        btnSave.setEnabled(true);
                        if (result != null && result.isSuccess()) {
                            cachedStockSettings = null;
                            Toast.makeText(requireContext(), "交易设置已保存", Toast.LENGTH_SHORT).show();
                            dialog.dismiss();
                        } else {
                            Toast.makeText(requireContext(), result != null ? result.getMessage() : "保存失败",
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (Exception e) {
                    handler.post(() -> {
                        if (!isAdded()) {
                            return;
                        }
                        btnSave.setEnabled(true);
                        Toast.makeText(requireContext(), "保存失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                }
            });
        });
        dialog.show();
        Window shown = dialog.getWindow();
        if (shown != null) {
            shown.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private double parseDouble(String raw) {
        try {
            return Double.parseDouble(raw == null ? "" : raw.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private double doubleValue(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : 0;
    }

    private String trimRate(double value) {
        String text = String.format(Locale.CHINA, "%.6f", value);
        text = text.replaceAll("0+$", "");
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }

    private void saveStockTrade() {
        if (selectedStock == null || TextUtils.isEmpty(selectedStock.code)) {
            String hint = stockTradeType.equals("buy") ? "请搜索并选择股票" : "请选择持仓股票";
            Toast.makeText(requireContext(), hint, Toast.LENGTH_SHORT).show();
            return;
        }
        String code = selectedStock.code;
        String date = etStockDate.getText() != null ? etStockDate.getText().toString().trim() : "";
        String priceStr = etStockPrice.getText() != null ? etStockPrice.getText().toString().trim() : "";
        String sharesStr = etStockShares.getText() != null ? etStockShares.getText().toString().trim() : "";
        String feeStr = etStockFee.getText() != null ? etStockFee.getText().toString().trim() : "";
        String notes = etStockNotes.getText() != null ? etStockNotes.getText().toString().trim() : "";

        boolean dividend = stockTradeType.equals("dividend");
        if (TextUtils.isEmpty(priceStr)) {
            Toast.makeText(requireContext(), dividend ? "请输入每股股息" : "请输入成交价", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(sharesStr)) {
            Toast.makeText(requireContext(), dividend ? "请输入持股数量" : "请输入数量", Toast.LENGTH_SHORT).show();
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
        Double fee = null;
        if (!TextUtils.isEmpty(feeStr)) {
            try {
                fee = Double.parseDouble(feeStr);
            } catch (NumberFormatException e) {
                Toast.makeText(requireContext(), "手续费格式不正确", Toast.LENGTH_SHORT).show();
                return;
            }
            if (fee < 0) {
                Toast.makeText(requireContext(), "手续费不能为负数", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        final Double finalFee = fee;

        progressBar.setVisibility(View.VISIBLE);
        btnSaveStock.setEnabled(false);
        executor.execute(() -> {
            try {
                String stockName = selectedStock != null && !TextUtils.isEmpty(selectedStock.name)
                        ? selectedStock.name : "";
                ApiResponse<Object> response = ApiService.addStockTransaction(
                        stockTradeType, code.toUpperCase(Locale.ROOT), stockName, date, price, shares, notes, finalFee);
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSaveStock.setEnabled(true);
                    if (response != null && response.isSuccess()) {
                        if (!dividend) {
                            HomeHoldingsFragment.notifyHoldingsChanged();
                        }
                        MoreFragment.notifyTTradingChanged();
                        HomeTradingFragment.notifyChanged();
                        Toast.makeText(requireContext(), stockTradeType.equals("sell")
                                ? "卖出成功，持仓已更新"
                                : stockTradeType.equals("dividend") ? "股息红利已记录" : "买入成功，持仓已更新",
                                Toast.LENGTH_SHORT).show();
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
        selectedStock = null;
        etStockSearch.setText("");
        clearStockSuggestions();
        tvStockSelected.setText("请输入股票代码或名称搜索");
        etStockPrice.setText("");
        etStockShares.setText("");
        etStockFee.setText("");
        etStockNotes.setText("");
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
    
    private void saveAsset(String assetDate, double totalAsset) {
        if (TextUtils.isEmpty(assetDate)) {
            Toast.makeText(requireContext(), "请选择日期", Toast.LENGTH_SHORT).show();
            return;
        }

        double cash = 0;
        double stockValue = 0;

        progressBar.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.addAsset(assetDate, totalAsset, cash, stockValue, false);
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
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
                    Toast.makeText(requireContext(), "添加失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void saveAssetWithForce(String assetDate, double totalAsset) {
        double cash = 0;
        double stockValue = 0;

        progressBar.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.addAsset(assetDate, totalAsset, cash, stockValue, true);
                requireActivity().runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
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
    
    private interface AssetTotalCallback {
        void onReady(double total);
    }

    private void loadTradingDates() {
        executor.execute(() -> {
            try {
                TradingDayUtils.setDates(ApiService.getTradingDates());
            } catch (Exception ignored) {
            }
        });
    }

    private void openEditAssetDialog() {
        String defaultDate = TradingDayUtils.snap(dateFormat.format(Calendar.getInstance().getTime()));
        progressBar.setVisibility(View.VISIBLE);
        loadDefaultTotalAsset(defaultDate, total -> {
            progressBar.setVisibility(View.GONE);
            showEditAssetDialog(defaultDate, total);
        });
    }

    private void loadDefaultTotalAsset(String date, AssetTotalCallback callback) {
        executor.execute(() -> {
            double total = -1;
            try {
                List<DailyAsset> records = ApiService.getAssetRecords(date, date);
                if (records != null) {
                    for (DailyAsset asset : records) {
                        if (date.equals(asset.getAssetDate()) && asset.getTotalAsset() > 0) {
                            total = asset.getTotalAsset();
                            break;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
            if (total < 0) {
                total = computeHoldingsTotalAsset();
            }
            final double result = total < 0 ? 0 : total;
            if (!isAdded()) {
                return;
            }
            requireActivity().runOnUiThread(() -> callback.onReady(result));
        });
    }

    private double computeHoldingsTotalAsset() {
        try {
            double marketValue = 0;
            java.util.Set<String> codes = new java.util.HashSet<>();
            ApiResponse<List<Map<String, Object>>> holdingsResp = ApiService.getHoldings();
            if (holdingsResp != null && holdingsResp.isSuccess() && holdingsResp.getData() != null) {
                for (Map<String, Object> row : holdingsResp.getData()) {
                    Object codeObj = row.get("stock_code");
                    String code = codeObj instanceof String ? ((String) codeObj).trim().toUpperCase(Locale.ROOT) : "";
                    marketValue += doubleValue(row.get("market_value"));
                    codes.add(code);
                }
            }
            ApiResponse<TTradingPlansResult> planResp = ApiService.getTTradingPlans(null, "1");
            if (planResp != null && planResp.isSuccess() && planResp.getData() != null
                    && planResp.getData().plans != null) {
                for (TTradingPlan plan : planResp.getData().plans) {
                    String code = plan.stockCode == null ? "" : plan.stockCode.trim().toUpperCase(Locale.ROOT);
                    if (codes.contains(code)) {
                        continue;
                    }
                    marketValue += plan.positionQty * plan.currentPrice;
                }
            }
            double cash = 0;
            ApiResponse<Map<String, Object>> assetResp = ApiService.getAssets(1);
            if (assetResp != null && assetResp.isSuccess() && assetResp.getData() != null) {
                Object listRaw = assetResp.getData().get("list");
                if (listRaw instanceof List && !((List<?>) listRaw).isEmpty()) {
                    Object first = ((List<?>) listRaw).get(0);
                    if (first instanceof Map) {
                        cash = doubleValue(((Map<?, ?>) first).get("cash"));
                    }
                }
            }
            return marketValue + cash;
        } catch (Exception e) {
            return -1;
        }
    }

    private void showEditAssetDialog(String initialDate, double initialTotal) {
        final String[] selectedDate = {TradingDayUtils.snap(initialDate)};

        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (getResources().getDisplayMetrics().density * 16);
        container.setPadding(pad, pad, pad, 0);

        TextView tvDate = new TextView(requireContext());
        tvDate.setTextSize(15);
        tvDate.setPadding(0, 0, 0, pad / 2);
        tvDate.setText("日期：" + selectedDate[0] + "（点击选择，仅交易日）");

        EditText etTotal = new EditText(requireContext());
        etTotal.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etTotal.setHint("请输入总资产");
        etTotal.setText(initialTotal > 0 ? String.format(Locale.getDefault(), "%.2f", initialTotal) : "");

        container.addView(tvDate);
        container.addView(etTotal);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("编辑资产")
                .setView(container)
                .setPositiveButton("确认", null)
                .setNegativeButton("取消", null)
                .create();

        tvDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            try {
                cal.setTime(dateFormat.parse(selectedDate[0]));
            } catch (Exception ignored) {
            }
            new DatePickerDialog(requireContext(), (view, year, month, day) -> {
                Calendar c = Calendar.getInstance();
                c.set(year, month, day);
                String raw = dateFormat.format(c.getTime());
                String snapped = TradingDayUtils.snap(raw);
                if (!snapped.equals(raw)) {
                    Toast.makeText(requireContext(), "非交易日，已选择最近交易日 " + snapped, Toast.LENGTH_SHORT).show();
                }
                selectedDate[0] = snapped;
                tvDate.setText("日期：" + snapped + "（点击选择，仅交易日）");
                loadDefaultTotalAsset(snapped, total -> etTotal.setText(
                        total > 0 ? String.format(Locale.getDefault(), "%.2f", total) : ""));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = etTotal.getText().toString().trim();
            if (TextUtils.isEmpty(text)) {
                Toast.makeText(requireContext(), "请输入总资产", Toast.LENGTH_SHORT).show();
                return;
            }
            double total;
            try {
                total = Double.parseDouble(text);
            } catch (Exception e) {
                Toast.makeText(requireContext(), "请输入有效的总资产", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            if (tvAssetSummary != null) {
                tvAssetSummary.setText("最近编辑：" + selectedDate[0] + "  ¥"
                        + String.format(Locale.getDefault(), "%.2f", total));
            }
            saveAsset(selectedDate[0], total);
        }));

        dialog.show();
    }

    private void clearAssetForm() {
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
        if (pendingStockSearch != null) {
            handler.removeCallbacks(pendingStockSearch);
        }
        if (executor != null) {
            executor.shutdown();
        }
    }
}
