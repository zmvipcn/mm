package cn.zmvip.z888.ui.home;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.ValueFormatter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.zmvip.z888.R;
import cn.zmvip.z888.api.ApiService;
import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.DailyAsset;
import cn.zmvip.z888.model.DailyProfitDay;
import cn.zmvip.z888.model.DailyProfitWeek;
import cn.zmvip.z888.model.Holding;
import cn.zmvip.z888.model.TTradingPlan;
import cn.zmvip.z888.model.TTradingPlansResult;
import cn.zmvip.z888.model.YearlyProfitItem;
import cn.zmvip.z888.ui.adapter.AssetAdapter;
import cn.zmvip.z888.ui.adapter.DailyProfitWeekAdapter;
import cn.zmvip.z888.ui.adapter.MonthlyProfitGridAdapter;
import cn.zmvip.z888.ui.adapter.YearlyProfitAdapter;
import cn.zmvip.z888.ui.adapter.YearlyProfitGridAdapter;
import cn.zmvip.z888.utils.FormatUtils;

public class HomeMineFragment extends Fragment {
    
    private TextView tvTotalAsset;
    private TextView tvDailyProfit;
    private TextView tvDailyRate;
    private TextView tvDailyProfitCalendar;
    private TextView tvWeeklyProfit;
    private TextView tvMonthlyProfit;
    private TextView tvOverviewMarketValue;
    private TextView tvOverviewHoldingProfit;
    private TextView tvOverviewCumulativeProfit;
    private TextView tvOverviewPrincipal;
    private TextView tvMyReturn;
    private TextView tvMyDailyReturn;
    private TextView tvShanghaiReturn;
    private TextView tvShanghaiDailyReturn;
    private TextView tvOutperform;
    private TextView tvSelectedDate;
    
    private TextView tvShanghaiName;
    private TextView tvShanghaiPrice;
    private TextView tvShanghaiChange;
    private TextView tvShenzhenName;
    private TextView tvShenzhenPrice;
    private TextView tvShenzhenChange;
    private TextView tvChuangyeName;
    private TextView tvChuangyePrice;
    private TextView tvChuangyeChange;
    private TextView tvBeijingName;
    private TextView tvBeijingPrice;
    private TextView tvBeijingChange;
    private LineChart netValueChart;
    private LineChart chartReturnRate;
    private RecyclerView rvAssets;
    private LinearLayout llCustomDateRange;
    private EditText etReturnStartDate;
    private EditText etReturnEndDate;
    private TextView tvApplyCustomRange;
    private TextView tabReturnCustom;
    private LinearLayout llAssetPagination;
    private TextView tvAssetPrevPage;
    private EditText etAssetPageNum;
    private TextView tvAssetTotalPages;
    private TextView tvAssetGoPage;
    private TextView tvAssetNextPage;
    private TextView tvMoreAssets;
    private RecyclerView rvMonthProfit;
    private RecyclerView rvYearProfit;
    private RecyclerView rvDayCalendarWeeks;
    private TextView tvPrevMonth;
    private TextView tvNextMonth;
    private TextView tvPrevYear;
    private TextView tvNextYear;
    private Spinner spinnerMonthSelect;
    private Spinner spinnerYearSelect;
    
    private DailyProfitWeekAdapter dailyProfitWeekAdapter;
    private MonthlyProfitGridAdapter monthlyProfitGridAdapter;
    private YearlyProfitGridAdapter yearlyProfitGridAdapter;
    
    private String currentNetPeriod = "6m";
    private String currentReturnPeriod = "this_month";
    private String customStartDate;
    private String customEndDate;
    private int currentPage = 1;
    private int totalPages = 1;
    private int totalCount = 0;
    private boolean hasPrev = false;
    private boolean hasNext = false;
    private ExecutorService executor;
    private AssetAdapter assetAdapter;
    private SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    
    private String currentProfitTab = "day";
    private Map<String, Object> profitDetailData;
    
    private List<Map<String, Object>> dailyProfitDataList = new ArrayList<>();
    private List<Map<String, Object>> monthlyProfitDataList = new ArrayList<>();
    private List<Map<String, Object>> yearlyProfitDataList = new ArrayList<>();
    private int currentMonthIndex = 0;
    private int currentYearIndex = 0;
    
