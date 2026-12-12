package api

import (
	"database/sql"
	"encoding/json"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

type Notice struct {
	ID          int64     `json:"id"`
	Title       string    `json:"title"`
	Content     string    `json:"content"`
	TargetGroup string    `json:"target_group"`
	UserCount   int       `json:"user_count"`
	CreatedBy   int       `json:"created_by"`
	CreatedAt   time.Time `json:"created_at"`
	Sites       string    `json:"sites"`
}

func (a *App) AdminListNotices(c *gin.Context) {
	page := atoiDefault(c.Query("page"), 1)
	size := atoiDefault(c.Query("size"), 20)
	if page < 1 {
		page = 1
	}
	if size < 1 || size > 100 {
		size = 20
	}
	var total int
	if err := a.DB.QueryRow("SELECT COUNT(*) FROM notices").Scan(&total); err != nil {
		util.ServerError(c, "读取通知失败")
		return
	}
	agg := "GROUP_CONCAT(k.name ORDER BY k.name SEPARATOR '、')"
	if a.DB.Dialect() == "postgres" {
		agg = "STRING_AGG(k.name, '、' ORDER BY k.name)"
	}
	rows, err := a.DB.Query(`SELECT n.id, n.title, n.content, n.target_group, n.user_count, n.created_by, n.created_at,
		COALESCE((SELECT `+agg+` FROM notice_sites ns
			JOIN api_keys k ON k.id = ns.api_key_id WHERE ns.notice_id = n.id), '') AS sites
		FROM notices n ORDER BY n.id DESC LIMIT ? OFFSET ?`, size, (page-1)*size)
	if err != nil {
		util.ServerError(c, "读取通知失败")
		return
	}
	defer rows.Close()
	list := make([]Notice, 0)
	for rows.Next() {
		var n Notice
		if err := rows.Scan(&n.ID, &n.Title, &n.Content, &n.TargetGroup, &n.UserCount, &n.CreatedBy, &n.CreatedAt, &n.Sites); err != nil {
			continue
		}
		list = append(list, n)
	}
	util.OK(c, gin.H{"list": list, "total": total, "page": page, "size": size})
}

type createNoticeReq struct {
	Title       string  `json:"title"`
	Content     string  `json:"content"`
	TargetGroup string  `json:"target_group"`
	SendUsers   *bool   `json:"send_users"`
	SiteIDs     []int64 `json:"site_ids"`
}

func (a *App) AdminCreateNotice(c *gin.Context) {
	var req createNoticeReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Title = strings.TrimSpace(req.Title)
	req.Content = strings.TrimSpace(req.Content)
	if req.Title == "" || len([]rune(req.Title)) > 120 {
		util.BadRequest(c, "标题需为 1-120 个字符")
		return
	}
	if req.Content == "" || len([]rune(req.Content)) > 4000 {
		util.BadRequest(c, "内容需为 1-4000 个字符")
		return
	}
	if req.TargetGroup == "" {
		req.TargetGroup = "all"
	}
	if !validTargetGroup(req.TargetGroup) {
		util.BadRequest(c, "推送分组不正确")
		return
	}
	sendUsers := true
	if req.SendUsers != nil {
		sendUsers = *req.SendUsers
	}
	siteIDs := make([]int64, 0, len(req.SiteIDs))
	seen := map[int64]bool{}
	for _, id := range req.SiteIDs {
		if id <= 0 || seen[id] {
			continue
		}
		seen[id] = true
		siteIDs = append(siteIDs, id)
	}
	if len(siteIDs) > 50 {
		util.BadRequest(c, "选择的网站过多")
		return
	}
	if !sendUsers && len(siteIDs) == 0 {
		util.BadRequest(c, "请至少选择一个推送对象")
		return
	}

	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "发送通知失败")
		return
	}
	committed := false
	defer func() {
		if !committed {
			_ = tx.Rollback()
		}
	}()

	for _, id := range siteIDs {
		var allowed int
		if err := tx.QueryRow("SELECT allow_notice FROM api_keys WHERE id = ?", id).Scan(&allowed); err != nil {
			util.BadRequest(c, "推送网站不存在")
			return
		}
		if allowed != 1 {
			util.BadRequest(c, "所选网站未获得系统消息推送授权")
			return
		}
	}

	userCount := 0
	if sendUsers {
		var err error
		if req.TargetGroup == "all" {
			err = tx.QueryRow("SELECT COUNT(*) FROM users WHERE status = 1").Scan(&userCount)
		} else {
			err = tx.QueryRow("SELECT COUNT(*) FROM users WHERE status = 1 AND user_group = ?", req.TargetGroup).Scan(&userCount)
		}
		if err != nil {
			util.ServerError(c, "读取用户失败")
			return
		}
	}

	noticeID, err := tx.InsertReturningID(`INSERT INTO notices (title, content, target_group, user_count, created_by) VALUES (?, ?, ?, ?, ?)`,
		req.Title, req.Content, req.TargetGroup, userCount, currentUID(c))
	if err != nil {
		util.ServerError(c, "保存通知失败")
		return
	}

	for _, id := range siteIDs {
		if _, err := tx.Exec("INSERT INTO notice_sites (notice_id, api_key_id) VALUES (?, ?)", noticeID, id); err != nil {
			util.ServerError(c, "保存推送网站失败")
			return
		}
	}

	if sendUsers {
		uidRows, err := func() (*sql.Rows, error) {
			if req.TargetGroup == "all" {
				return tx.Query("SELECT uid FROM users WHERE status = 1")
			}
			return tx.Query("SELECT uid FROM users WHERE status = 1 AND user_group = ?", req.TargetGroup)
		}()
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

		extra, _ := json.Marshal(gin.H{"system": true, "title": req.Title, "notice_id": noticeID})
		text := req.Title + "\n" + req.Content
		var systemSubID sql.NullInt64
		_ = tx.QueryRow("SELECT id FROM subscription_accounts WHERE type = 'system' ORDER BY id ASC LIMIT 1").Scan(&systemSubID)
		for _, uid := range uids {
			var convID int64
			err := tx.QueryRow(`SELECT c.id FROM conversations c JOIN conversation_members cm ON cm.conversation_id = c.id
				WHERE c.type = 'system' AND cm.user_uid = ? ORDER BY c.id ASC LIMIT 1`, uid).Scan(&convID)
			if err == sql.ErrNoRows {
				convID, err = tx.InsertReturningID("INSERT INTO conversations (type, name, owner_uid, subscription_id) VALUES ('system', '系统消息', ?, ?)", uid, systemSubID)
				if err != nil {
					util.ServerError(c, "创建系统通知会话失败")
					return
				}
				if _, err := tx.Exec("INSERT INTO conversation_members (conversation_id, user_uid, role) VALUES (?, ?, 'member')", convID, uid); err != nil {
					util.ServerError(c, "创建系统通知会话失败")
					return
				}
			} else if err != nil {
				util.ServerError(c, "读取系统通知会话失败")
				return
			} else if systemSubID.Valid {
				_, _ = tx.Exec("UPDATE conversations SET subscription_id = ? WHERE id = ? AND subscription_id IS NULL", systemSubID.Int64, convID)
			}
			if _, err := tx.Exec("INSERT INTO messages (conversation_id, sender_uid, type, content, extra) VALUES (?, 0, 'system', ?, ?)",
				convID, text, string(extra)); err != nil {
				util.ServerError(c, "发送系统通知失败")
				return
			}
			if _, err := tx.Exec("UPDATE conversations SET updated_at = NOW() WHERE id = ?", convID); err != nil {
				util.ServerError(c, "更新系统通知会话失败")
				return
			}
		}
	}

	if err := tx.Commit(); err != nil {
		util.ServerError(c, "发送通知失败")
		return
	}
	committed = true
	util.OK(c, gin.H{"id": noticeID, "user_count": userCount, "site_count": len(siteIDs)})
}

