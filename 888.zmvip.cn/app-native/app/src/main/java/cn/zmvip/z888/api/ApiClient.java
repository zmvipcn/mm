package cn.zmvip.z888.api;

import android.content.Context;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import cn.zmvip.z888.BuildConfig;
import cn.zmvip.z888.ZMVIPApplication;
import cn.zmvip.z888.utils.PreferenceManager;
import okhttp3.Cache;
import okhttp3.CacheControl;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.logging.HttpLoggingInterceptor;

public class ApiClient {

    private static final long CACHE_SIZE = 256L * 1024 * 1024;
    private static final int CACHE_STALE_DAYS = 30;
    private static final long CACHE_REFRESH_AFTER_MS = 60_000L;
    private static final String HEADER_REFRESH = "X-Cache-Refresh";

    private static OkHttpClient okHttpClient;
    private static PersistentCookieJar cookieJar;
    private static Cache httpCache;
    private static final Object lock = new Object();
    private static final Set<String> refreshingKeys =
            Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    public static void init() {
        if (okHttpClient == null) {
            synchronized (lock) {
                if (okHttpClient == null) {
                    HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
                    loggingInterceptor.setLevel(BuildConfig.DEBUG
                            ? HttpLoggingInterceptor.Level.BASIC
                            : HttpLoggingInterceptor.Level.NONE);

                    cookieJar = new PersistentCookieJar();
                    httpCache = createCache();

                    OkHttpClient.Builder builder = new OkHttpClient.Builder()
                            .connectTimeout(30, TimeUnit.SECONDS)
                            .readTimeout(30, TimeUnit.SECONDS)
                            .writeTimeout(30, TimeUnit.SECONDS)
                            .cookieJar(cookieJar)
                            .addInterceptor(new OfflineCacheInterceptor())
                            .addNetworkInterceptor(new CacheWriteInterceptor())
                            .addInterceptor(loggingInterceptor);

                    if (httpCache != null) {
                        builder.cache(httpCache);
                    }

                    okHttpClient = builder.build();
                }
            }
        }
    }

    private static Cache createCache() {
        try {
            Context context = ZMVIPApplication.getContext();
            if (context == null) {
                return null;
            }
            File cacheDir = new File(context.getCacheDir(), "http_cache");
            return new Cache(cacheDir, CACHE_SIZE);
        } catch (Exception e) {
            return null;
        }
    }

    private static class OfflineCacheInterceptor implements Interceptor {
        @Override
        public Response intercept(Chain chain) throws IOException {
            Request original = chain.request();
            Request.Builder requestBuilder = original.newBuilder();

            int uid = PreferenceManager.getUserId();
            if (uid > 0) {
                requestBuilder.header("X-Cache-User", String.valueOf(uid));
            }

            boolean isGet = "GET".equalsIgnoreCase(original.method());
            if (isGet && original.header(HEADER_REFRESH) != null) {
                requestBuilder.cacheControl(new CacheControl.Builder().noCache().build());
                return chain.proceed(requestBuilder.build());
            }

            Request request = requestBuilder.build();
            if (isGet) {
                try {
                    Response response = chain.proceed(request);
                    Response cached = response.cacheResponse();
                    long cachedAt = cached != null ? cached.sentRequestAtMillis() : 0L;
                    if (cached != null && response.networkResponse() == null
                            && System.currentTimeMillis() - cachedAt >= CACHE_REFRESH_AFTER_MS) {
                        refreshCacheInBackground(request, uid);
                    }
                    return response;
                } catch (IOException e) {
                    Request cachedRequest = request.newBuilder()
                            .cacheControl(new CacheControl.Builder()
                                    .onlyIfCached()
                                    .maxStale(CACHE_STALE_DAYS, TimeUnit.DAYS)
                                    .build())
                            .build();
                    Response cachedResponse = chain.proceed(cachedRequest);
                    if (cachedResponse.isSuccessful()) {
                        return cachedResponse;
                    }
                    cachedResponse.close();
                    throw e;
                }
            }

            Response response = chain.proceed(request);
            if (response.isSuccessful()) {
                clearHttpCache();
            }
            return response;
        }

        private void refreshCacheInBackground(Request request, int uid) {
            final String key = request.url().toString() + "|" + uid;
            if (!refreshingKeys.add(key)) {
                return;
            }
            Request refreshRequest = request.newBuilder()
                    .header(HEADER_REFRESH, "1")
                    .cacheControl(new CacheControl.Builder().noCache().build())
                    .build();
            getClient().newCall(refreshRequest).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    refreshingKeys.remove(key);
                }

                @Override
                public void onResponse(Call call, Response response) {
                    try {
                        if (response.body() != null) {
                            response.body().close();
                        }
                    } finally {
                        refreshingKeys.remove(key);
                    }
                }
            });
        }
    }

    private static class CacheWriteInterceptor implements Interceptor {
        @Override
        public Response intercept(Chain chain) throws IOException {
            Request request = chain.request();
            Response response = chain.proceed(request);

            if (!"GET".equalsIgnoreCase(request.method()) || response.code() != 200) {
                return response;
            }

            String vary = response.header("Vary");
            String newVary = (vary == null || vary.trim().isEmpty())
                    ? "X-Cache-User"
                    : vary + ", X-Cache-User";

            return response.newBuilder()
                    .header("Cache-Control", "public, max-age=" + TimeUnit.DAYS.toSeconds(CACHE_STALE_DAYS))
                    .header("Vary", newVary)
                    .removeHeader("Pragma")
                    .build();
        }
    }

    public static OkHttpClient getClient() {
        if (okHttpClient == null) {
            init();
        }
        return okHttpClient;
    }

    public static void clearHttpCache() {
        try {
            if (httpCache != null) {
                httpCache.evictAll();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void clearCookies() {
        if (cookieJar != null) {
            cookieJar.clear();
        }
        clearHttpCache();
    }
}
