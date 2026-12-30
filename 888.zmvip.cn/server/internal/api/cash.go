package api

import (
	"context"
	"log"
	"net/http"
	"strings"
	"time"
)

// cashFlowsBetween 统计 (fromDate, toDate] 区间内的资金净变动：
// 卖出/股息流入，买入流出；投资人买入(+)/赎回(-)。
// fromDate 为空表示从最早开始累计。
func (a *App) cashFlowsBetween(ctx context.Context, u int64, fromDate, toDate string) float64 {
	if strings.TrimSpace(toDate) == "" {
		return 0
	}
	fromDate = strings.TrimSpace(fromDate)
	if fromDate == "" {
		fromDate = "1900-01-01"
	}
	rows, err := a.pool.Query(ctx, `SELECT
		COALESCE((SELECT SUM(CASE WHEN trade_type = 'buy' THEN -total_amount ELSE total_amount END)
			FROM transactions WHERE uid = $1 AND trade_date <= $2::date
			AND trade_date > $3::date), 0)::float8
		+ COALESCE((SELECT SUM(CASE WHEN transfer_type = 'in' THEN amount ELSE -amount END)
			FROM transfers WHERE from_uid = $1 AND confirmed = 1 AND transfer_date <= $2::date
			AND transfer_date > $3::date), 0)::float8
		+ COALESCE((SELECT SUM(CASE
			WHEN side = 'buy' THEN -(price * qty + fee)
			WHEN side = 'sell' THEN (price * qty - fee)
			ELSE 0 END)
			FROM t_trading_trades WHERE uid = $1 AND trade_date <= $2::date
			AND trade_date > $3::date), 0)::float8`,
		u, toDate, fromDate)
	if err != nil {
		return 0
	}
	defer rows.Close()
	var total float64
	if rows.Next() {
		_ = rows.Scan(&total)
	}
	return round2(total)
}

// availableCashForDate 依据前一交易日已记录的可用资金 + 区间净流动计算指定日期的可用资金。
func (a *App) availableCashForDate(ctx context.Context, u int64, date string) float64 {
	var prevCash float64
	var prevDate string
	err := a.pool.QueryRow(ctx, `SELECT cash::float8, asset_date::text FROM daily_assets
		WHERE uid = $1 AND asset_date < $2 ORDER BY asset_date DESC LIMIT 1`, u, date).
		Scan(&prevCash, &prevDate)
	if err != nil {
		prevCash = 0
		prevDate = ""
	}
	return round2(prevCash + a.cashFlowsBetween(ctx, u, prevDate, date))
}

// recomputeAvailableCash 从 startDate 起按资金流水重新推算并写回每日可用资金。
func (a *App) recomputeAvailableCash(ctx context.Context, u int64, startDate string) {
	if strings.TrimSpace(startDate) == "" {
		return
	}
	var prevCash float64
	var prevDate string
	err := a.pool.QueryRow(ctx, `SELECT cash::float8, asset_date::text FROM daily_assets
		WHERE uid = $1 AND asset_date < $2 ORDER BY asset_date DESC LIMIT 1`, u, startDate).
		Scan(&prevCash, &prevDate)
	if err != nil {
		prevCash = 0
		prevDate = ""
	}

	type rec struct {
		id   int64
		date string
	}
	list := make([]rec, 0, 32)
	rows, err := a.pool.Query(ctx, `SELECT id, asset_date::text FROM daily_assets
		WHERE uid = $1 AND asset_date >= $2 ORDER BY asset_date ASC`, u, startDate)
	if err != nil {
		return
	}
	for rows.Next() {
		var r rec
		if rows.Scan(&r.id, &r.date) == nil {
			list = append(list, r)
		}
	}
	rows.Close()

	cur := prevCash
	curDate := prevDate
	for _, r := range list {
		cur = round2(cur + a.cashFlowsBetween(ctx, u, curDate, r.date))
		if _, err := a.pool.Exec(ctx, `UPDATE daily_assets SET cash = $2, updated_at = NOW() WHERE id = $1`, r.id, cur); err != nil {
			log.Printf("update cash uid=%d date=%s err=%v", u, r.date, err)
		}
		curDate = r.date
	}
}

