package cn.zmvip.z888.ui.more;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.StockSuggestion;
import cn.zmvip.z888.model.TTradingPlan;
import cn.zmvip.z888.model.TTradingPlanDetail;
import android.os.Handler;

public class TTradingPlanFormDialog {
    public static void show(Context context, ExecutorService executor, Handler handler, TTradingPlan plan, Runnable onSaved) {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_t_plan, null);
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(view);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView tvTitle = view.findViewById(R.id.tvPlanDialogTitle);
        EditText etStockSearch = view.findViewById(R.id.etStockSearch);
        LinearLayout llStockSuggestions = view.findViewById(R.id.llStockSuggestions);
        TextView tvStockSelected = view.findViewById(R.id.tvStockSelected);
        EditText etStartDate = view.findViewById(R.id.etStartDate);
        Spinner spMode = view.findViewById(R.id.spPlanMode);
        EditText etRatio = view.findViewById(R.id.etRatio);
        EditText etBasePrice = view.findViewById(R.id.etBasePrice);
        EditText etFeeRate = view.findViewById(R.id.etFeeRate);
        EditText etMinFee = view.findViewById(R.id.etMinFee);
        EditText etStampDutyRate = view.findViewById(R.id.etStampDutyRate);
        EditText etTransferFeeRate = view.findViewById(R.id.etTransferFeeRate);
        EditText etNote = view.findViewById(R.id.etPlanNote);
        Button btnSave = view.findViewById(R.id.btnSaveTPlan);
        Button btnCancel = view.findViewById(R.id.btnCancelTPlan);

        String[] modes = {"按最近成交方向", "固定价网格"};
        ArrayAdapter<String> modeAdapter = new ArrayAdapter<>(context, android.R.layout.simple_spinner_item, modes);
        modeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spMode.setAdapter(modeAdapter);

