package api

import (
	"bytes"
	"context"
	"crypto/hmac"
	"crypto/sha256"
	"database/sql"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net/http"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
	"github.com/zmvipcn/mm/server/internal/ws"
)

// ---------------------------------------------------------------------------
// 数据模型
// ---------------------------------------------------------------------------

type systemPushEndpoint struct {
	ID          int64           `json:"id"`
	AccountID   int64           `json:"account_id"`
	Name        string          `json:"name"`
	Slug        string          `json:"slug"`
	Description string          `json:"description"`
	Events      json.RawMessage `json:"events"`
	Enabled     int             `json:"enabled"`
	CreatedAt   time.Time       `json:"created_at"`
	UpdatedAt   time.Time       `json:"updated_at"`
}

type systemPushRule struct {
	ID              int64           `json:"id"`
	AccountID       int64           `json:"account_id"`
	EndpointID      int64           `json:"endpoint_id"`
	Name            string          `json:"name"`
	EventKey        string          `json:"event_key"`
	Enabled         int             `json:"enabled"`
	Mode            string          `json:"mode"`
	DelaySeconds    int             `json:"delay_seconds"`
	ScheduleCron    string          `json:"schedule_cron"`
	TitleTemplate   string          `json:"title_template"`
	ContentTemplate string          `json:"content_template"`
	Link            string          `json:"link"`
	TargetScope     string          `json:"target_scope"`
	TargetUIDs      json.RawMessage `json:"target_uids"`
	TargetGroup     string          `json:"target_group"`
	CreatedAt       time.Time       `json:"created_at"`
	UpdatedAt       time.Time       `json:"updated_at"`
}

type systemWebhookTarget struct {
	ID         int64           `json:"id"`
	AccountID  int64           `json:"account_id"`
	Name       string          `json:"name"`
	URL        string          `json:"url"`
	Secret     string          `json:"secret"`
	Events     json.RawMessage `json:"events"`
	Enabled    int             `json:"enabled"`
	LastStatus string          `json:"last_status"`
	LastError  string          `json:"last_error"`
	LastSentAt *time.Time      `json:"last_sent_at"`
	CreatedAt  time.Time       `json:"created_at"`
	UpdatedAt  time.Time       `json:"updated_at"`
}

type systemPushTask struct {
	ID          int64           `json:"id"`
	AccountID   int64           `json:"account_id"`
	RuleID      int64           `json:"rule_id"`
	EndpointID  int64           `json:"endpoint_id"`
	EventKey    string          `json:"event_key"`
	Title       string          `json:"title"`
	Content     string          `json:"content"`
	Link        string          `json:"link"`
	TargetScope string          `json:"target_scope"`
	TargetUIDs  json.RawMessage `json:"target_uids"`
	TargetGroup string          `json:"target_group"`
	Extra       json.RawMessage `json:"extra"`
	Status      string          `json:"status"`
	ScheduledAt time.Time       `json:"scheduled_at"`
	ExecutedAt  *time.Time      `json:"executed_at"`
	Attempts    int             `json:"attempts"`
	SentCount   int             `json:"sent_count"`
	LastError   string          `json:"last_error"`
	DedupeKey   string          `json:"dedupe_key"`
	CreatedAt   time.Time       `json:"created_at"`
}

type systemEventDef struct {
	Key   string `json:"key"`
	Label string `json:"label"`
}

var systemEventCatalog = []systemEventDef{
	{Key: "*", Label: "全部事件"},
	{Key: "fund.buy", Label: "买入基金"},
	{Key: "fund.sell", Label: "卖出基金"},
	{Key: "fund.dividend", Label: "基金分红"},
	{Key: "fund.transfer", Label: "转让记录"},
	{Key: "fund.transfer.confirm", Label: "确认转让"},
	{Key: "fund.transfer.request_delete", Label: "申请删除记录"},
	{Key: "fund.transfer.delete", Label: "删除记录"},
	{Key: "fund.price", Label: "净值更新"},
	{Key: "wallet.deposit", Label: "充值"},
	{Key: "wallet.withdraw", Label: "提现"},
	{Key: "user.login", Label: "用户登录"},
	{Key: "user.register", Label: "用户注册"},
}

var systemSlugPattern = regexp.MustCompile(`^[a-zA-Z0-9_-]{1,64}$`)

type systemQueryDB interface {
	QueryRow(query string, args ...any) *sql.Row
	Query(query string, args ...any) (*sql.Rows, error)
	Exec(query string, args ...any) (sql.Result, error)
	InsertReturningID(query string, args ...any) (int64, error)
}

func systemAccount(db systemQueryDB) (*model.SubscriptionAccount, error) {
	var sub model.SubscriptionAccount
	err := db.QueryRow(`SELECT id, name, avatar, avatar_text, description, type, status, sort, created_at, updated_at
		FROM subscription_accounts WHERE type = 'system' ORDER BY id ASC LIMIT 1`).
		Scan(&sub.ID, &sub.Name, &sub.Avatar, &sub.AvatarText, &sub.Description, &sub.Type, &sub.Status, &sub.Sort,
			&sub.CreatedAt, &sub.UpdatedAt)
	if err != nil {
		return nil, err
	}
	return &sub, nil
}

func systemAccountID(db systemQueryDB) (int64, error) {
	sub, err := systemAccount(db)
	if err != nil {
		return 0, err
	}
	return sub.ID, nil
}

func systemAccountByID(db systemQueryDB, id int64) (*model.SubscriptionAccount, error) {
	var sub model.SubscriptionAccount
	err := db.QueryRow(`SELECT id, name, avatar, avatar_text, description, type, status, sort, created_at, updated_at
		FROM subscription_accounts WHERE id = ? AND type = 'system'`, id).
		Scan(&sub.ID, &sub.Name, &sub.Avatar, &sub.AvatarText, &sub.Description, &sub.Type, &sub.Status, &sub.Sort,
			&sub.CreatedAt, &sub.UpdatedAt)
	if err != nil {
		return nil, err
	}
	return &sub, nil
}

func systemAccountIDs(db systemQueryDB) ([]int64, error) {
	rows, err := db.Query("SELECT id FROM subscription_accounts WHERE type = 'system' ORDER BY id ASC")
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	ids := make([]int64, 0)
	for rows.Next() {
		var id int64
		if err := rows.Scan(&id); err != nil {
			return nil, err
		}
		ids = append(ids, id)
	}
	return ids, rows.Err()
}

func (a *App) systemAccountForRequest(c *gin.Context) (*model.SubscriptionAccount, error) {
	id := int64(atoiDefault(c.Query("account_id"), 0))
	if id > 0 {
		return systemAccountByID(a.DB, id)
	}
	return systemAccount(a.DB)
}

