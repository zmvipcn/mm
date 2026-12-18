package cn.zmvip.z888.utils;

import android.text.TextUtils;

import cn.zmvip.z888.api.ApiConfig;

public final class AvatarUrls {

    private AvatarUrls() {
    }

    public static String resolve(String avatar) {
        if (TextUtils.isEmpty(avatar)) {
            return "";
        }
        String value = avatar.trim();
        if (value.startsWith("http://") || value.startsWith("https://")) {
            return value;
        }
        if (value.startsWith("/uploads/")) {
            return ApiConfig.MM_BASE_URL + value;
        }
        if (!value.startsWith("/")) {
            value = "/" + value;
        }
        return ApiConfig.BASE_URL + value;
    }
}
