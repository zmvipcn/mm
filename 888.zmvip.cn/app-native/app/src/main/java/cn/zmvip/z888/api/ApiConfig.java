package cn.zmvip.z888.api;

/**
 * 888 新后端（Go + PostgreSQL + MM Open API）接口地址。
 * 正式上线后 888.zmvip.cn 的 /api/ 反代到 127.0.0.1:18081。
 */
public class ApiConfig {
    public static final String BASE_URL = "https://888.zmvip.cn";

    public static final String LOGIN_PAGE_URL = "https://888.zmvip.cn/login";
    public static final String LOGIN_API_URL = "https://888.zmvip.cn/api/auth/login";

    public static final String API_LOGIN = "/api/auth/login";
    public static final String API_ME = "/api/auth/me";
    public static final String API_USER_INFO = "/api/auth/me";
    public static final String API_SITE_CONFIG = "/api/site/config";
    public static final String API_APP_LATEST = "/api/app/latest";
    public static final String APP_PLATFORM = "m888";

    public static final String API_ASSETS = "/api/assets/daily";
    public static final String API_ASSETS_RETURN_CHART = "/api/assets/return-chart";
    public static final String API_NET_VALUE_CHART = "/api/net-values";
    public static final String API_NET_TRANSFER_STATS = "/api/net/transfer-stats";

    public static final String API_TRANSFERS = "/api/transfers";

    public static final String API_FRIENDS_LIST = "/api/friend-list";
    public static final String API_NOTIFICATIONS = "/api/notifications";
    public static final String API_OPERATION_LOGS = "/api/operation-logs";

    public static final String API_ACCOUNT_BINDINGS = "/api/account/bindings";
    public static final String MM_BASE_URL = "https://mm.zmvip.cn";

    public static final String API_FEEDBACK = "/api/feedback";

    public static final String API_FUND_SUMMARY = "/api/fund/summary";
    public static final String API_FUND_INVESTOR_DETAIL = "/api/fund/investor-detail";
    public static final String API_FUND_REQUESTS = "/api/fund/requests";
    public static final String API_INVEST_SUMMARY = "/api/invest/summary";
    public static final String API_INVEST_DETAIL = "/api/invest/detail";
    public static final String API_MANAGER_PRODUCTS = "/api/manager-products";
    public static final String API_PRODUCTS = "/api/products";
    public static final String API_T_TRADING_NOTES = "/api/t-trading-notes";
    public static final String API_TRADING_NOTES = "/api/trading-notes";

    public static final String API_STOCK_INDICES = "/api/stocks/indices";
    public static final String API_MY_STOCKS = "/api/my/stocks";
    public static final String API_MY_TRANSACTIONS = "/api/my/transactions";

    public static final String API_DOWNLOAD_APP = "/api/app/latest";
    public static final String API_ADMIN = "/admin";

    // 兼容旧代码的占位常量（新后端无对应能力时返回友好提示）
    public static final String API_LOGOUT = "/api/auth/logout";
    public static final String API_CHECK_LOGIN = "/api/auth/me";
    public static final String API_CSRF_TOKEN = "/api/csrfToken";
    public static final String API_SETTINGS = "/api/settings";
    public static final String API_INDICES = "/api/stocks/indices";
    public static final String API_MM_APP_LATEST = "/api/app/latest";
    public static final String API_MM_SESSION = "/api/auth/me";
    public static final String API_MM_NOTICES = "/api/notifications";
    public static final String API_INVESTORS = "/api/fund/summary";
    public static final String API_INVESTOR_ASSET = "/api/fund/investor-detail";
    public static final String API_MY_FUND_ASSET = "/api/invest/detail";
    public static final String API_PERSONAL_INVEST = "/api/fund/summary";
    public static final String API_PERSONAL_INVEST_DETAIL = "/api/invest/detail";
    public static final String API_PERSONAL_INVEST_STATS = "/api/invest/summary";
    public static final String API_PERSONAL_INVEST_TRANSFERS = "/api/fund/summary";
    public static final String API_MY_INVEST_FUNDS = "/api/invest/summary";
    public static final String API_INVEST_FUND_DETAIL = "/api/invest/detail";
    public static final String API_TODO_ITEMS = "/api/todo-items";
    public static final String API_SYSTEM_CONFIG = "/api/site/config";
    public static final String API_PROFIT_DETAIL = "/api/profit-detail";
    public static final String API_APP_INFO = "/api/app/latest";
    public static final String API_HELP_DOCS = "/api/help/docs";
    public static final String API_DONATE_INFO = "/api/donate/info";
}