func (a *App) currentStockValue(ctx context.Context, u int64) float64 {
	var v float64
	_ = a.pool.QueryRow(ctx, `SELECT COALESCE(SUM(us.total_shares * COALESCE(s.current_price, 0)), 0)::float8
		FROM user_stocks us LEFT JOIN stocks s ON s.stock_code = us.stock_code
		WHERE us.uid = $1 AND us.is_watchlist = 0`, u).Scan(&v)
	return round2(v)
}

// runAvailableCashSnapshot 每交易日记录当日可用资金，无变化则沿用前一交易日。
func (a *App) runAvailableCashSnapshot(ctx context.Context) {
	now := time.Now().In(shanghaiLoc)
	if now.Weekday() == time.Saturday || now.Weekday() == time.Sunday {
		return
	}
	date := now.Format("2006-01-02")
	uidSet := map[int64]bool{}
	rows, err := a.pool.Query(ctx, `SELECT uid FROM daily_assets
		UNION SELECT uid FROM transactions UNION SELECT from_uid FROM transfers WHERE confirmed = 1 UNION SELECT uid FROM user_stocks`)
	if err != nil {
		log.Printf("cash snapshot load uids: %v", err)
		return
	}
	for rows.Next() {
		var u int64
		if rows.Scan(&u) == nil {
			uidSet[u] = true
		}
	}
	rows.Close()

	for u := range uidSet {
		cash := a.availableCashForDate(ctx, u, date)
		var id int64
		err := a.pool.QueryRow(ctx, `SELECT id FROM daily_assets WHERE uid = $1 AND asset_date = $2`, u, date).Scan(&id)
		if err == nil {
			_, _ = a.pool.Exec(ctx, `UPDATE daily_assets SET cash = $2, updated_at = NOW() WHERE id = $1`, id, cash)
		} else {
			stockValue := a.currentStockValue(ctx, u)
			_, insErr := a.pool.Exec(ctx, `INSERT INTO daily_assets (uid, asset_date, total_asset, cash, stock_value)
				VALUES ($1, $2, $3, $4, $5)`, u, date, round2(cash+stockValue), cash, stockValue)
			if insErr != nil {
				log.Printf("cash snapshot insert uid=%d date=%s err=%v", u, date, insErr)
				continue
			}
		}
		a.recalcDailyProfits(ctx, u)
		a.generateNetValues(ctx, u)
	}
	log.Printf("available cash snapshot done date=%s users=%d", date, len(uidSet))
}

func (a *App) StartAvailableCashWorker(ctx context.Context) {
	go func() {
		a.runAvailableCashSnapshot(ctx)
		lastRun := time.Now().In(shanghaiLoc).Format("2006-01-02")
		ticker := time.NewTicker(15 * time.Minute)
		defer ticker.Stop()
		for {
			select {
			case <-ctx.Done():
				return
			case <-ticker.C:
				now := time.Now().In(shanghaiLoc)
				if now.Weekday() == time.Saturday || now.Weekday() == time.Sunday {
					continue
				}
				if now.Hour() < 8 {
					continue
				}
				if today := now.Format("2006-01-02"); today != lastRun {
					a.runAvailableCashSnapshot(ctx)
					lastRun = today
				}
			}
		}
	}()
}

