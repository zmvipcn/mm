package cn.zmvip.z888.utils;

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FormatUtils {
    
    private static final DecimalFormat moneyFormat = new DecimalFormat("#,##0.00");
    private static final DecimalFormat percentFormat = new DecimalFormat("0.00");
    private static final DecimalFormat sharesFormat = new DecimalFormat("#,##0.00");
    private static final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private static final SimpleDateFormat dateTimeFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    private static final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
    
    public static String formatMoney(double amount) {
        return moneyFormat.format(amount);
    }
    
    public static String formatMoneyWithSign(double amount) {
        if (amount > 0) {
            return "+" + moneyFormat.format(amount);
        }
        return moneyFormat.format(amount);
    }
    
    public static String formatPercent(double value) {
        return percentFormat.format(value) + "%";
    }
    
    public static String formatPercentWithSign(double value) {
        if (value > 0) {
            return "+" + percentFormat.format(value) + "%";
        }
        return percentFormat.format(value) + "%";
    }
    
    public static String formatShares(double shares) {
        return sharesFormat.format(shares);
    }
    
    public static String formatDate(Date date) {
        if (date == null) return "";
        return dateFormat.format(date);
    }
    
    public static String formatDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) return "";
        try {
            Date date = dateFormat.parse(dateStr);
            return date != null ? dateFormat.format(date) : dateStr;
        } catch (Exception e) {
            return dateStr;
        }
    }
    
    public static String formatDateTime(Date date) {
        if (date == null) return "";
        return dateTimeFormat.format(date);
    }
    
    public static String formatDateTime(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) return "";
        try {
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = inputFormat.parse(dateStr);
            return date != null ? dateTimeFormat.format(date) : dateStr;
        } catch (Exception e) {
            return dateStr;
        }
    }
    
    public static String formatTime(Date date) {
        if (date == null) return "";
        return timeFormat.format(date);
    }
    
    public static String formatTime(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) return "";
        try {
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
            Date date = inputFormat.parse(dateStr);
            return date != null ? timeFormat.format(date) : dateStr;
        } catch (Exception e) {
            return dateStr;
        }
    }
    
    public static String formatFileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format(Locale.getDefault(), "%.2f KB", bytes / 1024.0);
        } else if (bytes < 1024 * 1024 * 1024) {
            return String.format(Locale.getDefault(), "%.2f MB", bytes / (1024.0 * 1024));
        } else {
            return String.format(Locale.getDefault(), "%.2f GB", bytes / (1024.0 * 1024 * 1024));
        }
    }
    
    public static int getColorByValue(double value) {
        if (value > 0) {
            return 0xFFF44336;
        } else if (value < 0) {
            return 0xFF4CAF50;
        }
        return 0xFF9E9E9E;
    }
    
    public static String getChangeSign(double value) {
        if (value > 0) {
            return "+";
        }
        return "";
    }
}
