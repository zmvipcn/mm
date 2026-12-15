package cn.zmvip.z888.utils;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;

import cn.zmvip.z888.ZMVIPApplication;

public class UIUtils {
    
    public static void showToast(String message) {
        Toast.makeText(ZMVIPApplication.getContext(), message, Toast.LENGTH_SHORT).show();
    }
    
    public static void showToast(int resId) {
        Toast.makeText(ZMVIPApplication.getContext(), resId, Toast.LENGTH_SHORT).show();
    }
    
    public static void showLongToast(String message) {
        Toast.makeText(ZMVIPApplication.getContext(), message, Toast.LENGTH_LONG).show();
    }
    
    public static void hideKeyboard(Activity activity) {
        View view = activity.getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        }
    }
    
    public static void showKeyboard(View view) {
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) view.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT);
            }
        }
    }
    
    public static int dpToPx(float dp) {
        float density = ZMVIPApplication.getContext().getResources().getDisplayMetrics().density;
        return (int) (dp * density + 0.5f);
    }
    
    public static int pxToDp(float px) {
        float density = ZMVIPApplication.getContext().getResources().getDisplayMetrics().density;
        return (int) (px / density + 0.5f);
    }
    
    public static int spToPx(float sp) {
        float scaledDensity = ZMVIPApplication.getContext().getResources().getDisplayMetrics().scaledDensity;
        return (int) (sp * scaledDensity + 0.5f);
    }
    
    public static int pxToSp(float px) {
        float scaledDensity = ZMVIPApplication.getContext().getResources().getDisplayMetrics().scaledDensity;
        return (int) (px / scaledDensity + 0.5f);
    }
    
    public static int getScreenWidth() {
        return ZMVIPApplication.getContext().getResources().getDisplayMetrics().widthPixels;
    }
    
    public static int getScreenHeight() {
        return ZMVIPApplication.getContext().getResources().getDisplayMetrics().heightPixels;
    }
}
