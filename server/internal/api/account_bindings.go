package api

import (
	"strconv"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

const maxAccountBindings = 2

type boundAccount struct {
	UID      int    `json:"uid"`
	Username string `json:"username"`
	Nickname string `json:"nickname"`
	Avatar   string `json:"avatar"`
}

// ListAccountBindings returns the accounts the current user has bound.
func (a *App) ListAccountBindings(c *gin.Context) {
	uid := currentUID(c)
	rows, err := a.DB.Query(`SELECT b.bound_uid, u.username, u.nickname, u.avatar
		FROM account_bindings b
		JOIN users u ON u.uid = b.bound_uid
		WHERE b.user_uid = ?
		ORDER BY b.created_at ASC`, uid)
	if err != nil {
		util.ServerError(c, "读取绑定账号失败")
		return
	}
	defer rows.Close()

	list := make([]boundAccount, 0, maxAccountBindings)
	for rows.Next() {
		var item boundAccount
		if err := rows.Scan(&item.UID, &item.Username, &item.Nickname, &item.Avatar); err != nil {
			util.ServerError(c, "读取绑定账号失败")
			return
		}
		list = append(list, item)
	}
	util.OK(c, gin.H{"list": list, "max": maxAccountBindings})
}

// BindAccount binds the given account after verifying its password.
func (a *App) BindAccount(c *gin.Context) {
	var req struct {
		Account  string `json:"account"`
		Password string `json:"password"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Account = strings.TrimSpace(req.Account)
	if req.Account == "" || req.Password == "" {
		util.BadRequest(c, "请输入要绑定的账号和密码")
		return
	}

	self := currentUID(c)
	target, status, message := a.authenticate(req.Account, req.Password)
	if target == nil {
		util.Fail(c, status, message)
		return
	}
	if target.UID == self {
		util.BadRequest(c, "不能绑定当前账号")
		return
	}

	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "绑定失败")
		return
	}
	defer tx.Rollback()

	low, high := self, target.UID
	if low > high {
		low, high = high, low
	}
	lockRows, err := tx.Query(`SELECT uid FROM users WHERE uid IN (?, ?) ORDER BY uid FOR UPDATE`, low, high)
	if err != nil {
		util.ServerError(c, "绑定失败")
		return
	}
	lockRows.Close()

	var exists int
	if err := tx.QueryRow(`SELECT COUNT(*) FROM account_bindings WHERE user_uid = ? AND bound_uid = ?`,
		self, target.UID).Scan(&exists); err != nil {
		util.ServerError(c, "绑定失败")
		return
	}

	if exists == 0 {
		var selfCount, targetCount int
		if err := tx.QueryRow(`SELECT COUNT(*) FROM account_bindings WHERE user_uid = ?`, self).Scan(&selfCount); err != nil {
			util.ServerError(c, "绑定失败")
			return
		}
		if selfCount >= maxAccountBindings {
			util.BadRequest(c, "当前账号最多绑定 2 个账号")
			return
		}
		if err := tx.QueryRow(`SELECT COUNT(*) FROM account_bindings WHERE user_uid = ?`, target.UID).Scan(&targetCount); err != nil {
			util.ServerError(c, "绑定失败")
			return
		}
		if targetCount >= maxAccountBindings {
			util.BadRequest(c, "对方账号已绑定 2 个账号")
			return
		}
	}

	if _, err := tx.Exec(`INSERT INTO account_bindings (user_uid, bound_uid, bound_username)
		VALUES (?, ?, ?) ON CONFLICT (user_uid, bound_uid) DO NOTHING`, self, target.UID, target.Username); err != nil {
		util.ServerError(c, "绑定失败")
		return
	}
	me, err := a.userByUID(self)
	if err != nil {
		util.ServerError(c, "读取账号失败")
		return
	}
	if _, err := tx.Exec(`INSERT INTO account_bindings (user_uid, bound_uid, bound_username)
		VALUES (?, ?, ?) ON CONFLICT (user_uid, bound_uid) DO NOTHING`, target.UID, self, me.Username); err != nil {
		util.ServerError(c, "绑定失败")
		return
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "绑定失败")
		return
	}

	util.OK(c, gin.H{
		"uid":      target.UID,
		"username": target.Username,
		"nickname": target.Nickname,
		"avatar":   target.Avatar,
	})
}

// RemoveAccountBinding removes the mutual binding with the given uid.
func (a *App) RemoveAccountBinding(c *gin.Context) {
	target, err := strconv.Atoi(c.Param("uid"))
	if err != nil || target <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	self := currentUID(c)
	if _, err := a.DB.Exec(`DELETE FROM account_bindings
		WHERE (user_uid = ? AND bound_uid = ?) OR (user_uid = ? AND bound_uid = ?)`,
		self, target, target, self); err != nil {
		util.ServerError(c, "解除绑定失败")
		return
	}
	util.OK(c, gin.H{"uid": target})
}
