package cn.zmvip.z888.utils;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class DateUtils {
    
    private static final SimpleDateFormat FULL_DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
    private static final SimpleDateFormat TIME_FORMAT = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private static final SimpleDateFormat MONTH_DAY_FORMAT = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
    private static final SimpleDateFormat YEAR_MONTH_DAY_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());
    
    public static String formatMessageTime(String dateString) {
        try {
            Date date = FULL_DATE_FORMAT.parse(dateString);
            if (date == null) {
                return "";
            }
            
            Calendar now = Calendar.getInstance();
            Calendar msgDate = Calendar.getInstance();
            msgDate.setTime(date);
            
            // 今天
            if (isSameDay(now, msgDate)) {
                return TIME_FORMAT.format(date);
            }
            
            // 昨天
            Calendar yesterday = Calendar.getInstance();
            yesterday.add(Calendar.DAY_OF_MONTH, -1);
            if (isSameDay(yesterday, msgDate)) {
                return "昨日 " + TIME_FORMAT.format(date);
            }
            
            // 今年
            if (now.get(Calendar.YEAR) == msgDate.get(Calendar.YEAR)) {
                return MONTH_DAY_FORMAT.format(date);
            }
            
            // 往年
            return YEAR_MONTH_DAY_FORMAT.format(date);
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
    }
    
    private static boolean isSameDay(Calendar cal1, Calendar cal2) {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR)
                && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }
    
    public static String formatListTime(String dateString) {
        return formatMessageTime(dateString);
    }
    
    public static Date parseDate(String dateString) {
        try {
            return FULL_DATE_FORMAT.parse(dateString);
        } catch (Exception e) {
            return null;
        }
    }
}