        final StockSuggestion[] selected = {null};
        final Runnable[] pendingSearch = new Runnable[1];
        final Runnable clearSuggestions = () -> {
            llStockSuggestions.removeAllViews();
            llStockSuggestions.setVisibility(View.GONE);
        };
        etStockSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String keyword = s.toString().trim();
                if (selected[0] != null && keyword.equals(selected[0].toString())) {
                    return;
                }
                if (selected[0] != null) {
                    selected[0] = null;
                    tvStockSelected.setText("请从搜索结果中选择股票");
                }
                if (pendingSearch[0] != null) {
                    handler.removeCallbacks(pendingSearch[0]);
                }
                clearSuggestions.run();
                if (keyword.isEmpty()) {
                    return;
                }
                pendingSearch[0] = () -> executor.execute(() -> {
                    try {
                        ApiResponse<List<StockSuggestion>> result = ApiService.searchStocks(keyword);
                        handler.post(() -> {
                            if (!dialog.isShowing() || !etStockSearch.getText().toString().trim().equals(keyword)) {
                                return;
                            }
                            clearSuggestions.run();
                            if (result == null || !result.isSuccess() || result.getData() == null) {
                                return;
                            }
                            int pad = (int) (context.getResources().getDisplayMetrics().density * 12);
                            for (StockSuggestion item : result.getData()) {
                                TextView row = new TextView(context);
                                row.setText(item.toString());
                                row.setTextSize(14);
                                row.setTextColor(context.getResources().getColor(R.color.text_primary, context.getTheme()));
                                row.setPadding(pad, pad, pad, pad);
                                row.setBackgroundResource(android.R.drawable.list_selector_background);
                                row.setOnClickListener(v -> {
                                    selected[0] = item;
                                    etStockSearch.setText(item.toString());
                                    etStockSearch.setSelection(etStockSearch.getText().length());
                                    clearSuggestions.run();
                                    tvStockSelected.setText("已选择：" + item.name + "（" + item.code + "）");
                                });
                                llStockSuggestions.addView(row);
                            }
                            if (llStockSuggestions.getChildCount() > 0) {
                                llStockSuggestions.setVisibility(View.VISIBLE);
                            }
                        });
                    } catch (Exception ignored) {
                    }
                });
                handler.postDelayed(pendingSearch[0], 300);
            }
        });
        etStockSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (llStockSuggestions.getChildCount() > 0) {
                llStockSuggestions.getChildAt(0).performClick();
            }
            return true;
        });

        etStartDate.setOnClickListener(v -> {
            java.time.LocalDate initial;
            try {
                initial = java.time.LocalDate.parse(etStartDate.getText().toString().trim());
            } catch (Exception e) {
                initial = java.time.LocalDate.now();
            }
            new DatePickerDialog(context, (picker, year, month, day) ->
                    etStartDate.setText(String.format(Locale.CHINA, "%04d-%02d-%02d", year, month + 1, day)),
                    initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth()).show();
        });

        boolean editing = plan != null;
        if (editing) {
            tvTitle.setText("编辑做T计划");
            StockSuggestion current = new StockSuggestion();
            current.code = plan.stockCode == null ? "" : plan.stockCode;
            current.name = plan.stockName == null ? "" : plan.stockName;
            selected[0] = current;
            etStockSearch.setText(current.toString().trim());
            etStockSearch.setSelection(etStockSearch.getText().length());
            etStartDate.setText(plan.startDate);
            spMode.setSelection("grid".equals(plan.suggestMode) ? 1 : 0);
            etRatio.setText(trimNum(plan.ratio));
            etBasePrice.setText(plan.basePrice > 0 ? trimNum(plan.basePrice) : "");
            double editFeePercent = plan.feeRate > 0 ? plan.feeRate : 0.025;
            etFeeRate.setText(String.format(Locale.CHINA, "%.3f", editFeePercent * 100));
            etMinFee.setText(trimRate(plan.minFee >= 0 ? plan.minFee : 5));
            etStampDutyRate.setText(trimRate(plan.stampDutyRate >= 0 ? plan.stampDutyRate : 0.05));
            etTransferFeeRate.setText(trimRate(plan.transferFeeRate >= 0 ? plan.transferFeeRate : 0.001));
            etNote.setText(plan.note);
            if (!current.code.isEmpty()) {
                tvStockSelected.setText("已选择：" + current.name + "（" + current.code + "）");
            }
        } else {
            tvTitle.setText("新增做T计划");
            etStartDate.setText(java.time.LocalDate.now().toString());
            etRatio.setText("10");
            etFeeRate.setText("2.500");
            etMinFee.setText("5");
            etStampDutyRate.setText("0.05");
            etTransferFeeRate.setText("0.001");
        }
        etFeeRate.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                double value = parseDouble(etFeeRate.getText().toString());
                etFeeRate.setText(String.format(Locale.CHINA, "%.3f", value));
            }
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            StockSuggestion stock = selected[0];
            if (stock == null || stock.code.isEmpty()) {
                Toast.makeText(context, "请从搜索结果中选择股票", Toast.LENGTH_SHORT).show();
                return;
            }
            boolean grid = spMode.getSelectedItemPosition() == 1;
            double base = parseDouble(etBasePrice.getText().toString());
            if (grid && base <= 0) {
                Toast.makeText(context, "固定价模式请填写基准价", Toast.LENGTH_SHORT).show();
                return;
            }
            TTradingPlan payload = new TTradingPlan();
            payload.id = editing ? plan.id : 0;
            payload.stockCode = stock.code;
            payload.stockName = stock.name;
            payload.startDate = etStartDate.getText().toString().trim();
            payload.ratio = parseDouble(etRatio.getText().toString());
            payload.basePrice = base;
            payload.suggestMode = grid ? "grid" : "direction";
            payload.currentPrice = 0;
            payload.buyQty = 0;
            payload.sellQty = 0;
            String feeRateRaw = etFeeRate.getText().toString().trim();
            String minFeeRaw = etMinFee.getText().toString().trim();
            String stampRaw = etStampDutyRate.getText().toString().trim();
            String transferRaw = etTransferFeeRate.getText().toString().trim();
            double feePercent = feeRateRaw.isEmpty() ? 0.025 : parseDouble(feeRateRaw) / 100;
            payload.feeRate = Math.round(feePercent * 100000.0) / 100000.0;
            payload.feeRateUnit = "permyriad";
            payload.minFee = minFeeRaw.isEmpty() ? 5 : parseDouble(minFeeRaw);
            payload.stampDutyRate = stampRaw.isEmpty() ? 0.05 : parseDouble(stampRaw);
            payload.transferFeeRate = transferRaw.isEmpty() ? 0.001 : parseDouble(transferRaw);
            payload.note = etNote.getText().toString().trim();
            payload.status = editing ? plan.status : 1;
            btnSave.setEnabled(false);
            executor.execute(() -> {
                try {
                    ApiResponse<TTradingPlanDetail> result = editing
                            ? ApiService.updateTTradingPlan(payload.id, payload)
                            : ApiService.createTTradingPlan(payload);
                    handler.post(() -> {
                        btnSave.setEnabled(true);
                        if (result != null && result.isSuccess()) {
                            dialog.dismiss();
                            onSaved.run();
                        } else {
                            Toast.makeText(context, result == null ? "保存失败" : result.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (Exception e) {
                    handler.post(() -> {
                        btnSave.setEnabled(true);
                        Toast.makeText(context, "保存失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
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
    private static double parseDouble(String raw) {
        try {
            return Double.parseDouble(raw == null ? "" : raw.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static String trimNum(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.000001) {
            return String.format(Locale.CHINA, "%.0f", value);
        }
        return String.format(Locale.CHINA, "%.2f", value);
    }

    private static String trimRate(double value) {
        String s = String.format(Locale.CHINA, "%.4f", value);
        while (s.contains(".") && s.endsWith("0")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1);
        }
        return s;
    }
}
