package api

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net/http"
	"sort"
	"strconv"
	"strings"
	"time"
)

var indexCodes = []string{"sh000001", "sz399001", "sz399006", "bj899050"}

var requiredIndexCodes = []string{"sh000001", "sz399001", "sz399006"}

type indexQuote struct {
	Current   float64
	PrevClose float64
	Change    float64
}

var indexHTTPClient = &http.Client{Timeout: 10 * time.Second}

func parseTencentIndexLine(line string) (indexQuote, bool) {
	line = strings.TrimSpace(line)
	eq := strings.Index(line, "=\"")
	if eq < 0 {
		return indexQuote{}, false
	}
	body := line[eq+2:]
	if end := strings.LastIndex(body, "\""); end >= 0 {
		body = body[:end]
	}
	parts := strings.Split(body, "~")
	if len(parts) < 33 {
		return indexQuote{}, false
	}
	current, err1 := strconv.ParseFloat(strings.TrimSpace(parts[3]), 64)
	prev, err2 := strconv.ParseFloat(strings.TrimSpace(parts[4]), 64)
	change, err3 := strconv.ParseFloat(strings.TrimSpace(parts[32]), 64)
	if err1 != nil || err2 != nil || err3 != nil || current <= 0 {
		return indexQuote{}, false
	}
	return indexQuote{Current: current, PrevClose: prev, Change: change}, true
}

func fetchIndexQuotes(ctx context.Context) (map[string]indexQuote, error) {
	url := "http://qt.gtimg.cn/q=" + strings.Join(indexCodes, ",")
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
	resp, err := indexHTTPClient.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("index api status %d", resp.StatusCode)
	}
	raw, err := io.ReadAll(io.LimitReader(resp.Body, 64*1024))
	if err != nil {
		return nil, err
	}
	quotes := map[string]indexQuote{}
	for _, line := range strings.Split(string(raw), ";") {
		line = strings.TrimSpace(line)
		if line == "" {
			continue
		}
		for _, code := range indexCodes {
			if strings.HasPrefix(line, "v_"+code+"=") {
				if q, valid := parseTencentIndexLine(line); valid {
					quotes[code] = q
				}
			}
		}
	}
	for _, code := range requiredIndexCodes {
		if _, ok := quotes[code]; !ok {
			return nil, fmt.Errorf("指数行情缺失：%d/%d", len(quotes), len(indexCodes))
		}
	}
	return quotes, nil
}

func (a *App) fetchTodayIndices(ctx context.Context) (map[string]any, error) {
	now := time.Now().In(shanghaiLoc)
	if now.Weekday() == time.Saturday || now.Weekday() == time.Sunday {
		return map[string]any{"saved": false, "message": "周末不获取指数数据"}, nil
	}
	quotes, err := fetchIndexQuotes(ctx)
	if err != nil {
		return nil, err
	}
	sh := quotes["sh000001"]
	sz := quotes["sz399001"]
	cy := quotes["sz399006"]
	bj := quotes["bj899050"]
	if absFloat(sh.Change) <= 0.0001 && absFloat(sz.Change) <= 0.0001 && absFloat(cy.Change) <= 0.0001 {
		return map[string]any{"saved": false, "message": "今日休盘，不保存指数数据"}, nil
	}
	date := now.Format("2006-01-02")
	_, err = a.pool.Exec(ctx, `INSERT INTO stock_indices
		(index_date, shanghai_index, shanghai_change, shenzhen_index, shenzhen_change, chinext_index, chinext_change, beijing_index, beijing_change, created_at, updated_at)
		VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, NOW(), NOW())
		ON CONFLICT (index_date) DO UPDATE SET
			shanghai_index = EXCLUDED.shanghai_index,
			shanghai_change = EXCLUDED.shanghai_change,
			shenzhen_index = EXCLUDED.shenzhen_index,
			shenzhen_change = EXCLUDED.shenzhen_change,
			chinext_index = EXCLUDED.chinext_index,
			chinext_change = EXCLUDED.chinext_change,
			beijing_index = EXCLUDED.beijing_index,
			beijing_change = EXCLUDED.beijing_change,
			updated_at = NOW()`,
		date, round2(sh.Current), round2(sh.Change), round2(sz.Current), round2(sz.Change), round2(cy.Current), round2(cy.Change), round2(bj.Current), round2(bj.Change))
	if err != nil {
		return nil, err
	}
	return map[string]any{
		"saved":   true,
		"date":    date,
		"message": "指数数据已自动获取",
		"data": map[string]any{
			"shanghai_index":  round2(sh.Current),
			"shanghai_change": round2(sh.Change),
			"shenzhen_index":  round2(sz.Current),
			"shenzhen_change": round2(sz.Change),
			"chinext_index":   round2(cy.Current),
			"chinext_change":  round2(cy.Change),
			"beijing_index":   round2(bj.Current),
			"beijing_change":  round2(bj.Change),
		},
	}, nil
}

