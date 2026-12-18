package cn.zmvip.z888.ui.profile;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.LoginResponse;
import cn.zmvip.z888.model.User;
import cn.zmvip.z888.ui.login.LoginActivity;
import cn.zmvip.z888.ui.main.MainActivity;
import cn.zmvip.z888.api.ApiClient;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.service.MessagePollingService;
import cn.zmvip.z888.utils.PreferenceManager;

public class SwitchAccountActivity extends BaseActivity {

    private ImageView ivBack;
    private LinearLayout llAccountList;
    private TextView tvEmptyHint;
    private MaterialButton btnAddAccount;
    private MaterialButton btnClearAll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_switch_account);

        initViews();
        setupNavigation();
        setupListeners();
        loadAccountList();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAccountList();
    }

    private void initViews() {
        ivBack = findViewById(R.id.ivBack);
        llAccountList = findViewById(R.id.llAccountList);
        tvEmptyHint = findViewById(R.id.tvEmptyHint);
        btnAddAccount = findViewById(R.id.btnAddAccount);
        btnClearAll = findViewById(R.id.btnClearAll);
    }

    private void setupNavigation() {
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
    }

    private void setupListeners() {
        if (btnAddAccount != null) {
            btnAddAccount.setOnClickListener(v -> {
                Intent intent = new Intent(this, LoginActivity.class);
                intent.putExtra("switch_account_mode", true);
                startActivity(intent);
            });
        }

        if (btnClearAll != null) {
            btnClearAll.setOnClickListener(v -> showClearAllDialog());
        }
    }

    private void loadAccountList() {
        try {
            if (llAccountList == null) return;

            llAccountList.removeAllViews();

            JSONArray accounts = PreferenceManager.getAccountList();

            if (accounts.length() == 0) {
                if (tvEmptyHint != null) tvEmptyHint.setVisibility(View.VISIBLE);
                return;
            }

            if (tvEmptyHint != null) tvEmptyHint.setVisibility(View.GONE);

            int currentUserId = PreferenceManager.getUserId();

            for (int i = 0; i < accounts.length(); i++) {
                JSONObject acc = accounts.getJSONObject(i);
                int userId = acc.optInt("user_id", 0);
                String username = acc.optString("username", "");
                boolean isLoggedIn = acc.optBoolean("logged_in", false);

                View itemView = getLayoutInflater().inflate(R.layout.item_account, llAccountList, false);

                TextView tvUsername = itemView.findViewById(R.id.tvAccountUsername);
                TextView tvStatus = itemView.findViewById(R.id.tvAccountStatus);
                View btnRemove = itemView.findViewById(R.id.btnRemoveAccount);
                View accountRow = itemView.findViewById(R.id.accountRow);

                if (tvUsername != null) {
                    tvUsername.setText(username);
                    if (userId == currentUserId && isLoggedIn) {
                        tvUsername.setTextColor(getResources().getColor(R.color.primary));
                    }
                }

                if (tvStatus != null) {
                    if (userId == currentUserId && isLoggedIn) {
                        tvStatus.setText("当前账号");
                        tvStatus.setTextColor(getResources().getColor(R.color.primary));
                    } else if (isLoggedIn) {
                        tvStatus.setText("已登录");
                    } else {
                        tvStatus.setText("已退出");
                    }
                }

                final int finalUserId = userId;
                final String finalUsername = username;
                final boolean finalIsLoggedIn = isLoggedIn;

                if (accountRow != null) {
                    accountRow.setOnClickListener(v -> onAccountClick(finalUserId, finalUsername, finalIsLoggedIn));
                }

                if (btnRemove != null) {
                    btnRemove.setOnClickListener(v -> showRemoveDialog(finalUserId, finalUsername));
                }

                llAccountList.addView(itemView);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void onAccountClick(int userId, String username, boolean isLoggedIn) {
        int currentUserId = PreferenceManager.getUserId();

        if (userId == currentUserId) {
            Toast.makeText(this, "当前正在使用此账号", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!isLoggedIn) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.putExtra("switch_account_mode", true);
            intent.putExtra("target_user_id", userId);
            intent.putExtra("target_username", username);
            startActivity(intent);
            finish();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("切换账号")
                    .setMessage("确定要切换到账号 " + username + " 吗？")
                    .setPositiveButton("确定", (dialog, which) -> doSwitch(userId, username))
                    .setNegativeButton("取消", null)
                    .show();
        }
    }

    private ExecutorService executor = Executors.newSingleThreadExecutor();

    private void doSwitch(int targetUserId, String targetUsername) {
        Toast.makeText(this, "正在切换到 " + targetUsername + "...", Toast.LENGTH_SHORT).show();

        executor.execute(() -> {
            try {
                PreferenceManager.clearAuthData();
                ApiClient.clearCookies();
                stopService(new Intent(this, MessagePollingService.class));

                String accountPassword = PreferenceManager.getAccountPassword(targetUserId);

                if (!TextUtils.isEmpty(accountPassword)) {
                    ApiResponse<LoginResponse> response = ApiService.login(targetUsername, accountPassword);
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        LoginResponse loginResponse = response.getData();
                        User user = loginResponse.getUser();
                        if (user != null) {
                            cn.zmvip.z888.ui.main.WebViewActivity.clearMmWebStorage(this);
                            PreferenceManager.setUserId(user.getId());
                            PreferenceManager.setUsername(user.getUsername());
                            PreferenceManager.setRealName(user.getRealName());
                            PreferenceManager.setUserRole(user.getRole());
                            if (user.getAvatar() != null) {
                                PreferenceManager.setAvatar(user.getAvatar());
                            }
                            PreferenceManager.setLoggedIn(true);
                            PreferenceManager.setAccountPassword(user.getId(), accountPassword);
                            PreferenceManager.saveCurrentAccount();
                            runOnUiThread(() -> {
                                Toast.makeText(SwitchAccountActivity.this, "已切换到 " + targetUsername, Toast.LENGTH_SHORT).show();
                                Intent intent = new Intent(SwitchAccountActivity.this, MainActivity.class);
                                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                startActivity(intent);
                                finish();
                            });
                            return;
                        }
                    }
                }

                cn.zmvip.z888.ui.main.WebViewActivity.clearMmWebStorage(this);
                PreferenceManager.clearUserData();
                runOnUiThread(() -> {
                    Toast.makeText(SwitchAccountActivity.this, "该账号需要重新登录", Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.putExtra("switch_account_mode", true);
                    intent.putExtra("target_username", targetUsername);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> {
                    Toast.makeText(this, "切换失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void showRemoveDialog(int userId, String username) {
        new AlertDialog.Builder(this)
                .setTitle("清除账号")
                .setMessage("确定要清除账号 " + username + " 吗？")
                .setPositiveButton("清除", (dialog, which) -> {
                    PreferenceManager.removeAccount(userId);
                    loadAccountList();
                    Toast.makeText(this, "已清除账号 " + username, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showClearAllDialog() {
        new AlertDialog.Builder(this)
                .setTitle("清除所有账号")
                .setMessage("确定要清除所有已保存的账号吗？（不会影响当前登录状态）")
                .setPositiveButton("全部清除", (dialog, which) -> {
                    PreferenceManager.clearAllAccounts();
                    loadAccountList();
                    Toast.makeText(this, "已清除所有账号", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
