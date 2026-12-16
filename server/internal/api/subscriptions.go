package api

import (
	"bytes"
	"database/sql"
	"encoding/json"
	"errors"
	"strconv"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
)

type subscriptionMenuItem struct {
	Title    string                 `json:"title"`
	Type     string                 `json:"type"`
	Value    string                 `json:"value"`
	Children []subscriptionMenuItem `json:"children,omitempty"`
}

func normalizeSubscriptionMenus(raw []byte) ([]byte, error) {
	var menus []subscriptionMenuItem
	if err := json.Unmarshal(raw, &menus); err != nil {
		return nil, errors.New("底部菜单格式不正确")
	}
	if len(menus) > 3 {
		return nil, errors.New("底部菜单最多 3 个主菜单")
	}
	out := make([]subscriptionMenuItem, 0, len(menus))
	for i := range menus {
		m := menus[i]
		m.Title = strings.TrimSpace(m.Title)
		if m.Title == "" {
			return nil, errors.New("主菜单名称不能为空")
		}
		if len([]rune(m.Title)) > 32 {
			return nil, errors.New("主菜单名称不能超过 32 个字符")
		}
		if len(m.Children) > 5 {
			return nil, errors.New("每个主菜单最多 5 个子菜单")
		}
		children := make([]subscriptionMenuItem, 0, len(m.Children))
		for j := range m.Children {
			k := m.Children[j]
			k.Title = strings.TrimSpace(k.Title)
			k.Type = strings.TrimSpace(k.Type)
			k.Value = strings.TrimSpace(k.Value)
			if k.Title == "" {
				return nil, errors.New("子菜单名称不能为空")
			}
			if len([]rune(k.Title)) > 32 {
				return nil, errors.New("子菜单名称不能超过 32 个字符")
			}
			if k.Type != "link" && k.Type != "text" {
				return nil, errors.New("子菜单动作类型不正确")
			}
			if k.Type == "link" && k.Value == "" {
				return nil, errors.New("子菜单链接不能为空")
			}
			if len([]rune(k.Value)) > 2048 {
				return nil, errors.New("菜单内容不能超过 2048 个字符")
			}
			k.Children = nil
			children = append(children, k)
		}
		if len(children) > 0 {
			m.Type = ""
			m.Value = ""
			m.Children = children
		} else {
			m.Children = nil
			m.Type = strings.TrimSpace(m.Type)
			m.Value = strings.TrimSpace(m.Value)
			if m.Type != "link" && m.Type != "text" {
				return nil, errors.New("主菜单动作类型不正确")
			}
			if m.Type == "link" && m.Value == "" {
				return nil, errors.New("主菜单链接不能为空")
			}
			if len([]rune(m.Value)) > 2048 {
				return nil, errors.New("菜单内容不能超过 2048 个字符")
			}
		}
		out = append(out, m)
	}
	return json.Marshal(out)
}

var subscriptionModuleTypes = map[string]bool{
	"banner":    true,
	"notice":    true,
	"rich_text": true,
	"links":     true,
	"button":    true,
}

func validSubscriptionModuleType(t string) bool {
	return subscriptionModuleTypes[t]
}

type subscriptionDB interface {
	QueryRow(query string, args ...any) *sql.Row
	Exec(query string, args ...any) (sql.Result, error)
	InsertReturningID(query string, args ...any) (int64, error)
}

func ensureSubscriptionConversation(db subscriptionDB, uid int, sub model.SubscriptionAccount) (int64, error) {
	var id int64
	err := db.QueryRow(`SELECT c.id FROM conversations c
		JOIN conversation_members cm ON cm.conversation_id = c.id
		WHERE c.subscription_id = ? AND cm.user_uid = ? ORDER BY c.id ASC LIMIT 1`, sub.ID, uid).Scan(&id)
	if err == nil {
		_, _ = db.Exec("UPDATE conversations SET name = ?, avatar = ? WHERE id = ? AND (name <> ? OR avatar <> ?)",
			sub.Name, sub.Avatar, id, sub.Name, sub.Avatar)
		return id, nil
	}
	if err != sql.ErrNoRows {
		return 0, err
	}
	convType := "subscription"
	if sub.Type == "system" {
		convType = "system"
	}
	id, err = db.InsertReturningID(`INSERT INTO conversations (type, name, avatar, owner_uid, subscription_id)
		VALUES (?, ?, ?, 0, ?)`, convType, sub.Name, sub.Avatar, sub.ID)
	if err != nil {
		return 0, err
	}
	if _, err := db.Exec("INSERT INTO conversation_members (conversation_id, user_uid, role) VALUES (?, ?, 'member')", id, uid); err != nil {
		return 0, err
	}
	return id, nil
}

