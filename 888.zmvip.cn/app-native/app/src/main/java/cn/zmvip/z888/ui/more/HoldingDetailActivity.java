package cn.zmvip.z888.ui.more;

import android.os.Bundle;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

import cn.zmvip.z888.BaseActivity;
import cn.zmvip.z888.R;
import cn.zmvip.z888.model.Holding;
import cn.zmvip.z888.utils.FormatUtils;

public class HoldingDetailActivity extends BaseActivity {

    private String stockCode = "";
    private Holding holding;
    private GestureDetector gestureDetector;
    private int swipeThreshold;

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
    private TextView tvChange;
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
        tvChange = findViewById(R.id.tvHoldingChange);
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
        tvShares.setText("持股      " + holding.getShares() + " 股");
        tvCost.setText("成本价    ¥" + FormatUtils.formatMoney(holding.getCostPrice()));
        tvPrice.setText("现价      ¥" + FormatUtils.formatMoney(holding.getCurrentPrice()));
        tvCostAmount.setText("成本金额  ¥"
                + FormatUtils.formatMoney(holding.getCostPrice() * holding.getShares()));
        double change = holding.getChangeAmount();
        if (change == 0 && holding.getPrevClose() > 0) {
            change = holding.getCurrentPrice() - holding.getPrevClose();
        }
        tvChange.setText(String.format(Locale.CHINA, "昨收 ¥%s   今涨跌 %s",
                FormatUtils.formatMoney(holding.getPrevClose()),
                FormatUtils.formatMoneyWithSign(change)));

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

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (gestureDetector != null) {
            gestureDetector.onTouchEvent(ev);
        }
        return super.dispatchTouchEvent(ev);
    }
}
