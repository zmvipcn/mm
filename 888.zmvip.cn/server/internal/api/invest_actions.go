package api

import (
	"context"
	"fmt"
	"net/http"
	"sort"
	"strings"
)

func (a *App) friendList(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)
	keyword := strings.ToLower(strings.TrimSpace(r.URL.Query().Get("keyword")))
	includeSelf := strings.TrimSpace(r.URL.Query().Get("include_self")) == "1"
	friends, err := a.mm.Friends(ctx, me)
	if err != nil {
		fail(w, http.StatusBadGateway, 502, err.Error())
		return
	}
	uids := make([]int64, 0, len(friends))
	for _, f := range friends {
		uids = append(uids, f.UID)
	}
	names := map[int64]string{}
	if len(uids) > 0 {
		rows, _ := a.queryMaps(ctx, `SELECT uid, real_name FROM member_profiles WHERE uid = ANY($1)`, uids)
		for _, row := range rows {
			if id, ok := toInt64(row["uid"]); ok {
				if name, _ := row["real_name"].(string); strings.TrimSpace(name) != "" {
					names[id] = strings.TrimSpace(name)
				}
			}
		}
	}
	rows := make([]map[string]any, 0, len(friends)+1)
	for _, f := range friends {
		name := names[f.UID]
		if name == "" {
			name = strings.TrimSpace(f.Remark)
		}
		if name == "" {
			name = strings.TrimSpace(f.Nickname)
		}
		if name == "" {
			name = strings.TrimSpace(f.Username)
		}
		if name == "" {
			name = fmt.Sprintf("ID:%d", f.UID)
		}
		rows = append(rows, map[string]any{"id": f.UID, "uid": f.UID, "real_name": name})
	}
	if includeSelf {
		selfName := a.realName(ctx, me)
		rows = append(rows, map[string]any{"id": me, "uid": me, "real_name": selfName})
	}
	sort.Slice(rows, func(i, j int) bool {
		idI, _ := toInt64(rows[i]["uid"])
		idJ, _ := toInt64(rows[j]["uid"])
		return idI < idJ
	})
	if keyword != "" {
		filtered := make([]map[string]any, 0, len(rows))
		for _, row := range rows {
			name, _ := row["real_name"].(string)
			id, _ := toInt64(row["uid"])
			idText := fmt.Sprintf("%d", id)
			if strings.Contains(strings.ToLower(name), keyword) || strings.Contains(idText, keyword) {
				filtered = append(filtered, row)
			}
		}
		rows = filtered
	}
	ok(w, rows)
}

func (a *App) managerProducts(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)
	managerID, valid := toInt64(strings.TrimSpace(r.URL.Query().Get("manager_id")))
	if !valid || managerID <= 0 {
		fail(w, 400, 400, "请选择基金经理")
		return
	}
	transferType := strings.TrimSpace(r.URL.Query().Get("transfer_type"))
	if managerID == me {
		ok(w, []map[string]any{{
			"product_id": fmt.Sprintf("%dA0", managerID), "product_name": fmt.Sprintf("%dA0", managerID),
			"display_name": fmt.Sprintf("%dA0", managerID), "product_type": "A", "name": "A0",
			"dividend_method": "", "dividend_ratio": 100, "user_status": 1,
		}})
		return
	}
	invested, _ := a.queryMaps(ctx, `SELECT DISTINCT product_id FROM transfers
		WHERE from_uid = $1 AND to_uid = $2 AND confirmed = 1 AND transfer_type = 'in' AND product_id <> ''`, managerID, me)
	investedSet := map[string]bool{}
	for _, row := range invested {
		if pid, _ := row["product_id"].(string); pid != "" {
			investedSet[pid] = true
		}
	}
	products, _ := a.queryMaps(ctx, `SELECT id, product_type, name, dividend_method, dividend_ratio::float8, remark
		FROM products WHERE status = 1 ORDER BY product_type, sort_order, id`)
	statusRows, _ := a.queryMaps(ctx, `SELECT product_id, status FROM user_products WHERE uid = $1`, managerID)
	statusMap := map[int64]int{}
	for _, row := range statusRows {
		pid, _ := toInt64(row["product_id"])
		st, _ := toInt64(row["status"])
		statusMap[pid] = int(st)
	}
	defaults := map[string]bool{"AA": true, "BB": true, "A0": true}
	out := []map[string]any{}
	for _, p := range products {
		pid, _ := toInt64(p["id"])
		name, _ := p["name"].(string)
		display := fmt.Sprintf("%d%s", managerID, name)
		status := 0
		if st, found := statusMap[pid]; found {
			status = st
		} else if defaults[name] {
			status = 1
		}
		if transferType == "in" {
			if status != 1 || name == "A0" {
				continue
			}
		} else if !investedSet[display] {
			continue
		}
		p["product_id"] = display
		p["product_name"] = display
		p["display_name"] = display
		p["user_status"] = status
		out = append(out, p)
	}
	ok(w, out)
}

