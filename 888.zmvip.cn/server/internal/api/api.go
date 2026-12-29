package api

import (
	"context"
	"encoding/json"
	"errors"
	"io"
	"log"
	"net/http"
	"strconv"
	"strings"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/zmvipcn/zmvip888/server/internal/auth"
	"github.com/zmvipcn/zmvip888/server/internal/config"
	"github.com/zmvipcn/zmvip888/server/internal/mm"
)

type App struct {
	cfg  config.Config
	pool *pgxpool.Pool
	mm   *mm.Client
}

func New(cfg config.Config, pool *pgxpool.Pool) *App {
	return &App{
		cfg:  cfg,
		pool: pool,
		mm:   mm.New(cfg.MMBaseURL, cfg.MMAPIKey, cfg.MMOrigin),
	}
}

func (a *App) Router() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /healthz", a.healthz)
	mux.HandleFunc("GET /api", a.info)
	mux.HandleFunc("GET /api/", a.info)
	mux.HandleFunc("GET /api/healthz", a.healthz)
	mux.HandleFunc("GET /api/readyz", a.readyz)
	mux.HandleFunc("GET /api/site/config", a.siteConfig)
	mux.HandleFunc("GET /api/stats", a.stats)

	mux.HandleFunc("POST /api/auth/login", a.login)
	mux.HandleFunc("GET /api/auth/me", a.authed(a.me))

	mux.HandleFunc("GET /api/overview", a.authed(a.overview))
	mux.HandleFunc("GET /api/assets/daily", a.authed(a.dailyAssets))
	mux.HandleFunc("POST /api/assets/daily", a.authed(a.addAsset))
	mux.HandleFunc("POST /api/assets/cash", a.authed(a.setAvailableCash))
	mux.HandleFunc("DELETE /api/assets/daily/{id}", a.authed(a.deleteAsset))
	mux.HandleFunc("GET /api/net-values", a.authed(a.netValues))
	mux.HandleFunc("GET /api/transfers", a.authed(a.transfers))
	mux.HandleFunc("POST /api/transfers", a.authed(a.createTransfer))
	mux.HandleFunc("POST /api/transfers/{id}/confirm", a.authed(a.confirmTransfer))
	mux.HandleFunc("GET /api/stocks", a.stocks)
	mux.HandleFunc("GET /api/stocks/search", a.authed(a.stockSearch))
	mux.HandleFunc("GET /api/stocks/quote", a.authed(a.stockQuote))
	mux.HandleFunc("GET /api/my/stocks", a.authed(a.myStocks))
	mux.HandleFunc("POST /api/my/watchlist", a.authed(a.addWatchlist))
	mux.HandleFunc("DELETE /api/my/watchlist/{code}", a.authed(a.removeWatchlist))
	mux.HandleFunc("GET /api/my/transactions", a.authed(a.myTransactions))
	mux.HandleFunc("POST /api/my/transactions", a.authed(a.addTransaction))
	mux.HandleFunc("GET /api/my/stock-settings", a.authed(a.stockSettings))
	mux.HandleFunc("PUT /api/my/stock-settings", a.authed(a.saveStockSettings))
	mux.HandleFunc("GET /api/stocks/indices", a.stockIndices)
	mux.HandleFunc("GET /api/products", a.authed(a.products))
	mux.HandleFunc("GET /api/friend-list", a.authed(a.friendList))
	mux.HandleFunc("GET /api/account/bindings", a.authed(a.accountBindings))
	mux.HandleFunc("POST /api/account/bindings", a.authed(a.addAccountBinding))
	mux.HandleFunc("POST /api/account/bindings/{uid}/remove", a.authed(a.removeAccountBinding))
	mux.HandleFunc("GET /api/manager-products", a.authed(a.managerProducts))
	mux.HandleFunc("GET /api/my-fund-asset", a.authed(a.myFundAsset))
	mux.HandleFunc("GET /api/investor-asset", a.authed(a.investorAsset))
	mux.HandleFunc("GET /api/fund/summary", a.authed(a.fundSummary))
	mux.HandleFunc("GET /api/fund/investor-detail", a.authed(a.fundInvestorDetail))
	mux.HandleFunc("POST /api/fund/requests", a.authed(a.fundAddRequest))
	mux.HandleFunc("POST /api/fund/investors/{id}/edit", a.authed(a.editInvestor))
	mux.HandleFunc("POST /api/fund/investors/{id}/remove", a.authed(a.removeInvestor))
	mux.HandleFunc("POST /api/fund/change-requests/{id}/cancel", a.authed(a.cancelChangeRequest))
	mux.HandleFunc("POST /api/fund/change-requests/{id}/confirm", a.authed(a.confirmChangeRequest))
	mux.HandleFunc("POST /api/fund/change-requests/{id}/reject", a.authed(a.rejectChangeRequest))
	mux.HandleFunc("POST /api/fund/products/{id}/toggle", a.authed(a.toggleProduct))
	mux.HandleFunc("POST /api/fund/transfers/{id}/cancel", a.authed(a.cancelFundTransfer))
	mux.HandleFunc("POST /api/fund/transfers/{id}/confirm", a.authed(a.confirmFundTransfer))
	mux.HandleFunc("POST /api/fund/transfers/{id}/reject", a.authed(a.rejectFundTransfer))
	mux.HandleFunc("POST /api/fund/transfers/{id}/delete-request", a.authed(a.requestDeleteTransfer))
	mux.HandleFunc("POST /api/fund/transfers/{id}/delete-confirm", a.authed(a.confirmDeleteTransfer))
	mux.HandleFunc("POST /api/fund/transfers/{id}/delete-cancel", a.authed(a.cancelDeleteTransfer))
	mux.HandleFunc("GET /api/invest/summary", a.authed(a.investSummary))
	mux.HandleFunc("GET /api/invest/detail", a.authed(a.investDetail))
	mux.HandleFunc("GET /api/invest/options", a.authed(a.investOptions))
	mux.HandleFunc("POST /api/invest/transfers/{id}/cancel", a.authed(a.cancelInvestTransfer))
	mux.HandleFunc("POST /api/invest/change-requests/{id}/confirm", a.authed(a.confirmInvestChangeRequest))
	mux.HandleFunc("POST /api/invest/change-requests/{id}/reject", a.authed(a.rejectInvestChangeRequest))
	mux.HandleFunc("GET /api/assets/return-chart", a.authed(a.assetReturnChart))
	mux.HandleFunc("GET /api/net/transfer-stats", a.authed(a.netTransferStats))
	mux.HandleFunc("GET /api/notifications", a.authed(a.notifications))
	mux.HandleFunc("POST /api/notifications/{id}/read", a.authed(a.readNotification))
	mux.HandleFunc("POST /api/notifications/read-all", a.authed(a.readAllNotifications))
	mux.HandleFunc("GET /api/operation-logs", a.authed(a.operationLogs))
	mux.HandleFunc("GET /api/trading-notes", a.authed(a.tradingNotes))
	mux.HandleFunc("GET /api/t-trading-notes", a.authed(a.tTradingNotes))
	mux.HandleFunc("GET /api/t-trading/plans", a.authed(a.listTPlans))
	mux.HandleFunc("POST /api/t-trading/plans", a.authed(a.createTPlan))
	mux.HandleFunc("GET /api/t-trading/plans/{id}", a.authed(a.getTPlan))
	mux.HandleFunc("PUT /api/t-trading/plans/{id}", a.authed(a.updateTPlan))
	mux.HandleFunc("POST /api/t-trading/plans/{id}/remove", a.authed(a.deleteTPlan))
	mux.HandleFunc("POST /api/t-trading/plans/{id}/trades", a.authed(a.createTTrade))
	mux.HandleFunc("PUT /api/t-trading/trades/{id}", a.authed(a.updateTTrade))
	mux.HandleFunc("POST /api/t-trading/trades/{id}/remove", a.authed(a.deleteTTrade))
	mux.HandleFunc("POST /api/trading-notes", a.authed(a.createTradingNote))
	mux.HandleFunc("PUT /api/trading-notes/{id}", a.authed(a.updateTradingNote))
	mux.HandleFunc("DELETE /api/trading-notes/{id}", a.authed(a.deleteTradingNote))
	mux.HandleFunc("GET /api/feedback", a.authed(a.feedbackList))
	mux.HandleFunc("POST /api/feedback", a.authed(a.createFeedback))
	mux.HandleFunc("GET /api/app/latest", a.latestApp)

	mux.HandleFunc("GET /api/admin/overview", a.admin(a.adminOverview))
	mux.HandleFunc("GET /api/admin/profiles", a.admin(a.adminProfiles))
	mux.HandleFunc("GET /api/admin/transfers", a.admin(a.adminTransfers))
	mux.HandleFunc("POST /api/admin/transfers/{id}/confirm", a.admin(a.adminConfirmTransfer))
	mux.HandleFunc("GET /api/admin/notifications", a.admin(a.adminNotifications))
	mux.HandleFunc("POST /api/admin/notifications", a.admin(a.adminCreateNotification))
	mux.HandleFunc("GET /api/admin/stocks", a.admin(a.adminStocks))
	mux.HandleFunc("PUT /api/admin/stocks/{id}", a.admin(a.adminUpdateStock))
	mux.HandleFunc("GET /api/admin/app-versions", a.admin(a.adminAppVersions))
	mux.HandleFunc("POST /api/admin/app-versions", a.admin(a.adminCreateAppVersion))
	mux.HandleFunc("POST /api/admin/app-versions/upload", a.admin(a.adminUploadAppVersion))
	mux.HandleFunc("PUT /api/admin/app-versions/{id}", a.admin(a.adminUpdateAppVersion))
	mux.HandleFunc("DELETE /api/admin/app-versions/{id}", a.admin(a.adminDeleteAppVersion))
	mux.HandleFunc("GET /api/admin/feedback", a.admin(a.adminFeedback))
	mux.HandleFunc("GET /api/admin/users", a.admin(a.adminUsers))
	mux.HandleFunc("PUT /api/admin/users/{uid}", a.admin(a.adminUpdateUser))
	mux.HandleFunc("GET /api/admin/products", a.admin(a.adminProducts))
	mux.HandleFunc("POST /api/admin/products", a.admin(a.adminCreateProduct))
	mux.HandleFunc("PUT /api/admin/products/{id}", a.admin(a.adminUpdateProduct))
	mux.HandleFunc("GET /api/admin/indices", a.admin(a.adminIndices))
	mux.HandleFunc("POST /api/admin/indices/fetch", a.admin(a.adminFetchIndices))
	mux.HandleFunc("GET /api/admin/settings", a.admin(a.adminSettings))
	mux.HandleFunc("PUT /api/admin/settings", a.admin(a.adminSaveSettings))
	mux.HandleFunc("GET /api/admin/trading-notes", a.admin(a.adminTradingNotes))
	mux.HandleFunc("GET /api/admin/system-info", a.admin(a.adminSystemInfo))
	mux.HandleFunc("GET /api/admin/scheduled-jobs", a.superAdmin(a.adminScheduledJobs))
	mux.HandleFunc("PUT /api/admin/scheduled-jobs", a.superAdmin(a.adminSaveScheduledJobs))
	return a.cors(a.logRequests(a.recoverer(a.audit(mux))))
}

