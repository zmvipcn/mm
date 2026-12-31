package api

import (
	"context"
	"errors"
	"fmt"
	"net/http"
	"sort"
	"strconv"
	"strings"
	"time"

	"github.com/zmvipcn/zmvip888/server/internal/auth"
	"github.com/zmvipcn/zmvip888/server/internal/mm"
)

func (a *App) login(w http.ResponseWriter, r *http.Request) {
	var req struct {
		Account  string `json:"account"`
		Password string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	req.Account = strings.TrimSpace(req.Account)
	if req.Account == "" || req.Password == "" {
		fail(w, 400, 400, "请输入账号和密码")
		return
	}
	if a.cfg.MMAPIKey == "" {
		fail(w, 503, 503, "MM 开放接口未配置")
		return
	}
	result, err := a.mm.Login(r.Context(), req.Account, req.Password)
	if err != nil {
		fail(w, http.StatusUnauthorized, 401, err.Error())
		return
	}
	if result.User.Status != 1 {
		fail(w, http.StatusForbidden, 403, "账号已被禁用")
		return
	}
	token, err := auth.Issue(a.cfg.JWTSecret, result.User.UID, a.cfg.JWTHours)
	if err != nil {
		fail(w, 500, 500, err.Error())
		return
	}
	a.ensureProfile(r.Context(), result.User)
	ok(w, map[string]any{"token": token, "user": result.User, "mm_token": result.Token, "mm_user": result.User})
}

func (a *App) me(w http.ResponseWriter, r *http.Request) {
	user, err := a.mm.User(r.Context(), uid(r))
	if err != nil {
		fail(w, http.StatusBadGateway, 502, err.Error())
		return
	}
	profile, _ := a.queryOne(r.Context(), `SELECT uid, real_name, push_group, status FROM member_profiles WHERE uid = $1`, uid(r))
	ok(w, map[string]any{"user": user, "profile": profile})
}

func (a *App) ensureProfile(ctx context.Context, user mm.User) {
	_, _ = a.pool.Exec(ctx, `INSERT INTO member_profiles (uid, real_name) VALUES ($1, $2)
		ON CONFLICT (uid) DO UPDATE SET updated_at = NOW()`, user.UID, user.RealName)
}

func (a *App) overview(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	u := uid(r)
	a.recalcAllHoldingCosts(ctx, u)
	a.refreshHoldingQuotes(ctx, u)
	latestAsset, _ := a.queryOne(ctx, `SELECT asset_date::text, total_asset::float8, cash::float8, stock_value::float8,
		daily_profit::float8, daily_rate::float8, weekly_profit::float8, monthly_profit::float8, net_value::float8
		FROM daily_assets WHERE uid = $1 ORDER BY asset_date DESC LIMIT 1`, u)
	latestNet, _ := a.queryOne(ctx, `SELECT value_date::text, net_value::float8, total_asset::float8, daily_change::float8
		FROM net_values WHERE uid = $1 ORDER BY value_date DESC LIMIT 1`, u)
	indices, _ := a.queryOne(ctx, `SELECT index_date::text, shanghai_index::float8, shanghai_change::float8,
		shenzhen_index::float8, shenzhen_change::float8, chinext_index::float8, chinext_change::float8,
		beijing_index::float8, beijing_change::float8
		FROM stock_indices ORDER BY index_date DESC LIMIT 1`)
	var unread int64
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM notifications WHERE uid = $1 AND is_read = 0`, u).Scan(&unread)
	notes, _ := a.queryMaps(ctx, `SELECT id, title, content, created_at FROM notifications WHERE uid = $1
		ORDER BY created_at DESC LIMIT 5`, u)
	myStocks, _ := a.queryMaps(ctx, `SELECT us.stock_code, us.stock_name, us.total_shares::float8, us.avg_cost::float8,
		us.total_cost::float8, COALESCE(s.current_price, 0)::float8 AS current_price, s.change_percent::float8,
		(us.total_shares * COALESCE(s.current_price, 0))::float8 AS market_value,
		(us.total_shares * COALESCE(s.current_price, 0) - us.total_cost)::float8 AS profit,
		CASE WHEN us.total_cost > 0 THEN (us.total_shares * COALESCE(s.current_price, 0) - us.total_cost) / us.total_cost * 100 ELSE 0 END::float8 AS profit_percent
		FROM user_stocks us LEFT JOIN stocks s ON s.stock_code = us.stock_code
		WHERE us.uid = $1 AND us.is_watchlist = 0 ORDER BY us.updated_at DESC LIMIT 10`, u)
	ok(w, map[string]any{
		"latest_asset":   latestAsset,
		"latest_net":     latestNet,
		"indices":        indices,
		"unread":         unread,
		"notifications":  notes,
		"my_stocks":      myStocks,
		"available_cash": a.currentAvailableCash(ctx, u),
	})
}

func (a *App) dailyAssets(w http.ResponseWriter, r *http.Request) {
	args := []any{uid(r)}
	outer := ""
	if from := strings.TrimSpace(r.URL.Query().Get("from")); from != "" {
		args = append(args, from)
		outer += fmt.Sprintf(" AND t.asset_date >= $%d", len(args))
	}
	if to := strings.TrimSpace(r.URL.Query().Get("to")); to != "" {
		args = append(args, to)
		outer += fmt.Sprintf(" AND t.asset_date <= $%d", len(args))
	}
	rows, err := a.queryMaps(r.Context(), `SELECT * FROM (
		SELECT da.id, da.asset_date::text AS asset_date, da.total_asset::float8 AS total_asset, da.cash::float8 AS cash,
		da.stock_value::float8 AS stock_value, da.daily_profit::float8 AS daily_profit, da.daily_rate::float8 AS daily_rate,
		(SUM(da.daily_profit) OVER (PARTITION BY da.uid, date_trunc('week', da.asset_date)))::float8 AS weekly_profit,
		(SUM(da.daily_profit) OVER (PARTITION BY da.uid, date_trunc('month', da.asset_date)))::float8 AS monthly_profit,
		da.net_value::float8 AS net_value, si.shanghai_change::float8 AS shanghai_change
		FROM daily_assets da LEFT JOIN stock_indices si ON si.index_date = da.asset_date
		WHERE da.uid = $1
	) t WHERE 1=1`+outer+` ORDER BY t.asset_date ASC LIMIT 10000`, args...)
	if err != nil {
		fail(w, 500, 500, "读取资产记录失败")
		return
	}
	ok(w, rows)
}

func (a *App) netValues(w http.ResponseWriter, r *http.Request) {
	where, args := dateRange(r, "value_date", uid(r))
	rows, err := a.queryMaps(r.Context(), `SELECT id, value_date::text, net_value::float8, total_asset::float8,
		total_shares::float8, transfer_in::float8, transfer_out::float8, daily_change::float8
		FROM net_values `+where+` AND value_date IN (SELECT index_date FROM stock_indices)
		ORDER BY value_date ASC LIMIT 3000`, args...)
	if err != nil {
		fail(w, 500, 500, "读取净值记录失败")
		return
	}
	ok(w, rows)
}

func dateRange(r *http.Request, column string, u int64) (string, []any) {
	where := "WHERE uid = $1"
	args := []any{u}
	if from := strings.TrimSpace(r.URL.Query().Get("from")); from != "" {
		args = append(args, from)
		where += fmt.Sprintf(" AND %s >= $%d", column, len(args))
	}
	if to := strings.TrimSpace(r.URL.Query().Get("to")); to != "" {
		args = append(args, to)
		where += fmt.Sprintf(" AND %s <= $%d", column, len(args))
	}
	return where, args
}

func (a *App) transfers(w http.ResponseWriter, r *http.Request) {
	u := uid(r)
	page, size := pagination(r)
	rows, err := a.queryMaps(r.Context(), `SELECT id, from_uid, to_uid, amount::float8, transfer_type,
		transfer_date::text, price_per_share::float8, shares::float8, remaining_shares::float8, notes,
		product_id, product_name, product_type, confirmed, confirmed_by_from, confirmed_by_to,
		delete_requested, created_at, confirmed_at FROM transfers
		WHERE from_uid = $1 OR to_uid = $1 ORDER BY created_at DESC LIMIT $2 OFFSET $3`, u, size, (page-1)*size)
	if err != nil {
		fail(w, 500, 500, "读取转让记录失败")
		return
	}
	var total int64
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM transfers WHERE from_uid = $1 OR to_uid = $1`, u).Scan(&total)
	ok(w, map[string]any{"list": rows, "total": total, "page": page, "size": size})
}

