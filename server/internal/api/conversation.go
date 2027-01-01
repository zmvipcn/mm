package api

import (
	"database/sql"
	"encoding/json"
	"fmt"
	"sort"
	"strconv"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
	"github.com/zmvipcn/mm/server/internal/ws"
)

func directKey(a, b int) string {
	if a > b {
		a, b = b, a
	}
	return fmt.Sprintf("%d_%d", a, b)
}

func (a *App) ensureDirectConversation(uid1, uid2 int) (int64, error) {
	key := directKey(uid1, uid2)
	var id int64
	err := a.DB.QueryRow("SELECT id FROM conversations WHERE direct_key = ?", key).Scan(&id)
	if err == nil {
		return id, nil
	}
	if err != sql.ErrNoRows {
		return 0, err
	}
	tx, err := a.DB.Begin()
	if err != nil {
		return 0, err
	}
	defer tx.Rollback()
	id, err = tx.InsertReturningID("INSERT INTO conversations (type, direct_key, owner_uid) VALUES ('direct', ?, 0)", key)
	if err != nil {
		if err2 := a.DB.QueryRow("SELECT id FROM conversations WHERE direct_key = ?", key).Scan(&id); err2 == nil {
			return id, nil
		}
		return 0, err
	}
	if _, err := tx.Exec("INSERT INTO conversation_members (conversation_id, user_uid, role) VALUES (?, ?, 'member'), (?, ?, 'member')", id, uid1, id, uid2); err != nil {
		return 0, err
	}
	return id, tx.Commit()
}

type createDirectReq struct {
	PeerUID int `json:"peer_uid"`
}

func (a *App) CreateDirectConversation(c *gin.Context) {
	var req createDirectReq
	if err := c.ShouldBindJSON(&req); err != nil || req.PeerUID <= 0 {
		util.BadRequest(c, "请选择聊天对象")
		return
	}
	if req.PeerUID == currentUID(c) {
		util.BadRequest(c, "不能和自己聊天")
		return
	}
	if _, err := a.userByUID(req.PeerUID); err != nil {
		util.NotFound(c, "用户不存在")
		return
	}
	id, err := a.ensureDirectConversation(currentUID(c), req.PeerUID)
	if err != nil {
		util.ServerError(c, "创建会话失败")
		return
	}
	conv, err := a.buildConversation(id, currentUID(c))
	if err != nil {
		util.ServerError(c, "读取会话失败")
		return
	}
	util.OK(c, conv)
}

type createGroupReq struct {
	Name       string `json:"name"`
	MemberUIDs []int  `json:"member_uids"`
}

func (a *App) CreateGroupConversation(c *gin.Context) {
	var req createGroupReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	if req.Name == "" || len(req.Name) > 64 {
		util.BadRequest(c, "群名称需为 1-64 个字符")
		return
	}
	members := uniqueInts(append(req.MemberUIDs, currentUID(c)))
	if len(members) < 2 {
		util.BadRequest(c, "群聊至少需要 2 位成员")
		return
	}
	if len(members) > 200 {
		util.BadRequest(c, "群成员不能超过 200 人")
		return
	}
	for _, uid := range members {
		if _, err := a.userByUID(uid); err != nil {
			util.BadRequest(c, fmt.Sprintf("成员 %d 不存在", uid))
			return
		}
	}
	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "创建群聊失败")
		return
	}
	defer tx.Rollback()
	convID, err := tx.InsertReturningID("INSERT INTO conversations (type, name, owner_uid) VALUES ('group', ?, ?)", req.Name, currentUID(c))
	if err != nil {
		util.ServerError(c, "创建群聊失败")
		return
	}
	for _, uid := range members {
		role := "member"
		if uid == currentUID(c) {
			role = "owner"
		}
		if _, err := tx.Exec("INSERT INTO conversation_members (conversation_id, user_uid, role) VALUES (?, ?, ?)", convID, uid, role); err != nil {
			util.ServerError(c, "创建群聊失败")
			return
		}
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "创建群聊失败")
		return
	}
	conv, err := a.buildConversation(convID, currentUID(c))
	if err != nil {
		util.ServerError(c, "读取群聊失败")
		return
	}
	a.Hub.SendToUsers(members, ws.Event{Type: "conversation", Data: conv})
	util.OK(c, conv)
}

func (a *App) ListConversations(c *gin.Context) {
	uid := currentUID(c)
	a.ensureSubscriptionConversations(uid)
	rows, err := a.DB.Query(`SELECT c.id FROM conversations c
		JOIN conversation_members cm ON cm.conversation_id = c.id
		LEFT JOIN subscription_accounts sa ON sa.id = c.subscription_id
		WHERE cm.user_uid = ? AND (c.subscription_id IS NULL OR sa.status = 1)
			AND EXISTS (SELECT 1 FROM messages m WHERE m.conversation_id = c.id AND m.deleted = 0 AND m.id > cm.cleared_before_id)
		ORDER BY c.updated_at DESC LIMIT 200`, uid)
	if err != nil {
		util.ServerError(c, "读取会话失败")
		return
	}
	defer rows.Close()
	var ids []int64
	for rows.Next() {
		var id int64
		if err := rows.Scan(&id); err == nil {
			ids = append(ids, id)
		}
	}
	convs := make([]model.Conversation, 0, len(ids))
	for _, id := range ids {
		conv, err := a.buildConversation(id, uid)
		if err == nil && conv != nil {
			convs = append(convs, *conv)
		}
	}
	util.OK(c, convs)
}

