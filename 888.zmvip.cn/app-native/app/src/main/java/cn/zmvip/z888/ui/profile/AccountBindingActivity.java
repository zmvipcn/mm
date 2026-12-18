package cn.zmvip.z888.ui.profile;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.BoundAccount;
import cn.zmvip.z888.utils.AvatarUrls;
import cn.zmvip.z888.utils.PreferenceManager;

public class AccountBindingActivity extends BaseActivity {

    private static final int MAX_BINDINGS = 2;

    private LinearLayout llBoundAccounts;
    private TextView tvEmpty;
    private MaterialButton btnAddBinding;
    private final List<BoundAccount> currentBindings = new ArrayList<>();
    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_account_binding);
            executor = Executors.newSingleThreadExecutor();

            View back = findViewById(R.id.ivBack);
            if (back != null) {
                back.setOnClickListener(v -> finish());
            }
            llBoundAccounts = findViewById(R.id.llBoundAccounts);
            tvEmpty = findViewById(R.id.tvEmpty);
            btnAddBinding = findViewById(R.id.btnAddBinding);
            if (btnAddBinding != null) {
                btnAddBinding.setOnClickListener(v -> showBindDialog());
            }

            renderBindings(parseBoundAccounts(PreferenceManager.getAccountBindings()));
            loadBindings();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }

    private void loadBindings() {
        executor.execute(() -> {
            try {
                ApiResponse<List<BoundAccount>> response = ApiService.getAccountBindings();
                if (response != null && response.isSuccess() && response.getData() != null) {
                    List<BoundAccount> data = response.getData();
                    PreferenceManager.setAccountBindings(toJson(data));
                    runOnUiThread(() -> renderBindings(data));
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    private void renderBindings(List<BoundAccount> accounts) {
        currentBindings.clear();
        currentBindings.addAll(accounts);
        if (llBoundAccounts == null) {
            return;
        }
        llBoundAccounts.removeAllViews();
        for (final BoundAccount account : accounts) {
            View item = LayoutInflater.from(this).inflate(R.layout.item_bound_account, llBoundAccounts, false);
            ImageView avatar = item.findViewById(R.id.ivAvatar);
            TextView name = item.findViewById(R.id.tvName);
            TextView uid = item.findViewById(R.id.tvUid);
            TextView unbind = item.findViewById(R.id.tvUnbind);

            name.setText(account.displayName());
            uid.setText("UID: " + account.getUid() + " · " + (TextUtils.isEmpty(account.getUsername())
                    ? "" : account.getUsername()));
            loadAvatar(avatar, account.getAvatar());
            unbind.setOnClickListener(v -> confirmUnbind(account));
            llBoundAccounts.addView(item);
        }

        if (tvEmpty != null) {
            tvEmpty.setVisibility(accounts.isEmpty() ? View.VISIBLE : View.GONE);
        }
        if (btnAddBinding != null) {
            btnAddBinding.setVisibility(accounts.size() < MAX_BINDINGS ? View.VISIBLE : View.GONE);
        }
    }

    private void loadAvatar(ImageView view, String avatar) {
        if (view == null) {
            return;
        }
        String url = AvatarUrls.resolve(avatar);
        if (TextUtils.isEmpty(url)) {
            view.setImageTintList(ColorStateList.valueOf(Color.WHITE));
            view.setImageResource(R.drawable.ic_profile);
            return;
        }
        view.setImageTintList(null);
        Glide.with(this)
                .load(url)
                .placeholder(R.drawable.ic_profile)
                .error(R.drawable.ic_profile)
                .circleCrop()
                .into(view);
    }

    private void showBindDialog() {
        int currentUid = PreferenceManager.getUserId();
        Set<Integer> boundUids = new HashSet<>();
        for (BoundAccount account : currentBindings) {
            boundUids.add(account.getUid());
        }

        final List<Integer> candidateUids = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        JSONArray savedAccounts = PreferenceManager.getAccountList();
        for (int i = 0; i < savedAccounts.length(); i++) {
            JSONObject account = savedAccounts.optJSONObject(i);
            if (account == null) {
                continue;
            }
            int uid = account.optInt("user_id");
            if (uid <= 0 || uid == currentUid || boundUids.contains(uid)) {
                continue;
            }
            String username = account.optString("username");
            candidateUids.add(uid);
            names.add(TextUtils.isEmpty(username) ? String.valueOf(uid) : username + " (" + uid + ")");
        }

        if (candidateUids.isEmpty()) {
            Toast.makeText(this, "没有可绑定的账号，请先在本机登录其他账号", Toast.LENGTH_LONG).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("选择要绑定的账号")
                .setItems(names.toArray(new String[0]), (dialog, which) -> bind(candidateUids.get(which)))
                .setNegativeButton("取消", null)
                .show();
    }

    private void bind(final int uid) {
        Toast.makeText(this, "正在绑定…", Toast.LENGTH_SHORT).show();
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.bindAccount(uid);
                boolean success = response != null && response.isSuccess();
                String message = response != null && !TextUtils.isEmpty(response.getMessage())
                        ? response.getMessage() : (success ? "绑定成功" : "绑定失败");
                runOnUiThread(() -> {
                    Toast.makeText(AccountBindingActivity.this, message, Toast.LENGTH_SHORT).show();
                    if (success) {
                        loadBindings();
                    }
                });
            } catch (Exception e) {
                String message = e.getMessage();
                runOnUiThread(() -> Toast.makeText(AccountBindingActivity.this,
                        TextUtils.isEmpty(message) ? "绑定失败" : "绑定失败: " + message,
                        Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void confirmUnbind(final BoundAccount account) {
        new AlertDialog.Builder(this)
                .setTitle("解除绑定")
                .setMessage("确定解除与 " + account.displayName() + " 的绑定吗？")
                .setPositiveButton("解除", (dialog, which) -> unbind(account.getUid()))
                .setNegativeButton("取消", null)
                .show();
    }

    private void unbind(final int uid) {
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.unbindAccount(uid);
                boolean success = response != null && response.isSuccess();
                String message = response != null && !TextUtils.isEmpty(response.getMessage())
                        ? response.getMessage() : (success ? "已解除绑定" : "解除失败");
                runOnUiThread(() -> {
                    Toast.makeText(AccountBindingActivity.this, message, Toast.LENGTH_SHORT).show();
                    if (success) {
                        loadBindings();
                    }
                });
            } catch (Exception e) {
                String message = e.getMessage();
                runOnUiThread(() -> Toast.makeText(AccountBindingActivity.this,
                        TextUtils.isEmpty(message) ? "解除失败" : "解除失败: " + message,
                        Toast.LENGTH_SHORT).show());
            }
        });
    }

    private List<BoundAccount> parseBoundAccounts(String json) {
        List<BoundAccount> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(TextUtils.isEmpty(json) ? "[]" : json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                BoundAccount account = new BoundAccount();
                account.setUid(item.optInt("uid"));
                account.setUsername(item.optString("username"));
                account.setNickname(item.optString("nickname"));
                account.setAvatar(item.optString("avatar"));
                if (account.getUid() > 0) {
                    result.add(account);
                }
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    private String toJson(List<BoundAccount> accounts) {
        JSONArray array = new JSONArray();
        for (BoundAccount account : accounts) {
            JSONObject item = new JSONObject();
            try {
                item.put("uid", account.getUid());
                item.put("username", account.getUsername() == null ? "" : account.getUsername());
                item.put("nickname", account.getNickname() == null ? "" : account.getNickname());
                item.put("avatar", account.getAvatar() == null ? "" : account.getAvatar());
            } catch (Exception ignored) {
            }
            array.put(item);
        }
        return array.toString();
    }
}
