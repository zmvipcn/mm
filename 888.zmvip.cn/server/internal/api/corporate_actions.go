package api

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"math"
	"net/http"
	"net/url"
	"regexp"
	"strconv"
	"strings"
	"time"
)

type corporateAction struct {
	ID            int64
	StockCode     string
	StockName     string
	ExDate        string
	RecordDate    string
	CashPerShare  float64
	BonusPerShare float64
	AllotPerShare float64
	AllotPrice    float64
}

// StartCorporateActionWorker 每交易日在配置的执行时间（默认次日 00:08）拉取上一交易日
// 的除权除息数据，自动对普通持仓与做T持仓进行现金分红入账与送转股。
func (a *App) StartCorporateActionWorker(ctx context.Context) {
	go func() {
		ticker := time.NewTicker(time.Minute)
		defer ticker.Stop()
		lastRun := ""
		for {
			select {
			case <-ctx.Done():
				return
			case <-ticker.C:
				job := a.loadScheduledJobs(ctx).CorporateAction
				if !job.Enabled {
					continue
				}
				now := time.Now().In(shanghaiLoc)
				if minutesOfDay(now) < hhmmMinutes(job.Time) {
					continue
				}
				runDate := now.Format("2006-01-02")
				if runDate == lastRun {
					continue
				}
				prev := a.previousTradingDate(ctx, runDate)
				if prev == "" {
					lastRun = runDate
					continue
				}
				a.applyCorporateActionsForDate(ctx, prev, runDate)
				lastRun = runDate
			}
		}
	}()
}

func (a *App) previousTradingDate(ctx context.Context, before string) string {
	var d string
	if err := a.pool.QueryRow(ctx, `SELECT COALESCE(MAX(index_date)::text, '') FROM stock_indices WHERE index_date < $1::date`, before).Scan(&d); err == nil {
		if d = strings.TrimSpace(d); d != "" {
			return d
		}
	}
	t, err := time.Parse("2006-01-02", before)
	if err != nil {
		return ""
	}
	return t.AddDate(0, 0, -1).Format("2006-01-02")
}

func (a *App) applyCorporateActionsForDate(ctx context.Context, exDate, applyDate string) {
	if err := a.fetchCorporateActions(ctx, exDate); err != nil {
		log.Printf("corporate actions fetch ex_date=%s: %v", exDate, err)
	}
	a.fetchRightsIssues(ctx, exDate)
	rows, err := a.pool.Query(ctx, `SELECT id, stock_code, stock_name, ex_date::text,
		COALESCE(record_date::text, ''), cash_per_share::float8, bonus_per_share::float8,
		allot_per_share::float8, allot_price::float8
		FROM corporate_actions
		WHERE ex_date = $1::date AND (cash_per_share > 0 OR bonus_per_share > 0 OR allot_per_share > 0)`, exDate)
	if err != nil {
		log.Printf("corporate actions load ex_date=%s: %v", exDate, err)
		return
	}
	list := make([]corporateAction, 0, 16)
	for rows.Next() {
		var act corporateAction
		if rows.Scan(&act.ID, &act.StockCode, &act.StockName, &act.ExDate, &act.RecordDate,
			&act.CashPerShare, &act.BonusPerShare, &act.AllotPerShare, &act.AllotPrice) == nil {
			list = append(list, act)
		}
	}
	rows.Close()
	applied := 0
	for _, act := range list {
		applied += a.applyCorporateActionToHoldings(ctx, act, applyDate)
		applied += a.applyCorporateActionToTPlans(ctx, act, applyDate)
	}
	log.Printf("corporate actions applied ex_date=%s effective=%s actions=%d applies=%d", exDate, applyDate, len(list), applied)
}

