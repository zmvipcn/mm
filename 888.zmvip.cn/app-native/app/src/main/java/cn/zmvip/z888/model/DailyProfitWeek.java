package cn.zmvip.z888.model;

import java.util.List;

public class DailyProfitWeek {
    private List<DailyProfitDay> days;
    private double weekProfit;

    public List<DailyProfitDay> getDays() {
        return days;
    }

    public void setDays(List<DailyProfitDay> days) {
        this.days = days;
    }

    public double getWeekProfit() {
        return weekProfit;
    }

    public void setWeekProfit(double weekProfit) {
        this.weekProfit = weekProfit;
    }
}