func (a *App) ensureSubscriptionConversations(uid int) {
	rows, err := a.DB.Query(`SELECT id, name, avatar, avatar_text, description, type, status, sort, created_by, created_at, updated_at, menus
		FROM subscription_accounts WHERE status = 1 ORDER BY sort ASC, id ASC`)
	if err != nil {
		return
	}
	defer rows.Close()
	for rows.Next() {
		var sub model.SubscriptionAccount
		var menus []byte
		if err := rows.Scan(&sub.ID, &sub.Name, &sub.Avatar, &sub.AvatarText, &sub.Description, &sub.Type, &sub.Status,
			&sub.Sort, &sub.CreatedBy, &sub.CreatedAt, &sub.UpdatedAt, &menus); err != nil {
			continue
		}
		if len(menus) > 0 {
			sub.Menus = json.RawMessage(menus)
		}
		_, _ = ensureSubscriptionConversation(a.DB, uid, sub)
	}
}

func (a *App) loadSubscription(id int64, withModules bool) (*model.SubscriptionAccount, error) {
	var sub model.SubscriptionAccount
	var menus []byte
	err := a.DB.QueryRow(`SELECT id, name, avatar, avatar_text, description, type, status, sort, created_by, created_at, updated_at, menus
		FROM subscription_accounts WHERE id = ?`, id).Scan(&sub.ID, &sub.Name, &sub.Avatar, &sub.AvatarText, &sub.Description,
		&sub.Type, &sub.Status, &sub.Sort, &sub.CreatedBy, &sub.CreatedAt, &sub.UpdatedAt, &menus)
	if err != nil {
		return nil, err
	}
	if len(menus) > 0 {
		sub.Menus = json.RawMessage(menus)
	}
	if withModules {
		mods, err := a.loadSubscriptionModules(id, false)
		if err == nil {
			sub.Modules = mods
		}
	}
	return &sub, nil
}

