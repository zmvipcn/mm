package cn.zmvip.z888.api;

import android.text.TextUtils;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.zmvip.z888.model.ApiResponse;
import cn.zmvip.z888.model.AppVersion;
import cn.zmvip.z888.model.BoundAccount;
import cn.zmvip.z888.model.ChatMessage;
import cn.zmvip.z888.model.DailyAsset;
import cn.zmvip.z888.model.Feedback;
import cn.zmvip.z888.model.Friend;
import cn.zmvip.z888.model.FundRecord;
import cn.zmvip.z888.model.Investor;
import cn.zmvip.z888.model.LoginResponse;
import cn.zmvip.z888.model.Notification;
import cn.zmvip.z888.model.OperationLog;
import cn.zmvip.z888.model.StockQuote;
import cn.zmvip.z888.model.StockSuggestion;
import cn.zmvip.z888.model.TodoItem;
import cn.zmvip.z888.model.TTradingPlan;
import cn.zmvip.z888.model.TTradingPlanDetail;
import cn.zmvip.z888.model.TTradingPlansResult;
import cn.zmvip.z888.model.TTradingTrade;
import cn.zmvip.z888.model.Transfer;
import cn.zmvip.z888.model.User;
import cn.zmvip.z888.utils.PreferenceManager;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * 面向 888 新后端（Go，JWT）的客户端封装。
 * 上层页面仍沿用旧的数据结构，这里做统一适配与字段转换。
 */
public class ApiService {

    private static final Gson gson = new GsonBuilder().create();
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private static OkHttpClient getClient() {
        return ApiClient.getClient();
    }

    // ---------------------------------------------------------------------
    // HTTP 基础
    // ---------------------------------------------------------------------

    private static String readResponseBody(Response response) throws IOException {
        if (response.body() == null) {
            throw new IOException("Empty response: " + response.code());
        }
        String body = response.body().string();
        if (body == null || body.trim().isEmpty()) {
            throw new IOException("Empty response: " + response.code());
        }
        String trimmed = body.trim();
        boolean isJson = trimmed.startsWith("{") || trimmed.startsWith("[");
        if (!response.isSuccessful() && !isJson) {
            throw new IOException("Request failed: " + response.code());
        }
        return normalize(body);
    }

    /** 新后端成功 code=0，旧页面判断 isSuccess() 需要 200。 */
    private static String normalize(String body) {
        try {
            JsonElement el = JsonParser.parseString(body);
            if (el != null && el.isJsonObject()) {
                JsonObject obj = el.getAsJsonObject();
                if (obj.has("code") && obj.get("code").isJsonPrimitive()) {
                    try {
                        if (obj.get("code").getAsInt() == 0) {
                            obj.addProperty("code", 200);
                        }
                    } catch (Exception ignored) {
                    }
                }
                return obj.toString();
            }
        } catch (Exception ignored) {
        }
        return body;
    }

    private static Request.Builder builder(String path) {
        String fullUrl = path.startsWith("http") ? path : ApiConfig.BASE_URL + path;
        Request.Builder builder = new Request.Builder().url(fullUrl);
        String token = PreferenceManager.getToken();
        if (!TextUtils.isEmpty(token)) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder;
    }

    private static String exec(Request request) throws IOException {
        try (Response response = getClient().newCall(request).execute()) {
            return readResponseBody(response);
        }
    }

    public static String get(String path) throws IOException {
        return exec(builder(path).get().build());
    }

    private static String postJson(String path, JsonObject body) throws IOException {
        RequestBody requestBody = RequestBody.create(body == null ? "{}" : body.toString(), JSON);
        Request request = builder(path).post(requestBody)
                .header("Content-Type", "application/json")
                .build();
        return exec(request);
    }

    private static String putJson(String path, JsonObject body) throws IOException {
        RequestBody requestBody = RequestBody.create(body == null ? "{}" : body.toString(), JSON);
        Request request = builder(path).put(requestBody)
                .header("Content-Type", "application/json")
                .build();
        return exec(request);
    }

    private static String postForm(String path, Map<String, String> params) throws IOException {
        JsonObject body = new JsonObject();
        if (params != null) {
            for (Map.Entry<String, String> entry : params.entrySet()) {
                body.addProperty(entry.getKey(), entry.getValue());
            }
        }
        return postJson(path, body);
    }

    private static String delete(String path) throws IOException {
        return exec(builder(path).delete().build());
    }

    private static String deleteJson(String path, JsonObject body) throws IOException {
        RequestBody requestBody = RequestBody.create(body == null ? "{}" : body.toString(), JSON);
        Request request = builder(path).delete(requestBody)
                .header("Content-Type", "application/json")
                .build();
        return exec(request);
    }

    private static String envelope(JsonElement data) {
        JsonObject outer = new JsonObject();
        outer.addProperty("code", 200);
        outer.addProperty("message", "ok");
        if (data == null) {
            outer.add("data", com.google.gson.JsonNull.INSTANCE);
        } else {
            outer.add("data", data);
        }
        return outer.toString();
    }

    private static String failure(String message) {
        JsonObject outer = new JsonObject();
        outer.addProperty("code", 500);
        outer.addProperty("message", message == null ? "操作失败" : message);
        outer.add("data", com.google.gson.JsonNull.INSTANCE);
        return outer.toString();
    }

    private static JsonObject dataOf(String body) {
        try {
            JsonElement el = JsonParser.parseString(body);
            if (el != null && el.isJsonObject()) {
                JsonObject obj = el.getAsJsonObject();
                if (obj.has("data") && obj.get("data").isJsonObject()) {
                    return obj.getAsJsonObject("data");
                }
            }
        } catch (Exception ignored) {
        }
        return new JsonObject();
    }

    private static JsonArray arrayOf(String body) {
        try {
            JsonElement el = JsonParser.parseString(body);
            if (el != null && el.isJsonObject()) {
                JsonObject obj = el.getAsJsonObject();
                if (obj.has("data") && obj.get("data").isJsonArray()) {
                    return obj.getAsJsonArray("data");
                }
            }
        } catch (Exception ignored) {
        }
        return new JsonArray();
    }

    private static ApiResponse<Object> simple(String body) {
        Type type = new TypeToken<ApiResponse<Object>>() {
        }.getType();
        return gson.fromJson(body, type);
    }

    // ---------------------------------------------------------------------
    // JSON 工具
    // ---------------------------------------------------------------------

    private static void copy(JsonObject src, JsonObject dst, String from, String to) {
        if (src != null && src.has(from) && !src.get(from).isJsonNull()) {
            dst.add(to, src.get(from));
        }
    }

