package cn.zmvip.z888.ui.more;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import cn.zmvip.z888.R;
import cn.zmvip.z888.model.Holding;

public final class HoldingNav {

    private static final List<Holding> items = new ArrayList<>();

    private HoldingNav() {
    }

    public static void set(List<Holding> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
    }

    public static int size() {
        return items.size();
    }

    public static Holding at(int index) {
        return index >= 0 && index < items.size() ? items.get(index) : null;
    }

    private static String norm(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    public static int indexOfCode(String code) {
        String target = norm(code);
        if (target.isEmpty()) {
            return -1;
        }
        for (int i = 0; i < items.size(); i++) {
            if (norm(items.get(i).getStockCode()).equals(target)) {
                return i;
            }
        }
        return -1;
    }

    public static Holding byCode(String code) {
        int index = indexOfCode(code);
        return index >= 0 ? items.get(index) : null;
    }

    public static boolean canGo(String code, int direction) {
        int index = indexOfCode(code);
        if (index < 0) {
            return false;
        }
        int target = index + direction;
        return target >= 0 && target < items.size();
    }

    public static boolean navigable(String code) {
        return indexOfCode(code) >= 0 && items.size() > 1;
    }

    public static Intent detailIntent(Context context, Holding holding) {
        Intent intent;
        if (holding.getPlanId() > 0) {
            intent = new Intent(context, TTradingDetailActivity.class);
            intent.putExtra("plan_id", holding.getPlanId());
        } else {
            intent = new Intent(context, HoldingDetailActivity.class);
        }
        intent.putExtra("stock_code", holding.getStockCode());
        return intent;
    }

    public static void switchTo(Activity activity, String code, int direction) {
        int index = indexOfCode(code);
        if (index < 0) {
            return;
        }
        int target = index + direction;
        if (target < 0 || target >= items.size()) {
            return;
        }
        Holding next = items.get(target);
        activity.startActivity(detailIntent(activity, next));
        if (direction > 0) {
            activity.overridePendingTransition(R.anim.holding_slide_in_right, R.anim.holding_slide_out_left);
        } else {
            activity.overridePendingTransition(R.anim.holding_slide_in_left, R.anim.holding_slide_out_right);
        }
        activity.finish();
    }
}