func (a *App) healthz(w http.ResponseWriter, r *http.Request) {
	ok(w, map[string]any{
		"status":  "ok",
		"service": "zmvip888",
		"version": "1.0.0",
		"time":    time.Now().Format(time.RFC3339),
	})
}

func (a *App) readyz(w http.ResponseWriter, r *http.Request) {
	ctx, cancel := context.WithTimeout(r.Context(), 2*time.Second)
	defer cancel()
	if err := a.pool.Ping(ctx); err != nil {
		fail(w, http.StatusServiceUnavailable, 503, "postgres unavailable")
		return
	}
	ok(w, map[string]any{"status": "ready", "postgres": true, "mm_configured": a.cfg.MMAPIKey != ""})
}

func (a *App) info(w http.ResponseWriter, r *http.Request) {
	ok(w, map[string]any{
		"name":       "888.zmvip.cn API",
		"status":     "ok",
		"public_url": a.cfg.PublicURL,
		"health":     "/api/healthz",
		"ready":      "/api/readyz",
	})
}

func (a *App) siteConfig(w http.ResponseWriter, r *http.Request) {
	ok(w, map[string]any{
		"name":        "888.zmvip.cn",
		"domain":      "888.zmvip.cn",
		"description": "投资记录与资产净值管理",
		"version":     "1.0.0",
		"chat":        false,
		"auth":        "mm-open-api",
	})
}

