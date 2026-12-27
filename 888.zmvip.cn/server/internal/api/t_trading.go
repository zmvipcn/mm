package api

import (
	"context"
	"errors"
	"fmt"
	"math"
	"net/http"
	"strings"
	"time"
)

const (
	defaultTFeeRate         = 0.025
	defaultTMinFee          = 5.0
	defaultTStampDutyRate   = 0.05
	defaultTTransferFeeRate = 0.001
)

type tTradingPlan struct {
	ID              int64     `json:"id"`
	StockCode       string    `json:"stock_code"`
	StockName       string    `json:"stock_name"`
	StartDate       string    `json:"start_date"`
	Ratio           float64   `json:"ratio"`
	BasePrice       float64   `json:"base_price"`
	SuggestMode     string    `json:"suggest_mode"`
	CurrentPrice    float64   `json:"current_price"`
	BuyQty          int       `json:"buy_qty"`
	SellQty         int       `json:"sell_qty"`
	FeeRate         float64   `json:"fee_rate"`
	FeeRateUnit     string    `json:"fee_rate_unit"`
	MinFee          float64   `json:"min_fee"`
	StampDutyRate   float64   `json:"stamp_duty_rate"`
	TransferFeeRate float64   `json:"transfer_fee_rate"`
	Note            string    `json:"note"`
	Status          int       `json:"status"`
	CreatedAt       time.Time `json:"created_at"`
	UpdatedAt       time.Time `json:"updated_at"`
	LastTradeSide   string    `json:"last_trade_side"`
	LastTradePrice  float64   `json:"last_trade_price"`
	LastTradeDate   string    `json:"last_trade_date"`
	LastTradeQty    int       `json:"last_trade_qty"`
	PositionQty     int       `json:"position_qty"`
	AvgCost         float64   `json:"avg_cost"`
	RealizedProfit  float64   `json:"realized_profit"`
	Unrealized      float64   `json:"unrealized_profit"`
	TotalProfit     float64   `json:"total_profit"`
	SuggestBuy      float64   `json:"suggest_buy"`
	SuggestSell     float64   `json:"suggest_sell"`
	NextSide        string    `json:"next_side"`
	NextPrice       float64   `json:"next_price"`
}

type tTradingTrade struct {
	ID             int64     `json:"id"`
	PlanID         int64     `json:"plan_id"`
	TradeDate      string    `json:"trade_date"`
	Side           string    `json:"side"`
	Price          float64   `json:"price"`
	Qty            int       `json:"qty"`
	Fee            float64   `json:"fee"`
	Commission     float64   `json:"commission"`
	StampDuty      float64   `json:"stamp_duty"`
	TransferFee    float64   `json:"transfer_fee"`
	RealizedProfit float64   `json:"realized_profit"`
	Note           string    `json:"note"`
	CreatedAt      time.Time `json:"created_at"`
}

func round4(v float64) float64 {
	return math.Round(v*10000) / 10000
}

func (a *App) loadTPlan(ctx context.Context, uid int64, id int64) (*tTradingPlan, error) {
	var p tTradingPlan
	err := a.pool.QueryRow(ctx, `SELECT id, stock_code, stock_name, start_date::text,
		ratio::float8, base_price::float8, suggest_mode, current_price::float8,
		buy_qty, sell_qty, fee_rate::float8, fee_rate_unit, min_fee::float8, stamp_duty_rate::float8,
		transfer_fee_rate::float8, note, status, created_at, updated_at
		FROM t_trading_plans WHERE id = $1 AND uid = $2`, id, uid).Scan(
		&p.ID, &p.StockCode, &p.StockName, &p.StartDate, &p.Ratio, &p.BasePrice,
		&p.SuggestMode, &p.CurrentPrice, &p.BuyQty, &p.SellQty, &p.FeeRate, &p.FeeRateUnit,
		&p.MinFee, &p.StampDutyRate, &p.TransferFeeRate,
		&p.Note, &p.Status, &p.CreatedAt, &p.UpdatedAt)
	if err != nil {
		return nil, err
	}
	return &p, nil
}