func (a *App) createTransfer(w http.ResponseWriter, r *http.Request) {
	var req struct {
		ToUID       int64   `json:"to_uid"`
		Amount      float64 `json:"amount"`
		Notes       string  `json:"notes"`
		Password    string  `json:"password"`
		ProductID   string  `json:"product_id"`
		ProductName string  `json:"product_name"`
		ProductType string  `json:"product_type"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if req.ToUID <= 0 || req.Amount <= 0 || req.Password == "" {
		fail(w, 400, 400, "请填写对方 UID、金额和交易密码")
		return
	}
	if err := a.checkSecondPassword(r.Context(), uid(r), req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	var id int64
	err := a.pool.QueryRow(r.Context(), `INSERT INTO transfers
		(from_uid, to_uid, amount, transfer_type, transfer_date, notes, product_id, product_name, product_type, confirmed_by_from)
		VALUES ($1, $2, $3, 'internal', CURRENT_DATE, $4, $5, $6, $7, 1) RETURNING id`,
		uid(r), req.ToUID, req.Amount, strings.TrimSpace(req.Notes), req.ProductID, req.ProductName, req.ProductType).Scan(&id)
	if err != nil {
		fail(w, 500, 500, "创建转让记录失败")
		return
	}
	ok(w, map[string]any{"id": id})
}

func (a *App) confirmTransfer(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "记录 ID 不正确")
		return
	}
	u := uid(r)
	_, err = a.pool.Exec(r.Context(), `UPDATE transfers SET
		confirmed_by_from = CASE WHEN from_uid = $2 THEN 1 ELSE confirmed_by_from END,
		confirmed_by_to = CASE WHEN to_uid = $2 THEN 1 ELSE confirmed_by_to END,
		confirmed = CASE WHEN (from_uid = $2 OR confirmed_by_from = 1) AND (to_uid = $2 OR confirmed_by_to = 1) THEN 1 ELSE confirmed END,
		confirmed_at = CASE WHEN (from_uid = $2 OR confirmed_by_from = 1) AND (to_uid = $2 OR confirmed_by_to = 1) THEN NOW() ELSE confirmed_at END,
		updated_at = NOW()
		WHERE id = $1 AND (from_uid = $2 OR to_uid = $2)`, id, u)
	if err != nil {
		fail(w, 500, 500, "确认转让失败")
		return
	}
	ok(w, map[string]any{"confirmed": true})
}

func (a *App) checkSecondPassword(ctx context.Context, u int64, password string) error {
	password = strings.TrimSpace(password)
	if password == "" {
		return errors.New("请输入交易密码")
	}
	if err := a.mm.VerifyTradePassword(ctx, u, password); err != nil {
		return errors.New(err.Error())
	}
	return nil
}

func (a *App) stocks(w http.ResponseWriter, r *http.Request) {
	rows, err := a.queryMaps(r.Context(), `SELECT id, stock_code, stock_name, current_price::float8, prev_close::float8,
		open_price::float8, high_price::float8, low_price::float8, change_percent::float8, change_amount::float8,
		volume, amount::float8, last_update FROM stocks ORDER BY stock_code`)
	if err != nil {
		fail(w, 500, 500, "读取行情失败")
		return
	}
	ok(w, rows)
}

func (a *App) myStocks(w http.ResponseWriter, r *http.Request) {
	u := uid(r)
	a.recalcAllHoldingCosts(r.Context(), u)
	a.refreshHoldingQuotes(r.Context(), u)
	rows, err := a.queryMaps(r.Context(), `SELECT us.id, us.stock_code, us.stock_name, us.total_shares::float8,
		us.avg_cost::float8, us.total_cost::float8, us.is_watchlist, COALESCE(s.current_price, 0)::float8 AS current_price,
		COALESCE(s.prev_close, 0)::float8 AS prev_close, COALESCE(s.change_amount, 0)::float8 AS change_amount,
		s.change_percent::float8, (us.total_shares * COALESCE(s.current_price, 0))::float8 AS market_value,
		(us.total_shares * COALESCE(s.current_price, 0) - us.total_cost)::float8 AS profit,
		CASE WHEN us.total_cost > 0 THEN (us.total_shares * COALESCE(s.current_price, 0) - us.total_cost) / us.total_cost * 100 ELSE 0 END::float8 AS profit_percent
		FROM user_stocks us LEFT JOIN stocks s ON s.stock_code = us.stock_code
		WHERE us.uid = $1 ORDER BY us.is_watchlist, us.stock_code`, u)
	if err != nil {
		fail(w, 500, 500, "读取持仓失败")
		return
	}
	ok(w, rows)
}

func (a *App) stockIndices(w http.ResponseWriter, r *http.Request) {
	rows, err := a.queryMaps(r.Context(), `SELECT id, index_date::text, shanghai_index::float8, shanghai_change::float8,
		shenzhen_index::float8, shenzhen_change::float8, chinext_index::float8, chinext_change::float8,
		beijing_index::float8, beijing_change::float8
		FROM stock_indices ORDER BY index_date DESC LIMIT 120`)
	if err != nil {
		fail(w, 500, 500, "读取指数失败")
		return
	}
	ok(w, rows)
}

func (a *App) products(w http.ResponseWriter, r *http.Request) {
	rows, err := a.queryMaps(r.Context(), `SELECT p.id, p.product_type, p.name, p.dividend_method, p.dividend_ratio::float8,
		p.status, p.can_disable, p.remark, p.sort_order,
		COALESCE(up.status, 0) AS owned, COALESCE(up.id, 0) AS user_product_id,
		CASE WHEN COALESCE(up.status, -1) = 1 THEN 1
			WHEN COALESCE(up.status, -1) = -1 AND p.name IN ('AA', 'BB', 'A0') THEN 1
			ELSE 0 END AS user_status,
		(CAST($1 AS text) || p.name) AS display_name
		FROM products p LEFT JOIN user_products up ON up.product_id = p.id AND up.uid = $1
		ORDER BY p.sort_order, p.id`, uid(r))
	if err != nil {
		fail(w, 500, 500, "读取产品失败")
		return
	}
	ok(w, rows)
}

func (a *App) notifications(w http.ResponseWriter, r *http.Request) {
	page, size := pagination(r)
	rows, err := a.queryMaps(r.Context(), `SELECT id, type, title, content, link, product_name, is_read, created_at
		FROM notifications WHERE uid = $1 ORDER BY created_at DESC LIMIT $2 OFFSET $3`, uid(r), size, (page-1)*size)
	if err != nil {
		fail(w, 500, 500, "读取通知失败")
		return
	}
	var total, unread int64
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM notifications WHERE uid = $1`, uid(r)).Scan(&total)
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM notifications WHERE uid = $1 AND is_read = 0`, uid(r)).Scan(&unread)
	ok(w, map[string]any{"list": rows, "total": total, "unread": unread, "page": page, "size": size})
}

func (a *App) readNotification(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "通知 ID 不正确")
		return
	}
	_, _ = a.pool.Exec(r.Context(), `UPDATE notifications SET is_read = 1 WHERE id = $1 AND uid = $2`, id, uid(r))
	ok(w, map[string]any{"ok": true})
}

func (a *App) readAllNotifications(w http.ResponseWriter, r *http.Request) {
	_, _ = a.pool.Exec(r.Context(), `UPDATE notifications SET is_read = 1 WHERE uid = $1 AND is_read = 0`, uid(r))
	ok(w, map[string]any{"ok": true})
}

func (a *App) addWatchlist(w http.ResponseWriter, r *http.Request) {
	var req struct {
		StockCode string `json:"stock_code"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	raw := strings.ToUpper(strings.TrimSpace(req.StockCode))
	if raw == "" {
		fail(w, 400, 400, "请填写股票代码")
		return
	}
	candidates := []string{raw}
	if len(raw) == 6 && strings.IndexFunc(raw, func(r rune) bool { return r < '0' || r > '9' }) < 0 {
		if raw[0] == '6' {
			candidates = append(candidates, "SH"+raw)
		} else {
			candidates = append(candidates, "SZ"+raw)
		}
	}
	code, name := raw, ""
	for _, candidate := range candidates {
		var foundCode, foundName string
		if err := a.pool.QueryRow(r.Context(), `SELECT stock_code, stock_name FROM stocks WHERE stock_code = $1`, candidate).Scan(&foundCode, &foundName); err == nil {
			code, name = foundCode, foundName
			break
		}
	}
	if _, err := a.pool.Exec(r.Context(), `INSERT INTO user_stocks (uid, stock_code, stock_name, is_watchlist)
		VALUES ($1, $2, $3, 1)
		ON CONFLICT (uid, stock_code) DO UPDATE SET is_watchlist = 1, updated_at = NOW()`,
		uid(r), code, name); err != nil {
		fail(w, 500, 500, "添加自选失败")
		return
	}
	ok(w, map[string]any{"ok": true})
}