func (a *App) DeleteConversation(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	uid := currentUID(c)
	member, _, err := a.isConversationMember(id, uid)
	if err != nil || !member {
		util.NotFound(c, "会话不存在")
		return
	}
	var maxID int64
	_ = a.DB.QueryRow("SELECT COALESCE(MAX(id), 0) FROM messages WHERE conversation_id = ?", id).Scan(&maxID)
	if _, err := a.DB.Exec(`UPDATE conversation_members
		SET cleared_before_id = GREATEST(cleared_before_id, ?),
		    last_read_message_id = GREATEST(last_read_message_id, ?)
		WHERE conversation_id = ? AND user_uid = ?`, maxID, maxID, id, uid); err != nil {
		util.ServerError(c, "删除会话失败")
		return
	}
	a.Hub.SendToUser(uid, ws.Event{Type: "conversation_deleted", Data: gin.H{"conversation_id": id}})
	util.OK(c, nil)
}

func (a *App) GetConversation(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	member, _, err := a.isConversationMember(id, currentUID(c))
	if err != nil || !member {
		util.NotFound(c, "会话不存在")
		return
	}
	conv, err := a.buildConversation(id, currentUID(c))
	if err != nil {
		util.ServerError(c, "读取会话失败")
		return
	}
	util.OK(c, conv)
}

func (a *App) buildConversation(id int64, viewer int) (*model.Conversation, error) {
	var conv model.Conversation
	var directKey sql.NullString
	var subscriptionID sql.NullInt64
	err := a.DB.QueryRow(`SELECT id, type, name, avatar, owner_uid, announcement, created_at, updated_at, direct_key, subscription_id
		FROM conversations WHERE id = ?`, id).Scan(&conv.ID, &conv.Type, &conv.Name, &conv.Avatar, &conv.OwnerUID, &conv.Announcement, &conv.CreatedAt, &conv.UpdatedAt, &directKey, &subscriptionID)
	if err != nil {
		return nil, err
	}
	if subscriptionID.Valid {
		conv.SubscriptionID = subscriptionID.Int64
		if sub, serr := a.loadSubscription(subscriptionID.Int64, true); serr == nil {
			conv.Subscription = sub
			if sub.Name != "" {
				conv.Name = sub.Name
			}
			if sub.Avatar != "" {
				conv.Avatar = sub.Avatar
			}
		}
	}
	var clearedBefore int64
	_ = a.DB.QueryRow("SELECT role, last_read_message_id, cleared_before_id FROM conversation_members WHERE conversation_id = ? AND user_uid = ?", id, viewer).Scan(&conv.MyRole, &conv.LastReadMessageID, &clearedBefore)
	if clearedBefore > conv.LastReadMessageID {
		conv.LastReadMessageID = clearedBefore
	}
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM conversation_members WHERE conversation_id = ?", id).Scan(&conv.MemberCount)
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM messages WHERE conversation_id = ? AND id > ? AND sender_uid <> ? AND deleted = 0", id, conv.LastReadMessageID, viewer).Scan(&conv.UnreadCount)

	last, err := a.lastMessage(id)
	if err == nil && last.ID > clearedBefore {
		conv.LastMessage = last
	}
	members, err := a.conversationMembers(id)
	if err == nil {
		conv.Members = members
		if conv.Type == "direct" {
			for i := range members {
				if members[i].UID != viewer {
					peer := members[i]
					conv.Peer = &peer
					if conv.Name == "" {
						conv.Name = peer.Nickname
					}
					if conv.Avatar == "" {
						conv.Avatar = peer.Avatar
					}
					break
				}
			}
		}
	}
	return &conv, nil
}

func (a *App) lastMessage(convID int64) (*model.Message, error) {
	row := a.DB.QueryRow(`SELECT m.id, m.conversation_id, m.sender_uid, COALESCE(u.nickname,'系统通知'), COALESCE(u.avatar,''), m.type, m.content, m.extra, m.created_at
		FROM messages m LEFT JOIN users u ON u.uid = m.sender_uid
		WHERE m.conversation_id = ? AND m.deleted = 0 ORDER BY m.id DESC LIMIT 1`, convID)
	var m model.Message
	var extra []byte
	err := row.Scan(&m.ID, &m.ConversationID, &m.SenderUID, &m.SenderName, &m.SenderAvatar, &m.Type, &m.Content, &extra, &m.CreatedAt)
	if err != nil {
		return nil, err
	}
	if len(extra) > 0 {
		m.Extra = json.RawMessage(extra)
	}
	return &m, nil
}

