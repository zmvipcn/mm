package cn.zmvip.z888.api;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cn.zmvip.z888.ZMVIPApplication;
import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.HttpUrl;

public class PersistentCookieJar implements CookieJar {
    
    private static final String PREFS_NAME = "cookies";
    private static final String KEY_COOKIE_NAMES = "cookie_names_";
    
    private final Map<String, List<Cookie>> cookieStore = new HashMap<>();
    private SharedPreferences prefs;
    private boolean initialized = false;
    
    public PersistentCookieJar() {
        // 延迟初始化，避免在Application初始化时的循环依赖
    }
    
    private void ensureInitialized() {
        if (!initialized) {
            synchronized (this) {
                if (!initialized) {
                    Context context = ZMVIPApplication.getContext();
                    if (context != null) {
                        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                        loadCookiesFromPrefs();
                        initialized = true;
                    } else {
                        android.util.Log.e("PersistentCookieJar", "无法获取Context，延迟初始化失败");
                    }
                }
            }
        }
    }
    
    private void loadCookiesFromPrefs() {
        Set<String> hosts = prefs.getAll().keySet();
        for (String key : hosts) {
            if (key.startsWith(KEY_COOKIE_NAMES)) {
                String host = key.substring(KEY_COOKIE_NAMES.length());
                Set<String> cookieNames = prefs.getStringSet(key, new HashSet<>());
                
                List<Cookie> cookies = new ArrayList<>();
                for (String name : cookieNames) {
                    String cookieString = prefs.getString(host + "_" + name, null);
                    if (cookieString != null) {
                        try {
                            Cookie cookie = parseCookieFromString(cookieString);
                            if (cookie != null && cookie.expiresAt() > System.currentTimeMillis()) {
                                cookies.add(cookie);
                            } else {
                                prefs.edit().remove(host + "_" + name).apply();
                            }
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                }
                
                if (!cookies.isEmpty()) {
                    cookieStore.put(host, cookies);
                }
            }
        }
    }
    
    private String cookieToString(Cookie cookie) {
        return cookie.name() + "|" + cookie.value() + "|" + cookie.expiresAt() + "|" + 
               cookie.domain() + "|" + cookie.path();
    }
    
    private Cookie parseCookieFromString(String str) {
        try {
            String[] parts = str.split("\\|");
            if (parts.length >= 5) {
                return new Cookie.Builder()
                        .name(parts[0])
                        .value(parts[1])
                        .expiresAt(Long.parseLong(parts[2]))
                        .domain(parts[3])
                        .path(parts[4])
                        .build();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
    
    @Override
    public void saveFromResponse(HttpUrl url, List<Cookie> cookies) {
        ensureInitialized();
        
        String host = url.host();
        List<Cookie> existingCookies = cookieStore.get(host);
        if (existingCookies == null) {
            existingCookies = new ArrayList<>();
            cookieStore.put(host, existingCookies);
        }
        
        SharedPreferences.Editor editor = prefs.edit();
        Set<String> cookieNames = new HashSet<>();
        
        for (Cookie newCookie : cookies) {
            Iterator<Cookie> iterator = existingCookies.iterator();
            while (iterator.hasNext()) {
                Cookie existingCookie = iterator.next();
                if (existingCookie.name().equals(newCookie.name())) {
                    iterator.remove();
                    break;
                }
            }
            existingCookies.add(newCookie);
            
            cookieNames.add(newCookie.name());
            editor.putString(host + "_" + newCookie.name(), cookieToString(newCookie));
        }
        
        editor.putStringSet(KEY_COOKIE_NAMES + host, cookieNames);
        editor.apply();
    }
    
    @Override
    public List<Cookie> loadForRequest(HttpUrl url) {
        ensureInitialized();
        List<Cookie> cookies = cookieStore.get(url.host());
        if (cookies == null) {
            return new ArrayList<>();
        }
        
        List<Cookie> validCookies = new ArrayList<>();
        Iterator<Cookie> iterator = cookies.iterator();
        while (iterator.hasNext()) {
            Cookie cookie = iterator.next();
            if (cookie.expiresAt() < System.currentTimeMillis()) {
                iterator.remove();
                prefs.edit().remove(url.host() + "_" + cookie.name()).apply();
            } else {
                validCookies.add(cookie);
            }
        }
        
        return validCookies;
    }
    
    public void clear() {
        ensureInitialized();
        cookieStore.clear();
        if (prefs != null) {
            prefs.edit().clear().apply();
        }
    }

    public static String getCookieStringForUrl(String url) {
        StringBuilder cookieString = new StringBuilder();
        try {
            HttpUrl httpUrl = HttpUrl.parse(url);
            if (httpUrl != null) {
                PersistentCookieJar jar = new PersistentCookieJar();
                jar.ensureInitialized();
                List<Cookie> cookies = jar.loadForRequest(httpUrl);
                for (int i = 0; i < cookies.size(); i++) {
                    if (i > 0) {
                        cookieString.append("; ");
                    }
                    cookieString.append(cookies.get(i).name()).append("=").append(cookies.get(i).value());
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return cookieString.toString();
    }
}