func (a *App) assetSnapshot(ctx context.Context, managerID, investorID int64, productID, date string) (float64, float64, float64, string) {
	start := ""
	if productID != "" {
		_ = a.pool.QueryRow(ctx, `SELECT transfer_date::text FROM transfers WHERE from_uid = $1 AND to_uid = $2
			AND confirmed = 1 AND product_id = $3 ORDER BY transfer_date ASC LIMIT 1`, managerID, investorID, productID).Scan(&start)
	} else {
		_ = a.pool.QueryRow(ctx, `SELECT transfer_date::text FROM transfers WHERE from_uid = $1 AND to_uid = $2
			AND confirmed = 1 ORDER BY transfer_date ASC LIMIT 1`, managerID, investorID).Scan(&start)
	}
	if start == "" {
		start, _ = a.profitSharingStart(ctx, managerID, investorID)
	}
	if start == "" {
		return 0, 0, 0, ""
	}
	var amountIn, amountOut, sharesIn, sharesOut float64
	args := []any{managerID, investorID, start}
	filter := ""
	if productID != "" {
		args = append(args, productID)
		filter = " AND product_id = $4"
	}
	_ = a.pool.QueryRow(ctx, `SELECT
		COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN amount ELSE 0 END), 0)::float8,
		COALESCE(SUM(CASE WHEN transfer_type = 'out' THEN amount ELSE 0 END), 0)::float8,
		COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN shares ELSE 0 END), 0)::float8,
		COALESCE(SUM(CASE WHEN transfer_type = 'out' THEN shares ELSE 0 END), 0)::float8
		FROM transfers WHERE from_uid = $1 AND to_uid = $2 AND confirmed = 1 AND transfer_date >= $3`+filter,
		args...).Scan(&amountIn, &amountOut, &sharesIn, &sharesOut)
	principal := amountIn - amountOut
	totalShares := sharesIn - sharesOut
	_, ratio := a.productTypeRatio(ctx, productID)
	records, err := a.getInvestorAssetRecords(ctx, managerID, investorID, start, ratio, productID)
	if err != nil || len(records) == 0 {
		return 0, principal, totalShares, ""
	}
	if date == "" {
		date = records[0].Date
	}
	totalAsset := 0.0
	prevDate := ""
	for _, rec := range records {
		if rec.Date < date {
			totalAsset = rec.TotalAsset
			prevDate = rec.Date
			break
		}
	}
	if totalAsset == 0 {
		for _, rec := range records {
			if rec.Date == date {
				totalAsset = rec.TotalAsset
				prevDate = rec.Date
				break
			}
		}
	}
	if totalAsset == 0 {
		totalAsset = records[0].TotalAsset
		prevDate = records[0].Date
	}
	return totalAsset, principal, totalShares, prevDate
}

func (a *App) myFundAsset(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)
	managerID, valid := toInt64(strings.TrimSpace(r.URL.Query().Get("id")))
	if !valid || managerID <= 0 {
		ok(w, map[string]any{"total_asset": 0, "principal": 0, "shares": 0, "previous_date": nil})
		return
	}
	productID := strings.TrimSpace(r.URL.Query().Get("product_id"))
	date := strings.TrimSpace(r.URL.Query().Get("date"))
	totalAsset, principal, shares, prev := a.assetSnapshot(ctx, managerID, me, productID, date)
	ok(w, map[string]any{"total_asset": round2(totalAsset), "principal": round2(principal), "shares": round2(shares), "previous_date": prev})
}