func (a *App) loadSubscriptionModules(accountID int64, enabledOnly bool) ([]model.SubscriptionModule, error) {
	query := `SELECT id, account_id, type, title, content, image, link, extra, sort, enabled, created_at, updated_at
		FROM subscription_modules WHERE account_id = ?`
	if enabledOnly {
		query += " AND enabled = 1"
	}
	query += " ORDER BY sort ASC, id ASC"
	rows, err := a.DB.Query(query, accountID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := make([]model.SubscriptionModule, 0)
	for rows.Next() {
		var m model.SubscriptionModule
		var items []byte
		if err := rows.Scan(&m.ID, &m.AccountID, &m.Type, &m.Title, &m.Content, &m.Image, &m.Link,
			&items, &m.Sort, &m.Enabled, &m.CreatedAt, &m.UpdatedAt); err != nil {
			continue
		}
		if len(items) > 0 {
			m.Items = json.RawMessage(items)
		}
		list = append(list, m)
	}
	return list, rows.Err()
}

func (a *App) ListSubscriptions(c *gin.Context) {
	uid := currentUID(c)
	a.ensureSubscriptionConversations(uid)
	rows, err := a.DB.Query(`SELECT id, name, avatar, avatar_text, description, type, status, sort, created_by, created_at, updated_at, menus
		FROM subscription_accounts WHERE status = 1 ORDER BY sort ASC, id ASC`)
	if err != nil {
		util.ServerError(c, "读取订阅号失败")
		return
	}
	subs := make([]model.SubscriptionAccount, 0)
	for rows.Next() {
		var sub model.SubscriptionAccount
		var menus []byte
		if err := rows.Scan(&sub.ID, &sub.Name, &sub.Avatar, &sub.AvatarText, &sub.Description, &sub.Type, &sub.Status,
			&sub.Sort, &sub.CreatedBy, &sub.CreatedAt, &sub.UpdatedAt, &menus); err != nil {
			continue
		}
		if len(menus) > 0 {
			sub.Menus = json.RawMessage(menus)
		}
		_ = a.DB.QueryRow(`SELECT c.id FROM conversations c
			JOIN conversation_members cm ON cm.conversation_id = c.id
			WHERE c.subscription_id = ? AND cm.user_uid = ? ORDER BY c.id ASC LIMIT 1`, sub.ID, uid).Scan(&sub.ConversationID)
		subs = append(subs, sub)
	}
	rows.Close()
	util.OK(c, subs)
}

func (a *App) AdminListSubscriptions(c *gin.Context) {
	rows, err := a.DB.Query(`SELECT a.id, a.name, a.avatar, a.avatar_text, a.description, a.type, a.status, a.sort,
		a.created_by, a.created_at, a.updated_at,
		COALESCE((SELECT COUNT(*) FROM subscription_modules m WHERE m.account_id = a.id), 0),
		COALESCE((SELECT COUNT(DISTINCT cm.user_uid) FROM conversations c
			JOIN conversation_members cm ON cm.conversation_id = c.id
			WHERE c.subscription_id = a.id), 0)
		FROM subscription_accounts a ORDER BY a.sort ASC, a.id ASC`)
	if err != nil {
		util.ServerError(c, "读取订阅号失败")
		return
	}
	defer rows.Close()
	list := make([]model.SubscriptionAccount, 0)
	for rows.Next() {
		var s model.SubscriptionAccount
		if err := rows.Scan(&s.ID, &s.Name, &s.Avatar, &s.AvatarText, &s.Description, &s.Type, &s.Status, &s.Sort,
			&s.CreatedBy, &s.CreatedAt, &s.UpdatedAt, &s.ModuleCount, &s.UserCount); err != nil {
			continue
		}
		list = append(list, s)
	}
	util.OK(c, gin.H{"list": list, "total": len(list)})
}

func (a *App) AdminGetSubscription(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	sub, err := a.loadSubscription(id, true)
	if err != nil {
		util.NotFound(c, "订阅号不存在")
		return
	}
	_ = a.DB.QueryRow(`SELECT COUNT(DISTINCT cm.user_uid) FROM conversations c
		JOIN conversation_members cm ON cm.conversation_id = c.id WHERE c.subscription_id = ?`, id).Scan(&sub.UserCount)
	sub.ModuleCount = len(sub.Modules)
	util.OK(c, sub)
}

func normalizeSubscriptionAvatarText(raw string) (string, error) {
	value := strings.TrimSpace(raw)
	if value == "" {
		return "", nil
	}
	if len([]rune(value)) > 9 {
		return "", errors.New("文字头像最多 9 个字符")
	}
	return value, nil
}

type subscriptionReq struct {
	Name        string          `json:"name"`
	Avatar      string          `json:"avatar"`
	AvatarText  *string         `json:"avatar_text"`
	Description string          `json:"description"`
	Status      *int            `json:"status"`
	Sort        *int            `json:"sort"`
	Menus       json.RawMessage `json:"menus"`
}

func (a *App) AdminCreateSubscription(c *gin.Context) {
	var req subscriptionReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	req.Description = strings.TrimSpace(req.Description)
	if req.Name == "" || len([]rune(req.Name)) > 64 {
		util.BadRequest(c, "名称需为 1-64 个字符")
		return
	}
	if len([]rune(req.Description)) > 512 {
		util.BadRequest(c, "简介不能超过 512 个字符")
		return
	}
	avatarText := ""
	if req.AvatarText != nil {
		value, verr := normalizeSubscriptionAvatarText(*req.AvatarText)
		if verr != nil {
			util.BadRequest(c, verr.Error())
			return
		}
		avatarText = value
	}
	status := 1
	if req.Status != nil {
		status = *req.Status
	}
	if status != 0 && status != 1 {
		status = 1
	}
	sort := 0
	if req.Sort != nil {
		sort = *req.Sort
	}
	id, err := a.DB.InsertReturningID(`INSERT INTO subscription_accounts (name, avatar, avatar_text, description, type, status, sort, created_by)
		VALUES (?, ?, ?, ?, 'custom', ?, ?, ?)`, req.Name, strings.TrimSpace(req.Avatar), avatarText, req.Description, status, sort, currentUID(c))
	if err != nil {
		util.ServerError(c, "创建订阅号失败")
		return
	}
	sub, err := a.loadSubscription(id, false)
	if err != nil {
		util.ServerError(c, "读取订阅号失败")
		return
	}
	util.OK(c, sub)
}

func (a *App) AdminUpdateSubscription(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	current, err := a.loadSubscription(id, false)
	if err != nil {
		util.NotFound(c, "订阅号不存在")
		return
	}
	var req subscriptionReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	req.Description = strings.TrimSpace(req.Description)
	if req.Name == "" || len([]rune(req.Name)) > 64 {
		util.BadRequest(c, "名称需为 1-64 个字符")
		return
	}
	if len([]rune(req.Description)) > 512 {
		util.BadRequest(c, "简介不能超过 512 个字符")
		return
	}
	avatarText := current.AvatarText
	if req.AvatarText != nil {
		value, verr := normalizeSubscriptionAvatarText(*req.AvatarText)
		if verr != nil {
			util.BadRequest(c, verr.Error())
			return
		}
		avatarText = value
	}
	status := current.Status
	if req.Status != nil && (*req.Status == 0 || *req.Status == 1) {
		status = *req.Status
	}
	sort := current.Sort
	if req.Sort != nil {
		sort = *req.Sort
	}
	menus := current.Menus
	if len(bytes.TrimSpace(req.Menus)) > 0 {
		normalized, nerr := normalizeSubscriptionMenus(req.Menus)
		if nerr != nil {
			util.BadRequest(c, nerr.Error())
			return
		}
		menus = normalized
	}
	if len(menus) == 0 {
		menus = []byte("[]")
	}
	if _, err := a.DB.Exec(`UPDATE subscription_accounts SET name = ?, avatar = ?, avatar_text = ?, description = ?, status = ?, sort = ?, menus = ?::jsonb
		WHERE id = ?`, req.Name, strings.TrimSpace(req.Avatar), avatarText, req.Description, status, sort, string(menus), id); err != nil {
		util.ServerError(c, "保存订阅号失败")
		return
	}
	_, _ = a.DB.Exec("UPDATE conversations SET name = ?, avatar = ? WHERE subscription_id = ?", req.Name, strings.TrimSpace(req.Avatar), id)
	sub, err := a.loadSubscription(id, false)
	if err != nil {
		util.ServerError(c, "读取订阅号失败")
		return
	}
	util.OK(c, sub)
}

func (a *App) AdminDeleteSubscription(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	sub, err := a.loadSubscription(id, false)
	if err != nil {
		util.NotFound(c, "订阅号不存在")
		return
	}
	if sub.Type == "system" {
		util.BadRequest(c, "系统订阅号不能删除")
		return
	}
	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "删除订阅号失败")
		return
	}
	defer tx.Rollback()
	if _, err := tx.Exec(`DELETE FROM messages WHERE conversation_id IN
		(SELECT id FROM conversations WHERE subscription_id = ?)`, id); err != nil {
		util.ServerError(c, "删除订阅号失败")
		return
	}
	if _, err := tx.Exec(`DELETE FROM conversation_members WHERE conversation_id IN
		(SELECT id FROM conversations WHERE subscription_id = ?)`, id); err != nil {
		util.ServerError(c, "删除订阅号失败")
		return
	}
	if _, err := tx.Exec("DELETE FROM conversations WHERE subscription_id = ?", id); err != nil {
		util.ServerError(c, "删除订阅号失败")
		return
	}
	if _, err := tx.Exec("DELETE FROM subscription_modules WHERE account_id = ?", id); err != nil {
		util.ServerError(c, "删除订阅号失败")
		return
	}
	if _, err := tx.Exec("DELETE FROM subscription_accounts WHERE id = ?", id); err != nil {
		util.ServerError(c, "删除订阅号失败")
		return
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "删除订阅号失败")
		return
	}
	util.OK(c, nil)
}

