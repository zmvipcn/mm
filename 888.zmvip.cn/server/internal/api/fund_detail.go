package api

import (
	"context"
	"fmt"
	"net/http"
	"strings"
	"time"
)

func (a *App) netChartSeries(ctx context.Context, owner int64) ([]map[string]any, []map[string]any) {
	rows, err := a.queryMaps(ctx, `SELECT value_date::text AS date, net_value::float8 AS value
		FROM net_values WHERE uid = $1 ORDER BY value_date ASC LIMIT 2000`, owner)
	if err != nil {
		return []map[string]any{}, []map[string]any{}
	}
	netSeries := make([]map[string]any, 0, len(rows))
	returnSeries := make([]map[string]any, 0, len(rows))
	base := 0.0
	for _, row := range rows {
		date, _ := row["date"].(string)
		value, _ := row["value"].(float64)
		netSeries = append(netSeries, map[string]any{"date": date, "value": value})
		if base == 0 && value > 0 {
			base = value
		}
		rate := 0.0
		if base > 0 {
			rate = round2((value/base - 1) * 100)
		}
		returnSeries = append(returnSeries, map[string]any{"date": date, "value": rate})
	}
	return netSeries, returnSeries
}

func (a *App) productInfo(ctx context.Context, productID string) map[string]any {
	name := productName(productID)
	productType, ratio, method, remark := "A", 0.0, "", ""
	_ = a.pool.QueryRow(ctx, `SELECT product_type, dividend_ratio::float8, dividend_method, remark
		FROM products WHERE name = $1 LIMIT 1`, name).Scan(&productType, &ratio, &method, &remark)
	return map[string]any{
		"product_id": productID, "product_name": name, "product_type": productType,
		"dividend_ratio": ratio, "dividend_method": method, "remark": remark,
	}
}

func (a *App) fundInvestorDetail(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)
	investorID, validID := toInt64(strings.TrimSpace(r.URL.Query().Get("investor_id")))
	if !validID || investorID <= 0 {
		fail(w, 400, 400, "投资人 ID 不正确")
		return
	}
	productID := strings.TrimSpace(r.URL.Query().Get("product_id"))
	start, found := a.profitSharingStart(ctx, me, investorID)
	if !found {
		fail(w, 404, 404, "未找到该投资人关系")
		return
	}
	_, ratio := a.productTypeRatio(ctx, productID)
	assets, err := a.getInvestorAssetRecords(ctx, me, investorID, start, ratio, productID)
	if err != nil {
		fail(w, 500, 500, "读取投资人资产失败")
		return
	}
	transfers, _ := a.queryMaps(ctx, `SELECT id, transfer_date::text, transfer_type, amount::float8, shares::float8,
		remaining_shares::float8, price_per_share::float8, notes, confirmed
		FROM transfers WHERE from_uid = $1 AND to_uid = $2 AND product_id = $3
		ORDER BY transfer_date ASC, id ASC`, me, investorID, productID)
	netSeries, returnSeries := a.netChartSeries(ctx, me)
	latestNet := 0.0
	_ = a.pool.QueryRow(ctx, `SELECT net_value::float8 FROM net_values WHERE uid = $1 ORDER BY value_date DESC LIMIT 1`, me).Scan(&latestNet)
	ok(w, map[string]any{
		"investor_id":   investorID,
		"investor_name": a.realName(ctx, investorID),
		"start_date":    start,
		"product":       a.productInfo(ctx, productID),
		"net_value":     latestNet,
		"assets":        assets,
		"transfers":     transfers,
		"net_series":    netSeries,
		"return_series": returnSeries,
	})
}

func (a *App) investDetail(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)
	managerID, validID := toInt64(strings.TrimSpace(r.URL.Query().Get("manager_id")))
	if !validID || managerID <= 0 {
		fail(w, 400, 400, "基金经理 ID 不正确")
		return
	}
	productID := strings.TrimSpace(r.URL.Query().Get("product_id"))
	start, found := a.profitSharingStart(ctx, managerID, me)
	if !found {
		fail(w, 404, 404, "未找到该基金关系")
		return
	}
	_, ratio := a.productTypeRatio(ctx, productID)
	assets, err := a.getInvestorAssetRecords(ctx, managerID, me, start, ratio, productID)
	if err != nil {
		fail(w, 500, 500, "读取投资资产失败")
		return
	}
	transfers, _ := a.queryMaps(ctx, `SELECT id, transfer_date::text, transfer_type, amount::float8, shares::float8,
		remaining_shares::float8, price_per_share::float8, notes, confirmed
		FROM transfers WHERE from_uid = $1 AND to_uid = $2 AND product_id = $3
		ORDER BY transfer_date ASC, id ASC`, managerID, me, productID)
	netSeries, returnSeries := a.netChartSeries(ctx, managerID)
	latestNet := 0.0
	_ = a.pool.QueryRow(ctx, `SELECT net_value::float8 FROM net_values WHERE uid = $1 ORDER BY value_date DESC LIMIT 1`, managerID).Scan(&latestNet)
	ok(w, map[string]any{
		"manager_id":    managerID,
		"manager_name":  a.realName(ctx, managerID),
		"start_date":    start,
		"product":       a.productInfo(ctx, productID),
		"net_value":     latestNet,
		"assets":        assets,
		"transfers":     transfers,
		"net_series":    netSeries,
		"return_series": returnSeries,
	})
}

