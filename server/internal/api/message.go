package api

import (
	"database/sql"
	"encoding/json"
	"strconv"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
	"github.com/zmvipcn/mm/server/internal/ws"
)

func (a *App) ListMessages(c *gin.Context) {
	convID, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	uid := currentUID(c)
	member, _, err := a.isConversationMember(convID, uid)
	if err != nil || !member {
		util.NotFound(c, "会话不存在")
		return
	}
	var clearedBefore int64
	_ = a.DB.QueryRow("SELECT cleared_before_id FROM conversation_members WHERE conversation_id = ? AND user_uid = ?", convID, uid).Scan(&clearedBefore)
	before, _ := strconv.ParseInt(c.Query("before_id"), 10, 64)
	days := atoiDefault(c.Query("days"), 0)
	limit := atoiDefault(c.Query("limit"), 30)
	if limit <= 0 || limit > 100 {
		limit = 30
	}
	if days > 0 && days <= 30 {
		if limit < 1000 {
			limit = 1000
		}
		rows, err := a.DB.Query(`SELECT m.id, m.conversation_id, m.sender_uid, COALESCE(u.nickname,'系统通知'), COALESCE(u.avatar,''), m.type, m.content, m.extra, m.created_at
			FROM messages m LEFT JOIN users u ON u.uid = m.sender_uid
			WHERE m.conversation_id = ? AND m.id > ? AND m.deleted = 0
			  AND m.created_at >= NOW() - (? * INTERVAL '1 day')
			ORDER BY m.id ASC LIMIT ?`, convID, clearedBefore, days, limit)
		if err != nil {
			util.ServerError(c, "读取消息失败")
			return
		}
		defer rows.Close()
		msgs := make([]model.Message, 0, 64)
		for rows.Next() {
			m, err := scanMessage(rows)
			if err != nil {
				continue
			}
			msgs = append(msgs, m)
		}
		util.OK(c, msgs)
		return
	}
	var rows *sql.Rows
	if before > 0 {
		rows, err = a.DB.Query(`SELECT m.id, m.conversation_id, m.sender_uid, COALESCE(u.nickname,'系统通知'), COALESCE(u.avatar,''), m.type, m.content, m.extra, m.created_at
			FROM messages m LEFT JOIN users u ON u.uid = m.sender_uid
			WHERE m.conversation_id = ? AND m.id < ? AND m.id > ? AND m.deleted = 0 ORDER BY m.id DESC LIMIT ?`, convID, before, clearedBefore, limit)
	} else {
		rows, err = a.DB.Query(`SELECT m.id, m.conversation_id, m.sender_uid, COALESCE(u.nickname,'系统通知'), COALESCE(u.avatar,''), m.type, m.content, m.extra, m.created_at
			FROM messages m LEFT JOIN users u ON u.uid = m.sender_uid
			WHERE m.conversation_id = ? AND m.id > ? AND m.deleted = 0 ORDER BY m.id DESC LIMIT ?`, convID, clearedBefore, limit)
	}
	if err != nil {
		util.ServerError(c, "读取消息失败")
		return
	}
	defer rows.Close()
	msgs := make([]model.Message, 0, limit)
	for rows.Next() {
		m, err := scanMessage(rows)
		if err != nil {
			continue
		}
		msgs = append(msgs, m)
	}
	for i, j := 0, len(msgs)-1; i < j; i, j = i+1, j-1 {
		msgs[i], msgs[j] = msgs[j], msgs[i]
	}
	util.OK(c, msgs)
}

type sendMessageReq struct {
	Type    string          `json:"type"`
	Content string          `json:"content"`
	Extra   json.RawMessage `json:"extra"`
}

