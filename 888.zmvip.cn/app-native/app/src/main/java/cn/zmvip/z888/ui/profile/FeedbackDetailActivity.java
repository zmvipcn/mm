package cn.zmvip.z888.ui.profile;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;


import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Feedback;
import cn.zmvip.z888.utils.PreferenceManager;

public class FeedbackDetailActivity extends BaseActivity {
    
    private ImageView ivBack;
    private TextView tvTitle;
    private TextView tvFeedbackTitle;
    private TextView tvFeedbackType;
    private TextView tvFeedbackStatus;
    private TextView tvFeedbackDate;
    private TextView tvFeedbackContent;
    private TextView tvUserInfo;
    private View llAdminReply;
    private TextView tvAdminReply;
    private TextView tvReplyTime;
    
    private TextInputLayout tilReply;
    private TextInputEditText etReply;
    private TextInputLayout tilStatus;
    private TextInputEditText etStatus;
    private MaterialButton btnSubmitReply;
    private MaterialButton btnUpdateStatus;
    private MaterialButton btnClose;
    private MaterialButton btnDelete;
    private View progressBar;
    private View llAdminActions;
    
    private ExecutorService executor;
    private int feedbackId;
    private Feedback feedback;
    private boolean isAdmin;
    private String selectedStatus;
    
