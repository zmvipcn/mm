package cn.zmvip.z888.ui.more;

import android.content.Intent;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.app.AlertDialog;
import android.app.Dialog;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.DailyAsset;
import cn.zmvip.z888.utils.PreferenceManager;
import cn.zmvip.z888.model.FundRecord;
import cn.zmvip.z888.model.Investor;
import cn.zmvip.z888.model.StockSuggestion;
import cn.zmvip.z888.model.TTradingPlan;
import cn.zmvip.z888.model.TTradingPlanDetail;
import cn.zmvip.z888.model.TTradingPlansResult;
import cn.zmvip.z888.model.TTradingTrade;
import cn.zmvip.z888.model.Transfer;
import cn.zmvip.z888.ui.adapter.AssetAdapter;
import cn.zmvip.z888.ui.adapter.FundAdapter;
import cn.zmvip.z888.ui.adapter.HoldingAdapter;
import cn.zmvip.z888.ui.adapter.InvestorAdapter;
import cn.zmvip.z888.ui.adapter.TransferAdapter;
import cn.zmvip.z888.ui.adapter.TTradingPlanAdapter;
import cn.zmvip.z888.ui.home.HomeFundFragment;
import cn.zmvip.z888.ui.home.InvestFundDetailActivity;
import cn.zmvip.z888.utils.FormatUtils;
import cn.zmvip.z888.model.Holding;
import cn.zmvip.z888.model.PersonalInvestTransfer;
import cn.zmvip.z888.ui.adapter.PersonalInvestTransferAdapter;

public class MoreFragment extends Fragment {
    private static boolean tTradingDirty = false;

    public static void notifyTTradingChanged() {
        tTradingDirty = true;
    }


    private TextView tvDividendTotalAsset;
    private TextView tvDividendProfit;
    private TextView tvDividendNetValueTotal;
    private TextView tvDividendInvestorTotal;
    private LinearLayout layoutFundFlowStats;
    private TextView tvFundTotalIn;
    private TextView tvFundTotalOut;
    private TextView tvFundNetBuy;

    private TabLayout tabLayout;
    private RecyclerView rvMyInvestors;
    private RecyclerView rvInvestRecords;
    private RecyclerView rvMyTransfers;
    private RecyclerView rvHoldings;
    private RecyclerView rvTTradingNotes;
    private View layoutTTrading;
    private Button btnAddTPlan;
    private View layoutHoldingsPlaceholder;

    private NestedScrollView nestedScrollView;
    private FloatingActionButton fabScrollTop;

    private View moreMainContent;
    private FrameLayout investFundContainer;
    private ViewPager2 morePager;
    private View fundContent;
    private FrameLayout notesPage;
    private OnTopTabChangedListener topTabListener;

    public interface OnTopTabChangedListener {
        void onTopTabChanged(int position);
    }

    public void setOnTopTabChangedListener(OnTopTabChangedListener listener) {
        this.topTabListener = listener;
    }
    private HomeFundFragment homeFundFragment;
    private int topTabPosition = 0;

    private InvestorAdapter investorAdapter;
    private FundAdapter fundAdapter;
    private PersonalInvestTransferAdapter personalInvestTransferAdapter;
    private AssetAdapter assetAdapter;
    private HoldingAdapter holdingAdapter;
    private TTradingPlanAdapter tTradingPlanAdapter;
    private AlertDialog tHistoryDialog;
    private android.widget.ScrollView tHistoryScroll;
    private boolean tHistoryLoading;

    private ExecutorService executor;
    private Handler handler;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        android.util.Log.d("MoreFragment", "===== onCreate =====");
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        android.util.Log.d("MoreFragment", "===== onCreateView =====");
        return inflater.inflate(R.layout.fragment_more, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        android.util.Log.d("MoreFragment", "===== onViewCreated =====");

        executor = Executors.newSingleThreadExecutor();
        handler = new Handler(Looper.getMainLooper());

        android.util.Log.d("MoreFragment", "开始初始化视图...");
        setupTopPager(view);
        initViews(fundContent != null ? fundContent : view);
        android.util.Log.d("MoreFragment", "开始设置标签页...");
        int userId = PreferenceManager.getUserId();
        android.util.Log.d("MoreFragment", "当前登录用户ID: " + userId);
        String token = PreferenceManager.getToken();
        android.util.Log.d("MoreFragment", "当前登录Token: " + (token != null && !token.isEmpty() ? token.substring(0, Math.min(20, token.length())) + "..." : "null"));

        setupTabs();
        android.util.Log.d("MoreFragment", "开始设置适配器...");
        setupAdapters();
        android.util.Log.d("MoreFragment", "开始加载分红数据...");
        loadDividendData();
        android.util.Log.d("MoreFragment", "开始加载所有数据...");
        loadAllData();
        switchTopTab(topTabPosition);
        android.util.Log.d("MoreFragment", "===== onViewCreated 结束 =====");
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && tTradingDirty) {
            tTradingDirty = false;
            if (executor != null) {
                loadHoldings();
                if (layoutTTrading != null && layoutTTrading.getVisibility() == View.VISIBLE) {
                    loadTTradingNotes();
                }
            }
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        android.util.Log.d("MoreFragment", "===== onStart =====");
    }