    private static double num(JsonObject obj, String key) {
        try {
            if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
                return obj.get(key).getAsDouble();
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    private static long lng(JsonObject obj, String key) {
        try {
            if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
                return obj.get(key).getAsLong();
            }
        } catch (Exception ignored) {
        }
        return 0;
    }

    private static String str(JsonObject obj, String key) {
        try {
            if (obj != null && obj.has(key) && !obj.get(key).isJsonNull()) {
                return obj.get(key).getAsString();
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private static JsonObject assetToOld(JsonObject row) {
        JsonObject o = new JsonObject();
        copy(row, o, "id", "id");
        copy(row, o, "asset_date", "assetDate");
        copy(row, o, "total_asset", "totalAsset");
        copy(row, o, "cash", "cash");
        copy(row, o, "stock_value", "stockValue");
        copy(row, o, "daily_profit", "dailyProfit");
        copy(row, o, "daily_rate", "dailyRate");
        if (row.has("daily_profit") && !row.get("daily_profit").isJsonNull()) {
            o.addProperty("calculatedDailyProfit", row.get("daily_profit").getAsDouble());
        }
        if (row.has("daily_rate") && !row.get("daily_rate").isJsonNull()) {
            o.addProperty("calculatedDailyRate", row.get("daily_rate").getAsDouble());
        }
        copy(row, o, "weekly_profit", "weeklyProfit");
        copy(row, o, "monthly_profit", "monthlyProfit");
        copy(row, o, "net_value", "netValue");
        copy(row, o, "shanghai_change", "shanghaiIndexRate");
        o.addProperty("userId", PreferenceManager.getUserId());
        return o;
    }

    private static JsonObject transferToOld(JsonObject row) {
        JsonObject o = row.deepCopy();
        copy(row, o, "from_uid", "fromUserId");
        copy(row, o, "to_uid", "toUserId");
        copy(row, o, "transfer_type", "transferType");
        copy(row, o, "price_per_share", "pricePerShare");
        copy(row, o, "remaining_shares", "remainingShares");
        copy(row, o, "product_id", "productId");
        copy(row, o, "product_name", "productName");
        copy(row, o, "transfer_date", "transferDate");
        copy(row, o, "delete_requested", "deleteRequested");
        copy(row, o, "delete_requester_id", "deleteRequesterId");
        copy(row, o, "confirmed_at", "confirmedAt");
        copy(row, o, "created_at", "createdAt");
        if (!o.has("from_name") && row.has("manager_name")) {
            copy(row, o, "manager_name", "from_name");
        }
        if (!o.has("to_name") && row.has("investor_name")) {
            copy(row, o, "investor_name", "to_name");
        }
        copy(row, o, "from_name", "fromName");
        copy(row, o, "to_name", "toName");
        return o;
    }

    private static JsonObject notificationToOld(JsonObject row) {
        JsonObject o = new JsonObject();
        copy(row, o, "id", "id");
        copy(row, o, "title", "title");
        copy(row, o, "content", "content");
        copy(row, o, "type", "type");
        copy(row, o, "link", "link");
        copy(row, o, "is_read", "isRead");
        copy(row, o, "product_name", "productName");
        copy(row, o, "created_at", "createdAt");
        o.addProperty("userId", PreferenceManager.getUserId());
        return o;
    }

    private static JsonObject feedbackToOld(JsonObject row) {
        JsonObject o = new JsonObject();
        copy(row, o, "id", "id");
        copy(row, o, "uid", "userId");
        copy(row, o, "title", "title");
        copy(row, o, "content", "content");
        copy(row, o, "type", "type");
        copy(row, o, "status", "status");
        copy(row, o, "admin_reply", "adminReply");
        copy(row, o, "replied_at", "repliedAt");
        copy(row, o, "created_at", "createdAt");
        copy(row, o, "username", "username");
        copy(row, o, "real_name", "realName");
        return o;
    }

    private static JsonObject userToOld(JsonObject user) {
        JsonObject o = new JsonObject();
        if (user == null) {
            return o;
        }
        long id = lng(user, "uid");
        if (id == 0) {
            id = lng(user, "id");
        }
        o.addProperty("id", id);
        copy(user, o, "username", "username");
        copy(user, o, "nickname", "nickname");
        copy(user, o, "real_name", "realName");
        copy(user, o, "phone", "phone");
        copy(user, o, "email", "email");
        copy(user, o, "avatar", "avatar");
        copy(user, o, "role", "role");
        copy(user, o, "created_at", "createdAt");
        copy(user, o, "signature", "signature");
        copy(user, o, "bio", "signature");
        return o;
    }

    private static JsonObject pagination(int page, int totalPages, int total) {
        JsonObject p = new JsonObject();
        p.addProperty("currentPage", page);
        p.addProperty("totalPages", Math.max(totalPages, 1));
        p.addProperty("total", total);
        p.addProperty("hasPrev", page > 1);
        p.addProperty("hasNext", page < totalPages);
        return p;
    }

    private static JsonObject subPagination(int page, int totalPages) {
        JsonObject p = new JsonObject();
        p.addProperty("total_pages", Math.max(totalPages, 1));
        p.addProperty("has_prev", page > 1);
        p.addProperty("has_next", page < totalPages);
        return p;
    }

    private static String nowYear() {
        return String.valueOf(LocalDate.now().getYear());
    }

    // ---------------------------------------------------------------------
    // 认证
    // ---------------------------------------------------------------------

    public static String getCsrfTokenFromLoginPage() {
        return null;
    }

    public static ApiResponse<LoginResponse> login(String account, String password) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("account", account);
        body.addProperty("password", password);
        String response = postJson(ApiConfig.API_LOGIN, body);
        JsonObject data = dataOf(response);
        String token = str(data, "token");
        if (!TextUtils.isEmpty(token)) {
            PreferenceManager.setToken(token);
        }
        String mmToken = str(data, "mm_token");
        if (!TextUtils.isEmpty(mmToken)) {
            PreferenceManager.setMmToken(mmToken);
        }
        if (data.has("mm_user") && data.get("mm_user").isJsonObject()) {
            PreferenceManager.setMmUser(data.get("mm_user").toString());
        }
        JsonObject out = new JsonObject();
        out.add("user", userToOld(data.has("user") && data.get("user").isJsonObject()
                ? data.getAsJsonObject("user") : new JsonObject()));
        out.addProperty("redirect", "");
        Type type = new TypeToken<ApiResponse<LoginResponse>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    private static String wrapData(JsonElement data, String original) {
        try {
            JsonObject obj = JsonParser.parseString(original).getAsJsonObject();
            String message = str(obj, "message");
            JsonObject out = new JsonObject();
            out.addProperty("code", 200);
            out.addProperty("message", message);
            out.add("data", data);
            return out.toString();
        } catch (Exception e) {
            return envelope(data);
        }
    }

    public static ApiResponse<Object> logout() {
        PreferenceManager.setToken("");
        ApiClient.clearCookies();
        return simple(envelope(new JsonObject()));
    }

    public static ApiResponse<Map<String, Object>> checkLogin() throws IOException {
        String response = get(ApiConfig.API_ME);
        JsonObject data = dataOf(response);
        JsonObject out = new JsonObject();
        out.add("user", userToOld(data.has("user") && data.get("user").isJsonObject()
                ? data.getAsJsonObject("user") : new JsonObject()));
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<User> getUserInfo() throws IOException {
        String response = get(ApiConfig.API_ME);
        JsonObject data = dataOf(response);
        JsonObject user = data.has("user") && data.get("user").isJsonObject()
                ? data.getAsJsonObject("user") : new JsonObject();
        Type type = new TypeToken<ApiResponse<User>>() {
        }.getType();
        return gson.fromJson(wrapData(userToOld(user), response), type);
    }

    public static ApiResponse<cn.zmvip.z888.model.MmSession> getMmSession() throws IOException {
        String response = get(ApiConfig.API_ME);
        JsonObject data = dataOf(response);
        JsonObject out = new JsonObject();
        out.addProperty("token", PreferenceManager.getToken());
        out.addProperty("expiresAt", "");
        JsonObject user = data.has("user") && data.get("user").isJsonObject()
                ? data.getAsJsonObject("user") : new JsonObject();
        out.add("user", user);
        Type type = new TypeToken<ApiResponse<cn.zmvip.z888.model.MmSession>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<cn.zmvip.z888.model.MmNoticeResponse> getMmNotices() {
        cn.zmvip.z888.model.MmNoticeResponse empty = new cn.zmvip.z888.model.MmNoticeResponse();
        Type type = new TypeToken<ApiResponse<cn.zmvip.z888.model.MmNoticeResponse>>() {
        }.getType();
        return gson.fromJson(wrapData(gson.toJsonTree(empty), envelope(new JsonObject())), type);
    }

    public static ApiResponse<cn.zmvip.z888.model.MmAppLatest> getMmAppLatest() {
        return gson.fromJson(failure("暂不支持"), new TypeToken<ApiResponse<cn.zmvip.z888.model.MmAppLatest>>() {
        }.getType());
    }

    public static ApiResponse<Map<String, String>> getCsrfToken() {
        Map<String, String> data = new HashMap<>();
        data.put("token", "");
        Type type = new TypeToken<ApiResponse<Map<String, String>>>() {
        }.getType();
        return gson.fromJson(wrapData(gson.toJsonTree(data), envelope(new JsonObject())), type);
    }

    public static ApiResponse<Map<String, Object>> getSystemConfig() throws IOException {
        String response = get(ApiConfig.API_SITE_CONFIG);
        JsonObject data = dataOf(response);
        JsonObject out = new JsonObject();
        out.add("settings", new JsonObject());
        out.addProperty("year_range", nowYear());
        out.addProperty("name", str(data, "name"));
        out.addProperty("domain", str(data, "domain"));
        out.addProperty("description", str(data, "description"));
        out.addProperty("version", str(data, "version"));
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    // ---------------------------------------------------------------------
    // 资产 / 净值
    // ---------------------------------------------------------------------

    public static ApiResponse<Map<String, Object>> getOverview() throws IOException {
        String response = get("/api/overview");
        JsonObject data = dataOf(response);
        JsonObject out = new JsonObject();
        copy(data, out, "available_cash", "available_cash");
        copy(data, out, "latest_asset", "latest_asset");
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<Map<String, Object>> getAssets(int page) throws IOException {
        int pageSize = 20;
        String response = get(ApiConfig.API_ASSETS);
        JsonArray rows = arrayOf(response);
        List<JsonObject> list = new ArrayList<>();
        for (JsonElement el : rows) {
            if (el.isJsonObject()) {
                list.add(assetToOld(el.getAsJsonObject()));
            }
        }
        // 新接口按日期升序，旧列表需要最新在前
        java.util.Collections.reverse(list);
        int total = list.size();
        int totalPages = (int) Math.ceil(total / (double) pageSize);
        if (totalPages < 1) {
            totalPages = 1;
        }
        int from = Math.max(0, (page - 1) * pageSize);
        int to = Math.min(total, from + pageSize);
        JsonArray paged = new JsonArray();
        if (from < to) {
            for (int i = from; i < to; i++) {
                paged.add(list.get(i));
            }
        }
        JsonObject out = new JsonObject();
        out.add("list", paged);
        out.add("pagination", pagination(page, totalPages, total));
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static List<DailyAsset> getAssetRecords(String from, String to) throws IOException {
        StringBuilder url = new StringBuilder(ApiConfig.API_ASSETS);
        boolean hasQuery = false;
        if (from != null && !from.isEmpty()) {
            url.append(hasQuery ? "&" : "?").append("from=").append(URLEncoder.encode(from, "UTF-8"));
            hasQuery = true;
        }
        if (to != null && !to.isEmpty()) {
            url.append(hasQuery ? "&" : "?").append("to=").append(URLEncoder.encode(to, "UTF-8"));
        }
        String response = get(url.toString());
        JsonArray rows = arrayOf(response);
        List<JsonObject> mapped = new ArrayList<>();
        for (JsonElement el : rows) {
            if (el.isJsonObject()) {
                mapped.add(assetToOld(el.getAsJsonObject()));
            }
        }
        java.util.Collections.reverse(mapped);
        JsonArray arr = new JsonArray();
        for (JsonObject o : mapped) {
            arr.add(o);
        }
        Type type = new TypeToken<List<DailyAsset>>() {
        }.getType();
        List<DailyAsset> list = gson.fromJson(arr, type);
        return list != null ? list : new ArrayList<>();
    }

    public static ApiResponse<Object> setAvailableCash(String assetDate, double cash) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("asset_date", assetDate);
        body.addProperty("cash", cash);
        String response = postJson("/api/assets/cash", body);
        return simple(response);
    }

    public static ApiResponse<Map<String, Object>> addAsset(String assetDate, double totalAsset,
                                                            double cash, double stockValue, boolean forceAdd) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("asset_date", assetDate);
        body.addProperty("total_asset", totalAsset);
        body.addProperty("cash", cash);
        body.addProperty("stock_value", stockValue);
        body.addProperty("force_add", forceAdd);
        String response = postJson(ApiConfig.API_ASSETS, body);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(response, type);
    }

    public static ApiResponse<Object> deleteAsset(int assetId) throws IOException {
        return deleteAsset(assetId, null);
    }

    public static ApiResponse<Object> deleteAsset(int assetId, String password) throws IOException {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        if (password != null) {
            body.addProperty("password", password);
        }
        String response = deleteJson(ApiConfig.API_ASSETS + "/" + assetId, body);
        return simple(response);
    }

    public static ApiResponse<Map<String, Object>> getReturnChart(String period, String startDate, String endDate) throws IOException {
        String url = ApiConfig.API_ASSETS_RETURN_CHART + "?period=" + period;
        if (!TextUtils.isEmpty(startDate)) {
            url += "&start_date=" + startDate;
        }
        if (!TextUtils.isEmpty(endDate)) {
            url += "&end_date=" + endDate;
        }
        String response = get(url);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(response, type);
    }

    public static ApiResponse<Map<String, Object>> getNetValueChart(String period) throws IOException {
        String url = ApiConfig.API_NET_VALUE_CHART;
        LocalDate today = LocalDate.now();
        String from = "";
        if ("1m".equals(period)) {
            from = today.minusMonths(1).toString();
        } else if ("3m".equals(period)) {
            from = today.minusMonths(3).toString();
        } else if ("6m".equals(period)) {
            from = today.minusMonths(6).toString();
        } else if ("1y".equals(period)) {
            from = today.minusYears(1).toString();
        }
        if (!TextUtils.isEmpty(from)) {
            url += "?from=" + from;
        }
        String response = get(url);
        JsonArray rows = arrayOf(response);
        JsonArray dates = new JsonArray();
        JsonArray values = new JsonArray();
        for (JsonElement el : rows) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject row = el.getAsJsonObject();
            dates.add(str(row, "value_date"));
            values.add(num(row, "net_value"));
        }
        JsonObject out = new JsonObject();
        out.add("dates", dates);
        out.add("net_values", values);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<Map<String, Object>> getProfitDetail() throws IOException {
        String response = get(ApiConfig.API_ASSETS);
        JsonArray rows = arrayOf(response);

        java.util.TreeMap<String, Double> profitByDate = new java.util.TreeMap<>();
        java.util.TreeMap<String, Double> profitByMonth = new java.util.TreeMap<>();
        java.util.TreeMap<Integer, Double> profitByYear = new java.util.TreeMap<>();
        for (JsonElement el : rows) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject row = el.getAsJsonObject();
            String date = str(row, "asset_date");
            if (date == null || date.length() < 7) {
                continue;
            }
            double profit = num(row, "daily_profit");
            profitByDate.put(date, profit);
            String ym = date.substring(0, 7);
            Double m = profitByMonth.get(ym);
            profitByMonth.put(ym, (m == null ? 0 : m) + profit);
            try {
                int year = Integer.parseInt(date.substring(0, 4));
                Double y = profitByYear.get(year);
                profitByYear.put(year, (y == null ? 0 : y) + profit);
            } catch (Exception ignored) {
            }
        }

        JsonArray dailyProfitData = new JsonArray();
        List<String> months = new ArrayList<>(profitByMonth.keySet());
        java.util.Collections.sort(months, java.util.Collections.reverseOrder());
        for (String ym : months) {
            int year;
            int month;
            try {
                year = Integer.parseInt(ym.substring(0, 4));
                month = Integer.parseInt(ym.substring(5, 7));
            } catch (Exception e) {
                continue;
            }
            JsonObject monthObj = new JsonObject();
            monthObj.addProperty("year", year);
            monthObj.addProperty("month", month);
            Double total = profitByMonth.get(ym);
            monthObj.addProperty("profit", total == null ? 0 : total);
            monthObj.add("calendar", buildMonthCalendar(year, month, profitByDate));
            dailyProfitData.add(monthObj);
        }

        JsonArray monthlyProfitData = new JsonArray();
        for (Map.Entry<String, Double> e : profitByMonth.entrySet()) {
            JsonObject o = new JsonObject();
            o.addProperty("year_month", e.getKey());
            o.addProperty("profit", e.getValue());
            monthlyProfitData.add(o);
        }

        JsonArray yearlyProfitData = new JsonArray();
        List<Integer> years = new ArrayList<>(profitByYear.keySet());
        java.util.Collections.sort(years, java.util.Collections.reverseOrder());
        for (Integer year : years) {
            JsonObject o = new JsonObject();
            o.addProperty("year", String.valueOf(year));
            o.addProperty("profit", profitByYear.get(year));
            yearlyProfitData.add(o);
        }

        JsonObject out = new JsonObject();
        out.add("dailyProfitData", dailyProfitData);
        out.add("monthlyProfitData", monthlyProfitData);
        out.add("yearlyProfitData", yearlyProfitData);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    private static JsonArray buildMonthCalendar(int year, int month, java.util.TreeMap<String, Double> profitByDate) {
        LocalDate first = LocalDate.of(year, month, 1);
        int length = first.lengthOfMonth();
        int firstOffset = first.getDayOfWeek().getValue() - 1;
        java.util.TreeMap<Integer, JsonObject> weeks = new java.util.TreeMap<>();
        for (int day = 1; day <= length; day++) {
            LocalDate date = LocalDate.of(year, month, day);
            int dow = date.getDayOfWeek().getValue() - 1;
            if (dow >= 5) {
                continue;
            }
            int row = (firstOffset + day - 1) / 7;
            JsonObject week = weeks.get(row);
            if (week == null) {
                week = new JsonObject();
                weeks.put(row, week);
            }
            JsonObject dayObj = new JsonObject();
            dayObj.addProperty("day", day);
            String key = date.toString();
            Double profit = profitByDate.get(key);
            dayObj.addProperty("profit", profit == null ? 0 : profit);
            dayObj.addProperty("is_current_month", true);
            week.add(String.valueOf(dow + 1), dayObj);
        }
        JsonArray calendar = new JsonArray();
        for (Map.Entry<Integer, JsonObject> entry : weeks.entrySet()) {
            JsonObject week = entry.getValue();
            double weekProfit = 0;
            for (int i = 1; i <= 5; i++) {
                if (week.has(String.valueOf(i)) && week.get(String.valueOf(i)).isJsonObject()) {
                    weekProfit += num(week.getAsJsonObject(String.valueOf(i)), "profit");
                }
            }
            week.addProperty("week", weekProfit);
            calendar.add(week);
        }
        return calendar;
    }

    public static ApiResponse<Map<String, Map<String, Object>>> getIndices() throws IOException {
        String response = get(ApiConfig.API_STOCK_INDICES + "?limit=1");
        JsonObject latest = new JsonObject();
        JsonElement el = JsonParser.parseString(response);
        if (el.isJsonObject() && el.getAsJsonObject().has("data")) {
            JsonElement data = el.getAsJsonObject().get("data");
            if (data.isJsonArray() && data.getAsJsonArray().size() > 0) {
                latest = data.getAsJsonArray().get(0).getAsJsonObject();
            } else if (data.isJsonObject()) {
                latest = data.getAsJsonObject();
            }
        }
        JsonObject out = new JsonObject();
        out.add("sh000001", indexItem("上证指数", num(latest, "shanghai_index"), num(latest, "shanghai_change")));
        out.add("sz399001", indexItem("深证成指", num(latest, "shenzhen_index"), num(latest, "shenzhen_change")));
        out.add("sz399006", indexItem("创业板指", num(latest, "chinext_index"), num(latest, "chinext_change")));
        out.add("bj899050", indexItem("北证50", num(latest, "beijing_index"), num(latest, "beijing_change")));
        Type type = new TypeToken<ApiResponse<Map<String, Map<String, Object>>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static List<String> getTradingDates() throws IOException {
        String response = get(ApiConfig.API_STOCK_INDICES + "?limit=120");
        List<String> dates = new ArrayList<>();
        JsonElement el = JsonParser.parseString(response);
        if (el.isJsonObject() && el.getAsJsonObject().has("data")) {
            JsonElement data = el.getAsJsonObject().get("data");
            if (data.isJsonArray()) {
                for (JsonElement e : data.getAsJsonArray()) {
                    if (e.isJsonObject()) {
                        String d = str(e.getAsJsonObject(), "index_date");
                        if (d != null && d.length() >= 10) {
                            dates.add(d.substring(0, 10));
                        }
                    }
                }
            }
        }
        dates.sort(null);
        return dates;
    }

    private static JsonObject indexItem(String name, double price, double change) {
        JsonObject item = new JsonObject();
        item.addProperty("stock_name", name);
        item.addProperty("current_price", price);
        item.addProperty("change_percent", change);
        return item;
    }

    // ---------------------------------------------------------------------
    // 转让
    // ---------------------------------------------------------------------

    public static ApiResponse<List<Transfer>> getTransfers(int page) throws IOException {
        String response = get(ApiConfig.API_TRANSFERS + "?page=" + page);
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("list") && data.get("list").isJsonArray()
                ? data.getAsJsonArray("list") : new JsonArray();
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (el.isJsonObject()) {
                list.add(transferToOld(el.getAsJsonObject()));
            }
        }
        Type type = new TypeToken<ApiResponse<List<Transfer>>>() {
        }.getType();
        return gson.fromJson(wrapData(list, response), type);
    }

    public static ApiResponse<Map<String, Object>> getMyTransfers() throws IOException {
        String response = get(ApiConfig.API_TRANSFERS + "?page=1&size=100");
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("list") && data.get("list").isJsonArray()
                ? data.getAsJsonArray("list") : new JsonArray();
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (el.isJsonObject()) {
                list.add(transferToOld(el.getAsJsonObject()));
            }
        }
        JsonObject out = new JsonObject();
        out.add("transfers", list);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<Object> addTransfer(String transferType, int friendId, double amount,
                                                  String transferDate, String notes, String secondPassword) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("to_uid", friendId);
        body.addProperty("amount", amount);
        body.addProperty("notes", notes);
        body.addProperty("password", secondPassword);
        body.addProperty("transfer_type", transferType);
        String response = postJson(ApiConfig.API_TRANSFERS, body);
        return simple(response);
    }

    public static ApiResponse<Object> addTransferRequest(String transferType, int managerId, double amount,
                                                         String transferDate, String notes, String secondPassword,
                                                         String productId, String productName) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("manager_id", managerId);
        body.addProperty("product_id", productId == null ? "" : productId);
        body.addProperty("transfer_type", transferType);
        body.addProperty("amount", amount);
        body.addProperty("transfer_date", transferDate);
        body.addProperty("notes", notes);
        body.addProperty("password", secondPassword);
        String response = postJson(ApiConfig.API_FUND_REQUESTS, body);
        return simple(response);
    }

    public static ApiResponse<Object> confirmTransfer(int transferId, String secondPassword) throws IOException {
        String response = postJson(ApiConfig.API_TRANSFERS + "/" + transferId + "/confirm", new JsonObject());
        return simple(response);
    }

    public static ApiResponse<Object> rejectTransfer(int transferId, String secondPassword) {
        return simple(failure("该转让记录暂不支持拒绝"));
    }

    public static ApiResponse<Object> cancelTransfer(int transferId, String secondPassword) throws IOException {
        return passwordAction("/api/fund/transfers/" + transferId + "/cancel", secondPassword);
    }

    public static ApiResponse<Object> cancelDeleteRequest(int transferId, String secondPassword) throws IOException {
        return passwordAction("/api/fund/transfers/" + transferId + "/delete-cancel", secondPassword);
    }

    public static ApiResponse<Object> confirmDeleteTransfer(int transferId, String secondPassword) throws IOException {
        return passwordAction("/api/fund/transfers/" + transferId + "/delete-confirm", secondPassword);
    }

    public static ApiResponse<Object> confirmInvestorChange(int requestId, String secondPassword) throws IOException {
        return passwordAction("/api/invest/change-requests/" + requestId + "/confirm", secondPassword);
    }

    public static ApiResponse<Object> rejectInvestorChange(int requestId, String secondPassword) throws IOException {
        return passwordAction("/api/invest/change-requests/" + requestId + "/reject", secondPassword);
    }

    public static ApiResponse<Object> cancelEditRequest(int requestId, String password) throws IOException {
        return passwordAction("/api/fund/change-requests/" + requestId + "/cancel", password);
    }

    private static ApiResponse<Object> passwordAction(String path, String password) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("password", password == null ? "" : password);
        return simple(postJson(path, body));
    }

    // ---------------------------------------------------------------------
    // 好友 / 通知 / 待办
    // ---------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    public static ApiResponse<List<Friend>> getFriends() throws IOException {
        String response = get(ApiConfig.API_FRIENDS_LIST);
        JsonArray rows = arrayOf(response);
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject row = el.getAsJsonObject();
            JsonObject f = new JsonObject();
            f.addProperty("id", lng(row, "id"));
            f.addProperty("username", str(row, "real_name"));
            f.addProperty("realName", str(row, "real_name"));
            list.add(f);
        }
        Type type = new TypeToken<ApiResponse<List<Friend>>>() {
        }.getType();
        return gson.fromJson(wrapData(list, response), type);
    }

    public static ApiResponse<List<BoundAccount>> getAccountBindings() throws IOException {
        String response = get(ApiConfig.API_ACCOUNT_BINDINGS);
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("list") && data.get("list").isJsonArray()
                ? data.getAsJsonArray("list") : new JsonArray();
        Type type = new TypeToken<ApiResponse<List<BoundAccount>>>() {
        }.getType();
        return gson.fromJson(wrapData(rows, response), type);
    }

    public static ApiResponse<Object> bindAccount(int userId) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("user_id", userId);
        return simple(postJson(ApiConfig.API_ACCOUNT_BINDINGS, body));
    }

    public static ApiResponse<Object> unbindAccount(int userId) throws IOException {
        return simple(postJson(ApiConfig.API_ACCOUNT_BINDINGS + "/" + userId + "/remove", new JsonObject()));
    }

    public static ApiResponse<List<Notification>> getNotifications(int page) throws IOException {
        String response = get(ApiConfig.API_NOTIFICATIONS + "?page=" + page);
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("list") && data.get("list").isJsonArray()
                ? data.getAsJsonArray("list") : new JsonArray();
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (el.isJsonObject()) {
                list.add(notificationToOld(el.getAsJsonObject()));
            }
        }
        Type type = new TypeToken<ApiResponse<List<Notification>>>() {
        }.getType();
        return gson.fromJson(wrapData(list, response), type);
    }

