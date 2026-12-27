package api

import (
	"context"
	"log"
	"time"
)

// StartAutoAssetWorker 每交易日 21:30（北京时间）将用户持仓统计卡片总资产
// 自动写入 daily_assets，随后沿用 fund_notice_jobs 的延时推送（默认 30 分钟，
// 即 22:00）向投资人发送订阅号日报，行为与手动添加资产一致。
func (a *App) StartAutoAssetWorker(ctx context.Context) {
	go func() {
		ticker := time.NewTicker(time.Minute)
		defer ticker.Stop()
		lastRun := ""
		for {
			select {
			case <-ctx.Done():
				return
			case <-ticker.C:
				now := time.Now().In(shanghaiLoc)
				if now.Weekday() == time.Saturday || now.Weekday() == time.Sunday {
					continue
				}
				if now.Hour() < 21 || now.Hour() >= 23 {
					continue
				}
				if now.Hour() == 21 && now.Minute() < 30 {
					continue
				}
				date := now.Format("2006-01-02")
				if date == lastRun {
					continue
				}
				if !a.isTradingDate(ctx, date) {
					lastRun = date
					continue
				}
				a.runAutoAssetUpdate(ctx, date)
				lastRun = date
			}
		}
	}()
}

func (a *App) isTradingDate(ctx context.Context, date string) bool {
	var exists bool
	_ = a.pool.QueryRow(ctx, `SELECT EXISTS(SELECT 1 FROM stock_indices WHERE index_date = $1)`, date).Scan(&exists)
	return exists
}

func (a *App) runAutoAssetUpdate(ctx context.Context, date string) {
	uidSet := map[int64]bool{}
	rows, err := a.pool.Query(ctx, `SELECT uid FROM daily_assets
		UNION SELECT uid FROM transactions
		UNION SELECT from_uid FROM transfers WHERE confirmed = 1
		UNION SELECT uid FROM user_stocks
		UNION SELECT uid FROM t_trading_plans`)
	if err != nil {
		log.Printf("auto asset load uids: %v", err)
		return
	}
	for rows.Next() {
		var u int64
		if rows.Scan(&u) == nil {
			uidSet[u] = true
		}
	}
	rows.Close()

	updated := 0
	for u := range uidSet {
		a.refreshHoldingQuotes(ctx, u)
		a.refreshTPlanQuotes(ctx, u)
		stockValue := a.holdingsStockValue(ctx, u)
		cash := a.availableCashForDate(ctx, u, date)
		total := round2(cash + stockValue)
		if total <= 0 {
			continue
		}
		var id int64
		err := a.pool.QueryRow(ctx, `SELECT id FROM daily_assets WHERE uid = $1 AND asset_date = $2`, u, date).Scan(&id)
		if err == nil {
			_, err = a.pool.Exec(ctx, `UPDATE daily_assets SET total_asset = $2, cash = $3, stock_value = $4, updated_at = NOW()
				WHERE id = $1`, id, total, round2(cash), round2(stockValue))
		} else {
			_, err = a.pool.Exec(ctx, `INSERT INTO daily_assets (uid, asset_date, total_asset, cash, stock_value)
				VALUES ($1, $2, $3, $4, $5)`, u, date, total, round2(cash), round2(stockValue))
		}
		if err != nil {
			log.Printf("auto asset upsert uid=%d date=%s err=%v", u, date, err)
			continue
		}
		a.recalcDailyProfits(ctx, u)
		a.generateNetValues(ctx, u)
		if err := a.enqueueFundDailyNotice(ctx, u, date); err != nil {
			log.Printf("auto asset enqueue notice uid=%d date=%s err=%v", u, date, err)
		}
		updated++
	}
	log.Printf("auto asset update done date=%s users=%d", date, updated)
}

// holdingsStockValue 计算用户持仓总市值，包含普通持仓与做T计划持仓
// （做T持仓若与普通持仓同代码则不重复计算），与“持仓”页统计卡片口径一致。
func (a *App) holdingsStockValue(ctx context.Context, u int64) float64 {
	var value float64
	_ = a.pool.QueryRow(ctx, `SELECT
		COALESCE((SELECT SUM(us.total_shares * COALESCE(s.current_price, 0))
			FROM user_stocks us LEFT JOIN stocks s ON s.stock_code = us.stock_code
			WHERE us.uid = $1 AND us.is_watchlist = 0), 0)
		+ COALESCE((SELECT SUM(p.position * p.current_price) FROM (
			SELECT tp.current_price, tp.stock_code,
				COALESCE(SUM(CASE WHEN tt.side IN ('buy','bonus') THEN tt.qty WHEN tt.side = 'sell' THEN -tt.qty ELSE 0 END), 0) AS position
			FROM t_trading_plans tp
			LEFT JOIN t_trading_trades tt ON tt.plan_id = tp.id
			WHERE tp.uid = $1 AND tp.status = 1
			GROUP BY tp.id, tp.current_price, tp.stock_code
		) p
		WHERE p.position > 0
			AND p.stock_code NOT IN (SELECT stock_code FROM user_stocks WHERE uid = $1 AND is_watchlist = 0)), 0)
	`, u).Scan(&value)
	return round2(value)
}