type subscriptionModuleReq struct {
	Type    string          `json:"type"`
	Title   string          `json:"title"`
	Content string          `json:"content"`
	Image   string          `json:"image"`
	Link    string          `json:"link"`
	Items   json.RawMessage `json:"items"`
	Sort    int             `json:"sort"`
	Enabled *int            `json:"enabled"`
}

type saveModulesReq struct {
	Modules []subscriptionModuleReq `json:"modules"`
}

func (a *App) AdminSaveSubscriptionModules(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if _, err := a.loadSubscription(id, false); err != nil {
		util.NotFound(c, "订阅号不存在")
		return
	}
	var req saveModulesReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	if len(req.Modules) > 50 {
		util.BadRequest(c, "模块不能超过 50 个")
		return
	}
	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "保存模块失败")
		return
	}
	defer tx.Rollback()
	if _, err := tx.Exec("DELETE FROM subscription_modules WHERE account_id = ?", id); err != nil {
		util.ServerError(c, "保存模块失败")
		return
	}
	for i, m := range req.Modules {
		m.Type = strings.TrimSpace(m.Type)
		if !validSubscriptionModuleType(m.Type) {
			util.BadRequest(c, "模块类型不正确")
			return
		}
		m.Title = strings.TrimSpace(m.Title)
		m.Content = strings.TrimSpace(m.Content)
		if len([]rune(m.Title)) > 128 {
			util.BadRequest(c, "模块标题过长")
			return
		}
		if len([]rune(m.Content)) > 4000 {
			util.BadRequest(c, "模块内容过长")
			return
		}
		if len(m.Items) > 0 && !json.Valid(m.Items) {
			util.BadRequest(c, "模块数据格式不正确")
			return
		}
		enabled := 1
		if m.Enabled != nil && *m.Enabled == 0 {
			enabled = 0
		}
		sort := m.Sort
		if sort == 0 {
			sort = i
		}
		if _, err := tx.Exec(`INSERT INTO subscription_modules
			(account_id, type, title, content, image, link, extra, sort, enabled)
			VALUES (?, ?, ?, ?, ?, ?, ?::jsonb, ?, ?)`,
			id, m.Type, m.Title, m.Content, strings.TrimSpace(m.Image), strings.TrimSpace(m.Link),
			nullableJSON(m.Items), sort, enabled); err != nil {
			util.ServerError(c, "保存模块失败")
			return
		}
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "保存模块失败")
		return
	}
	sub, err := a.loadSubscription(id, true)
	if err != nil {
		util.ServerError(c, "读取模块失败")
		return
	}
	sub.ModuleCount = len(sub.Modules)
	util.OK(c, sub)
}

