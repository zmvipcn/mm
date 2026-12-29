package api

import (
	"context"
	"fmt"
	"log"
	"strings"
	"time"
)

type fundNoticeJob struct {
	ID        int64
	ManagerID int64
	AssetDate string
	Revision  int
	Attempts  int
}

type fundDailyMessage struct {
	InvestorID int64
	Title      string
	Content    string
}

type fundDailySnapshot struct {
	TotalAsset  float64
	Principal   float64
	DailyProfit float64
	PrevTotal   float64
	HasDaily    bool
}

func (a *App) StartFundNoticeWorker(ctx context.Context) {
	go func() {
		ticker := time.NewTicker(15 * time.Second)
		defer ticker.Stop()
		cfg := a.loadScheduledJobs(ctx).FundNotice
		if cfg.Enabled {
			a.runFundNoticeJobs(ctx)
		}
		var lastPoll time.Time
		for {
			select {
			case <-ctx.Done():
				return
			case <-ticker.C:
				cfg = a.loadScheduledJobs(ctx).FundNotice
				if !cfg.Enabled {
					continue
				}
				poll := time.Duration(cfg.PollSeconds) * time.Second
				if poll < 5*time.Second {
					poll = 30 * time.Second
				}
				if !lastPoll.IsZero() && time.Since(lastPoll) < poll {
					continue
				}
				lastPoll = time.Now()
				a.runFundNoticeJobs(ctx)
			}
		}
	}()
}

func (a *App) enqueueFundDailyNotice(ctx context.Context, managerID int64, assetDate string) error {
	delayMinutes := a.loadScheduledJobs(ctx).FundNotice.DelayMinutes
	if delayMinutes < 0 {
		delayMinutes = 0
	}
	dueAt := time.Now().In(shanghaiLoc).Add(time.Duration(delayMinutes) * time.Minute)
	_, err := a.pool.Exec(ctx, `INSERT INTO fund_notice_jobs
		(manager_id, asset_date, due_at, revision, status, attempts, sent_count, last_error)
		VALUES ($1, $2, $3, 1, 'pending', 0, 0, '')
		ON CONFLICT (manager_id, asset_date) DO UPDATE SET
			due_at = EXCLUDED.due_at,
			revision = fund_notice_jobs.revision + 1,
			status = 'pending',
			attempts = 0,
			sent_count = 0,
			last_error = '',
			processed_at = NULL,
			updated_at = NOW()`,
		managerID, assetDate, dueAt)
	return err
}

func (a *App) runFundNoticeJobs(ctx context.Context) {
	for i := 0; i < 5; i++ {
		job, ok := a.claimFundNoticeJob(ctx)
		if !ok {
			return
		}
		sent, err := a.processFundNoticeJob(ctx, job)
		a.finishFundNoticeJob(ctx, job, sent, err)
	}
}

func (a *App) claimFundNoticeJob(ctx context.Context) (fundNoticeJob, bool) {
	var job fundNoticeJob
	err := a.pool.QueryRow(ctx, `WITH due AS (
		SELECT id FROM fund_notice_jobs
		WHERE status = 'pending' AND due_at <= NOW()
		ORDER BY due_at ASC
		LIMIT 1
		FOR UPDATE SKIP LOCKED
	)
	UPDATE fund_notice_jobs j
	SET status = 'processing', attempts = attempts + 1, updated_at = NOW()
	FROM due
	WHERE j.id = due.id
	RETURNING j.id, j.manager_id, j.asset_date::text, j.revision, j.attempts`).
		Scan(&job.ID, &job.ManagerID, &job.AssetDate, &job.Revision, &job.Attempts)
	if err != nil {
		return job, false
	}
	return job, true
}

func (a *App) processFundNoticeJob(ctx context.Context, job fundNoticeJob) (int, error) {
	if strings.TrimSpace(a.cfg.MMAPIKey) == "" {
		return 0, fmt.Errorf("MM_API_KEY 未配置")
	}
	messages, err := a.buildFundDailyMessages(ctx, job.ManagerID, job.AssetDate)
	if err != nil {
		return 0, err
	}
	sent := 0
	for _, msg := range messages {
		payload := map[string]any{
			"event":      "fund.daily.notice",
			"title":      msg.Title,
			"content":    msg.Content,
			"link":       strings.TrimRight(a.cfg.PublicURL, "/"),
			"scope":      "uids",
			"uids":       []int64{msg.InvestorID},
			"dedupe_key": fmt.Sprintf("fund-daily:%d:%s:%d:r%d", job.ManagerID, job.AssetDate, msg.InvestorID, job.Revision),
		}
		if err := a.mm.SystemPush(ctx, "888", payload); err != nil {
			return sent, fmt.Errorf("发送投资人 %d 失败: %w", msg.InvestorID, err)
		}
		sent++
	}
	return sent, nil
}

