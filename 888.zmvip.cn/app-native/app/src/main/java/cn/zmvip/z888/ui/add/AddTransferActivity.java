package cn.zmvip.z888.ui.add;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiConfig;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Friend;
import cn.zmvip.z888.model.FundRecord;
import cn.zmvip.z888.utils.PreferenceManager;

public class AddTransferActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextInputEditText etTransferType;
    private TextInputLayout tilFriend;
    private TextInputEditText etFriend;
    private TextInputEditText etAmount;
    private TextInputEditText etTransferDate;
    private TextInputEditText etNotes;
    private TextInputEditText etProduct;
    private TextInputEditText etSecondPassword;
    private MaterialButton btnSave;
    private MaterialButton btnTransferAll;
    private View progressBar;
    private TextView tvAmountHint;
    
    private ExecutorService executor;
    private Gson gson;
    private Calendar calendar = Calendar.getInstance();
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private int selectedFriendId = 0;
    private String selectedTransferType = "";
    private String selectedProductId = "";
    private String selectedProductName = "";
    private double investorTotalAsset = 0;
    private double maxAmount = 0;
    private static final String[] TRANSFER_TYPE_OPTIONS = {"-- 请选择 --", "买入", "赎回"};
    private static final String[] TRANSFER_TYPE_VALUES = {"", "in", "out"};
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_transfer);
        
        executor = Executors.newSingleThreadExecutor();
        gson = new Gson();
        
        initViews();
        setupListeners();
        
        etTransferDate.setText(dateFormat.format(calendar.getTime()));
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        etTransferType = findViewById(R.id.etTransferType);
        tilFriend = findViewById(R.id.tilFriend);
        etFriend = findViewById(R.id.etFriend);
        etAmount = findViewById(R.id.etAmount);
        etTransferDate = findViewById(R.id.etTransferDate);
        etNotes = findViewById(R.id.etNotes);
        etProduct = findViewById(R.id.etProduct);
        etSecondPassword = findViewById(R.id.etSecondPassword);
        btnSave = findViewById(R.id.btnSave);
        btnTransferAll = findViewById(R.id.btnTransferAll);
        progressBar = findViewById(R.id.progressBar);
        tvAmountHint = findViewById(R.id.tvAmountHint);
        
        etTransferType.setText(TRANSFER_TYPE_OPTIONS[0]);
        
        if (tvAmountHint != null) {
            tvAmountHint.setText("请先选择类型");
        }
    }
    
    private void setupListeners() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
        
        etTransferDate.setOnClickListener(v -> showDatePicker());
        
        etFriend.setOnClickListener(v -> showFriendPicker());
        
        etTransferType.setOnClickListener(v -> showTransferTypeDialog());
        
        etProduct.setOnClickListener(v -> showProductPicker());
        
        if (btnTransferAll != null) {
            btnTransferAll.setOnClickListener(v -> transferAll());
        }
        
        btnSave.setOnClickListener(v -> saveTransfer());
    }
    
    private void showTransferTypeDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("选择类型");
        builder.setItems(TRANSFER_TYPE_OPTIONS, (dialog, which) -> {
            etTransferType.setText(TRANSFER_TYPE_OPTIONS[which]);
            selectedTransferType = TRANSFER_TYPE_VALUES[which];
            onTransferTypeChange();
        });
        builder.show();
    }
    
    private void onTransferTypeChange() {
        investorTotalAsset = 0;
        maxAmount = 0;
        if (etAmount != null) {
            etAmount.setText("");
        }
        if (btnTransferAll != null) {
            btnTransferAll.setVisibility(View.GONE);
        }
        if (tilFriend != null) {
            tilFriend.setHint("in".equals(selectedTransferType) ? "点击选择好友" : "点击选择基金经理");
        }
        
        if ("in".equals(selectedTransferType)) {
            maxAmount = 100000;
            if (tvAmountHint != null) {
                tvAmountHint.setText("单笔买入最高 10万元");
            }
        } else if ("out".equals(selectedTransferType)) {
            if (selectedFriendId > 0) {
                if (tvAmountHint != null) {
                    tvAmountHint.setText("正在获取用户资产...");
                }
                loadInvestorAsset(selectedFriendId);
            } else {
                if (tvAmountHint != null) {
                        tvAmountHint.setText("out".equals(selectedTransferType) ? "请先选择基金经理" : "请先选择好友");
                    }
            }
        } else {
            if (tvAmountHint != null) {
                tvAmountHint.setText("请先选择类型");
            }
        }
    }
    
    private void loadInvestorAsset(int investorId) {
        executor.execute(() -> {
            try {
                String transferDate = etTransferDate != null && etTransferDate.getText() != null ?
                    etTransferDate.getText().toString().trim() : "";

                ApiResponse<Map<String, Object>> response = ApiService.getMyFundAsset(investorId, transferDate, selectedProductId);
                
                runOnUiThread(() -> {
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        Map<String, Object> data = response.getData();
                        Object totalAssetObj = data.get("total_asset");
                        if (totalAssetObj instanceof Number) {
                            investorTotalAsset = ((Number) totalAssetObj).doubleValue();
                            investorTotalAsset = Math.round(investorTotalAsset * 100.0) / 100.0;
                            maxAmount = investorTotalAsset;

                            Object previousDateObj = data.get("previous_date");
                            String previousDate = previousDateObj != null ? previousDateObj.toString() : "";
                            String dateInfo = !TextUtils.isEmpty(previousDate) ? " (上一交易日 " + previousDate + ")" : "";

                            if (investorTotalAsset > 0) {
                                if (tvAmountHint != null) {
                                    tvAmountHint.setText("该产品上一交易日总资产: ¥" + String.format(Locale.getDefault(), "%.2f", investorTotalAsset) +
                                        dateInfo + "，赎回不能超过此金额");
                                }
                                if (btnTransferAll != null) {
                                    btnTransferAll.setVisibility(View.VISIBLE);
                                }
                            } else {
                                if (tvAmountHint != null) {
                                    tvAmountHint.setText("该产品上一交易日总资产为 0，无法赎回");
                                }
                                if (btnTransferAll != null) {
                                    btnTransferAll.setVisibility(View.GONE);
                                }
                            }
                        } else {
                            if (tvAmountHint != null) {
                                tvAmountHint.setText("获取产品资产失败");
                            }
                            if (btnTransferAll != null) {
                                btnTransferAll.setVisibility(View.GONE);
                            }
                        }
                    } else {
                        if (tvAmountHint != null) {
                            tvAmountHint.setText(response != null && response.getMessage() != null ?
                                response.getMessage() : "获取产品资产失败");
                        }
                        if (btnTransferAll != null) {
                            btnTransferAll.setVisibility(View.GONE);
                        }
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (tvAmountHint != null) {
                        tvAmountHint.setText("获取产品资产失败");
                    }
                    if (btnTransferAll != null) {
                        btnTransferAll.setVisibility(View.GONE);
                    }
                });
                e.printStackTrace();
            }
        });
    }
    
    private void transferAll() {
        if (investorTotalAsset > 0 && etAmount != null) {
            etAmount.setText(String.format(Locale.getDefault(), "%.2f", investorTotalAsset));
        }
    }
    
    private void showDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth);
                    
                    int dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK);
                    if (dayOfWeek == Calendar.SUNDAY || dayOfWeek == Calendar.SATURDAY) {
                        Toast.makeText(this, "请选择周一至周五的日期！", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    
                    etTransferDate.setText(dateFormat.format(calendar.getTime()));
                    
                    if ("out".equals(selectedTransferType) && selectedFriendId > 0) {
                        if (tvAmountHint != null) {
                            tvAmountHint.setText("正在获取用户资产...");
                        }
                        loadInvestorAsset(selectedFriendId);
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
            Toast.makeText(this, "请先选择类型", Toast.LENGTH_SHORT).show();
            return;
        }
        
        executor.execute(() -> {
            try {
                if ("in".equals(selectedTransferType)) {
                    ApiResponse<java.util.List<Friend>> friendResponse = ApiService.getFriends();
                    if (friendResponse.isSuccess() && friendResponse.getData() != null && !friendResponse.getData().isEmpty()) {
                        runOnUiThread(() -> {
                            java.util.List<Friend> allFriends = new java.util.ArrayList<>(friendResponse.getData());
                            boolean hasSelf = false;
                            for (Friend f : allFriends) {
                                if (f.getId() == PreferenceManager.getUserId()) {
                                    hasSelf = true;
                                    break;
                                }
                            }
                            if (!hasSelf) {
                                Friend selfFriend = new Friend();
                                selfFriend.setId(PreferenceManager.getUserId());
                                selfFriend.setUsername(PreferenceManager.getUsername());
                                selfFriend.setRealName(PreferenceManager.getRealName());
                                allFriends.add(0, selfFriend);
                            }
                            String[] names = new String[allFriends.size()];
                            for (int i = 0; i < allFriends.size(); i++) {
                                Friend f = allFriends.get(i);
                                String name = f.getDisplayName();
                                if (f.getId() == PreferenceManager.getUserId()) {
                                    name += "（本人）";
                                }
                                names[i] = name;
                            }

                            new android.app.AlertDialog.Builder(this)
                                    .setTitle("选择好友（买入）")
                                    .setItems(names, (dialog, which) -> {
                                        Friend friend = allFriends.get(which);
                                        selectedFriendId = friend.getId();
                                        etFriend.setText(friend.getDisplayName());
                                        onTransferTypeChange();
                                        loadProducts(selectedFriendId, selectedTransferType);
                                    })
                                    .show();
                        });
                    } else {
                        runOnUiThread(() -> Toast.makeText(this, "暂无好友", Toast.LENGTH_SHORT).show());
                    }
                } else {
                    ApiResponse<java.util.List<FundRecord>> fundResponse = ApiService.getMyInvestFunds();
                    if (fundResponse.isSuccess() && fundResponse.getData() != null && !fundResponse.getData().isEmpty()) {
                        runOnUiThread(() -> {
                            String[] names = new String[fundResponse.getData().size()];
                            for (int i = 0; i < fundResponse.getData().size(); i++) {
                                FundRecord fund = fundResponse.getData().get(i);
                                names[i] = fund.getDisplayName() + " (ID:" + fund.getManagerId() + ")";
                            }

                            new android.app.AlertDialog.Builder(this)
                                    .setTitle("选择我的基金经理（赎回）")
                                    .setItems(names, (dialog, which) -> {
                                        FundRecord fund = fundResponse.getData().get(which);
                                        selectedFriendId = fund.getManagerId();
                                        etFriend.setText(fund.getDisplayName());
                                        loadInvestorAsset(selectedFriendId);
                                        loadProducts(selectedFriendId, selectedTransferType);
                                    })
                                    .show();
                        });
                    } else {
                        runOnUiThread(() -> Toast.makeText(this, "暂无对外投资基金", Toast.LENGTH_SHORT).show());
                    }
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, "获取列表失败", Toast.LENGTH_SHORT).show());
            }
        });
    }
    
    private List<Map<String, Object>> productList = new ArrayList<>();
    
    private void loadProducts(int managerId, String transferType) {
        selectedProductId = "";
        selectedProductName = "";
        if (etProduct != null) {
            etProduct.setText("");
        }
        
        executor.execute(() -> {
            try {
                ApiResponse<List<Map<String, Object>>> response = ApiService.getManagerProducts(managerId, transferType);
                runOnUiThread(() -> {
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        productList = response.getData();
                        
                        // 如果是自己，自动选择第一个产品
                        if (managerId == PreferenceManager.getUserId() && !productList.isEmpty()) {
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
                runOnUiThread(() -> {
                    productList.clear();
                });
            }
        });
    }
    
    private void showProductPicker() {
        if (selectedFriendId == 0) {
            Toast.makeText(this, "请先选择好友或基金经理", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (productList.isEmpty()) {
            Toast.makeText(this, "暂无可用产品", Toast.LENGTH_SHORT).show();
            return;
        }
        
        String[] productNames = new String[productList.size()];
        for (int i = 0; i < productList.size(); i++) {
            Map<String, Object> product = productList.get(i);
            productNames[i] = (String) product.get("product_name");
        }
        
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("选择产品");
        builder.setItems(productNames, (dialog, which) -> {
            Map<String, Object> product = productList.get(which);
            selectedProductId = (String) product.get("product_id");
            selectedProductName = (String) product.get("product_name");
            if (etProduct != null) {
                etProduct.setText(selectedProductName);
            }
            if ("out".equals(selectedTransferType)) {
                loadInvestorAsset(selectedFriendId);
            }
        });
        builder.show();
    }
    
    private void saveTransfer() {
        if (TextUtils.isEmpty(selectedTransferType)) {
            Toast.makeText(this, "请选择类型", Toast.LENGTH_SHORT).show();
            return;
        }
        String transferType = selectedTransferType;
        
        String amountStr = etAmount.getText() != null ? etAmount.getText().toString().trim() : "";
        String transferDate = etTransferDate.getText() != null ? etTransferDate.getText().toString().trim() : "";
        String notes = etNotes.getText() != null ? etNotes.getText().toString().trim() : "";
        String secondPassword = etSecondPassword.getText() != null ? etSecondPassword.getText().toString().trim() : "";
        
        if (selectedFriendId == 0) {
            Toast.makeText(this, "out".equals(transferType) ? "请选择基金经理" : "请选择好友", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(selectedProductId) || TextUtils.isEmpty(selectedProductName)) {
            Toast.makeText(this, "请选择产品", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(amountStr)) {
            Toast.makeText(this, "请输入金额", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(transferDate)) {
            Toast.makeText(this, "请选择日期", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(secondPassword)) {
            Toast.makeText(this, "请输入交易密码", Toast.LENGTH_SHORT).show();
            return;
        }
        
        double amount = Double.parseDouble(amountStr);
        
        if ("in".equals(transferType) && amount > 100000) {
            Toast.makeText(this, "买入金额不能超过10万元！", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if ("out".equals(transferType) && maxAmount > 0 && amount > maxAmount) {
            Toast.makeText(this, "赎回金额不能超过该用户的总资产！", Toast.LENGTH_SHORT).show();
            return;
        }
        
        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);
        
        final String finalTransferType = transferType;
        final int finalSelectedFriendId = selectedFriendId;
        final double finalAmount = amount;
        final String finalTransferDate = transferDate;
        final String finalNotes = notes;
        final String finalSecondPassword = secondPassword;
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.addTransferRequest(finalTransferType, finalSelectedFriendId, finalAmount, finalTransferDate, finalNotes, finalSecondPassword, selectedProductId, selectedProductName);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);

                    if (response.isSuccess()) {
                        Toast.makeText(this, "申请已提交，等待确认", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Toast.makeText(this, "申请失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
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