func (a *App) removeWatchlist(w http.ResponseWriter, r *http.Request) {
	code := strings.ToUpper(strings.TrimSpace(r.PathValue("code")))
	if code == "" {
		fail(w, 400, 400, "股票代码不正确")
		return
	}
	_, err := a.pool.Exec(r.Context(), `DELETE FROM user_stocks WHERE uid = $1 AND stock_code = $2 AND is_watchlist = 1`, uid(r), code)
	if err != nil {
		fail(w, 500, 500, "移除自选失败")
		return
	}
	ok(w, map[string]any{"ok": true})
}

func (a *App) tradingNotes(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()
	where := "WHERE uid = $1"
	args := []any{uid(r)}
	if kw := strings.TrimSpace(q.Get("keyword")); kw != "" {
		args = append(args, "%"+kw+"%")
		where += fmt.Sprintf(" AND (title ILIKE $%d OR content ILIKE $%d OR stock_code ILIKE $%d OR stock_name ILIKE $%d)", len(args), len(args), len(args), len(args))
	}
	if code := strings.TrimSpace(q.Get("stock_code")); code != "" {
		args = append(args, code)
		where += fmt.Sprintf(" AND stock_code = $%d", len(args))
	}
	if tag := strings.TrimSpace(q.Get("tag")); tag != "" {
		args = append(args, "%"+tag+"%")
		where += fmt.Sprintf(" AND tags ILIKE $%d", len(args))
	}
	if q.Get("drafts") == "1" {
		where += " AND status = 0"
	}
	rows, err := a.queryMaps(r.Context(), `SELECT id, stock_code, stock_name, title, content, tags, status, created_at, updated_at
		FROM trading_notes `+where+` ORDER BY created_at DESC LIMIT 500`, args...)
	if err != nil {
		fail(w, 500, 500, "读取笔记失败")
		return
	}
	ok(w, rows)
}