func (a *App) finishFundNoticeJob(ctx context.Context, job fundNoticeJob, sent int, processErr error) {
	if processErr == nil {
		_, _ = a.pool.Exec(ctx, `UPDATE fund_notice_jobs
			SET status = 'sent', sent_count = $2, last_error = '', processed_at = NOW(), updated_at = NOW()
			WHERE id = $1`, job.ID, sent)
		return
	}
	message := processErr.Error()
	if len(message) > 1000 {
		message = message[:1000]
	}
	log.Printf("fund notice job=%d manager=%d date=%s err=%v", job.ID, job.ManagerID, job.AssetDate, processErr)
	if job.Attempts >= 5 {
		_, _ = a.pool.Exec(ctx, `UPDATE fund_notice_jobs
			SET status = 'failed', sent_count = $2, last_error = $3, processed_at = NOW(), updated_at = NOW()
			WHERE id = $1`, job.ID, sent, message)
		return
	}
	_, _ = a.pool.Exec(ctx, `UPDATE fund_notice_jobs
		SET status = 'pending', sent_count = $2, last_error = $3, due_at = NOW() + INTERVAL '5 minutes', updated_at = NOW()
		WHERE id = $1`, job.ID, sent, message)
}

func (a *App) buildFundDailyMessages(ctx context.Context, managerID int64, assetDate string) ([]fundDailyMessage, error) {
	rows, err := a.pool.Query(ctx, `SELECT DISTINCT ps.investor_id, COALESCE(mp.real_name, '')
		FROM profit_sharing ps
		LEFT JOIN member_profiles mp ON mp.uid = ps.investor_id
		WHERE ps.manager_id = $1 AND ps.status = 'active'
		ORDER BY ps.investor_id`, managerID)
	if err != nil {
		return nil, err
	}
	type investor struct {
		ID   int64
		Name string
	}
	investors := []investor{}
	for rows.Next() {
		var item investor
		if err := rows.Scan(&item.ID, &item.Name); err == nil {
			investors = append(investors, item)
		}
	}
	rows.Close()
	if err := rows.Err(); err != nil {
		return nil, err
	}

	managerName := a.realName(ctx, managerID)
	messages := make([]fundDailyMessage, 0, len(investors))
	for _, item := range investors {
		snap, ok := a.investorDailySnapshot(ctx, managerID, item.ID, assetDate)
		if !ok {
			continue
		}
		totalProfit := snap.TotalAsset - snap.Principal
		dailyRate := 0.0
		if snap.HasDaily && snap.PrevTotal > 0 {
			dailyRate = snap.DailyProfit / snap.PrevTotal * 100
		}
		dailyText := "暂无（首日）"
		if snap.HasDaily {
			dailyText = fundSignedMoney(snap.DailyProfit) + " 元"
		}
		rateText := "—"
		if snap.HasDaily {
			rateText = fundSignedPercent(dailyRate)
		}
		content := fmt.Sprintf("投资人：%s\n基金经理：%s\n记录日期：%s\n当日盈亏：%s\n日盈利率：%s\n总盈亏：%s 元\n总资产：%.2f 元\n持仓本金：%.2f 元",
			item.Name, managerName, assetDate, dailyText, rateText,
			fundSignedMoney(totalProfit), snap.TotalAsset, snap.Principal)
		messages = append(messages, fundDailyMessage{
			InvestorID: item.ID,
			Title:      fmt.Sprintf("【%s】%s 投资盈亏日报", managerName, assetDate),
			Content:    content,
		})
	}
	return messages, nil
}

func (a *App) investorDailySnapshot(ctx context.Context, managerID, investorID int64, assetDate string) (fundDailySnapshot, bool) {
	rows, err := a.pool.Query(ctx, `SELECT DISTINCT product_id FROM transfers
		WHERE from_uid = $1 AND to_uid = $2 AND confirmed = 1 AND product_id <> ''
		ORDER BY product_id`, managerID, investorID)
	if err != nil {
		return fundDailySnapshot{}, false
	}
	products := []string{}
	for rows.Next() {
		var productID string
		if err := rows.Scan(&productID); err == nil {
			products = append(products, productID)
		}
	}
	rows.Close()

	start, ok := a.profitSharingStart(ctx, managerID, investorID)
	if !ok {
		return fundDailySnapshot{}, false
	}
	snap := fundDailySnapshot{}
	found := false
	for _, productID := range products {
		_, ratio := a.productTypeRatio(ctx, productID)
		assets, err := a.getInvestorAssetRecords(ctx, managerID, investorID, start, ratio, productID)
		if err != nil {
			continue
		}
		idx := -1
		for i, rec := range assets {
			if rec.Date == assetDate {
				idx = i
				break
			}
		}
		if idx < 0 {
			continue
		}
		rec := assets[idx]
		found = true
		snap.TotalAsset += rec.TotalAsset
		snap.Principal += rec.Principal
		if rec.DailyProfit != nil {
			snap.DailyProfit += *rec.DailyProfit
			snap.HasDaily = true
			if idx+1 < len(assets) {
				snap.PrevTotal += assets[idx+1].TotalAsset
			}
		}
	}
	return snap, found
}

func fundSignedMoney(v float64) string {
	sign := ""
	if v > 0 {
		sign = "+"
	}
	return sign + fmt.Sprintf("%.2f", v)
}

func fundSignedPercent(v float64) string {
	sign := ""
	if v > 0 {
		sign = "+"
	}
	return sign + fmt.Sprintf("%.2f%%", v)
}