func absFloat(v float64) float64 {
	if v < 0 {
		return -v
	}
	return v
}

func (a *App) StartIndexWorker(ctx context.Context) {
	go func() {
		ticker := time.NewTicker(30 * time.Second)
		defer ticker.Stop()
		cfg := a.loadScheduledJobs(ctx).IndexWorker
		lastBackfill := time.Now().In(shanghaiLoc).Format("2006-01-02")
		if cfg.Enabled {
			a.runIndexBackfill(ctx, 30)
			a.runIndexFetch(ctx, cfg)
		}
		lastFetch := time.Now().In(shanghaiLoc)
		for {
			select {
			case <-ctx.Done():
				return
			case <-ticker.C:
				cfg = a.loadScheduledJobs(ctx).IndexWorker
				if !cfg.Enabled {
					continue
				}
				now := time.Now().In(shanghaiLoc)
				if today := now.Format("2006-01-02"); today != lastBackfill && now.Hour() >= 9 {
					a.runIndexBackfill(ctx, 30)
					lastBackfill = today
				}
				interval := time.Duration(cfg.IntervalMinutes) * time.Minute
				if interval < time.Minute {
					interval = time.Minute
				}
				if now.Sub(lastFetch) < interval {
					continue
				}
				lastFetch = now
				a.runIndexFetch(ctx, cfg)
			}
		}
	}()
}

func (a *App) runIndexBackfill(ctx context.Context, days int) {
	filled, err := a.backfillMissingIndices(ctx, days)
	if err != nil {
		log.Printf("backfill indices: %v", err)
		return
	}
	if filled > 0 {
		log.Printf("backfill indices: 补全 %d 天历史指数", filled)
	}
}

func (a *App) runIndexFetch(ctx context.Context, cfg indexWorkerJob) {
	now := time.Now().In(shanghaiLoc)
	if now.Weekday() == time.Saturday || now.Weekday() == time.Sunday {
		return
	}
	minutes := minutesOfDay(now)
	if minutes < hhmmMinutes(cfg.StartTime) {
		return
	}
	a.refreshTPlanQuotes(ctx, 0)
	date := now.Format("2006-01-02")
	var beijingIndex float64
	_ = a.pool.QueryRow(ctx, `SELECT COALESCE((SELECT beijing_index FROM stock_indices WHERE index_date = $1), 0)`, date).Scan(&beijingIndex)
	if beijingIndex > 0 && minutes > hhmmMinutes(cfg.EndTime) {
		return
	}
	result, err := a.fetchTodayIndices(ctx)
	if err != nil {
		log.Printf("auto fetch indices: %v", err)
		return
	}
	if msg, _ := result["message"].(string); msg != "" && result["saved"] == false {
		return
	}
	log.Printf("auto fetch indices: %v", result["message"])
}

type indexKlineResp struct {
	Code int `json:"code"`
	Data map[string]struct {
		Day    [][]string          `json:"day"`
		QfqDay [][]string          `json:"qfqday"`
		Qt     map[string][]string `json:"qt"`
	} `json:"data"`
}

func fetchIndexKline(ctx context.Context, code, start, end string) (map[string]indexQuote, error) {
	url := fmt.Sprintf("https://web.ifzq.gtimg.cn/appstock/app/fqkline/get?param=%s,day,%s,%s,320,qfq", code, start, end)
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
	resp, err := indexHTTPClient.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("kline api status %d", resp.StatusCode)
	}
	var parsed indexKlineResp
	if err := json.NewDecoder(io.LimitReader(resp.Body, 2*1024*1024)).Decode(&parsed); err != nil {
		return nil, err
	}
	item, ok := parsed.Data[code]
	if !ok {
		return nil, fmt.Errorf("%s 历史行情为空", code)
	}
	rows := item.Day
	if len(rows) == 0 {
		rows = item.QfqDay
	}
	result := map[string]indexQuote{}
	prevClose := 0.0
	for _, row := range rows {
		if len(row) < 3 {
			continue
		}
		closePrice, err := strconv.ParseFloat(row[2], 64)
		if err != nil || closePrice <= 0 {
			continue
		}
		if prevClose > 0 {
			result[row[0]] = indexQuote{
				Current:   closePrice,
				PrevClose: prevClose,
				Change:    round2((closePrice/prevClose - 1) * 100),
			}
		}
		prevClose = closePrice
	}
	if len(rows) > 0 {
		last := rows[len(rows)-1]
		if len(last) >= 3 {
			if _, ok := result[last[0]]; !ok {
				closePrice, err := strconv.ParseFloat(strings.TrimSpace(last[2]), 64)
				qt := item.Qt[code]
				if err == nil && closePrice > 0 && len(qt) > 4 {
					if prev, perr := strconv.ParseFloat(strings.TrimSpace(qt[4]), 64); perr == nil && prev > 0 {
						result[last[0]] = indexQuote{
							Current:   closePrice,
							PrevClose: prev,
							Change:    round2((closePrice/prev - 1) * 100),
						}
					}
				}
			}
		}
	}
	return result, nil
}