func (a *App) requestSystemAccountID(c *gin.Context) (int64, error) {
	sub, err := a.systemAccountForRequest(c)
	if err != nil {
		return 0, err
	}
	return sub.ID, nil
}

// ---------------------------------------------------------------------------
// 通用工具
// ---------------------------------------------------------------------------

func systemJSONArray(raw json.RawMessage, max int) (json.RawMessage, error) {
	trimmed := bytes.TrimSpace(raw)
	if len(trimmed) == 0 || bytes.Equal(trimmed, []byte("null")) {
		return json.RawMessage("[]"), nil
	}
	var list []string
	if err := json.Unmarshal(trimmed, &list); err != nil {
		return nil, fmt.Errorf("必须是字符串数组")
	}
	seen := map[string]bool{}
	out := make([]string, 0, len(list))
	for _, item := range list {
		item = strings.TrimSpace(item)
		if item == "" || seen[item] {
			continue
		}
		seen[item] = true
		out = append(out, item)
		if len(out) > max {
			return nil, fmt.Errorf("最多 %d 项", max)
		}
	}
	b, _ := json.Marshal(out)
	return json.RawMessage(b), nil
}

func systemUIDArray(raw json.RawMessage) (json.RawMessage, []int, error) {
	trimmed := bytes.TrimSpace(raw)
	if len(trimmed) == 0 || bytes.Equal(trimmed, []byte("null")) {
		return json.RawMessage("[]"), nil, nil
	}
	var list []int
	if err := json.Unmarshal(trimmed, &list); err != nil {
		return nil, nil, fmt.Errorf("UID 列表格式不正确")
	}
	seen := map[int]bool{}
	out := make([]int, 0, len(list))
	for _, uid := range list {
		if uid <= 0 || seen[uid] {
			continue
		}
		seen[uid] = true
		out = append(out, uid)
		if len(out) > 5000 {
			return nil, nil, fmt.Errorf("UID 数量过多")
		}
	}
	sort.Ints(out)
	b, _ := json.Marshal(out)
	return json.RawMessage(b), out, nil
}

func systemRawUIDs(raw json.RawMessage) []int {
	var list []int
	_ = json.Unmarshal(raw, &list)
	return list
}

func systemBool(v int) bool { return v == 1 }

func systemIntPtr(v *int, fallback int) int {
	if v == nil {
		return fallback
	}
	return *v
}

func eventMatches(eventKey, event string) bool {
	event = strings.TrimSpace(event)
	if event == "" {
		return false
	}
	for _, part := range strings.FieldsFunc(eventKey, func(r rune) bool {
		return r == ',' || r == ' ' || r == ';'
	}) {
		part = strings.TrimSpace(part)
		if part == "*" || part == event {
			return true
		}
	}
	return false
}

var systemTemplateVar = regexp.MustCompile(`\{\{\s*data\.([a-zA-Z0-9_.-]+)\s*\}\}`)

func renderSystemTemplate(tpl string, req systemPushReq) string {
	if tpl == "" {
		return ""
	}
	replacer := strings.NewReplacer(
		"{{event}}", req.Event,
		"{{title}}", req.Title,
		"{{content}}", req.Content,
		"{{link}}", req.Link,
	)
	out := replacer.Replace(tpl)
	data := req.Data
	if data != nil {
		out = systemTemplateVar.ReplaceAllStringFunc(out, func(match string) string {
			sub := systemTemplateVar.FindStringSubmatch(match)
			if len(sub) != 2 {
				return match
			}
			cur := any(data)
			for _, key := range strings.Split(sub[1], ".") {
				m, ok := cur.(map[string]any)
				if !ok {
					return ""
				}
				cur = m[key]
			}
			if cur == nil {
				return ""
			}
			return fmt.Sprint(cur)
		})
	}
	return out
}

// ---------------------------------------------------------------------------
// 管理端：读取配置
// ---------------------------------------------------------------------------

func (a *App) AdminGetSystemMessages(c *gin.Context) {
	sub, err := a.systemAccountForRequest(c)
	if err == sql.ErrNoRows {
		util.NotFound(c, "系统订阅号不存在")
		return
	}
	if err != nil {
		util.ServerError(c, "读取系统订阅号失败")
		return
	}
	endpoints, err := a.listSystemEndpoints(sub.ID)
	if err != nil {
		util.ServerError(c, "读取推送接口失败")
		return
	}
	rules, err := a.listSystemRules(sub.ID)
	if err != nil {
		util.ServerError(c, "读取推送规则失败")
		return
	}
	webhooks, err := a.listSystemWebhooks(sub.ID)
	if err != nil {
		util.ServerError(c, "读取转发配置失败")
		return
	}
	util.OK(c, gin.H{
		"account":    sub,
		"endpoints":  endpoints,
		"rules":      rules,
		"webhooks":   webhooks,
		"events":     systemEventCatalog,
		"open_path":  "/api/open/system-push",
		"open_scope": "notice",
	})
}

