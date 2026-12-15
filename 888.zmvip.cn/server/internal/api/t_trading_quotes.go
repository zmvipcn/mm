package api

import (
	"context"
	"strings"
	"time"
)

func (a *App) refreshTPlanQuotes(ctx context.Context, userID int64) {
	query := `SELECT DISTINCT stock_code FROM t_trading_plans WHERE status = 1 AND stock_code <> ''`
	args := []any{}
	if userID > 0 {
		query += ` AND uid = $1`
		args = append(args, userID)
	}
	rows, err := a.pool.Query(ctx, query, args...)
	if err != nil {
		return
	}
	defer rows.Close()
	codeByKey := map[string]string{}
	keys := make([]string, 0, 8)
	seen := map[string]bool{}
	for rows.Next() {
		var code string
		if err := rows.Scan(&code); err != nil {
			continue
		}
		market, digits := normalizeStockCode(code)
		if digits == "" {
			continue
		}
		key := strings.ToLower(market + digits)
		codeByKey[code] = key
		if !seen[key] {
			seen[key] = true
			keys = append(keys, key)
		}
	}
	if len(keys) == 0 {
		return
	}
	fetchCtx, cancel := context.WithTimeout(ctx, 4*time.Second)
	defer cancel()
	quotes := fetchTencentStockQuotes(fetchCtx, keys)
	for code, key := range codeByKey {
		quote, ok := quotes[key]
		if !ok || quote.Current <= 0 {
			continue
		}
		if userID > 0 {
			_, _ = a.pool.Exec(ctx, `UPDATE t_trading_plans SET current_price = $1
				WHERE status = 1 AND uid = $2 AND stock_code = $3`, round2(quote.Current), userID, code)
		} else {
			_, _ = a.pool.Exec(ctx, `UPDATE t_trading_plans SET current_price = $1
				WHERE status = 1 AND stock_code = $2`, round2(quote.Current), code)
		}
	}
}
