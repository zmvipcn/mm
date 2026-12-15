package cn.zmvip.z888.model;

import java.util.List;

public class ProfitDetail {
    private List<DailyProfitMonth> dailyProfitData;
    private List<MonthlyProfit> monthlyProfitData;
    private List<YearlyProfit> yearlyProfitData;

    public List<DailyProfitMonth> getDailyProfitData() {
        return dailyProfitData;
    }

    public void setDailyProfitData(List<DailyProfitMonth> dailyProfitData) {
        this.dailyProfitData = dailyProfitData;
    }

    public List<MonthlyProfit> getMonthlyProfitData() {
        return monthlyProfitData;
    }

    public void setMonthlyProfitData(List<MonthlyProfit> monthlyProfitData) {
        this.monthlyProfitData = monthlyProfitData;
    }

    public List<YearlyProfit> getYearlyProfitData() {
        return yearlyProfitData;
    }

    public void setYearlyProfitData(List<YearlyProfit> yearlyProfitData) {
        this.yearlyProfitData = yearlyProfitData;
    }
}