func (a *App) fetchCorporateActions(ctx context.Context, exDate string) error {
	client := &http.Client{Timeout: 20 * time.Second}
	page := 1
	total := 0
	for {
		q := url.Values{}
		q.Set("reportName", "RPT_SHAREBONUS_DET")
		q.Set("columns", "SECURITY_CODE,SECURITY_NAME_ABBR,EX_DIVIDEND_DATE,EQUITY_RECORD_DATE,PRETAX_BONUS_RMB,BONUS_IT_RATIO")
		q.Set("filter", fmt.Sprintf("(EX_DIVIDEND_DATE='%s')", exDate))
		q.Set("pageNumber", fmt.Sprintf("%d", page))
		q.Set("pageSize", "500")
		q.Set("sortColumns", "SECURITY_CODE")
		q.Set("sortTypes", "1")
		endpoint := "https://datacenter-web.eastmoney.com/api/data/v1/get?" + q.Encode()
		req, err := http.NewRequestWithContext(ctx, http.MethodGet, endpoint, nil)
		if err != nil {
			return err
		}
		req.Header.Set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
		resp, err := client.Do(req)
		if err != nil {
			return err
		}
		body, _ := io.ReadAll(resp.Body)
		resp.Body.Close()
		if resp.StatusCode != http.StatusOK {
			return fmt.Errorf("eastmoney status %d", resp.StatusCode)
		}
		var payload struct {
			Result *struct {
				Pages int `json:"pages"`
				Data  []struct {
					Code       string   `json:"SECURITY_CODE"`
					Name       string   `json:"SECURITY_NAME_ABBR"`
					ExDate     string   `json:"EX_DIVIDEND_DATE"`
					RecordDate string   `json:"EQUITY_RECORD_DATE"`
					Pretax10   *float64 `json:"PRETAX_BONUS_RMB"`
					BonusIT10  *float64 `json:"BONUS_IT_RATIO"`
				} `json:"data"`
			} `json:"result"`
		}
		if err := json.Unmarshal(body, &payload); err != nil {
			return err
		}
		if payload.Result == nil || len(payload.Result.Data) == 0 {
			break
		}
		for _, row := range payload.Result.Data {
			code := strings.ToUpper(strings.TrimSpace(row.Code))
			ex := firstDate(row.ExDate)
			if code == "" || ex == "" {
				continue
			}
			cash := 0.0
			if row.Pretax10 != nil {
				cash = *row.Pretax10 / 10.0
			}
			bonus := 0.0
			if row.BonusIT10 != nil {
				bonus = *row.BonusIT10 / 10.0
			}
			if cash <= 0 && bonus <= 0 {
				continue
			}
			record := firstDate(row.RecordDate)
			if _, err := a.pool.Exec(ctx, `INSERT INTO corporate_actions
				(stock_code, stock_name, ex_date, record_date, cash_per_share, bonus_per_share)
				VALUES ($1,$2,$3::date,NULLIF($4,'')::date,$5,$6)
				ON CONFLICT (stock_code, ex_date) DO UPDATE SET
					stock_name = EXCLUDED.stock_name,
					record_date = EXCLUDED.record_date,
					cash_per_share = EXCLUDED.cash_per_share,
					bonus_per_share = EXCLUDED.bonus_per_share`,
				code, strings.TrimSpace(row.Name), ex, record, cash, bonus); err != nil {
				log.Printf("corporate action upsert %s %s: %v", code, ex, err)
				continue
			}
			total++
		}
		if page >= payload.Result.Pages {
			break
		}
		page++
	}
	log.Printf("corporate actions fetched ex_date=%s rows=%d", exDate, total)
	return nil
}

var rightsRatioRe = regexp.MustCompile(`每\s*10\s*股(?:配|售)\s*([0-9]+(?:\.[0-9]+)?)\s*股`)

func eastmoneyF10Code(code string) string {
	code = strings.ToUpper(strings.TrimSpace(code))
	if code == "" {
		return code
	}
	if strings.HasPrefix(code, "SH") || strings.HasPrefix(code, "SZ") || strings.HasPrefix(code, "BJ") {
		return code
	}
	digits := code
	if len(digits) > 6 {
		digits = digits[len(digits)-6:]
	}
	if len(digits) < 6 {
		return digits
	}
	switch digits[0] {
	case '6', '5', '9':
		return "SH" + digits
	case '0', '1', '2', '3':
		return "SZ" + digits
	case '4', '8':
		return "BJ" + digits
	}
	return "SH" + digits
}