func (a *App) fundAddRequest(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)
	var req struct {
		ManagerID    int64   `json:"manager_id"`
		ProductID    string  `json:"product_id"`
		TransferType string  `json:"transfer_type"`
		Amount       float64 `json:"amount"`
		TransferDate string  `json:"transfer_date"`
		Notes        string  `json:"notes"`
		Password     string  `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if req.TransferType == "" {
		req.TransferType = "in"
	}
	if req.TransferType != "in" && req.TransferType != "out" {
		fail(w, 400, 400, "请选择类型")
		return
	}
	if req.ManagerID <= 0 {
		fail(w, 400, 400, "请选择基金经理")
		return
	}
	if req.Amount <= 0 {
		fail(w, 400, 400, "金额必须大于 0")
		return
	}
	productID := strings.TrimSpace(req.ProductID)
	if productID == "" {
		fail(w, 400, 400, "请选择产品")
		return
	}
	date := strings.TrimSpace(req.TransferDate)
	if date == "" {
		date = time.Now().In(shanghaiLoc).Format("2006-01-02")
	}
	if _, valid := parseDate(date); !valid {
		fail(w, 400, 400, "记录日期格式不正确")
		return
	}
	var trading bool
	_ = a.pool.QueryRow(ctx, `SELECT EXISTS(SELECT 1 FROM stock_indices WHERE index_date = $1)`, date).Scan(&trading)
	if !trading {
		fail(w, 400, 400, "非交易日不可申请添加记录")
		return
	}
	if err := a.checkSecondPassword(ctx, me, req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	if req.TransferType == "out" {
		var active bool
		_ = a.pool.QueryRow(ctx, `SELECT EXISTS(SELECT 1 FROM profit_sharing WHERE manager_id = $1
			AND investor_id = $2 AND status = 'active')`, req.ManagerID, me).Scan(&active)
		if !active {
			fail(w, 400, 400, "您与该基金经理不存在活跃的投资关系")
			return
		}
	}
	name := productName(productID)
	var productExists bool
	_ = a.pool.QueryRow(ctx, `SELECT EXISTS(SELECT 1 FROM products WHERE name = $1 AND status = 1)`, name).Scan(&productExists)
	if !productExists {
		fail(w, 400, 400, "产品不存在或已停用")
		return
	}
	info := a.productInfo(ctx, productID)
	var price float64
	if err := a.pool.QueryRow(ctx, `SELECT net_value::float8 FROM net_values
		WHERE uid = $1 AND value_date <= $2 ORDER BY value_date DESC LIMIT 1`, req.ManagerID, date).Scan(&price); err != nil || price <= 0 {
		price = 1
	}
	shares := req.Amount / price
	var prevShares float64
	_ = a.pool.QueryRow(ctx, `SELECT total_shares::float8 FROM net_values WHERE uid = $1
		ORDER BY value_date DESC LIMIT 1`, req.ManagerID).Scan(&prevShares)
	remaining := prevShares + shares
	if req.TransferType == "out" {
		remaining = prevShares - shares
	}
	isSelf := req.ManagerID == me
	confirmed := 0
	var confirmedAt any
	if isSelf {
		confirmed = 1
		confirmedAt = time.Now().In(shanghaiLoc)
	}
	var id int64
	err := a.pool.QueryRow(ctx, `INSERT INTO transfers
		(from_uid, to_uid, amount, transfer_type, transfer_date, price_per_share, shares, remaining_shares,
		 notes, product_id, product_name, product_type, confirmed, confirmed_by_from, confirmed_by_to, confirmed_at)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,0,0,$14) RETURNING id`,
		req.ManagerID, me, req.Amount, req.TransferType, date, price, shares, remaining,
		strings.TrimSpace(req.Notes), productID, info["product_name"], info["product_type"],
		confirmed, confirmedAt).Scan(&id)
	if err != nil {
		fail(w, 500, 500, "提交添加记录申请失败")
		return
	}
	if isSelf && req.TransferType == "in" {
		var relID int64
		var status string
		err := a.pool.QueryRow(ctx, `SELECT id, status FROM profit_sharing
			WHERE manager_id = $1 AND investor_id = $2`, req.ManagerID, me).Scan(&relID, &status)
		if err != nil {
			_, _ = a.pool.Exec(ctx, `INSERT INTO profit_sharing (manager_id, investor_id, start_date, status, notes)
				VALUES ($1, $2, $3, 'active', '资金转入自动添加')`, req.ManagerID, me, date)
		} else if status != "active" {
			_, _ = a.pool.Exec(ctx, `UPDATE profit_sharing SET status = 'active', start_date = $2, updated_at = NOW()
				WHERE id = $1`, relID, date)
		}
	}
	if isSelf {
		a.generateNetValues(ctx, req.ManagerID)
		a.recomputeAvailableCash(ctx, req.ManagerID, date)
		ok(w, map[string]any{"id": id, "success": true, "message": "资金记录添加成功！"})
		return
	}
	a.fundNotify(ctx, req.ManagerID, "transfer_request", "新的资金记录申请",
		"【"+a.realName(ctx, me)+"】申请添加投资记录 ¥"+moneyText(req.Amount, 2)+"（"+productID+"）", "/transfers")
	ok(w, map[string]any{"id": id, "success": true, "message": "资金记录申请已提交，等待基金经理确认！"})
}

func (a *App) investOptions(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)
	managers, _ := a.queryMaps(ctx, `SELECT DISTINCT t.from_uid AS id, COALESCE(mp.real_name, '') AS real_name,
		MIN(t.transfer_date)::text AS start_date
		FROM transfers t LEFT JOIN member_profiles mp ON mp.uid = t.from_uid
		WHERE t.to_uid = $1 AND t.confirmed = 1 GROUP BY t.from_uid, mp.real_name ORDER BY t.from_uid`, me)
	if len(managers) == 0 {
		managers, _ = a.queryMaps(ctx, `SELECT mp.uid AS id, COALESCE(mp.real_name, '') AS real_name, '' AS start_date
			FROM member_profiles mp WHERE mp.uid <> $1 ORDER BY mp.uid LIMIT 50`, me)
	}
	products, _ := a.queryMaps(ctx, `SELECT id, product_type, name, dividend_method, dividend_ratio::float8, remark
		FROM products WHERE status = 1 ORDER BY sort_order, id`)
	ok(w, map[string]any{"managers": managers, "products": products})
}

func (a *App) assetReturnChart(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)
	now := time.Now().In(shanghaiLoc)
	period := strings.TrimSpace(r.URL.Query().Get("period"))
	start := now.Format("2006-01") + "-01"
	end := now.Format("2006-01-02")
	switch period {
	case "last_month":
		first := time.Date(now.Year(), now.Month()-1, 1, 0, 0, 0, 0, shanghaiLoc)
		start = first.Format("2006-01-02")
		end = first.AddDate(0, 1, -1).Format("2006-01-02")
	case "this_year":
		start = fmt.Sprintf("%d-01-01", now.Year())
	case "all":
		_ = a.pool.QueryRow(ctx, `SELECT MIN(asset_date)::text FROM daily_assets WHERE uid = $1`, me).Scan(&start)
		if start == "" {
			start = fmt.Sprintf("%d-01-01", now.Year())
		}
	case "custom":
		if v := strings.TrimSpace(r.URL.Query().Get("start_date")); v != "" {
			start = v
		}
		if v := strings.TrimSpace(r.URL.Query().Get("end_date")); v != "" {
			end = v
		}
	}
	if start == "" || start > end {
		start = fmt.Sprintf("%d-01-01", now.Year())
	}

	baseNet := 0.0
	_ = a.pool.QueryRow(ctx, `SELECT net_value::float8 FROM net_values WHERE uid = $1 AND value_date < $2
		ORDER BY value_date DESC LIMIT 1`, me, start).Scan(&baseNet)
	if baseNet <= 0 {
		_ = a.pool.QueryRow(ctx, `SELECT net_value::float8 FROM net_values WHERE uid = $1 AND value_date >= $2
			ORDER BY value_date ASC LIMIT 1`, me, start).Scan(&baseNet)
	}
	baseIndex := 0.0
	_ = a.pool.QueryRow(ctx, `SELECT shanghai_index::float8 FROM stock_indices WHERE index_date < $1
		ORDER BY index_date DESC LIMIT 1`, start).Scan(&baseIndex)
	if baseIndex <= 0 {
		_ = a.pool.QueryRow(ctx, `SELECT shanghai_index::float8 FROM stock_indices WHERE index_date >= $1
			ORDER BY index_date ASC LIMIT 1`, start).Scan(&baseIndex)
	}

	tradingDays, _ := a.queryMaps(ctx, `SELECT index_date::text AS date, shanghai_index::float8 AS value
		FROM stock_indices WHERE index_date >= $1 AND index_date <= $2 ORDER BY index_date ASC`, start, end)
	netRows, _ := a.queryMaps(ctx, `SELECT value_date::text AS date, net_value::float8 AS value
		FROM net_values WHERE uid = $1 AND value_date >= $2 AND value_date <= $3 ORDER BY value_date ASC`, me, start, end)
	netMap := map[string]float64{}
	for _, row := range netRows {
		date, _ := row["date"].(string)
		value, _ := row["value"].(float64)
		netMap[date] = value
	}
	indexMap := map[string]float64{}
	for _, row := range tradingDays {
		date, _ := row["date"].(string)
		value, _ := row["value"].(float64)
		indexMap[date] = value
	}
	dates := []string{}
	myReturns := []float64{}
	shReturns := []float64{}
	myDaily := []float64{}
	shDaily := []float64{}
	prevNet := baseNet
	prevIndex := baseIndex
	haveBase := false
	if baseNet > 0 && (baseIndex > 0 || baseNet == 1) {
		dates = append(dates, start)
		myReturns = append(myReturns, 0)
		shReturns = append(shReturns, 0)
		myDaily = append(myDaily, 0)
		shDaily = append(shDaily, 0)
		haveBase = true
	}
	lastMy := 0.0
	lastSh := 0.0
	for _, row := range tradingDays {
		date, _ := row["date"].(string)
		if haveBase && date == start {
			continue
		}
		dates = append(dates, date)
		if value, exists := netMap[date]; exists && baseNet > 0 {
			lastMy = round2((value/baseNet - 1) * 100)
			myReturns = append(myReturns, lastMy)
			if prevNet > 0 {
				myDaily = append(myDaily, round2((value/prevNet-1)*100))
			} else {
				myDaily = append(myDaily, 0)
			}
			prevNet = value
		} else {
			myReturns = append(myReturns, lastMy)
			myDaily = append(myDaily, 0)
		}
		if value, exists := indexMap[date]; exists && baseIndex > 0 {
			lastSh = round2((value/baseIndex - 1) * 100)
			shReturns = append(shReturns, lastSh)
			if prevIndex > 0 {
				shDaily = append(shDaily, round2((value/prevIndex-1)*100))
			} else {
				shDaily = append(shDaily, 0)
			}
			prevIndex = value
		} else {
			shReturns = append(shReturns, lastSh)
			shDaily = append(shDaily, 0)
		}
	}
	latestDailyRate := 0.0
	_ = a.pool.QueryRow(ctx, `SELECT daily_rate::float8 FROM daily_assets WHERE uid = $1
		ORDER BY asset_date DESC LIMIT 1`, me).Scan(&latestDailyRate)
	ok(w, map[string]any{
		"dates": dates, "my_returns": myReturns, "shanghai_returns": shReturns,
		"my_daily_returns": myDaily, "shanghai_daily_returns": shDaily,
		"my_cumulative_return": lastMy, "shanghai_cumulative_return": lastSh,
		"my_daily_return": round2(latestDailyRate), "shanghai_daily_return": lastOf(shDaily),
		"outperform": round2(lastMy - lastSh), "start_date": start, "end_date": end,
	})
}

func lastOf(values []float64) float64 {
	if len(values) == 0 {
		return 0
	}
	return values[len(values)-1]
}

func (a *App) netTransferStats(w http.ResponseWriter, r *http.Request) {
	me := uid(r)
	page, size := pagination(r)
	rows, _ := a.queryMaps(r.Context(), `SELECT transfer_date::text,
		COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN amount ELSE 0 END), 0)::float8 AS total_in,
		COALESCE(SUM(CASE WHEN transfer_type = 'out' THEN amount ELSE 0 END), 0)::float8 AS total_out,
		COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN amount ELSE -amount END), 0)::float8 AS net_amount
		FROM transfers WHERE from_uid = $1 AND confirmed = 1
		GROUP BY transfer_date ORDER BY transfer_date DESC LIMIT $2 OFFSET $3`,
		me, size, (page-1)*size)
	var total int64
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(DISTINCT transfer_date) FROM transfers WHERE from_uid = $1 AND confirmed = 1`, me).Scan(&total)
	ok(w, map[string]any{"list": rows, "total": total, "page": page, "size": size})
}
