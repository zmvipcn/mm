package cn.zmvip.z888.ui.home;

import android.app.AlertDialog;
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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
import cn.zmvip.z888.ui.more.HoldingNav;
import cn.zmvip.z888.utils.FormatUtils;

public class HomeHoldingsFragment extends Fragment {

    private static volatile boolean dirty;

    public static void notifyHoldingsChanged() {
        dirty = true;
    }

    private TextView tvMarketValue;
    private TextView tvProfit;
    private TextView tvCount;
    private TextView tvTodayProfit;
    private TextView tvHoldingDate;
    private TextView tvTotalAsset;
    private TextView tvAvailable;
    private TextView tvEmpty;
    private volatile double lastAvailableCash = 0;
    private RecyclerView rvHoldings;
    private TextView tvSort;

    private HoldingAdapter adapter;
    private ExecutorService executor;

    private static volatile String sortMode = "default";
    private List<Holding> allHoldings = new ArrayList<>();
    private Map<String, String> lastTradeDates = new HashMap<>();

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
        tvTodayProfit = view.findViewById(R.id.tvHoldingTodayProfit);
        tvHoldingDate = view.findViewById(R.id.tvHoldingDate);
        tvTotalAsset = view.findViewById(R.id.tvHoldingTotalAsset);
        tvAvailable = view.findViewById(R.id.tvHoldingAvailable);
        tvEmpty = view.findViewById(R.id.tvHoldingEmpty);
        rvHoldings = view.findViewById(R.id.rvHoldings);
        tvSort = view.findViewById(R.id.tvHoldingSort);
        tvSort.setText("排序：" + sortLabel(sortMode) + " ▾");
        tvSort.setOnClickListener(v -> showSortDialog());

        executor = Executors.newSingleThreadExecutor();
        adapter = new HoldingAdapter();
        adapter.setOnItemClickListener(holding ->
                startActivity(HoldingNav.detailIntent(requireContext(), holding)));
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

    @SuppressWarnings("unchecked")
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
                Map<String, String> tradeDates = new HashMap<>();

                ApiResponse<List<Map<String, Object>>> stockResp = ApiService.getHoldings();
                if (stockResp != null && stockResp.isSuccess() && stockResp.getData() != null) {
                    for (Map<String, Object> item : stockResp.getData()) {
                        Holding holding = fromStockRow(item);
                        merged.add(holding);
                        byCode.put(normalizeCode(holding.getStockCode()), holding);
                    }
                }

                // 统计口径：同一代码若存在做T计划，以做T计划持仓为准（列表与做T详情一致）；
                // 其余普通持仓照常计入。统计在合并完做T计划后统一按 merged 累加。
                double calcMarketValue = 0;
                double calcProfit = 0;

                ApiResponse<TTradingPlansResult> tResp = ApiService.getTTradingPlans(null, "1");
                if (tResp != null && tResp.isSuccess() && tResp.getData() != null
                        && tResp.getData().plans != null) {
                    for (TTradingPlan plan : tResp.getData().plans) {
                        String code = normalizeCode(plan.stockCode);
                        if (!code.isEmpty() && plan.lastTradeDate != null
                                && !plan.lastTradeDate.isEmpty()) {
                            putLatestDate(tradeDates, code, plan.lastTradeDate);
                        }
                        Holding exist = byCode.get(code);
                        if (exist != null) {
                            // 列表展示统一为做T计划数据（数量/成本/市值/盈亏与做T详情一致）；
                            // 总资产等统计已在上方按普通持仓口径累计，不受展示替换影响。
                            Holding holding = fromTPlan(plan);
                            String src = exist.getSource();
                            holding.setSource(src == null || src.isEmpty() ? "做T" : src + "·做T");
                            if ((holding.getStockName() == null || holding.getStockName().isEmpty())
                                    && exist.getStockName() != null) {
                                holding.setStockName(exist.getStockName());
                            }
                            int idx = merged.indexOf(exist);
                            if (idx >= 0) {
                                merged.set(idx, holding);
                            }
                            byCode.put(code, holding);
                            continue;
                        }
                        Holding holding = fromTPlan(plan);
                        merged.add(holding);
                        byCode.put(code, holding);
                    }
                }

