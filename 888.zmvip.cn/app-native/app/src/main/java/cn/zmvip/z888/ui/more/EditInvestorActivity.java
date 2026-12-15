package cn.zmvip.z888.ui.more;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;


import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Investor;

public class EditInvestorActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextView tvInvestorName;
    private TextInputEditText etShareRatio;
    private TextInputEditText etStartDate;
    private TextInputEditText etNotes;
    private TextInputEditText etSecondPassword;
    private MaterialButton btnSave;
    private ProgressBar progressBar;
    
    private ExecutorService executor;
    private Calendar calendar = Calendar.getInstance();
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    
    private Investor investor;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_investor);
        
        executor = Executors.newSingleThreadExecutor();
        
        initViews();
        setupListeners();
        
        loadInvestorData();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        tvInvestorName = findViewById(R.id.tvInvestorName);
        etShareRatio = findViewById(R.id.etShareRatio);
        etStartDate = findViewById(R.id.etStartDate);
        etNotes = findViewById(R.id.etNotes);
        etSecondPassword = findViewById(R.id.etSecondPassword);
        btnSave = findViewById(R.id.btnSave);
        progressBar = findViewById(R.id.progressBar);
    }
    
    private void setupListeners() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
        
        etStartDate.setOnClickListener(v -> showDatePicker());
        
        btnSave.setOnClickListener(v -> saveInvestor());
    }
    
    private void loadInvestorData() {
        investor = (Investor) getIntent().getSerializableExtra("investor");
        if (investor != null) {
            tvInvestorName.setText("投资人：" + investor.getDisplayName());
            etShareRatio.setText(String.valueOf(investor.getShareRatio()));
            etStartDate.setText(investor.getStartDate());
            etNotes.setText(investor.getNotes());
        }
    }
    
    private void showDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    calendar.set(year, month, dayOfMonth);
                    etStartDate.setText(dateFormat.format(calendar.getTime()));
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }
    
    private void saveInvestor() {
        if (investor == null) {
            Toast.makeText(this, "投资人信息不存在", Toast.LENGTH_SHORT).show();
            return;
        }
        
        String shareRatioStr = etShareRatio.getText() != null ? etShareRatio.getText().toString().trim() : "";
        String startDate = etStartDate.getText() != null ? etStartDate.getText().toString().trim() : "";
        String notes = etNotes.getText() != null ? etNotes.getText().toString().trim() : "";
        String secondPassword = etSecondPassword.getText() != null ? etSecondPassword.getText().toString().trim() : "";
        
        if (TextUtils.isEmpty(shareRatioStr)) {
            Toast.makeText(this, "请输入分成比例", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(startDate)) {
            Toast.makeText(this, "请选择开始日期", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(secondPassword)) {
            Toast.makeText(this, "请输入交易密码", Toast.LENGTH_SHORT).show();
            return;
        }
        
        double shareRatio;
        try {
            shareRatio = Double.parseDouble(shareRatioStr);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "分成比例格式不正确", Toast.LENGTH_SHORT).show();
            return;
        }
        
        progressBar.setVisibility(View.VISIBLE);
        btnSave.setEnabled(false);
        
        final int investorRelId = investor.getId();
        final double finalShareRatio = shareRatio;
        final String finalStartDate = startDate;
        final String finalNotes = notes;
        final String finalSecondPassword = secondPassword;
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.editInvestor(investorRelId, finalShareRatio, finalStartDate, finalNotes, finalSecondPassword);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    
                    if (response.isSuccess()) {
                        Toast.makeText(this, "修改请求已发送，等待投资人确认！", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSave.setEnabled(true);
                    Toast.makeText(this, "提交失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
