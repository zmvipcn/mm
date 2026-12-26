package cn.zmvip.z888.utils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class TradingDayUtils {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static volatile List<String> tradingDates = Collections.emptyList();

    private TradingDayUtils() {
    }

    public static void setDates(List<String> dates) {
        List<String> sorted = new ArrayList<>();
        if (dates != null) {
            for (String d : dates) {
                if (d != null && d.length() >= 10) {
                    sorted.add(d.substring(0, 10));
                }
            }
        }
        Collections.sort(sorted);
        tradingDates = sorted;
    }

    public static boolean hasData() {
        return !tradingDates.isEmpty();
    }

    public static boolean isTradingDay(String date) {
        return date != null && tradingDates.contains(date);
    }

    public static String snap(String date) {
        if (date == null || date.isEmpty()) {
            date = LocalDate.now().format(FMT);
        }
        List<String> ds = tradingDates;
        if (ds.isEmpty()) {
            return snapWeekend(date);
        }
        String best = null;
        for (String d : ds) {
            if (d.compareTo(date) <= 0) {
                best = d;
            } else {
                break;
            }
        }
        if (best == null) {
            best = ds.get(0);
        }
        return best;
    }

    public static String snapWeekend(String date) {
        try {
            LocalDate d = LocalDate.parse(date.substring(0, 10), FMT);
            while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
                d = d.minusDays(1);
            }
            return d.format(FMT);
        } catch (Exception e) {
            return date;
        }
    }
}