func (a *App) conversationMembers(convID int64) ([]model.ContactUser, error) {
	rows, err := a.DB.Query(`SELECT u.uid, u.username, u.nickname, u.avatar, u.bio, u.role, u.user_group
		FROM conversation_members cm JOIN users u ON u.uid = cm.user_uid
		WHERE cm.conversation_id = ? ORDER BY cm.role = 'owner' DESC, cm.joined_at ASC`, convID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var members []model.ContactUser
	for rows.Next() {
		var m model.ContactUser
		if err := rows.Scan(&m.UID, &m.Username, &m.Nickname, &m.Avatar, &m.Bio, &m.Role, &m.UserGroup); err != nil {
			continue
		}
		m.Online = a.Hub.IsOnline(m.UID)
		members = append(members, m)
	}
	return members, rows.Err()
}

type membersReq struct {
	MemberUIDs []int `json:"member_uids"`
}

func (a *App) AddGroupMembers(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	member, role, err := a.isConversationMember(id, currentUID(c))
	if err != nil || !member {
		util.NotFound(c, "会话不存在")
		return
	}
	if role != "owner" && role != "admin" {
		util.Forbidden(c, "只有群主或管理员可以添加成员")
		return
	}
	var req membersReq
	if err := c.ShouldBindJSON(&req); err != nil || len(req.MemberUIDs) == 0 {
		util.BadRequest(c, "请选择要添加的成员")
		return
	}
	var added []int
	for _, uid := range uniqueInts(req.MemberUIDs) {
		if _, err := a.userByUID(uid); err != nil {
			continue
		}
		res, err := a.DB.Exec("INSERT INTO conversation_members (conversation_id, user_uid, role) VALUES (?, ?, 'member') ON CONFLICT (conversation_id, user_uid) DO NOTHING", id, uid)
		if err == nil {
			if n, _ := res.RowsAffected(); n > 0 {
				added = append(added, uid)
			}
		}
	}
	if len(added) > 0 {
		ids, _ := a.conversationMemberIDs(id)
		conv, _ := a.buildConversation(id, currentUID(c))
		a.Hub.SendToUsers(ids, ws.Event{Type: "conversation", Data: conv})
	}
	util.OK(c, gin.H{"added": added})
}

func (a *App) RemoveGroupMember(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	target, _ := strconv.Atoi(c.Param("uid"))
	member, role, err := a.isConversationMember(id, currentUID(c))
	if err != nil || !member {
		util.NotFound(c, "会话不存在")
		return
	}
	if role != "owner" && role != "admin" && target != currentUID(c) {
		util.Forbidden(c, "没有权限移除成员")
		return
	}
	if target == currentUID(c) {
		a.leaveConversation(id, currentUID(c))
		util.OK(c, nil)
		return
	}
	if _, err := a.DB.Exec("DELETE FROM conversation_members WHERE conversation_id = ? AND user_uid = ?", id, target); err != nil {
		util.ServerError(c, "移除成员失败")
		return
	}
	ids, _ := a.conversationMemberIDs(id)
	a.Hub.SendToUsers(ids, ws.Event{Type: "conversation_updated", Data: gin.H{"conversation_id": id}})
	util.OK(c, nil)
}

func (a *App) LeaveGroup(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	member, _, err := a.isConversationMember(id, currentUID(c))
	if err != nil || !member {
		util.NotFound(c, "会话不存在")
		return
	}
	a.leaveConversation(id, currentUID(c))
	util.OK(c, nil)
}

func (a *App) leaveConversation(id int64, uid int) {
	var owner int
	_ = a.DB.QueryRow("SELECT owner_uid FROM conversations WHERE id = ?", id).Scan(&owner)
	_, _ = a.DB.Exec("DELETE FROM conversation_members WHERE conversation_id = ? AND user_uid = ?", id, uid)
	if owner == uid {
		var next int
		if err := a.DB.QueryRow("SELECT user_uid FROM conversation_members WHERE conversation_id = ? ORDER BY joined_at ASC LIMIT 1", id).Scan(&next); err == nil {
			_, _ = a.DB.Exec("UPDATE conversations SET owner_uid = ? WHERE id = ?", next, id)
			_, _ = a.DB.Exec("UPDATE conversation_members SET role = 'owner' WHERE conversation_id = ? AND user_uid = ?", id, next)
		}
	}
	ids, _ := a.conversationMemberIDs(id)
	a.Hub.SendToUsers(ids, ws.Event{Type: "conversation_updated", Data: gin.H{"conversation_id": id}})
}

func uniqueInts(in []int) []int {
	seen := map[int]bool{}
	out := make([]int, 0, len(in))
	for _, v := range in {
		if v <= 0 || seen[v] {
			continue
		}
		seen[v] = true
		out = append(out, v)
	}
	sort.Ints(out)
	return out
}