func (a *App) listSystemEndpoints(accountID int64) ([]systemPushEndpoint, error) {
	rows, err := a.DB.Query(`SELECT id, account_id, name, slug, description, events, enabled, created_at, updated_at
		FROM system_push_endpoints WHERE account_id = ? ORDER BY id ASC`, accountID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := make([]systemPushEndpoint, 0)
	for rows.Next() {
		var e systemPushEndpoint
		var events []byte
		if err := rows.Scan(&e.ID, &e.AccountID, &e.Name, &e.Slug, &e.Description, &events, &e.Enabled,
			&e.CreatedAt, &e.UpdatedAt); err != nil {
			continue
		}
		if len(events) > 0 {
			e.Events = json.RawMessage(events)
		}
		list = append(list, e)
	}
	return list, rows.Err()
}

func (a *App) listSystemRules(accountID int64) ([]systemPushRule, error) {
	rows, err := a.DB.Query(`SELECT id, account_id, endpoint_id, name, event_key, enabled, mode,
		delay_seconds, schedule_cron, title_template, content_template, link, target_scope,
		target_uids, target_group, created_at, updated_at
		FROM system_push_rules WHERE account_id = ? ORDER BY id ASC`, accountID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := make([]systemPushRule, 0)
	for rows.Next() {
		var r systemPushRule
		var uids []byte
		if err := rows.Scan(&r.ID, &r.AccountID, &r.EndpointID, &r.Name, &r.EventKey, &r.Enabled, &r.Mode,
			&r.DelaySeconds, &r.ScheduleCron, &r.TitleTemplate, &r.ContentTemplate, &r.Link,
			&r.TargetScope, &uids, &r.TargetGroup, &r.CreatedAt, &r.UpdatedAt); err != nil {
			continue
		}
		if len(uids) > 0 {
			r.TargetUIDs = json.RawMessage(uids)
		}
		list = append(list, r)
	}
	return list, rows.Err()
}

func (a *App) listSystemWebhooks(accountID int64) ([]systemWebhookTarget, error) {
	rows, err := a.DB.Query(`SELECT id, account_id, name, url, secret, events, enabled,
		last_status, last_error, last_sent_at, created_at, updated_at
		FROM system_webhook_targets WHERE account_id = ? ORDER BY id ASC`, accountID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := make([]systemWebhookTarget, 0)
	for rows.Next() {
		var w systemWebhookTarget
		var events []byte
		var lastSent sql.NullTime
		if err := rows.Scan(&w.ID, &w.AccountID, &w.Name, &w.URL, &w.Secret, &events, &w.Enabled,
			&w.LastStatus, &w.LastError, &lastSent, &w.CreatedAt, &w.UpdatedAt); err != nil {
			continue
		}
		if len(events) > 0 {
			w.Events = json.RawMessage(events)
		}
		if lastSent.Valid {
			t := lastSent.Time
			w.LastSentAt = &t
		}
		list = append(list, w)
	}
	return list, rows.Err()
}

// ---------------------------------------------------------------------------
// 管理端：推送接口
// ---------------------------------------------------------------------------

type systemEndpointReq struct {
	Name        string          `json:"name"`
	Slug        string          `json:"slug"`
	Description string          `json:"description"`
	Events      json.RawMessage `json:"events"`
	Enabled     *int            `json:"enabled"`
}

func (a *App) AdminSaveSystemEndpoint(c *gin.Context) {
	accountID, err := a.requestSystemAccountID(c)
	if err != nil {
		util.ServerError(c, "系统订阅号不存在")
		return
	}
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	var req systemEndpointReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	req.Slug = strings.TrimSpace(req.Slug)
	req.Description = strings.TrimSpace(req.Description)
	if req.Name == "" || len([]rune(req.Name)) > 64 {
		util.BadRequest(c, "接口名称需为 1-64 个字符")
		return
	}
	if !systemSlugPattern.MatchString(req.Slug) {
		util.BadRequest(c, "接口标识只能包含字母、数字、下划线和短横线")
		return
	}
	if len([]rune(req.Description)) > 512 {
		util.BadRequest(c, "说明不能超过 512 个字符")
		return
	}
	events, err := systemJSONArray(req.Events, 100)
	if err != nil {
		util.BadRequest(c, "允许的消息类型格式不正确")
		return
	}
	enabled := 1
	if req.Enabled != nil && *req.Enabled == 0 {
		enabled = 0
	}
	if id == 0 {
		id, err = a.DB.InsertReturningID(`INSERT INTO system_push_endpoints
			(account_id, name, slug, description, events, enabled) VALUES (?, ?, ?, ?, ?::jsonb, ?)`,
			accountID, req.Name, req.Slug, req.Description, string(events), enabled)
		if err != nil {
			if strings.Contains(err.Error(), "uq_system_push_endpoints_slug") {
				util.BadRequest(c, "接口标识已存在")
				return
			}
			util.ServerError(c, "创建推送接口失败")
			return
		}
	} else {
		res, err := a.DB.Exec(`UPDATE system_push_endpoints SET name = ?, slug = ?, description = ?,
			events = ?::jsonb, enabled = ? WHERE id = ? AND account_id = ?`,
			req.Name, req.Slug, req.Description, string(events), enabled, id, accountID)
		if err != nil {
			if strings.Contains(err.Error(), "uq_system_push_endpoints_slug") {
				util.BadRequest(c, "接口标识已存在")
				return
			}
			util.ServerError(c, "保存推送接口失败")
			return
		}
		if n, _ := res.RowsAffected(); n == 0 {
			util.NotFound(c, "推送接口不存在")
			return
		}
	}
	util.OK(c, gin.H{"id": id})
}

func (a *App) AdminDeleteSystemEndpoint(c *gin.Context) {
	accountID, _ := a.requestSystemAccountID(c)
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if _, err := a.DB.Exec("DELETE FROM system_push_endpoints WHERE id = ? AND account_id = ?", id, accountID); err != nil {
		util.ServerError(c, "删除推送接口失败")
		return
	}
	util.OK(c, nil)
}

// ---------------------------------------------------------------------------
// 管理端：推送规则
// ---------------------------------------------------------------------------

type systemRuleReq struct {
	Name            string          `json:"name"`
	EndpointID      int64           `json:"endpoint_id"`
	EventKey        string          `json:"event_key"`
	Enabled         *int            `json:"enabled"`
	Mode            string          `json:"mode"`
	DelaySeconds    int             `json:"delay_seconds"`
	ScheduleCron    string          `json:"schedule_cron"`
	TitleTemplate   string          `json:"title_template"`
	ContentTemplate string          `json:"content_template"`
	Link            string          `json:"link"`
	TargetScope     string          `json:"target_scope"`
	TargetUIDs      json.RawMessage `json:"target_uids"`
	TargetGroup     string          `json:"target_group"`
}

func validSystemTargetScope(scope string) bool {
	switch scope {
	case "all", "uids", "group", "request":
		return true
	}
	return false
}

func (a *App) AdminSaveSystemRule(c *gin.Context) {
	accountID, err := a.requestSystemAccountID(c)
	if err != nil {
		util.ServerError(c, "系统订阅号不存在")
		return
	}
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	var req systemRuleReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	req.EventKey = strings.TrimSpace(req.EventKey)
	req.Mode = strings.TrimSpace(req.Mode)
	req.ScheduleCron = strings.TrimSpace(req.ScheduleCron)
	req.TargetScope = strings.TrimSpace(req.TargetScope)
	req.TargetGroup = strings.TrimSpace(req.TargetGroup)
	req.TitleTemplate = strings.TrimSpace(req.TitleTemplate)
	req.ContentTemplate = strings.TrimSpace(req.ContentTemplate)
	req.Link = strings.TrimSpace(req.Link)
	if req.Name == "" || len([]rune(req.Name)) > 64 {
		util.BadRequest(c, "规则名称需为 1-64 个字符")
		return
	}
	if req.EventKey == "" || len([]rune(req.EventKey)) > 128 {
		util.BadRequest(c, "触发事件需为 1-128 个字符")
		return
	}
	if req.Mode == "" {
		req.Mode = "immediate"
	}
	if req.Mode != "immediate" && req.Mode != "delayed" && req.Mode != "scheduled" {
		util.BadRequest(c, "推送方式不正确")
		return
	}
	if req.DelaySeconds < 0 || req.DelaySeconds > 30*24*3600 {
		util.BadRequest(c, "延迟时间需在 0-30 天之间")
		return
	}
	if req.Mode == "scheduled" {
		if _, err := parseSystemCron(req.ScheduleCron); err != nil {
			util.BadRequest(c, "定时的 Cron 表达式不正确（5 段：分 时 日 月 周）")
			return
		}
	}
	if req.TargetScope == "" {
		req.TargetScope = "all"
	}
	if !validSystemTargetScope(req.TargetScope) {
		util.BadRequest(c, "接收范围不正确")
		return
	}
	if req.TargetScope == "group" && req.TargetGroup == "" {
		util.BadRequest(c, "请选择用户分组")
		return
	}
	if len([]rune(req.TitleTemplate)) > 200 {
		util.BadRequest(c, "标题模板不能超过 200 个字符")
		return
	}
	if len([]rune(req.ContentTemplate)) > 4000 {
		util.BadRequest(c, "内容模板不能超过 4000 个字符")
		return
	}
	if len([]rune(req.Link)) > 1024 {
		util.BadRequest(c, "跳转链接不能超过 1024 个字符")
		return
	}
	uidsRaw, uids, err := systemUIDArray(req.TargetUIDs)
	if err != nil {
		util.BadRequest(c, err.Error())
		return
	}
	if req.TargetScope == "uids" && len(uids) == 0 {
		util.BadRequest(c, "请填写接收用户 UID")
		return
	}
	enabled := 1
	if req.Enabled != nil && *req.Enabled == 0 {
		enabled = 0
	}
	if id == 0 {
		id, err = a.DB.InsertReturningID(`INSERT INTO system_push_rules
			(account_id, endpoint_id, name, event_key, enabled, mode, delay_seconds, schedule_cron,
			 title_template, content_template, link, target_scope, target_uids, target_group)
			VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)`,
			accountID, req.EndpointID, req.Name, req.EventKey, enabled, req.Mode, req.DelaySeconds,
			req.ScheduleCron, req.TitleTemplate, req.ContentTemplate, req.Link, req.TargetScope,
			string(uidsRaw), req.TargetGroup)
		if err != nil {
			util.ServerError(c, "创建推送规则失败")
			return
		}
	} else {
		res, err := a.DB.Exec(`UPDATE system_push_rules SET endpoint_id = ?, name = ?, event_key = ?,
			enabled = ?, mode = ?, delay_seconds = ?, schedule_cron = ?, title_template = ?,
			content_template = ?, link = ?, target_scope = ?, target_uids = ?::jsonb, target_group = ?
			WHERE id = ? AND account_id = ?`,
			req.EndpointID, req.Name, req.EventKey, enabled, req.Mode, req.DelaySeconds,
			req.ScheduleCron, req.TitleTemplate, req.ContentTemplate, req.Link, req.TargetScope,
			string(uidsRaw), req.TargetGroup, id, accountID)
		if err != nil {
			util.ServerError(c, "保存推送规则失败")
			return
		}
		if n, _ := res.RowsAffected(); n == 0 {
			util.NotFound(c, "推送规则不存在")
			return
		}
	}
	util.OK(c, gin.H{"id": id})
}

func (a *App) AdminDeleteSystemRule(c *gin.Context) {
	accountID, _ := a.requestSystemAccountID(c)
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if _, err := a.DB.Exec("DELETE FROM system_push_rules WHERE id = ? AND account_id = ?", id, accountID); err != nil {
		util.ServerError(c, "删除推送规则失败")
		return
	}
	util.OK(c, nil)
}

// ---------------------------------------------------------------------------
// 管理端：转发 Webhook
// ---------------------------------------------------------------------------

type systemWebhookReq struct {
	Name    string          `json:"name"`
	URL     string          `json:"url"`
	Secret  string          `json:"secret"`
	Events  json.RawMessage `json:"events"`
	Enabled *int            `json:"enabled"`
}

func (a *App) AdminSaveSystemWebhook(c *gin.Context) {
	accountID, err := a.requestSystemAccountID(c)
	if err != nil {
		util.ServerError(c, "系统订阅号不存在")
		return
	}
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	var req systemWebhookReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	req.URL = strings.TrimSpace(req.URL)
	req.Secret = strings.TrimSpace(req.Secret)
	if req.Name == "" || len([]rune(req.Name)) > 64 {
		util.BadRequest(c, "名称需为 1-64 个字符")
		return
	}
	if !strings.HasPrefix(req.URL, "http://") && !strings.HasPrefix(req.URL, "https://") {
		util.BadRequest(c, "转发地址必须以 http:// 或 https:// 开头")
		return
	}
	if len(req.URL) > 1024 {
		util.BadRequest(c, "转发地址过长")
		return
	}
	if len([]rune(req.Secret)) > 256 {
		util.BadRequest(c, "签名密钥不能超过 256 个字符")
		return
	}
	events, err := systemJSONArray(req.Events, 100)
	if err != nil {
		util.BadRequest(c, "事件范围格式不正确")
		return
	}
	enabled := 1
	if req.Enabled != nil && *req.Enabled == 0 {
		enabled = 0
	}
	if id == 0 {
		id, err = a.DB.InsertReturningID(`INSERT INTO system_webhook_targets
			(account_id, name, url, secret, events, enabled) VALUES (?, ?, ?, ?, ?::jsonb, ?)`,
			accountID, req.Name, req.URL, req.Secret, string(events), enabled)
		if err != nil {
			util.ServerError(c, "创建转发配置失败")
			return
		}
	} else {
		res, err := a.DB.Exec(`UPDATE system_webhook_targets SET name = ?, url = ?, secret = ?,
			events = ?::jsonb, enabled = ? WHERE id = ? AND account_id = ?`,
			req.Name, req.URL, req.Secret, string(events), enabled, id, accountID)
		if err != nil {
			util.ServerError(c, "保存转发配置失败")
			return
		}
		if n, _ := res.RowsAffected(); n == 0 {
			util.NotFound(c, "转发配置不存在")
			return
		}
	}
	util.OK(c, gin.H{"id": id})
}

func (a *App) AdminDeleteSystemWebhook(c *gin.Context) {
	accountID, _ := a.requestSystemAccountID(c)
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if _, err := a.DB.Exec("DELETE FROM system_webhook_targets WHERE id = ? AND account_id = ?", id, accountID); err != nil {
		util.ServerError(c, "删除转发配置失败")
		return
	}
	util.OK(c, nil)
}

// ---------------------------------------------------------------------------
// 管理端：发送记录与测试
// ---------------------------------------------------------------------------

func (a *App) AdminListSystemTasks(c *gin.Context) {
	accountID, err := a.requestSystemAccountID(c)
	if err != nil {
		util.ServerError(c, "系统订阅号不存在")
		return
	}
	page := atoiDefault(c.Query("page"), 1)
	size := atoiDefault(c.Query("size"), 20)
	if page < 1 {
		page = 1
	}
	if size < 1 || size > 100 {
		size = 20
	}
	status := strings.TrimSpace(c.Query("status"))
	where := "account_id = ?"
	args := []any{accountID}
	if status != "" {
		where += " AND status = ?"
		args = append(args, status)
	}
	var total int
	if err := a.DB.QueryRow("SELECT COUNT(*) FROM system_push_tasks WHERE "+where, args...).Scan(&total); err != nil {
		util.ServerError(c, "读取发送记录失败")
		return
	}
	args = append(args, size, (page-1)*size)
	rows, err := a.DB.Query(`SELECT id, account_id, rule_id, endpoint_id, event_key, title, content, link,
		target_scope, target_uids, target_group, extra, status, scheduled_at, executed_at, attempts,
		sent_count, last_error, dedupe_key, created_at
		FROM system_push_tasks WHERE `+where+` ORDER BY id DESC LIMIT ? OFFSET ?`, args...)
	if err != nil {
		util.ServerError(c, "读取发送记录失败")
		return
	}
	defer rows.Close()
	list := make([]systemPushTask, 0)
	for rows.Next() {
		var t systemPushTask
		var uids, extra []byte
		var executed sql.NullTime
		if err := rows.Scan(&t.ID, &t.AccountID, &t.RuleID, &t.EndpointID, &t.EventKey, &t.Title,
			&t.Content, &t.Link, &t.TargetScope, &uids, &t.TargetGroup, &extra, &t.Status,
			&t.ScheduledAt, &executed, &t.Attempts, &t.SentCount, &t.LastError, &t.DedupeKey,
			&t.CreatedAt); err != nil {
			continue
		}
		if len(uids) > 0 {
			t.TargetUIDs = json.RawMessage(uids)
		}
		if len(extra) > 0 {
			t.Extra = json.RawMessage(extra)
		}
		if executed.Valid {
			v := executed.Time
			t.ExecutedAt = &v
		}
		list = append(list, t)
	}
	util.OK(c, gin.H{"list": list, "total": total, "page": page, "size": size})
}

type systemTestPushReq struct {
	Title   string `json:"title"`
	Content string `json:"content"`
	UIDs    []int  `json:"uids"`
	Scope   string `json:"scope"`
	Group   string `json:"group"`
	Link    string `json:"link"`
}

func (a *App) AdminTestSystemPush(c *gin.Context) {
	accountID, err := a.requestSystemAccountID(c)
	if err != nil {
		util.ServerError(c, "系统订阅号不存在")
		return
	}
	var req systemTestPushReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Title = strings.TrimSpace(req.Title)
	req.Content = strings.TrimSpace(req.Content)
	req.Scope = strings.TrimSpace(req.Scope)
	req.Group = strings.TrimSpace(req.Group)
	if req.Content == "" || len([]rune(req.Content)) > 4000 {
		util.BadRequest(c, "内容需为 1-4000 个字符")
		return
	}
	if req.Scope == "" {
		req.Scope = "uids"
	}
	if !validSystemTargetScope(req.Scope) || req.Scope == "request" {
		util.BadRequest(c, "接收范围不正确")
		return
	}
	uidsRaw, uids, err := systemUIDArray(mustJSON(req.UIDs))
	if err != nil {
		util.BadRequest(c, err.Error())
		return
	}
	if req.Scope == "uids" {
		if len(uids) == 0 {
			uids = []int{currentUID(c)}
			uidsRaw, _ = json.Marshal(uids)
		}
	}
	if req.Scope == "group" && req.Group == "" {
		util.BadRequest(c, "请选择用户分组")
		return
	}
	extra, _ := json.Marshal(gin.H{"source": "admin_test", "operator": currentUID(c)})
	id, inserted, err := a.insertSystemTask(accountID, 0, 0, "admin.test", req.Title, req.Content,
		req.Link, req.Scope, uidsRaw, req.Group, extra, time.Now(), "")
	if err != nil {
		util.ServerError(c, "创建测试推送失败")
		return
	}
	if !inserted {
		util.BadRequest(c, "测试推送未创建")
		return
	}
	a.processSystemTask(id)
	var sent int
	_ = a.DB.QueryRow("SELECT sent_count FROM system_push_tasks WHERE id = ?", id).Scan(&sent)
	util.OK(c, gin.H{"task_id": id, "sent": sent})
}

func (a *App) AdminRetrySystemTask(c *gin.Context) {
	accountID, _ := a.requestSystemAccountID(c)
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	res, err := a.DB.Exec(`UPDATE system_push_tasks SET status = 'pending', attempts = 0,
		last_error = '', scheduled_at = NOW() WHERE id = ? AND account_id = ?`, id, accountID)
	if err != nil {
		util.ServerError(c, "重试失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "发送记录不存在")
		return
	}
	a.processSystemTask(id)
	util.OK(c, gin.H{"id": id})
}

func mustJSON(v any) json.RawMessage {
	b, _ := json.Marshal(v)
	return json.RawMessage(b)
}

// ---------------------------------------------------------------------------
// 开放 API：接收 888 推送
// ---------------------------------------------------------------------------

type systemPushReq struct {
	Event        string         `json:"event"`
	Title        string         `json:"title"`
	Content      string         `json:"content"`
	Link         string         `json:"link"`
	UIDs         []int          `json:"uids"`
	Scope        string         `json:"scope"`
	Group        string         `json:"group"`
	DedupeKey    string         `json:"dedupe_key"`
	SendAt       string         `json:"send_at"`
	DelaySeconds int            `json:"delay_seconds"`
	Data         map[string]any `json:"data"`
}

func (a *App) OpenSystemPush(c *gin.Context) {
	keyID, _ := c.Get("api_key_id")
	siteID, _ := keyID.(int64)
	var allowed int
	if err := a.DB.QueryRow("SELECT allow_notice FROM api_keys WHERE id = ?", siteID).Scan(&allowed); err != nil {
		util.ServerError(c, "读取网站授权失败")
		return
	}
	if allowed != 1 {
		util.Forbidden(c, "该网站未获得系统消息推送授权")
		return
	}
	slug := strings.TrimSpace(c.Param("slug"))
	var accountID int64
	var endpointID int64
	if slug != "" {
		var enabled int
		err := a.DB.QueryRow("SELECT id, account_id, enabled FROM system_push_endpoints WHERE slug = ?", slug).
			Scan(&endpointID, &accountID, &enabled)
		if err == sql.ErrNoRows {
			util.NotFound(c, "推送接口不存在")
			return
		}
		if err != nil {
			util.ServerError(c, "读取推送接口失败")
			return
		}
		if enabled != 1 {
			util.Forbidden(c, "推送接口已停用")
			return
		}
	} else {
		var err error
		accountID, err = systemAccountID(a.DB)
		if err != nil {
			util.ServerError(c, "系统订阅号不存在")
			return
		}
	}
	var req systemPushReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Event = strings.TrimSpace(req.Event)
	req.Title = strings.TrimSpace(req.Title)
	req.Content = strings.TrimSpace(req.Content)
	req.Link = strings.TrimSpace(req.Link)
	req.Scope = strings.TrimSpace(req.Scope)
	req.Group = strings.TrimSpace(req.Group)
	req.DedupeKey = strings.TrimSpace(req.DedupeKey)
	if req.Event == "" || len([]rune(req.Event)) > 128 {
		util.BadRequest(c, "event 需为 1-128 个字符")
		return
	}
	if len([]rune(req.Title)) > 200 {
		util.BadRequest(c, "标题不能超过 200 个字符")
		return
	}
	if len([]rune(req.Content)) > 4000 {
		util.BadRequest(c, "内容不能超过 4000 个字符")
		return
	}
	if len(req.UIDs) > 5000 {
		util.BadRequest(c, "UID 数量过多")
		return
	}
	var sendAt *time.Time
	if req.SendAt != "" {
		t, err := time.Parse(time.RFC3339, req.SendAt)
		if err != nil {
			util.BadRequest(c, "send_at 需为 RFC3339 时间")
			return
		}
		sendAt = &t
	}
	if req.DelaySeconds < 0 || req.DelaySeconds > 30*24*3600 {
		util.BadRequest(c, "delay_seconds 需在 0-30 天之间")
		return
	}
	rules, err := a.listSystemRules(accountID)
	if err != nil {
		util.ServerError(c, "读取推送规则失败")
		return
	}
	now := time.Now()
	taskIDs := make([]int64, 0)
	for _, rule := range rules {
		if rule.Enabled != 1 || rule.Mode == "scheduled" {
			continue
		}
		if rule.EndpointID != 0 {
			if endpointID == 0 || rule.EndpointID != endpointID {
				continue
			}
		}
		if !eventMatches(rule.EventKey, req.Event) {
			continue
		}
		title := renderSystemTemplate(rule.TitleTemplate, req)
		if strings.TrimSpace(title) == "" {
			title = req.Title
		}
		content := renderSystemTemplate(rule.ContentTemplate, req)
		if strings.TrimSpace(content) == "" {
			content = req.Content
		}
		if strings.TrimSpace(content) == "" {
			continue
		}
		link := renderSystemTemplate(rule.Link, req)
		if strings.TrimSpace(link) == "" {
			link = req.Link
		}
		scope := rule.TargetScope
		uidsRaw := rule.TargetUIDs
		group := rule.TargetGroup
		if scope == "request" {
			scope = req.Scope
			if scope == "" {
				scope = "uids"
			}
			group = req.Group
			if scope == "uids" {
				uidsRaw, _ = json.Marshal(req.UIDs)
			}
		}
		if scope == "" {
			scope = "all"
		}
		if !validSystemTargetScope(scope) {
			continue
		}
		if scope == "uids" && len(systemRawUIDs(uidsRaw)) == 0 {
			continue
		}
		if scope == "group" && group == "" {
			continue
		}
		scheduled := now
		if sendAt != nil && sendAt.After(scheduled) {
			scheduled = *sendAt
		}
		if req.DelaySeconds > 0 {
			scheduled = scheduled.Add(time.Duration(req.DelaySeconds) * time.Second)
		}
		if rule.Mode == "delayed" && rule.DelaySeconds > 0 {
			scheduled = scheduled.Add(time.Duration(rule.DelaySeconds) * time.Second)
		}
		dedupe := ""
		if req.DedupeKey != "" {
			dedupe = fmt.Sprintf("%s:rule:%d", req.DedupeKey, rule.ID)
		}
		extra, _ := json.Marshal(gin.H{
			"source":     "open",
			"api_key_id": siteID,
			"event":      req.Event,
			"data":       req.Data,
		})
		id, inserted, err := a.insertSystemTask(accountID, rule.ID, rule.EndpointID, req.Event, title,
			content, link, scope, uidsRaw, group, extra, scheduled, dedupe)
		if err != nil {
			log.Printf("system push: insert task rule=%d err=%v", rule.ID, err)
			continue
		}
		if inserted {
			taskIDs = append(taskIDs, id)
		}
	}
	if len(taskIDs) > 0 {
		go func(ids []int64) {
			for _, id := range ids {
				a.processSystemTask(id)
			}
		}(taskIDs)
	}
	util.OK(c, gin.H{"accepted": len(taskIDs), "task_ids": taskIDs})
}

// ---------------------------------------------------------------------------
// 任务入库与执行
// ---------------------------------------------------------------------------

func (a *App) insertSystemTask(accountID, ruleID, endpointID int64, event, title, content, link, scope string,
	uidsRaw json.RawMessage, group string, extra []byte, scheduled time.Time, dedupe string) (int64, bool, error) {
	if len(bytes.TrimSpace(uidsRaw)) == 0 {
		uidsRaw = json.RawMessage("[]")
	}
	extraArg := any(nil)
	if len(extra) > 0 {
		extraArg = string(extra)
	}
	var id int64
	err := a.DB.QueryRow(`INSERT INTO system_push_tasks
		(account_id, rule_id, endpoint_id, event_key, title, content, link, target_scope,
		 target_uids, target_group, extra, status, scheduled_at, dedupe_key)
		VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?::jsonb, 'pending', ?, ?)
		ON CONFLICT DO NOTHING RETURNING id`,
		accountID, ruleID, endpointID, event, title, content, link, scope, string(uidsRaw), group,
		extraArg, scheduled, dedupe).Scan(&id)
	if err == sql.ErrNoRows {
		return 0, false, nil
	}
	if err != nil {
		return 0, false, err
	}
	return id, true, nil
}

func (a *App) processDueSystemTasks() {
	_, _ = a.DB.Exec(`UPDATE system_push_tasks SET status = 'pending'
		WHERE status = 'processing' AND scheduled_at < NOW() - INTERVAL '10 minutes'`)
	rows, err := a.DB.Query(`SELECT id FROM system_push_tasks
		WHERE status = 'pending' AND scheduled_at <= NOW() ORDER BY id ASC LIMIT 20`)
	if err != nil {
		return
	}
	ids := make([]int64, 0)
	for rows.Next() {
		var id int64
		if err := rows.Scan(&id); err == nil {
			ids = append(ids, id)
		}
	}
	rows.Close()
	for _, id := range ids {
		a.processSystemTask(id)
	}
}

func (a *App) processSystemTask(id int64) {
	res, err := a.DB.Exec(`UPDATE system_push_tasks SET status = 'processing'
		WHERE id = ? AND status = 'pending' AND scheduled_at <= NOW()`, id)
	if err != nil {
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		return
	}
	var task systemPushTask
	var uids, extra []byte
	var executed sql.NullTime
	err = a.DB.QueryRow(`SELECT id, account_id, rule_id, endpoint_id, event_key, title, content, link,
		target_scope, target_uids, target_group, extra, status, scheduled_at, executed_at, attempts,
		sent_count, last_error, dedupe_key, created_at FROM system_push_tasks WHERE id = ?`, id).
		Scan(&task.ID, &task.AccountID, &task.RuleID, &task.EndpointID, &task.EventKey, &task.Title,
			&task.Content, &task.Link, &task.TargetScope, &uids, &task.TargetGroup, &extra, &task.Status,
			&task.ScheduledAt, &executed, &task.Attempts, &task.SentCount, &task.LastError,
			&task.DedupeKey, &task.CreatedAt)
	if err != nil {
		return
	}
	if executed.Valid {
		v := executed.Time
		task.ExecutedAt = &v
	}
	if len(uids) > 0 {
		task.TargetUIDs = json.RawMessage(uids)
	}
	if len(extra) > 0 {
		task.Extra = json.RawMessage(extra)
	}
	sent, err := a.deliverSystemTask(&task)
	if err != nil {
		log.Printf("system push: task %d failed: %v", id, err)
		_, _ = a.DB.Exec(`UPDATE system_push_tasks SET attempts = attempts + 1,
			status = CASE WHEN attempts + 1 >= 3 THEN 'failed' ELSE 'pending' END,
			scheduled_at = CASE WHEN attempts + 1 >= 3 THEN scheduled_at ELSE NOW() + INTERVAL '5 minutes' END,
			last_error = ? WHERE id = ?`, err.Error(), id)
		return
	}
	_, _ = a.DB.Exec(`UPDATE system_push_tasks SET status = 'sent', executed_at = NOW(),
		attempts = attempts + 1, sent_count = ?, last_error = '' WHERE id = ?`, sent, id)
}

func (a *App) deliverSystemTask(task *systemPushTask) (int, error) {
	sub, err := systemAccountByID(a.DB, task.AccountID)
	if err != nil {
		sub, err = systemAccount(a.DB)
	}
	if err != nil {
		return 0, fmt.Errorf("系统订阅号不存在")
	}
	uids, err := a.systemTargetUIDs(task)
	if err != nil {
		return 0, err
	}
	if len(uids) == 0 {
		return 0, nil
	}
	text := task.Content
	if strings.TrimSpace(task.Title) != "" {
		text = task.Title + "\n" + task.Content
	}
	extra, _ := json.Marshal(gin.H{
		"system":            true,
		"subscription":      true,
		"system_push":       true,
		"task_id":           task.ID,
		"event":             task.EventKey,
		"title":             task.Title,
		"source_task_extra": json.RawMessage(task.Extra),
	})
	tx, err := a.DB.Begin()
	if err != nil {
		return 0, err
	}
	defer tx.Rollback()
	type delivered struct {
		uid   int
		msgID int64
	}
	created := make([]delivered, 0, len(uids))
	for _, uid := range uids {
		convID, err := ensureSubscriptionConversation(tx, uid, *sub)
		if err != nil {
			continue
		}
		msgID, err := tx.InsertReturningID(`INSERT INTO messages (conversation_id, sender_uid, type, content, extra)
			VALUES (?, 0, 'text', ?, ?::jsonb)`, convID, text, string(extra))
		if err != nil {
			continue
		}
		_, _ = tx.Exec("UPDATE conversations SET updated_at = NOW() WHERE id = ?", convID)
		created = append(created, delivered{uid: uid, msgID: msgID})
	}
	if err := tx.Commit(); err != nil {
		return 0, err
	}
	for _, item := range created {
		row := a.DB.QueryRow(`SELECT m.id, m.conversation_id, m.sender_uid, COALESCE(u.nickname,'系统通知'),
			COALESCE(u.avatar,''), m.type, m.content, m.extra, m.created_at
			FROM messages m LEFT JOIN users u ON u.uid = m.sender_uid WHERE m.id = ?`, item.msgID)
		msg, err := scanMessage(row)
		if err != nil {
			continue
		}
		a.Hub.SendToUser(item.uid, ws.Event{Type: "message", Data: msg})
	}
	if len(created) > 0 {
		uids := make([]int, 0, len(created))
		for _, item := range created {
			uids = append(uids, item.uid)
		}
		title := strings.TrimSpace(task.Title)
		if title == "" {
			title = sub.Name
		}
		data := map[string]string{"event": task.EventKey, "system_push": "1"}
		go a.nativePushToUsers(uids, title, task.Content, data)
	}
	a.sendSystemWebhooks(task, len(created))
	return len(created), nil
}

func (a *App) systemTargetUIDs(task *systemPushTask) ([]int, error) {
	switch task.TargetScope {
	case "all":
		return a.querySystemUIDs("SELECT uid FROM users WHERE status = 1 ORDER BY uid ASC")
	case "uids", "request":
		return systemRawUIDs(task.TargetUIDs), nil
	case "group":
		return a.querySystemUIDs("SELECT uid FROM users WHERE status = 1 AND user_group = ? ORDER BY uid ASC",
			task.TargetGroup)
	default:
		return nil, fmt.Errorf("接收范围不正确")
	}
}

func (a *App) querySystemUIDs(query string, args ...any) ([]int, error) {
	rows, err := a.DB.Query(query, args...)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := make([]int, 0)
	for rows.Next() {
		var uid int
		if err := rows.Scan(&uid); err == nil {
			out = append(out, uid)
		}
	}
	return out, rows.Err()
}

func (a *App) sendSystemWebhooks(task *systemPushTask, sent int) {
	targets, err := a.listSystemWebhooks(task.AccountID)
	if err != nil {
		return
	}
	payload := gin.H{
		"task_id":      task.ID,
		"event":        task.EventKey,
		"title":        task.Title,
		"content":      task.Content,
		"link":         task.Link,
		"sent":         sent,
		"account_id":   task.AccountID,
		"scheduled_at": task.ScheduledAt,
	}
	body, _ := json.Marshal(payload)
	client := &http.Client{Timeout: 8 * time.Second}
	for _, target := range targets {
		if target.Enabled != 1 {
			continue
		}
		if !systemWebhookMatches(target.Events, task.EventKey) {
			continue
		}
		req, err := http.NewRequestWithContext(context.Background(), http.MethodPost, target.URL, bytes.NewReader(body))
		if err != nil {
			continue
		}
		req.Header.Set("Content-Type", "application/json")
		req.Header.Set("X-MM-Event", task.EventKey)
		if target.Secret != "" {
			mac := hmac.New(sha256.New, []byte(target.Secret))
			mac.Write(body)
			req.Header.Set("X-MM-Signature", "sha256="+hex.EncodeToString(mac.Sum(nil)))
		}
		status := "ok"
		lastErr := ""
		resp, err := client.Do(req)
		if err != nil {
			status = "error"
			lastErr = err.Error()
		} else {
			_, _ = io.Copy(io.Discard, io.LimitReader(resp.Body, 4096))
			resp.Body.Close()
			if resp.StatusCode >= 300 {
				status = "error"
				lastErr = fmt.Sprintf("HTTP %d", resp.StatusCode)
			}
		}
		_, _ = a.DB.Exec(`UPDATE system_webhook_targets SET last_status = ?, last_error = ?,
			last_sent_at = NOW() WHERE id = ?`, status, lastErr, target.ID)
	}
}

func systemWebhookMatches(raw json.RawMessage, event string) bool {
	var events []string
	if err := json.Unmarshal(raw, &events); err != nil || len(events) == 0 {
		return true
	}
	for _, item := range events {
		item = strings.TrimSpace(item)
		if item == "*" || item == event {
			return true
		}
	}
	return false
}

// ---------------------------------------------------------------------------
// 定时规则与调度器
// ---------------------------------------------------------------------------

func (a *App) enqueueScheduledSystemRules(now time.Time) {
	accountIDs, err := systemAccountIDs(a.DB)
	if err != nil {
		return
	}
	emptyReq := systemPushReq{}
	for _, accountID := range accountIDs {
		rules, err := a.listSystemRules(accountID)
		if err != nil {
			continue
		}
		for _, rule := range rules {
			if rule.Enabled != 1 || rule.Mode != "scheduled" || strings.TrimSpace(rule.ScheduleCron) == "" {
				continue
			}
			cron, err := parseSystemCron(rule.ScheduleCron)
			if err != nil || !cron.matches(now) {
				continue
			}
			title := renderSystemTemplate(rule.TitleTemplate, emptyReq)
			content := renderSystemTemplate(rule.ContentTemplate, emptyReq)
			if strings.TrimSpace(content) == "" {
				content = strings.TrimSpace(rule.ContentTemplate)
			}
			if strings.TrimSpace(content) == "" {
				continue
			}
			link := renderSystemTemplate(rule.Link, emptyReq)
			dedupe := fmt.Sprintf("rule:%d:%s", rule.ID, now.Format("200601021504"))
			extra, _ := json.Marshal(gin.H{"source": "schedule", "cron": rule.ScheduleCron})
			if _, _, err := a.insertSystemTask(accountID, rule.ID, rule.EndpointID, "schedule", title, content,
				link, rule.TargetScope, rule.TargetUIDs, rule.TargetGroup, extra, now, dedupe); err != nil {
				log.Printf("system push: schedule rule=%d err=%v", rule.ID, err)
			}
		}
	}
}

func RunSystemPushScheduler(a *App) {
	ticker := time.NewTicker(10 * time.Second)
	defer ticker.Stop()
	lastMinute := ""
	for now := range ticker.C {
		minute := now.Format("200601021504")
		if minute != lastMinute {
			lastMinute = minute
			a.enqueueScheduledSystemRules(now)
		}
		a.processDueSystemTasks()
	}
}

// 最小化 5 段 Cron 解析：分 时 日 月 周，支持 *、a、a-b、*/n、a-b/n、逗号列表。
type systemCron struct {
	minute, hour, day, month, weekday map[int]bool
	dayWildcard, weekdayWildcard      bool
}

func parseSystemCron(expr string) (*systemCron, error) {
	fields := strings.Fields(strings.TrimSpace(expr))
	if len(fields) != 5 {
		return nil, fmt.Errorf("需要 5 段")
	}
	minute, err := parseCronField(fields[0], 0, 59)
	if err != nil {
		return nil, err
	}
	hour, err := parseCronField(fields[1], 0, 23)
	if err != nil {
		return nil, err
	}
	day, err := parseCronField(fields[2], 1, 31)
	if err != nil {
		return nil, err
	}
	month, err := parseCronField(fields[3], 1, 12)
	if err != nil {
		return nil, err
	}
	weekday, err := parseCronField(fields[4], 0, 6)
	if err != nil {
		return nil, err
	}
	return &systemCron{
		minute:          minute,
		hour:            hour,
		day:             day,
		month:           month,
		weekday:         weekday,
		dayWildcard:     strings.TrimSpace(fields[2]) == "*",
		weekdayWildcard: strings.TrimSpace(fields[4]) == "*",
	}, nil
}

func parseCronField(raw string, min, max int) (map[int]bool, error) {
	out := map[int]bool{}
	for _, part := range strings.Split(raw, ",") {
		part = strings.TrimSpace(part)
		if part == "" {
			return nil, fmt.Errorf("空字段")
		}
		step := 1
		if slash := strings.Index(part, "/"); slash >= 0 {
			n, err := strconv.Atoi(part[slash+1:])
			if err != nil || n <= 0 {
				return nil, fmt.Errorf("步长不正确")
			}
			step = n
			part = part[:slash]
		}
		start, end := min, max
		switch {
		case part == "*":
			// 保持 min..max
		case strings.Contains(part, "-"):
			segs := strings.SplitN(part, "-", 2)
			a, err1 := strconv.Atoi(segs[0])
			b, err2 := strconv.Atoi(segs[1])
			if err1 != nil || err2 != nil || a < min || b > max || a > b {
				return nil, fmt.Errorf("范围不正确")
			}
			start, end = a, b
		default:
			v, err := strconv.Atoi(part)
			if err != nil || v < min || v > max {
				return nil, fmt.Errorf("数值不正确")
			}
			start, end = v, v
		}
		for v := start; v <= end; v += step {
			out[v] = true
		}
	}
	if len(out) == 0 {
		return nil, fmt.Errorf("空字段")
	}
	return out, nil
}

func (c *systemCron) matches(t time.Time) bool {
	if !c.minute[t.Minute()] || !c.hour[t.Hour()] || !c.month[int(t.Month())] {
		return false
	}
	dayMatch := c.day[t.Day()]
	weekdayMatch := c.weekday[int(t.Weekday())]
	switch {
	case c.dayWildcard && c.weekdayWildcard:
		return true
	case c.dayWildcard:
		return weekdayMatch
	case c.weekdayWildcard:
		return dayMatch
	default:
		return dayMatch || weekdayMatch
	}
}