    @Override
    public void onResume() {
        super.onResume();
        android.util.Log.d("MoreFragment", "===== onResume =====");
        if (executor != null && tTradingPlanAdapter != null && layoutTTrading != null
                && layoutTTrading.getVisibility() == View.VISIBLE) {
            loadTTradingNotes();
        }
    }

    private void initViews(View view) {
        tvDividendTotalAsset = view.findViewById(R.id.tvDividendTotalAsset);
        tvDividendProfit = view.findViewById(R.id.tvDividendProfit);
        tvDividendNetValueTotal = view.findViewById(R.id.tvDividendNetValueTotal);
        tvDividendInvestorTotal = view.findViewById(R.id.tvDividendInvestorTotal);
        layoutFundFlowStats = view.findViewById(R.id.layoutFundFlowStats);
        tvFundTotalIn = view.findViewById(R.id.tvFundTotalIn);
        tvFundTotalOut = view.findViewById(R.id.tvFundTotalOut);
        tvFundNetBuy = view.findViewById(R.id.tvFundNetBuy);

        tabLayout = view.findViewById(R.id.tabLayout);
        rvMyInvestors = view.findViewById(R.id.rvMyInvestors);
        rvInvestRecords = view.findViewById(R.id.rvInvestRecords);
        rvMyTransfers = view.findViewById(R.id.rvMyTransfers);
        rvHoldings = view.findViewById(R.id.rvHoldings);
        rvTTradingNotes = view.findViewById(R.id.rvTTradingNotes);
        layoutTTrading = view.findViewById(R.id.layoutTTrading);
        btnAddTPlan = view.findViewById(R.id.btnAddTPlan);
        layoutHoldingsPlaceholder = view.findViewById(R.id.layoutHoldingsPlaceholder);

        nestedScrollView = view.findViewById(R.id.nestedScrollView);
        fabScrollTop = view.findViewById(R.id.fabScrollTop);
        moreMainContent = view.findViewById(R.id.moreMainContent);

        View menuFundProduct = view.findViewById(R.id.menuFundProduct);
        View menuMyInvestors = view.findViewById(R.id.menuMyInvestors);
        View menuReserved = view.findViewById(R.id.menuReserved);

        if (menuFundProduct != null) {
            menuFundProduct.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), FundProductsActivity.class);
                startActivity(intent);
            });
        }

        if (menuMyInvestors != null) {
            menuMyInvestors.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), MyInvestorsActivity.class);
                startActivity(intent);
            });
        }

        if (menuReserved != null) {
            menuReserved.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), MoreMenuActivity.class);
                startActivity(intent);
            });
        }

        fabScrollTop.setOnClickListener(v -> {
            if (nestedScrollView != null) {
                nestedScrollView.smoothScrollTo(0, 0);
            }
        });

        if (nestedScrollView != null) {
            nestedScrollView.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener) (v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
                if (scrollY > 200) {
                    if (fabScrollTop.getVisibility() != View.VISIBLE) {
                        fabScrollTop.setVisibility(View.VISIBLE);
                    }
                } else {
                    if (fabScrollTop.getVisibility() != View.GONE) {
                        fabScrollTop.setVisibility(View.GONE);
                    }
                }
            });
        }

        rvMyInvestors.setVisibility(View.GONE);
        rvInvestRecords.setVisibility(View.VISIBLE);
        rvMyTransfers.setVisibility(View.GONE);
        rvHoldings.setVisibility(View.GONE);
        layoutTTrading.setVisibility(View.GONE);
        layoutHoldingsPlaceholder.setVisibility(View.GONE);
        btnAddTPlan.setOnClickListener(v -> showTPlanDialog(null));
    }

    private void setupTabs() {
        android.util.Log.d("MoreFragment", "开始设置标签页...");

        tabLayout.removeAllTabs();

        tabLayout.addTab(tabLayout.newTab().setText("投资记录"));
        tabLayout.addTab(tabLayout.newTab().setText("资金记录"));

        android.util.Log.d("MoreFragment", "标签数量: " + tabLayout.getTabCount());

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int position = tab.getPosition();
                android.util.Log.d("MoreFragment", "标签被选中: " + position);

                rvMyInvestors.setVisibility(View.GONE);
                rvInvestRecords.setVisibility(View.GONE);
                rvMyTransfers.setVisibility(View.GONE);
                rvHoldings.setVisibility(View.GONE);
                layoutTTrading.setVisibility(View.GONE);
                layoutHoldingsPlaceholder.setVisibility(View.GONE);
                if (layoutFundFlowStats != null) {
                    layoutFundFlowStats.setVisibility(position == 1 ? View.VISIBLE : View.GONE);
                }

                switch (position) {
                    case 0:
                        android.util.Log.d("MoreFragment", "=== 显示投资记录 ===");
                        rvInvestRecords.setVisibility(View.VISIBLE);
                        android.util.Log.d("MoreFragment", "rvInvestRecords可见性: " + (rvInvestRecords.getVisibility() == View.VISIBLE));
                        android.util.Log.d("MoreFragment", "fundAdapter数量: " + (fundAdapter != null ? fundAdapter.getItemCount() : 0));
                        break;
                    case 1:
                        android.util.Log.d("MoreFragment", "显示我发起的资金记录");
                        rvMyTransfers.setVisibility(View.VISIBLE);
                        break;
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        handler.post(() -> {
            TabLayout.Tab firstTab = tabLayout.getTabAt(0);
            if (firstTab != null) {
                android.util.Log.d("MoreFragment", "手动选择第一个标签页");
                firstTab.select();
            }
        });
    }

    private void setupAdapters() {
        investorAdapter = new InvestorAdapter();
        rvMyInvestors.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvMyInvestors.setAdapter(investorAdapter);

        investorAdapter.setOnEditClickListener(investor -> {
            Intent intent = new Intent(requireContext(), EditInvestorActivity.class);
            intent.putExtra("investor", investor);
            startActivity(intent);
        });

        fundAdapter = new FundAdapter();
        rvInvestRecords.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvInvestRecords.setAdapter(fundAdapter);
        fundAdapter.setOnItemClickListener(item -> {
            Intent intent = new Intent(requireContext(), InvestFundDetailActivity.class);
            intent.putExtra("manager_id", item.getManagerId());
            intent.putExtra("manager_name", item.getDisplayName());
            intent.putExtra("product_id", item.getProductId());
            intent.putExtra("fund_side", true);
            startActivity(intent);
        });

        personalInvestTransferAdapter = new PersonalInvestTransferAdapter();
        rvMyTransfers.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvMyTransfers.setAdapter(personalInvestTransferAdapter);

        holdingAdapter = new HoldingAdapter();
        rvHoldings.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvHoldings.setAdapter(holdingAdapter);

        tTradingPlanAdapter = new TTradingPlanAdapter();
        tTradingPlanAdapter.setListener(new TTradingPlanAdapter.Listener() {
            @Override
            public void onTrade(TTradingPlan plan) {
                showTTradeDialog(plan);
            }

            @Override
            public void onDetail(TTradingPlan plan) {
                if (!isAdded()) return;
                Intent intent = new Intent(requireContext(), TTradingDetailActivity.class);
                intent.putExtra("plan_id", plan.id);
                startActivity(intent);
            }
        });
        rvTTradingNotes.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvTTradingNotes.setAdapter(tTradingPlanAdapter);
    }

    private void loadAllData() {
        android.util.Log.d("MoreFragment", "===== loadAllData 开始 =====");
        loadMyInvestors();
        loadInvestRecords();
        loadMyTransfers();
        loadHoldings();
        loadFundFlowStats();
        android.util.Log.d("MoreFragment", "===== loadAllData 结束 =====");
    }

    public void refreshData() {
        loadDividendData();
        loadAllData();
        if (topTabPosition == 1 && homeFundFragment != null) {
            homeFundFragment.refreshData();
        }
    }

    public void switchTopTab(int position) {
        topTabPosition = position;
        if (morePager == null) {
            return;
        }
        if (position == 1) {
            ensureInvestFundFragment();
        }
        if (morePager.getCurrentItem() != position) {
            morePager.setCurrentItem(position, true);
        }
    }

    private void setupTopPager(View root) {
        if (!(root instanceof ViewGroup)) {
            return;
        }
        ViewGroup rootGroup = (ViewGroup) root;
        View fundView = root.findViewById(R.id.moreMainContent);
        View investView = root.findViewById(R.id.investFundContainer);
        if (fundView == null || investView == null) {
            return;
        }
        rootGroup.removeAllViews();

        morePager = new ViewPager2(requireContext());
        morePager.setId(View.generateViewId());
        morePager.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        rootGroup.addView(morePager);

        FrameLayout pageFund = new FrameLayout(requireContext());
        pageFund.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pageFund.addView(fundView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        FrameLayout pageOutbound = new FrameLayout(requireContext());
        pageOutbound.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        investView.setVisibility(View.VISIBLE);
        pageOutbound.addView(investView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        notesPage = buildNotesPage();
        notesPage.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        fundContent = fundView;
        investFundContainer = (FrameLayout) investView;

        List<View> pages = new ArrayList<>();
        pages.add(pageFund);
        pages.add(pageOutbound);
        pages.add(notesPage);
        morePager.setAdapter(new FixedPagerAdapter(pages));
        morePager.setOffscreenPageLimit(2);
        morePager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                topTabPosition = position;
                if (topTabListener != null) {
                    topTabListener.onTopTabChanged(position);
                }
                if (position == 1) {
                    ensureInvestFundFragment();
                }
            }
        });
    }

    private FrameLayout buildNotesPage() {
        FrameLayout page = new FrameLayout(requireContext());
        page.setBackgroundColor(getResources().getColor(R.color.background));
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(android.view.Gravity.CENTER);
        int pad = (int) (getResources().getDisplayMetrics().density * 32);
        box.setPadding(pad, pad, pad, pad);
        TextView title = new TextView(requireContext());
        title.setText("炒股笔记");
        title.setTextColor(getResources().getColor(R.color.text_primary));
        title.setTextSize(18);
        title.setGravity(android.view.Gravity.CENTER);
        TextView hint = new TextView(requireContext());
        hint.setText("功能正在开发中");
        hint.setTextColor(getResources().getColor(R.color.text_secondary));
        hint.setTextSize(14);
        hint.setGravity(android.view.Gravity.CENTER);
        box.addView(title);
        box.addView(hint);
        page.addView(box, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return page;
    }

    private static class FixedPagerAdapter extends RecyclerView.Adapter<FixedPagerAdapter.VH> {
        private final List<View> pages;

        FixedPagerAdapter(List<View> pages) {
            this.pages = pages;
        }

        static class VH extends RecyclerView.ViewHolder {
            VH(View itemView) {
                super(itemView);
            }
        }

        @Override
        public int getItemViewType(int position) {
            return position;
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(pages.get(viewType));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
        }

        @Override
        public int getItemCount() {
            return pages.size();
        }
    }

    private void ensureInvestFundFragment() {
        if (homeFundFragment == null) {
            homeFundFragment = new HomeFundFragment();
            getChildFragmentManager().beginTransaction()
                    .replace(R.id.investFundContainer, homeFundFragment)
                    .commitAllowingStateLoss();
        } else {
            homeFundFragment.refreshData();
        }
    }

    @SuppressWarnings("unchecked")
    private void loadHoldings() {
        executor.execute(() -> {
            try {
                android.util.Log.d("MoreFragment", "开始加载交易持仓...");
                ApiResponse<List<Map<String, Object>>> response = ApiService.getHoldings();
                android.util.Log.d("MoreFragment", "交易持仓API响应: " + (response != null));
                if (response != null) {
                    android.util.Log.d("MoreFragment", "交易持仓API响应成功: " + response.isSuccess());
                    android.util.Log.d("MoreFragment", "交易持仓数据: " + (response.getData() != null));
                    if (response.getData() != null) {
                        android.util.Log.d("MoreFragment", "交易持仓数量: " + response.getData().size());
                    }
                }
                if (response != null && response.isSuccess() && response.getData() != null) {
                    List<Holding> holdings = new ArrayList<>();
                    for (Map<String, Object> item : response.getData()) {
                        Holding holding = new Holding();
                        if (item.containsKey("id")) {
                            Object idObj = item.get("id");
                            if (idObj instanceof Number) {
                                holding.setId(((Number) idObj).intValue());
                            }
                        }
                        if (item.containsKey("stock_code")) {
                            holding.setStockCode((String) item.get("stock_code"));
                        }
                        if (item.containsKey("stock_name")) {
                            holding.setStockName((String) item.get("stock_name"));
                        }
                        if (item.containsKey("quantity")) {
                            Object quantityObj = item.get("quantity");
                            if (quantityObj instanceof Number) {
                                holding.setQuantity(((Number) quantityObj).intValue());
                            }
                        }
                        if (item.containsKey("avg_cost")) {
                            Object avgCostObj = item.get("avg_cost");
                            if (avgCostObj instanceof Number) {
                                holding.setAvgCost(((Number) avgCostObj).doubleValue());
                            }
                        }
                        if (item.containsKey("current_price")) {
                            Object priceObj = item.get("current_price");
                            if (priceObj instanceof Number) {
                                holding.setCurrentPrice(((Number) priceObj).doubleValue());
                            }
                        }
                        if (item.containsKey("profit")) {
                            Object profitObj = item.get("profit");
                            if (profitObj instanceof Number) {
                                holding.setProfit(((Number) profitObj).doubleValue());
                            }
                        }
                        if (item.containsKey("profit_percent")) {
                            Object percentObj = item.get("profit_percent");
                            if (percentObj instanceof Number) {
                                holding.setProfitPercent(((Number) percentObj).doubleValue());
                            }
                        }
                        if (item.containsKey("market_value")) {
                            Object valueObj = item.get("market_value");
                            if (valueObj instanceof Number) {
                                holding.setMarketValue(((Number) valueObj).doubleValue());
                            }
                        }
                        holdings.add(holding);
                    }
                    handler.post(() -> {
                        if (holdingAdapter != null) {
                            holdingAdapter.setData(holdings);
                        }
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("MoreFragment", "加载交易持仓失败: ", e);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void loadMyInvestors() {
        executor.execute(() -> {
            try {
                android.util.Log.d("MoreFragment", "开始加载我的投资人...");
                ApiResponse<List<Map<String, Object>>> response = ApiService.getMyInvestors();
                android.util.Log.d("MoreFragment", "投资人API响应: " + (response != null));
                if (response != null) {
                    android.util.Log.d("MoreFragment", "投资人API响应成功: " + response.isSuccess());
                    android.util.Log.d("MoreFragment", "投资人数据: " + (response.getData() != null));
                    if (response.getData() != null) {
                        android.util.Log.d("MoreFragment", "投资人数量: " + response.getData().size());
                    }
                }
                if (response != null && response.isSuccess() && response.getData() != null) {
                    List<Investor> investors = new ArrayList<>();
                    for (Map<String, Object> item : response.getData()) {
                        Investor investor = new Investor();
                        if (item.containsKey("id")) {
                            Object idObj = item.get("id");
                            if (idObj instanceof Number) {
                                investor.setId(((Number) idObj).intValue());
                            }
                        }
                        if (item.containsKey("investor_id")) {
                            Object investorIdObj = item.get("investor_id");
                            if (investorIdObj instanceof Number) {
                                investor.setInvestorId(((Number) investorIdObj).intValue());
                            }
                        }
                        if (item.containsKey("manager_id")) {
                            Object managerIdObj = item.get("manager_id");
                            if (managerIdObj instanceof Number) {
                                investor.setManagerId(((Number) managerIdObj).intValue());
                            }
                        }
                        if (item.containsKey("username")) {
                            investor.setUsername((String) item.get("username"));
                        }
                        if (item.containsKey("real_name")) {
                            investor.setRealName((String) item.get("real_name"));
                        }
                        if (item.containsKey("phone")) {
                            investor.setPhone((String) item.get("phone"));
                        }
                        if (item.containsKey("email")) {
                            investor.setEmail((String) item.get("email"));
                        }
                        if (item.containsKey("start_date")) {
                            investor.setStartDate((String) item.get("start_date"));
                        }
                        if (item.containsKey("share_ratio")) {
                            Object shareRatioObj = item.get("share_ratio");
                            if (shareRatioObj instanceof Number) {
                                investor.setShareRatio(((Number) shareRatioObj).doubleValue());
                            }
                        }
                        if (item.containsKey("status")) {
                            investor.setStatus((String) item.get("status"));
                        }
                        if (item.containsKey("principal")) {
                            Object principalObj = item.get("principal");
                            if (principalObj instanceof Number) {
                                investor.setPrincipal(((Number) principalObj).doubleValue());
                            }
                        }
                        if (item.containsKey("total_shares")) {
                            Object totalSharesObj = item.get("total_shares");
                            if (totalSharesObj instanceof Number) {
                                investor.setTotalShares(((Number) totalSharesObj).doubleValue());
                            }
                        }
                        if (item.containsKey("total_asset")) {
                            Object totalAssetObj = item.get("total_asset");
                            if (totalAssetObj instanceof Number) {
                                investor.setTotalAsset(((Number) totalAssetObj).doubleValue());
                            }
                        }
                        if (item.containsKey("profit")) {
                            Object profitObj = item.get("profit");
                            if (profitObj instanceof Number) {
                                investor.setProfit(((Number) profitObj).doubleValue());
                            }
                        }
                        if (item.containsKey("created_at")) {
                            investor.setCreatedAt((String) item.get("created_at"));
                        }
                        investors.add(investor);
                    }
                    handler.post(() -> {
                        if (investorAdapter != null) {
                            investorAdapter.setData(investors);
                        }
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("MoreFragment", "加载我的投资人失败: ", e);
            }
        });
    }

    private void loadInvestRecords() {
        executor.execute(() -> {
            try {
                android.util.Log.d("MoreFragment", "开始加载投资记录...");
                ApiResponse<List<Map<String, Object>>> response = ApiService.getInvestRecords();
                android.util.Log.d("MoreFragment", "投资记录API响应: " + (response != null));
                if (response != null) {
                    android.util.Log.d("MoreFragment", "投资记录API响应成功: " + response.isSuccess());
                    android.util.Log.d("MoreFragment", "投资记录数据: " + (response.getData() != null));
                    if (response.getData() != null) {
                        android.util.Log.d("MoreFragment", "投资记录数量: " + response.getData().size());
                    }
                }
                if (response != null && response.isSuccess() && response.getData() != null) {
                    final List<FundRecord> records = new ArrayList<>();
                    for (Map<String, Object> item : response.getData()) {
                        FundRecord record = new FundRecord();
                        if (item.containsKey("investor_id")) {
                            Object idObj = item.get("investor_id");
                            if (idObj instanceof Number) {
                                record.setInvestorId(((Number) idObj).intValue());
                                record.setManagerId(((Number) idObj).intValue());
                            }
                        }
                        if (item.containsKey("username")) {
                            record.setUsername((String) item.get("username"));
                        }
                        if (item.containsKey("real_name")) {
                            record.setRealName((String) item.get("real_name"));
                        }
                        if (item.containsKey("product_id")) {
                            record.setProductId((String) item.get("product_id"));
                            record.setProductName((String) item.get("product_id"));
                        }
                        if (item.containsKey("principal")) {
                            Object principalObj = item.get("principal");
                            if (principalObj instanceof Number) {
                                record.setPrincipal(((Number) principalObj).doubleValue());
                            }
                        }
                        if (item.containsKey("shares")) {
                            Object sharesObj = item.get("shares");
                            if (sharesObj instanceof Number) {
                                record.setShares(((Number) sharesObj).doubleValue());
                            }
                        }
                        if (item.containsKey("total_asset")) {
                            Object totalAssetObj = item.get("total_asset");
                            if (totalAssetObj instanceof Number) {
                                record.setTotalAsset(((Number) totalAssetObj).doubleValue());
                            }
                        }
                        if (item.containsKey("profit")) {
                            Object profitObj = item.get("profit");
                            if (profitObj instanceof Number) {
                                record.setProfit(((Number) profitObj).doubleValue());
                            }
                        }
                        records.add(record);
                    }
                    handler.post(() -> {
                        if (fundAdapter != null) {
                            fundAdapter.setData(records);
                        }
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("MoreFragment", "加载投资记录失败: ", e);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void loadMyTransfers() {
        executor.execute(() -> {
            try {
                android.util.Log.d("MoreFragment", "开始加载资金记录...");
                ApiResponse<Map<String, Object>> response = ApiService.getMyFundTransfers("", "", "", "", 1);
                android.util.Log.d("MoreFragment", "资金记录API响应: " + (response != null));
                if (response != null && response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    List<Map<String, Object>> transfersList = (List<Map<String, Object>>) data.get("transfers");
                    if (transfersList != null) {
                        List<PersonalInvestTransfer> transfers = new ArrayList<>();
                        for (Map<String, Object> item : transfersList) {
                            PersonalInvestTransfer transfer = new PersonalInvestTransfer();
                            if (item.containsKey("id")) {
                                Object idObj = item.get("id");
                                if (idObj instanceof Number) {
                                    transfer.setId(((Number) idObj).intValue());
                                }
                            }
                            
                            String transferType = (String) item.get("transfer_type");
                            if (transferType != null) {
                                transfer.setTransferType(transferType);
                                transfer.setDisplayType(transferType);
                            }
                            
                            Object amountObj = item.get("amount");
                            if (amountObj instanceof Number) {
                                transfer.setAmount(((Number) amountObj).doubleValue());
                            }
                            
                            Object sharesObj = item.get("shares");
                            if (sharesObj instanceof Number) {
                                transfer.setShares(((Number) sharesObj).doubleValue());
                            }
                            
                            Object pricePerShareObj = item.get("price_per_share");
                            if (pricePerShareObj instanceof Number) {
                                transfer.setPricePerShare(((Number) pricePerShareObj).doubleValue());
                            }
                            
                            Object remainingSharesObj = item.get("remaining_shares");
                            if (remainingSharesObj instanceof Number) {
                                transfer.setRemainingShares(((Number) remainingSharesObj).doubleValue());
                            }
                            
                            transfer.setTransferDate((String) item.get("transfer_date"));
                            transfer.setNotes((String) item.get("notes"));
                            
                            Object confirmedObj = item.get("confirmed");
                            if (confirmedObj instanceof Number) {
                                transfer.setConfirmed(((Number) confirmedObj).intValue());
                            }
                            
                            transfer.setFromName((String) item.get("from_name"));
                            transfer.setToName((String) item.get("to_name"));
                            
                            transfer.setCreatedAt((String) item.get("created_at"));
                            transfer.setProductId((String) item.get("product_id"));
                            
                            Object productNameObj = item.get("product_name");
                            if (productNameObj != null) {
                                transfer.setProductName((String) productNameObj);
                            } else {
                                transfer.setProductName((String) item.get("product_id"));
                            }
                            
                            transfers.add(transfer);
                        }
                        handler.post(() -> {
                            if (personalInvestTransferAdapter != null) {
                                personalInvestTransferAdapter.setData(transfers);
                            }
                        });
                    }
                }
            } catch (Exception e) {
                android.util.Log.e("MoreFragment", "加载资金记录失败: ", e);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void loadFundFlowStats() {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getFundFlowStats();
                if (response != null && response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    double totalIn = ((Number) data.getOrDefault("total_in", 0)).doubleValue();
                    double totalOut = ((Number) data.getOrDefault("total_out", 0)).doubleValue();
                    double netBuy = ((Number) data.getOrDefault("net_buy", 0)).doubleValue();
                    handler.post(() -> {
                        if (tvFundTotalIn != null) {
                            tvFundTotalIn.setText("¥" + FormatUtils.formatMoney(totalIn));
                        }
                        if (tvFundTotalOut != null) {
                            tvFundTotalOut.setText("¥" + FormatUtils.formatMoney(totalOut));
                        }
                        if (tvFundNetBuy != null) {
                            tvFundNetBuy.setText(FormatUtils.formatMoneyWithSign(netBuy));
                            tvFundNetBuy.setTextColor((int) FormatUtils.getColorByValue(netBuy));
                        }
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("MoreFragment", "加载资金统计失败: ", e);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void loadDividendData() {
        executor.execute(() -> {
            try {
                android.util.Log.d("MoreFragment", "开始加载分红数据...");
                ApiResponse<Map<String, Object>> response = ApiService.getMyDividends();
                if (response != null && response.isSuccess() && response.getData() != null) {
                    Map<String, Object> data = response.getData();
                    double totalAsset = ((Number) data.getOrDefault("total_asset", 0)).doubleValue();
                    double profit = ((Number) data.getOrDefault("profit", 0)).doubleValue();
                    double netValueTotal = ((Number) data.getOrDefault("net_value_total", 0)).doubleValue();
                    double investorTotal = ((Number) data.getOrDefault("investor_total", 0)).doubleValue();

                    handler.post(() -> {
                        tvDividendTotalAsset.setText(FormatUtils.formatMoney(totalAsset));
                        tvDividendProfit.setText(FormatUtils.formatMoneyWithSign(profit));
                        tvDividendProfit.setTextColor((int) FormatUtils.getColorByValue(profit));
                        tvDividendNetValueTotal.setText("净值总资产: " + FormatUtils.formatMoney(netValueTotal));
                        tvDividendInvestorTotal.setText("投资人总资产: " + FormatUtils.formatMoney(investorTotal));
                    });
                }
            } catch (Exception e) {
                android.util.Log.e("MoreFragment", "加载分红数据失败: ", e);
            }
        });
    }

    private void loadTTradingNotes() {
        executor.execute(() -> {
            try {
                ApiResponse<TTradingPlansResult> response = ApiService.getTTradingPlans("", "1");
                if (response != null && response.isSuccess() && response.getData() != null) {
                    List<TTradingPlan> plans = response.getData().plans;
                    handler.post(() -> {
                        if (tTradingPlanAdapter != null) {
                            tTradingPlanAdapter.setData(plans);
                        }
                    });
                } else if (response != null && !response.isSuccess()) {
                    handler.post(() -> Toast.makeText(requireContext(), response.getMessage(), Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                android.util.Log.e("MoreFragment", "加载做T计划失败: ", e);
                if (getContext() != null) {
                    handler.post(() -> Toast.makeText(requireContext(), "加载做T计划失败：" + e.getMessage(), Toast.LENGTH_SHORT).show());
                }
            }
        });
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

        etDate.setText(java.time.LocalDate.now().toString());
        etDate.setFocusable(false);
        etDate.setClickable(true);
        etDate.setOnClickListener(v -> {
            java.time.LocalDate initial;
            try {
                initial = java.time.LocalDate.parse(etDate.getText().toString().trim());
            } catch (Exception e) {
                initial = java.time.LocalDate.now();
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
            currentSide[0] = checkedId == R.id.rbTradeSell ? "sell" : checkedId == R.id.rbTradeDividend ? "dividend" : "buy";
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
                            Toast.makeText(requireContext(), result == null ? "保存失败" : result.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (Exception e) {
                    handler.post(() -> {
                        btnSave.setEnabled(true);
                        Toast.makeText(requireContext(), "保存失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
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

    private void showTHistory(TTradingPlan plan) {
        if (!isAdded() || tHistoryLoading) return;
        if (tHistoryDialog != null && tHistoryDialog.isShowing()) return;
        tHistoryLoading = true;
        executor.execute(() -> {
            try {
                ApiResponse<TTradingPlanDetail> result = ApiService.getTTradingPlan(plan.id);
                handler.post(() -> {
                    tHistoryLoading = false;
                    if (result == null || !result.isSuccess() || result.getData() == null) {
                        Toast.makeText(requireContext(), result == null ? "读取流水失败" : result.getMessage(), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!isAdded()) return;
                    TTradingPlanDetail detail = result.getData();
                    android.widget.ScrollView scroll = new android.widget.ScrollView(requireContext());
                    scroll.addView(buildTHistoryBox(plan, detail.trades));
                    AlertDialog dialog = new AlertDialog.Builder(requireContext())
                            .setTitle(plan.stockName == null || plan.stockName.isEmpty() ? plan.stockCode : plan.stockName)
                            .setView(scroll)
                            .setNegativeButton("关闭", (d, w) -> d.dismiss())
                            .create();
                    dialog.setOnDismissListener(d -> {
                        if (tHistoryDialog == d) {
                            tHistoryDialog = null;
                            tHistoryScroll = null;
                        }
                    });
                    tHistoryDialog = dialog;
                    tHistoryScroll = scroll;
                    dialog.show();
                });
            } catch (Exception e) {
                handler.post(() -> {
                    tHistoryLoading = false;
                    Toast.makeText(requireContext(), "读取流水失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private LinearLayout buildTHistoryBox(TTradingPlan plan, List<TTradingTrade> trades) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (getResources().getDisplayMetrics().density * 16);
        box.setPadding(pad, pad, pad, pad);
        if (trades == null || trades.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("暂无流水");
            empty.setTextColor(getResources().getColor(R.color.text_secondary, requireContext().getTheme()));
            box.addView(empty);
            return box;
        }
        for (TTradingTrade trade : trades) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, pad / 3, 0, pad / 3);
            TextView text = new TextView(requireContext());
            text.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            String feeText = "费 ¥" + trimNum(trade.fee);
            if (trade.stampDuty + trade.transferFee > 0) {
                feeText += "（佣 ¥" + trimNum(trade.commission) + "·过 ¥" + trimNum(trade.transferFee)
                        + "·印 ¥" + trimNum(trade.stampDuty) + "）";
            }
            text.setText(String.format(Locale.CHINA, "%s %s ¥%s × %d · %s · 盈亏 ¥%s",
                    trade.tradeDate, tradeSideLabel(trade.side),
                    trimNum(trade.price), trade.qty, feeText, trimNum(trade.realizedProfit)));
            text.setTextSize(12);
            text.setTextColor(getResources().getColor(R.color.text_primary, requireContext().getTheme()));
            TextView del = new TextView(requireContext());
            del.setText("删除");
            del.setTextSize(12);
            del.setTextColor(getResources().getColor(R.color.btn_danger, requireContext().getTheme()));
            del.setPadding(pad / 2, pad / 4, pad / 2, pad / 4);
            del.setOnClickListener(v -> confirmDeleteTTrade(plan, trade));
            row.addView(text);
            row.addView(del);
            box.addView(row);
        }
        return box;
    }

    private interface PasswordCallback {
        void onConfirmed(String password);
    }

    private void confirmWithTradePassword(String title, String message, PasswordCallback callback) {
        if (!isAdded()) return;
        EditText pwd = new EditText(requireContext());
        pwd.setHint("请输入交易密码");
        pwd.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(requireContext());
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(pwd, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(title)
                .setMessage(message)
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = pwd.getText().toString().trim();
            if (password.isEmpty()) {
                Toast.makeText(requireContext(), "请输入交易密码", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            callback.onConfirmed(password);
        }));
        dialog.show();
    }

    private void confirmDeleteTPlan(TTradingPlan plan) {
        confirmWithTradePassword("删除做T计划", "确定删除该计划及全部流水？请输入交易密码。", password -> executor.execute(() -> {
            try {
                ApiResponse<Object> result = ApiService.deleteTTradingPlan(plan.id, password);
                if (result == null || !result.isSuccess()) {
                    String msg = result == null ? "删除失败" : result.getMessage();
                    handler.post(() -> Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show());
                    return;
                }
                handler.post(this::loadTTradingNotes);
            } catch (Exception e) {
                handler.post(() -> Toast.makeText(requireContext(), "删除失败：" + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }));
    }

    private void confirmDeleteTTrade(TTradingPlan plan, TTradingTrade trade) {
        confirmWithTradePassword("删除做T流水", "确定删除这条流水？请输入交易密码。", password -> executor.execute(() -> {
            try {
                ApiResponse<TTradingPlanDetail> result = ApiService.deleteTTradingTrade(trade.id, password);
                if (result == null || !result.isSuccess()) {
                    String msg = result == null ? "删除失败" : result.getMessage();
                    handler.post(() -> Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show());
                    return;
                }
                handler.post(() -> {
                    loadTTradingNotes();
                    TTradingPlanDetail detail = result.getData();
                    if (detail != null && tHistoryDialog != null && tHistoryDialog.isShowing() && tHistoryScroll != null) {
                        tHistoryScroll.removeAllViews();
                        tHistoryScroll.addView(buildTHistoryBox(plan, detail.trades));
                    }
                });
            } catch (Exception e) {
                handler.post(() -> Toast.makeText(requireContext(), "删除失败：" + e.getMessage(), Toast.LENGTH_SHORT).show());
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

    private static double parseDouble(String raw) {
        try {
            return Double.parseDouble(raw == null ? "" : raw.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static double round2(double value) {
        return Math.round(value * 100) / 100.0;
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

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (executor != null) {
            executor.shutdown();
        }
    }
}