func (a *App) loadTTrades(ctx context.Context, planID int64) ([]tTradingTrade, error) {
	rows, err := a.pool.Query(ctx, `SELECT id, plan_id, trade_date::text, side, price::float8,
		qty, fee::float8, commission::float8, stamp_duty::float8, transfer_fee::float8,
		realized_profit::float8, note, created_at
		FROM t_trading_trades WHERE plan_id = $1 ORDER BY trade_date ASC, id ASC`, planID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := make([]tTradingTrade, 0, 16)
	for rows.Next() {
		var t tTradingTrade
		if err := rows.Scan(&t.ID, &t.PlanID, &t.TradeDate, &t.Side, &t.Price, &t.Qty,
			&t.Fee, &t.Commission, &t.StampDuty, &t.TransferFee,
			&t.RealizedProfit, &t.Note, &t.CreatedAt); err != nil {
			return nil, err
		}
		list = append(list, t)
	}
	return list, rows.Err()
}

// calcTPlan 计算持仓、成本、已实现/浮动盈亏与下次建议价。
func calcTPlan(p *tTradingPlan, trades []tTradingTrade) {
	var buyQty float64
	var buyCost float64
	var sellNet float64
	var dividendNet float64
	realized := 0.0
	for i := range trades {
		t := &trades[i]
		switch t.Side {
		case "buy":
			buyQty += float64(t.Qty)
			buyCost += t.Price*float64(t.Qty) + t.Fee
			t.RealizedProfit = 0
		case "bonus":
			buyQty += float64(t.Qty)
			t.RealizedProfit = 0
		case "dividend":
			t.RealizedProfit = round2(t.Price*float64(t.Qty) - t.Fee)
			realized += t.RealizedProfit
			dividendNet += t.Price*float64(t.Qty) - t.Fee
		default:
			avg := 0.0
			if buyQty > 0 {
				avg = buyCost / buyQty
			}
			t.RealizedProfit = round2((t.Price-avg)*float64(t.Qty) - t.Fee)
			realized += t.RealizedProfit
			sellNet += t.Price*float64(t.Qty) - t.Fee
		}
	}
	position := int(buyQty)
	if buyQty > 0 {
		p.AvgCost = round4(buyCost / buyQty)
	}
	for _, t := range trades {
		if t.Side == "sell" {
			position -= t.Qty
		}
	}
	if position < 0 {
		position = 0
	}
	p.PositionQty = position
	p.RealizedProfit = round2(realized)

	// 成本价（摊薄）：买入成本扣除已卖出净额与股息后，摊到当前持仓上，
	// 使做T已实现收益体现在持仓成本中（与券商“摊薄成本”一致）。
	trueAvg := 0.0
	if buyQty > 0 {
		trueAvg = buyCost / buyQty
	}
	if position > 0 {
		diluted := (buyCost - sellNet - dividendNet) / float64(position)
		p.AvgCost = round4(diluted)
	} else {
		p.AvgCost = 0
	}
	if trueAvg > 0 {
		p.Unrealized = round2((p.CurrentPrice - trueAvg) * float64(position))
	}
	p.TotalProfit = round2(p.RealizedProfit + p.Unrealized)

	for i := len(trades) - 1; i >= 0; i-- {
		last := trades[i]
		if last.Side == "buy" || last.Side == "sell" {
			p.LastTradeSide = last.Side
			p.LastTradePrice = last.Price
			p.LastTradeDate = last.TradeDate
			p.LastTradeQty = last.Qty
			break
		}
	}
	p.SuggestBuy, p.SuggestSell, p.NextSide, p.NextPrice = calcTSuggest(*p)
}

// calcTSuggest 根据比例模式或固定价网格模式计算买卖建议价。
func calcTSuggest(p tTradingPlan) (buy, sell float64, nextSide string, nextPrice float64) {
	ratio := p.Ratio / 100
	if ratio <= 0 || ratio >= 10 {
		return 0, 0, "", 0
	}
	lastPrice := p.LastTradePrice
	if lastPrice <= 0 {
		lastPrice = p.CurrentPrice
		if lastPrice <= 0 {
			return 0, 0, "", 0
		}
	}
	step := 1 + ratio
	if p.SuggestMode == "grid" && p.BasePrice > 0 {
		k := int(math.Round(math.Log(lastPrice/p.BasePrice) / math.Log(step)))
		center := p.BasePrice * math.Pow(step, float64(k))
		buy = center / step
		sell = center * step
		switch p.LastTradeSide {
		case "buy":
			nextSide = "sell"
		case "sell":
			nextSide = "buy"
		default:
			nextSide = "buy"
		}
		if nextSide == "sell" {
			nextPrice = sell
		} else {
			nextPrice = buy
		}
	} else {
		switch p.LastTradeSide {
		case "buy":
			sell = lastPrice * step
			nextSide = "sell"
			nextPrice = sell
		case "sell":
			buy = lastPrice * (1 - ratio)
			nextSide = "buy"
			nextPrice = buy
		default:
			buy = lastPrice * (1 - ratio)
			sell = lastPrice * step
			nextSide = "buy"
			nextPrice = buy
		}
	}
	return round2(buy), round2(sell), nextSide, round2(nextPrice)
}

func resolveTPlanFees(feeRate, minFee, stampRate, transferRate *float64,
	defFeeRate, defMinFee, defStampRate, defTransferRate float64) (float64, float64, float64, float64) {
	fr, mf, sr, tr := defFeeRate, defMinFee, defStampRate, defTransferRate
	if feeRate != nil {
		if *feeRate > 0 {
			fr = *feeRate
		} else {
			fr = defaultTFeeRate
		}
	}
	if minFee != nil {
		if *minFee >= 0 {
			mf = *minFee
		} else {
			mf = defaultTMinFee
		}
	}
	if stampRate != nil {
		if *stampRate >= 0 {
			sr = *stampRate
		} else {
			sr = defaultTStampDutyRate
		}
	}
	if transferRate != nil {
		if *transferRate >= 0 {
			tr = *transferRate
		} else {
			tr = defaultTTransferFeeRate
		}
	}
	return fr, mf, sr, tr
}

func resolveTPlanFeeUnit(unit *string, fallback string) string {
	if fallback != "permyriad" {
		fallback = "percent"
	}
	if unit == nil {
		return fallback
	}
	switch strings.TrimSpace(*unit) {
	case "percent":
		return "percent"
	case "permyriad":
		return "permyriad"
	case "":
		return fallback
	default:
		return "percent"
	}
}

// calcTTradeFee 按沪深京 A 股标准计算单笔交易费用：
// 佣金 = max(成交额×佣金率, 最低起收价)；过户费双向；印花税仅卖出。
func calcTTradeFee(p *tTradingPlan, side string, price float64, qty int) (total, commission, stampDuty, transferFee float64) {
	if side == "dividend" {
		return 0, 0, 0, 0
	}
	amount := price * float64(qty)
	feeRate := p.FeeRate
	if feeRate <= 0 {
		feeRate = defaultTFeeRate
	}
	minFee := p.MinFee
	if minFee < 0 {
		minFee = defaultTMinFee
	}
	commission = round2(amount * feeRate / 100)
	if commission < minFee {
		commission = round2(minFee)
	}
	transferRate := p.TransferFeeRate
	if transferRate < 0 {
		transferRate = defaultTTransferFeeRate
	}
	transferFee = round2(amount * transferRate / 100)
	if side == "sell" {
		stampRate := p.StampDutyRate
		if stampRate < 0 {
			stampRate = defaultTStampDutyRate
		}
		stampDuty = round2(amount * stampRate / 100)
	}
	total = round2(commission + transferFee + stampDuty)
	return
}

func parseTDate(raw string) (string, error) {
	raw = strings.TrimSpace(raw)
	if raw == "" {
		return time.Now().Format("2006-01-02"), nil
	}
	if len(raw) >= 10 {
		if t, err := time.Parse("2006-01-02", raw[:10]); err == nil {
			return t.Format("2006-01-02"), nil
		}
	}
	for _, layout := range []string{"2006-01-02", "2006-1-2", "2006/01/02", "2006/1/2", "2006.01.02", "2006.1.2", "2006年1月2日"} {
		if t, err := time.Parse(layout, raw); err == nil {
			return t.Format("2006-01-02"), nil
		}
	}
	return "", errors.New("日期格式不正确")
}

func (a *App) listTPlans(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()
	if strings.TrimSpace(q.Get("status")) != "0" {
		a.refreshTPlanQuotes(r.Context(), uid(r))
	}
	args := []any{uid(r)}
	where := "WHERE uid = $1"
	if s := strings.TrimSpace(q.Get("status")); s != "" {
		args = append(args, s)
		where += " AND status = $" + itoa(len(args)) + "::int"
	}
	if kw := strings.TrimSpace(q.Get("keyword")); kw != "" {
		args = append(args, "%"+kw+"%")
		where += " AND (stock_code ILIKE $" + itoa(len(args)) + " OR stock_name ILIKE $" + itoa(len(args)) + ")"
	}
	rows, err := a.pool.Query(r.Context(), `SELECT id, stock_code, stock_name, start_date::text,
		ratio::float8, base_price::float8, suggest_mode, current_price::float8,
		buy_qty, sell_qty, fee_rate::float8, fee_rate_unit, min_fee::float8, stamp_duty_rate::float8,
		transfer_fee_rate::float8, note, status, created_at, updated_at
		FROM t_trading_plans `+where+` ORDER BY status DESC, updated_at DESC, id DESC LIMIT 200`, args...)
	if err != nil {
		fail(w, 500, 500, "读取做T计划失败")
		return
	}
	defer rows.Close()
	plans := make([]tTradingPlan, 0, 16)
	for rows.Next() {
		var p tTradingPlan
		if err := rows.Scan(&p.ID, &p.StockCode, &p.StockName, &p.StartDate, &p.Ratio, &p.BasePrice,
			&p.SuggestMode, &p.CurrentPrice, &p.BuyQty, &p.SellQty, &p.FeeRate, &p.FeeRateUnit,
			&p.MinFee, &p.StampDutyRate, &p.TransferFeeRate,
			&p.Note, &p.Status, &p.CreatedAt, &p.UpdatedAt); err != nil {
			fail(w, 500, 500, "读取做T计划失败")
			return
		}
		trades, err := a.loadTTrades(r.Context(), p.ID)
		if err == nil {
			calcTPlan(&p, trades)
		}
		plans = append(plans, p)
	}
	ok(w, map[string]any{"plans": plans, "total": len(plans)})
}

func (a *App) createTPlan(w http.ResponseWriter, r *http.Request) {
	var req struct {
		StockCode       string   `json:"stock_code"`
		StockName       string   `json:"stock_name"`
		StartDate       string   `json:"start_date"`
		Ratio           float64  `json:"ratio"`
		BasePrice       float64  `json:"base_price"`
		SuggestMode     string   `json:"suggest_mode"`
		CurrentPrice    float64  `json:"current_price"`
		BuyQty          int      `json:"buy_qty"`
		SellQty         int      `json:"sell_qty"`
		FeeRate         *float64 `json:"fee_rate"`
		FeeRateUnit     *string  `json:"fee_rate_unit"`
		MinFee          *float64 `json:"min_fee"`
		StampDutyRate   *float64 `json:"stamp_duty_rate"`
		TransferFeeRate *float64 `json:"transfer_fee_rate"`
		Note            string   `json:"note"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	req.StockCode = strings.TrimSpace(req.StockCode)
	req.StockName = strings.TrimSpace(req.StockName)
	if req.StockCode == "" && req.StockName == "" {
		fail(w, 400, 400, "请填写股票代码或名称")
		return
	}
	if req.StockCode != "" {
		market, digits := normalizeStockCode(req.StockCode)
		if digits != "" {
			req.StockCode = market + digits
		}
		if quote, ok := lookupTencentQuote(r.Context(), req.StockCode); ok {
			req.CurrentPrice = quote.Current
			if req.StockName == "" {
				req.StockName = quote.Name
			}
		}
	}
	if req.SuggestMode != "grid" {
		req.SuggestMode = "direction"
	}
	if req.SuggestMode == "grid" && req.BasePrice <= 0 {
		fail(w, 400, 400, "固定价模式请填写基准价")
		return
	}
	if req.Ratio < 0 {
		req.Ratio = 0
	}
	if req.BuyQty < 0 {
		req.BuyQty = 0
	}
	if req.SellQty < 0 {
		req.SellQty = 0
	}
	startDate, err := parseTDate(req.StartDate)
	if err != nil {
		fail(w, 400, 400, "日期格式不正确")
		return
	}
	feeRate, minFee, stampDutyRate, transferFeeRate := resolveTPlanFees(req.FeeRate, req.MinFee, req.StampDutyRate, req.TransferFeeRate,
		defaultTFeeRate, defaultTMinFee, defaultTStampDutyRate, defaultTTransferFeeRate)
	feeRate = round5(feeRate)
	feeRateUnit := resolveTPlanFeeUnit(req.FeeRateUnit, "percent")
	var id int64
	err = a.pool.QueryRow(r.Context(), `INSERT INTO t_trading_plans
		(uid, stock_code, stock_name, start_date, ratio, base_price, suggest_mode, current_price, buy_qty, sell_qty,
		 fee_rate, fee_rate_unit, min_fee, stamp_duty_rate, transfer_fee_rate, note)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16) RETURNING id`,
		uid(r), req.StockCode, req.StockName, startDate, req.Ratio, req.BasePrice,
		req.SuggestMode, req.CurrentPrice, req.BuyQty, req.SellQty,
		feeRate, feeRateUnit, minFee, stampDutyRate, transferFeeRate, req.Note).Scan(&id)
	if err != nil {
		fail(w, 500, 500, "保存做T计划失败")
		return
	}
	a.respondTPlan(w, r, id)
}

func (a *App) getTPlan(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "计划 ID 不正确")
		return
	}
	a.respondTPlan(w, r, id)
}

func (a *App) respondTPlan(w http.ResponseWriter, r *http.Request, id int64) {
	p, err := a.loadTPlan(r.Context(), uid(r), id)
	if err != nil {
		fail(w, 404, 404, "做T计划不存在")
		return
	}
	trades, err := a.loadTTrades(r.Context(), id)
	if err != nil {
		fail(w, 500, 500, "读取做T流水失败")
		return
	}
	calcTPlan(p, trades)
	ok(w, map[string]any{"plan": p, "trades": trades})
}

func (a *App) updateTPlan(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "计划 ID 不正确")
		return
	}
	var req struct {
		StockCode       string   `json:"stock_code"`
		StockName       string   `json:"stock_name"`
		StartDate       string   `json:"start_date"`
		Ratio           float64  `json:"ratio"`
		BasePrice       float64  `json:"base_price"`
		SuggestMode     string   `json:"suggest_mode"`
		CurrentPrice    float64  `json:"current_price"`
		BuyQty          int      `json:"buy_qty"`
		SellQty         int      `json:"sell_qty"`
		FeeRate         *float64 `json:"fee_rate"`
		FeeRateUnit     *string  `json:"fee_rate_unit"`
		MinFee          *float64 `json:"min_fee"`
		StampDutyRate   *float64 `json:"stamp_duty_rate"`
		TransferFeeRate *float64 `json:"transfer_fee_rate"`
		Note            string   `json:"note"`
		Status          *int     `json:"status"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if req.SuggestMode != "grid" {
		req.SuggestMode = "direction"
	}
	if req.SuggestMode == "grid" && req.BasePrice <= 0 {
		fail(w, 400, 400, "固定价模式请填写基准价")
		return
	}
	req.StockCode = strings.TrimSpace(req.StockCode)
	req.StockName = strings.TrimSpace(req.StockName)
	if req.StockCode != "" {
		market, digits := normalizeStockCode(req.StockCode)
		if digits != "" {
			req.StockCode = market + digits
		}
		if quote, ok := lookupTencentQuote(r.Context(), req.StockCode); ok {
			req.CurrentPrice = quote.Current
			if req.StockName == "" {
				req.StockName = quote.Name
			}
		}
	}
	startDate, err := parseTDate(req.StartDate)
	if err != nil {
		fail(w, 400, 400, "日期格式不正确")
		return
	}
	current, err := a.loadTPlan(r.Context(), uid(r), id)
	if err != nil {
		fail(w, 404, 404, "做T计划不存在")
		return
	}
	curFeeRate, curMinFee, curStampRate, curTransferRate := current.FeeRate, current.MinFee, current.StampDutyRate, current.TransferFeeRate
	if curFeeRate <= 0 {
		curFeeRate = defaultTFeeRate
	}
	feeRate, minFee, stampDutyRate, transferFeeRate := resolveTPlanFees(req.FeeRate, req.MinFee, req.StampDutyRate, req.TransferFeeRate,
		curFeeRate, curMinFee, curStampRate, curTransferRate)
	feeRate = round5(feeRate)
	feeRateUnit := resolveTPlanFeeUnit(req.FeeRateUnit, current.FeeRateUnit)
	tag, err := a.pool.Exec(r.Context(), `UPDATE t_trading_plans SET
		stock_code=$1, stock_name=$2, start_date=$3, ratio=$4, base_price=$5, suggest_mode=$6,
		current_price=CASE WHEN $7 > 0 THEN $7 ELSE current_price END,
		buy_qty=$8, sell_qty=$9, fee_rate=$10, fee_rate_unit=$11, min_fee=$12, stamp_duty_rate=$13,
		transfer_fee_rate=$14, note=$15, status=COALESCE($16, status), updated_at=NOW()
		WHERE id=$17 AND uid=$18`,
		strings.TrimSpace(req.StockCode), strings.TrimSpace(req.StockName), startDate,
		req.Ratio, req.BasePrice, req.SuggestMode, req.CurrentPrice, req.BuyQty, req.SellQty,
		feeRate, feeRateUnit, minFee, stampDutyRate, transferFeeRate,
		req.Note, req.Status, id, uid(r))
	if err != nil {
		fail(w, 500, 500, "更新做T计划失败")
		return
	}
	if tag.RowsAffected() == 0 {
		fail(w, 404, 404, "做T计划不存在")
		return
	}
	a.respondTPlan(w, r, id)
}

func (a *App) deleteTPlan(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "计划 ID 不正确")
		return
	}
	var req struct {
		Password string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if err := a.checkSecondPassword(r.Context(), uid(r), req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	_, _ = a.pool.Exec(r.Context(), `DELETE FROM t_trading_plans WHERE id = $1 AND uid = $2`, id, uid(r))
	ok(w, map[string]any{"ok": true})
}

func (a *App) createTTrade(w http.ResponseWriter, r *http.Request) {
	planID, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "计划 ID 不正确")
		return
	}
	var req struct {
		TradeDate string   `json:"trade_date"`
		Side      string   `json:"side"`
		Price     float64  `json:"price"`
		Qty       int      `json:"qty"`
		Fee       *float64 `json:"fee"`
		Note      string   `json:"note"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	p, err := a.loadTPlan(r.Context(), uid(r), planID)
	if err != nil {
		fail(w, 404, 404, "做T计划不存在")
		return
	}
	if req.Side != "buy" && req.Side != "sell" && req.Side != "dividend" {
		fail(w, 400, 400, "交易方向不正确")
		return
	}
	if req.Price <= 0 || req.Qty <= 0 {
		fail(w, 400, 400, "请填写有效的价格和数量")
		return
	}
	fee, commission, stampDuty, transferFee := calcTTradeFee(p, req.Side, req.Price, req.Qty)
	if req.Fee != nil && *req.Fee >= 0 {
		fee = round2(*req.Fee)
		commission, stampDuty, transferFee = fee, 0, 0
	}
	tradeDate, err := parseTDate(req.TradeDate)
	if err != nil {
		fail(w, 400, 400, "成交日期格式不正确")
		return
	}
	if req.Side == "sell" {
		if divTax := a.settleDividendTaxOnSell(r.Context(), uid(r), p.StockCode, "tplan", planID, float64(req.Qty), tradeDate); divTax > 0 {
			fee = round2(fee + divTax)
			if strings.TrimSpace(req.Note) != "" {
				req.Note = strings.TrimSpace(req.Note) + " "
			}
			req.Note += fmt.Sprintf("卖出补扣红利税%.2f元", divTax)
		}
	}
	_, err = a.pool.Exec(r.Context(), `INSERT INTO t_trading_trades
		(plan_id, uid, trade_date, side, price, qty, fee, commission, stamp_duty, transfer_fee, note)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11)`,
		planID, uid(r), tradeDate, req.Side, req.Price, req.Qty, fee, commission, stampDuty, transferFee, req.Note)
	if err != nil {
		fail(w, 500, 500, "保存做T流水失败")
		return
	}
	if req.Side != "dividend" {
		_, _ = a.pool.Exec(r.Context(), `UPDATE t_trading_plans SET current_price=$1, updated_at=NOW() WHERE id=$2 AND uid=$3`,
			req.Price, planID, uid(r))
	}
	a.recomputeTPlan(r.Context(), planID)
	a.respondTPlan(w, r, planID)
}

func (a *App) updateTTrade(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "流水 ID 不正确")
		return
	}
	var req struct {
		TradeDate string   `json:"trade_date"`
		Side      string   `json:"side"`
		Price     float64  `json:"price"`
		Qty       int      `json:"qty"`
		Fee       *float64 `json:"fee"`
		Note      string   `json:"note"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if req.Side != "buy" && req.Side != "sell" && req.Side != "dividend" {
		fail(w, 400, 400, "交易方向不正确")
		return
	}
	if req.Price <= 0 || req.Qty <= 0 {
		fail(w, 400, 400, "请填写有效的价格和数量")
		return
	}
	var planID int64
	if err := a.pool.QueryRow(r.Context(), `SELECT plan_id FROM t_trading_trades WHERE id=$1 AND uid=$2`, id, uid(r)).Scan(&planID); err != nil {
		fail(w, 404, 404, "做T流水不存在")
		return
	}
	p, err := a.loadTPlan(r.Context(), uid(r), planID)
	if err != nil {
		fail(w, 404, 404, "做T计划不存在")
		return
	}
	fee, commission, stampDuty, transferFee := calcTTradeFee(p, req.Side, req.Price, req.Qty)
	if req.Fee != nil && *req.Fee >= 0 {
		fee = round2(*req.Fee)
		commission, stampDuty, transferFee = fee, 0, 0
	}
	tradeDate, err := parseTDate(req.TradeDate)
	if err != nil {
		fail(w, 400, 400, "成交日期格式不正确")
		return
	}
	_, err = a.pool.Exec(r.Context(), `UPDATE t_trading_trades SET trade_date=$1, side=$2, price=$3, qty=$4,
		fee=$5, commission=$6, stamp_duty=$7, transfer_fee=$8, note=$9
		WHERE id=$10 AND uid=$11`,
		tradeDate, req.Side, req.Price, req.Qty, fee, commission, stampDuty, transferFee, req.Note, id, uid(r))
	if err != nil {
		fail(w, 500, 500, "更新做T流水失败")
		return
	}
	a.recomputeTPlan(r.Context(), planID)
	a.respondTPlan(w, r, planID)
}

func (a *App) deleteTTrade(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "流水 ID 不正确")
		return
	}
	var req struct {
		Password string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if err := a.checkSecondPassword(r.Context(), uid(r), req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	var planID int64
	if err := a.pool.QueryRow(r.Context(), `SELECT plan_id FROM t_trading_trades WHERE id=$1 AND uid=$2`, id, uid(r)).Scan(&planID); err != nil {
		fail(w, 404, 404, "做T流水不存在")
		return
	}
	_, _ = a.pool.Exec(r.Context(), `DELETE FROM t_trading_trades WHERE id=$1 AND uid=$2`, id, uid(r))
	a.recomputeTPlan(r.Context(), planID)
	a.respondTPlan(w, r, planID)
}

// recomputeTPlan 重新计算该计划所有流水的已实现盈亏并写回。
func (a *App) recomputeTPlan(ctx context.Context, planID int64) {
	trades, err := a.loadTTrades(ctx, planID)
	if err != nil {
		return
	}
	var p tTradingPlan
	calcTPlan(&p, trades)
	for _, t := range trades {
		_, _ = a.pool.Exec(ctx, `UPDATE t_trading_trades SET realized_profit=$1 WHERE id=$2`, t.RealizedProfit, t.ID)
	}
}