                // 合并完成后统一累加统计：重叠代码已替换为做T计划数据，普通持仓不重复计入。
                for (Holding holding : merged) {
                    calcMarketValue += holding.getMarketValue();
                    calcProfit += holding.getProfit();
                }

                ApiResponse<List<Map<String, Object>>> txAll = ApiService.getStockTransactions();
                if (txAll != null && txAll.isSuccess() && txAll.getData() != null) {
                    for (Map<String, Object> trade : txAll.getData()) {
                        putLatestDate(tradeDates,
                                normalizeCode(stringValue(trade.get("stock_code"))),
                                stringValue(trade.get("trade_date")));
                    }
                }
                lastTradeDates = tradeDates;

                merged.sort(defaultComparator());

                double marketValue = calcMarketValue;
                double profit = calcProfit;

                ZoneId zone = ZoneId.of("Asia/Shanghai");
                LocalDate todayDate = LocalDate.now(zone);
                String today = todayDate.toString();
                boolean weekend = todayDate.getDayOfWeek() == DayOfWeek.SATURDAY
                        || todayDate.getDayOfWeek() == DayOfWeek.SUNDAY;
                boolean beforeEight = LocalTime.now(zone).isBefore(LocalTime.of(8, 0));

                // 当日盈亏 = 持仓当前总资产(实时市值+实时可用资金) - 上一交易日资产管理的总资产
                double liveCash = fetchAvailableCash();
                double latestRecordedCash = -1;
                double prevTotalAsset = 0;
                String prevRecordDate = "";
                double prevRecordDailyProfit = 0;
                boolean prevRecordFound = false;
                ApiResponse<Map<String, Object>> assetResp = ApiService.getAssets(1);
                if (assetResp != null && assetResp.isSuccess() && assetResp.getData() != null) {
                    Object listRaw = assetResp.getData().get("list");
                    if (listRaw instanceof List) {
                        for (Object item : (List<?>) listRaw) {
                            if (!(item instanceof Map)) {
                                continue;
                            }
                            Map<String, Object> row = (Map<String, Object>) item;
                            if (latestRecordedCash < 0) {
                                latestRecordedCash = doubleValue(row.get("cash"));
                            }
                            String date = stringValue(row.get("assetDate"));
                            if (!date.isEmpty() && date.compareTo(today) < 0) {
                                prevTotalAsset = doubleValue(row.get("totalAsset"));
                                prevRecordDate = date;
                                prevRecordDailyProfit = doubleValue(row.get("dailyProfit"));
                                prevRecordFound = true;
                                break;
                            }
                        }
                    }
                }
                if (liveCash < 0) {
                    liveCash = latestRecordedCash > 0 ? latestRecordedCash : 0;
                }
                lastAvailableCash = liveCash;
                double totalAsset = marketValue + liveCash;
                double todayProfit;
                String displayDate = today;
                if ((weekend || beforeEight) && prevRecordFound) {
                    // 交易日 8 点前、或非交易日：仍显示上一交易日的数据
                    todayProfit = prevRecordDailyProfit;
                    displayDate = prevRecordDate;
                } else if (prevTotalAsset > 0) {
                    todayProfit = totalAsset - prevTotalAsset;
                } else {
                    // 无上一交易日记录（首日）时沿用按当日行情/成交估算的旧口径
                    List<Map<String, Object>> todayTrades = new ArrayList<>();
                    ApiResponse<List<Map<String, Object>>> txResp = ApiService.getStockTransactions();
                    if (txResp != null && txResp.isSuccess() && txResp.getData() != null) {
                        for (Map<String, Object> trade : txResp.getData()) {
                            if (today.equals(stringValue(trade.get("trade_date")))) {
                                todayTrades.add(trade);
                            }
                        }
                    }
                    todayProfit = calcTodayProfit(byCode, todayTrades);
                }