func (a *App) fetchRightsIssues(ctx context.Context, exDate string) {
	codeRows, err := a.pool.Query(ctx, `SELECT DISTINCT UPPER(TRIM(stock_code)) FROM user_stocks
		WHERE is_watchlist = 0 AND stock_code <> ''
		UNION
		SELECT DISTINCT UPPER(TRIM(stock_code)) FROM t_trading_plans
		WHERE status = 1 AND stock_code <> ''`)
	if err != nil {
		log.Printf("rights issues codes: %v", err)
		return
	}
	codes := make([]string, 0, 16)
	for codeRows.Next() {
		var c string
		if codeRows.Scan(&c) == nil && strings.TrimSpace(c) != "" {
			codes = append(codes, c)
		}
	}
	codeRows.Close()
	if len(codes) == 0 {
		return
	}
	client := &http.Client{Timeout: 15 * time.Second}
	total := 0
	for _, code := range codes {
		endpoint := "https://emweb.securities.eastmoney.com/PC_HSF10/BonusFinancing/PageAjax?code=" + url.QueryEscape(eastmoneyF10Code(code))
		req, err := http.NewRequestWithContext(ctx, http.MethodGet, endpoint, nil)
		if err != nil {
			continue
		}
		req.Header.Set("Referer", "https://emweb.securities.eastmoney.com/")
		req.Header.Set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
		resp, err := client.Do(req)
		if err != nil {
			continue
		}
		body, _ := io.ReadAll(resp.Body)
		resp.Body.Close()
		if resp.StatusCode != http.StatusOK {
			continue
		}
		var payload struct {
			Pgmx []struct {
				Code       string   `json:"SECURITY_CODE"`
				Name       string   `json:"SECURITY_NAME_ABBR"`
				RecordDate string   `json:"EQUITY_RECORD_DATE"`
				ExDate     string   `json:"EX_DIVIDEND_DATEE"`
				IssuePrice *float64 `json:"ISSUE_PRICE"`
				Explain    string   `json:"EVENT_EXPLAIN"`
			} `json:"pgmx"`
		}
		if json.Unmarshal(body, &payload) != nil {
			continue
		}
		for _, row := range payload.Pgmx {
			ex := firstDate(row.ExDate)
			if ex != exDate {
				continue
			}
			m := rightsRatioRe.FindStringSubmatch(strings.ReplaceAll(row.Explain, " ", ""))
			if len(m) != 2 {
				continue
			}
			perTen, err := strconv.ParseFloat(m[1], 64)
			if err != nil || perTen <= 0 {
				continue
			}
			ratio := perTen / 10.0
			price := 0.0
			if row.IssuePrice != nil {
				price = *row.IssuePrice
			}
			stockCode := strings.ToUpper(strings.TrimSpace(row.Code))
			if stockCode == "" {
				stockCode = code
			}
			record := firstDate(row.RecordDate)
			if _, err := a.pool.Exec(ctx, `INSERT INTO corporate_actions
				(stock_code, stock_name, ex_date, record_date, cash_per_share, bonus_per_share, allot_per_share, allot_price)
				VALUES ($1,$2,$3::date,NULLIF($4,'')::date,0,0,$5,$6)
				ON CONFLICT (stock_code, ex_date) DO UPDATE SET
					allot_per_share = EXCLUDED.allot_per_share,
					allot_price = EXCLUDED.allot_price,
					record_date = COALESCE(corporate_actions.record_date, EXCLUDED.record_date),
					stock_name = CASE WHEN corporate_actions.stock_name = '' THEN EXCLUDED.stock_name ELSE corporate_actions.stock_name END`,
				stockCode, strings.TrimSpace(row.Name), ex, record, ratio, price); err != nil {
				log.Printf("rights issue upsert %s %s: %v", stockCode, ex, err)
				continue
			}
			total++
		}
	}
	log.Printf("rights issues fetched ex_date=%s rows=%d", exDate, total)
}