// setAvailableCash 手动调整指定日期的可用资金。
func (a *App) setAvailableCash(w http.ResponseWriter, r *http.Request) {
	var req struct {
		AssetDate string  `json:"asset_date"`
		Cash      float64 `json:"cash"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	u := uid(r)
	date := strings.TrimSpace(req.AssetDate)
	if date == "" {
		date = time.Now().In(shanghaiLoc).Format("2006-01-02")
	}
	if _, err := time.Parse("2006-01-02", date); err != nil {
		fail(w, 400, 400, "日期格式不正确")
		return
	}
	if req.Cash < 0 {
		req.Cash = 0
	}
	var id int64
	err := a.pool.QueryRow(r.Context(), `SELECT id FROM daily_assets WHERE uid = $1 AND asset_date = $2`, u, date).Scan(&id)
	if err == nil {
		_, err = a.pool.Exec(r.Context(), `UPDATE daily_assets SET cash = $2, updated_at = NOW() WHERE id = $1`, id, round2(req.Cash))
	} else {
		stockValue := a.currentStockValue(r.Context(), u)
		_, err = a.pool.Exec(r.Context(), `INSERT INTO daily_assets (uid, asset_date, total_asset, cash, stock_value)
			VALUES ($1, $2, $3, $4, $5)`, u, date, round2(req.Cash+stockValue), round2(req.Cash), stockValue)
	}
	if err != nil {
		fail(w, 500, 500, "保存可用资金失败")
		return
	}
	// 从该日之后按流水推算后续日期。
	if next, perr := time.Parse("2006-01-02", date); perr == nil {
		a.recomputeAvailableCash(r.Context(), u, next.AddDate(0, 0, 1).Format("2006-01-02"))
	}
	a.recalcDailyProfits(r.Context(), u)
	a.generateNetValues(r.Context(), u)
	ok(w, map[string]any{"success": true, "message": "可用资金已更新", "asset_date": date, "cash": round2(req.Cash)})
}

// availableCashForUser 读取最新记录的可用资金（供概览使用，无记录返回 0）。
func (a *App) availableCashForUser(ctx context.Context, u int64) float64 {
	var cash float64
	_ = a.pool.QueryRow(ctx, `SELECT cash::float8 FROM daily_assets
		WHERE uid = $1 ORDER BY asset_date DESC LIMIT 1`, u).Scan(&cash)
	return round2(cash)
}

// currentAvailableCash 按上一记录日的可用资金 + 区间资金流水实时推算"今天"的可用资金，
// 供概览展示；不再为当天提前落一张资产记录，避免未收盘就出现当天的净值/盈亏。
func (a *App) currentAvailableCash(ctx context.Context, u int64) float64 {
	today := time.Now().In(shanghaiLoc).Format("2006-01-02")
	var hasPrev bool
	_ = a.pool.QueryRow(ctx, `SELECT EXISTS(SELECT 1 FROM daily_assets WHERE uid = $1 AND asset_date < $2::date)`, u, today).Scan(&hasPrev)
	if !hasPrev {
		// 没有任何历史记录时沿用旧口径（最新记录/0）。
		return a.availableCashForUser(ctx, u)
	}
	return a.availableCashForDate(ctx, u, today)
}

// CleanupPrematureAssets 清理指定日期在收盘前(15:00 之前)提前落库的资产记录并重算盈亏/净值，
// 用于修复服务在盘中重启时误写当天数据的问题。仅在设置 ASSET_CLEAN_DATE 时执行一次。
func (a *App) CleanupPrematureAssets(ctx context.Context, date string) {
	date = strings.TrimSpace(date)
	if _, err := time.Parse("2006-01-02", date); err != nil {
		log.Printf("cleanup premature assets: bad date %q", date)
		return
	}
	rows, err := a.pool.Query(ctx, `SELECT DISTINCT uid FROM daily_assets
		WHERE asset_date = $1::date AND (created_at AT TIME ZONE 'Asia/Shanghai')::time < TIME '15:00'`, date)
	if err != nil {
		log.Printf("cleanup premature assets query: %v", err)
		return
	}
	uids := make([]int64, 0, 8)
	for rows.Next() {
		var u int64
		if rows.Scan(&u) == nil {
			uids = append(uids, u)
		}
	}
	rows.Close()
	tag, err := a.pool.Exec(ctx, `DELETE FROM daily_assets
		WHERE asset_date = $1::date AND (created_at AT TIME ZONE 'Asia/Shanghai')::time < TIME '15:00'`, date)
	if err != nil {
		log.Printf("cleanup premature assets delete: %v", err)
		return
	}
	_, _ = a.pool.Exec(ctx, `DELETE FROM net_values WHERE value_date = $1::date`, date)
	for _, u := range uids {
		a.recalcDailyProfits(ctx, u)
		a.generateNetValues(ctx, u)
	}
	log.Printf("cleanup premature assets date=%s removed=%d users=%d", date, tag.RowsAffected(), len(uids))
}