func (a *App) AdminDeleteNotice(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if id <= 0 {
		util.BadRequest(c, "通知ID不正确")
		return
	}
	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "删除通知失败")
		return
	}
	if _, err := tx.Exec("DELETE FROM notice_sites WHERE notice_id = ?", id); err != nil {
		_ = tx.Rollback()
		util.ServerError(c, "删除通知失败")
		return
	}
	res, err := tx.Exec("DELETE FROM notices WHERE id = ?", id)
	if err != nil {
		_ = tx.Rollback()
		util.ServerError(c, "删除通知失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		_ = tx.Rollback()
		util.NotFound(c, "通知不存在")
		return
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "删除通知失败")
		return
	}
	util.OK(c, nil)
}

func (a *App) OpenNotices(c *gin.Context) {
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
	since := int64(atoiDefault(c.Query("since_id"), 0))
	limit := atoiDefault(c.Query("limit"), 50)
	if limit <= 0 || limit > 100 {
		limit = 50
	}
	rows, err := a.DB.Query(`SELECT n.id, n.title, n.content, n.created_at FROM notices n
		JOIN notice_sites ns ON ns.notice_id = n.id
		WHERE ns.api_key_id = ? AND n.id > ? ORDER BY n.id ASC LIMIT ?`, siteID, since, limit)
	if err != nil {
		util.ServerError(c, "读取通知失败")
		return
	}
	defer rows.Close()
	list := make([]gin.H, 0)
	for rows.Next() {
		var id int64
		var title, content string
		var createdAt time.Time
		if err := rows.Scan(&id, &title, &content, &createdAt); err == nil {
			list = append(list, gin.H{"id": id, "title": title, "content": content, "created_at": createdAt})
		}
	}
	util.OK(c, gin.H{"list": list})
}