func (a *App) applyCorporateActionToHoldings(ctx context.Context, act corporateAction, applyDate string) int {
	rows, err := a.pool.Query(ctx, `SELECT uid, total_shares::float8 FROM user_stocks
		WHERE UPPER(TRIM(stock_code)) = $1 AND is_watchlist = 0 AND total_shares > 0`, act.StockCode)
	if err != nil {
		log.Printf("corporate action holdings %s: %v", act.StockCode, err)
		return 0
	}
	type holding struct {
		uid    int64
		shares float64
	}
	list := make([]holding, 0, 8)
	for rows.Next() {
		var h holding
		if rows.Scan(&h.uid, &h.shares) == nil {
			list = append(list, h)
		}
	}
	rows.Close()

	applied := 0
	for _, h := range list {
		var exists bool
		_ = a.pool.QueryRow(ctx, `SELECT EXISTS(SELECT 1 FROM corporate_action_applies
			WHERE uid=$1 AND stock_code=$2 AND ex_date=$3::date AND scope='holding' AND plan_id=0)`,
			h.uid, act.StockCode, act.ExDate).Scan(&exists)
		if exists {
			continue
		}
		start := a.holdingStartFromTransactions(ctx, h.uid, act.StockCode)
		gross := round2(act.CashPerShare * h.shares)
		bonusShares := math.Floor(act.BonusPerShare*h.shares + 1e-6)
		allotShares := math.Floor(act.AllotPerShare*h.shares + 1e-6)
		parts := make([]string, 0, 3)

		if gross > 0 {
			note := fmt.Sprintf("自动分红除权 除权日%s 每股派息%.4f元 税前%.2f元(红利税卖出时补扣)", act.ExDate, act.CashPerShare, gross)
			if _, err := a.pool.Exec(ctx, `INSERT INTO transactions
				(uid, stock_code, stock_name, trade_type, trade_date, trade_price, shares, commission, stamp_duty, transfer_fee, total_amount, notes)
				VALUES ($1,$2,$3,'dividend',$4::date,$5,$6,0,0,0,$7,$8)`,
				h.uid, act.StockCode, act.StockName, applyDate, act.CashPerShare, h.shares, gross, note); err != nil {
				log.Printf("corporate action dividend uid=%d %s: %v", h.uid, act.StockCode, err)
			}
			if _, err := a.pool.Exec(ctx, `INSERT INTO dividend_tax_records
				(uid, stock_code, ex_date, scope, plan_id, shares, cash_per_share, gross, hold_start)
				VALUES ($1,$2,$3::date,'holding',0,$4,$5,$6,NULLIF($7,'')::date)
				ON CONFLICT DO NOTHING`,
				h.uid, act.StockCode, act.ExDate, h.shares, act.CashPerShare, gross, start); err != nil {
				log.Printf("corporate action tax record uid=%d %s: %v", h.uid, act.StockCode, err)
			}
			parts = append(parts, fmt.Sprintf("现金分红 ¥%.2f", gross))
		}
		if bonusShares > 0 {
			note := fmt.Sprintf("自动送转股 除权日%s 每股送转%.4f股 新增%.0f股", act.ExDate, act.BonusPerShare, bonusShares)
			if _, err := a.pool.Exec(ctx, `INSERT INTO transactions
				(uid, stock_code, stock_name, trade_type, trade_date, trade_price, shares, commission, stamp_duty, transfer_fee, total_amount, notes)
				VALUES ($1,$2,$3,'bonus',$4::date,0,$5,0,0,0,0,$6)`,
				h.uid, act.StockCode, act.StockName, applyDate, bonusShares, note); err != nil {
				log.Printf("corporate action bonus uid=%d %s: %v", h.uid, act.StockCode, err)
			}
			if _, err := a.pool.Exec(ctx, `UPDATE user_stocks SET
				total_shares = total_shares + $3::numeric,
				avg_cost = CASE WHEN total_shares + $3::numeric > 0
					THEN ROUND(total_cost / (total_shares + $3::numeric), 4) ELSE 0 END,
				updated_at = NOW()
				WHERE uid=$1 AND UPPER(TRIM(stock_code))=$2 AND is_watchlist=0`,
				h.uid, act.StockCode, bonusShares); err != nil {
				log.Printf("corporate action bonus update uid=%d %s: %v", h.uid, act.StockCode, err)
			}
			parts = append(parts, fmt.Sprintf("送转 %.0f 股", bonusShares))
		}
		if allotShares > 0 {
			parts = append(parts, fmt.Sprintf("配股 %.0f 股 @¥%.2f（需在券商缴款认购）", allotShares, act.AllotPrice))
		}
		if _, err := a.pool.Exec(ctx, `INSERT INTO corporate_action_applies
			(uid, stock_code, ex_date, scope, plan_id, shares, cash_gross, tax, cash_net, bonus_shares)
			VALUES ($1,$2,$3::date,'holding',0,$4,$5,$6,$7,$8)
			ON CONFLICT DO NOTHING`,
			h.uid, act.StockCode, act.ExDate, h.shares, gross, 0, gross, bonusShares); err == nil {
			applied++
		}
		if len(parts) > 0 {
			title := "分红除权：" + act.StockName + "(" + act.StockCode + ")"
			if gross <= 0 && bonusShares <= 0 && allotShares > 0 {
				title = "配股提醒：" + act.StockName + "(" + act.StockCode + ")"
			}
			a.insertNotification(ctx, h.uid, title,
				fmt.Sprintf("除权日%s\n%s", act.ExDate, strings.Join(parts, "；")))
		}
	}
	return applied
}

