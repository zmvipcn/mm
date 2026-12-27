package cn.zmvip.z888.ui.home;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.TTradingPlan;
import cn.zmvip.z888.model.TTradingPlanDetail;
import cn.zmvip.z888.model.TTradingPlansResult;
import cn.zmvip.z888.model.TTradingTrade;
import cn.zmvip.z888.ui.adapter.TTradingPlanAdapter;
import cn.zmvip.z888.ui.more.TTradingDetailActivity;
import cn.zmvip.z888.ui.more.TTradingPlanFormDialog;

public class HomeTradingFragment extends Fragment {

    private static boolean dirty = false;

    public static void notifyChanged() {
        dirty = true;
    }

    private RecyclerView rvTTradingNotes;
    private TextView tvTradingEmpty;
    private TTradingPlanAdapter tTradingPlanAdapter;
    private ExecutorService executor;
    private Handler handler;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home_trading, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        executor = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());

        rvTTradingNotes = view.findViewById(R.id.rvTTradingNotes);
        tvTradingEmpty = view.findViewById(R.id.tvTradingEmpty);

        tTradingPlanAdapter = new TTradingPlanAdapter();
        tTradingPlanAdapter.setListener(new TTradingPlanAdapter.Listener() {
            @Override
            public void onTrade(TTradingPlan plan) {
                showTTradeDialog(plan);
            }

            @Override
            public void onDetail(TTradingPlan plan) {
                if (!isAdded()) return;
                android.content.Intent intent =
                        new android.content.Intent(requireContext(), TTradingDetailActivity.class);
                intent.putExtra("plan_id", plan.id);
                startActivity(intent);
            }
        });
        if (rvTTradingNotes != null) {
            rvTTradingNotes.setLayoutManager(new LinearLayoutManager(requireContext()));
            rvTTradingNotes.setAdapter(tTradingPlanAdapter);
        }

        Button btnAddTPlan = view.findViewById(R.id.btnAddTPlan);
        if (btnAddTPlan != null) {
            btnAddTPlan.setOnClickListener(v -> showTPlanDialog(null));
        }

        loadTTradingNotes();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (dirty && tTradingPlanAdapter != null) {
            dirty = false;
            loadTTradingNotes();
        }
    }

    public void refreshData() {
        if (tTradingPlanAdapter != null) {
            loadTTradingNotes();
        }
    }

    private void loadTTradingNotes() {
        if (executor == null) return;
        executor.execute(() -> {
            try {
                ApiResponse<TTradingPlansResult> response = ApiService.getTTradingPlans("", "1");
                if (response != null && response.isSuccess() && response.getData() != null) {
                    List<TTradingPlan> plans = response.getData().plans;
                    handler.post(() -> {
                        if (tTradingPlanAdapter != null) {
                            tTradingPlanAdapter.setData(plans);
                            updateEmpty(plans == null || plans.isEmpty());
                        }
                    });
                } else if (response != null && !response.isSuccess() && isAdded()) {
                    handler.post(() -> Toast.makeText(requireContext(), response.getMessage(),
                            Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                if (isAdded()) {
                    handler.post(() -> Toast.makeText(requireContext(),
                            "加载做T计划失败：" + e.getMessage(), Toast.LENGTH_SHORT).show());
                }
            }
        });
    }

    private void updateEmpty(boolean empty) {
        if (tvTradingEmpty != null) {
            tvTradingEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        }
        if (rvTTradingNotes != null) {
            rvTTradingNotes.setVisibility(empty ? View.GONE : View.VISIBLE);
        }
    }

    private void showTPlanDialog(TTradingPlan plan) {
        if (!isAdded()) return;
        TTradingPlanFormDialog.show(requireContext(), executor, handler, plan, this::loadTTradingNotes);
    }

    private void showTTradeDialog(TTradingPlan plan) {
        if (!isAdded()) return;
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_t_trade, null);
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(view);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView tvTitle = view.findViewById(R.id.tvTradeDialogTitle);
        TextView tvHint = view.findViewById(R.id.tvTradeHint);
        TextView tvPriceLabel = view.findViewById(R.id.tvTradePriceLabel);
        TextView tvQtyLabel = view.findViewById(R.id.tvTradeQtyLabel);
        TextView tvFeeLabel = view.findViewById(R.id.tvTradeFeeLabel);
        RadioGroup rgSide = view.findViewById(R.id.rgTradeSide);
        EditText etDate = view.findViewById(R.id.etTradeDate);
        EditText etPrice = view.findViewById(R.id.etTradePrice);
        EditText etQty = view.findViewById(R.id.etTradeQty);
        EditText etFee = view.findViewById(R.id.etTradeFee);
        EditText etNote = view.findViewById(R.id.etTradeNote);
        Button btnSave = view.findViewById(R.id.btnSaveTTrade);
        Button btnCancel = view.findViewById(R.id.btnCancelTTrade);
        setupTTradeSteppers(view, etPrice, etQty);

        etDate.setText(LocalDate.now().toString());
        etDate.setFocusable(false);
        etDate.setClickable(true);
        etDate.setOnClickListener(v -> {
            LocalDate initial;
            try {
                initial = LocalDate.parse(etDate.getText().toString().trim());
            } catch (Exception e) {
                initial = LocalDate.now();
            }
            new DatePickerDialog(requireContext(), (picker, year, month, day) ->
                    etDate.setText(String.format(Locale.CHINA, "%04d-%02d-%02d", year, month + 1, day)),
                    initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth()).show();
        });
        final String[] currentSide = {"buy"};
        final Runnable[] applySide = new Runnable[1];
        final String holdingQty = plan.positionQty > 0 ? String.valueOf(plan.positionQty) : "";
        final String lastTradeQty = plan.lastTradeQty > 0 ? String.valueOf(plan.lastTradeQty) : "";
        applySide[0] = () -> {
            if ("dividend".equals(currentSide[0])) {
                tvTitle.setText("添加股息红利");
                tvPriceLabel.setText("每股股息（元）");
                tvQtyLabel.setText("持股数量（股）");
                tvFeeLabel.setText("手续费（合计，默认0）");
                etPrice.setHint("如 0.5");
                etPrice.setText("");
                etQty.setText(holdingQty);
                etFee.setText("");
                tvHint.setText("股息红利按 每股股息×持股数量 计入已实现盈亏，不改变持仓");
                return;
            }
            boolean isBuy = "buy".equals(currentSide[0]);
            tvTitle.setText(isBuy ? "添加买入" : "添加卖出");
            tvPriceLabel.setText("成交价格");
            tvQtyLabel.setText("数量");
            tvFeeLabel.setText("手续费（合计，留空自动计算，含过户/印花）");
            etPrice.setHint("建议价");
            double hintPrice = isBuy ? plan.suggestBuy : plan.suggestSell;
            etPrice.setText(hintPrice > 0 ? trimNum(hintPrice) : "");
            String fallbackQty = isBuy
                    ? (plan.buyQty > 0 ? String.valueOf(plan.buyQty) : "")
                    : (plan.sellQty > 0 ? String.valueOf(plan.sellQty) : "");
            etQty.setText(lastTradeQty.isEmpty() ? fallbackQty : lastTradeQty);
            etFee.setText("");
            tvHint.setText("参考：买 ¥" + trimNum(plan.suggestBuy) + " · 卖 ¥" + trimNum(plan.suggestSell)
                    + " · 最近成交 ¥" + trimNum(plan.lastTradePrice));
        };
        rgSide.setOnCheckedChangeListener((group, checkedId) -> {
            currentSide[0] = checkedId == R.id.rbTradeSell ? "sell"
                    : checkedId == R.id.rbTradeDividend ? "dividend" : "buy";
            applySide[0].run();
        });
        rgSide.check(R.id.rbTradeBuy);
        applySide[0].run();

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSave.setOnClickListener(v -> {
            double price = parseDouble(etPrice.getText().toString());
            int qty = (int) parseDouble(etQty.getText().toString());
            if (price <= 0 || qty <= 0) {
                Toast.makeText(requireContext(), "请填写有效的价格和数量", Toast.LENGTH_SHORT).show();
                return;
            }
            TTradingTrade trade = new TTradingTrade();
            trade.side = currentSide[0];
            trade.tradeDate = etDate.getText().toString().trim();
            trade.price = price;
            trade.qty = qty;
            String feeText = etFee.getText().toString().trim();
            trade.fee = feeText.isEmpty() ? -1 : parseDouble(feeText);
            trade.note = etNote.getText().toString().trim();
            btnSave.setEnabled(false);
            executor.execute(() -> {
                try {
                    ApiResponse<TTradingPlanDetail> result = ApiService.createTTradingTrade(plan.id, trade);
                    handler.post(() -> {
                        btnSave.setEnabled(true);
                        if (result != null && result.isSuccess()) {
                            dialog.dismiss();
                            loadTTradingNotes();
                        } else {
                            Toast.makeText(requireContext(),
                                    result == null ? "保存失败" : result.getMessage(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (Exception e) {
                    handler.post(() -> {
                        btnSave.setEnabled(true);
                        Toast.makeText(requireContext(), "保存失败：" + e.getMessage(),
                                Toast.LENGTH_SHORT).show();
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

    private void setupTTradeSteppers(View view, EditText etPrice, EditText etQty) {
        View priceMinus = view.findViewById(R.id.tvTradePriceMinus);
        View pricePlus = view.findViewById(R.id.tvTradePricePlus);
        View qtyMinus = view.findViewById(R.id.tvTradeQtyMinus);
        View qtyPlus = view.findViewById(R.id.tvTradeQtyPlus);
        if (priceMinus != null) {
            priceMinus.setOnClickListener(v -> adjustDouble(etPrice, -0.01, true));
        }
        if (pricePlus != null) {
            pricePlus.setOnClickListener(v -> adjustDouble(etPrice, 0.01, true));
        }
        if (qtyMinus != null) {
            qtyMinus.setOnClickListener(v -> adjustDouble(etQty, -100, false));
        }
        if (qtyPlus != null) {
            qtyPlus.setOnClickListener(v -> adjustDouble(etQty, 100, false));
        }
        LinearLayout quick = view.findViewById(R.id.llTradeQtyQuick);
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
                chip.setOnClickListener(v -> etQty.setText(String.valueOf(preset)));
                quick.addView(chip);
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static void adjustDouble(EditText editText, double delta, boolean decimal) {
        double current = 0;
        String text = editText.getText() != null ? editText.getText().toString().trim() : "";
        try {
            if (!text.isEmpty()) {
                current = Double.parseDouble(text);
            }
        } catch (NumberFormatException ignored) {
        }
        double next = Math.max(0, current + delta);
        String value = decimal ? String.format(Locale.getDefault(), "%.2f", next)
                : String.valueOf((int) Math.round(next));
        editText.setText(value);
        editText.setSelection(editText.getText() != null ? editText.getText().length() : 0);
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

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
