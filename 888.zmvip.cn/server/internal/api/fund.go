package api

import (
	"context"
	"fmt"
	"math"
	"net/http"
	"regexp"
	"sort"
	"strconv"
	"strings"
)

var leadingDigits = regexp.MustCompile(`^\d+`)

type transferRec struct {
	ID        int64
	Amount    float64
	Shares    float64
	Type      string
	Date      string
	ProductID string
}

type netRec struct {
	Date       string
	NetValue   float64
	TotalAsset float64
	TotalShr   float64
}

type assetRec struct {
	Date        string   `json:"date"`
	NetValue    float64  `json:"net_value"`
	Shares      float64  `json:"shares"`
	Principal   float64  `json:"principal"`
	TotalAsset  float64  `json:"total_asset"`
	DailyProfit *float64 `json:"daily_profit"`
	DailyRate   *float64 `json:"daily_rate"`
}

func round2(v float64) float64 {
	return math.Round(v*100) / 100
}

func productName(productID string) string {
	return leadingDigits.ReplaceAllString(productID, "")
}

func (a *App) loadTransferRecs(ctx context.Context, manager, investor int64, start, productID string) ([]transferRec, error) {
	sql := `SELECT id, amount::float8, shares::float8, transfer_type, transfer_date::text, product_id
		FROM transfers WHERE from_uid = $1 AND to_uid = $2 AND confirmed = 1 AND transfer_date >= $3`
	args := []any{manager, investor, start}
	if productID != "" {
		sql += " AND product_id = $4"
		args = append(args, productID)
	}
	sql += " ORDER BY transfer_date ASC, id ASC"
	rows, err := a.pool.Query(ctx, sql, args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []transferRec{}
	for rows.Next() {
		var t transferRec
		if err := rows.Scan(&t.ID, &t.Amount, &t.Shares, &t.Type, &t.Date, &t.ProductID); err != nil {
			return nil, err
		}
		out = append(out, t)
	}
	return out, rows.Err()
}

func (a *App) loadNetRecs(ctx context.Context, manager int64, start string) ([]netRec, error) {
	rows, err := a.pool.Query(ctx, `SELECT value_date::text, net_value::float8, total_asset::float8, total_shares::float8
		FROM net_values WHERE uid = $1 AND value_date >= $2 ORDER BY value_date ASC`, manager, start)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := []netRec{}
	for rows.Next() {
		var n netRec
		if err := rows.Scan(&n.Date, &n.NetValue, &n.TotalAsset, &n.TotalShr); err != nil {
			return nil, err
		}
		out = append(out, n)
	}
	return out, rows.Err()
}

func (a *App) productTypeRatio(ctx context.Context, productID string) (bool, float64) {
	if productID == "" {
		return true, 0.5
	}
	var productType string
	var ratio float64
	err := a.pool.QueryRow(ctx, `SELECT product_type, dividend_ratio::float8 FROM products WHERE name = $1 LIMIT 1`, productName(productID)).
		Scan(&productType, &ratio)
	if err != nil {
		return true, 0.5
	}
	if productType == "A" {
		return true, ratio / 100
	}
	return false, ratio / 100
}

func (a *App) profitSharingStart(ctx context.Context, manager, investor int64) (string, bool) {
	var start string
	err := a.pool.QueryRow(ctx, `SELECT start_date::text FROM profit_sharing
		WHERE manager_id = $1 AND investor_id = $2 AND status = 'active'
		ORDER BY start_date DESC LIMIT 1`, manager, investor).Scan(&start)
	if err != nil {
		return "", false
	}
	return start, true
}

func (a *App) getInvestorAssetRecords(ctx context.Context, manager, investor int64, start string, shareRatio float64, productID string) ([]assetRec, error) {
	transfers, err := a.loadTransferRecs(ctx, manager, investor, start, productID)
	if err != nil || len(transfers) == 0 {
		return nil, err
	}
	isA := true
	ratio := shareRatio
	if productID != "" {
		isA, ratio = a.productTypeRatio(ctx, productID)
	}
	netValues, err := a.loadNetRecs(ctx, manager, start)
	if err != nil {
		return nil, err
	}

	amountIn := map[string]float64{}
	amountOut := map[string]float64{}
	sharesIn := map[string]float64{}
	principalByDate := map[string]float64{}
	for _, t := range transfers {
		if t.Type == "in" {
			amountIn[t.Date] += t.Amount
			sharesIn[t.Date] += t.Shares
			principalByDate[t.Date] += t.Amount
		} else {
			amountOut[t.Date] += t.Amount
			principalByDate[t.Date] -= t.Amount
		}
	}

	if len(netValues) == 0 {
		var totalIn, totalOut, totalSharesIn float64
		for _, t := range transfers {
			if t.Type == "in" {
				totalIn += t.Amount
				totalSharesIn += t.Shares
			} else {
				totalOut += t.Amount
			}
		}
		principal := totalIn - totalOut
		return []assetRec{{
			Date:       transfers[len(transfers)-1].Date,
			NetValue:   1,
			Shares:     totalSharesIn,
			Principal:  principal,
			TotalAsset: principal,
		}}, nil
	}

	records := []assetRec{}
	havePrev := false
	prevTotal := 0.0
	prevShares := 0.0
	prevPrincipal := 0.0
	stopped := false
	for _, nv := range netValues {
		todayIn := amountIn[nv.Date]
		todayOut := amountOut[nv.Date]
		todaySharesIn := sharesIn[nv.Date]
		todayNetPrincipalIn := principalByDate[nv.Date]
		if todayIn > 0 {
			stopped = false
		}
		if stopped {
			continue
		}
		currentShares := prevShares
		currentPrincipal := prevPrincipal
		if todayIn > 0 || todayOut > 0 {
			net := todayIn - todayOut
			if net > 0 {
				currentShares = prevShares + todaySharesIn
				currentPrincipal = prevPrincipal + todayIn
			} else if net < 0 && prevTotal > 0 {
				r := 1 - todayOut/prevTotal
				currentShares = prevShares * r
				currentPrincipal = prevPrincipal * r
			}
		}
		fundTotal := currentShares * nv.NetValue
		var totalAsset float64
		if isA {
			investorProfit := (fundTotal - currentPrincipal) * ratio
			totalAsset = currentPrincipal + investorProfit
		} else {
			totalAsset = fundTotal * (1 - ratio)
		}
		rec := assetRec{
			Date:       nv.Date,
			NetValue:   nv.NetValue,
			Shares:     round2(currentShares),
			Principal:  round2(currentPrincipal),
			TotalAsset: totalAsset,
		}
		if havePrev {
			dailyProfit := totalAsset - prevTotal - todayNetPrincipalIn
			dailyRate := 0.0
			if prevTotal > 0 {
				dailyRate = math.Round(dailyProfit/prevTotal*10000) / 100
			}
			rec.DailyProfit = &dailyProfit
			rec.DailyRate = &dailyRate
		}
		records = append(records, rec)
		if round2(currentShares) <= 0 {
			stopped = true
		}
		havePrev = true
		prevTotal = totalAsset
		prevShares = currentShares
		prevPrincipal = currentPrincipal
	}
	for i, j := 0, len(records)-1; i < j; i, j = i+1, j-1 {
		records[i], records[j] = records[j], records[i]
	}
	return records, nil
}

type fundInvestorRecord struct {
	InvestorID   int64   `json:"investor_id"`
	ProductID    string  `json:"product_id"`
	InvestorName string  `json:"investor_name"`
	StartDate    string  `json:"start_date"`
	Shares       float64 `json:"shares"`
	Principal    float64 `json:"principal"`
	TotalAsset   float64 `json:"total_asset"`
	Profit       float64 `json:"profit"`
}

func (a *App) fundSummary(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)

	rows, err := a.pool.Query(ctx, `SELECT t.to_uid, t.product_id, COALESCE(mp.real_name, '')
		FROM transfers t LEFT JOIN member_profiles mp ON mp.uid = t.to_uid
		WHERE t.from_uid = $1 AND t.confirmed = 1 AND t.product_id <> ''
		GROUP BY t.to_uid, t.product_id, mp.real_name`, me)
	if err != nil {
		fail(w, 500, 500, "读取投资记录失败")
		return
	}
	investorRecords := []fundInvestorRecord{}
	for rows.Next() {
		var investorID int64
		var productID, investorName string
		if err := rows.Scan(&investorID, &productID, &investorName); err != nil {
			continue
		}
		start, okStart := a.profitSharingStart(ctx, me, investorID)
		if !okStart {
			continue
		}
		_, ratio := a.productTypeRatio(ctx, productID)
		assets, err := a.getInvestorAssetRecords(ctx, me, investorID, start, ratio, productID)
		if err != nil || len(assets) == 0 {
			continue
		}
		latest := assets[0]
		investorRecords = append(investorRecords, fundInvestorRecord{
			InvestorID:   investorID,
			ProductID:    productID,
			InvestorName: investorName,
			StartDate:    start,
			Shares:       latest.Shares,
			Principal:    latest.Principal,
			TotalAsset:   latest.TotalAsset,
			Profit:       latest.TotalAsset - latest.Principal,
		})
	}
	rows.Close()
	sort.SliceStable(investorRecords, func(i, j int) bool {
		si := investorRecords[i].InvestorID == me
		sj := investorRecords[j].InvestorID == me
		if si != sj {
			return si
		}
		if investorRecords[i].InvestorID != investorRecords[j].InvestorID {
			return investorRecords[i].InvestorID < investorRecords[j].InvestorID
		}
		return investorRecords[i].ProductID < investorRecords[j].ProductID
	})

	investors, _ := a.queryMaps(ctx, `SELECT ps.id, ps.investor_id, ps.start_date::text, COALESCE(ps.end_date::text, '') AS end_date,
		ps.status, ps.notes, COALESCE(mp.real_name, '') AS real_name
		FROM profit_sharing ps LEFT JOIN member_profiles mp ON mp.uid = ps.investor_id
		WHERE ps.manager_id = $1 ORDER BY ps.created_at DESC`, me)
	for _, inv := range investors {
		investorID, _ := toInt64(inv["investor_id"])
		start, _ := inv["start_date"].(string)
		var sharesIn, sharesOut float64
		_ = a.pool.QueryRow(ctx, `SELECT COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN shares ELSE 0 END), 0)::float8,
			COALESCE(SUM(CASE WHEN transfer_type = 'out' THEN shares ELSE 0 END), 0)::float8
			FROM transfers WHERE from_uid = $1 AND to_uid = $2 AND confirmed = 1 AND transfer_date >= $3`,
			me, investorID, start).Scan(&sharesIn, &sharesOut)
		inv["total_shares"] = sharesIn - sharesOut
		_ = a.pool.QueryRow(ctx, `SELECT transfer_date::text FROM transfers WHERE from_uid = $1 AND to_uid = $2
			AND confirmed = 1 ORDER BY transfer_date ASC LIMIT 1`, me, investorID).Scan(&start)
		inv["earliest_transfer_date"] = start
	}

	var netTotal float64
	_ = a.pool.QueryRow(ctx, `SELECT total_asset::float8 FROM net_values WHERE uid = $1 ORDER BY value_date DESC LIMIT 1`, me).Scan(&netTotal)
	activeRows, _ := a.pool.Query(ctx, `SELECT investor_id, start_date::text FROM profit_sharing WHERE manager_id = $1 AND status = 'active'`, me)
	investorTotal := 0.0
	for activeRows.Next() {
		var invID int64
		var start string
		if err := activeRows.Scan(&invID, &start); err != nil {
			continue
		}
		assets, err := a.getInvestorAssetRecords(ctx, me, invID, start, 0.5, "")
		if err == nil && len(assets) > 0 {
			investorTotal += assets[0].TotalAsset
		}
	}
	activeRows.Close()

	productRows, _ := a.pool.Query(ctx, `SELECT p.id, p.product_type, p.name, p.dividend_method, p.dividend_ratio::float8,
		p.status, p.remark, COALESCE(up.status, -1) AS user_status
		FROM products p LEFT JOIN user_products up ON up.product_id = p.id AND up.uid = $1
		ORDER BY p.product_type, p.sort_order, p.id`, me)
	products := []map[string]any{}
	for productRows.Next() {
		var id int64
		var productType, name, method, remark string
		var ratio float64
		var status, userStatus int
		if err := productRows.Scan(&id, &productType, &name, &method, &ratio, &status, &remark, &userStatus); err != nil {
			continue
		}
		enabled := userStatus == 1
		if userStatus == -1 {
			enabled = name == "AA" || name == "BB" || name == "A0"
		}
		canDisable := 1
		if name == "A0" {
			canDisable = 0
		}
		products = append(products, map[string]any{
			"id": id, "product_type": productType, "name": name, "display_name": fmt.Sprintf("%d%s", me, name),
			"dividend_method": method, "dividend_ratio": ratio, "status": status, "remark": remark,
			"user_status": enabled, "can_disable": canDisable,
		})
	}
	productRows.Close()

	page, size := pagination(r)
	q := r.URL.Query()
	where := "t.from_uid = $1 AND t.confirmed = 1"
	args := []any{me}
	addFilter := func(column, value string) {
		args = append(args, value)
		where += fmt.Sprintf(" AND %s = $%d", column, len(args))
	}
	if v := strings.TrimSpace(q.Get("date")); v != "" {
		addFilter("t.transfer_date", v)
	}
	if v := strings.TrimSpace(q.Get("product")); v != "" {
		addFilter("t.product_id", v)
	}
	if v := strings.TrimSpace(q.Get("investor")); v != "" {
		addFilter("t.to_uid", v)
	}
	if v := strings.TrimSpace(q.Get("type")); v != "" {
		addFilter("t.transfer_type", v)
	}
	list, _ := a.queryMaps(ctx, `SELECT t.id, t.from_uid, t.to_uid, t.amount::float8, t.transfer_type, t.transfer_date::text,
		t.price_per_share::float8, t.shares::float8, t.remaining_shares::float8, t.notes, t.product_id, t.product_name,
		t.confirmed, t.delete_requested, t.delete_requester_id, COALESCE(mp.real_name, '') AS investor_name
		FROM transfers t LEFT JOIN member_profiles mp ON mp.uid = t.to_uid
		WHERE `+where+` ORDER BY t.transfer_date DESC, t.id DESC LIMIT $`+strconv.Itoa(len(args)+1)+` OFFSET $`+strconv.Itoa(len(args)+2),
		append(args, size, (page-1)*size)...)
	var total int64
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM transfers t WHERE `+where, args...).Scan(&total)

	allProducts, _ := a.queryMaps(ctx, `SELECT DISTINCT product_id FROM transfers WHERE from_uid = $1 AND confirmed = 1
		AND product_id <> '' ORDER BY product_id`, me)
	allInvestors, _ := a.queryMaps(ctx, `SELECT DISTINCT t.to_uid AS id, COALESCE(mp.real_name, '') AS real_name
		FROM transfers t LEFT JOIN member_profiles mp ON mp.uid = t.to_uid
		WHERE t.from_uid = $1 AND t.confirmed = 1 ORDER BY mp.real_name`, me)
	pendingChanges, _ := a.queryMaps(ctx, `SELECT r.id, r.investor_rel_id, r.investor_id, r.old_start_date::text,
		r.new_start_date::text, r.old_notes, r.new_notes, r.status, r.created_at::text AS created_at,
		COALESCE(mp.real_name, '') AS investor_name
		FROM investor_change_requests r LEFT JOIN member_profiles mp ON mp.uid = r.investor_id
		WHERE r.manager_id = $1 AND r.status = 'pending' ORDER BY r.created_at DESC`, me)
	pendingTransfers, _ := a.queryMaps(ctx, `SELECT t.id, t.from_uid, t.to_uid, t.amount::float8, t.transfer_type,
		t.transfer_date::text, t.product_id, t.product_name, t.product_type, t.notes, t.confirmed,
		t.delete_requested, t.delete_requester_id,
		COALESCE(fromp.real_name, '') AS from_name, COALESCE(top.real_name, '') AS investor_name
		FROM transfers t LEFT JOIN member_profiles fromp ON fromp.uid = t.from_uid
		LEFT JOIN member_profiles top ON top.uid = t.to_uid
		WHERE t.from_uid = $1 AND (t.confirmed = 0 OR t.delete_requested = 1)
		ORDER BY t.transfer_date DESC, t.id DESC LIMIT 50`, me)
	var statsIn, statsOut, latestShares float64
	_ = a.pool.QueryRow(ctx, `SELECT
		COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN amount ELSE 0 END), 0)::float8,
		COALESCE(SUM(CASE WHEN transfer_type = 'out' THEN amount ELSE 0 END), 0)::float8
		FROM transfers WHERE from_uid = $1 AND confirmed = 1`, me).Scan(&statsIn, &statsOut)
	_ = a.pool.QueryRow(ctx, `SELECT total_shares::float8 FROM net_values WHERE uid = $1
		ORDER BY value_date DESC LIMIT 1`, me).Scan(&latestShares)

	ok(w, map[string]any{
		"investor_records":        investorRecords,
		"investors":               investors,
		"products":                products,
		"transfers":               list,
		"total":                   total,
		"page":                    page,
		"size":                    size,
		"all_products":            allProducts,
		"all_investors":           allInvestors,
		"pending_transfers":       pendingTransfers,
		"pending_change_requests": pendingChanges,
		"stats": map[string]any{
			"total_in":     round2(statsIn),
			"total_out":    round2(statsOut),
			"total_shares": round2(latestShares),
		},
		"dividends": map[string]any{
			"total_asset":     netTotal - investorTotal,
			"profit":          netTotal - investorTotal,
			"net_value_total": netTotal,
			"investor_total":  investorTotal,
		},
	})
}

type investRecord struct {
	ManagerID   int64   `json:"manager_id"`
	ProductID   string  `json:"product_id"`
	ManagerName string  `json:"manager_name"`
	StartDate   string  `json:"start_date"`
	Shares      float64 `json:"shares"`
	Principal   float64 `json:"principal"`
	TotalAsset  float64 `json:"total_asset"`
	Profit      float64 `json:"profit"`
	DailyProfit float64 `json:"daily_profit"`
}

func (a *App) investSummary(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)

	rows, err := a.pool.Query(ctx, `SELECT t.from_uid, t.product_id, COALESCE(mp.real_name, '')
		FROM transfers t LEFT JOIN member_profiles mp ON mp.uid = t.from_uid
		WHERE t.to_uid = $1 AND t.confirmed = 1 AND t.product_id <> ''
		GROUP BY t.from_uid, t.product_id, mp.real_name`, me)
	if err != nil {
		fail(w, 500, 500, "读取对外投资失败")
		return
	}
	investRecords := []investRecord{}
	totalAsset, totalPrincipal := 0.0, 0.0
	for rows.Next() {
		var managerID int64
		var productID, managerName string
		if err := rows.Scan(&managerID, &productID, &managerName); err != nil {
			continue
		}
		start, okStart := a.profitSharingStart(ctx, managerID, me)
		if !okStart {
			continue
		}
		_, ratio := a.productTypeRatio(ctx, productID)
		assets, err := a.getInvestorAssetRecords(ctx, managerID, me, start, ratio, productID)
		if err != nil || len(assets) == 0 {
			continue
		}
		latest := assets[0]
		dailyProfit := 0.0
		if len(assets) > 1 {
			dailyProfit = latest.TotalAsset - assets[1].TotalAsset
		}
		investRecords = append(investRecords, investRecord{
			ManagerID: managerID, ProductID: productID, ManagerName: managerName, StartDate: start,
			Shares: latest.Shares, Principal: latest.Principal, TotalAsset: latest.TotalAsset,
			Profit: latest.TotalAsset - latest.Principal, DailyProfit: dailyProfit,
		})
		totalAsset += latest.TotalAsset
		totalPrincipal += latest.Principal
	}
	rows.Close()
	sort.SliceStable(investRecords, func(i, j int) bool {
		si := investRecords[i].ManagerID == me
		sj := investRecords[j].ManagerID == me
		if si != sj {
			return si
		}
		if investRecords[i].ManagerID != investRecords[j].ManagerID {
			return investRecords[i].ManagerID < investRecords[j].ManagerID
		}
		return investRecords[i].ProductID < investRecords[j].ProductID
	})

	managers, _ := a.queryMaps(ctx, `SELECT t.from_uid AS manager_id, COALESCE(mp.real_name, '') AS real_name,
		MIN(t.transfer_date)::text AS start_date
		FROM transfers t LEFT JOIN member_profiles mp ON mp.uid = t.from_uid
		WHERE t.to_uid = $1 AND t.confirmed = 1
		GROUP BY t.from_uid, mp.real_name ORDER BY t.from_uid`, me)
	for _, m := range managers {
		managerID, _ := toInt64(m["manager_id"])
		start, _ := m["start_date"].(string)
		var amountIn, amountOut, sharesIn, sharesOut float64
		_ = a.pool.QueryRow(ctx, `SELECT
			COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN amount ELSE 0 END), 0)::float8,
			COALESCE(SUM(CASE WHEN transfer_type = 'out' THEN amount ELSE 0 END), 0)::float8,
			COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN shares ELSE 0 END), 0)::float8,
			COALESCE(SUM(CASE WHEN transfer_type = 'out' THEN shares ELSE 0 END), 0)::float8
			FROM transfers WHERE to_uid = $1 AND from_uid = $2 AND confirmed = 1 AND transfer_date >= $3`,
			me, managerID, start).Scan(&amountIn, &amountOut, &sharesIn, &sharesOut)
		m["principal"] = amountIn - amountOut
		m["shares"] = sharesIn - sharesOut
		if managerID == me {
			m["share_ratio"] = 100
		} else {
			m["share_ratio"] = 50
		}
		m["status"] = "active"
	}

	page, size := pagination(r)
	q := r.URL.Query()
	where := "t.to_uid = $1 AND t.confirmed = 1"
	args := []any{me}
	addFilter := func(column, value string) {
		args = append(args, value)
		where += fmt.Sprintf(" AND %s = $%d", column, len(args))
	}
	if v := strings.TrimSpace(q.Get("date")); v != "" {
		addFilter("t.transfer_date", v)
	}
	if v := strings.TrimSpace(q.Get("product")); v != "" {
		addFilter("t.product_id", v)
	}
	if v := strings.TrimSpace(q.Get("manager")); v != "" {
		addFilter("t.from_uid", v)
	}
	if v := strings.TrimSpace(q.Get("type")); v != "" {
		addFilter("t.transfer_type", v)
	}
	list, _ := a.queryMaps(ctx, `SELECT t.id, t.from_uid, t.to_uid, t.amount::float8, t.transfer_type, t.transfer_date::text,
		t.price_per_share::float8, t.shares::float8, t.remaining_shares::float8, t.notes, t.product_id, t.product_name,
		t.confirmed, COALESCE(mp.real_name, '') AS manager_name
		FROM transfers t LEFT JOIN member_profiles mp ON mp.uid = t.from_uid
		WHERE `+where+` ORDER BY t.transfer_date DESC, t.id DESC LIMIT $`+strconv.Itoa(len(args)+1)+` OFFSET $`+strconv.Itoa(len(args)+2),
		append(args, size, (page-1)*size)...)
	var total int64
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM transfers t WHERE `+where, args...).Scan(&total)

	allProducts, _ := a.queryMaps(ctx, `SELECT DISTINCT product_id FROM transfers WHERE to_uid = $1 AND confirmed = 1
		AND product_id <> '' ORDER BY product_id`, me)
	allManagers, _ := a.queryMaps(ctx, `SELECT DISTINCT t.from_uid AS id, COALESCE(mp.real_name, '') AS real_name
		FROM transfers t LEFT JOIN member_profiles mp ON mp.uid = t.from_uid
		WHERE t.to_uid = $1 AND t.confirmed = 1 ORDER BY mp.real_name`, me)
	pendingTransfers, _ := a.queryMaps(ctx, `SELECT t.id, t.from_uid, t.to_uid, t.amount::float8, t.transfer_type,
		t.transfer_date::text, t.product_id, t.product_name, t.product_type, t.notes, t.confirmed,
		t.delete_requested, t.delete_requester_id,
		COALESCE(fromp.real_name, '') AS manager_name, COALESCE(top.real_name, '') AS investor_name
		FROM transfers t LEFT JOIN member_profiles fromp ON fromp.uid = t.from_uid
		LEFT JOIN member_profiles top ON top.uid = t.to_uid
		WHERE t.to_uid = $1 AND (t.confirmed = 0 OR t.delete_requested = 1)
		ORDER BY t.transfer_date DESC, t.id DESC LIMIT 50`, me)
	pendingChanges, _ := a.queryMaps(ctx, `SELECT r.id, r.investor_rel_id, r.manager_id, r.old_start_date::text,
		r.new_start_date::text, r.old_notes, r.new_notes, r.status, r.created_at::text AS created_at,
		COALESCE(mp.real_name, '') AS manager_name
		FROM investor_change_requests r LEFT JOIN member_profiles mp ON mp.uid = r.manager_id
		WHERE r.investor_id = $1 AND r.status = 'pending' ORDER BY r.created_at DESC`, me)
	productList, _ := a.queryMaps(ctx, `SELECT id, product_type, name, dividend_method, dividend_ratio::float8, remark
		FROM products WHERE status = 1 ORDER BY sort_order, id`)

	totalDaily := 0.0
	for _, rec := range investRecords {
		totalDaily += rec.DailyProfit
	}
	ok(w, map[string]any{
		"invest_records":          investRecords,
		"managers":                managers,
		"transfers":               list,
		"total":                   total,
		"page":                    page,
		"size":                    size,
		"all_products":            allProducts,
		"all_managers":            allManagers,
		"pending_transfers":       pendingTransfers,
		"pending_change_requests": pendingChanges,
		"products":                productList,
		"totals": map[string]any{
			"total_asset":     totalAsset,
			"total_principal": totalPrincipal,
			"total_profit":    totalAsset - totalPrincipal,
			"daily_profit":    round2(totalDaily),
		},
	})
}

func toInt64(v any) (int64, bool) {
	switch n := v.(type) {
	case int64:
		return n, true
	case int32:
		return int64(n), true
	case int16:
		return int64(n), true
	case int8:
		return int64(n), true
	case int:
		return int64(n), true
	case uint64:
		return int64(n), true
	case uint32:
		return int64(n), true
	case uint16:
		return int64(n), true
	case uint8:
		return int64(n), true
	case float64:
		return int64(n), true
	case float32:
		return int64(n), true
	case string:
		x, err := strconv.ParseInt(n, 10, 64)
		return x, err == nil
	}
	return 0, false
}
