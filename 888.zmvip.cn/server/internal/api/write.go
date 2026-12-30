package api

import (
	"context"
	"fmt"
	"log"
	"math"
	"net/http"
	"strings"
	"time"
)

var shanghaiLoc = mustLoc("Asia/Shanghai")

func mustLoc(name string) *time.Location {
	loc, err := time.LoadLocation(name)
	if err != nil {
		return time.Local
	}
	return loc
}

func round5(v float64) float64 {
	return math.Round(v*1e5) / 1e5
}

func (a *App) addAsset(w http.ResponseWriter, r *http.Request) {
	var req struct {
		AssetDate  string  `json:"asset_date"`
		TotalAsset float64 `json:"total_asset"`
		Cash       float64 `json:"cash"`
		StockValue float64 `json:"stock_value"`
		ForceAdd   bool    `json:"force_add"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	u := uid(r)
	assetDate := strings.TrimSpace(req.AssetDate)
	if assetDate == "" {
		assetDate = time.Now().In(shanghaiLoc).Format("2006-01-02")
	}
	if _, err := time.Parse("2006-01-02", assetDate); err != nil {
		fail(w, 400, 400, "资产日期格式不正确")
		return
	}
	if req.TotalAsset <= 0 {
		fail(w, 400, 400, "请输入有效的总资产")
		return
	}

	var existingID int64
	var existingTotal, existingCash, existingStock float64
	err := a.pool.QueryRow(r.Context(), `SELECT id, total_asset::float8, cash::float8, stock_value::float8
		FROM daily_assets WHERE uid = $1 AND asset_date = $2`, u, assetDate).
		Scan(&existingID, &existingTotal, &existingCash, &existingStock)
	exists := err == nil

	if exists && !req.ForceAdd {
		ok(w, map[string]any{
			"exists":         true,
			"existing_asset": existingTotal,
			"new_asset":      req.TotalAsset,
			"asset_date":     assetDate,
			"message":        "该日期已存在记录",
		})
		return
	}

	message := "资产记录保存成功！"
	if exists {
		newTotal := existingTotal + req.TotalAsset
		_, err = a.pool.Exec(r.Context(), `UPDATE daily_assets SET
			total_asset = $2, cash = $3, stock_value = $4, updated_at = NOW()
			WHERE id = $1`, existingID, round2(newTotal), round2(existingCash+req.Cash), round2(existingStock+req.StockValue))
		message = fmt.Sprintf("资产累加成功！原金额 ¥%.2f + 新增 ¥%.2f = ¥%.2f", existingTotal, req.TotalAsset, newTotal)
	} else {
		_, err = a.pool.Exec(r.Context(), `INSERT INTO daily_assets (uid, asset_date, total_asset, cash, stock_value)
			VALUES ($1, $2, $3, $4, $5)`, u, assetDate, round2(req.TotalAsset), round2(req.Cash), round2(req.StockValue))
	}
	if err != nil {
		fail(w, 500, 500, "保存资产记录失败")
		return
	}

	a.generateNetValues(r.Context(), u)
	a.recalcDailyProfits(r.Context(), u)
	if err := a.enqueueFundDailyNotice(r.Context(), u, assetDate); err != nil {
		log.Printf("enqueue fund daily notice uid=%d date=%s err=%v", u, assetDate, err)
	}
	ok(w, map[string]any{"success": true, "message": message})
}

func (a *App) deleteAsset(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "资产记录 ID 不正确")
		return
	}
	var req struct {
		Password string `json:"password"`
	}
	_ = decodeJSON(r, &req)
	u := uid(r)
	if err := a.checkSecondPassword(r.Context(), u, req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	tag, err := a.pool.Exec(r.Context(), `DELETE FROM daily_assets WHERE id = $1 AND uid = $2`, id, u)
	if err != nil {
		fail(w, 500, 500, "删除资产记录失败")
		return
	}
	if tag.RowsAffected() == 0 {
		fail(w, 404, 404, "资产记录不存在")
		return
	}
	a.generateNetValues(r.Context(), u)
	a.recalcDailyProfits(r.Context(), u)
	ok(w, map[string]any{"success": true, "message": "资产记录删除成功！"})
}

func (a *App) recalcDailyProfits(ctx context.Context, u int64) {
	transferMap := map[string]float64{}
	if rows, err := a.pool.Query(ctx, `SELECT transfer_date::text,
		COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN amount ELSE -amount END), 0)::float8 AS net_amount
		FROM transfers WHERE from_uid = $1 AND confirmed = 1
		GROUP BY transfer_date`, u); err == nil {
		for rows.Next() {
			var d string
			var v float64
			if rows.Scan(&d, &v) == nil {
				transferMap[d] = v
			}
		}
		rows.Close()
	}

	netMap := map[string]float64{}
	rateMap := map[string]float64{}
	type nvRec struct {
		date  string
		value float64
	}
	nvs := []nvRec{}
	if rows, err := a.pool.Query(ctx, `SELECT value_date::text, net_value::float8 FROM net_values
		WHERE uid = $1 ORDER BY value_date ASC`, u); err == nil {
		for rows.Next() {
			var d string
			var v float64
			if rows.Scan(&d, &v) == nil {
				nvs = append(nvs, nvRec{date: d, value: v})
				netMap[d] = v
			}
		}
		rows.Close()
	}
	for i := 1; i < len(nvs); i++ {
		if nvs[i-1].value > 0 {
			rateMap[nvs[i].date] = (nvs[i].value/nvs[i-1].value - 1) * 100
		}
	}

	type rec struct {
		id    int64
		date  string
		total float64
	}
	list := []rec{}
	if rows, err := a.pool.Query(ctx, `SELECT id, asset_date::text, total_asset::float8 FROM daily_assets
		WHERE uid = $1 ORDER BY asset_date ASC`, u); err == nil {
		for rows.Next() {
			var row rec
			if rows.Scan(&row.id, &row.date, &row.total) == nil {
				list = append(list, row)
			}
		}
		rows.Close()
	}

	type dpRec struct {
		date   string
		profit float64
	}
	profits := []dpRec{}
	monthSums := map[string]float64{}
	var prev float64
	for i, row := range list {
		profit, rate := 0.0, 0.0
		if i > 0 {
			profit = row.total - prev - transferMap[row.date]
			if r, exists := rateMap[row.date]; exists {
				rate = r
			} else if prev > 0 {
				rate = profit / prev * 100
			}
		}
		profits = append(profits, dpRec{date: row.date, profit: profit})
		monthSums[row.date[:7]] += profit

		week := 0.0
		cur, _ := time.ParseInLocation("2006-01-02", row.date, shanghaiLoc)
		for _, p := range profits {
			pt, err := time.ParseInLocation("2006-01-02", p.date, shanghaiLoc)
			if err != nil {
				continue
			}
			diffDays := cur.Sub(pt).Hours() / 24
			if diffDays >= 0 && diffDays < 7 {
				week += p.profit
			}
		}
		month := monthSums[row.date[:7]]
		_, _ = a.pool.Exec(ctx, `UPDATE daily_assets SET daily_profit = $2, daily_rate = $3,
			weekly_profit = $4, monthly_profit = $5, net_value = $6, updated_at = NOW() WHERE id = $1`,
			row.id, round2(profit), math.Round(rate*1e4)/1e4, round2(week), round2(month), math.Round(netMap[row.date]*1e6)/1e6)
		prev = row.total
	}
}

type netValueRec struct {
	Date       string
	NetValue   float64
	TotalShare float64
	TotalAsset float64
}

func (a *App) generateNetValues(ctx context.Context, u int64) {
	transferRows, err := a.pool.Query(ctx, `SELECT transfer_date::text,
		COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN amount ELSE -amount END), 0)::float8 AS net_amount
		FROM transfers WHERE from_uid = $1 AND confirmed = 1
		GROUP BY transfer_date ORDER BY transfer_date ASC`, u)
	if err != nil {
		return
	}
	transferMap := map[string]float64{}
	transferDates := []string{}
	for transferRows.Next() {
		var d string
		var v float64
		if err := transferRows.Scan(&d, &v); err == nil {
			transferMap[d] = v
			transferDates = append(transferDates, d)
		}
	}
	transferRows.Close()
	if len(transferDates) == 0 {
		return
	}

	assetMap, err := a.loadAssetTotals(ctx, u)
	if err != nil {
		return
	}

	firstDate := transferDates[0]
	firstNet := transferMap[firstDate]
	firstAsset := assetMap[firstDate]
	_, _ = a.pool.Exec(ctx, `INSERT INTO net_values (uid, value_date, net_value, total_shares, total_asset)
		VALUES ($1, $2, 1, $3, $4)
		ON CONFLICT (uid, value_date) DO UPDATE SET net_value = 1, total_shares = $3, total_asset = $4`,
		u, firstDate, round2(firstNet), round2(firstAsset))

	firstParsed, _ := time.ParseInLocation("2006-01-02", firstDate, shanghaiLoc)
	startT := firstParsed.AddDate(0, 0, 1)
	if firstParsed.Weekday() == time.Saturday {
		startT = firstParsed.AddDate(0, 0, 2)
	} else if firstParsed.Weekday() == time.Sunday {
		startT = firstParsed.AddDate(0, 0, 1)
	}

	now := time.Now().In(shanghaiLoc)
	endT := time.Date(now.Year(), now.Month(), now.Day(), 0, 0, 0, 0, shanghaiLoc)
	switch endT.Weekday() {
	case time.Saturday:
		endT = endT.AddDate(0, 0, -1)
	case time.Sunday:
		endT = endT.AddDate(0, 0, -2)
	}
	if sameDate(now, endT) && now.Hour() < 15 {
		endT = endT.AddDate(0, 0, -1)
		switch endT.Weekday() {
		case time.Saturday:
			endT = endT.AddDate(0, 0, -1)
		case time.Sunday:
			endT = endT.AddDate(0, 0, -2)
		}
	}

	var prevAsset, prevShares, prevNetValue float64
	row := a.pool.QueryRow(ctx, `SELECT net_value::float8, total_shares::float8, total_asset::float8
		FROM net_values WHERE uid = $1 AND value_date <= $2 ORDER BY value_date DESC LIMIT 1`,
		u, startT.Format("2006-01-02"))
	if err := row.Scan(&prevNetValue, &prevShares, &prevAsset); err != nil {
		return
	}

	existing, err := a.loadNetValues(ctx, u)
	if err != nil {
		return
	}
	ptr := startT
	lastKey := ""
	for key := range existing {
		if key > lastKey {
			lastKey = key
		}
	}
	if lastKey != "" {
		last := existing[lastKey]
		lastDate, _ := time.ParseInLocation("2006-01-02", last.Date, shanghaiLoc)
		if !lastDate.Before(startT) {
			prevAsset, prevShares, prevNetValue = last.TotalAsset, last.TotalShare, last.NetValue
			ptr = lastDate.AddDate(0, 0, 1)
		}
	}

	for !ptr.After(endT) {
		if ptr.Weekday() == time.Saturday || ptr.Weekday() == time.Sunday {
			ptr = ptr.AddDate(0, 0, 1)
			continue
		}
		key := ptr.Format("2006-01-02")
		if rec, okExist := existing[key]; okExist {
			prevAsset, prevShares, prevNetValue = rec.TotalAsset, rec.TotalShare, rec.NetValue
			ptr = ptr.AddDate(0, 0, 1)
			continue
		}
		currentAsset, okAsset := assetMap[key]
		if !okAsset {
			currentAsset = prevAsset
		}
		currentNet := transferMap[key]
		newNetValue := prevNetValue
		if prevShares > 0 {
			newNetValue = (currentAsset - currentNet) / prevShares
		}
		if newNetValue <= 0 {
			if prevNetValue > 0 {
				newNetValue = prevNetValue
			} else {
				newNetValue = 1
			}
		}
		newShares := currentNet/newNetValue + prevShares
		_, _ = a.pool.Exec(ctx, `INSERT INTO net_values (uid, value_date, net_value, total_shares, total_asset)
			VALUES ($1, $2, $3, $4, $5)
			ON CONFLICT (uid, value_date) DO NOTHING`,
			u, key, round5(newNetValue), round2(newShares), round2(currentAsset))
		prevAsset, prevShares, prevNetValue = currentAsset, newShares, newNetValue
		ptr = ptr.AddDate(0, 0, 1)
	}

	_, _ = a.pool.Exec(ctx, `UPDATE daily_assets da SET net_value = nv.net_value, updated_at = NOW()
		FROM net_values nv WHERE da.uid = $1 AND nv.uid = $1 AND nv.value_date = da.asset_date`, u)
}

func (a *App) loadAssetTotals(ctx context.Context, u int64) (map[string]float64, error) {
	rows, err := a.pool.Query(ctx, `SELECT asset_date::text, total_asset::float8 FROM daily_assets
		WHERE uid = $1 ORDER BY asset_date ASC`, u)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := map[string]float64{}
	for rows.Next() {
		var d string
		var v float64
		if err := rows.Scan(&d, &v); err == nil {
			out[d] = v
		}
	}
	return out, rows.Err()
}

func (a *App) loadNetValues(ctx context.Context, u int64) (map[string]netValueRec, error) {
	rows, err := a.pool.Query(ctx, `SELECT value_date::text, net_value::float8, total_shares::float8, total_asset::float8
		FROM net_values WHERE uid = $1 ORDER BY value_date ASC`, u)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := map[string]netValueRec{}
	for rows.Next() {
		var rec netValueRec
		if err := rows.Scan(&rec.Date, &rec.NetValue, &rec.TotalShare, &rec.TotalAsset); err == nil {
			out[rec.Date] = rec
		}
	}
	return out, rows.Err()
}

func sameDate(a, b time.Time) bool {
	return a.Year() == b.Year() && a.Month() == b.Month() && a.Day() == b.Day()
}

func (a *App) myTransactions(w http.ResponseWriter, r *http.Request) {
	page, size := pagination(r)
	rows, err := a.queryMaps(r.Context(), `SELECT id, stock_code, stock_name, trade_type, trade_date::text,
		trade_price::float8, shares::float8, commission::float8, stamp_duty::float8, transfer_fee::float8,
		total_amount::float8, notes, created_at
		FROM transactions WHERE uid = $1 ORDER BY trade_date DESC, id DESC LIMIT $2 OFFSET $3`,
		uid(r), size, (page-1)*size)
	if err != nil {
		fail(w, 500, 500, "读取交易记录失败")
		return
	}
	var total int64
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM transactions WHERE uid = $1`, uid(r)).Scan(&total)
	ok(w, map[string]any{"list": rows, "total": total, "page": page, "size": size})
}