    public static ApiResponse<Object> markNotificationRead(int notificationId) throws IOException {
        return simple(postJson(ApiConfig.API_NOTIFICATIONS + "/" + notificationId + "/read", new JsonObject()));
    }

    public static ApiResponse<Object> markAllNotificationsRead() throws IOException {
        return simple(postJson(ApiConfig.API_NOTIFICATIONS + "/read-all", new JsonObject()));
    }

    public static ApiResponse<List<OperationLog>> getOperationLogs(int limit) throws IOException {
        String response = get(ApiConfig.API_OPERATION_LOGS + "?limit=" + limit);
        JsonArray rows = arrayOf(response);
        Type type = new TypeToken<ApiResponse<List<OperationLog>>>() {
        }.getType();
        return gson.fromJson(wrapData(rows, response), type);
    }

    public static ApiResponse<Integer> getUnreadCount() throws IOException {
        String response = get(ApiConfig.API_NOTIFICATIONS + "?page=1&size=1");
        JsonObject data = dataOf(response);
        JsonElement count = data.has("unread") ? data.get("unread")
                : new com.google.gson.JsonPrimitive(0);
        Type type = new TypeToken<ApiResponse<Integer>>() {
        }.getType();
        return gson.fromJson(wrapData(count, response), type);
    }

