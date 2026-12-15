package cn.zmvip.z888.ui.add;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;


import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;

public class AddAssetActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextInputEditText etAssetDate;
    private TextInputEditText etTotalAsset;
    private MaterialButton btnSave;
    private View progressBar;
    
    private ExecutorService executor;
    private Calendar calendar = Calendar.getInstance();
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_asset);
        
        executor = Executors.newSingleThreadExecutor();
        
        initViews();
        setupListeners();
        
        etAssetDate.setText(dateFormat.format(calendar.getTime()));
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        etAssetDate = findViewById(R.id.etAssetDate);
        etTotalAsset = findViewById(R.id.etTotalAsset);
        btnSave = findViewById(R.id.btnSave);
        progressBar = findViewById(R.id.progressBar);
    }
    
    private void setupListeners() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
        
        etAssetDate.setOnClickListener(v -> showDatePicker());
        
        btnSave.setOnClickListener(v -> saveAsset());
    }
    
    private void showDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth);
                    etAssetDate.setText(dateFormat.format(calendar.getTime()));
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }
    
    private void saveAsset() {
        saveAsset(false);
    }
    
    private void saveAsset(boolean forceAdd) {
        String assetDate = etAssetDate.getText() != null ? etAssetDate.getText().toString().trim() : "";
        String totalAssetStr = etTotalAsset.getText() != null ? etTotalAsset.getText().toString().trim() : "";
        
        if (TextUtils.isEmpty(assetDate)) {
            Toast.makeText(this, "请选择日期", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(totalAssetStr)) {
            Toast.makeText(this, "请输入总资产", Toast.LENGTH_SHORT).show();
            return;
        }
        
        double totalAsset = Double.parseDouble(totalAssetStr);
        double cash = 0;
        double stockValue = 0;
        
        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.addAsset(assetDate, totalAsset, cash, stockValue, forceAdd);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    
                    if (response != null && response.isSuccess()) {
                        Map<String, Object> data = response.getData();
                        if (data != null && data.containsKey("exists") && (Boolean) data.get("exists")) {
                            double existingAsset = ((Number) data.get("existing_asset")).doubleValue();
                            double newAsset = ((Number) data.get("new_asset")).doubleValue();
                            
                            new android.app.AlertDialog.Builder(this)
                                .setTitle("日期已存在")
                                .setMessage("该日期已有记录：¥" + String.format("%.2f", existingAsset) + 
                                            "\n是否要累加：¥" + String.format("%.2f", newAsset))
                                .setPositiveButton("确认累加", (dialog, which) -> saveAsset(true))
                                .setNegativeButton("取消", null)
                                .show();
                        } else {
                            Toast.makeText(this, response.getMessage() != null ? response.getMessage() : "添加成功", Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    } else {
                        Toast.makeText(this, response != null ? response.getMessage() : "添加失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Toast.makeText(this, "添加失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
