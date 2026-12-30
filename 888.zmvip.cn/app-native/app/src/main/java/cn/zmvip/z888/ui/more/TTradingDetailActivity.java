package cn.zmvip.z888.ui.more;

import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.TTradingPlan;
import cn.zmvip.z888.model.TTradingPlanDetail;
import cn.zmvip.z888.model.TTradingTrade;

public class TTradingDetailActivity extends BaseActivity {

    private long planId;
    private TTradingPlan plan;
    private List<TTradingTrade> trades = new ArrayList<>();
    private ExecutorService executor;
    private Handler handler;

    private TextView tvLoading;
    private LinearLayout llContent;
    private TextView tvStock;
    private TextView tvCode;
    private TextView tvStatus;
    private TextView tvProfit;
    private TextView tvBasic;
    private TextView tvFees;
    private TextView tvMarketValue;
    private TextView tvShares;
    private TextView tvCost;
    private TextView tvPrice;
    private TextView tvCostAmount;
    private TextView tvRealized;
    private TextView tvUnrealized;
    private TextView tvSuggestTitle;
    private TextView tvSell2;
    private TextView tvSell1;
    private TextView tvLast;
    private TextView tvBuy1;
    private TextView tvBuy2;
    private TextView tvNote;
    private LinearLayout llTrades;
    private TextView tvNoTrades;
    private LinearLayout llBuyLots;
    private LinearLayout llSellTrades;
    private TextView tvPositionEmpty;
    private TextView tvRecentBuyTitle;
    private TextView tvRecentBuy;
    private TextView tvRecentSellTitle;
    private TextView tvRecentSell;
    private ImageView ivPrevHolding;
    private ImageView ivNextHolding;
    private GestureDetector gestureDetector;
    private String currentCode = "";
    private int swipeThreshold;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ttrading_detail);
        planId = getIntent().getLongExtra("plan_id", 0);
        String extraCode = getIntent().getStringExtra("stock_code");
        currentCode = extraCode == null ? "" : extraCode;
        swipeThreshold = (int) (80 * getResources().getDisplayMetrics().density);
        executor = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());
        initViews();
        setupSwipe();
        loadDetail();
    }

    private void setupSwipe() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null || currentCode.isEmpty()) {
                    return false;
                }
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > swipeThreshold) {
                    if (dx < 0) {
                        HoldingNav.switchTo(TTradingDetailActivity.this, currentCode, 1);
                    } else {
                        HoldingNav.switchTo(TTradingDetailActivity.this, currentCode, -1);
                    }
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (gestureDetector != null) {
            gestureDetector.onTouchEvent(ev);
        }
        return super.dispatchTouchEvent(ev);
    }

    private void initViews() {
        ImageView ivBack = findViewById(R.id.ivBack);
        tvLoading = findViewById(R.id.tvDetailLoading);
        llContent = findViewById(R.id.llDetailContent);
        tvStock = findViewById(R.id.tvDetailStock);
        tvCode = findViewById(R.id.tvDetailCode);
        tvStatus = findViewById(R.id.tvDetailStatus);
        tvProfit = findViewById(R.id.tvDetailProfit);
        tvBasic = findViewById(R.id.tvDetailBasic);
        tvFees = findViewById(R.id.tvDetailFees);
        tvMarketValue = findViewById(R.id.tvDetailMarketValue);
        tvShares = findViewById(R.id.tvDetailShares);
        tvCost = findViewById(R.id.tvDetailCost);
        tvPrice = findViewById(R.id.tvDetailPrice);
        tvCostAmount = findViewById(R.id.tvDetailCostAmount);
        tvRealized = findViewById(R.id.tvDetailRealized);
        tvUnrealized = findViewById(R.id.tvDetailUnrealized);
        tvSuggestTitle = findViewById(R.id.tvDetailSuggestTitle);
        tvSell2 = findViewById(R.id.tvDetailSell2);
        tvSell1 = findViewById(R.id.tvDetailSell1);
        tvLast = findViewById(R.id.tvDetailLast);
        tvBuy1 = findViewById(R.id.tvDetailBuy1);
        tvBuy2 = findViewById(R.id.tvDetailBuy2);
        tvNote = findViewById(R.id.tvDetailNote);
        llTrades = findViewById(R.id.llDetailTrades);
        tvNoTrades = findViewById(R.id.tvDetailNoTrades);
        llBuyLots = findViewById(R.id.llBuyLots);
        llSellTrades = findViewById(R.id.llSellTrades);
        tvPositionEmpty = findViewById(R.id.tvPositionEmpty);
        tvRecentBuyTitle = findViewById(R.id.tvRecentBuyTitle);
        tvRecentBuy = findViewById(R.id.tvRecentBuy);
        tvRecentSellTitle = findViewById(R.id.tvRecentSellTitle);
        tvRecentSell = findViewById(R.id.tvRecentSell);
        ImageView ivMore = findViewById(R.id.ivDetailMore);
        ivPrevHolding = findViewById(R.id.ivPrevHolding);
        ivNextHolding = findViewById(R.id.ivNextHolding);

        ivBack.setOnClickListener(v -> finish());
        if (ivMore != null) {
            ivMore.setOnClickListener(this::showMoreMenu);
        }
        if (ivPrevHolding != null) {
            ivPrevHolding.setOnClickListener(v -> HoldingNav.switchTo(this, currentCode, -1));
        }
        if (ivNextHolding != null) {
            ivNextHolding.setOnClickListener(v -> HoldingNav.switchTo(this, currentCode, 1));
        }
    }

    private void setupHoldingArrows() {
        if (currentCode == null || currentCode.isEmpty()) {
            return;
        }
        boolean visible = HoldingNav.navigable(currentCode);
        if (ivPrevHolding != null) {
            ivPrevHolding.setVisibility(visible ? View.VISIBLE : View.GONE);
            ivPrevHolding.setAlpha(HoldingNav.canGo(currentCode, -1) ? 1f : 0.25f);
        }
        if (ivNextHolding != null) {
            ivNextHolding.setVisibility(visible ? View.VISIBLE : View.GONE);
            ivNextHolding.setAlpha(HoldingNav.canGo(currentCode, 1) ? 1f : 0.25f);
        }
    }

    private void showMoreMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "编辑");
        popup.getMenu().add(0, 2, 1, "删除计划");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                if (plan != null) {
                    TTradingPlanFormDialog.show(this, executor, handler, plan, this::loadDetail);
                }
                return true;
            }
            if (item.getItemId() == 2) {
                confirmDeletePlan();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void loadDetail() {
        if (plan == null) {
            tvLoading.setVisibility(View.VISIBLE);
            llContent.setVisibility(View.GONE);
        }
        executor.execute(() -> {
            try {
                ApiResponse<TTradingPlanDetail> response = ApiService.getTTradingPlan(planId);
                handler.post(() -> {
                    if (response != null && response.isSuccess() && response.getData() != null) {
                        applyDetail(response.getData());
                    } else {
                        tvLoading.setVisibility(View.GONE);
                        Toast.makeText(this, response == null ? "读取详情失败" : response.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                handler.post(() -> {
                    tvLoading.setVisibility(View.GONE);
                    Toast.makeText(this, "读取详情失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void applyDetail(TTradingPlanDetail detail) {
        if (detail.plan != null) {
            plan = detail.plan;
        }
        trades = detail.trades == null ? new ArrayList<>() : new ArrayList<>(detail.trades);
        trades.sort((a, b) -> {
            int byDate = b.tradeDate == null ? 0 : b.tradeDate.compareTo(a.tradeDate == null ? "" : a.tradeDate);
            return byDate != 0 ? byDate : Long.compare(b.id, a.id);
        });
        render();
    }

    private void render() {
        if (plan == null) return;
        tvLoading.setVisibility(View.GONE);
        llContent.setVisibility(View.VISIBLE);
        if (plan.stockCode != null && !plan.stockCode.isEmpty()) {
            currentCode = plan.stockCode;
        }
        setupHoldingArrows();
        String title = plan.stockName == null || plan.stockName.isEmpty() ? plan.stockCode : plan.stockName;
        tvStock.setText(title == null ? "" : title);
        tvCode.setText(plan.stockCode == null ? "" : plan.stockCode);
        tvStatus.setText(plan.status == 0 ? "已结束" : "进行中");
        tvStatus.setTextColor(plan.status == 0 ? getColor(R.color.text_secondary) : getColor(R.color.primary));
        tvMarketValue.setText("¥" + trim(plan.positionQty * plan.currentPrice));
        tvProfit.setText("盈亏 " + signed(plan.totalProfit));
        tvProfit.setTextColor(plan.totalProfit > 0 ? getColor(R.color.profit_positive)
                : plan.totalProfit < 0 ? getColor(R.color.profit_negative) : getColor(R.color.profit_zero));
        tvShares.setText(plan.positionQty + " 股");
        tvCost.setText("¥" + trim(plan.avgCost));
        tvPrice.setText("¥" + trim(plan.currentPrice));
        tvCostAmount.setText("¥" + trim(plan.avgCost * plan.positionQty));
        tvRealized.setText(signed(plan.realizedProfit));
        tvRealized.setTextColor(plan.realizedProfit > 0 ? getColor(R.color.profit_positive)
                : plan.realizedProfit < 0 ? getColor(R.color.profit_negative) : getColor(R.color.text_primary));
        tvUnrealized.setText(signed(plan.unrealizedProfit));
        tvUnrealized.setTextColor(plan.unrealizedProfit > 0 ? getColor(R.color.profit_positive)
                : plan.unrealizedProfit < 0 ? getColor(R.color.profit_negative) : getColor(R.color.text_primary));
        String mode = "grid".equals(plan.suggestMode) ? "固定价网格" : "方向模式";
        tvBasic.setText(String.format(Locale.CHINA, "开始日期 %s · 比例 %s%% · %s",
                plan.startDate == null ? "" : plan.startDate, trim(plan.ratio), mode));
        tvFees.setText(String.format(Locale.CHINA, "佣金 %s（最低 ¥%s） · 印花税 %s%%（仅卖出） · 过户费 %s%%（双向）",
                formatCommission(plan.feeRate), trim(plan.minFee), trim(plan.stampDutyRate), trim(plan.transferFeeRate)));
        renderSuggest();
        renderPositionBoard();
        if (plan.note == null || plan.note.trim().isEmpty()) {
            tvNote.setVisibility(View.GONE);
        } else {
            tvNote.setVisibility(View.VISIBLE);
            tvNote.setText("备注：" + plan.note.trim());
        }
        renderTrades();
    }

    private void renderSuggest() {
        if (plan == null) return;
        if (tvSuggestTitle != null) {
            tvSuggestTitle.setText("下次建议");
        }
        double ratio = plan.ratio / 100.0;
        double buy1 = plan.suggestBuy;
        double sell1 = plan.suggestSell;
        double buy2 = 0;
        double sell2 = 0;
        if (ratio > 0 && ratio < 10) {
            boolean grid = "grid".equals(plan.suggestMode);
            buy2 = buy1 > 0 ? (grid ? buy1 / (1 + ratio) : buy1 * (1 - ratio)) : 0;
            sell2 = sell1 > 0 ? (grid ? sell1 * (1 + ratio) : sell1 * (1 + ratio)) : 0;
        }
        bindSuggestRow(tvSell2, "卖2", sell2, R.color.profit_negative, "卖出");
        bindSuggestRow(tvSell1, "卖1", sell1, R.color.profit_negative, "卖出");
        bindSuggestLast(tvLast, plan.lastTradePrice, plan.lastTradeSide);
        bindSuggestRow(tvBuy1, "买1", buy1, R.color.profit_positive, "买入");
        bindSuggestRow(tvBuy2, "买2", buy2, R.color.profit_positive, "买入");
    }

    private void bindSuggestRow(TextView view, String label, double price, int colorRes, String side) {
        if (view == null) return;
        if (price <= 0) {
            view.setVisibility(View.GONE);
            return;
        }
        view.setVisibility(View.VISIBLE);
        String text = label + "  ¥" + trim(price) + "（" + side + "）";
        SpannableString span = new SpannableString(text);
        int end = label.length();
        span.setSpan(new ForegroundColorSpan(getColor(colorRes)), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(span);
    }

    private void bindSuggestLast(TextView view, double price, String side) {
        if (view == null) return;
        String datePart = shortDate(plan.lastTradeDate);
        String label = datePart.isEmpty() ? "最近成交" : "最近成交 " + datePart;
        String sideLabel = tradeSideLabel(side);
        String suffix = sideLabel.isEmpty() ? "" : "（" + sideLabel + "）";
        String text = "--  " + label + "  ¥" + trim(price) + suffix + "  --";
        SpannableString span = new SpannableString(text);
        span.setSpan(new ForegroundColorSpan(getColor(R.color.orange)), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new StyleSpan(Typeface.BOLD), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        view.setText(span);
    }

    private static String shortDate(String value) {
        if (value == null || value.isEmpty()) return "";
        return value.length() >= 10 ? value.substring(5, 10) : value;
    }

    private void renderPositionBoard() {
        if (llBuyLots == null) return;
        llBuyLots.removeAllViews();
        llSellTrades.removeAllViews();
        TreeMap<Long, Integer> lots = new TreeMap<>();
        TTradingTrade lastBuy = null;
        TTradingTrade lastSell = null;
        List<TTradingTrade> ordered = new ArrayList<>(trades == null ? new ArrayList<>() : trades);
        ordered.sort((a, b) -> {
            int byDate = (a.tradeDate == null ? "" : a.tradeDate)
                    .compareTo(b.tradeDate == null ? "" : b.tradeDate);
            return byDate != 0 ? byDate : Long.compare(a.id, b.id);
        });
        for (TTradingTrade trade : ordered) {
            if (trade == null) continue;
            long cents = Math.round(trade.price * 100);
            if ("buy".equals(trade.side)) {
                lastBuy = trade;
                if (trade.qty > 0) {
                    lots.merge(cents, trade.qty, Integer::sum);
                }
            } else if ("sell".equals(trade.side)) {
                lastSell = trade;
                int remaining = trade.qty;
                while (remaining > 0 && !lots.isEmpty()) {
                    Map.Entry<Long, Integer> first = lots.firstEntry();
                    int take = Math.min(remaining, first.getValue());
                    int left = first.getValue() - take;
                    remaining -= take;
                    if (left <= 0) {
                        lots.remove(first.getKey());
                    } else {
                        lots.put(first.getKey(), left);
                    }
                }
            }
        }
        bindRecent(tvRecentBuyTitle, tvRecentBuy, "最近买入", lastBuy);
        bindRecent(tvRecentSellTitle, tvRecentSell, "最近卖出", lastSell);
        if (lots.isEmpty()) {
            addBoardLine(llBuyLots, "暂无持仓", R.color.text_secondary, false);
            addBoardLine(llSellTrades, "暂无建议", R.color.text_secondary, false);
        } else {
            for (Map.Entry<Long, Integer> entry : lots.entrySet()) {
                double buyPrice = entry.getKey() / 100.0;
                addBoardLine(llBuyLots,
                        "￥" + trim(buyPrice) + "  " + entry.getValue() + "股",
                        R.color.text_primary, true);
                addBoardLine(llSellTrades,
                        "￥" + trim(sellSuggestionPrice(buyPrice)) + "  " + entry.getValue() + "股",
                        R.color.text_primary, false);
            }
        }
        if (tvPositionEmpty != null) {
            tvPositionEmpty.setVisibility(View.GONE);
        }
    }

    private void bindRecent(TextView titleView, TextView valueView, String label, TTradingTrade trade) {
        if (titleView != null) {
            String date = trade == null ? "" : shortDate(trade.tradeDate);
            titleView.setText(date.isEmpty() ? label + "  --" : label + "  " + date);
        }
        if (valueView != null) {
            if (trade == null) {
                valueView.setText("--");
            } else {
                valueView.setText("￥" + trim(trade.price) + "  " + trade.qty + "股");
            }
        }
    }

    private double sellSuggestionPrice(double buyPrice) {
        double ratio = plan == null ? 0 : plan.ratio / 100.0;
        if (ratio <= 0 || ratio >= 10 || buyPrice <= 0) {
            return buyPrice;
        }
        double step = 1 + ratio;
        if (plan != null && "grid".equals(plan.suggestMode) && plan.basePrice > 0) {
            double k = Math.round(Math.log(buyPrice / plan.basePrice) / Math.log(step));
            double center = plan.basePrice * Math.pow(step, k);
            return Math.round(center * step * 100.0) / 100.0;
        }
        return Math.round(buyPrice * step * 100.0) / 100.0;
    }

    private void addBoardLine(LinearLayout parent, String text, int colorRes, boolean bold) {
        if (parent == null) return;
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(12);
        view.setTextColor(getColor(colorRes));
        if (bold) {
            view.setTypeface(null, Typeface.BOLD);
        }
        int pad = (int) (4 * getResources().getDisplayMetrics().density);
        view.setPadding(0, pad, 0, pad);
        parent.addView(view);
    }

    private void renderTrades() {
        llTrades.removeAllViews();
        if (trades == null || trades.isEmpty()) {
            tvNoTrades.setVisibility(View.VISIBLE);
            return;
        }
        tvNoTrades.setVisibility(View.GONE);
        int pad = (int) (getResources().getDisplayMetrics().density * 8);
        for (TTradingTrade trade : trades) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, pad, 0, pad);

            TextView text = new TextView(this);
            text.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            StringBuilder content = new StringBuilder();
            content.append(trade.tradeDate).append(" ").append(tradeSideLabel(trade.side))
                    .append(" ¥").append(trim(trade.price)).append(" × ").append(trade.qty)
                    .append(" · 费 ¥").append(trim(trade.fee));
            if (trade.commission > 0 || trade.stampDuty > 0 || trade.transferFee > 0) {
                content.append("\n佣 ¥").append(trim(trade.commission))
                        .append(" · 过 ¥").append(trim(trade.transferFee))
                        .append(" · 印 ¥").append(trim(trade.stampDuty));
            }
            content.append(" · 盈亏 ¥").append(signed(trade.realizedProfit));
            if (trade.note != null && !trade.note.trim().isEmpty()) {
                content.append("\n备注：").append(trade.note.trim());
            }
            text.setText(content.toString());
            text.setTextSize(12);
            text.setTextColor(getColor(R.color.text_primary));

            TextView del = new TextView(this);
            del.setText("删除");
            del.setTextSize(12);
            del.setTextColor(getColor(R.color.btn_danger));
            del.setPadding(pad * 2, pad, pad, pad);
            del.setOnClickListener(v -> confirmDeleteTrade(trade));

            row.addView(text);
            row.addView(del);
            llTrades.addView(row);
        }
    }

    private interface PasswordCallback {
        void onConfirmed(String password);
    }

    private void confirmWithTradePassword(String title, String message, PasswordCallback callback) {
        EditText pwd = new EditText(this);
        pwd.setHint("请输入交易密码");
        pwd.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(pwd, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = pwd.getText().toString().trim();
            if (password.isEmpty()) {
                Toast.makeText(this, "请输入交易密码", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            callback.onConfirmed(password);
        }));
        dialog.show();
    }

    private void confirmDeleteTrade(TTradingTrade trade) {
        confirmWithTradePassword("删除做T流水", "确定删除这条流水？请输入交易密码。", password -> executor.execute(() -> {
            try {
                ApiResponse<TTradingPlanDetail> result = ApiService.deleteTTradingTrade(trade.id, password);
                handler.post(() -> {
                    if (result != null && result.isSuccess() && result.getData() != null) {
                        applyDetail(result.getData());
                        Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, result == null ? "删除失败" : result.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                handler.post(() -> Toast.makeText(this, "删除失败：" + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }));
    }

    private void confirmDeletePlan() {
        confirmWithTradePassword("删除做T计划", "确定删除该计划及全部流水？请输入交易密码。", password -> executor.execute(() -> {
            try {
                ApiResponse<Object> result = ApiService.deleteTTradingPlan(planId, password);
                handler.post(() -> {
                    if (result != null && result.isSuccess()) {
                        Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show();
                        finish();
                    } else {
                        Toast.makeText(this, result == null ? "删除失败" : result.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                handler.post(() -> Toast.makeText(this, "删除失败：" + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }));
    }

    private static String tradeSideLabel(String side) {
        if ("buy".equals(side)) return "买入";
        if ("sell".equals(side)) return "卖出";
        if ("dividend".equals(side)) return "股息红利";
        if ("bonus".equals(side)) return "送转股";
        return side == null ? "" : side;
    }

    private static String formatCommission(double feeRate) {
        return String.format(Locale.CHINA, "万%.3f", feeRate * 100);
    }

    private static String trim(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.000001) {
            return String.format(Locale.CHINA, "%.0f", value);
        }
        return String.format(Locale.CHINA, "%.2f", value);
    }

    private static String signed(double value) {
        return String.format(Locale.CHINA, "%s%.2f", value >= 0 ? "+" : "", value);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