    private List<Double> myDailyReturnsList = new ArrayList<>();
    private List<Double> shanghaiDailyReturnsList = new ArrayList<>();
    private List<Double> myReturnsList = new ArrayList<>();
    private List<Double> shanghaiReturnsList = new ArrayList<>();
    private List<String> returnDateLabels = new ArrayList<>();
    private Double defaultMyCumulativeReturn = 0.0;
    private Double defaultMyDailyReturn = 0.0;
    private Double defaultShanghaiCumulativeReturn = 0.0;
    private Double defaultShanghaiDailyReturn = 0.0;
    private Double defaultOutperform = 0.0;
    private Double latestCalculatedDailyRate = 0.0;
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home_mine, container, false);
    }
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        try {
            android.util.Log.d("HomeMineFragment", "HomeMineFragment onViewCreated开始");
            executor = Executors.newSingleThreadExecutor();
            
            android.util.Log.d("HomeMineFragment", "开始initViews...");
            initViews(view);
            android.util.Log.d("HomeMineFragment", "initViews完成");
            
            android.util.Log.d("HomeMineFragment", "开始setupNetTabs...");
            setupNetTabs(view);
            android.util.Log.d("HomeMineFragment", "setupNetTabs完成");
            
            android.util.Log.d("HomeMineFragment", "开始setupReturnTabs...");
            setupReturnTabs(view);
            android.util.Log.d("HomeMineFragment", "setupReturnTabs完成");
            
            android.util.Log.d("HomeMineFragment", "开始setupProfitTabs...");
            setupProfitTabs(view);
            android.util.Log.d("HomeMineFragment", "setupProfitTabs完成");
            
            android.util.Log.d("HomeMineFragment", "开始setupChart...");
            setupChart(netValueChart);
            android.util.Log.d("HomeMineFragment", "setupChart完成");
            
            android.util.Log.d("HomeMineFragment", "开始setupReturnChart...");
            setupReturnChart(chartReturnRate);
            android.util.Log.d("HomeMineFragment", "setupReturnChart完成");
            
            android.util.Log.d("HomeMineFragment", "开始setupRecyclerView...");
            setupRecyclerView();
            android.util.Log.d("HomeMineFragment", "setupRecyclerView完成");
            
            android.util.Log.d("HomeMineFragment", "开始loadData...");
            loadData();
            android.util.Log.d("HomeMineFragment", "loadData已启动");
            
            android.util.Log.d("HomeMineFragment", "HomeMineFragment onViewCreated完成");
        } catch (Exception e) {
            android.util.Log.e("HomeMineFragment", "HomeMineFragment初始化异常", e);
            e.printStackTrace();
        }
    }
    
    private void initViews(View view) {
        try {
            tvTotalAsset = view.findViewById(R.id.tvTotalAsset);
            tvDailyProfit = view.findViewById(R.id.tvDailyProfit);
            tvDailyRate = view.findViewById(R.id.tvDailyRate);
            tvDailyProfitCalendar = view.findViewById(R.id.tvDailyProfitCalendar);
            tvWeeklyProfit = view.findViewById(R.id.tvWeeklyProfit);
            tvMonthlyProfit = view.findViewById(R.id.tvMonthlyProfit);
            tvOverviewMarketValue = view.findViewById(R.id.tvOverviewMarketValue);
            tvOverviewHoldingProfit = view.findViewById(R.id.tvOverviewHoldingProfit);
            tvOverviewCumulativeProfit = view.findViewById(R.id.tvOverviewCumulativeProfit);
            tvOverviewPrincipal = view.findViewById(R.id.tvOverviewPrincipal);
            tvMyReturn = view.findViewById(R.id.tvMyReturn);
            tvMyDailyReturn = view.findViewById(R.id.tvMyDailyReturn);
            tvShanghaiReturn = view.findViewById(R.id.tvShanghaiReturn);
            tvShanghaiDailyReturn = view.findViewById(R.id.tvShanghaiDailyReturn);
            tvOutperform = view.findViewById(R.id.tvOutperform);
            tvSelectedDate = view.findViewById(R.id.tvSelectedDate);
            netValueChart = view.findViewById(R.id.netValueChart);
            chartReturnRate = view.findViewById(R.id.chartReturnRate);
            rvAssets = view.findViewById(R.id.rvAssets);
            llCustomDateRange = view.findViewById(R.id.llCustomDateRange);
            etReturnStartDate = view.findViewById(R.id.etReturnStartDate);
            etReturnEndDate = view.findViewById(R.id.etReturnEndDate);
            tvApplyCustomRange = view.findViewById(R.id.tvApplyCustomRange);
            tabReturnCustom = view.findViewById(R.id.tabReturnCustom);
            llAssetPagination = view.findViewById(R.id.llAssetPagination);
            tvAssetPrevPage = view.findViewById(R.id.tvAssetPrevPage);
            etAssetPageNum = view.findViewById(R.id.etAssetPageNum);
            tvAssetTotalPages = view.findViewById(R.id.tvAssetTotalPages);
            tvAssetGoPage = view.findViewById(R.id.tvAssetGoPage);
            tvAssetNextPage = view.findViewById(R.id.tvAssetNextPage);
            tvMoreAssets = view.findViewById(R.id.tvMoreAssets);
            rvMonthProfit = view.findViewById(R.id.rvMonthProfit);
            rvYearProfit = view.findViewById(R.id.rvYearProfit);
            rvDayCalendarWeeks = view.findViewById(R.id.rvDayCalendarWeeks);
            tvPrevMonth = view.findViewById(R.id.tvPrevMonth);
            tvNextMonth = view.findViewById(R.id.tvNextMonth);
            tvPrevYear = view.findViewById(R.id.tvPrevYear);
            tvNextYear = view.findViewById(R.id.tvNextYear);
            spinnerMonthSelect = view.findViewById(R.id.spinnerMonthSelect);
            spinnerYearSelect = view.findViewById(R.id.spinnerYearSelect);
            
            tvShanghaiName = view.findViewById(R.id.tvShanghaiName);
            tvShanghaiPrice = view.findViewById(R.id.tvShanghaiPrice);
            tvShanghaiChange = view.findViewById(R.id.tvShanghaiChange);
            tvShenzhenName = view.findViewById(R.id.tvShenzhenName);
            tvShenzhenPrice = view.findViewById(R.id.tvShenzhenPrice);
            tvShenzhenChange = view.findViewById(R.id.tvShenzhenChange);
            tvChuangyeName = view.findViewById(R.id.tvChuangyeName);
            tvChuangyePrice = view.findViewById(R.id.tvChuangyePrice);
            tvChuangyeChange = view.findViewById(R.id.tvChuangyeChange);
            tvBeijingName = view.findViewById(R.id.tvBeijingName);
            tvBeijingPrice = view.findViewById(R.id.tvBeijingPrice);
            tvBeijingChange = view.findViewById(R.id.tvBeijingChange);
        } catch (Exception e) {
            android.util.Log.e("HomeMineFragment", "initViews异常", e);
        }
        
        if (tvAssetPrevPage != null) {
            tvAssetPrevPage.setOnClickListener(v -> {
                if (hasPrev && currentPage > 1) {
                    currentPage--;
                    loadData(currentPage);
                }
            });
        }
        
        if (tvAssetNextPage != null) {
            tvAssetNextPage.setOnClickListener(v -> {
                if (hasNext && currentPage < totalPages) {
                    currentPage++;
                    loadData(currentPage);
                }
            });
        }
        
        if (tvAssetGoPage != null) {
            tvAssetGoPage.setOnClickListener(v -> {
                try {
                    String pageStr = etAssetPageNum.getText().toString();
                    int page = Integer.parseInt(pageStr);
                    if (page >= 1 && page <= totalPages) {
                        currentPage = page;
                        loadData(currentPage);
                    } else {
                        Toast.makeText(requireContext(), "请输入有效的页码", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(requireContext(), "请输入有效的页码", Toast.LENGTH_SHORT).show();
                }
            });
        }
        
        if (tvPrevMonth != null) {
            tvPrevMonth.setOnClickListener(v -> {
                if (currentMonthIndex < dailyProfitDataList.size() - 1) {
                    currentMonthIndex++;
                    updateDayCalendar();
                }
            });
        }
        
        if (tvNextMonth != null) {
            tvNextMonth.setOnClickListener(v -> {
                if (currentMonthIndex > 0) {
                    currentMonthIndex--;
                    updateDayCalendar();
                }
            });
        }
        
        if (tvPrevYear != null) {
            tvPrevYear.setOnClickListener(v -> {
                if (currentYearIndex < yearlyProfitDataList.size() - 1) {
                    currentYearIndex++;
                    updateMonthGrid();
                }
            });
        }
        
        if (tvNextYear != null) {
            tvNextYear.setOnClickListener(v -> {
                if (currentYearIndex > 0) {
                    currentYearIndex--;
                    updateMonthGrid();
                }
            });
        }
        
        if (spinnerMonthSelect != null) {
            spinnerMonthSelect.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                    currentMonthIndex = position;
                    updateDayCalendar();
                }
                
                @Override
                public void onNothingSelected(android.widget.AdapterView<?> parent) {
                }
            });
        }
        
        if (spinnerYearSelect != null) {
            spinnerYearSelect.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                    currentYearIndex = position;
                    updateMonthGrid();
                }
                
                @Override
                public void onNothingSelected(android.widget.AdapterView<?> parent) {
                }
            });
        }
    }
    
    private void setupNetTabs(View view) {
        try {
            TextView tab1m = view.findViewById(R.id.tabNet1m);
            TextView tab3m = view.findViewById(R.id.tabNet3m);
            TextView tab6m = view.findViewById(R.id.tabNet6m);
            TextView tab1y = view.findViewById(R.id.tabNet1y);
            TextView tabAll = view.findViewById(R.id.tabNetAll);
            
            View.OnClickListener tabClickListener = v -> {
                try {
                    String period = "6m";
                    if (v.getId() == R.id.tabNet1m) {
                        period = "1m";
                    } else if (v.getId() == R.id.tabNet3m) {
                        period = "3m";
                    } else if (v.getId() == R.id.tabNet6m) {
                        period = "6m";
                    } else if (v.getId() == R.id.tabNet1y) {
                        period = "1y";
                    } else if (v.getId() == R.id.tabNetAll) {
                        period = "all";
                    }
                    
                    if (!currentNetPeriod.equals(period)) {
                        currentNetPeriod = period;
                        updateNetTabStyles(view, period);
                        loadNetChartData(period);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            };
            
            if (tab1m != null) tab1m.setOnClickListener(tabClickListener);
            if (tab3m != null) tab3m.setOnClickListener(tabClickListener);
            if (tab6m != null) tab6m.setOnClickListener(tabClickListener);
            if (tab1y != null) tab1y.setOnClickListener(tabClickListener);
            if (tabAll != null) tabAll.setOnClickListener(tabClickListener);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void setupReturnTabs(View view) {
        try {
            TextView tabThisMonth = view.findViewById(R.id.tabReturnThisMonth);
            TextView tabLastMonth = view.findViewById(R.id.tabReturnLastMonth);
            TextView tabThisYear = view.findViewById(R.id.tabReturnThisYear);
            TextView tabAll = view.findViewById(R.id.tabReturnAll);
            
            View.OnClickListener tabClickListener = v -> {
                try {
                    String period = "this_month";
                    if (v.getId() == R.id.tabReturnThisMonth) {
                        period = "this_month";
                        llCustomDateRange.setVisibility(View.GONE);
                    } else if (v.getId() == R.id.tabReturnLastMonth) {
                        period = "last_month";
                        llCustomDateRange.setVisibility(View.GONE);
                    } else if (v.getId() == R.id.tabReturnThisYear) {
                        period = "this_year";
                        llCustomDateRange.setVisibility(View.GONE);
                    } else if (v.getId() == R.id.tabReturnAll) {
                        period = "all";
                        llCustomDateRange.setVisibility(View.GONE);
                    } else if (v.getId() == R.id.tabReturnCustom) {
                        period = "custom";
                        llCustomDateRange.setVisibility(View.VISIBLE);
                    }
                    
                    if (!currentReturnPeriod.equals(period)) {
                        currentReturnPeriod = period;
                        updateReturnTabStyles(view, period);
                        if (!period.equals("custom")) {
                            loadReturnChartData(period, null, null);
                        }
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            };
            
            if (tabThisMonth != null) tabThisMonth.setOnClickListener(tabClickListener);
            if (tabLastMonth != null) tabLastMonth.setOnClickListener(tabClickListener);
            if (tabThisYear != null) tabThisYear.setOnClickListener(tabClickListener);
            if (tabAll != null) tabAll.setOnClickListener(tabClickListener);
            if (tabReturnCustom != null) tabReturnCustom.setOnClickListener(tabClickListener);
            
            if (etReturnStartDate != null) {
                etReturnStartDate.setOnClickListener(v -> showDatePickerDialog(true));
            }
            
            if (etReturnEndDate != null) {
                etReturnEndDate.setOnClickListener(v -> showDatePickerDialog(false));
            }
            
            if (tvApplyCustomRange != null) {
                tvApplyCustomRange.setOnClickListener(v -> {
                    if (customStartDate != null && customEndDate != null) {
                        loadReturnChartData("custom", customStartDate, customEndDate);
                    } else {
                        Toast.makeText(requireContext(), "请选择起始日期和结束日期", Toast.LENGTH_SHORT).show();
                    }
                });
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void showDatePickerDialog(boolean isStartDate) {
        Calendar calendar = Calendar.getInstance();
        DatePickerDialog datePickerDialog = new DatePickerDialog(
                requireContext(),
                (view, year, month, dayOfMonth) -> {
                    Calendar selectedDate = Calendar.getInstance();
                    selectedDate.set(year, month, dayOfMonth);
                    String dateStr = dateFormat.format(selectedDate.getTime());
                    if (isStartDate) {
                        customStartDate = dateStr;
                        etReturnStartDate.setText(dateStr);
                    } else {
                        customEndDate = dateStr;
                        etReturnEndDate.setText(dateStr);
                    }
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.show();
    }
    
    private void setupProfitTabs(View view) {
        try {
            TextView tabProfitDay = view.findViewById(R.id.tabProfitDay);
            TextView tabProfitMonth = view.findViewById(R.id.tabProfitMonth);
            TextView tabProfitYear = view.findViewById(R.id.tabProfitYear);
            
            View.OnClickListener tabClickListener = v -> {
                try {
                    String tab = "day";
                    if (v.getId() == R.id.tabProfitDay) {
                        tab = "day";
                    } else if (v.getId() == R.id.tabProfitMonth) {
                        tab = "month";
                    } else if (v.getId() == R.id.tabProfitYear) {
                        tab = "year";
                    }
                    
                    if (!currentProfitTab.equals(tab)) {
                        currentProfitTab = tab;
                        updateProfitTabStyles(view, tab);
                        updateProfitDetailUI(tab);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            };
            
            if (tabProfitDay != null) tabProfitDay.setOnClickListener(tabClickListener);
            if (tabProfitMonth != null) tabProfitMonth.setOnClickListener(tabClickListener);
            if (tabProfitYear != null) tabProfitYear.setOnClickListener(tabClickListener);
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void updateProfitTabStyles(View view, String selectedTab) {
        try {
            TextView tabProfitDay = view.findViewById(R.id.tabProfitDay);
            TextView tabProfitMonth = view.findViewById(R.id.tabProfitMonth);
            TextView tabProfitYear = view.findViewById(R.id.tabProfitYear);
            
            setTabStyle(tabProfitDay, "day".equals(selectedTab));
            setTabStyle(tabProfitMonth, "month".equals(selectedTab));
            setTabStyle(tabProfitYear, "year".equals(selectedTab));
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @SuppressWarnings("unchecked")
    private void updateProfitDetailUI(String tab) {
        try {
            LinearLayout llDayProfit = requireView().findViewById(R.id.llDayProfit);
            LinearLayout llMonthProfit = requireView().findViewById(R.id.llMonthProfit);
            LinearLayout llYearProfit = requireView().findViewById(R.id.llYearProfit);
            
            if (llDayProfit != null) llDayProfit.setVisibility("day".equals(tab) ? View.VISIBLE : View.GONE);
            if (llMonthProfit != null) llMonthProfit.setVisibility("month".equals(tab) ? View.VISIBLE : View.GONE);
            if (llYearProfit != null) llYearProfit.setVisibility("year".equals(tab) ? View.VISIBLE : View.GONE);
            
            if (profitDetailData == null) return;
            
            if ("day".equals(tab)) {
                updateDayCalendar();
            }
            
            if ("month".equals(tab)) {
                updateMonthGrid();
            }
            
            if ("year".equals(tab)) {
                updateYearGrid();
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @SuppressWarnings("unchecked")
    private void updateDayCalendar() {
        try {
            if (profitDetailData == null) return;
            
            List<?> dailyData = (List<?>) profitDetailData.get("dailyProfitData");
            if (dailyData == null || dailyData.isEmpty()) return;
            
            dailyProfitDataList = new ArrayList<>();
            for (Object item : dailyData) {
                if (item instanceof Map) {
                    dailyProfitDataList.add((Map<String, Object>) item);
                }
            }
            
            List<String> monthOptions = new ArrayList<>();
            for (Map<String, Object> monthData : dailyProfitDataList) {
                String year = monthData.get("year") != null ? monthData.get("year").toString() : "";
                String month = monthData.get("month") != null ? monthData.get("month").toString() : "";
                monthOptions.add(year + "年" + month + "月");
            }
            
            if (spinnerMonthSelect != null) {
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                    requireContext(),
                    android.R.layout.simple_spinner_item,
                    monthOptions
                );
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinnerMonthSelect.setAdapter(adapter);
                spinnerMonthSelect.setSelection(currentMonthIndex);
            }
            
            if (currentMonthIndex >= dailyProfitDataList.size()) {
                currentMonthIndex = 0;
            }
            
            Map<String, Object> currentMonthData = dailyProfitDataList.get(currentMonthIndex);
            List<DailyProfitWeek> weekList = new ArrayList<>();
            
            List<?> calendarData = (List<?>) currentMonthData.get("calendar");
            if (calendarData != null) {
                for (Object weekObj : calendarData) {
                    if (weekObj instanceof Map) {
                        Map<String, Object> weekMap = (Map<String, Object>) weekObj;
                        DailyProfitWeek week = new DailyProfitWeek();
                        
                        List<DailyProfitDay> days = new ArrayList<>();
                        for (int i = 1; i <= 5; i++) {
                            Object dayObj = weekMap.get(String.valueOf(i));
                            if (dayObj instanceof Map) {
                                Map<String, Object> dayMap = (Map<String, Object>) dayObj;
                                DailyProfitDay day = new DailyProfitDay();
                                
                                if (dayMap.containsKey("day")) {
                                    Object dayNumObj = dayMap.get("day");
                                    if (dayNumObj instanceof Number) {
                                        day.setDay(((Number) dayNumObj).intValue());
                                    }
                                }
                                if (dayMap.containsKey("profit")) {
                                    Object profitObj = dayMap.get("profit");
                                    if (profitObj instanceof Number) {
                                        day.setProfit(((Number) profitObj).doubleValue());
                                    }
                                }
                                if (dayMap.containsKey("is_current_month")) {
                                    Object isCurrentMonthObj = dayMap.get("is_current_month");
                                    if (isCurrentMonthObj instanceof Boolean) {
                                        day.setCurrentMonth((Boolean) isCurrentMonthObj);
                                    }
                                }
                                
                                days.add(day);
                            } else {
                                days.add(null);
                            }
                        }
                        week.setDays(days);
                        
                        if (weekMap.containsKey("week")) {
                            Object weekProfitObj = weekMap.get("week");
                            if (weekProfitObj instanceof Number) {
                                week.setWeekProfit(((Number) weekProfitObj).doubleValue());
                            }
                        }
                        
                        weekList.add(week);
                    }
                }
            }
            
            if (dailyProfitWeekAdapter != null) {
                dailyProfitWeekAdapter.setData(weekList);
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @SuppressWarnings("unchecked")
    private void updateMonthGrid() {
        try {
            if (profitDetailData == null) return;
            
            List<?> yearlyData = (List<?>) profitDetailData.get("yearlyProfitData");
            if (yearlyData == null || yearlyData.isEmpty()) return;
            
            yearlyProfitDataList = new ArrayList<>();
            for (Object item : yearlyData) {
                if (item instanceof Map) {
                    yearlyProfitDataList.add((Map<String, Object>) item);
                }
            }
            
            List<String> yearOptions = new ArrayList<>();
            for (Map<String, Object> yearData : yearlyProfitDataList) {
                String year = yearData.get("year") != null ? yearData.get("year").toString() : "";
                yearOptions.add(year + "年");
            }
            
            if (spinnerYearSelect != null) {
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                    requireContext(),
                    android.R.layout.simple_spinner_item,
                    yearOptions
                );
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                spinnerYearSelect.setAdapter(adapter);
                spinnerYearSelect.setSelection(currentYearIndex);
            }
            
            if (currentYearIndex >= yearlyProfitDataList.size()) {
                currentYearIndex = 0;
            }
            
            Map<String, Object> currentYearData = yearlyProfitDataList.get(currentYearIndex);
            String targetYear = currentYearData.get("year") != null ? currentYearData.get("year").toString() : "";
            
            List<?> monthlyData = (List<?>) profitDetailData.get("monthlyProfitData");
            Map<String, Double> monthProfitMap = new HashMap<>();
            if (monthlyData != null) {
                for (Object item : monthlyData) {
                    if (item instanceof Map) {
                        Map<String, Object> itemMap = (Map<String, Object>) item;
                        String yearMonth = itemMap.get("year_month") != null ? itemMap.get("year_month").toString() : "";
                        if (yearMonth.startsWith(targetYear)) {
                            int month = Integer.parseInt(yearMonth.substring(5, 7));
                            Object profitObj = itemMap.get("profit");
                            double profit = profitObj instanceof Number ? ((Number) profitObj).doubleValue() : 0;
                            monthProfitMap.put(String.valueOf(month), profit);
                        }
                    }
                }
            }
            
            List<List<MonthlyProfitGridAdapter.MonthData>> gridData = new ArrayList<>();
            int[][] quarters = {{1, 2, 3, 4}, {5, 6, 7, 8}, {9, 10, 11, 12}};
            
            for (int[] quarter : quarters) {
                List<MonthlyProfitGridAdapter.MonthData> row = new ArrayList<>();
                for (int month : quarter) {
                    double profit = monthProfitMap.containsKey(String.valueOf(month)) ? 
                        monthProfitMap.get(String.valueOf(month)) : 0;
                    row.add(new MonthlyProfitGridAdapter.MonthData(month, profit));
                }
                gridData.add(row);
            }
            
            if (monthlyProfitGridAdapter != null) {
                monthlyProfitGridAdapter.setData(gridData);
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @SuppressWarnings("unchecked")
    private void updateYearGrid() {
        try {
            if (profitDetailData == null) return;
            
            List<?> yearlyData = (List<?>) profitDetailData.get("yearlyProfitData");
            if (yearlyData == null || yearlyData.isEmpty()) return;
            
            yearlyProfitDataList = new ArrayList<>();
            for (Object item : yearlyData) {
                if (item instanceof Map) {
                    yearlyProfitDataList.add((Map<String, Object>) item);
                }
            }
            
            List<List<YearlyProfitGridAdapter.YearData>> gridData = new ArrayList<>();
            List<YearlyProfitGridAdapter.YearData> currentRow = new ArrayList<>();
            
            for (Map<String, Object> yearData : yearlyProfitDataList) {
                String year = yearData.get("year") != null ? yearData.get("year").toString() : "";
                double profit = 0;
                if (yearData.containsKey("profit")) {
                    Object profitObj = yearData.get("profit");
                    profit = profitObj instanceof Number ? ((Number) profitObj).doubleValue() : 0;
                }
                
                currentRow.add(new YearlyProfitGridAdapter.YearData(year, profit));
                
                if (currentRow.size() == 4) {
                    gridData.add(new ArrayList<>(currentRow));
                    currentRow.clear();
                }
            }
            
            if (!currentRow.isEmpty()) {
                gridData.add(currentRow);
            }
            
            if (yearlyProfitGridAdapter != null) {
                yearlyProfitGridAdapter.setData(gridData);
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void updateNetTabStyles(View view, String selectedPeriod) {
        try {
            TextView tab1m = view.findViewById(R.id.tabNet1m);
            TextView tab3m = view.findViewById(R.id.tabNet3m);
            TextView tab6m = view.findViewById(R.id.tabNet6m);
            TextView tab1y = view.findViewById(R.id.tabNet1y);
            TextView tabAll = view.findViewById(R.id.tabNetAll);
            
            setTabStyle(tab1m, "1m".equals(selectedPeriod));
            setTabStyle(tab3m, "3m".equals(selectedPeriod));
            setTabStyle(tab6m, "6m".equals(selectedPeriod));
            setTabStyle(tab1y, "1y".equals(selectedPeriod));
            setTabStyle(tabAll, "all".equals(selectedPeriod));
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void updateReturnTabStyles(View view, String selectedPeriod) {
        try {
            TextView tabThisMonth = view.findViewById(R.id.tabReturnThisMonth);
            TextView tabLastMonth = view.findViewById(R.id.tabReturnLastMonth);
            TextView tabThisYear = view.findViewById(R.id.tabReturnThisYear);
            TextView tabAll = view.findViewById(R.id.tabReturnAll);
            TextView tabCustom = view.findViewById(R.id.tabReturnCustom);
            
            setTabStyle(tabThisMonth, "this_month".equals(selectedPeriod));
            setTabStyle(tabLastMonth, "last_month".equals(selectedPeriod));
            setTabStyle(tabThisYear, "this_year".equals(selectedPeriod));
            setTabStyle(tabAll, "all".equals(selectedPeriod));
            setTabStyle(tabCustom, "custom".equals(selectedPeriod));
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void setTabStyle(TextView tab, boolean isSelected) {
        if (tab == null) return;
        
        if (isSelected) {
            tab.setBackgroundResource(R.drawable.bg_tab_selected);
            tab.setTextColor(Color.WHITE);
        } else {
            tab.setBackgroundResource(R.drawable.bg_tab_unselected);
            tab.setTextColor(tab.getContext().getResources().getColor(R.color.text_secondary));
        }
    }
    
    private void setupChart(LineChart chart) {
        if (chart == null) return;
        
        chart.setDrawGridBackground(false);
        chart.setDrawBorders(false);
        chart.getDescription().setEnabled(false);
        chart.setTouchEnabled(true);
        chart.setDragEnabled(true);
        chart.setScaleEnabled(false);
        chart.setPinchZoom(false);
        
        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setTextColor(Color.parseColor("#757575"));
        xAxis.setTextSize(10f);
        
        YAxis leftAxis = chart.getAxisLeft();
        leftAxis.setDrawGridLines(true);
        leftAxis.setGridColor(Color.parseColor("#E0E0E0"));
        leftAxis.setTextColor(Color.parseColor("#757575"));
        leftAxis.setTextSize(10f);
        
        chart.getAxisRight().setEnabled(false);
        chart.getLegend().setEnabled(false);
    }
    
    private void setupReturnChart(LineChart chart) {
        if (chart == null) return;
        
        chart.setDrawGridBackground(false);
        chart.setDrawBorders(false);
        chart.getDescription().setEnabled(false);
        chart.setTouchEnabled(true);
        chart.setDragEnabled(true);
        chart.setScaleEnabled(false);
        chart.setPinchZoom(false);
        
        XAxis xAxis = chart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setDrawGridLines(false);
        xAxis.setTextColor(Color.parseColor("#757575"));
        xAxis.setTextSize(10f);
        
        YAxis leftAxis = chart.getAxisLeft();
        leftAxis.setDrawGridLines(true);
        leftAxis.setGridColor(Color.parseColor("#E0E0E0"));
        leftAxis.setTextColor(Color.parseColor("#757575"));
        leftAxis.setTextSize(10f);
        
        chart.getAxisRight().setEnabled(false);
        
        Legend legend = chart.getLegend();
        legend.setEnabled(true);
        legend.setTextColor(Color.parseColor("#757575"));
        legend.setTextSize(10f);
        legend.setVerticalAlignment(Legend.LegendVerticalAlignment.TOP);
        legend.setHorizontalAlignment(Legend.LegendHorizontalAlignment.RIGHT);
        
        chart.setOnChartValueSelectedListener(new com.github.mikephil.charting.listener.OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(com.github.mikephil.charting.data.Entry e, com.github.mikephil.charting.highlight.Highlight h) {
                updateSelectedDateReturn((int) e.getX());
            }
            
            @Override
            public void onNothingSelected() {
                updateReturnChartUI();
            }
        });
    }
    
    private void updateSelectedDateReturn(int index) {
        try {
            Double myCumulativeReturn = null;
            Double myDailyReturn = null;
            Double shanghaiCumulativeReturn = null;
            Double shanghaiDailyReturn = null;
            Double outperform = null;
            
            if (index >= 0 && index < myReturnsList.size()) {
                myCumulativeReturn = myReturnsList.get(index);
            }
            if (index >= 0 && index < myDailyReturnsList.size()) {
                myDailyReturn = myDailyReturnsList.get(index);
                // 如果是最后一个索引，使用latestCalculatedDailyRate
                if (index == myDailyReturnsList.size() - 1 && latestCalculatedDailyRate != 0.0) {
                    myDailyReturn = latestCalculatedDailyRate;
                }
            }
            if (index >= 0 && index < shanghaiReturnsList.size()) {
                shanghaiCumulativeReturn = shanghaiReturnsList.get(index);
            }
            if (index >= 0 && index < shanghaiDailyReturnsList.size()) {
                shanghaiDailyReturn = shanghaiDailyReturnsList.get(index);
            }
            
            if (myCumulativeReturn != null && shanghaiCumulativeReturn != null) {
                outperform = myCumulativeReturn - shanghaiCumulativeReturn;
            }
            
            if (myCumulativeReturn != null && tvMyReturn != null) {
                tvMyReturn.setText(FormatUtils.formatPercentWithSign(myCumulativeReturn));
                tvMyReturn.setTextColor((int) FormatUtils.getColorByValue(myCumulativeReturn));
            }
            if (myDailyReturn != null && tvMyDailyReturn != null) {
                tvMyDailyReturn.setText(FormatUtils.formatPercentWithSign(myDailyReturn));
                tvMyDailyReturn.setTextColor((int) FormatUtils.getColorByValue(myDailyReturn));
            }
            if (shanghaiCumulativeReturn != null && tvShanghaiReturn != null) {
                tvShanghaiReturn.setText(FormatUtils.formatPercentWithSign(shanghaiCumulativeReturn));
                tvShanghaiReturn.setTextColor((int) FormatUtils.getColorByValue(shanghaiCumulativeReturn));
            }
            if (shanghaiDailyReturn != null && tvShanghaiDailyReturn != null) {
                tvShanghaiDailyReturn.setText(FormatUtils.formatPercentWithSign(shanghaiDailyReturn));
                tvShanghaiDailyReturn.setTextColor((int) FormatUtils.getColorByValue(shanghaiDailyReturn));
            }
            if (outperform != null && tvOutperform != null) {
                tvOutperform.setText("跑赢大盘  " + FormatUtils.formatPercentWithSign(outperform));
                tvOutperform.setTextColor((int) FormatUtils.getColorByValue(outperform));
            }
            if (index >= 0 && index < returnDateLabels.size() && tvSelectedDate != null) {
                tvSelectedDate.setText(returnDateLabels.get(index));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void updateReturnChartUI() {
        try {
            if (tvMyReturn != null) {
                tvMyReturn.setText(FormatUtils.formatPercentWithSign(defaultMyCumulativeReturn));
                tvMyReturn.setTextColor((int) FormatUtils.getColorByValue(defaultMyCumulativeReturn));
            }
            if (tvMyDailyReturn != null) {
                tvMyDailyReturn.setText(FormatUtils.formatPercentWithSign(defaultMyDailyReturn));
                tvMyDailyReturn.setTextColor((int) FormatUtils.getColorByValue(defaultMyDailyReturn));
            }
            if (tvShanghaiReturn != null) {
                tvShanghaiReturn.setText(FormatUtils.formatPercentWithSign(defaultShanghaiCumulativeReturn));
                tvShanghaiReturn.setTextColor((int) FormatUtils.getColorByValue(defaultShanghaiCumulativeReturn));
            }
            if (tvShanghaiDailyReturn != null) {
                tvShanghaiDailyReturn.setText(FormatUtils.formatPercentWithSign(defaultShanghaiDailyReturn));
                tvShanghaiDailyReturn.setTextColor((int) FormatUtils.getColorByValue(defaultShanghaiDailyReturn));
            }
            if (tvOutperform != null) {
                tvOutperform.setText("跑赢大盘  " + FormatUtils.formatPercentWithSign(defaultOutperform));
                tvOutperform.setTextColor((int) FormatUtils.getColorByValue(defaultOutperform));
            }
            // 取消选择时，显示最后一个日期（当前最新数据对应的日期）
            if (tvSelectedDate != null && !returnDateLabels.isEmpty()) {
                tvSelectedDate.setText(returnDateLabels.get(returnDateLabels.size() - 1));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void setupRecyclerView() {
        assetAdapter = new AssetAdapter();
        rvAssets.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvAssets.setAdapter(assetAdapter);
        if (tvMoreAssets != null) {
            tvMoreAssets.setOnClickListener(v -> {
                try {
                    startActivity(new android.content.Intent(requireContext(), AssetRecordsActivity.class));
                } catch (Exception e) {
                    e.printStackTrace();
                }
            });
        }
        
        assetAdapter.setOnItemLongClickListener((asset, position) -> {
            showDeleteConfirmDialog(asset, position);
        });
        
        dailyProfitWeekAdapter = new DailyProfitWeekAdapter();
        if (rvDayCalendarWeeks != null) {
            rvDayCalendarWeeks.setLayoutManager(new LinearLayoutManager(requireContext()));
            rvDayCalendarWeeks.setAdapter(dailyProfitWeekAdapter);
        }
        
        monthlyProfitGridAdapter = new MonthlyProfitGridAdapter();
        if (rvMonthProfit != null) {
            rvMonthProfit.setLayoutManager(new LinearLayoutManager(requireContext()));
            rvMonthProfit.setAdapter(monthlyProfitGridAdapter);
        }
        
        yearlyProfitGridAdapter = new YearlyProfitGridAdapter();
        if (rvYearProfit != null) {
            rvYearProfit.setLayoutManager(new LinearLayoutManager(requireContext()));
            rvYearProfit.setAdapter(yearlyProfitGridAdapter);
        }
    }
    
    private void loadData() {
        loadData(currentPage);
    }
    
    public void refreshData() {
        loadData();
    }
    
    private void loadData(int page) {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> response = ApiService.getAssets(page);
                if (response.isSuccess() && response.getData() != null) {
                    requireActivity().runOnUiThread(() -> {
                        updateUI(response.getData());
                        // 翻页后滚动到列表顶部
                        if (rvAssets != null) {
                            rvAssets.scrollToPosition(0);
                        }
                    });
                }
                
                ApiResponse<Map<String, Object>> chartResponse = ApiService.getNetValueChart(currentNetPeriod);
                if (chartResponse.isSuccess() && chartResponse.getData() != null) {
                    requireActivity().runOnUiThread(() -> {
                        updateNetValueChart(chartResponse.getData());
                    });
                }
                
                ApiResponse<Map<String, Object>> returnResponse = ApiService.getReturnChart(currentReturnPeriod, null, null);
                if (returnResponse.isSuccess() && returnResponse.getData() != null) {
                    requireActivity().runOnUiThread(() -> {
                        updateReturnChart(returnResponse.getData());
                    });
                }
                
                ApiResponse<Map<String, Object>> profitResponse = ApiService.getProfitDetail();
                double cumulativeProfit = 0;
                if (profitResponse.isSuccess() && profitResponse.getData() != null) {
                    cumulativeProfit = calcCumulativeProfit(profitResponse.getData());
                    final double cumulative = cumulativeProfit;
                    requireActivity().runOnUiThread(() -> {
                        profitDetailData = profitResponse.getData();
                        updateProfitDetailUI(currentProfitTab);
                        updateOverviewStatsUI(null, null, cumulative, null);
                    });
                }

                loadOverviewExtras(cumulativeProfit);
                loadIndices();
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private double calcCumulativeProfit(Map<String, Object> detail) {
        double total = 0;
        if (detail == null) {
            return total;
        }
        Object months = detail.get("dailyProfitData");
        if (months instanceof List) {
            for (Object item : (List<?>) months) {
                if (item instanceof Map) {
                    total += doubleValue(((Map<?, ?>) item).get("profit"));
                }
            }
        }
        return total;
    }

    @SuppressWarnings("unchecked")
    private void loadOverviewExtras(double cumulativeProfit) {
        try {
            double marketValue = 0;
            double holdingProfit = 0;
            java.util.Set<String> codes = new java.util.HashSet<>();

            ApiResponse<List<Map<String, Object>>> stockResp = ApiService.getHoldings();
            if (stockResp != null && stockResp.isSuccess() && stockResp.getData() != null) {
                for (Map<String, Object> item : stockResp.getData()) {
                    double shares = doubleValue(item.get("total_shares"));
                    if (shares <= 0) {
                        continue;
                    }
                    double currentPrice = doubleValue(item.get("current_price"));
                    double value = doubleValue(item.get("market_value"));
                    if (value == 0) {
                        value = shares * currentPrice;
                    }
                    double profit = doubleValue(item.get("profit"));
                    marketValue += value;
                    holdingProfit += profit;
                    codes.add(normalizeCode(stringValue(item.get("stock_code"))));
                }
            }

            ApiResponse<TTradingPlansResult> tResp = ApiService.getTTradingPlans(null, "1");
            if (tResp != null && tResp.isSuccess() && tResp.getData() != null
                    && tResp.getData().plans != null) {
                for (TTradingPlan plan : tResp.getData().plans) {
                    String code = normalizeCode(plan.stockCode);
                    if (codes.contains(code)) {
                        continue;
                    }
                    marketValue += plan.positionQty * plan.currentPrice;
                    holdingProfit += plan.totalProfit;
                    codes.add(code);
                }
            }

            double principal = 0;
            ApiResponse<Map<String, Object>> fundResp = ApiService.getFundFlowStats();
            if (fundResp != null && fundResp.isSuccess() && fundResp.getData() != null) {
                principal = doubleValue(fundResp.getData().get("net_buy"));
            }

            final double mv = marketValue;
            final double hp = holdingProfit;
            final double principalValue = principal;
            requireActivity().runOnUiThread(() ->
                    updateOverviewStatsUI(mv, hp, cumulativeProfit, principalValue));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void updateOverviewStatsUI(Double marketValue, Double holdingProfit,
                                       double cumulativeProfit, Double principal) {
        if (marketValue != null && tvOverviewMarketValue != null) {
            tvOverviewMarketValue.setText("¥" + FormatUtils.formatMoney(marketValue));
        }
        if (holdingProfit != null && tvOverviewHoldingProfit != null) {
            tvOverviewHoldingProfit.setText(FormatUtils.formatMoneyWithSign(holdingProfit));
            tvOverviewHoldingProfit.setTextColor((int) FormatUtils.getColorByValue(holdingProfit));
        }
        if (tvOverviewCumulativeProfit != null) {
            tvOverviewCumulativeProfit.setText(FormatUtils.formatMoneyWithSign(cumulativeProfit));
            tvOverviewCumulativeProfit.setTextColor((int) FormatUtils.getColorByValue(cumulativeProfit));
        }
        if (principal != null && tvOverviewPrincipal != null) {
            tvOverviewPrincipal.setText("¥" + FormatUtils.formatMoney(principal));
        }
    }

    private String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private String stringValue(Object value) {
        return value instanceof String ? (String) value : "";
    }

    private double doubleValue(Object value) {
        return value instanceof Number ? ((Number) value).doubleValue() : 0;
    }

    private void loadNetChartData(String period) {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> chartResponse = ApiService.getNetValueChart(period);
                if (chartResponse.isSuccess() && chartResponse.getData() != null) {
                    requireActivity().runOnUiThread(() -> {
                        updateNetValueChart(chartResponse.getData());
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private void loadReturnChartData(String period, String startDate, String endDate) {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Object>> returnResponse = ApiService.getReturnChart(period, startDate, endDate);
                if (returnResponse.isSuccess() && returnResponse.getData() != null) {
                    requireActivity().runOnUiThread(() -> {
                        updateReturnChart(returnResponse.getData());
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    @SuppressWarnings("unchecked")
    private void updateUI(Map<String, Object> data) {
        try {
            List<DailyAsset> assets = new ArrayList<>();
            List<?> listRaw = (List<?>) data.get("list");
            if (listRaw != null) {
                for (Object item : listRaw) {
                    if (item instanceof Map) {
                        Map<String, Object> itemMap = (Map<String, Object>) item;
                        DailyAsset asset = new DailyAsset();
                        
                        if (itemMap.containsKey("id")) {
                            Object idObj = itemMap.get("id");
                            if (idObj instanceof Number) {
                                asset.setId(((Number) idObj).intValue());
                            }
                        }
                        if (itemMap.containsKey("userId")) {
                            Object userIdObj = itemMap.get("userId");
                            if (userIdObj instanceof Number) {
                                asset.setUserId(((Number) userIdObj).intValue());
                            }
                        }
                        if (itemMap.containsKey("assetDate")) {
                            Object assetDateObj = itemMap.get("assetDate");
                            if (assetDateObj != null) {
                                asset.setAssetDate(assetDateObj.toString());
                            }
                        }
                        if (itemMap.containsKey("totalAsset")) {
                            Object totalAssetObj = itemMap.get("totalAsset");
                            if (totalAssetObj instanceof Number) {
                                asset.setTotalAsset(((Number) totalAssetObj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("cash")) {
                            Object cashObj = itemMap.get("cash");
                            if (cashObj instanceof Number) {
                                asset.setCash(((Number) cashObj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("stockValue")) {
                            Object stockValueObj = itemMap.get("stockValue");
                            if (stockValueObj instanceof Number) {
                                asset.setStockValue(((Number) stockValueObj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("dailyProfit")) {
                            Object dailyProfitObj = itemMap.get("dailyProfit");
                            if (dailyProfitObj instanceof Number) {
                                asset.setDailyProfit(((Number) dailyProfitObj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("dailyRate")) {
                            Object dailyRateObj = itemMap.get("dailyRate");
                            if (dailyRateObj instanceof Number) {
                                asset.setDailyRate(((Number) dailyRateObj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("weeklyProfit")) {
                            Object weeklyProfitObj = itemMap.get("weeklyProfit");
                            if (weeklyProfitObj instanceof Number) {
                                asset.setWeeklyProfit(((Number) weeklyProfitObj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("monthlyProfit")) {
                            Object monthlyProfitObj = itemMap.get("monthlyProfit");
                            if (monthlyProfitObj instanceof Number) {
                                asset.setMonthlyProfit(((Number) monthlyProfitObj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("netValue")) {
                            Object netValueObj = itemMap.get("netValue");
                            if (netValueObj instanceof Number) {
                                asset.setNetValue(((Number) netValueObj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("calculatedDailyProfit")) {
                            Object obj = itemMap.get("calculatedDailyProfit");
                            if (obj instanceof Number) {
                                asset.setCalculatedDailyProfit(((Number) obj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("calculatedDailyRate")) {
                            Object obj = itemMap.get("calculatedDailyRate");
                            if (obj instanceof Number) {
                                asset.setCalculatedDailyRate(((Number) obj).doubleValue());
                            }
                        }
                        if (itemMap.containsKey("shanghaiIndexRate")) {
                            Object obj = itemMap.get("shanghaiIndexRate");
                            if (obj instanceof Number) {
                                asset.setShanghaiIndexRate(((Number) obj).doubleValue());
                            }
                        }
                        
                        assets.add(asset);
                    }
                }
            }
            
            Map<String, Object> pagination = (Map<String, Object>) data.get("pagination");
            
            if (assets.isEmpty()) return;
            
            if (pagination != null) {
                if (pagination.containsKey("currentPage")) {
                    Object obj = pagination.get("currentPage");
                    if (obj instanceof Number) {
                        currentPage = ((Number) obj).intValue();
                    }
                }
                if (pagination.containsKey("totalPages")) {
                    Object obj = pagination.get("totalPages");
                    if (obj instanceof Number) {
                        totalPages = ((Number) obj).intValue();
                    }
                }
                if (pagination.containsKey("total")) {
                    Object obj = pagination.get("total");
                    if (obj instanceof Number) {
                        totalCount = ((Number) obj).intValue();
                    }
                }
                if (pagination.containsKey("hasPrev")) {
                    Object obj = pagination.get("hasPrev");
                    if (obj instanceof Boolean) {
                        hasPrev = (Boolean) obj;
                    }
                }
                if (pagination.containsKey("hasNext")) {
                    Object obj = pagination.get("hasNext");
                    if (obj instanceof Boolean) {
                        hasNext = (Boolean) obj;
                    }
                }
            }
            
            DailyAsset latest = assets.get(0);
            tvTotalAsset.setText("¥" + FormatUtils.formatMoney(latest.getTotalAsset()));
            
            double dailyProfit = latest.getDailyProfit();
            tvDailyProfit.setText(FormatUtils.formatMoneyWithSign(dailyProfit));
            tvDailyProfit.setTextColor((int) FormatUtils.getColorByValue(dailyProfit));
            
            Double calculatedDailyRate = latest.getCalculatedDailyRate();
            double dailyRate = calculatedDailyRate != null && calculatedDailyRate != 0
                    ? calculatedDailyRate : latest.getDailyRate();
            latestCalculatedDailyRate = dailyRate;
            tvDailyRate.setText(FormatUtils.formatPercentWithSign(dailyRate));
            tvDailyRate.setTextColor((int) FormatUtils.getColorByValue(dailyRate));
            
            tvDailyProfitCalendar.setText(FormatUtils.formatMoneyWithSign(dailyProfit));
            tvDailyProfitCalendar.setTextColor((int) FormatUtils.getColorByValue(dailyProfit));
            
            // 优先从profitDetailData中获取周收益（网站端已经算好了）
            double weeklyProfit = getWeeklyProfitFromProfitDetailData();
            if (weeklyProfit == 0) {
                // 如果profitDetailData中没有，再使用数据库中的值
                weeklyProfit = latest.getWeeklyProfit();
                if (weeklyProfit == 0) {
                    // 如果还是0，再尝试累加过去7天的日收益
                    weeklyProfit = calculateWeeklyProfitFromDailyProfit(assets);
                }
            }
            if (tvWeeklyProfit != null) {
                tvWeeklyProfit.setText(FormatUtils.formatMoneyWithSign(weeklyProfit));
                tvWeeklyProfit.setTextColor((int) FormatUtils.getColorByValue(weeklyProfit));
            }
            
            double monthlyProfit = latest.getMonthlyProfit();
            tvMonthlyProfit.setText(FormatUtils.formatMoneyWithSign(monthlyProfit));
            tvMonthlyProfit.setTextColor((int) FormatUtils.getColorByValue(monthlyProfit));
            
            java.util.List<DailyAsset> homeAssets = assets.size() > 6
                    ? new java.util.ArrayList<>(assets.subList(0, 6)) : assets;
            assetAdapter.setData(homeAssets);
            if (tvMoreAssets != null) {
                tvMoreAssets.setText(totalCount > 6 ? "点击查看更多资产记录（共 " + totalCount + " 条）" : "点击查看更多资产记录");
            }
            
            updatePaginationUI();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private double getWeeklyProfitFromProfitDetailData() {
        try {
            if (profitDetailData == null) return 0;
            
            List<?> dailyData = (List<?>) profitDetailData.get("dailyProfitData");
            if (dailyData == null || dailyData.isEmpty()) return 0;
            
            Map<String, Object> firstMonth = null;
            for (Object item : dailyData) {
                if (item instanceof Map) {
                    firstMonth = (Map<String, Object>) item;
                    break;
                }
            }
            
            if (firstMonth == null) return 0;
            
            List<?> calendar = (List<?>) firstMonth.get("calendar");
            if (calendar == null || calendar.isEmpty()) return 0;
            
            double weeklyProfit = 0;
            
            for (int i = calendar.size() - 1; i >= 0; i--) {
                Object weekObj = calendar.get(i);
                if (weekObj instanceof Map) {
                    Map<String, Object> weekMap = (Map<String, Object>) weekObj;
                    
                    // 检查这一周是否有当前月份的日期
                    boolean hasCurrentMonthDay = false;
                    for (int j = 1; j <= 5; j++) {
                        Object dayObj = weekMap.get(String.valueOf(j));
                        if (dayObj instanceof Map) {
                            Map<String, Object> dayMap = (Map<String, Object>) dayObj;
                            Object isCurrentMonthObj = dayMap.get("is_current_month");
                            if (isCurrentMonthObj != null && Boolean.TRUE.equals(isCurrentMonthObj)) {
                                hasCurrentMonthDay = true;
                                break;
                            }
                        }
                    }
                    
                    // 如果这一周有当前月份的日期，并且有周收益数据
                    if (hasCurrentMonthDay && weekMap.containsKey("week")) {
                        Object weekProfitObj = weekMap.get("week");
                        if (weekProfitObj instanceof Number) {
                            weeklyProfit = ((Number) weekProfitObj).doubleValue();
                        }
                        // 找到第一个符合条件的就停止（从后往前找）
                        break;
                    }
                }
            }
            
            return weeklyProfit;
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return 0;
    }
    
    private double calculateWeeklyProfitFromDailyProfit(List<DailyAsset> assets) {
        try {
            if (assets == null || assets.isEmpty()) {
                return 0;
            }
            
            // 最新的资产记录
            DailyAsset latest = assets.get(0);
            if (latest == null || latest.getAssetDate() == null) {
                return 0;
            }
            
            // 解析最新日期
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd");
            java.util.Date latestDateObj = sdf.parse(latest.getAssetDate());
            long latestTimestamp = latestDateObj.getTime();
            
            double weeklyProfit = 0;
            
            // 累加过去7天的日收益（和网站端逻辑一致）
            for (DailyAsset asset : assets) {
                String assetDate = asset.getAssetDate();
                if (assetDate == null) {
                    continue;
                }
                
                try {
                    java.util.Date dateObj = sdf.parse(assetDate);
                    long timestamp = dateObj.getTime();
                    long diffDays = (latestTimestamp - timestamp) / (1000 * 60 * 60 * 24);
                    
                    // 如果在过去7天内（包括今天），累加日收益
                    if (diffDays >= 0 && diffDays < 7) {
                        // 使用calculatedDailyProfit，如果没有则用dailyProfit
                        Double calculatedDailyProfit = asset.getCalculatedDailyProfit();
                        double dailyProfit = calculatedDailyProfit != null ? calculatedDailyProfit : asset.getDailyProfit();
                        weeklyProfit += dailyProfit;
                    }
                } catch (Exception e) {
                    // 忽略日期解析错误
                }
            }
            
            return weeklyProfit;
            
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return 0;
    }
    
    private void updateWeeklyProfitFromProfitDetail() {
        try {
            if (profitDetailData == null) return;
            
            List<?> dailyData = (List<?>) profitDetailData.get("dailyProfitData");
            if (dailyData == null || dailyData.isEmpty()) return;
            
            Map<String, Object> firstMonth = null;
            for (Object item : dailyData) {
                if (item instanceof Map) {
                    firstMonth = (Map<String, Object>) item;
                    break;
                }
            }
            
            if (firstMonth == null) return;
            
            List<?> calendar = (List<?>) firstMonth.get("calendar");
            if (calendar == null || calendar.isEmpty()) return;
            
            double weeklyProfit = 0;
            
            for (Object weekObj : calendar) {
                if (weekObj instanceof Map) {
                    Map<String, Object> weekMap = (Map<String, Object>) weekObj;
                    
                    // 检查这一周是否有当前月份的日期
                    boolean hasCurrentMonthDay = false;
                    for (int i = 1; i <= 5; i++) {
                        Object dayObj = weekMap.get(String.valueOf(i));
                        if (dayObj instanceof Map) {
                            Map<String, Object> dayMap = (Map<String, Object>) dayObj;
                            Object isCurrentMonthObj = dayMap.get("is_current_month");
                            if (isCurrentMonthObj != null && Boolean.TRUE.equals(isCurrentMonthObj)) {
                                hasCurrentMonthDay = true;
                                break;
                            }
                        }
                    }
                    
                    // 如果这一周有当前月份的日期，并且有周收益数据
                    if (hasCurrentMonthDay && weekMap.containsKey("week")) {
                        Object weekProfitObj = weekMap.get("week");
                        if (weekProfitObj instanceof Number) {
                            weeklyProfit = ((Number) weekProfitObj).doubleValue();
                        }
                        // 继续循环，因为可能有多个周有当前月份的日期，取最后一个（最新的）
                    }
                }
            }
            
            if (tvWeeklyProfit != null) {
                tvWeeklyProfit.setText(FormatUtils.formatMoneyWithSign(weeklyProfit));
                tvWeeklyProfit.setTextColor((int) FormatUtils.getColorByValue(weeklyProfit));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    private void updatePaginationUI() {
        try {
            if (etAssetPageNum != null) {
                etAssetPageNum.setText(String.valueOf(currentPage));
            }
            
            if (tvAssetTotalPages != null) {
                tvAssetTotalPages.setText(String.valueOf(totalPages));
            }
            
            if (tvAssetPrevPage != null) {
                if (hasPrev && currentPage > 1) {
                    tvAssetPrevPage.setEnabled(true);
                    tvAssetPrevPage.setTextColor(getResources().getColor(R.color.text_primary));
                } else {
                    tvAssetPrevPage.setEnabled(false);
                    tvAssetPrevPage.setTextColor(getResources().getColor(R.color.text_secondary));
                }
            }
            
            if (tvAssetNextPage != null) {
                if (hasNext && currentPage < totalPages) {
                    tvAssetNextPage.setEnabled(true);
                    tvAssetNextPage.setTextColor(getResources().getColor(R.color.text_primary));
                } else {
                    tvAssetNextPage.setEnabled(false);
                    tvAssetNextPage.setTextColor(getResources().getColor(R.color.text_secondary));
                }
            }
            
            if (llAssetPagination != null) {
                llAssetPagination.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @SuppressWarnings("unchecked")
    private void updateNetValueChart(Map<String, Object> data) {
        if (netValueChart == null) return;
        
        List<String> labels = (List<String>) data.get("dates");
        List<Double> values = (List<Double>) data.get("net_values");
        
        if (labels == null || values == null || labels.isEmpty()) {
            return;
        }
        
        List<Entry> entries = new ArrayList<>();
        for (int i = 0; i < values.size(); i++) {
            entries.add(new Entry(i, values.get(i).floatValue()));
        }
        
        LineDataSet dataSet = new LineDataSet(entries, "净值");
        dataSet.setColor(Color.parseColor("#2196F3"));
        dataSet.setLineWidth(2f);
        dataSet.setDrawCircles(false);
        dataSet.setDrawValues(false);
        dataSet.setMode(LineDataSet.Mode.LINEAR);
        
        LineData lineData = new LineData(dataSet);
        netValueChart.setData(lineData);
        
        netValueChart.getXAxis().setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int index = (int) value;
                if (index >= 0 && index < labels.size()) {
                    return labels.get(index);
                }
                return "";
            }
        });
        
        netValueChart.invalidate();
    }
    
    @SuppressWarnings("unchecked")
    private void updateReturnChart(Map<String, Object> data) {
        if (chartReturnRate == null) return;
        
        List<String> labels = (List<String>) data.get("dates");
        List<Double> myReturns = (List<Double>) data.get("my_returns");
        List<Double> shanghaiReturns = (List<Double>) data.get("shanghai_returns");
        List<Double> myDailyReturns = (List<Double>) data.get("my_daily_returns");
        List<Double> shanghaiDailyReturns = (List<Double>) data.get("shanghai_daily_returns");
        
        if (labels == null || myReturns == null || labels.isEmpty()) {
            return;
        }
        
        // 清除旧数据
        chartReturnRate.clear();
        
        // 保存列表数据供点击事件使用
        myReturnsList = myReturns != null ? new ArrayList<>(myReturns) : new ArrayList<>();
        shanghaiReturnsList = shanghaiReturns != null ? new ArrayList<>(shanghaiReturns) : new ArrayList<>();
        myDailyReturnsList = myDailyReturns != null ? new ArrayList<>(myDailyReturns) : new ArrayList<>();
        shanghaiDailyReturnsList = shanghaiDailyReturns != null ? new ArrayList<>(shanghaiDailyReturns) : new ArrayList<>();
        returnDateLabels = labels;
        
        // 更新最后一个元素使用latestCalculatedDailyRate
        if (latestCalculatedDailyRate != 0.0) {
            if (!myDailyReturnsList.isEmpty()) {
                myDailyReturnsList.set(myDailyReturnsList.size() - 1, latestCalculatedDailyRate);
            }
            if (!myReturnsList.isEmpty() && myReturnsList.size() > 1) {
                Double previousDayReturn = myReturnsList.get(myReturnsList.size() - 2);
                if (previousDayReturn != null) {
                    Double newCurrentDayReturn = previousDayReturn + latestCalculatedDailyRate;
                    myReturnsList.set(myReturnsList.size() - 1, newCurrentDayReturn);
                }
            }
        }
        
        // 使用更新后的列表来绘制图表
        List<Entry> myEntries = new ArrayList<>();
        for (int i = 0; i < myReturnsList.size(); i++) {
            if (myReturnsList.get(i) != null) {
                myEntries.add(new Entry(i, myReturnsList.get(i).floatValue()));
            }
        }
        
        List<Entry> shanghaiEntries = new ArrayList<>();
        if (shanghaiReturns != null) {
            for (int i = 0; i < shanghaiReturns.size(); i++) {
                if (shanghaiReturns.get(i) != null) {
                    shanghaiEntries.add(new Entry(i, shanghaiReturns.get(i).floatValue()));
                }
            }
        }
        
        LineDataSet myDataSet = new LineDataSet(myEntries, "我的账户");
        myDataSet.setColor(Color.parseColor("#FF5722"));
        myDataSet.setLineWidth(2f);
        myDataSet.setDrawCircles(false);
        myDataSet.setDrawValues(false);
        myDataSet.setMode(LineDataSet.Mode.LINEAR);
        
        LineDataSet shanghaiDataSet = new LineDataSet(shanghaiEntries, "上证指数");
        shanghaiDataSet.setColor(Color.parseColor("#2196F3"));
        shanghaiDataSet.setLineWidth(2f);
        shanghaiDataSet.setDrawCircles(false);
        shanghaiDataSet.setDrawValues(false);
        shanghaiDataSet.setMode(LineDataSet.Mode.LINEAR);
        
        LineData lineData = new LineData(myDataSet, shanghaiDataSet);
        chartReturnRate.setData(lineData);
        
        chartReturnRate.getXAxis().setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int index = (int) value;
                if (index >= 0 && index < labels.size()) {
                    String date = labels.get(index);
                    return date.length() > 5 ? date.substring(5) : date;
                }
                return "";
            }
        });
        
        // 通知图表数据已更改
        chartReturnRate.notifyDataSetChanged();
        chartReturnRate.invalidate();
        
        try {
            Double myCumulativeReturn = data.get("my_cumulative_return") instanceof Double ? 
                (Double) data.get("my_cumulative_return") : 
                Double.parseDouble(String.valueOf(data.get("my_cumulative_return")));
            
            Double myDailyReturn = data.get("my_daily_return") instanceof Double ? 
                (Double) data.get("my_daily_return") : 
                Double.parseDouble(String.valueOf(data.get("my_daily_return")));
            
            Double shanghaiCumulativeReturn = data.get("shanghai_cumulative_return") instanceof Double ? 
                (Double) data.get("shanghai_cumulative_return") : 
                Double.parseDouble(String.valueOf(data.get("shanghai_cumulative_return")));
            
            Double shanghaiDailyReturn = data.get("shanghai_daily_return") instanceof Double ? 
                (Double) data.get("shanghai_daily_return") : 
                Double.parseDouble(String.valueOf(data.get("shanghai_daily_return")));
            
            Double outperform = myCumulativeReturn - shanghaiCumulativeReturn;
            
            defaultMyCumulativeReturn = myCumulativeReturn;
            defaultMyDailyReturn = myDailyReturn;
            defaultShanghaiCumulativeReturn = shanghaiCumulativeReturn;
            defaultShanghaiDailyReturn = shanghaiDailyReturn;
            defaultOutperform = outperform;
            
            if (tvMyReturn != null) {
                tvMyReturn.setText(FormatUtils.formatPercentWithSign(myCumulativeReturn));
                tvMyReturn.setTextColor((int) FormatUtils.getColorByValue(myCumulativeReturn));
            }
            
            if (tvMyDailyReturn != null) {
                tvMyDailyReturn.setText(FormatUtils.formatPercentWithSign(latestCalculatedDailyRate));
                tvMyDailyReturn.setTextColor((int) FormatUtils.getColorByValue(latestCalculatedDailyRate));
            }
            
            if (tvShanghaiReturn != null) {
                tvShanghaiReturn.setText(FormatUtils.formatPercentWithSign(shanghaiCumulativeReturn));
                tvShanghaiReturn.setTextColor((int) FormatUtils.getColorByValue(shanghaiCumulativeReturn));
            }
            
            if (tvShanghaiDailyReturn != null) {
                tvShanghaiDailyReturn.setText(FormatUtils.formatPercentWithSign(shanghaiDailyReturn));
                tvShanghaiDailyReturn.setTextColor((int) FormatUtils.getColorByValue(shanghaiDailyReturn));
            }
            
            if (tvOutperform != null) {
                tvOutperform.setText("跑赢大盘  " + FormatUtils.formatPercentWithSign(outperform));
                tvOutperform.setTextColor((int) FormatUtils.getColorByValue(outperform));
            }
            
            // 更新日期显示为当前时间段的最后一个日期
            if (tvSelectedDate != null && !returnDateLabels.isEmpty()) {
                tvSelectedDate.setText(returnDateLabels.get(returnDateLabels.size() - 1));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (executor != null) {
            executor.shutdown();
        }
    }
    
    private void showDeleteConfirmDialog(DailyAsset asset, int position) {
        new AlertDialog.Builder(requireContext())
                .setTitle("确认删除")
                .setMessage("确定要删除该资产记录吗？")
                .setPositiveButton("删除", (dialog, which) -> {
                    deleteAsset(asset, position);
                })
                .setNegativeButton("取消", null)
                .show();
    }
    
    private void deleteAsset(DailyAsset asset, int position) {
        executor.execute(() -> {
            try {
                ApiResponse<Object> response = ApiService.deleteAsset(asset.getId());
                if (response.isSuccess()) {
                    requireActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), "删除成功", Toast.LENGTH_SHORT).show();
                        loadData();
                    });
                } else {
                    requireActivity().runOnUiThread(() -> {
                        Toast.makeText(requireContext(), response.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
                requireActivity().runOnUiThread(() -> {
                    Toast.makeText(requireContext(), "删除失败，请重试", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }
    
    private void loadIndices() {
        executor.execute(() -> {
            try {
                ApiResponse<Map<String, Map<String, Object>>> response = ApiService.getIndices();
                if (response.isSuccess() && response.getData() != null) {
                    requireActivity().runOnUiThread(() -> {
                        updateIndicesUI(response.getData());
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }
    
    private void updateIndicesUI(Map<String, Map<String, Object>> indices) {
        if (indices == null) return;
        
        Map<String, Object> shIndex = indices.get("sh000001");
        if (shIndex != null) {
            updateIndexItem(tvShanghaiName, tvShanghaiPrice, tvShanghaiChange, shIndex);
        }
        
        Map<String, Object> szIndex = indices.get("sz399001");
        if (szIndex != null) {
            updateIndexItem(tvShenzhenName, tvShenzhenPrice, tvShenzhenChange, szIndex);
        }
        
        Map<String, Object> cyIndex = indices.get("sz399006");
        if (cyIndex != null) {
            updateIndexItem(tvChuangyeName, tvChuangyePrice, tvChuangyeChange, cyIndex);
        }

        Map<String, Object> bjIndex = indices.get("bj899050");
        if (bjIndex != null) {
            updateIndexItem(tvBeijingName, tvBeijingPrice, tvBeijingChange, bjIndex);
        }
    }
    
    private void updateIndexItem(TextView tvName, TextView tvPrice, TextView tvChange, Map<String, Object> indexData) {
        String name = (String) indexData.get("stock_name");
        Object priceObj = indexData.get("current_price");
        Object changePercentObj = indexData.get("change_percent");
        
        if (name != null) {
            tvName.setText(name);
        }
        
        double price = priceObj instanceof Number ? ((Number) priceObj).doubleValue() : 0;
        double changePercent = changePercentObj instanceof Number ? ((Number) changePercentObj).doubleValue() : 0;
        
        tvPrice.setText(String.format(Locale.getDefault(), "%.2f", price));
        
        String changeStr = String.format(Locale.getDefault(), "%s%.2f%%", 
            changePercent >= 0 ? "+" : "", changePercent);
        tvChange.setText(changeStr);
        
        int color = (int) FormatUtils.getColorByValue(changePercent);
        tvPrice.setTextColor(color);
        tvChange.setTextColor(color);
    }
}