func (a *App) tTradingNotes(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()
	where := "WHERE uid = $1"
	args := []any{uid(r)}
	if q.Get("drafts") == "1" {
		where += " AND status = 0"
	} else {
		where += " AND status = 1"
	}
	if kw := strings.TrimSpace(q.Get("keyword")); kw != "" {
		args = append(args, "%"+kw+"%")
		where += fmt.Sprintf(" AND (title ILIKE $%d OR content ILIKE $%d OR stock_code ILIKE $%d OR stock_name ILIKE $%d)", len(args), len(args), len(args), len(args))
	}
	if code := strings.TrimSpace(q.Get("stock_code")); code != "" {
		args = append(args, "%"+code+"%")
		where += fmt.Sprintf(" AND stock_code ILIKE $%d", len(args))
	}
	if tag := strings.TrimSpace(q.Get("tag")); tag != "" {
		args = append(args, "%"+tag+"%")
		where += fmt.Sprintf(" AND tags ILIKE $%d", len(args))
	}
	var total int
	if err := a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM trading_notes `+where, args...).Scan(&total); err != nil {
		fail(w, 500, 500, "读取做T记录失败")
		return
	}
	rows, err := a.queryMaps(r.Context(), `SELECT id, uid AS user_id, stock_code, stock_name, title, content, tags, status, created_at, updated_at
		FROM trading_notes `+where+` ORDER BY id DESC LIMIT 50`, args...)
	if err != nil {
		fail(w, 500, 500, "读取做T记录失败")
		return
	}
	tagSet := map[string]bool{}
	for _, row := range rows {
		tags, _ := row["tags"].(string)
		for _, part := range strings.Split(tags, ",") {
			name := strings.TrimSpace(part)
			if name != "" {
				tagSet[name] = true
			}
		}
	}
	myTags := make([]string, 0, len(tagSet))
	for name := range tagSet {
		myTags = append(myTags, name)
	}
	sort.Strings(myTags)
	ok(w, map[string]any{"notes": rows, "my_tags": myTags, "total": total})
}

func (a *App) createTradingNote(w http.ResponseWriter, r *http.Request) {
	var req struct {
		StockCode string `json:"stock_code"`
		StockName string `json:"stock_name"`
		Title     string `json:"title"`
		Content   string `json:"content"`
		Tags      string `json:"tags"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if strings.TrimSpace(req.Title) == "" {
		fail(w, 400, 400, "请填写标题")
		return
	}
	var id int64
	err := a.pool.QueryRow(r.Context(), `INSERT INTO trading_notes (uid, stock_code, stock_name, title, content, tags)
		VALUES ($1, $2, $3, $4, $5, $6) RETURNING id`, uid(r), req.StockCode, req.StockName, req.Title, req.Content, req.Tags).Scan(&id)
	if err != nil {
		fail(w, 500, 500, "保存笔记失败")
		return
	}
	ok(w, map[string]any{"id": id})
}

