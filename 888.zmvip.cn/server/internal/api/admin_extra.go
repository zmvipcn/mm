package api

import (
	"encoding/json"
	"net/http"
	"strconv"
	"strings"
)

func (a *App) adminUsers(w http.ResponseWriter, r *http.Request) {
	page, size := pagination(r)
	keyword := strings.TrimSpace(r.URL.Query().Get("keyword"))
	args := []any{}
	where := "WHERE 1=1"
	if keyword != "" {
		args = append(args, "%"+keyword+"%")
		where += " AND (CAST(uid AS TEXT) LIKE $1 OR real_name LIKE $1)"
	}
	args = append(args, size, (page-1)*size)
	rows, err := a.queryMaps(r.Context(), `SELECT uid, real_name, push_group, status, created_at, updated_at
		FROM member_profiles `+where+` ORDER BY uid LIMIT $`+itoa(len(args)-1)+` OFFSET $`+itoa(len(args)), args...)
	if err != nil {
		fail(w, 500, 500, "读取用户失败")
		return
	}
	var total int64
	countArgs := args[:len(args)-2]
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM member_profiles `+where, countArgs...).Scan(&total)
	ok(w, map[string]any{"list": rows, "total": total, "page": page, "size": size})
}

func (a *App) adminUpdateUser(w http.ResponseWriter, r *http.Request) {
	userID, err := pathID(r, "uid")
	if err != nil {
		fail(w, 400, 400, "UID 不正确")
		return
	}
	var req struct {
		RealName  *string `json:"real_name"`
		PushGroup *string `json:"push_group"`
		Status    *int    `json:"status"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	_, err = a.pool.Exec(r.Context(), `UPDATE member_profiles SET
		real_name = COALESCE($2, real_name),
		push_group = COALESCE($3, push_group),
		status = COALESCE($4, status),
		updated_at = NOW() WHERE uid = $1`, userID, req.RealName, req.PushGroup, req.Status)
	if err != nil {
		fail(w, 500, 500, "更新用户失败")
		return
	}
	ok(w, map[string]any{"ok": true})
}

func (a *App) adminProducts(w http.ResponseWriter, r *http.Request) {
	rows, err := a.queryMaps(r.Context(), `SELECT id, product_type, name, dividend_method, dividend_ratio::float8,
		status, can_disable, remark, sort_order FROM products ORDER BY product_type, sort_order, id`)
	if err != nil {
		fail(w, 500, 500, "读取产品失败")
		return
	}
	ok(w, rows)
}

func (a *App) adminCreateProduct(w http.ResponseWriter, r *http.Request) {
	var req struct {
		ProductType    string  `json:"product_type"`
		Name           string  `json:"name"`
		DividendMethod string  `json:"dividend_method"`
		DividendRatio  float64 `json:"dividend_ratio"`
		Status         int     `json:"status"`
		CanDisable     int     `json:"can_disable"`
		Remark         string  `json:"remark"`
		SortOrder      int     `json:"sort_order"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	if req.Name == "" {
		fail(w, 400, 400, "请填写产品名称")
		return
	}
	if req.ProductType == "" {
		req.ProductType = "A"
	}
	if req.Status == 0 {
		req.Status = 1
	}
	if req.CanDisable == 0 {
		req.CanDisable = 1
	}
	var id int64
	err := a.pool.QueryRow(r.Context(), `INSERT INTO products
		(product_type, name, dividend_method, dividend_ratio, status, can_disable, remark, sort_order)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8) RETURNING id`,
		req.ProductType, req.Name, req.DividendMethod, req.DividendRatio, req.Status, req.CanDisable, req.Remark, req.SortOrder).Scan(&id)
	if err != nil {
		fail(w, 500, 500, "创建产品失败")
		return
	}
	ok(w, map[string]any{"id": id})
}

func (a *App) adminUpdateProduct(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "产品 ID 不正确")
		return
	}
	var req struct {
		ProductType    *string  `json:"product_type"`
		Name           *string  `json:"name"`
		DividendMethod *string  `json:"dividend_method"`
		DividendRatio  *float64 `json:"dividend_ratio"`
		Status         *int     `json:"status"`
		CanDisable     *int     `json:"can_disable"`
		Remark         *string  `json:"remark"`
		SortOrder      *int     `json:"sort_order"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	_, err = a.pool.Exec(r.Context(), `UPDATE products SET
		product_type = COALESCE($2, product_type),
		name = COALESCE($3, name),
		dividend_method = COALESCE($4, dividend_method),
		dividend_ratio = COALESCE($5, dividend_ratio),
		status = COALESCE($6, status),
		can_disable = COALESCE($7, can_disable),
		remark = COALESCE($8, remark),
		sort_order = COALESCE($9, sort_order),
		updated_at = NOW() WHERE id = $1`,
		id, req.ProductType, req.Name, req.DividendMethod, req.DividendRatio, req.Status, req.CanDisable, req.Remark, req.SortOrder)
	if err != nil {
		fail(w, 500, 500, "更新产品失败")
		return
	}
	ok(w, map[string]any{"ok": true})
}

