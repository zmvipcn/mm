package api

import (
	"context"
	"fmt"
	"io"
	"log"
	"net/http"
	"strconv"
	"strings"
	"time"
)

var indexCodes = []string{"sh000001", "sz399001", "sz399006"}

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
	if len(quotes) != len(indexCodes) {
		return nil, fmt.Errorf("指数行情缺失：%d/%d", len(quotes), len(indexCodes))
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
	if absFloat(sh.Change) <= 0.0001 && absFloat(sz.Change) <= 0.0001 && absFloat(cy.Change) <= 0.0001 {
		return map[string]any{"saved": false, "message": "今日休盘，不保存指数数据"}, nil
	}
	date := now.Format("2006-01-02")
	_, err = a.pool.Exec(ctx, `INSERT INTO stock_indices
		(index_date, shanghai_index, shanghai_change, shenzhen_index, shenzhen_change, chinext_index, chinext_change, created_at, updated_at)
		VALUES ($1, $2, $3, $4, $5, $6, $7, NOW(), NOW())
		ON CONFLICT (index_date) DO UPDATE SET
			shanghai_index = EXCLUDED.shanghai_index,
			shanghai_change = EXCLUDED.shanghai_change,
			shenzhen_index = EXCLUDED.shenzhen_index,
			shenzhen_change = EXCLUDED.shenzhen_change,
			chinext_index = EXCLUDED.chinext_index,
			chinext_change = EXCLUDED.chinext_change,
			updated_at = NOW()`,
		date, round2(sh.Current), round2(sh.Change), round2(sz.Current), round2(sz.Change), round2(cy.Current), round2(cy.Change))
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
		ticker := time.NewTicker(10 * time.Minute)
		defer ticker.Stop()
		a.runIndexFetch(ctx)
		for {
			select {
			case <-ctx.Done():
				return
			case <-ticker.C:
				a.runIndexFetch(ctx)
			}
		}
	}()
}

func (a *App) runIndexFetch(ctx context.Context) {
	now := time.Now().In(shanghaiLoc)
	if now.Weekday() == time.Saturday || now.Weekday() == time.Sunday {
		return
	}
	minutes := now.Hour()*60 + now.Minute()
	if minutes < 9*60+20 {
		return
	}
	var exists bool
	date := now.Format("2006-01-02")
	_ = a.pool.QueryRow(ctx, `SELECT EXISTS(SELECT 1 FROM stock_indices WHERE index_date = $1)`, date).Scan(&exists)
	if exists && minutes > 15*60+10 {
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

func (a *App) adminFetchIndices(w http.ResponseWriter, r *http.Request) {
	result, err := a.fetchTodayIndices(r.Context())
	if err != nil {
		fail(w, 500, 500, "获取指数数据失败："+err.Error())
		return
	}
	ok(w, result)
}
