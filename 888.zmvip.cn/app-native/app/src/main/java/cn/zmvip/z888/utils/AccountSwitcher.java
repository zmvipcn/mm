package cn.zmvip.z888.utils;

import android.app.Activity;
import android.content.Intent;
import android.text.TextUtils;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.api.ApiClient;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.LoginResponse;
import cn.zmvip.z888.model.User;
import cn.zmvip.z888.ui.login.LoginActivity;
import cn.zmvip.z888.ui.main.MainActivity;
import cn.zmvip.z888.ui.main.WebViewActivity;

public final class AccountSwitcher {

    private AccountSwitcher() {
    }

    public static void switchAccount(Activity activity, int targetUserId, String targetUsername) {
        if (activity == null || targetUserId <= 0) {
            return;
        }
        Toast.makeText(activity, "正在切换账号…", Toast.LENGTH_SHORT).show();
        PreferenceManager.saveCurrentAccount();
        final String username = TextUtils.isEmpty(targetUsername)
                ? String.valueOf(targetUserId) : targetUsername;

        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            try {
                String password = PreferenceManager.getAccountPassword(targetUserId);
                if (!TextUtils.isEmpty(password)) {
                    WebViewActivity.clearMmWebStorage(activity);
                    ApiClient.clearCookies();
                    ApiResponse<LoginResponse> response = ApiService.login(username, password);
                    if (response != null && response.isSuccess() && response.getData() != null
                            && response.getData().getUser() != null) {
                        User user = response.getData().getUser();
                        PreferenceManager.setUserId(user.getId());
                        PreferenceManager.setUsername(user.getUsername());
                        PreferenceManager.setRealName(user.getRealName());
                        PreferenceManager.setUserRole(user.getRole());
                        if (user.getAvatar() != null) {
                            PreferenceManager.setAvatar(user.getAvatar());
                        }
                        PreferenceManager.setLoggedIn(true);
                        PreferenceManager.setAccountPassword(user.getId(), password);
                        PreferenceManager.saveCurrentAccount();
                        activity.runOnUiThread(() -> {
                            Toast.makeText(activity, "已切换到 " + username, Toast.LENGTH_SHORT).show();
                            restartMain(activity);
                        });
                        return;
                    }
                }

                WebViewActivity.clearMmWebStorage(activity);
                ApiClient.clearCookies();
                PreferenceManager.clearUserData();
                activity.runOnUiThread(() -> {
                    Toast.makeText(activity, "该账号需要重新登录", Toast.LENGTH_LONG).show();
                    Intent intent = new Intent(activity, LoginActivity.class);
                    intent.putExtra("switch_account_mode", true);
                    intent.putExtra("target_username", username);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    activity.startActivity(intent);
                    activity.finish();
                });
            } catch (Exception e) {
                String message = e.getMessage();
                activity.runOnUiThread(() -> Toast.makeText(activity,
                        TextUtils.isEmpty(message) ? "切换失败" : "切换失败: " + message,
                        Toast.LENGTH_SHORT).show());
            } finally {
                executor.shutdown();
            }
        });
    }

    private static void restartMain(Activity activity) {
        Intent intent = new Intent(activity, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finish();
    }
}