func (a *App) updateTradingNote(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "笔记 ID 不正确")
		return
	}
	var req struct {
		Title   string `json:"title"`
		Content string `json:"content"`
		Tags    string `json:"tags"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	_, err = a.pool.Exec(r.Context(), `UPDATE trading_notes SET title = $1, content = $2, tags = $3, updated_at = NOW()
		WHERE id = $4 AND uid = $5`, req.Title, req.Content, req.Tags, id, uid(r))
	if err != nil {
		fail(w, 500, 500, "更新笔记失败")
		return
	}
	ok(w, map[string]any{"ok": true})
}

func (a *App) deleteTradingNote(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "笔记 ID 不正确")
		return
	}
	_, _ = a.pool.Exec(r.Context(), `DELETE FROM trading_notes WHERE id = $1 AND uid = $2`, id, uid(r))
	ok(w, map[string]any{"ok": true})
}

func (a *App) latestApp(w http.ResponseWriter, r *http.Request) {
	platform := strings.TrimSpace(r.URL.Query().Get("platform"))
	if platform == "" {
		platform = "android"
	}
	row, err := a.queryOne(r.Context(), `SELECT id, version, version_code, platform, file_path, file_size, sha256, update_log, is_force, created_at
		FROM app_versions WHERE status = 1 AND platform IN ($1, 'both') ORDER BY version_code DESC LIMIT 1`, platform)
	if err != nil {
		fail(w, 404, 404, "暂无版本")
		return
	}
	ok(w, row)
}

func (a *App) adminOverview(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	count := func(sql string) int64 {
		var n int64
		_ = a.pool.QueryRow(ctx, sql).Scan(&n)
		return n
	}
	ok(w, map[string]any{
		"profiles":      count(`SELECT COUNT(*) FROM member_profiles`),
		"daily_assets":  count(`SELECT COUNT(*) FROM daily_assets`),
		"net_values":    count(`SELECT COUNT(*) FROM net_values`),
		"transfers":     count(`SELECT COUNT(*) FROM transfers`),
		"unconfirmed":   count(`SELECT COUNT(*) FROM transfers WHERE confirmed = 0`),
		"notifications": count(`SELECT COUNT(*) FROM notifications`),
		"feedback":      count(`SELECT COUNT(*) FROM feedback WHERE status IN ('pending','processing')`),
	})
}

func (a *App) adminProfiles(w http.ResponseWriter, r *http.Request) {
	page, size := pagination(r)
	rows, err := a.queryMaps(r.Context(), `SELECT uid, real_name, push_group, status, created_at, updated_at
		FROM member_profiles ORDER BY uid LIMIT $1 OFFSET $2`, size, (page-1)*size)
	if err != nil {
		fail(w, 500, 500, "读取会员失败")
		return
	}
	var total int64
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM member_profiles`).Scan(&total)
	ok(w, map[string]any{"list": rows, "total": total, "page": page, "size": size})
}