func (a *App) investorAsset(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	me := uid(r)
	investorID, valid := toInt64(strings.TrimSpace(r.URL.Query().Get("id")))
	if !valid || investorID <= 0 {
		ok(w, map[string]any{"total_asset": 0, "previous_date": nil})
		return
	}
	date := strings.TrimSpace(r.URL.Query().Get("date"))
	totalAsset, _, _, prev := a.assetSnapshot(ctx, me, investorID, "", date)
	ok(w, map[string]any{"total_asset": round2(totalAsset), "previous_date": prev})
}

func (a *App) cancelInvestTransfer(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "转账记录 ID 不正确")
		return
	}
	var req struct {
		Password string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	me := uid(r)
	var confirmed int
	var toUID int64
	if err := a.pool.QueryRow(r.Context(), `SELECT confirmed, to_uid FROM transfers WHERE id = $1`, id).Scan(&confirmed, &toUID); err != nil {
		fail(w, 404, 404, "转账记录不存在")
		return
	}
	if toUID != me {
		fail(w, 403, 403, "您没有权限撤销此申请")
		return
	}
	if confirmed == 1 {
		fail(w, 400, 400, "该记录已确认，无法撤销")
		return
	}
	if err := a.checkSecondPassword(r.Context(), me, req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	if _, err := a.pool.Exec(r.Context(), `DELETE FROM transfers WHERE id = $1`, id); err != nil {
		fail(w, 500, 500, "撤销申请失败")
		return
	}
	ok(w, map[string]any{"success": true, "message": "已撤销申请！"})
}

func (a *App) investChangeRequest(w http.ResponseWriter, r *http.Request, confirm bool) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "请求 ID 不正确")
		return
	}
	var req struct {
		Password string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	me := uid(r)
	if err := a.checkSecondPassword(r.Context(), me, req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	row, err := a.queryOne(r.Context(), `SELECT id, investor_rel_id, manager_id, new_start_date::text, new_notes
		FROM investor_change_requests WHERE id = $1 AND investor_id = $2 AND status = 'pending'`, id, me)
	if err != nil {
		fail(w, 404, 404, "未找到待确认的修改请求")
		return
	}
	status := "rejected"
	message := "修改请求已拒绝！"
	if confirm {
		relID, _ := toInt64(row["investor_rel_id"])
		newStart, _ := row["new_start_date"].(string)
		newNotes, _ := row["new_notes"].(string)
		t, valid := parseDate(newStart)
		if !valid {
			fail(w, 400, 400, "修改日期格式不正确")
			return
		}
		if _, err := a.pool.Exec(r.Context(), `UPDATE profit_sharing SET start_date = $2, notes = $3, updated_at = NOW() WHERE id = $1`,
			relID, t, newNotes); err != nil {
			fail(w, 500, 500, "确认修改请求失败")
			return
		}
		status = "confirmed"
		message = "修改请求已确认！"
	}
	if _, err := a.pool.Exec(r.Context(), `UPDATE investor_change_requests SET status = $2 WHERE id = $1`, id, status); err != nil {
		fail(w, 500, 500, "处理修改请求失败")
		return
	}
	managerID, _ := toInt64(row["manager_id"])
	title := "投资人信息修改被拒绝"
	if confirm {
		title = "投资人信息修改已确认"
	}
	a.fundNotify(r.Context(), managerID, "investor_change", title,
		"【"+a.realName(r.Context(), me)+"】"+strings.TrimSuffix(message, "！"), "/transfers")
	ok(w, map[string]any{"success": true, "message": message})
}

func (a *App) confirmInvestChangeRequest(w http.ResponseWriter, r *http.Request) {
	a.investChangeRequest(w, r, true)
}

func (a *App) rejectInvestChangeRequest(w http.ResponseWriter, r *http.Request) {
	a.investChangeRequest(w, r, false)
}
