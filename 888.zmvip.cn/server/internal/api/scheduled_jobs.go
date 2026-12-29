package api

import (
	"context"
	"encoding/json"
	"net/http"
	"strings"
	"time"
)

// scheduledJobsKey 是 app_settings 中保存定时任务配置的键。
const scheduledJobsKey = "scheduled_jobs"

type autoAssetJob struct {
	Enabled bool   `json:"enabled"`
	Time    string `json:"time"`
}

type corporateActionJob struct {
	Enabled bool   `json:"enabled"`
	Time    string `json:"time"`
}

type indexWorkerJob struct {
	Enabled         bool   `json:"enabled"`
	StartTime       string `json:"start_time"`
	EndTime         string `json:"end_time"`
	IntervalMinutes int    `json:"interval_minutes"`
}

type fundNoticeJobCfg struct {
	Enabled      bool `json:"enabled"`
	PollSeconds  int  `json:"poll_seconds"`
	DelayMinutes int  `json:"delay_minutes"`
}

type tradingCalendarJob struct {
	Enabled       bool `json:"enabled"`
	IntervalHours int  `json:"interval_hours"`
}

type scheduledJobsConfig struct {
	AutoAsset       autoAssetJob       `json:"auto_asset"`
	CorporateAction corporateActionJob `json:"corporate_action"`
	IndexWorker     indexWorkerJob     `json:"index_worker"`
	FundNotice      fundNoticeJobCfg   `json:"fund_notice"`
	TradingCalendar tradingCalendarJob `json:"trading_calendar"`
}

func defaultScheduledJobs() scheduledJobsConfig {
	return scheduledJobsConfig{
		AutoAsset:       autoAssetJob{Enabled: true, Time: "21:30"},
		CorporateAction: corporateActionJob{Enabled: true, Time: "00:08"},
		IndexWorker:     indexWorkerJob{Enabled: true, StartTime: "09:20", EndTime: "15:10", IntervalMinutes: 10},
		FundNotice:      fundNoticeJobCfg{Enabled: true, PollSeconds: 30, DelayMinutes: 30},
		TradingCalendar: tradingCalendarJob{Enabled: true, IntervalHours: 1},
	}
}

// loadScheduledJobs 读取定时任务配置，缺失或非法字段回落到默认值。
func (a *App) loadScheduledJobs(ctx context.Context) scheduledJobsConfig {
	cfg := defaultScheduledJobs()
	var raw string
	_ = a.pool.QueryRow(ctx, `SELECT value::text FROM app_settings WHERE key = $1`, scheduledJobsKey).Scan(&raw)
	if strings.TrimSpace(raw) != "" {
		_ = json.Unmarshal([]byte(raw), &cfg)
	}
	return normalizeScheduledJobs(cfg)
}

func normalizeScheduledJobs(cfg scheduledJobsConfig) scheduledJobsConfig {
	if !validHHMM(cfg.AutoAsset.Time) {
		cfg.AutoAsset.Time = "21:30"
	}
	if !validHHMM(cfg.CorporateAction.Time) {
		cfg.CorporateAction.Time = "00:08"
	}
	if !validHHMM(cfg.IndexWorker.StartTime) {
		cfg.IndexWorker.StartTime = "09:20"
	}
	if !validHHMM(cfg.IndexWorker.EndTime) {
		cfg.IndexWorker.EndTime = "15:10"
	}
	if hhmmMinutes(cfg.IndexWorker.EndTime) <= hhmmMinutes(cfg.IndexWorker.StartTime) {
		cfg.IndexWorker.StartTime = "09:20"
		cfg.IndexWorker.EndTime = "15:10"
	}
	if cfg.IndexWorker.IntervalMinutes < 1 || cfg.IndexWorker.IntervalMinutes > 240 {
		cfg.IndexWorker.IntervalMinutes = 10
	}
	if cfg.FundNotice.PollSeconds < 5 || cfg.FundNotice.PollSeconds > 3600 {
		cfg.FundNotice.PollSeconds = 30
	}
	if cfg.FundNotice.DelayMinutes < 0 || cfg.FundNotice.DelayMinutes > 1440 {
		cfg.FundNotice.DelayMinutes = 30
	}
	if cfg.TradingCalendar.IntervalHours < 1 || cfg.TradingCalendar.IntervalHours > 24 {
		cfg.TradingCalendar.IntervalHours = 1
	}
	return cfg
}

func validHHMM(s string) bool {
	_, err := time.Parse("15:04", strings.TrimSpace(s))
	return err == nil
}

// hhmmMinutes 将 "HH:MM" 转为当天的分钟数，非法值返回 0。
func hhmmMinutes(s string) int {
	t, err := time.Parse("15:04", strings.TrimSpace(s))
	if err != nil {
		return 0
	}
	return t.Hour()*60 + t.Minute()
}

func minutesOfDay(t time.Time) int {
	return t.Hour()*60 + t.Minute()
}

func (a *App) adminScheduledJobs(w http.ResponseWriter, r *http.Request) {
	ok(w, a.loadScheduledJobs(r.Context()))
}

func (a *App) adminSaveScheduledJobs(w http.ResponseWriter, r *http.Request) {
	cfg := defaultScheduledJobs()
	if err := decodeJSON(r, &cfg); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	cfg = normalizeScheduledJobs(cfg)
	raw, _ := json.Marshal(cfg)
	_, err := a.pool.Exec(r.Context(), `INSERT INTO app_settings (key, value) VALUES ($1, $2::jsonb)
		ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = NOW()`, scheduledJobsKey, string(raw))
	if err != nil {
		fail(w, 500, 500, "保存定时任务配置失败")
		return
	}
	ok(w, cfg)
}
