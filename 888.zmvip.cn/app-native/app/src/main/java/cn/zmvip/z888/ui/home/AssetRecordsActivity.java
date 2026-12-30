package cn.zmvip.z888.ui.home;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.DailyAsset;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.ui.adapter.AssetRecordsAdapter;
import cn.zmvip.z888.utils.TradingDayUtils;

public class AssetRecordsActivity extends BaseActivity {

    private static final int PAGE_SIZE = 10;

    private RecyclerView rvAssetRecords;
    private TextView tvPageInfo;
    private TextView tvPrevPage;
    private TextView tvNextPage;
    private TextView tvDateFilter;

    private AssetRecordsAdapter adapter;
    private ExecutorService executor;
    private final List<DailyAsset> allRecords = new ArrayList<>();
    private final List<DailyAsset> displayRecords = new ArrayList<>();
    private String filterDate = null;
    private int currentPage = 1;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_asset_records);
        executor = Executors.newSingleThreadExecutor();

        rvAssetRecords = findViewById(R.id.rvAssetRecords);
        tvPageInfo = findViewById(R.id.tvPageInfo);
        tvPrevPage = findViewById(R.id.tvPrevPage);
        tvNextPage = findViewById(R.id.tvNextPage);
        tvDateFilter = findViewById(R.id.tvDateFilter);

        adapter = new AssetRecordsAdapter();
        adapter.setOnItemLongClickListener((asset, position) -> showDeleteDialog(asset));
        rvAssetRecords.setLayoutManager(new LinearLayoutManager(this));
        rvAssetRecords.setAdapter(adapter);

        findViewById(R.id.ivBack).setOnClickListener(v -> finish());
        findViewById(R.id.tvEditCash).setOnClickListener(v -> showCashDialog(filterDate));
        findViewById(R.id.tvPickDate).setOnClickListener(v -> pickFilterDate());
        findViewById(R.id.tvClearDate).setOnClickListener(v -> {
            filterDate = null;
            tvDateFilter.setText("全部日期");
            applyFilter();
        });
        tvPrevPage.setOnClickListener(v -> {
            if (currentPage > 1) {
                currentPage--;
                renderPage();
            }
        });
        tvNextPage.setOnClickListener(v -> {
            int totalPages = totalPages();
            if (currentPage < totalPages) {
                currentPage++;
                renderPage();
            }
        });

        loadAll();
        loadTradingDates();
    }

    private void loadTradingDates() {
        executor.execute(() -> {
            try {
                TradingDayUtils.setDates(ApiService.getTradingDates());
            } catch (Exception ignored) {
            }
        });
    }

    private void loadAll() {
        executor.execute(() -> {
            try {
                List<DailyAsset> list = ApiService.getAssetRecords(null, null);
                runOnUiThread(() -> {
                    allRecords.clear();
                    allRecords.addAll(list);
                    applyFilter();
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "加载资产记录失败", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void applyFilter() {
        displayRecords.clear();
        if (filterDate == null) {
            displayRecords.addAll(allRecords);
        } else {
            for (DailyAsset a : allRecords) {
                if (filterDate.equals(a.getAssetDate())) {
                    displayRecords.add(a);
                }
            }
        }
        currentPage = 1;
        renderPage();
    }

    private int totalPages() {
        int pages = (int) Math.ceil(displayRecords.size() / (double) PAGE_SIZE);
        return Math.max(pages, 1);
    }

    private void renderPage() {
        int totalPages = totalPages();
        if (currentPage > totalPages) currentPage = totalPages;
        int from = (currentPage - 1) * PAGE_SIZE;
        int to = Math.min(displayRecords.size(), from + PAGE_SIZE);
        List<DailyAsset> page = from < to ? new ArrayList<>(displayRecords.subList(from, to)) : new ArrayList<>();
        adapter.setData(page);
        tvPageInfo.setText("第 " + currentPage + " / " + totalPages + " 页");
        tvPrevPage.setEnabled(currentPage > 1);
        tvPrevPage.setAlpha(currentPage > 1 ? 1f : 0.4f);
        tvNextPage.setEnabled(currentPage < totalPages);
        tvNextPage.setAlpha(currentPage < totalPages ? 1f : 0.4f);
        rvAssetRecords.scrollToPosition(0);
    }

    private void pickFilterDate() {
        Calendar cal = Calendar.getInstance();
        if (filterDate != null) {
            try {
                cal.setTime(dateFormat.parse(filterDate));
            } catch (Exception ignored) {
            }
        }
        new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar c = Calendar.getInstance();
            c.set(year, month, day);
            filterDate = dateFormat.format(c.getTime());
            tvDateFilter.setText("日期：" + filterDate);
            applyFilter();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
    }

    private double cashForDate(String date) {
        for (DailyAsset a : allRecords) {
            if (date.equals(a.getAssetDate())) {
                return a.getCash();
            }
        }
        return 0;
    }

    private void showCashDialog(String initialDate) {
        String initDate = initialDate != null ? initialDate : dateFormat.format(Calendar.getInstance().getTime());
        final String[] selectedDate = {TradingDayUtils.snap(initDate)};

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (getResources().getDisplayMetrics().density * 16);
        container.setPadding(pad, pad, pad, pad);

        TextView tvDate = new TextView(this);
        tvDate.setTextSize(15);
        tvDate.setText("日期：" + selectedDate[0] + "（点击选择）");
        tvDate.setPadding(0, 0, 0, pad / 2);
        tvDate.setGravity(Gravity.START);

        EditText etCash = new EditText(this);
        etCash.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etCash.setHint("请输入可用资金");
        double initCash = cashForDate(selectedDate[0]);
        if (initCash > 0.0001) {
            etCash.setText(String.format(Locale.getDefault(), "%.2f", initCash));
        } else {
            etCash.setText("0");
        }

        container.addView(tvDate);
        container.addView(etCash);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("调整可用资金")
                .setView(container)
                .setPositiveButton("保存", null)
                .setNegativeButton("取消", null)
                .create();

        tvDate.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            try {
                cal.setTime(dateFormat.parse(selectedDate[0]));
            } catch (Exception ignored) {
            }
            new DatePickerDialog(this, (view, year, month, day) -> {
                Calendar c = Calendar.getInstance();
                c.set(year, month, day);
                String raw = dateFormat.format(c.getTime());
                String snapped = TradingDayUtils.snap(raw);
                if (!snapped.equals(raw)) {
                    Toast.makeText(this, "非交易日，已选择最近交易日 " + snapped, Toast.LENGTH_SHORT).show();
                }
                selectedDate[0] = snapped;
                tvDate.setText("日期：" + selectedDate[0] + "（点击选择）");
                double cash = cashForDate(selectedDate[0]);
                etCash.setText(cash > 0.0001 ? String.format(Locale.getDefault(), "%.2f", cash) : "0");
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show();
        });

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = etCash.getText().toString().trim();
            double cash;
            try {
                cash = text.isEmpty() ? 0 : Double.parseDouble(text);
            } catch (Exception e) {
                Toast.makeText(this, "请输入有效的金额", Toast.LENGTH_SHORT).show();
                return;
            }
            saveCash(selectedDate[0], cash, dialog);
        }));

        dialog.show();
    }

    private void showDeleteDialog(DailyAsset asset) {
        new AlertDialog.Builder(this)
                .setTitle("删除资产记录")
                .setMessage("确定删除 " + asset.getAssetDate() + " 的资产记录吗？")
                .setPositiveButton("删除", (dialog, which) -> showDeletePasswordDialog(asset))
                .setNegativeButton("取消", null)
                .show();
    }

    private void showDeletePasswordDialog(DailyAsset asset) {
        EditText etPwd = new EditText(this);
        etPwd.setHint("请输入交易密码");
        etPwd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        int pad = (int) (getResources().getDisplayMetrics().density * 16);
        etPwd.setPadding(pad, pad / 2, pad, 0);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("删除资产记录")
                .setView(etPwd)
                .setPositiveButton("确认删除", null)
                .setNegativeButton("取消", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = etPwd.getText().toString().trim();
            if (password.isEmpty()) {
                Toast.makeText(this, "请输入交易密码", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            deleteAssetRecord(asset, password);
        }));
        dialog.show();
    }

    private void deleteAssetRecord(DailyAsset asset, String password) {
        executor.execute(() -> {
            try {
                ApiResponse<Object> resp = ApiService.deleteAsset(asset.getId(), password);
                runOnUiThread(() -> {
                    if (resp != null && resp.isSuccess()) {
                        Toast.makeText(this, "资产记录已删除", Toast.LENGTH_SHORT).show();
                        loadAll();
                    } else {
                        Toast.makeText(this, resp != null ? resp.getMessage() : "删除失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "删除失败，请重试", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void saveCash(String date, double cash, AlertDialog dialog) {
        executor.execute(() -> {
            try {
                ApiResponse<Object> resp = ApiService.setAvailableCash(date, cash);
                runOnUiThread(() -> {
                    if (resp != null && resp.isSuccess()) {
                        Toast.makeText(this, "可用资金已更新", Toast.LENGTH_SHORT).show();
                        if (dialog != null) dialog.dismiss();
                        loadAll();
                    } else {
                        Toast.makeText(this, resp != null ? resp.getMessage() : "保存失败", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "保存失败，请重试", Toast.LENGTH_SHORT).show());
            }
        });
    }
}
