package cn.zmvip.z888.ui.profile;

import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import cn.zmvip.z888.ui.main.WebViewActivity;
import cn.zmvip.z888.utils.PreferenceManager;

public final class MmCenter {

    private MmCenter() {
    }

    public static void open(Context context, String title) {
        Intent intent = new Intent(context, WebViewActivity.class);
        intent.putExtra("url", "https://mm.zmvip.cn/me");
        intent.putExtra("title", title == null || title.isEmpty() ? "MM 用户中心" : title);
        String token = PreferenceManager.getMmToken();
        if (!TextUtils.isEmpty(token)) {
            intent.putExtra("mm_token", token);
            intent.putExtra("mm_user", PreferenceManager.getMmUser());
        }
        context.startActivity(intent);
    }
}
