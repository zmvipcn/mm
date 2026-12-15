package cn.zmvip.z888.model;

import java.util.List;
import java.util.Map;

public class DailyProfitMonth {
    private String year_month;
    private String year;
    private String month;
    private Map<Integer, DayProfit> days;
    private List<List<CalendarDay>> calendar;

    public String getYear_month() {
        return year_month;
    }

    public void setYear_month(String year_month) {
        this.year_month = year_month;
    }

    public String getYear() {
        return year;
    }

    public void setYear(String year) {
        this.year = year;
    }

    public String getMonth() {
        return month;
    }

    public void setMonth(String month) {
        this.month = month;
    }

    public Map<Integer, DayProfit> getDays() {
        return days;
    }

    public void setDays(Map<Integer, DayProfit> days) {
        this.days = days;
    }

    public List<List<CalendarDay>> getCalendar() {
        return calendar;
    }

    public void setCalendar(List<List<CalendarDay>> calendar) {
        this.calendar = calendar;
    }

    public static class DayProfit {
        private String date;
        private int day;
        private double profit;

        public String getDate() {
            return date;
        }

        public void setDate(String date) {
            this.date = date;
        }

        public int getDay() {
            return day;
        }

        public void setDay(int day) {
            this.day = day;
        }

        public double getProfit() {
            return profit;
        }

        public void setProfit(double profit) {
            this.profit = profit;
        }
    }

    public static class CalendarDay {
        private int day;
        private double profit;
        private boolean is_current_month;

        public int getDay() {
            return day;
        }

        public void setDay(int day) {
            this.day = day;
        }

        public double getProfit() {
            return profit;
        }

        public void setProfit(double profit) {
            this.profit = profit;
        }

        public boolean isIs_current_month() {
            return is_current_month;
        }

        public void setIs_current_month(boolean is_current_month) {
            this.is_current_month = is_current_month;
        }
    }
}