                final double totalMarketValue = marketValue;
                final double totalProfit = profit;
                final double totalTodayProfit = todayProfit;
                final double totalAssetValue = totalAsset;
                final String displayAssetDate = displayDate;
                final List<Holding> result = merged;

                if (!isAdded()) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    dirty = false;
                    allHoldings = new ArrayList<>(result);
                    applySort();
                    tvEmpty.setVisibility(result.isEmpty() ? View.VISIBLE : View.GONE);
                    tvMarketValue.setText("¥" + FormatUtils.formatMoney(totalMarketValue));
                    tvProfit.setText(FormatUtils.formatMoneyWithSign(totalProfit));
                    tvProfit.setTextColor(FormatUtils.getColorByValue(totalProfit));
                    tvCount.setText(String.valueOf(result.size()));
                    tvTodayProfit.setText(FormatUtils.formatMoneyWithSign(totalTodayProfit));
                    tvTodayProfit.setTextColor(FormatUtils.getColorByValue(totalTodayProfit));
                    if (tvHoldingDate != null) {
                        if (displayAssetDate != null && !displayAssetDate.isEmpty()) {
                            tvHoldingDate.setText(displayAssetDate);
                            tvHoldingDate.setVisibility(View.VISIBLE);
                        } else {
                            tvHoldingDate.setVisibility(View.GONE);
                        }
                    }
                    if (tvAvailable != null) {
                        tvAvailable.setText("¥" + FormatUtils.formatMoney(lastAvailableCash));
                    }
                    tvTotalAsset.setText("¥" + FormatUtils.formatMoney(totalAssetValue));
                });
            } catch (Exception e) {
                android.util.Log.e("HomeHoldingsFragment", "加载持仓失败", e);
            }
        });
    }

    private void applySort() {
        if (adapter == null) {
            return;
        }
        List<Holding> list = new ArrayList<>(allHoldings);
        Collections.sort(list, comparatorForMode(sortMode));
        HoldingNav.set(list);
        adapter.setData(list);
        if (tvSort != null) {
            tvSort.setText("排序：" + sortLabel(sortMode) + " ▾");
        }
    }

    private void showSortDialog() {
        final String[] labels = {"默认", "股价从高到低", "股价从低到高", "按类型", "按买卖时间", "按股票代码"};
        final String[] modes = {"default", "price_high", "price_low", "type", "trade_time", "code"};
        int checked = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(sortMode)) {
                checked = i;
            }
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("持仓排序")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    sortMode = modes[which];
                    applySort();
                    dialog.dismiss();
                })
                .show();
    }

    private static String sortLabel(String mode) {
        switch (mode) {
            case "price_high":
                return "股价从高到低";
            case "price_low":
                return "股价从低到高";
            case "type":
                return "类型";
            case "trade_time":
                return "买卖时间";
            case "code":
                return "股票代码";
            default:
                return "默认";
        }
    }

    private Comparator<Holding> comparatorForMode(String mode) {
        switch (mode) {
            case "price_high":
                return (a, b) -> {
                    int c = Double.compare(b.getCurrentPrice(), a.getCurrentPrice());
                    return c != 0 ? c : Double.compare(b.getMarketValue(), a.getMarketValue());
                };
            case "price_low":
                return (a, b) -> {
                    int c = Double.compare(a.getCurrentPrice(), b.getCurrentPrice());
                    return c != 0 ? c : Double.compare(b.getMarketValue(), a.getMarketValue());
                };
            case "type":
                return (a, b) -> {
                    boolean aT = isTTrading(a);
                    boolean bT = isTTrading(b);
                    if (aT != bT) {
                        return aT ? 1 : -1;
                    }
                    int c = normalizeCode(a.getStockCode()).compareTo(normalizeCode(b.getStockCode()));
                    return c != 0 ? c : Double.compare(b.getMarketValue(), a.getMarketValue());
                };
            case "trade_time":
                return (a, b) -> {
                    String ta = tradeDateOf(a.getStockCode());
                    String tb = tradeDateOf(b.getStockCode());
                    int c = tb.compareTo(ta);
                    if (c != 0) {
                        return c;
                    }
                    return normalizeCode(a.getStockCode()).compareTo(normalizeCode(b.getStockCode()));
                };
            case "code":
                return (a, b) -> normalizeCode(a.getStockCode()).compareTo(normalizeCode(b.getStockCode()));
            default:
                return defaultComparator();
        }
    }

    private static Comparator<Holding> defaultComparator() {
        return (a, b) -> {
            boolean aT = isTTrading(a);
            boolean bT = isTTrading(b);
            if (aT != bT) {
                return aT ? 1 : -1;
            }
            return Double.compare(b.getMarketValue(), a.getMarketValue());
        };
    }

    private static boolean isTTrading(Holding holding) {
        return holding.getPlanId() > 0
                || (holding.getSource() != null && holding.getSource().contains("做T"));
    }

    private String tradeDateOf(String code) {
        String date = lastTradeDates.get(normalizeCode(code));
        return date == null ? "" : date;
    }

    private static void putLatestDate(Map<String, String> map, String code, String date) {
        if (code.isEmpty() || date == null || date.isEmpty()) {
            return;
        }
        String prev = map.get(code);
        if (prev == null || date.compareTo(prev) > 0) {
            map.put(code, date);
        }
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
        holding.setPrevClose(doubleValue(item.get("prev_close")));
        holding.setChangeAmount(doubleValue(item.get("change_amount")));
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

    private double calcTodayProfit(Map<String, Holding> byCode, List<Map<String, Object>> trades) {
        Map<String, Double> buyQty = new HashMap<>();
        Map<String, Double> sellQty = new HashMap<>();
        for (Map<String, Object> trade : trades) {
            String code = normalizeCode(stringValue(trade.get("stock_code")));
            String type = stringValue(trade.get("trade_type"));
            double qty = doubleValue(trade.get("shares"));
            if ("buy".equals(type)) {
                buyQty.put(code, buyQty.getOrDefault(code, 0.0) + qty);
            } else if ("sell".equals(type)) {
                sellQty.put(code, sellQty.getOrDefault(code, 0.0) + qty);
            }
        }

        double total = 0;
        for (Map.Entry<String, Holding> entry : byCode.entrySet()) {
            Holding holding = entry.getValue();
            double startShares = holding.getShares()
                    - buyQty.getOrDefault(entry.getKey(), 0.0)
                    + sellQty.getOrDefault(entry.getKey(), 0.0);
            if (startShares > 0) {
                double change = holding.getChangeAmount();
                if (change == 0 && holding.getPrevClose() > 0 && holding.getCurrentPrice() > 0) {
                    change = holding.getCurrentPrice() - holding.getPrevClose();
                }
                total += startShares * change;
            }
        }

        for (Map<String, Object> trade : trades) {
            String code = normalizeCode(stringValue(trade.get("stock_code")));
            String type = stringValue(trade.get("trade_type"));
            double price = doubleValue(trade.get("trade_price"));
            double qty = doubleValue(trade.get("shares"));
            double commission = doubleValue(trade.get("commission"));
            double stampDuty = doubleValue(trade.get("stamp_duty"));
            double transferFee = doubleValue(trade.get("transfer_fee"));
            Holding holding = byCode.get(code);
            if ("buy".equals(type)) {
                double current = holding != null ? holding.getCurrentPrice() : price;
                total += (current - price) * qty - commission - transferFee;
            } else if ("sell".equals(type)) {
                double cost = holding != null && holding.getCostPrice() > 0
                        ? holding.getCostPrice() : price;
                total += (price - cost) * qty - commission - stampDuty - transferFee;
            }
        }
        return total;
    }

    private double fetchAvailableCash() {
        try {
            ApiResponse<Map<String, Object>> resp = ApiService.getOverview();
            if (resp != null && resp.isSuccess() && resp.getData() != null) {
                Object value = resp.getData().get("available_cash");
                if (value instanceof Number) {
                    return ((Number) value).doubleValue();
                }
            }
        } catch (Exception e) {
            android.util.Log.e("HomeHoldingsFragment", "获取实时可用资金失败", e);
        }
        return -1;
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