func (a *App) adminTransfers(w http.ResponseWriter, r *http.Request) {
	page, size := pagination(r)
	rows, err := a.queryMaps(r.Context(), `SELECT id, from_uid, to_uid, amount::float8, transfer_type, transfer_date::text,
		notes, product_name, confirmed, confirmed_by_from, confirmed_by_to, created_at
		FROM transfers ORDER BY created_at DESC LIMIT $1 OFFSET $2`, size, (page-1)*size)
	if err != nil {
		fail(w, 500, 500, "读取转让记录失败")
		return
	}
	var total int64
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM transfers`).Scan(&total)
	ok(w, map[string]any{"list": rows, "total": total, "page": page, "size": size})
}

func (a *App) adminConfirmTransfer(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "记录 ID 不正确")
		return
	}
	_, _ = a.pool.Exec(r.Context(), `UPDATE transfers SET confirmed = 1, confirmed_by_from = 1, confirmed_by_to = 1,
		confirmed_at = NOW(), updated_at = NOW() WHERE id = $1`, id)
	var fromUID int64
	var transferDate string
	if err := a.pool.QueryRow(r.Context(), `SELECT from_uid, transfer_date::text FROM transfers WHERE id = $1`, id).
		Scan(&fromUID, &transferDate); err == nil {
		a.recomputeAvailableCash(r.Context(), fromUID, transferDate)
	}
	ok(w, map[string]any{"ok": true})
}

func (a *App) adminNotifications(w http.ResponseWriter, r *http.Request) {
	page, size := pagination(r)
	rows, err := a.queryMaps(r.Context(), `SELECT id, uid, type, title, content, link, product_name, is_read, created_at
		FROM notifications ORDER BY created_at DESC LIMIT $1 OFFSET $2`, size, (page-1)*size)
	if err != nil {
		fail(w, 500, 500, "读取通知失败")
		return
	}
	var total int64
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM notifications`).Scan(&total)
	ok(w, map[string]any{"list": rows, "total": total, "page": page, "size": size})
}

