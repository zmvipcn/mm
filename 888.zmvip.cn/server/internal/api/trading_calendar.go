package api

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net/http"
	"strings"
	"sync"
	"time"
)

// 交易日历缓存：以深交所公布的自然月交易标志为准，避免仅凭
// stock_indices 是否已有当日行情来判断而把当日（行情尚未入库）误判为非交易日。
var (
	tradingCalMu     sync.RWMutex
	tradingCalMonths = map[string]map[string]bool{}
	tradingCalAt     = map[string]time.Time{}
)

// StartTradingCalendarWarmer 启动时预热当月及下月，之后按配置间隔刷新，保证跨月/跨年可用。
func (a *App) StartTradingCalendarWarmer(ctx context.Context) {
	go func() {
		now := time.Now().In(shanghaiLoc)
		cfg := a.loadScheduledJobs(ctx).TradingCalendar
		if cfg.Enabled {
			a.warmTradingCalendar(ctx, now)
		}
		ticker := time.NewTicker(time.Minute)
		defer ticker.Stop()
		lastWarm := now
		for {
			select {
			case <-ctx.Done():
				return
			case <-ticker.C:
				cfg = a.loadScheduledJobs(ctx).TradingCalendar
				if !cfg.Enabled {
					continue
				}
				now = time.Now().In(shanghaiLoc)
				interval := time.Duration(cfg.IntervalHours) * time.Hour
				if interval < time.Hour {
					interval = time.Hour
				}
				if now.Sub(lastWarm) < interval {
					continue
				}
				lastWarm = now
				a.warmTradingCalendar(ctx, now)
			}
		}
	}()
}

func (a *App) warmTradingCalendar(ctx context.Context, now time.Time) {
	a.ensureTradingMonth(ctx, now.Format("2006-01"))
	a.ensureTradingMonth(ctx, now.AddDate(0, 1, 0).Format("2006-01"))
}

// isTradingDay 优先依据交易日历，其次回退到 stock_indices 已有行情，最后按工作日兜底。
func (a *App) isTradingDay(ctx context.Context, date string) bool {
	date = strings.TrimSpace(date)
	if len(date) < 7 {
		return false
	}
	month := date[:7]
	if v, ok := tradingCalLookup(month, date); ok {
		return v
	}
	a.ensureTradingMonth(ctx, month)
	if v, ok := tradingCalLookup(month, date); ok {
		return v
	}
	var exists bool
	if err := a.pool.QueryRow(ctx, `SELECT EXISTS(SELECT 1 FROM stock_indices WHERE index_date = $1::date)`, date).Scan(&exists); err == nil && exists {
		return true
	}
	if t, err := time.ParseInLocation("2006-01-02", date, shanghaiLoc); err == nil {
		if wd := t.Weekday(); wd == time.Saturday || wd == time.Sunday {
			return false
		}
		return true
	}
	return false
}

func tradingCalLookup(month, date string) (bool, bool) {
	tradingCalMu.RLock()
	defer tradingCalMu.RUnlock()
	if m, ok := tradingCalMonths[month]; ok {
		if v, ok := m[date]; ok {
			return v, true
		}
	}
	return false, false
}

func (a *App) ensureTradingMonth(ctx context.Context, month string) {
	tradingCalMu.RLock()
	at, ok := tradingCalAt[month]
	tradingCalMu.RUnlock()
	if ok && time.Since(at) < 6*time.Hour {
		return
	}
	days, err := fetchSzseMonth(ctx, month)
	if err != nil {
		log.Printf("trading calendar fetch %s: %v", month, err)
		return
	}
	if len(days) == 0 {
		return
	}
	tradingCalMu.Lock()
	tradingCalMonths[month] = days
	tradingCalAt[month] = time.Now()
	tradingCalMu.Unlock()
}

func fetchSzseMonth(ctx context.Context, month string) (map[string]bool, error) {
	endpoint := "https://www.szse.cn/api/report/exchange/onepersistenthour/monthList?month=" + month
	client := &http.Client{Timeout: 12 * time.Second}
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, endpoint, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("Referer", "https://www.szse.cn/")
	req.Header.Set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
	resp, err := client.Do(req)
	if err != nil {
		return nil, err
	}
	body, _ := io.ReadAll(resp.Body)
	resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("szse status %d", resp.StatusCode)
	}
	var payload struct {
		Data []struct {
			Date string `json:"jyrq"`
			Flag string `json:"jybz"`
		} `json:"data"`
	}
	if err := json.Unmarshal(body, &payload); err != nil {
		return nil, err
	}
	days := make(map[string]bool, len(payload.Data))
	for _, r := range payload.Data {
		d := strings.TrimSpace(r.Date)
		if len(d) < 10 {
			continue
		}
		days[d[:10]] = r.Flag == "1"
	}
	return days, nil
}
