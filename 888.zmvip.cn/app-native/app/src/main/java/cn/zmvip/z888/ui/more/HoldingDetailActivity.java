package cn.zmvip.z888.ui.more;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Holding;
import cn.zmvip.z888.utils.FormatUtils;

public class HoldingDetailActivity extends BaseActivity {

    private String stockCode = "";
    private Holding holding;
    private GestureDetector gestureDetector;
    private int swipeThreshold;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private LinearLayout llContent;
    private TextView tvEmpty;
    private TextView tvName;
    private TextView tvCode;
    private TextView tvMarketValue;
    private TextView tvProfit;
    private TextView tvShares;
    private TextView tvCost;
    private TextView tvPrice;
    private TextView tvCostAmount;
    private TextView tvPrevClose;
    private TextView tvChange;
    private LinearLayout llTrades;
    private TextView tvNoTrades;
    private ImageView ivPrev;
    private ImageView ivNext;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_holding_detail);
        stockCode = getIntent().getStringExtra("stock_code");
        swipeThreshold = (int) (80 * getResources().getDisplayMetrics().density);

        ImageView ivBack = findViewById(R.id.ivBack);
        if (ivBack != null) {
            ivBack.setOnClickListener(v -> finish());
        }
        llContent = findViewById(R.id.llHoldingContent);
        tvEmpty = findViewById(R.id.tvHoldingEmpty);
        tvName = findViewById(R.id.tvHoldingName);
        tvCode = findViewById(R.id.tvHoldingCode);
        tvMarketValue = findViewById(R.id.tvHoldingMarketValue);
        tvProfit = findViewById(R.id.tvHoldingProfit);
        tvShares = findViewById(R.id.tvHoldingShares);
        tvCost = findViewById(R.id.tvHoldingCost);
        tvPrice = findViewById(R.id.tvHoldingPrice);
        tvCostAmount = findViewById(R.id.tvHoldingCostAmount);
        tvPrevClose = findViewById(R.id.tvHoldingPrevClose);
        tvChange = findViewById(R.id.tvHoldingChange);
        llTrades = findViewById(R.id.llHoldingTrades);
        tvNoTrades = findViewById(R.id.tvHoldingNoTrades);
        ivPrev = findViewById(R.id.ivPrevHolding);
        ivNext = findViewById(R.id.ivNextHolding);

        if (ivPrev != null) {
            ivPrev.setOnClickListener(v -> HoldingNav.switchTo(this, stockCode, -1));
        }
        if (ivNext != null) {
            ivNext.setOnClickListener(v -> HoldingNav.switchTo(this, stockCode, 1));
        }

        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) {
                    return false;
                }
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > swipeThreshold) {
                    if (dx < 0) {
                        HoldingNav.switchTo(HoldingDetailActivity.this, stockCode, 1);
                    } else {
                        HoldingNav.switchTo(HoldingDetailActivity.this, stockCode, -1);
                    }
                    return true;
                }
                return false;
            }
        });

        holding = HoldingNav.byCode(stockCode);
        render();
        loadTrades();
    }

    private void render() {
        if (holding == null) {
            if (llContent != null) {
                llContent.setVisibility(View.GONE);
            }
            if (tvEmpty != null) {
                tvEmpty.setVisibility(View.VISIBLE);
            }
            return;
        }
        if (llContent != null) {
            llContent.setVisibility(View.VISIBLE);
        }
        if (tvEmpty != null) {
            tvEmpty.setVisibility(View.GONE);
        }
        String name = holding.getStockName();
        if (name == null || name.isEmpty()) {
            name = holding.getStockCode();
        }
        tvName.setText(name == null ? "" : name);
        tvCode.setText(holding.getStockCode() == null ? "" : holding.getStockCode());
        tvMarketValue.setText("¥" + FormatUtils.formatMoney(holding.getMarketValue()));
        tvProfit.setText("盈亏 " + FormatUtils.formatMoneyWithSign(holding.getProfit())
                + "（" + FormatUtils.formatPercentWithSign(holding.getProfitRatio()) + "）");
        tvProfit.setTextColor(FormatUtils.getColorByValue(holding.getProfit()));
        tvShares.setText(holding.getShares() + " 股");
        tvCost.setText("¥" + FormatUtils.formatMoney(holding.getCostPrice()));
        tvPrice.setText("¥" + FormatUtils.formatMoney(holding.getCurrentPrice()));
        tvCostAmount.setText("¥" + FormatUtils.formatMoney(holding.getCostPrice() * holding.getShares()));
        tvPrevClose.setText("¥" + FormatUtils.formatMoney(holding.getPrevClose()));
        double change = holding.getChangeAmount();
        if (change == 0 && holding.getPrevClose() > 0) {
            change = holding.getCurrentPrice() - holding.getPrevClose();
        }
        tvChange.setText(FormatUtils.formatMoneyWithSign(change));
        tvChange.setTextColor(FormatUtils.getColorByValue(change));

        setupArrows();
    }

    private void setupArrows() {
        boolean visible = HoldingNav.navigable(stockCode);
        if (ivPrev != null) {
            ivPrev.setVisibility(visible ? View.VISIBLE : View.GONE);
            ivPrev.setAlpha(HoldingNav.canGo(stockCode, -1) ? 1f : 0.25f);
        }
        if (ivNext != null) {
            ivNext.setVisibility(visible ? View.VISIBLE : View.GONE);
            ivNext.setAlpha(HoldingNav.canGo(stockCode, 1) ? 1f : 0.25f);
        }
    }

    private void loadTrades() {
        executor.execute(() -> {
            List<Map<String, Object>> rows = new ArrayList<>();
            try {
                ApiResponse<List<Map<String, Object>>> resp = ApiService.getStockTransactions();
                if (resp != null && resp.isSuccess() && resp.getData() != null) {
                    for (Map<String, Object> item : resp.getData()) {
                        if (sameStock(stringValue(item.get("stock_code")), stockCode)) {
                            rows.add(item);
                        }
                    }
                }
            } catch (Exception e) {
                android.util.Log.e("HoldingDetailActivity", "加载流水失败", e);
            }
            final List<Map<String, Object>> result = rows;
            handler.post(() -> renderTrades(result));
        });
    }

    private void renderTrades(List<Map<String, Object>> rows) {
        if (llTrades == null) {
            return;
        }
        llTrades.removeAllViews();
        if (rows == null || rows.isEmpty()) {
            if (tvNoTrades != null) {
                tvNoTrades.setVisibility(View.VISIBLE);
            }
            return;
        }
        if (tvNoTrades != null) {
            tvNoTrades.setVisibility(View.GONE);
        }
        int pad = (int) (8 * getResources().getDisplayMetrics().density);
        for (Map<String, Object> row : rows) {
            TextView text = new TextView(this);
            text.setPadding(0, pad, 0, pad);
            text.setTextSize(12);
            text.setTextColor(getColor(R.color.text_primary));
            String type = stringValue(row.get("trade_type"));
            StringBuilder content = new StringBuilder();
            content.append(stringValue(row.get("trade_date"))).append(" ").append(tradeTypeLabel(type))
                    .append(" ¥").append(trim(doubleValue(row.get("trade_price"))))
                    .append(" × ").append((int) doubleValue(row.get("shares")));
            double fee = doubleValue(row.get("commission"))
                    + doubleValue(row.get("stamp_duty"))
                    + doubleValue(row.get("transfer_fee"));
            if (fee > 0) {
                content.append(" · 费 ¥").append(trim(fee));
            }
            String notes = stringValue(row.get("notes"));
            if (!notes.trim().isEmpty()) {
                content.append("\n备注：").append(notes.trim());
            }
            text.setText(content.toString());
            llTrades.addView(text);
        }
    }

    private static boolean sameStock(String a, String b) {
        String x = a == null ? "" : a.trim().toUpperCase(Locale.ROOT);
        String y = b == null ? "" : b.trim().toUpperCase(Locale.ROOT);
        if (x.isEmpty() || y.isEmpty()) {
            return false;
        }
        return x.equals(y) || x.endsWith(y) || y.endsWith(x);
    }

    private static String tradeTypeLabel(String type) {
        if ("buy".equals(type)) return "买入";
        if ("sell".equals(type)) return "卖出";
        if ("dividend".equals(type)) return "股息红利";
        return type == null ? "" : type;
    }

    private static String stringValue(Object value) {
        return value instanceof String ? (String) value : "";
    }

    private static double doubleValue(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : 0;
    }

    private static String trim(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.000001) {
            return String.format(Locale.CHINA, "%.0f", value);
        }
        return String.format(Locale.CHINA, "%.2f", value);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (gestureDetector != null) {
            gestureDetector.onTouchEvent(ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