func (a *App) applyCorporateActionToTPlans(ctx context.Context, act corporateAction, applyDate string) int {
	rows, err := a.pool.Query(ctx, `SELECT id, uid FROM t_trading_plans
		WHERE UPPER(TRIM(stock_code)) = $1 AND status = 1`, act.StockCode)
	if err != nil {
		log.Printf("corporate action plans %s: %v", act.StockCode, err)
		return 0
	}
	type planRef struct {
		id  int64
		uid int64
	}
	list := make([]planRef, 0, 8)
	for rows.Next() {
		var p planRef
		if rows.Scan(&p.id, &p.uid) == nil {
			list = append(list, p)
		}
	}
	rows.Close()

	applied := 0
	for _, p := range list {
		var exists bool
		_ = a.pool.QueryRow(ctx, `SELECT EXISTS(SELECT 1 FROM corporate_action_applies
			WHERE uid=$1 AND stock_code=$2 AND ex_date=$3::date AND scope='tplan' AND plan_id=$4)`,
			p.uid, act.StockCode, act.ExDate, p.id).Scan(&exists)
		if exists {
			continue
		}
		position := a.tPlanPosition(ctx, p.id)
		if position <= 0 {
			continue
		}
		start := a.holdingStartFromTTrades(ctx, p.id)
		gross := round2(act.CashPerShare * float64(position))
		bonusShares := int(math.Floor(act.BonusPerShare*float64(position) + 1e-6))
		allotShares := int(math.Floor(act.AllotPerShare*float64(position) + 1e-6))
		parts := make([]string, 0, 3)

		if gross > 0 {
			note := fmt.Sprintf("自动分红除权 除权日%s 每股派息%.4f元 税前%.2f元(红利税卖出时补扣)", act.ExDate, act.CashPerShare, gross)
			if _, err := a.pool.Exec(ctx, `INSERT INTO t_trading_trades
				(plan_id, uid, trade_date, side, price, qty, fee, realized_profit, note)
				VALUES ($1,$2,$3::date,'dividend',$4,$5,0,0,$6)`,
				p.id, p.uid, applyDate, act.CashPerShare, position, note); err != nil {
				log.Printf("corporate action tplan dividend plan=%d: %v", p.id, err)
			}
			if _, err := a.pool.Exec(ctx, `INSERT INTO dividend_tax_records
				(uid, stock_code, ex_date, scope, plan_id, shares, cash_per_share, gross, hold_start)
				VALUES ($1,$2,$3::date,'tplan',$4,$5,$6,$7,NULLIF($8,'')::date)
				ON CONFLICT DO NOTHING`,
				p.uid, act.StockCode, act.ExDate, p.id, position, act.CashPerShare, gross, start); err != nil {
				log.Printf("corporate action tplan tax record plan=%d: %v", p.id, err)
			}
			parts = append(parts, fmt.Sprintf("现金分红 ¥%.2f", gross))
		}
		if bonusShares > 0 {
			note := fmt.Sprintf("自动送转股 除权日%s 每股送转%.4f股 新增%d股", act.ExDate, act.BonusPerShare, bonusShares)
			if _, err := a.pool.Exec(ctx, `INSERT INTO t_trading_trades
				(plan_id, uid, trade_date, side, price, qty, fee, realized_profit, note)
				VALUES ($1,$2,$3::date,'bonus',0,$4,0,0,$5)`,
				p.id, p.uid, applyDate, bonusShares, note); err != nil {
				log.Printf("corporate action tplan bonus plan=%d: %v", p.id, err)
			}
			parts = append(parts, fmt.Sprintf("送转 %d 股", bonusShares))
		}
		if allotShares > 0 {
			parts = append(parts, fmt.Sprintf("配股 %d 股 @¥%.2f（需在券商缴款认购）", allotShares, act.AllotPrice))
		}
		a.recomputeTPlan(ctx, p.id)
		if _, err := a.pool.Exec(ctx, `INSERT INTO corporate_action_applies
			(uid, stock_code, ex_date, scope, plan_id, shares, cash_gross, tax, cash_net, bonus_shares)
			VALUES ($1,$2,$3::date,'tplan',$4,$5,$6,$7,$8,$9)
			ON CONFLICT DO NOTHING`,
			p.uid, act.StockCode, act.ExDate, p.id, position, gross, 0, gross, bonusShares); err == nil {
			applied++
		}
		if len(parts) > 0 {
			title := "分红除权：" + act.StockName + "(" + act.StockCode + ")"
			if gross <= 0 && bonusShares <= 0 && allotShares > 0 {
				title = "配股提醒：" + act.StockName + "(" + act.StockCode + ")"
			}
			a.insertNotification(ctx, p.uid, title,
				fmt.Sprintf("除权日%s（做T）\n%s", act.ExDate, strings.Join(parts, "；")))
		}
	}
	return applied
}