func fetchIndexHistory(ctx context.Context, startDate, endDate time.Time) (map[string]map[string]indexQuote, error) {
	bufferStart := startDate.AddDate(0, 0, -10).Format("2006-01-02")
	end := endDate.Format("2006-01-02")
	history := map[string]map[string]indexQuote{}
	for _, code := range indexCodes {
		series, err := fetchIndexKline(ctx, code, bufferStart, end)
		if err != nil {
			if isRequiredIndexCode(code) {
				return nil, err
			}
			continue
		}
		history[code] = series
	}
	return history, nil
}

func isRequiredIndexCode(code string) bool {
	for _, c := range requiredIndexCodes {
		if c == code {
			return true
		}
	}
	return false
}

func (a *App) backfillMissingIndices(ctx context.Context, days int) (int, error) {
	if days < 1 {
		days = 30
	}
	endDate := time.Now().In(shanghaiLoc)
	startDate := endDate.AddDate(0, 0, -days)
	history, err := fetchIndexHistory(ctx, startDate, endDate)
	if err != nil {
		return 0, err
	}
	dateSet := map[string]bool{}
	for _, series := range history {
		for date := range series {
			if date >= startDate.Format("2006-01-02") && date <= endDate.Format("2006-01-02") {
				dateSet[date] = true
			}
		}
	}
	dates := make([]string, 0, len(dateSet))
	for date := range dateSet {
		dates = append(dates, date)
	}
	sort.Strings(dates)
	filled := 0
	for _, date := range dates {
		sh, ok1 := history["sh000001"][date]
		sz, ok2 := history["sz399001"][date]
		cy, ok3 := history["sz399006"][date]
		bj := history["bj899050"][date]
		if !ok1 || !ok2 || !ok3 {
			continue
		}
		if absFloat(sh.Change) <= 0.0001 && absFloat(sz.Change) <= 0.0001 && absFloat(cy.Change) <= 0.0001 {
			continue
		}
		tag, err := a.pool.Exec(ctx, `INSERT INTO stock_indices
			(index_date, shanghai_index, shanghai_change, shenzhen_index, shenzhen_change, chinext_index, chinext_change, beijing_index, beijing_change, created_at, updated_at)
			VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, NOW(), NOW())
			ON CONFLICT (index_date) DO UPDATE SET
				beijing_index = EXCLUDED.beijing_index,
				beijing_change = EXCLUDED.beijing_change,
				updated_at = NOW()
			WHERE stock_indices.beijing_index = 0 AND EXCLUDED.beijing_index > 0`,
			date, round2(sh.Current), round2(sh.Change), round2(sz.Current), round2(sz.Change), round2(cy.Current), round2(cy.Change), round2(bj.Current), round2(bj.Change))
		if err != nil {
			return filled, err
		}
		filled += int(tag.RowsAffected())
	}
	return filled, nil
}

func (a *App) adminFetchIndices(w http.ResponseWriter, r *http.Request) {
	filled, backfillErr := a.backfillMissingIndices(r.Context(), 60)
	result, err := a.fetchTodayIndices(r.Context())
	if err != nil {
		if filled == 0 {
			fail(w, 500, 500, "获取指数数据失败："+err.Error())
			return
		}
		ok(w, map[string]any{"saved": false, "backfilled": filled,
			"message": fmt.Sprintf("已补全 %d 天历史指数，今日数据获取失败：%v", filled, err)})
		return
	}
	if backfillErr != nil {
		log.Printf("backfill indices: %v", backfillErr)
	}
	result["backfilled"] = filled
	if filled > 0 {
		result["message"] = fmt.Sprintf("%v（补全 %d 天历史）", result["message"], filled)
	}
	ok(w, result)
}
