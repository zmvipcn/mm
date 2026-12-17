package cn.zmvip.z888.ui.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.Holding;
import cn.zmvip.z888.model.TTradingPlan;
import cn.zmvip.z888.model.TTradingPlansResult;
import cn.zmvip.z888.ui.adapter.HoldingAdapter;
import cn.zmvip.z888.ui.more.TTradingDetailActivity;
import cn.zmvip.z888.utils.FormatUtils;

public class HomeHoldingsFragment extends Fragment {

    private static volatile boolean dirty;

    public static void notifyHoldingsChanged() {
        dirty = true;
    }

    private TextView tvMarketValue;
    private TextView tvProfit;
    private TextView tvCount;
    private TextView tvEmpty;
    private RecyclerView rvHoldings;

    private HoldingAdapter adapter;
    private ExecutorService executor;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home_holdings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tvMarketValue = view.findViewById(R.id.tvHoldingMarketValue);
        tvProfit = view.findViewById(R.id.tvHoldingProfit);
        tvCount = view.findViewById(R.id.tvHoldingCount);
        tvEmpty = view.findViewById(R.id.tvHoldingEmpty);
        rvHoldings = view.findViewById(R.id.rvHoldings);

        executor = Executors.newSingleThreadExecutor();
        adapter = new HoldingAdapter();
        adapter.setOnItemClickListener(holding -> {
            if (holding.getPlanId() > 0) {
                Intent intent = new Intent(requireContext(), TTradingDetailActivity.class);
                intent.putExtra("plan_id", holding.getPlanId());
                startActivity(intent);
            }
        });
        rvHoldings.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvHoldings.setAdapter(adapter);

        loadData();
    }

    @Override
    public void onStart() {
        super.onStart();
        if (dirty && executor != null) {
            loadData();
        }
    }

    public void refreshData() {
        loadData();
    }

    private void loadData() {
        if (tvMarketValue == null || !isAdded()) {
            return;
        }
        if (executor == null) {
            executor = Executors.newSingleThreadExecutor();
        }
        executor.execute(() -> {
            try {
                List<Holding> merged = new ArrayList<>();
                Map<String, Holding> byCode = new HashMap<>();

                ApiResponse<List<Map<String, Object>>> stockResp = ApiService.getHoldings();
                if (stockResp != null && stockResp.isSuccess() && stockResp.getData() != null) {
                    for (Map<String, Object> item : stockResp.getData()) {
                        Holding holding = fromStockRow(item);
                        merged.add(holding);
                        byCode.put(normalizeCode(holding.getStockCode()), holding);
                    }
                }

                ApiResponse<TTradingPlansResult> tResp = ApiService.getTTradingPlans(null, "1");
                if (tResp != null && tResp.isSuccess() && tResp.getData() != null
                        && tResp.getData().plans != null) {
                    for (TTradingPlan plan : tResp.getData().plans) {
                        String code = normalizeCode(plan.stockCode);
                        Holding exist = byCode.get(code);
                        if (exist != null) {
                            exist.setSource(exist.getSource().isEmpty() ? "做T" : exist.getSource() + "·做T");
                            exist.setPlanId(plan.id);
                            continue;
                        }
                        Holding holding = fromTPlan(plan);
                        merged.add(holding);
                        byCode.put(code, holding);
                    }
                }

                merged.sort((a, b) -> Double.compare(b.getMarketValue(), a.getMarketValue()));

                double marketValue = 0;
                double profit = 0;
                for (Holding holding : merged) {
                    marketValue += holding.getMarketValue();
                    profit += holding.getProfit();
                }
                final double totalMarketValue = marketValue;
                final double totalProfit = profit;
                final List<Holding> result = merged;

                if (!isAdded()) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    dirty = false;
                    adapter.setData(result);
                    tvEmpty.setVisibility(result.isEmpty() ? View.VISIBLE : View.GONE);
                    tvMarketValue.setText("¥" + FormatUtils.formatMoney(totalMarketValue));
                    tvProfit.setText(FormatUtils.formatMoneyWithSign(totalProfit));
                    tvProfit.setTextColor(FormatUtils.getColorByValue(totalProfit));
                    tvCount.setText(String.valueOf(result.size()));
                });
            } catch (Exception e) {
                android.util.Log.e("HomeHoldingsFragment", "加载持仓失败", e);
            }
        });
    }

    private Holding fromStockRow(Map<String, Object> item) {
        Holding holding = new Holding();
        holding.setId(intValue(item.get("id")));
        String code = stringValue(item.get("stock_code"));
        String name = stringValue(item.get("stock_name"));
        holding.setStockCode(code);
        holding.setStockName(name.isEmpty() ? code : name);
        holding.setShares(intValue(item.get("total_shares")));
        holding.setCostPrice(doubleValue(item.get("avg_cost")));
        double currentPrice = doubleValue(item.get("current_price"));
        int shares = holding.getShares();
        double marketValue = doubleValue(item.get("market_value"));
        if (marketValue == 0 && shares > 0) {
            marketValue = shares * currentPrice;
        }
        double profit = doubleValue(item.get("profit"));
        if (profit == 0 && marketValue > 0 && holding.getCostPrice() > 0) {
            profit = marketValue - holding.getCostPrice() * shares;
        }
        holding.setCurrentPrice(currentPrice);
        holding.setMarketValue(marketValue);
        holding.setProfit(profit);
        holding.setProfitRatio(doubleValue(item.get("profit_percent")));
        return holding;
    }

    private Holding fromTPlan(TTradingPlan plan) {
        Holding holding = new Holding();
        holding.setId((int) plan.id);
        holding.setPlanId(plan.id);
        holding.setStockCode(stringValue(plan.stockCode));
        holding.setStockName(plan.stockName == null || plan.stockName.isEmpty()
                ? plan.stockCode : plan.stockName);
        holding.setShares(plan.positionQty);
        holding.setCostPrice(plan.avgCost);
        holding.setCurrentPrice(plan.currentPrice);
        double marketValue = plan.positionQty * plan.currentPrice;
        holding.setMarketValue(marketValue);
        holding.setProfit(plan.totalProfit);
        double cost = plan.avgCost * plan.positionQty;
        holding.setProfitRatio(cost > 0 ? plan.totalProfit / cost * 100 : 0);
        holding.setSource("做T");
        return holding;
    }

    private String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private String stringValue(Object value) {
        return value instanceof String ? (String) value : "";
    }

    private int intValue(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private double doubleValue(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : 0;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (executor != null) {
            executor.shutdown();
            executor = null;
        }
    }
}