func (a *App) tPlanPosition(ctx context.Context, planID int64) int {
	var pos int
	_ = a.pool.QueryRow(ctx, `SELECT COALESCE(SUM(CASE
		WHEN side IN ('buy','bonus') THEN qty
		WHEN side = 'sell' THEN -qty ELSE 0 END), 0)
		FROM t_trading_trades WHERE plan_id = $1`, planID).Scan(&pos)
	return pos
}

func (a *App) holdingStartFromTransactions(ctx context.Context, uid int64, code string) string {
	rows, err := a.pool.Query(ctx, `SELECT trade_date::text, trade_type, shares::float8
		FROM transactions WHERE uid = $1 AND UPPER(TRIM(stock_code)) = $2
		AND trade_type IN ('buy','sell','bonus')
		ORDER BY trade_date ASC, id ASC`, uid, code)
	if err != nil {
		return ""
	}
	defer rows.Close()
	type lot struct {
		date string
		qty  float64
	}
	lots := make([]lot, 0, 16)
	for rows.Next() {
		var date, typ string
		var qty float64
		if rows.Scan(&date, &typ, &qty) != nil {
			continue
		}
		switch typ {
		case "buy", "bonus":
			if qty > 0 {
				lots = append(lots, lot{date: date, qty: qty})
			}
		case "sell":
			consume := qty
			for consume > 0 && len(lots) > 0 {
				if lots[0].qty <= consume {
					consume -= lots[0].qty
					lots = lots[1:]
				} else {
					lots[0].qty -= consume
					consume = 0
				}
			}
		}
	}
	if len(lots) > 0 {
		return lots[0].date
	}
	return ""
}