func (a *App) stats(w http.ResponseWriter, r *http.Request) {
	ctx, cancel := context.WithTimeout(r.Context(), 3*time.Second)
	defer cancel()
	var profiles, assets, notifications int64
	if err := a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM member_profiles`).Scan(&profiles); err != nil {
		fail(w, 500, 500, "读取统计失败")
		return
	}
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM daily_assets`).Scan(&assets)
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM notifications`).Scan(&notifications)
	ok(w, map[string]any{
		"profiles":      profiles,
		"daily_assets":  assets,
		"notifications": notifications,
		"postgres":      true,
	})
}

func (a *App) authed(next http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		token := strings.TrimSpace(strings.TrimPrefix(r.Header.Get("Authorization"), "Bearer "))
		claims, err := auth.Parse(a.cfg.JWTSecret, token)
		if err != nil {
			fail(w, http.StatusUnauthorized, 401, err.Error())
			return
		}
		ctx := context.WithValue(r.Context(), uidKey{}, claims.UID)
		next(w, r.WithContext(ctx))
	}
}

func (a *App) admin(next http.HandlerFunc) http.HandlerFunc {
	return a.authed(func(w http.ResponseWriter, r *http.Request) {
		user, err := a.mm.User(r.Context(), uid(r))
		if err != nil {
			fail(w, http.StatusBadGateway, 502, err.Error())
			return
		}
		if user.Role != "admin" && user.Role != "super_admin" {
			fail(w, http.StatusForbidden, 403, "需要管理员权限")
			return
		}
		next(w, r)
	})
}

func (a *App) superAdmin(next http.HandlerFunc) http.HandlerFunc {
	return a.authed(func(w http.ResponseWriter, r *http.Request) {
		user, err := a.mm.User(r.Context(), uid(r))
		if err != nil {
			fail(w, http.StatusBadGateway, 502, err.Error())
			return
		}
		if user.Role != "super_admin" {
			fail(w, http.StatusForbidden, 403, "需要超级管理员权限")
			return
		}
		next(w, r)
	})
}

type statusRecorder struct {
	http.ResponseWriter
	status int
	wrote  bool
}

func (s *statusRecorder) WriteHeader(code int) {
	if !s.wrote {
		s.status = code
		s.wrote = true
	}
	s.ResponseWriter.WriteHeader(code)
}

func (s *statusRecorder) Write(b []byte) (int, error) {
	if !s.wrote {
		s.status = http.StatusOK
		s.wrote = true
	}
	return s.ResponseWriter.Write(b)
}

func (a *App) audit(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		method := r.Method
		path := r.URL.Path
		if method == http.MethodGet || method == http.MethodHead || method == http.MethodOptions ||
			!strings.HasPrefix(path, "/api/") || strings.HasPrefix(path, "/api/auth/") ||
			strings.HasPrefix(path, "/api/notifications") {
			next.ServeHTTP(w, r)
			return
		}
		rec := &statusRecorder{ResponseWriter: w, status: http.StatusOK}
		next.ServeHTTP(rec, r)
		if rec.status < 200 || rec.status >= 300 {
			return
		}
		token := strings.TrimSpace(strings.TrimPrefix(r.Header.Get("Authorization"), "Bearer "))
		claims, err := auth.Parse(a.cfg.JWTSecret, token)
		if err != nil {
			return
		}
		action := operationLabel(method, path)
		go a.insertOperationLog(claims.UID, action, method, path)
	})
}

func (a *App) insertOperationLog(uid int64, action, method, path string) {
	ctx, cancel := context.WithTimeout(context.Background(), 3*time.Second)
	defer cancel()
	if _, err := a.pool.Exec(ctx,
		`INSERT INTO operation_logs (uid, action, method, path) VALUES ($1, $2, $3, $4)`,
		uid, action, method, path); err != nil {
		log.Printf("insert operation log failed: %v", err)
	}
}

func operationLabel(method, path string) string {
	switch {
	case strings.HasPrefix(path, "/api/assets/daily"):
		if method == http.MethodDelete {
			return "删除资产记录"
		}
		return "记录资产"
	case strings.HasPrefix(path, "/api/assets/cash"):
		return "更新可用资金"
	case strings.HasPrefix(path, "/api/transfers"):
		if strings.HasSuffix(path, "/confirm") {
			return "确认资金划转"
		}
		return "发起资金划转"
	case strings.HasPrefix(path, "/api/my/watchlist"):
		if method == http.MethodDelete {
			return "移除自选股"
		}
		return "添加自选股"
	case strings.HasPrefix(path, "/api/my/transactions"):
		if method == http.MethodDelete {
			return "删除股票交易"
		}
		return "添加股票交易"
	case strings.HasPrefix(path, "/api/my/stock-settings"):
		return "保存股票设置"
	case strings.HasPrefix(path, "/api/account/bindings"):
		if strings.HasSuffix(path, "/remove") {
			return "解除账号绑定"
		}
		return "绑定账号"
	case strings.HasPrefix(path, "/api/t-trading/plans"):
		if strings.HasSuffix(path, "/trades") {
			return "记录做T流水"
		}
		switch {
		case strings.HasSuffix(path, "/remove"):
			return "删除做T计划"
		case method == http.MethodPut:
			return "更新做T计划"
		default:
			return "创建做T计划"
		}
	case strings.HasPrefix(path, "/api/t-trading/trades"):
		if strings.HasSuffix(path, "/remove") {
			return "删除做T流水"
		}
		return "更新做T流水"
	case strings.HasPrefix(path, "/api/trading-notes"):
		switch method {
		case http.MethodPut:
			return "更新交易笔记"
		case http.MethodDelete:
			return "删除交易笔记"
		default:
			return "创建交易笔记"
		}
	case strings.HasPrefix(path, "/api/fund/"):
		return "基金操作"
	case strings.HasPrefix(path, "/api/invest/"):
		return "投资操作"
	case strings.HasPrefix(path, "/api/feedback"):
		return "提交反馈"
	case strings.HasPrefix(path, "/api/admin/"):
		return "管理操作 " + path
	default:
		return "操作 " + path
	}
}

type uidKey struct{}

func uid(r *http.Request) int64 {
	v, _ := r.Context().Value(uidKey{}).(int64)
	return v
}

func pathID(r *http.Request, name string) (int64, error) {
	return strconv.ParseInt(r.PathValue(name), 10, 64)
}

func ok(w http.ResponseWriter, data any) {
	writeJSON(w, http.StatusOK, envelope{Code: 0, Message: "ok", Data: data})
}

func fail(w http.ResponseWriter, status, code int, message string) {
	writeJSON(w, status, envelope{Code: code, Message: message, Data: nil})
}

type envelope struct {
	Code    int    `json:"code"`
	Message string `json:"message"`
	Data    any    `json:"data"`
}

func writeJSON(w http.ResponseWriter, status int, body envelope) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(body)
}

func decodeJSON(r *http.Request, out any) error {
	defer r.Body.Close()
	dec := json.NewDecoder(io.LimitReader(r.Body, 1<<20))
	return dec.Decode(out)
}

func (a *App) queryMaps(ctx context.Context, sql string, args ...any) ([]map[string]any, error) {
	rows, err := a.pool.Query(ctx, sql, args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	fields := rows.FieldDescriptions()
	result := make([]map[string]any, 0)
	for rows.Next() {
		values, err := rows.Values()
		if err != nil {
			return nil, err
		}
		item := make(map[string]any, len(fields))
		for i, field := range fields {
			item[string(field.Name)] = normalizeValue(values[i])
		}
		result = append(result, item)
	}
	return result, rows.Err()
}

func normalizeValue(v any) any {
	switch value := v.(type) {
	case [16]byte:
		return strings.ReplaceAll(strings.TrimSpace(string(value[:])), "\x00", "")
	default:
		return value
	}
}

func (a *App) queryOne(ctx context.Context, sql string, args ...any) (map[string]any, error) {
	rows, err := a.queryMaps(ctx, sql, args...)
	if err != nil {
		return nil, err
	}
	if len(rows) == 0 {
		return nil, pgx.ErrNoRows
	}
	return rows[0], nil
}

func (a *App) cors(next http.Handler) http.Handler {
	allowed := make(map[string]bool, len(a.cfg.CORSOrigins))
	for _, origin := range a.cfg.CORSOrigins {
		allowed[origin] = true
	}
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		origin := r.Header.Get("Origin")
		if origin != "" && (allowed[origin] || allowed["*"]) {
			w.Header().Set("Access-Control-Allow-Origin", origin)
			w.Header().Set("Access-Control-Allow-Credentials", "true")
			w.Header().Set("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Request-Id")
			w.Header().Set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
			w.Header().Set("Vary", "Origin")
		}
		if r.Method == http.MethodOptions {
			w.WriteHeader(http.StatusNoContent)
			return
		}
		next.ServeHTTP(w, r)
	})
}

type statusWriter struct {
	http.ResponseWriter
	status int
}

func (w *statusWriter) WriteHeader(code int) {
	w.status = code
	w.ResponseWriter.WriteHeader(code)
}

func (a *App) logRequests(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		started := time.Now()
		sw := &statusWriter{ResponseWriter: w, status: http.StatusOK}
		next.ServeHTTP(sw, r)
		log.Printf("%s %s %d %s", r.Method, r.URL.Path, sw.status, time.Since(started).Round(time.Millisecond))
	})
}

func (a *App) recoverer(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		defer func() {
			if rec := recover(); rec != nil {
				log.Printf("panic: %v", rec)
				fail(w, http.StatusInternalServerError, 500, "服务器内部错误")
			}
		}()
		next.ServeHTTP(w, r)
	})
}

var errNotFound = errors.New("记录不存在")