func (a *App) SendMessage(c *gin.Context) {
	convID, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	member, _, err := a.isConversationMember(convID, currentUID(c))
	if err != nil || !member {
		util.NotFound(c, "会话不存在")
		return
	}
	var req sendMessageReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Type = strings.TrimSpace(req.Type)
	if req.Type == "" {
		req.Type = "text"
	}
	switch req.Type {
	case "text", "image", "file", "video", "sticker", "audio":
	default:
		util.BadRequest(c, "不支持的消息类型")
		return
	}
	req.Content = strings.TrimSpace(req.Content)
	if req.Content == "" {
		util.BadRequest(c, "消息内容不能为空")
		return
	}
	if len([]rune(req.Content)) > 5000 {
		util.BadRequest(c, "消息内容过长")
		return
	}

	msgID, err := a.DB.InsertReturningID(`INSERT INTO messages (conversation_id, sender_uid, type, content, extra) VALUES (?, ?, ?, ?, ?::jsonb)`,
		convID, currentUID(c), req.Type, req.Content, nullableJSON(req.Extra))
	if err != nil {
		util.ServerError(c, "发送消息失败")
		return
	}
	_, _ = a.DB.Exec("UPDATE conversations SET updated_at = NOW() WHERE id = ?", convID)
	_, _ = a.DB.Exec("UPDATE conversation_members SET last_read_message_id = ? WHERE conversation_id = ? AND user_uid = ?", msgID, convID, currentUID(c))

	row := a.DB.QueryRow(`SELECT m.id, m.conversation_id, m.sender_uid, COALESCE(u.nickname,'系统通知'), COALESCE(u.avatar,''), m.type, m.content, m.extra, m.created_at
		FROM messages m LEFT JOIN users u ON u.uid = m.sender_uid WHERE m.id = ?`, msgID)
	msg, err := scanMessage(row)
	if err != nil {
		util.ServerError(c, "读取消息失败")
		return
	}
	ids, _ := a.conversationMemberIDs(convID)
	a.Hub.SendToUsers(ids, ws.Event{Type: "message", Data: msg})
	recipients := make([]int, 0, len(ids))
	for _, uid := range ids {
		if uid != currentUID(c) {
			recipients = append(recipients, uid)
		}
	}
	if len(recipients) > 0 {
		title := strings.TrimSpace(msg.SenderName)
		if title == "" {
			title = "MM"
		}
		data := map[string]string{"conversation_id": strconv.FormatInt(convID, 10)}
		go a.nativePushToUsers(recipients, title, pushMessagePreview(msg.Type, msg.Content), data)
	}
	util.OK(c, msg)
}

type readReq struct {
	MessageID int64 `json:"message_id"`
}

func (a *App) MarkRead(c *gin.Context) {
	convID, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	member, _, err := a.isConversationMember(convID, currentUID(c))
	if err != nil || !member {
		util.NotFound(c, "会话不存在")
		return
	}
	var req readReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	if req.MessageID > 0 {
		_, _ = a.DB.Exec(`UPDATE conversation_members SET last_read_message_id = GREATEST(last_read_message_id, ?)
			WHERE conversation_id = ? AND user_uid = ?`, req.MessageID, convID, currentUID(c))
	}
	ids, _ := a.conversationMemberIDs(convID)
	a.Hub.SendToUsers(ids, ws.Event{Type: "read", Data: gin.H{
		"conversation_id": convID,
		"user_uid":        currentUID(c),
		"message_id":      req.MessageID,
	}})
	util.OK(c, nil)
}

func scanMessage(row interface{ Scan(...interface{}) error }) (model.Message, error) {
	var m model.Message
	var extra []byte
	err := row.Scan(&m.ID, &m.ConversationID, &m.SenderUID, &m.SenderName, &m.SenderAvatar, &m.Type, &m.Content, &extra, &m.CreatedAt)
	if err != nil {
		return m, err
	}
	if len(extra) > 0 {
		m.Extra = json.RawMessage(extra)
	}
	return m, nil
}

func nullableJSON(raw json.RawMessage) interface{} {
	if len(raw) == 0 {
		return nil
	}
	return []byte(raw)
}