func (a *App) adminIndices(w http.ResponseWriter, r *http.Request) {
	rows, err := a.queryMaps(r.Context(), `SELECT id, index_date::text, shanghai_index::float8, shanghai_change::float8,
		shenzhen_index::float8, shenzhen_change::float8, chinext_index::float8, chinext_change::float8,
		beijing_index::float8, beijing_change::float8
		FROM stock_indices ORDER BY index_date ASC`)
	if err != nil {
		fail(w, 500, 500, "读取指数失败")
		return
	}
	toFloat := func(row map[string]any, key string) float64 {
		switch v := row[key].(type) {
		case float64:
			return v
		case float32:
			return float64(v)
		case int64:
			return float64(v)
		case string:
			f, _ := strconv.ParseFloat(v, 64)
			return f
		}
		return 0
	}
	filtered := make([]map[string]any, 0, len(rows))
	var prev map[string]any
	for _, row := range rows {
		holiday := absFloat(toFloat(row, "shanghai_change")) <= 0.0001 &&
			absFloat(toFloat(row, "shenzhen_change")) <= 0.0001 &&
			absFloat(toFloat(row, "chinext_change")) <= 0.0001
		sameAsPrev := false
		if prev != nil {
			sameAsPrev = toFloat(row, "shanghai_index") == toFloat(prev, "shanghai_index") &&
				toFloat(row, "shenzhen_index") == toFloat(prev, "shenzhen_index") &&
				toFloat(row, "chinext_index") == toFloat(prev, "chinext_index")
		}
		if !holiday && !sameAsPrev {
			filtered = append(filtered, row)
			prev = row
		}
	}
	for i, j := 0, len(filtered)-1; i < j; i, j = i+1, j-1 {
		filtered[i], filtered[j] = filtered[j], filtered[i]
	}
	page, size := pagination(r)
	total := len(filtered)
	start := (page - 1) * size
	if start > total {
		start = total
	}
	end := start + size
	if end > total {
		end = total
	}
	ok(w, map[string]any{"list": filtered[start:end], "total": total, "page": page, "size": size})
}

func (a *App) adminSettings(w http.ResponseWriter, r *http.Request) {
	var raw string
	_ = a.pool.QueryRow(r.Context(), `SELECT value::text FROM app_settings WHERE key = 'site'`).Scan(&raw)
	settings := map[string]any{}
	if raw != "" {
		_ = json.Unmarshal([]byte(raw), &settings)
	}
	ok(w, settings)
}

func (a *App) adminSaveSettings(w http.ResponseWriter, r *http.Request) {
	var req struct {
		Settings map[string]any `json:"settings"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	if req.Settings == nil {
		fail(w, 400, 400, "设置内容不能为空")
		return
	}
	raw, _ := json.Marshal(req.Settings)
	_, err := a.pool.Exec(r.Context(), `INSERT INTO app_settings (key, value) VALUES ('site', $1::jsonb)
		ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = NOW()`, string(raw))
	if err != nil {
		fail(w, 500, 500, "保存设置失败")
		return
	}
	ok(w, map[string]any{"ok": true})
}

func (a *App) adminTradingNotes(w http.ResponseWriter, r *http.Request) {
	page, size := pagination(r)
	rows, err := a.queryMaps(r.Context(), `SELECT id, uid, stock_code, stock_name, title, content, tags, status, created_at, updated_at
		FROM trading_notes ORDER BY created_at DESC LIMIT $1 OFFSET $2`, size, (page-1)*size)
	if err != nil {
		fail(w, 500, 500, "读取交易笔记失败")
		return
	}
	var total int64
	_ = a.pool.QueryRow(r.Context(), `SELECT COUNT(*) FROM trading_notes`).Scan(&total)
	ok(w, map[string]any{"list": rows, "total": total, "page": page, "size": size})
}

func (a *App) adminSystemInfo(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	var users, assets, netValues, transfers, notes int64
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM member_profiles`).Scan(&users)
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM daily_assets`).Scan(&assets)
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM net_values`).Scan(&netValues)
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM transfers`).Scan(&transfers)
	_ = a.pool.QueryRow(ctx, `SELECT COUNT(*) FROM trading_notes`).Scan(&notes)
	var pgVersion string
	_ = a.pool.QueryRow(ctx, `SHOW server_version`).Scan(&pgVersion)
	ok(w, map[string]any{
		"users": users, "daily_assets": assets, "net_values": netValues,
		"transfers": transfers, "trading_notes": notes, "postgres_version": pgVersion,
	})
}

func itoa(v int) string {
	if v == 0 {
		return "0"
	}
	digits := []byte{}
	neg := v < 0
	if neg {
		v = -v
	}
	for v > 0 {
		digits = append([]byte{byte('0' + v%10)}, digits...)
		v /= 10
	}
	if neg {
		return "-" + string(digits)
	}
	return string(digits)
}