    public static ApiResponse<List<TodoItem>> getTodoItems() throws IOException {
        JsonArray items = new JsonArray();
        String transfers = get(ApiConfig.API_TRANSFERS + "?page=1&size=100");
        JsonObject tData = dataOf(transfers);
        JsonArray tRows = tData.has("list") && tData.get("list").isJsonArray()
                ? tData.getAsJsonArray("list") : new JsonArray();
        int me = PreferenceManager.getUserId();
        for (JsonElement el : tRows) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject row = el.getAsJsonObject();
            boolean confirmed = lng(row, "confirmed") == 1;
            boolean deleteRequested = lng(row, "delete_requested") == 1;
            if (confirmed && !deleteRequested) {
                continue;
            }
            long fromUid = lng(row, "from_uid");
            JsonObject item = new JsonObject();
            item.addProperty("type", deleteRequested ? "transfer_delete" : "transfer_confirm");
            item.addProperty("id", lng(row, "id"));
            item.addProperty("transfer_id", lng(row, "id"));
            item.addProperty("transfer_type", str(row, "transfer_type"));
            item.addProperty("amount", num(row, "amount"));
            item.addProperty("from_user_id", fromUid);
            item.addProperty("to_user_id", lng(row, "to_uid"));
            item.addProperty("delete_requester_id", lng(row, "delete_requester_id"));
            item.addProperty("isInitiator", fromUid == me);
            item.addProperty("created_at", str(row, "created_at"));
            item.addProperty("product_name", str(row, "product_name"));
            items.add(item);
        }
        Type type = new TypeToken<ApiResponse<List<TodoItem>>>() {
        }.getType();
        return gson.fromJson(wrapData(items, transfers), type);
    }

    // ---------------------------------------------------------------------
    // 基金 / 投资
    // ---------------------------------------------------------------------

    public static ApiResponse<Map<String, Object>> getPersonalInvestStats() throws IOException {
        String response = get(ApiConfig.API_INVEST_SUMMARY);
        JsonObject data = dataOf(response);
        double totalAsset = 0;
        double totalPrincipal = 0;
        double totalProfit = 0;
        double totalDailyProfit = 0;
        if (data.has("invest_records") && data.get("invest_records").isJsonArray()) {
            for (JsonElement el : data.getAsJsonArray("invest_records")) {
                if (!el.isJsonObject()) {
                    continue;
                }
                JsonObject row = el.getAsJsonObject();
                totalAsset += num(row, "total_asset");
                totalPrincipal += num(row, "principal");
                totalProfit += num(row, "profit");
                totalDailyProfit += num(row, "daily_profit");
            }
        }
        JsonObject out = new JsonObject();
        out.addProperty("total_asset", totalAsset);
        out.addProperty("total_principal", totalPrincipal);
        out.addProperty("total_profit", totalProfit);
        out.addProperty("total_daily_profit", totalDailyProfit);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<Map<String, Object>> getPersonalInvestTransfers(String filterDate, String filterProduct,
                                                                              String filterManager, String filterType) throws IOException {
        return getPersonalInvestTransfers(filterDate, filterProduct, filterManager, filterType, 1);
    }

    public static ApiResponse<Map<String, Object>> getPersonalInvestTransfers(String filterDate, String filterProduct,
                                                                              String filterManager, String filterType, int page) throws IOException {
        StringBuilder url = new StringBuilder(ApiConfig.API_INVEST_SUMMARY);
        url.append("?page=").append(Math.max(1, page)).append("&size=20");
        if (!TextUtils.isEmpty(filterDate)) {
            url.append("&date=").append(URLEncoder.encode(filterDate, "UTF-8"));
        }
        if (!TextUtils.isEmpty(filterProduct)) {
            url.append("&product=").append(URLEncoder.encode(filterProduct, "UTF-8"));
        }
        if (!TextUtils.isEmpty(filterManager)) {
            url.append("&manager=").append(URLEncoder.encode(filterManager, "UTF-8"));
        }
        if (!TextUtils.isEmpty(filterType)) {
            url.append("&type=").append(URLEncoder.encode(filterType, "UTF-8"));
        }
        String response = get(url.toString());
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("transfers") && data.get("transfers").isJsonArray()
                ? data.getAsJsonArray("transfers") : new JsonArray();
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (el.isJsonObject()) {
                list.add(transferToOld(el.getAsJsonObject()));
            }
        }

        int total = (int) lng(data, "total");
        int pageSize = (int) lng(data, "size");
        if (pageSize < 1) {
            pageSize = 20;
        }
        int currentPage = (int) lng(data, "page");
        if (currentPage < 1) {
            currentPage = Math.max(1, page);
        }
        int totalPages = (int) Math.ceil(total / (double) pageSize);
        if (totalPages < 1) {
            totalPages = 1;
        }

        JsonObject pagination = new JsonObject();
        pagination.addProperty("page", currentPage);
        pagination.addProperty("currentPage", currentPage);
        pagination.addProperty("total_pages", totalPages);
        pagination.addProperty("totalPages", totalPages);
        pagination.addProperty("total", total);
        pagination.addProperty("hasPrev", currentPage > 1);
        pagination.addProperty("hasNext", currentPage < totalPages);

        JsonArray productArr = new JsonArray();
        if (data.has("all_products") && data.get("all_products").isJsonArray()) {
            for (JsonElement el : data.getAsJsonArray("all_products")) {
                if (!el.isJsonObject()) {
                    continue;
                }
                JsonObject product = el.getAsJsonObject();
                JsonObject item = new JsonObject();
                item.addProperty("product_id", str(product, "product_id"));
                productArr.add(item);
            }
        }
        JsonArray managerArr = new JsonArray();
        if (data.has("all_managers") && data.get("all_managers").isJsonArray()) {
            for (JsonElement el : data.getAsJsonArray("all_managers")) {
                if (!el.isJsonObject()) {
                    continue;
                }
                JsonObject manager = el.getAsJsonObject();
                JsonObject item = new JsonObject();
                item.addProperty("id", lng(manager, "id"));
                item.addProperty("real_name", str(manager, "real_name"));
                managerArr.add(item);
            }
        }
        JsonObject filterOptions = new JsonObject();
        filterOptions.add("dates", new JsonArray());
        filterOptions.add("products", productArr);
        filterOptions.add("managers", managerArr);

        JsonObject out = new JsonObject();
        out.add("transfers", list);
        out.add("pagination", pagination);
        out.add("filter_options", filterOptions);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<List<FundRecord>> getMyInvestFunds() throws IOException {
        String response = get(ApiConfig.API_INVEST_SUMMARY);
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("invest_records") && data.get("invest_records").isJsonArray()
                ? data.getAsJsonArray("invest_records") : new JsonArray();
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject row = el.getAsJsonObject();
            JsonObject f = new JsonObject();
            f.addProperty("investorId", PreferenceManager.getUserId());
            f.addProperty("managerId", lng(row, "manager_id"));
            f.addProperty("username", str(row, "manager_name"));
            f.addProperty("realName", str(row, "manager_name"));
            f.addProperty("productId", str(row, "product_id"));
            f.addProperty("productName", str(row, "product_id"));
            f.addProperty("totalAsset", num(row, "total_asset"));
            f.addProperty("principal", num(row, "principal"));
            f.addProperty("shares", num(row, "shares"));
            f.addProperty("profit", num(row, "profit"));
            list.add(f);
        }
        Type type = new TypeToken<ApiResponse<List<FundRecord>>>() {
        }.getType();
        return gson.fromJson(wrapData(list, response), type);
    }

    public static ApiResponse<Map<String, Object>> getMyFundAsset(int managerId, String date, String productId) throws IOException {
        return getInvestDetail(managerId, productId);
    }

    public static ApiResponse<Map<String, Object>> getInvestFundDetail(int managerId, String productId) throws IOException {
        return getInvestDetail(managerId, productId);
    }

    public static ApiResponse<Map<String, Object>> getFundInvestorDetail(int investorId, String productId) throws IOException {
        String url = ApiConfig.API_FUND_INVESTOR_DETAIL + "?investor_id=" + investorId;
        if (!TextUtils.isEmpty(productId)) {
            url += "&product_id=" + productId;
        }
        String response = get(url);
        JsonObject data = dataOf(response);
        JsonObject out = detailToOld(data, false);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    private static ApiResponse<Map<String, Object>> getInvestDetail(long managerId, String productId) throws IOException {
        String url = ApiConfig.API_INVEST_DETAIL + "?manager_id=" + managerId;
        if (!TextUtils.isEmpty(productId)) {
            url += "&product_id=" + productId;
        }
        String response = get(url);
        JsonObject data = dataOf(response);
        JsonObject out = detailToOld(data, true);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<Map<String, Object>> getInvestorDetail(int investorId, int assetPage, int transferPage) throws IOException {
        String url = ApiConfig.API_FUND_INVESTOR_DETAIL + "?investor_id=" + investorId;
        String response = get(url);
        JsonObject data = dataOf(response);
        JsonObject out = detailToOld(data, false);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<Map<String, Object>> getInvestorAsset(int investorId, String date) throws IOException {
        return getInvestorDetail(investorId, 1, 1);
    }

    private static JsonObject detailToOld(JsonObject data, boolean managerSide) {
        JsonObject out = new JsonObject();
        long id = managerSide ? lng(data, "manager_id") : lng(data, "investor_id");
        String name = managerSide ? str(data, "manager_name") : str(data, "investor_name");
        JsonObject investor = new JsonObject();
        investor.addProperty("investor_id", id);
        investor.addProperty("real_name", name);
        investor.addProperty("username", name);
        double ratio = 100;
        if (data.has("product") && data.get("product").isJsonObject()) {
            ratio = num(data.getAsJsonObject("product"), "dividend_ratio");
        }
        investor.addProperty("share_ratio", ratio);
        out.add("investor", investor);

        JsonArray assets = data.has("assets") && data.get("assets").isJsonArray()
                ? data.getAsJsonArray("assets") : new JsonArray();
        JsonArray transfers = data.has("transfers") && data.get("transfers").isJsonArray()
                ? data.getAsJsonArray("transfers") : new JsonArray();
        JsonObject latest = assets.size() > 0 && assets.get(0).isJsonObject()
                ? assets.get(0).getAsJsonObject() : new JsonObject();
        out.addProperty("principal", num(latest, "principal"));
        out.addProperty("shares", num(latest, "shares"));
        out.addProperty("totalAsset", num(latest, "total_asset"));
        out.addProperty("profit", num(latest, "total_asset") - num(latest, "principal"));
        if (latest.has("daily_profit") && !latest.get("daily_profit").isJsonNull()) {
            out.add("dailyProfit", latest.get("daily_profit"));
        }
        if (latest.has("daily_rate") && !latest.get("daily_rate").isJsonNull()) {
            out.add("dailyRate", latest.get("daily_rate"));
        }
        out.addProperty("currentNetValue", num(data, "net_value"));
        out.add("assetRecords", assets);
        out.add("assetPagination", subPagination(1, 1));
        JsonArray transferList = new JsonArray();
        for (JsonElement el : transfers) {
            if (el.isJsonObject()) {
                transferList.add(el.getAsJsonObject());
            }
        }
        out.add("transfers", transferList);
        out.add("transferPagination", subPagination(1, 1));
        out.add("transferSharesCalc", new JsonObject());
        return out;
    }

    public static ApiResponse<Map<String, Object>> getFundDetail(int managerId, int assetPage, int transferPage) throws IOException {
        return getInvestorDetail(managerId, assetPage, transferPage);
    }

    public static ApiResponse<List<Map<String, Object>>> getMyInvestors() throws IOException {
        String response = get(ApiConfig.API_FUND_SUMMARY);
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("investors") && data.get("investors").isJsonArray()
                ? data.getAsJsonArray("investors") : new JsonArray();
        JsonObject records = new JsonObject();
        if (data.has("investor_records") && data.get("investor_records").isJsonArray()) {
            for (JsonElement el : data.getAsJsonArray("investor_records")) {
                if (el.isJsonObject()) {
                    JsonObject rec = el.getAsJsonObject();
                    records.add(String.valueOf(lng(rec, "investor_id")), rec);
                }
            }
        }
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject inv = el.getAsJsonObject();
            JsonObject o = inv.deepCopy();
            String key = String.valueOf(lng(inv, "investor_id"));
            double ratio = lng(inv, "investor_id") == PreferenceManager.getUserId() ? 100 : 50;
            if (records.has(key) && records.get(key).isJsonObject()) {
                JsonObject rec = records.getAsJsonObject(key);
                copy(rec, o, "shares", "total_shares");
                copy(rec, o, "principal", "principal");
                copy(rec, o, "total_asset", "total_asset");
                copy(rec, o, "profit", "profit");
                copy(rec, o, "start_date", "start_date");
            }
            if (!o.has("share_ratio")) {
                o.addProperty("share_ratio", ratio);
            }
            if (!o.has("manager_id")) {
                o.addProperty("manager_id", PreferenceManager.getUserId());
            }
            if (!o.has("username")) {
                o.addProperty("username", str(inv, "real_name"));
            }
            list.add(o);
        }
        Type type = new TypeToken<ApiResponse<List<Map<String, Object>>>>() {
        }.getType();
        return gson.fromJson(wrapData(list, response), type);
    }

    public static ApiResponse<List<Map<String, Object>>> getInvestRecords() throws IOException {
        String response = get(ApiConfig.API_FUND_SUMMARY);
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("investor_records") && data.get("investor_records").isJsonArray()
                ? data.getAsJsonArray("investor_records") : new JsonArray();
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject row = el.getAsJsonObject();
            JsonObject o = new JsonObject();
            o.addProperty("investor_id", lng(row, "investor_id"));
            o.addProperty("manager_id", lng(row, "investor_id"));
            o.addProperty("real_name", str(row, "investor_name"));
            o.addProperty("username", str(row, "investor_name"));
            o.addProperty("product_id", str(row, "product_id"));
            o.addProperty("principal", num(row, "principal"));
            o.addProperty("shares", num(row, "shares"));
            o.addProperty("total_asset", num(row, "total_asset"));
            o.addProperty("profit", num(row, "profit"));
            o.addProperty("start_date", str(row, "start_date"));
            list.add(o);
        }
        Type type = new TypeToken<ApiResponse<List<Map<String, Object>>>>() {
        }.getType();
        return gson.fromJson(wrapData(list, response), type);
    }

    public static ApiResponse<Map<String, Object>> getMyDividends() throws IOException {
        String response = get(ApiConfig.API_FUND_SUMMARY);
        JsonObject data = dataOf(response);
        JsonObject dividends = data.has("dividends") && data.get("dividends").isJsonObject()
                ? data.getAsJsonObject("dividends") : new JsonObject();
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(dividends, response), type);
    }

    public static ApiResponse<Map<String, Object>> getFundFlowStats() throws IOException {
        String response = get(ApiConfig.API_FUND_SUMMARY);
        JsonObject data = dataOf(response);
        JsonObject stats = data.has("stats") && data.get("stats").isJsonObject()
                ? data.getAsJsonObject("stats") : new JsonObject();
        double totalIn = num(stats, "total_in");
        double totalOut = num(stats, "total_out");
        JsonObject out = new JsonObject();
        out.addProperty("total_in", totalIn);
        out.addProperty("total_out", totalOut);
        out.addProperty("net_buy", totalIn - totalOut);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<Map<String, Object>> getMyFundTransfers(String filterDate, String filterProduct,
                                                                      String filterInvestor, String filterType, int page) throws IOException {
        String response = get(ApiConfig.API_TRANSFERS + "?page=" + page + "&size=50");
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("list") && data.get("list").isJsonArray()
                ? data.getAsJsonArray("list") : new JsonArray();
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (el.isJsonObject()) {
                list.add(transferToOld(el.getAsJsonObject()));
            }
        }
        JsonObject out = new JsonObject();
        out.add("transfers", list);
        int total = (int) num(data, "total");
        int size = (int) Math.max(num(data, "size"), 1);
        int totalPages = (int) Math.ceil(total / (double) size);
        out.add("pagination", pagination(page, Math.max(totalPages, 1), total));
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, response), type);
    }

    public static ApiResponse<Map<String, Object>> getFundRecordsCompat() throws IOException {
        return getPersonalInvestStats();
    }

    public static ApiResponse<List<Map<String, Object>>> getProducts() throws IOException {
        String response = get(ApiConfig.API_PRODUCTS);
        Type type = new TypeToken<ApiResponse<List<Map<String, Object>>>>() {
        }.getType();
        return gson.fromJson(response, type);
    }

    public static ApiResponse<List<Map<String, Object>>> getManagerProducts(int managerId, String transferType) throws IOException {
        String url = ApiConfig.API_MANAGER_PRODUCTS + "?manager_id=" + managerId;
        if (!TextUtils.isEmpty(transferType)) {
            url += "&transfer_type=" + transferType;
        }
        String response = get(url);
        Type type = new TypeToken<ApiResponse<List<Map<String, Object>>>>() {
        }.getType();
        return gson.fromJson(response, type);
    }

    public static ApiResponse<Object> editInvestor(int investorRelId, double shareRatio, String startDate,
                                                   String notes, String password) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("share_ratio", shareRatio);
        body.addProperty("start_date", startDate);
        body.addProperty("notes", notes);
        body.addProperty("password", password);
        return simple(postJson("/api/fund/investors/" + investorRelId + "/edit", body));
    }

    public static ApiResponse<Map<String, Object>> getTTradingNotes() throws IOException {
        String response = get(ApiConfig.API_T_TRADING_NOTES);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(response, type);
    }

    private static JsonObject tPlanBody(TTradingPlan plan) {
        JsonObject body = new JsonObject();
        body.addProperty("stock_code", plan.stockCode);
        body.addProperty("stock_name", plan.stockName);
        body.addProperty("start_date", plan.startDate);
        body.addProperty("ratio", plan.ratio);
        body.addProperty("base_price", plan.basePrice);
        body.addProperty("suggest_mode", plan.suggestMode);
        body.addProperty("current_price", plan.currentPrice);
        body.addProperty("buy_qty", plan.buyQty);
        body.addProperty("sell_qty", plan.sellQty);
        body.addProperty("fee_rate", plan.feeRate);
        body.addProperty("fee_rate_unit", plan.feeRateUnit);
        body.addProperty("min_fee", plan.minFee);
        body.addProperty("stamp_duty_rate", plan.stampDutyRate);
        body.addProperty("transfer_fee_rate", plan.transferFeeRate);
        body.addProperty("note", plan.note);
        body.addProperty("status", plan.status);
        return body;
    }

    private static JsonObject tTradeBody(TTradingTrade trade) {
        JsonObject body = new JsonObject();
        body.addProperty("trade_date", trade.tradeDate);
        body.addProperty("side", trade.side);
        body.addProperty("price", trade.price);
        body.addProperty("qty", trade.qty);
        if (trade.fee >= 0) {
            body.addProperty("fee", trade.fee);
        }
        body.addProperty("note", trade.note);
        return body;
    }

    public static ApiResponse<TTradingPlansResult> getTTradingPlans(String keyword, String status) throws IOException {
        String url = "/api/t-trading/plans";
        StringBuilder sb = new StringBuilder(url);
        boolean first = true;
        if (!TextUtils.isEmpty(keyword)) {
            sb.append(first ? "?" : "&").append("keyword=").append(URLEncoder.encode(keyword, "UTF-8"));
            first = false;
        }
        if (!TextUtils.isEmpty(status)) {
            sb.append(first ? "?" : "&").append("status=").append(URLEncoder.encode(status, "UTF-8"));
        }
        Type type = new TypeToken<ApiResponse<TTradingPlansResult>>() {
        }.getType();
        return gson.fromJson(get(sb.toString()), type);
    }

    public static ApiResponse<TTradingPlanDetail> getTTradingPlan(long id) throws IOException {
        Type type = new TypeToken<ApiResponse<TTradingPlanDetail>>() {
        }.getType();
        return gson.fromJson(get("/api/t-trading/plans/" + id), type);
    }

    public static ApiResponse<TTradingPlanDetail> createTTradingPlan(TTradingPlan plan) throws IOException {
        Type type = new TypeToken<ApiResponse<TTradingPlanDetail>>() {
        }.getType();
        return gson.fromJson(postJson("/api/t-trading/plans", tPlanBody(plan)), type);
    }

    public static ApiResponse<TTradingPlanDetail> updateTTradingPlan(long id, TTradingPlan plan) throws IOException {
        Type type = new TypeToken<ApiResponse<TTradingPlanDetail>>() {
        }.getType();
        return gson.fromJson(putJson("/api/t-trading/plans/" + id, tPlanBody(plan)), type);
    }

    public static ApiResponse<Object> deleteTTradingPlan(long id, String password) throws IOException {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("password", password);
        return simple(postJson("/api/t-trading/plans/" + id + "/remove", body));
    }

    public static ApiResponse<TTradingPlanDetail> createTTradingTrade(long planId, TTradingTrade trade) throws IOException {
        Type type = new TypeToken<ApiResponse<TTradingPlanDetail>>() {
        }.getType();
        return gson.fromJson(postJson("/api/t-trading/plans/" + planId + "/trades", tTradeBody(trade)), type);
    }

    public static ApiResponse<TTradingPlanDetail> updateTTradingTrade(long id, TTradingTrade trade) throws IOException {
        Type type = new TypeToken<ApiResponse<TTradingPlanDetail>>() {
        }.getType();
        return gson.fromJson(putJson("/api/t-trading/trades/" + id, tTradeBody(trade)), type);
    }

    public static ApiResponse<TTradingPlanDetail> deleteTTradingTrade(long id, String password) throws IOException {
        Type type = new TypeToken<ApiResponse<TTradingPlanDetail>>() {
        }.getType();
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("password", password);
        return gson.fromJson(postJson("/api/t-trading/trades/" + id + "/remove", body), type);
    }

    public static ApiResponse<List<StockSuggestion>> searchStocks(String keyword) throws IOException {
        Type type = new TypeToken<ApiResponse<List<StockSuggestion>>>() {
        }.getType();
        return gson.fromJson(get("/api/stocks/search?keyword=" + URLEncoder.encode(keyword, "UTF-8")), type);
    }

    public static ApiResponse<StockQuote> getStockQuote(String code) throws IOException {
        Type type = new TypeToken<ApiResponse<StockQuote>>() {
        }.getType();
        return gson.fromJson(get("/api/stocks/quote?code=" + URLEncoder.encode(code, "UTF-8")), type);
    }

    // ---------------------------------------------------------------------
    // 股票 / 持仓
    // ---------------------------------------------------------------------

    public static ApiResponse<List<Map<String, Object>>> getHoldings() throws IOException {
        return getStockHoldings();
    }

    public static ApiResponse<List<Map<String, Object>>> getStockWatchlist() throws IOException {
        String response = get(ApiConfig.API_MY_STOCKS);
        Type type = new TypeToken<ApiResponse<List<Map<String, Object>>>>() {
        }.getType();
        return gson.fromJson(response, type);
    }

    public static ApiResponse<List<Map<String, Object>>> getStockHoldings() throws IOException {
        String response = get(ApiConfig.API_MY_STOCKS);
        JsonArray rows = arrayOf(response);
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject row = el.getAsJsonObject();
            double shares = num(row, "total_shares");
            double cost = num(row, "total_cost");
            double price = num(row, "current_price");
            double marketValue = shares * price;
            double profit = marketValue - cost;
            double ratio = cost > 0 ? profit / cost * 100 : num(row, "change_percent");
            JsonObject o = row.deepCopy();
            o.addProperty("quantity", (int) shares);
            o.addProperty("avg_cost", num(row, "avg_cost"));
            o.addProperty("current_price", price);
            o.addProperty("market_value", marketValue);
            o.addProperty("profit", profit);
            o.addProperty("profit_percent", ratio);
            list.add(o);
        }
        Type type = new TypeToken<ApiResponse<List<Map<String, Object>>>>() {
        }.getType();
        return gson.fromJson(wrapData(list, response), type);
    }

    public static ApiResponse<Map<String, Object>> getStockSettings() throws IOException {
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(get("/api/my/stock-settings"), type);
    }

    public static ApiResponse<Object> saveStockSettings(double commissionRateBp, double minCommission,
                                                        double stampDutyPermille, double transferFeeRateBp) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("commission_rate_bp", commissionRateBp);
        body.addProperty("min_commission", minCommission);
        body.addProperty("stamp_duty_rate_permille", stampDutyPermille);
        body.addProperty("transfer_fee_rate_bp", transferFeeRateBp);
        return simple(putJson("/api/my/stock-settings", body));
    }

    public static ApiResponse<Object> addStockTransaction(String tradeType, String stockCode, String stockName,
                                                          String tradeDate, double tradePrice, double shares,
                                                          String notes, Double fee) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("trade_type", tradeType);
        body.addProperty("stock_code", stockCode);
        body.addProperty("stock_name", stockName == null ? "" : stockName);
        body.addProperty("trade_date", tradeDate);
        body.addProperty("trade_price", tradePrice);
        body.addProperty("shares", shares);
        body.addProperty("notes", notes == null ? "" : notes);
        if (fee != null) {
            body.addProperty("fee", fee);
        }
        return simple(postJson(ApiConfig.API_MY_TRANSACTIONS, body));
    }

    public static ApiResponse<List<Map<String, Object>>> getStockTransactions() throws IOException {
        String response = get(ApiConfig.API_MY_TRANSACTIONS + "?page=1&size=500");
        JsonObject data = dataOf(response);
        JsonArray rows = data.has("list") && data.get("list").isJsonArray()
                ? data.getAsJsonArray("list") : new JsonArray();
        Type type = new TypeToken<ApiResponse<List<Map<String, Object>>>>() {
        }.getType();
        return gson.fromJson(wrapData(rows, response), type);
    }

    // ---------------------------------------------------------------------
    // 反馈
    // ---------------------------------------------------------------------

    public static ApiResponse<Object> submitFeedback(String title, String content, String type) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("title", title);
        body.addProperty("content", content);
        body.addProperty("type", type);
        return simple(postJson(ApiConfig.API_FEEDBACK, body));
    }

    public static ApiResponse<List<Feedback>> getFeedbackList() throws IOException {
        String response = get(ApiConfig.API_FEEDBACK);
        JsonArray rows = arrayOf(response);
        JsonArray list = new JsonArray();
        for (JsonElement el : rows) {
            if (el.isJsonObject()) {
                list.add(feedbackToOld(el.getAsJsonObject()));
            }
        }
        Type type = new TypeToken<ApiResponse<List<Feedback>>>() {
        }.getType();
        return gson.fromJson(wrapData(list, response), type);
    }

    public static ApiResponse<Feedback> getFeedbackDetail(int feedbackId) throws IOException {
        String response = get(ApiConfig.API_FEEDBACK);
        JsonArray rows = arrayOf(response);
        JsonObject found = new JsonObject();
        for (JsonElement el : rows) {
            if (el.isJsonObject() && lng(el.getAsJsonObject(), "id") == feedbackId) {
                found = el.getAsJsonObject();
                break;
            }
        }
        Type type = new TypeToken<ApiResponse<Feedback>>() {
        }.getType();
        return gson.fromJson(wrapData(feedbackToOld(found), response), type);
    }

    public static ApiResponse<Object> replyFeedback(int feedbackId, String reply, String status) {
        return simple(failure("反馈回复由管理员处理"));
    }

    public static ApiResponse<Object> updateFeedbackStatus(int feedbackId, String status) {
        return simple(failure("暂不支持修改反馈状态"));
    }

    public static ApiResponse<Object> closeFeedback(int feedbackId) {
        return simple(failure("暂不支持关闭反馈"));
    }

    public static ApiResponse<Object> deleteFeedback(int feedbackId) {
        return simple(failure("暂不支持删除反馈"));
    }

    public static ApiResponse<Map<String, Object>> getHelpDocs(int categoryId) {
        JsonArray categories = new JsonArray();
        JsonArray docs = new JsonArray();
        String today = LocalDate.now().toString();
        addHelpDoc(categories, docs, 1, "基础使用", 1, "如何添加资产记录",
                "<p>进入底部「添加」页，选择「添加资产记录」，填写日期、金额和备注后保存即可。</p>", today);
        addHelpDoc(categories, docs, 1, "基础使用", 2, "如何添加投资记录",
                "<p>在「添加」页切换到「投资记录」，选择基金经理、产品、类型和金额后提交，等待对方确认。</p>", today);
        addHelpDoc(categories, docs, 1, "基础使用", 3, "如何查看看板与持仓",
                "<p>首页顶部可切换「概览 / 持仓 / 做T」，点击卡片可查看详情。</p>", today);
        addHelpDoc(categories, docs, 2, "账号与安全", 4, "如何切换绑定账号",
                "<p>点击左上角头像打开菜单，在「快捷切换账号」中选择已绑定账号；也可点击「绑定新账号」。</p>", today);
        addHelpDoc(categories, docs, 2, "账号与安全", 5, "忘记密码怎么办",
                "<p>请前往 MM 用户中心找回密码，888 本地不保存密码。</p>", today);
        addHelpDoc(categories, docs, 2, "账号与安全", 6, "如何进入管理后台",
                "<p>管理员账号可在左侧菜单点击「管理后台」，普通账号不显示该入口。</p>", today);

        JsonObject out = new JsonObject();
        out.add("categories", categories);
        out.add("docs", docs);
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(out, envelope(out)), type);
    }

    private static void addHelpDoc(JsonArray categories, JsonArray docs, int categoryId, String categoryName,
                                   int docId, String title, String content, String date) {
        if (categories.size() < categoryId) {
            JsonObject category = new JsonObject();
            category.addProperty("id", categoryId);
            category.addProperty("name", categoryName);
            category.addProperty("sort_order", categoryId);
            categories.add(category);
        }
        JsonObject doc = new JsonObject();
        doc.addProperty("id", docId);
        doc.addProperty("category_id", categoryId);
        doc.addProperty("category_name", categoryName);
        doc.addProperty("title", title);
        doc.addProperty("content", content);
        doc.addProperty("created_at", date);
        docs.add(doc);
    }

    public static ApiResponse<Object> getDonateInfo() {
        JsonObject data = new JsonObject();
        data.addProperty("title", "支持MM股票复盘");
        data.addProperty("content", "感谢您的支持！您的鼓励是我们持续维护和优化的动力。\n\n如需打赏，请联系作者或在 MM 用户中心查看相关说明。");
        data.addProperty("wechat_qr", "");
        data.addProperty("alipay_qr", "");
        Type type = new TypeToken<ApiResponse<Object>>() {
        }.getType();
        return gson.fromJson(wrapData(data, envelope(data)), type);
    }

    // ---------------------------------------------------------------------
    // 版本
    // ---------------------------------------------------------------------

    public static ApiResponse<AppVersion> getAppInfo() throws IOException {
        String response = get(ApiConfig.API_APP_LATEST + "?platform=" + ApiConfig.APP_PLATFORM);
        JsonObject data = dataOf(response);
        JsonObject o = new JsonObject();
        o.addProperty("id", lng(data, "id"));
        o.addProperty("version", str(data, "version"));
        o.addProperty("versionCode", lng(data, "version_code"));
        o.addProperty("updateContent", str(data, "update_log"));
        o.addProperty("filePath", str(data, "file_path"));
        o.addProperty("fileSize", lng(data, "file_size"));
        o.addProperty("originalName", "");
        o.addProperty("status", 1);
        o.addProperty("forceUpdate", lng(data, "is_force"));
        o.addProperty("createdAt", str(data, "created_at"));
        Type type = new TypeToken<ApiResponse<AppVersion>>() {
        }.getType();
        return gson.fromJson(wrapData(o, response), type);
    }

    // ---------------------------------------------------------------------
    // 个人资料 / 密码（由 MM 统一管理，888 不存储）
    // ---------------------------------------------------------------------

    public static ApiResponse<Object> updateProfile(String realName, String signature) {
        return simple(failure("请前往 MM 用户中心修改资料"));
    }

    public static ApiResponse<Object> changePassword(String currentPassword, String newPassword, String confirmPassword) {
        return simple(failure("请前往 MM 用户中心修改登录密码"));
    }

    public static ApiResponse<Object> setSecondPassword(String secondPassword, String confirmPassword) {
        return simple(failure("请前往 MM 用户中心设置交易密码"));
    }

    public static ApiResponse<Object> changeSecondPassword(String currentSecondPassword, String secondPassword, String confirmPassword) {
        return simple(failure("请前往 MM 用户中心修改交易密码"));
    }

    public static ApiResponse<Object> sendVerifyCode(String account, String type) {
        return simple(failure("请通过 MM 找回密码"));
    }

    public static ApiResponse<Object> verifyCode(String code) {
        return simple(failure("请通过 MM 找回密码"));
    }

    public static ApiResponse<Object> resetPassword(String newPassword, String confirmPassword) {
        return simple(failure("请通过 MM 找回密码"));
    }

    public static ApiResponse<Map<String, Object>> getUserInfo(int userId) throws IOException {
        if (userId == PreferenceManager.getUserId()) {
            ApiResponse<Map<String, Object>> me = checkLogin();
            return me;
        }
        return gson.fromJson(failure("暂不支持查看其他用户资料"), new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType());
    }

    public static ApiResponse<Map<String, Object>> getUserInfoByUsername(String username) throws IOException {
        String response = get(ApiConfig.API_FRIENDS_LIST + "?keyword=" + URLEncoder.encode(username, "UTF-8"));
        JsonArray rows = arrayOf(response);
        JsonObject first = rows.size() > 0 && rows.get(0).isJsonObject()
                ? rows.get(0).getAsJsonObject() : new JsonObject();
        JsonObject o = new JsonObject();
        o.addProperty("id", lng(first, "id"));
        o.addProperty("username", str(first, "real_name"));
        o.addProperty("realName", str(first, "real_name"));
        o.addProperty("avatar", "");
        Type type = new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType();
        return gson.fromJson(wrapData(o, response), type);
    }

    // ---------------------------------------------------------------------
    // 已下线能力（聊天 / 社交 / 扫码），保留签名避免旧页面编译报错
    // ---------------------------------------------------------------------

    public static ApiResponse<List<ChatMessage>> getMessages(int friendId, int lastId) {
        return gson.fromJson(failure("聊天功能已下线"), new TypeToken<ApiResponse<List<ChatMessage>>>() {
        }.getType());
    }

    public static ApiResponse<ChatMessage> sendMessage(int friendId, String content, String messageType) {
        return gson.fromJson(failure("聊天功能已下线"), new TypeToken<ApiResponse<ChatMessage>>() {
        }.getType());
    }

    public static ApiResponse<List<ChatMessage>> uploadImage(int friendId, File imageFile) {
        return gson.fromJson(failure("聊天功能已下线"), new TypeToken<ApiResponse<List<ChatMessage>>>() {
        }.getType());
    }

    public static ApiResponse<Object> sendFriendRequest(int friendId) {
        return simple(failure("好友功能已下线"));
    }

    public static ApiResponse<Object> friends(String action, int requestId) {
        return simple(failure("好友功能已下线"));
    }

    public static ApiResponse<Object> addFriend(int friendId) {
        return simple(failure("好友功能已下线"));
    }

    public static ApiResponse<Object> addFriend(int friendId, String verification) {
        return simple(failure("好友功能已下线"));
    }

    public static ApiResponse<Object> removeFriend(int friendId) {
        return simple(failure("好友功能已下线"));
    }

    public static ApiResponse<Object> acceptFriendRequest(int requestId) {
        return simple(failure("好友功能已下线"));
    }

    public static ApiResponse<Object> rejectFriendRequest(int requestId) {
        return simple(failure("好友功能已下线"));
    }

    public static ApiResponse<Object> updateFriendRemark(int friendId, String remark) {
        return simple(failure("好友功能已下线"));
    }

    public static ApiResponse<Map<String, Object>> setFriendMute(int friendId, int mute) {
        return gson.fromJson(failure("好友功能已下线"), new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType());
    }

    public static ApiResponse<Map<String, Object>> getFriendMute(int friendId) {
        return gson.fromJson(failure("好友功能已下线"), new TypeToken<ApiResponse<Map<String, Object>>>() {
        }.getType());
    }

    public static ApiResponse<List<Map<String, Object>>> searchUser(String keyword) {
        return gson.fromJson(failure("好友功能已下线"), new TypeToken<ApiResponse<List<Map<String, Object>>>>() {
        }.getType());
    }

    public static ApiResponse<List<Map<String, Object>>> checkFriendStatus(int userId) {
        return gson.fromJson(failure("好友功能已下线"), new TypeToken<ApiResponse<List<Map<String, Object>>>>() {
        }.getType());
    }

    public static ApiResponse<Object> confirmQrLogin(String sessionId, int userId) {
        return simple(failure("扫码登录暂不支持"));
    }
}