type pushSubscriptionReq struct {
	Title   string `json:"title"`
	Content string `json:"content"`
}

func (a *App) AdminPushSubscription(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	sub, err := a.loadSubscription(id, false)
	if err != nil {
		util.NotFound(c, "订阅号不存在")
		return
	}
	var req pushSubscriptionReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Title = strings.TrimSpace(req.Title)
	req.Content = strings.TrimSpace(req.Content)
	if req.Content == "" || len([]rune(req.Content)) > 4000 {
		util.BadRequest(c, "内容需为 1-4000 个字符")
		return
	}
	if len([]rune(req.Title)) > 120 {
		util.BadRequest(c, "标题不能超过 120 个字符")
		return
	}
	text := req.Content
	if req.Title != "" {
		text = req.Title + "\n" + req.Content
	}
	extra, _ := json.Marshal(gin.H{"subscription": true, "subscription_id": id, "title": req.Title})
	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "推送消息失败")
		return
	}
	defer tx.Rollback()
	uidRows, err := tx.Query("SELECT uid FROM users WHERE status = 1")
	if err != nil {
		util.ServerError(c, "读取用户失败")
		return
	}
	var uids []int
	for uidRows.Next() {
		var uid int
		if err := uidRows.Scan(&uid); err == nil {
			uids = append(uids, uid)
		}
	}
	uidRows.Close()
	sent := 0
	for _, uid := range uids {
		convID, err := ensureSubscriptionConversation(tx, uid, *sub)
		if err != nil {
			continue
		}
		if _, err := tx.Exec(`INSERT INTO messages (conversation_id, sender_uid, type, content, extra)
			VALUES (?, 0, 'text', ?, ?::jsonb)`, convID, text, string(extra)); err != nil {
			continue
		}
		_, _ = tx.Exec("UPDATE conversations SET updated_at = NOW() WHERE id = ?", convID)
		sent++
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "推送消息失败")
		return
	}
	util.OK(c, gin.H{"sent": sent})
}
