package api

import (
	"database/sql"
	"strconv"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
	"github.com/zmvipcn/mm/server/internal/ws"
)

func (a *App) listFriends(uid int) ([]model.ContactUser, error) {
	rows, err := a.DB.Query(`SELECT u.uid, u.username, u.nickname, u.avatar, u.bio, u.role, u.user_group, f.remark
		FROM friendships f JOIN users u ON u.uid = f.friend_uid
		WHERE f.user_uid = ? AND u.status = 1 ORDER BY u.nickname ASC`, uid)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	friends := make([]model.ContactUser, 0)
	for rows.Next() {
		var u model.ContactUser
		if err := rows.Scan(&u.UID, &u.Username, &u.Nickname, &u.Avatar, &u.Bio, &u.Role, &u.UserGroup, &u.Remark); err != nil {
			continue
		}
		u.Online = a.Hub.IsOnline(u.UID)
		friends = append(friends, u)
	}
	return friends, rows.Err()
}

func (a *App) ListFriends(c *gin.Context) {
	friends, err := a.listFriends(currentUID(c))
	if err != nil {
		util.ServerError(c, "读取好友失败")
		return
	}
	util.OK(c, friends)
}

func (a *App) ListFriendRequests(c *gin.Context) {
	uid := currentUID(c)
	incoming, err := a.friendRequests("to_uid", uid)
	if err != nil {
		util.ServerError(c, "读取好友申请失败")
		return
	}
	outgoing, err := a.friendRequests("from_uid", uid)
	if err != nil {
		util.ServerError(c, "读取好友申请失败")
		return
	}
	util.OK(c, gin.H{"incoming": incoming, "outgoing": outgoing})
}

func (a *App) friendRequests(column string, uid int) ([]model.FriendRequest, error) {
	query := `SELECT id, from_uid, to_uid, message, status, created_at FROM friend_requests
		WHERE ` + column + ` = ? AND status = 'pending' ORDER BY created_at DESC LIMIT 50`
	rows, err := a.DB.Query(query, uid)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	list := make([]model.FriendRequest, 0)
	for rows.Next() {
		var r model.FriendRequest
		if err := rows.Scan(&r.ID, &r.FromUID, &r.ToUID, &r.Message, &r.Status, &r.CreatedAt); err != nil {
			continue
		}
		if r.FromUID == uid {
			r.ToUser, _ = a.userByUID(r.ToUID)
		} else {
			r.FromUser, _ = a.userByUID(r.FromUID)
		}
		list = append(list, r)
	}
	return list, rows.Err()
}

type friendRequestReq struct {
	ToUID   int    `json:"to_uid"`
	Message string `json:"message"`
}

func (a *App) SendFriendRequest(c *gin.Context) {
	var req friendRequestReq
	if err := c.ShouldBindJSON(&req); err != nil || req.ToUID <= 0 {
		util.BadRequest(c, "请选择要添加的用户")
		return
	}
	if req.ToUID == currentUID(c) {
		util.BadRequest(c, "不能添加自己为好友")
		return
	}
	if _, err := a.userByUID(req.ToUID); err != nil {
		util.NotFound(c, "用户不存在")
		return
	}
	var isFriend int
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM friendships WHERE user_uid = ? AND friend_uid = ?", currentUID(c), req.ToUID).Scan(&isFriend)
	if isFriend > 0 {
		util.BadRequest(c, "对方已经是你的好友")
		return
	}
	var reverseID int64
	err := a.DB.QueryRow("SELECT id FROM friend_requests WHERE from_uid = ? AND to_uid = ? AND status = 'pending'", req.ToUID, currentUID(c)).Scan(&reverseID)
	if err == nil {
		a.acceptFriendRequest(reverseID, currentUID(c))
		util.OK(c, gin.H{"status": "accepted"})
		return
	}

	msg := strings.TrimSpace(req.Message)
	if len([]rune(msg)) > 100 {
		msg = string([]rune(msg)[:100])
	}
	_, err = a.DB.Exec(`INSERT INTO friend_requests (from_uid, to_uid, message, status) VALUES (?, ?, ?, 'pending')
		ON CONFLICT (from_uid, to_uid) DO UPDATE SET message = EXCLUDED.message, status = 'pending', created_at = NOW()`,
		currentUID(c), req.ToUID, msg)
	if err != nil {
		util.ServerError(c, "发送好友申请失败")
		return
	}
	var requestID int64
	_ = a.DB.QueryRow("SELECT id FROM friend_requests WHERE from_uid = ? AND to_uid = ?", currentUID(c), req.ToUID).Scan(&requestID)
	fromUser, _ := a.userByUID(currentUID(c))
	a.Hub.SendToUser(req.ToUID, ws.Event{Type: "friend_request", Data: gin.H{
		"id":        requestID,
		"from_uid":  currentUID(c),
		"to_uid":    req.ToUID,
		"message":   msg,
		"from_user": fromUser,
	}})
	util.OK(c, gin.H{"status": "pending"})
}

func (a *App) AcceptFriendRequest(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if err := a.acceptFriendRequest(id, currentUID(c)); err != nil {
		util.Fail(c, 400, err.Error())
		return
	}
	util.OK(c, nil)
}

func (a *App) acceptFriendRequest(id int64, uid int) error {
	var fromUID, toUID int
	var status string
	err := a.DB.QueryRow("SELECT from_uid, to_uid, status FROM friend_requests WHERE id = ?", id).Scan(&fromUID, &toUID, &status)
	if err == sql.ErrNoRows {
		return errText("好友申请不存在")
	}
	if err != nil {
		return err
	}
	if toUID != uid || status != "pending" {
		return errText("无权处理该申请")
	}
	tx, err := a.DB.Begin()
	if err != nil {
		return err
	}
	defer tx.Rollback()
	if _, err := tx.Exec("UPDATE friend_requests SET status = 'accepted' WHERE id = ?", id); err != nil {
		return err
	}
	if _, err := tx.Exec(`INSERT INTO friendships (user_uid, friend_uid) VALUES (?, ?), (?, ?)
		ON CONFLICT (user_uid, friend_uid) DO NOTHING`, fromUID, toUID, toUID, fromUID); err != nil {
		return err
	}
	if err := tx.Commit(); err != nil {
		return err
	}
	convID, _ := a.ensureDirectConversation(fromUID, toUID)
	a.Hub.SendToUser(fromUID, ws.Event{Type: "friend_accepted", Data: gin.H{"uid": toUID, "conversation_id": convID}})
	a.Hub.SendToUser(toUID, ws.Event{Type: "friend_accepted", Data: gin.H{"uid": fromUID, "conversation_id": convID}})
	return nil
}

func (a *App) RejectFriendRequest(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	res, err := a.DB.Exec("UPDATE friend_requests SET status = 'rejected' WHERE id = ? AND to_uid = ? AND status = 'pending'", id, currentUID(c))
	if err != nil {
		util.ServerError(c, "处理失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "好友申请不存在")
		return
	}
	util.OK(c, nil)
}

func (a *App) DeleteFriend(c *gin.Context) {
	friendUID, _ := strconv.Atoi(c.Param("uid"))
	_, err := a.DB.Exec("DELETE FROM friendships WHERE (user_uid = ? AND friend_uid = ?) OR (user_uid = ? AND friend_uid = ?)",
		currentUID(c), friendUID, friendUID, currentUID(c))
	if err != nil {
		util.ServerError(c, "删除好友失败")
		return
	}
	util.OK(c, nil)
}

type errText string

func (e errText) Error() string { return string(e) }