func (a *App) adminCreateNotification(w http.ResponseWriter, r *http.Request) {
	var req struct {
		UID         int64  `json:"uid"`
		Type        string `json:"type"`
		Title       string `json:"title"`
		Content     string `json:"content"`
		Link        string `json:"link"`
		ProductName string `json:"product_name"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if strings.TrimSpace(req.Title) == "" {
		fail(w, 400, 400, "请填写标题")
		return
	}
	if req.UID > 0 {
		_, err := a.pool.Exec(r.Context(), `INSERT INTO notifications (uid, type, title, content, link, product_name)
			VALUES ($1, $2, $3, $4, $5, $6)`, req.UID, req.Type, req.Title, req.Content, req.Link, req.ProductName)
		if err != nil {
			fail(w, 500, 500, "发送通知失败")
			return
		}
	} else {
		_, err := a.pool.Exec(r.Context(), `INSERT INTO notifications (uid, type, title, content, link, product_name)
			SELECT uid, $1, $2, $3, $4, $5 FROM member_profiles WHERE status = 1`,
			req.Type, req.Title, req.Content, req.Link, req.ProductName)
		if err != nil {
			fail(w, 500, 500, "发送通知失败")
			return
		}
	}
	ok(w, map[string]any{"ok": true})
}

func (a *App) adminStocks(w http.ResponseWriter, r *http.Request) {
	rows, err := a.queryMaps(r.Context(), `SELECT id, stock_code, stock_name, current_price::float8, prev_close::float8,
		open_price::float8, high_price::float8, low_price::float8, change_percent::float8, change_amount::float8,
		volume, amount::float8, last_update FROM stocks ORDER BY stock_code`)
	if err != nil {
		fail(w, 500, 500, "读取行情失败")
		return
	}
	ok(w, rows)
}

func (a *App) adminUpdateStock(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "行情 ID 不正确")
		return
	}
	var req struct {
		CurrentPrice  *float64 `json:"current_price"`
		PrevClose     *float64 `json:"prev_close"`
		OpenPrice     *float64 `json:"open_price"`
		HighPrice     *float64 `json:"high_price"`
		LowPrice      *float64 `json:"low_price"`
		ChangePercent *float64 `json:"change_percent"`
		ChangeAmount  *float64 `json:"change_amount"`
		Volume        *int64   `json:"volume"`
		Amount        *float64 `json:"amount"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	_, err = a.pool.Exec(r.Context(), `UPDATE stocks SET
		current_price = COALESCE($2, current_price),
		prev_close = COALESCE($3, prev_close),
		open_price = COALESCE($4, open_price),
		high_price = COALESCE($5, high_price),
		low_price = COALESCE($6, low_price),
		change_percent = COALESCE($7, change_percent),
		change_amount = COALESCE($8, change_amount),
		volume = COALESCE($9, volume),
		amount = COALESCE($10, amount),
		last_update = NOW() WHERE id = $1`,
		id, req.CurrentPrice, req.PrevClose, req.OpenPrice, req.HighPrice, req.LowPrice,
		req.ChangePercent, req.ChangeAmount, req.Volume, req.Amount)
	if err != nil {
		fail(w, 500, 500, "更新行情失败")
		return
	}
	ok(w, map[string]any{"ok": true})
}

func (a *App) adminAppVersions(w http.ResponseWriter, r *http.Request) {
	rows, err := a.queryMaps(r.Context(), `SELECT id, version, version_code, platform, file_path, file_size, sha256, update_log,
		is_force, status, push_test, push_early, push_formal, created_at FROM app_versions ORDER BY version_code DESC`)
	if err != nil {
		fail(w, 500, 500, "读取版本失败")
		return
	}
	ok(w, rows)
}

func (a *App) adminCreateAppVersion(w http.ResponseWriter, r *http.Request) {
	var req struct {
		Version     string `json:"version"`
		VersionCode int    `json:"version_code"`
		Platform    string `json:"platform"`
		FilePath    string `json:"file_path"`
		FileSize    int64  `json:"file_size"`
		UpdateLog   string `json:"update_log"`
		IsForce     int    `json:"is_force"`
		Status      int    `json:"status"`
		PushTest    int    `json:"push_test"`
		PushEarly   int    `json:"push_early"`
		PushFormal  int    `json:"push_formal"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if strings.TrimSpace(req.Version) == "" || req.VersionCode <= 0 {
		fail(w, 400, 400, "请填写版本号和版本代码")
		return
	}
	if req.Platform == "" {
		req.Platform = "android"
	}
	var id int64
	err := a.pool.QueryRow(r.Context(), `INSERT INTO app_versions
		(version, version_code, platform, file_path, file_size, update_log, is_force, status, push_test, push_early, push_formal)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11) RETURNING id`,
		req.Version, req.VersionCode, req.Platform, req.FilePath, req.FileSize, req.UpdateLog,
		req.IsForce, req.Status, req.PushTest, req.PushEarly, req.PushFormal).Scan(&id)
	if err != nil {
		fail(w, 500, 500, "创建版本失败")
		return
	}
	a.refreshLatestAll(r.Context())
	ok(w, map[string]any{"id": id})
}

func (a *App) feedbackList(w http.ResponseWriter, r *http.Request) {
	u := uid(r)
	rows, err := a.queryMaps(r.Context(), `SELECT id, uid, title, content, type, status, admin_reply, replied_at, created_at
		FROM feedback WHERE uid = $1 ORDER BY created_at DESC LIMIT 100`, u)
	if err != nil {
		fail(w, 500, 500, "读取反馈失败")
		return
	}
	ok(w, rows)
}

func (a *App) createFeedback(w http.ResponseWriter, r *http.Request) {
	var req struct {
		Title   string `json:"title"`
		Content string `json:"content"`
		Type    string `json:"type"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数错误")
		return
	}
	req.Title = strings.TrimSpace(req.Title)
	req.Content = strings.TrimSpace(req.Content)
	if req.Title == "" {
		fail(w, 400, 400, "请填写反馈标题")
		return
	}
	if req.Content == "" {
		fail(w, 400, 400, "请填写反馈内容")
		return
	}
	switch req.Type {
	case "bug", "suggestion", "question", "other":
	default:
		req.Type = "other"
	}
	u := uid(r)
	var id int64
	if err := a.pool.QueryRow(r.Context(), `INSERT INTO feedback (uid, title, content, type, status)
		VALUES ($1, $2, $3, $4, 'pending') RETURNING id`, u, req.Title, req.Content, req.Type).Scan(&id); err != nil {
		fail(w, 500, 500, "提交失败")
		return
	}
	ok(w, map[string]any{"id": id})
}

func (a *App) adminFeedback(w http.ResponseWriter, r *http.Request) {
	page, size := pagination(r)
	rows, err := a.queryMaps(r.Context(), `SELECT id, uid, title, content, type, status, admin_reply, replied_at, created_at
		FROM feedback ORDER BY created_at DESC LIMIT $1 OFFSET $2`, size, (page-1)*size)
	if err != nil {
		fail(w, 500, 500, "读取反馈失败")
		return
	}
	var total int64
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM feedback`).Scan(&total)
	ok(w, map[string]any{"list": rows, "total": total, "page": page, "size": size})
}

func pagination(r *http.Request) (int, int) {
	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	size, _ := strconv.Atoi(r.URL.Query().Get("size"))
	if page < 1 {
		page = 1
	}
	if size < 1 || size > 200 {
		size = 20
	}
	return page, size
}

var _ = time.Now