    private static final String[] STATUS_OPTIONS = {"待处理", "处理中", "已解决", "已关闭"};
    private static final String[] STATUS_VALUES = {"pending", "processing", "resolved", "closed"};
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_feedback_detail);
        
        feedbackId = getIntent().getIntExtra("feedback_id", 0);
        isAdmin = PreferenceManager.isAdmin();
        
        executor = Executors.newSingleThreadExecutor();
        
        initViews();
        setupNavigation();
        setupStatusSpinner();
        setupListeners();
        loadFeedbackDetail();
    }
    
    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        tvTitle = findViewById(R.id.tvTitle);
        tvFeedbackTitle = findViewById(R.id.tvFeedbackTitle);
        tvFeedbackType = findViewById(R.id.tvFeedbackType);
        tvFeedbackStatus = findViewById(R.id.tvFeedbackStatus);
        tvFeedbackDate = findViewById(R.id.tvFeedbackDate);
        tvFeedbackContent = findViewById(R.id.tvFeedbackContent);
        tvUserInfo = findViewById(R.id.tvUserInfo);
        llAdminReply = findViewById(R.id.llAdminReply);
        tvAdminReply = findViewById(R.id.tvAdminReply);
        tvReplyTime = findViewById(R.id.tvReplyTime);
        
        tilReply = findViewById(R.id.tilReply);
        etReply = findViewById(R.id.etReply);
        tilStatus = findViewById(R.id.tilStatus);
        etStatus = findViewById(R.id.etStatus);
        btnSubmitReply = findViewById(R.id.btnSubmitReply);
        btnUpdateStatus = findViewById(R.id.btnUpdateStatus);
        btnClose = findViewById(R.id.btnClose);
        btnDelete = findViewById(R.id.btnDelete);
        progressBar = findViewById(R.id.progressBar);
        llAdminActions = findViewById(R.id.llAdminActions);
        
        if (isAdmin) {
            tvTitle.setText("反馈详情");
            llAdminActions.setVisibility(View.VISIBLE);
            tilReply.setVisibility(View.VISIBLE);
            tilStatus.setVisibility(View.VISIBLE);
            btnClose.setVisibility(View.GONE);
        } else {
            tvTitle.setText("反馈详情");
            llAdminActions.setVisibility(View.GONE);
            tilReply.setVisibility(View.GONE);
            tilStatus.setVisibility(View.GONE);
        }
    }
    
    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }
    
    private void setupStatusSpinner() {
        if (isAdmin) {
            etStatus.setOnClickListener(v -> showStatusDialog());
            tilStatus.setOnClickListener(v -> showStatusDialog());
        }
    }
    
    private void showStatusDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("选择状态");
        builder.setItems(STATUS_OPTIONS, (dialog, which) -> {
            selectedStatus = STATUS_VALUES[which];
            etStatus.setText(STATUS_OPTIONS[which]);
        });
        builder.show();
    }
    
    private void setupListeners() {
        if (isAdmin) {
            btnSubmitReply.setOnClickListener(v -> submitReply());
            btnUpdateStatus.setOnClickListener(v -> updateStatus());
            btnDelete.setOnClickListener(v -> showDeleteDialog());
        } else {
            btnClose.setOnClickListener(v -> showCloseDialog());
            btnDelete.setOnClickListener(v -> showDeleteDialog());
        }
    }
    
    private void loadFeedbackDetail() {
        progressBar.setVisibility(View.VISIBLE);
        
        executor.execute(() -> {
            try {
                ApiResponse<Feedback> response = ApiService.getFeedbackDetail(feedbackId);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    
                    if (response.isSuccess() && response.getData() != null) {
                        feedback = response.getData();
                        displayFeedbackDetail();
                    } else {
                        Toast.makeText(this, response.getMessage() != null ? response.getMessage() : "加载失败", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, "加载失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    finish();
                });
            }
        });
    }
    
    private void displayFeedbackDetail() {
        if (feedback == null) return;
        
        tvFeedbackTitle.setText(feedback.getTitle());
        tvFeedbackType.setText(feedback.getTypeName());
        tvFeedbackStatus.setText(feedback.getStatusName());
        tvFeedbackDate.setText(feedback.getCreatedAt());
        tvFeedbackContent.setText(feedback.getContent());
        
        if (isAdmin) {
            String userInfo = "";
            if (feedback.getRealName() != null && !feedback.getRealName().isEmpty()) {
                userInfo = feedback.getRealName();
            } else if (feedback.getUsername() != null && !feedback.getUsername().isEmpty()) {
                userInfo = feedback.getUsername();
            } else {
                userInfo = "用户ID: " + feedback.getUserId();
            }
            tvUserInfo.setText(userInfo);
            tvUserInfo.setVisibility(View.VISIBLE);
        } else {
            tvUserInfo.setVisibility(View.GONE);
        }
        
        String status = feedback.getStatus();
        if ("pending".equals(status)) {
            tvFeedbackStatus.setBackgroundColor(getResources().getColor(android.R.color.holo_orange_light));
        } else if ("processing".equals(status)) {
            tvFeedbackStatus.setBackgroundColor(getResources().getColor(android.R.color.holo_blue_light));
        } else if ("resolved".equals(status)) {
            tvFeedbackStatus.setBackgroundColor(getResources().getColor(android.R.color.holo_green_light));
        } else if ("closed".equals(status)) {
            tvFeedbackStatus.setBackgroundColor(getResources().getColor(android.R.color.darker_gray));
        } else {
            tvFeedbackStatus.setBackgroundColor(getResources().getColor(android.R.color.darker_gray));
        }
        tvFeedbackStatus.setTextColor(getResources().getColor(android.R.color.white));
        
        if (isAdmin) {
            if (feedback.getStatus() != null) {
                for (int i = 0; i < STATUS_VALUES.length; i++) {
                    if (STATUS_VALUES[i].equals(feedback.getStatus())) {
                        etStatus.setText(STATUS_OPTIONS[i]);
                        selectedStatus = STATUS_VALUES[i];
                        break;
                    }
                }
            }
            
            if (feedback.getAdminReply() != null && !feedback.getAdminReply().isEmpty()) {
                etReply.setText(feedback.getAdminReply());
            }
        }
        
        if (feedback.getAdminReply() != null && !feedback.getAdminReply().isEmpty()) {
            llAdminReply.setVisibility(View.VISIBLE);
            tvAdminReply.setText(feedback.getAdminReply());
            if (feedback.getRepliedAt() != null) {
                tvReplyTime.setText("回复时间：" + feedback.getRepliedAt());
            }
        } else {
            llAdminReply.setVisibility(View.GONE);
        }
        
        if (!isAdmin && !"closed".equals(status)) {
            btnClose.setVisibility(View.VISIBLE);
        } else {
            btnClose.setVisibility(View.GONE);
        }
    }
    
    private void submitReply() {
        String reply = etReply.getText() != null ? etReply.getText().toString().trim() : "";
        
        if (TextUtils.isEmpty(reply)) {
            Toast.makeText(this, "请填写回复内容", Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (TextUtils.isEmpty(selectedStatus)) {
            selectedStatus = "resolved";
        }
        
        progressBar.setVisibility(View.VISIBLE);
        btnSubmitReply.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.replyFeedback(feedbackId, reply, selectedStatus);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSubmitReply.setEnabled(true);
                    
                    if (response.isSuccess()) {
                        Toast.makeText(this, "回复成功", Toast.LENGTH_SHORT).show();
                        loadFeedbackDetail();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSubmitReply.setEnabled(true);
                    Toast.makeText(this, "回复失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void updateStatus() {
        if (TextUtils.isEmpty(selectedStatus)) {
            Toast.makeText(this, "请选择状态", Toast.LENGTH_SHORT).show();
            return;
        }
        
        progressBar.setVisibility(View.VISIBLE);
        btnUpdateStatus.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.updateFeedbackStatus(feedbackId, selectedStatus);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnUpdateStatus.setEnabled(true);
                    
                    if (response.isSuccess()) {
                        Toast.makeText(this, "状态更新成功", Toast.LENGTH_SHORT).show();
                        loadFeedbackDetail();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnUpdateStatus.setEnabled(true);
                    Toast.makeText(this, "更新失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void showCloseDialog() {
        new AlertDialog.Builder(this)
                .setTitle("关闭反馈")
                .setMessage("确定要关闭此反馈吗？关闭后将无法重新打开。")
                .setPositiveButton("关闭", (dialog, which) -> closeFeedback())
                .setNegativeButton("取消", null)
                .show();
    }
    
    private void closeFeedback() {
        progressBar.setVisibility(View.VISIBLE);
        btnClose.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.closeFeedback(feedbackId);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnClose.setEnabled(true);
                    
                    if (response.isSuccess()) {
                        Toast.makeText(this, "反馈已关闭", Toast.LENGTH_SHORT).show();
                        loadFeedbackDetail();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnClose.setEnabled(true);
                    Toast.makeText(this, "关闭失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void showDeleteDialog() {
        new AlertDialog.Builder(this)
                .setTitle("删除反馈")
                .setMessage("确定要删除此反馈吗？删除后无法恢复。")
                .setPositiveButton("删除", (dialog, which) -> deleteFeedback())
                .setNegativeButton("取消", null)
                .show();
    }
    
    private void deleteFeedback() {
        progressBar.setVisibility(View.VISIBLE);
        btnDelete.setEnabled(false);
        
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.deleteFeedback(feedbackId);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnDelete.setEnabled(true);
                    
                    if (response.isSuccess()) {
                        Toast.makeText(this, "反馈已删除", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnDelete.setEnabled(true);
                    Toast.makeText(this, "删除失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
