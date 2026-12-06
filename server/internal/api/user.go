package api

import (
	"context"
	"database/sql"
	"strconv"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
)

func (a *App) SearchUsers(c *gin.Context) {
	q := strings.TrimSpace(c.Query("q"))
	if q == "" {
		util.OK(c, []model.ContactUser{})
		return
	}
	like := "%" + q + "%"
	uid, _ := strconv.Atoi(q)
	rows, err := a.DB.Query(`SELECT uid, username, nickname, avatar, bio, role, user_group
		FROM users WHERE status = 1 AND uid <> ? AND (username LIKE ? OR nickname LIKE ? OR uid = ?)
		ORDER BY (uid = ?) DESC, uid ASC LIMIT 20`, currentUID(c), like, like, uid, uid)
	if err != nil {
		util.ServerError(c, "搜索失败")
		return
	}
	defer rows.Close()
	users := make([]model.ContactUser, 0)
	for rows.Next() {
		var u model.ContactUser
		if err := rows.Scan(&u.UID, &u.Username, &u.Nickname, &u.Avatar, &u.Bio, &u.Role, &u.UserGroup); err != nil {
			continue
		}
		u.Online = a.Cache.IsOnline(context.Background(), u.UID)
		users = append(users, u)
	}
	util.OK(c, users)
}

func (a *App) GetUser(c *gin.Context) {
	uid, err := strconv.Atoi(c.Param("uid"))
	if err != nil {
		util.BadRequest(c, "用户ID不正确")
		return
	}
	u, err := a.userByUID(uid)
	if err == sql.ErrNoRows {
		util.NotFound(c, "用户不存在")
		return
	}
	if err != nil {
		util.ServerError(c, "读取用户失败")
		return
	}
	var isFriend int
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM friendships WHERE user_uid = ? AND friend_uid = ?", currentUID(c), uid).Scan(&isFriend)
	util.OK(c, gin.H{
		"user":      u,
		"online":    a.Cache.IsOnline(context.Background(), uid),
		"is_friend": isFriend > 0,
	})
}

func (a *App) Presence(c *gin.Context) {
	raw := c.Query("uids")
	result := map[string]bool{}
	for _, part := range strings.Split(raw, ",") {
		uid, err := strconv.Atoi(strings.TrimSpace(part))
		if err != nil || uid <= 0 {
			continue
		}
		result[strconv.Itoa(uid)] = a.Cache.IsOnline(context.Background(), uid)
	}
	util.OK(c, result)
}