func (a *App) addTransaction(w http.ResponseWriter, r *http.Request) {
	var req struct {
		TradeType  string   `json:"trade_type"`
		StockCode  string   `json:"stock_code"`
		StockName  string   `json:"stock_name"`
		TradeDate  string   `json:"trade_date"`
		TradePrice float64  `json:"trade_price"`
		Shares     float64  `json:"shares"`
		Notes      string   `json:"notes"`
		Fee        *float64 `json:"fee"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	req.StockCode = strings.ToUpper(strings.TrimSpace(req.StockCode))
	if req.TradeType != "buy" && req.TradeType != "sell" && req.TradeType != "dividend" {
		req.TradeType = "buy"
	}
	if req.Shares <= 0 || req.TradePrice <= 0 || req.StockCode == "" {
		fail(w, 400, 400, "请输入有效的股票代码、价格和数量")
		return
	}
	if req.TradeDate == "" {
		req.TradeDate = time.Now().In(shanghaiLoc).Format("2006-01-02")
	}
	u := uid(r)
	stockName := strings.TrimSpace(req.StockName)
	if stockName == "" {
		_ = a.pool.QueryRow(r.Context(), `SELECT stock_name FROM stocks WHERE stock_code = $1`, req.StockCode).Scan(&stockName)
	}
	currentPrice := req.TradePrice
	if quote, found := lookupTencentQuote(r.Context(), req.StockCode); found {
		if strings.TrimSpace(quote.Name) != "" {
			stockName = strings.TrimSpace(quote.Name)
		}
		if quote.Current > 0 {
			currentPrice = quote.Current
		}
		a.upsertStockQuote(r.Context(), req.StockCode, stockName, quote.Current, quote.PrevClose, quote.Change)
	} else if stockName != "" || currentPrice > 0 {
		a.upsertStockQuote(r.Context(), req.StockCode, stockName, currentPrice, 0, 0)
	}

	amount := req.TradePrice * req.Shares
	commissionRate, minCommission, stampDutyRate, transferFeeRate := 0.00025, 5.0, 0.0005, 0.00001
	_ = a.pool.QueryRow(r.Context(), `SELECT commission_rate::float8, min_commission::float8,
		stamp_duty_rate::float8, transfer_fee_rate::float8 FROM user_settings WHERE user_id = $1`, u).
		Scan(&commissionRate, &minCommission, &stampDutyRate, &transferFeeRate)
	if commissionRate < 0 {
		commissionRate = 0.00025
	}
	if minCommission < 0 {
		minCommission = 5
	}
	if stampDutyRate < 0 {
		stampDutyRate = 0.0005
	}
	if transferFeeRate < 0 {
		transferFeeRate = 0.00001
	}

	var commission, stampDuty, transferFee float64
	if req.Fee != nil && *req.Fee >= 0 {
		commission = round2(*req.Fee)
	} else if req.TradeType != "dividend" {
		commission = round2(math.Max(minCommission, amount*commissionRate))
		transferFee = round2(amount * transferFeeRate)
		if req.TradeType == "sell" {
			stampDuty = round2(amount * stampDutyRate)
		}
	}
	var divTax float64
	if req.TradeType == "sell" {
		divTax = a.settleDividendTaxOnSell(r.Context(), u, req.StockCode, "holding", 0, req.Shares, req.TradeDate)
	}
	var totalAmount float64
	switch req.TradeType {
	case "buy":
		totalAmount = amount + commission + transferFee
	case "sell":
		totalAmount = amount - commission - stampDuty - transferFee - divTax
	default:
		totalAmount = amount - commission
	}
	notes := strings.TrimSpace(req.Notes)
	if divTax > 0 {
		if notes != "" {
			notes += " "
		}
		notes += fmt.Sprintf("卖出补扣红利税%.2f元", divTax)
	}

	// 若该股票已有进行中的做T计划，添加页的买卖直接记入做T流水，
	// 不再生成普通交易/持仓，避免同一笔买卖被记录两次。
	if req.TradeType == "buy" || req.TradeType == "sell" {
		var planID int64
		if perr := a.pool.QueryRow(r.Context(), `SELECT id FROM t_trading_plans
			WHERE uid = $1 AND stock_code = $2 AND status = 1
			ORDER BY updated_at DESC, id DESC LIMIT 1`, u, req.StockCode).Scan(&planID); perr == nil {
			qty := int(math.Round(req.Shares))
			fee := round2(commission + stampDuty + transferFee)
			if _, terr := a.pool.Exec(r.Context(), `INSERT INTO t_trading_trades
				(plan_id, uid, trade_date, side, price, qty, fee, commission, stamp_duty, transfer_fee, note)
				VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11)`,
				planID, u, req.TradeDate, req.TradeType, req.TradePrice, qty, fee,
				round2(commission), round2(stampDuty), round2(transferFee), notes); terr != nil {
				fail(w, 500, 500, "保存做T流水失败")
				return
			}
			_, _ = a.pool.Exec(r.Context(), `UPDATE t_trading_plans SET current_price=$1, updated_at=NOW()
				WHERE id=$2 AND uid=$3`, req.TradePrice, planID, u)
			a.recomputeTPlan(r.Context(), planID)
			a.recomputeAvailableCash(r.Context(), u, req.TradeDate)
			ok(w, map[string]any{"success": true, "message": "已记入做T流水"})
			return
		}
	}

	_, err := a.pool.Exec(r.Context(), `INSERT INTO transactions
		(uid, stock_code, stock_name, trade_type, trade_date, trade_price, shares, commission, stamp_duty, transfer_fee, total_amount, notes)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12)`,
		u, req.StockCode, stockName, req.TradeType, req.TradeDate, req.TradePrice, req.Shares,
		round2(commission), round2(stampDuty), round2(transferFee), round2(totalAmount), notes)
	if err != nil {
		fail(w, 500, 500, "保存交易记录失败")
		return
	}
	if req.TradeType != "dividend" {
		a.recalcHoldingCost(r.Context(), u, req.StockCode)
	}
	a.recomputeAvailableCash(r.Context(), u, req.TradeDate)
	ok(w, map[string]any{"success": true, "message": "交易记录保存成功！"})
}

// recordTransactionTTrade 将添加页的买卖/股息同步到同股票的做T流水。
func (a *App) recordTransactionTTrade(ctx context.Context, u int64, code, side, tradeDate string,
	price, shares, commission, stampDuty, transferFee float64, note string) {
	qty := int(math.Round(shares))
	if qty <= 0 {
		return
	}
	var planID int64
	err := a.pool.QueryRow(ctx, `SELECT id FROM t_trading_plans
		WHERE uid = $1 AND stock_code = $2 AND status = 1
		ORDER BY updated_at DESC, id DESC LIMIT 1`, u, code).Scan(&planID)
	if err != nil {
		return
	}
	fee := round2(commission + stampDuty + transferFee)
	_, err = a.pool.Exec(ctx, `INSERT INTO t_trading_trades
		(plan_id, uid, trade_date, side, price, qty, fee, commission, stamp_duty, transfer_fee, note)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11)`,
		planID, u, tradeDate, side, price, qty, fee, round2(commission), round2(stampDuty),
		round2(transferFee), note)
	if err != nil {
		log.Printf("sync transaction to t-trade failed: %v", err)
		return
	}
	if side != "dividend" {
		_, _ = a.pool.Exec(ctx, `UPDATE t_trading_plans SET current_price=$1, updated_at=NOW()
			WHERE id=$2 AND uid=$3`, price, planID, u)
	}
	a.recomputeTPlan(ctx, planID)
}

// recalcHoldingCost 按交易流水重新计算单只股票的加权成本，买入手续费计入成本。
func (a *App) recalcHoldingCost(ctx context.Context, u int64, code string) {
	rows, err := a.pool.Query(ctx, `SELECT stock_name, trade_type, trade_price::float8, shares::float8,
		commission::float8, stamp_duty::float8, transfer_fee::float8
		FROM transactions WHERE uid = $1 AND stock_code = $2 AND trade_type IN ('buy','sell','bonus')
		ORDER BY trade_date ASC, id ASC`, u, code)
	if err != nil {
		return
	}
	defer rows.Close()

	shares, cost := 0.0, 0.0
	name := ""
	for rows.Next() {
		var rowName, tradeType string
		var price, qty, commission, stampDuty, transferFee float64
		if err := rows.Scan(&rowName, &tradeType, &price, &qty, &commission, &stampDuty, &transferFee); err != nil {
			continue
		}
		if strings.TrimSpace(rowName) != "" {
			name = strings.TrimSpace(rowName)
		}
		shares, cost = applyHoldingTrade(shares, cost, tradeType, price, qty, commission+stampDuty+transferFee)
	}
	if err := rows.Err(); err != nil {
		return
	}

	avgCost := 0.0
	if shares > 0 {
		avgCost = round5(cost / shares)
	} else {
		cost = 0
	}
	if shares <= 0 {
		_, _ = a.pool.Exec(ctx, `UPDATE user_stocks SET total_shares = 0, avg_cost = 0, total_cost = 0,
			updated_at = NOW() WHERE uid = $1 AND stock_code = $2 AND is_watchlist = 0`, u, code)
		return
	}
	_, _ = a.pool.Exec(ctx, `INSERT INTO user_stocks
		(uid, stock_code, stock_name, total_shares, avg_cost, total_cost, is_watchlist)
		VALUES ($1,$2,$3,$4,$5,$6,0)
		ON CONFLICT (uid, stock_code) DO UPDATE SET
			stock_name = CASE WHEN EXCLUDED.stock_name <> '' THEN EXCLUDED.stock_name ELSE user_stocks.stock_name END,
			total_shares = EXCLUDED.total_shares,
			avg_cost = EXCLUDED.avg_cost,
			total_cost = EXCLUDED.total_cost,
			is_watchlist = 0,
			updated_at = NOW()`,
		u, code, name, round2(shares), avgCost, round2(cost))
}

// recalcAllHoldingCosts 按流水修正全部持仓，兼容历史数据中未计入手续费的旧成本。
func (a *App) recalcAllHoldingCosts(ctx context.Context, u int64) {
	rows, err := a.pool.Query(ctx, `SELECT DISTINCT stock_code FROM transactions
		WHERE uid = $1 AND trade_type IN ('buy','sell','bonus')`, u)
	if err != nil {
		return
	}
	codes := make([]string, 0, 16)
	for rows.Next() {
		var code string
		if err := rows.Scan(&code); err == nil && strings.TrimSpace(code) != "" {
			codes = append(codes, code)
		}
	}
	rows.Close()
	for _, code := range codes {
		a.recalcHoldingCost(ctx, u, code)
	}
}

func applyHoldingTrade(shares, cost float64, tradeType string, price, qty, fee float64) (float64, float64) {
	if qty <= 0 {
		return shares, cost
	}
	switch tradeType {
	case "buy":
		return shares + qty, cost + price*qty + fee
	case "bonus":
		return shares + qty, cost
	case "sell":
		if shares <= 0 {
			return shares, cost
		}
		sold := math.Min(qty, shares)
		cost -= cost / shares * sold
		shares -= sold
		if shares <= 1e-9 {
			return 0, 0
		}
		return shares, cost
	default:
		return shares, cost
	}
}

func (a *App) stockSettings(w http.ResponseWriter, r *http.Request) {
	u := uid(r)
	var defaultCommission, commissionRate, minCommission, stampDutyRate, transferFeeRate, shRate, szRate float64
	err := a.pool.QueryRow(r.Context(), `SELECT default_commission::float8, commission_rate::float8, min_commission::float8,
		stamp_duty_rate::float8, transfer_fee_rate::float8, sh_transfer_fee_rate::float8, sz_transfer_fee_rate::float8
		FROM user_settings WHERE user_id = $1`, u).
		Scan(&defaultCommission, &commissionRate, &minCommission, &stampDutyRate, &transferFeeRate, &shRate, &szRate)
	if err != nil {
		defaultCommission, commissionRate, minCommission = 5, 0.00025, 5
		stampDutyRate, transferFeeRate, shRate, szRate = 0.0005, 0.00001, 0.00001, 0
	}
	ok(w, map[string]any{
		"default_commission":       defaultCommission,
		"commission_rate":          commissionRate,
		"min_commission":           minCommission,
		"stamp_duty_rate":          stampDutyRate,
		"transfer_fee_rate":        transferFeeRate,
		"sh_transfer_fee_rate":     shRate,
		"sz_transfer_fee_rate":     szRate,
		"commission_rate_bp":       commissionRate * 10000,
		"stamp_duty_rate_permille": stampDutyRate * 1000,
		"sh_transfer_fee_rate_bp":  shRate * 10000,
		"sz_transfer_fee_rate_bp":  szRate * 10000,
		"transfer_fee_rate_bp":     transferFeeRate * 10000,
	})
}

func (a *App) saveStockSettings(w http.ResponseWriter, r *http.Request) {
	var req struct {
		DefaultCommission   *float64 `json:"default_commission"`
		CommissionRateBP    *float64 `json:"commission_rate_bp"`
		MinCommission       *float64 `json:"min_commission"`
		StampDutyPermille   *float64 `json:"stamp_duty_rate_permille"`
		TransferFeeRateBP   *float64 `json:"transfer_fee_rate_bp"`
		SHTransferFeeRateBP *float64 `json:"sh_transfer_fee_rate_bp"`
		SZTransferFeeRateBP *float64 `json:"sz_transfer_fee_rate_bp"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	u := uid(r)
	_, err := a.pool.Exec(r.Context(), `INSERT INTO user_settings
		(user_id, default_commission, commission_rate, min_commission, stamp_duty_rate, transfer_fee_rate, sh_transfer_fee_rate, sz_transfer_fee_rate)
		VALUES ($1, COALESCE($2,5.0), COALESCE($3,0.00025), COALESCE($4,5.0), COALESCE($5,0.0005), COALESCE($6,0.00001), COALESCE($7,0.00001), COALESCE($8,0.0))
		ON CONFLICT (user_id) DO UPDATE SET
			default_commission = COALESCE($2, user_settings.default_commission),
			commission_rate = COALESCE($3, user_settings.commission_rate),
			min_commission = COALESCE($4, user_settings.min_commission),
			stamp_duty_rate = COALESCE($5, user_settings.stamp_duty_rate),
			transfer_fee_rate = COALESCE($6, user_settings.transfer_fee_rate),
			sh_transfer_fee_rate = COALESCE($7, user_settings.sh_transfer_fee_rate),
			sz_transfer_fee_rate = COALESCE($8, user_settings.sz_transfer_fee_rate),
			updated_at = NOW()`,
		u, req.DefaultCommission, scaleBP(req.CommissionRateBP), req.MinCommission,
		scalePermille(req.StampDutyPermille), scaleBP(req.TransferFeeRateBP),
		scaleBP(req.SHTransferFeeRateBP), scaleBP(req.SZTransferFeeRateBP))
	if err != nil {
		fail(w, 500, 500, "保存交易设置失败")
		return
	}
	ok(w, map[string]any{"success": true, "message": "交易设置已保存"})
}

func scaleBP(v *float64) *float64 {
	if v == nil {
		return nil
	}
	x := *v / 10000
	return &x
}

func scalePermille(v *float64) *float64 {
	if v == nil {
		return nil
	}
	x := *v / 1000
	return &x
}