func (a *App) holdingStartFromTTrades(ctx context.Context, planID int64) string {
	rows, err := a.pool.Query(ctx, `SELECT trade_date::text, side, qty
		FROM t_trading_trades WHERE plan_id = $1 ORDER BY trade_date ASC, id ASC`, planID)
	if err != nil {
		return ""
	}
	defer rows.Close()
	type lot struct {
		date string
		qty  float64
	}
	lots := make([]lot, 0, 16)
	for rows.Next() {
		var date, side string
		var qty float64
		if rows.Scan(&date, &side, &qty) != nil {
			continue
		}
		switch side {
		case "buy", "bonus":
			if qty > 0 {
				lots = append(lots, lot{date: date, qty: qty})
			}
		case "sell":
			consume := qty
			for consume > 0 && len(lots) > 0 {
				if lots[0].qty <= consume {
					consume -= lots[0].qty
					lots = lots[1:]
				} else {
					lots[0].qty -= consume
					consume = 0
				}
			}
		}
	}
	if len(lots) > 0 {
		return lots[0].date
	}
	return ""
}

// dividendTaxRate A股红利税差别化：持股≤1个月20%，1个月~1年10%，超过1年免征。
// 无法确定持有时长的按 10% 处理。
func dividendTaxRate(recordDate, startDate string) float64 {
	if strings.TrimSpace(recordDate) == "" || strings.TrimSpace(startDate) == "" {
		return 0.10
	}
	r, err1 := time.Parse("2006-01-02", recordDate)
	s, err2 := time.Parse("2006-01-02", startDate)
	if err1 != nil || err2 != nil {
		return 0.10
	}
	days := int(r.Sub(s).Hours() / 24)
	if days < 0 {
		days = 0
	}
	if days <= 30 {
		return 0.20
	}
	if days <= 365 {
		return 0.10
	}
	return 0
}

func (a *App) insertNotification(ctx context.Context, uid int64, title, content string) {
	if strings.TrimSpace(title) == "" {
		return
	}
	if _, err := a.pool.Exec(ctx, `INSERT INTO notifications (uid, type, title, content)
		VALUES ($1,'corporate',$2,$3)`, uid, title, content); err != nil {
		log.Printf("corporate action notification uid=%d: %v", uid, err)
	}
}

// settleDividendTaxOnSell 在卖出时按持股期限对已领取的分红补扣红利税
// （持股≤1个月20%，1个月~1年10%，>1年免征），返回应补扣税额。
func (a *App) settleDividendTaxOnSell(ctx context.Context, u int64, code, scope string, planID int64, soldQty float64, sellDate string) float64 {
	if soldQty <= 0 {
		return 0
	}
	code = strings.ToUpper(strings.TrimSpace(code))
	rows, err := a.pool.Query(ctx, `SELECT id, (shares - taxed_shares)::float8, cash_per_share::float8,
		COALESCE(hold_start::text, '')
		FROM dividend_tax_records
		WHERE uid = $1 AND UPPER(TRIM(stock_code)) = $2 AND scope = $3 AND plan_id = $4
		AND shares > taxed_shares
		ORDER BY ex_date ASC, id ASC`, u, code, scope, planID)
	if err != nil {
		return 0
	}
	type rec struct {
		id        int64
		avail     float64
		perShare  float64
		holdStart string
	}
	list := make([]rec, 0, 8)
	for rows.Next() {
		var r rec
		if rows.Scan(&r.id, &r.avail, &r.perShare, &r.holdStart) == nil {
			list = append(list, r)
		}
	}
	rows.Close()

	remaining := soldQty
	total := 0.0
	for _, r := range list {
		if remaining <= 0 {
			break
		}
		apply := math.Min(r.avail, remaining)
		if apply <= 0 {
			continue
		}
		rate := dividendTaxRate(sellDate, r.holdStart)
		t := round2(apply * r.perShare * rate)
		if _, err := a.pool.Exec(ctx, `UPDATE dividend_tax_records
			SET taxed_shares = taxed_shares + $2, tax_paid = tax_paid + $3 WHERE id = $1`, r.id, apply, t); err != nil {
			log.Printf("dividend tax settle id=%d: %v", r.id, err)
			continue
		}
		total += t
		remaining -= apply
	}
	return round2(total)
}

func firstDate(s string) string {
	s = strings.TrimSpace(s)
	if len(s) >= 10 {
		return s[:10]
	}
	return ""
}
