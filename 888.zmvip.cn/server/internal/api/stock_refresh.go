package api

import (
	"context"
	"log"
	"strings"
	"time"
)

// refreshHoldingQuotes 拉取持仓股票实时行情，回填 stocks 与 user_stocks 的股票名称。
func (a *App) refreshHoldingQuotes(ctx context.Context, userID int64) {
	query := `SELECT DISTINCT stock_code FROM user_stocks WHERE stock_code <> ''`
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
		a.upsertStockQuote(ctx, code, quote.Name, quote.Current, quote.PrevClose, quote.Change)
		if userID > 0 {
			_, _ = a.pool.Exec(ctx, `UPDATE user_stocks SET stock_name = $1, updated_at = NOW()
				WHERE uid = $2 AND stock_code = $3 AND ($1 <> '' AND (stock_name = '' OR stock_name <> $1))`,
				strings.TrimSpace(quote.Name), userID, code)
		}
	}
}

func (a *App) upsertStockQuote(ctx context.Context, code, name string, current, prevClose, change float64) {
	code = strings.TrimSpace(code)
	if code == "" {
		return
	}
	_, err := a.pool.Exec(ctx, `INSERT INTO stocks
		(stock_code, stock_name, current_price, prev_close, change_percent, last_update)
		VALUES ($1,$2,$3,$4,$5,NOW())
		ON CONFLICT (stock_code) DO UPDATE SET
			stock_name = CASE WHEN EXCLUDED.stock_name <> '' THEN EXCLUDED.stock_name ELSE stocks.stock_name END,
			current_price = CASE WHEN EXCLUDED.current_price > 0 THEN EXCLUDED.current_price ELSE stocks.current_price END,
			prev_close = CASE WHEN EXCLUDED.prev_close > 0 THEN EXCLUDED.prev_close ELSE stocks.prev_close END,
			change_percent = CASE WHEN EXCLUDED.current_price > 0 THEN EXCLUDED.change_percent ELSE stocks.change_percent END,
			last_update = NOW()`,
		code, strings.TrimSpace(name), round2(current), round2(prevClose), round2(change))
	if err != nil {
		log.Printf("upsert stock quote failed %s: %v", code, err)
	}
}
