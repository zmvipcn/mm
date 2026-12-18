package api

import (
	"net/http"
	"time"
)

const maxAccountBindings = 2

type accountBinding struct {
	UID       int64  `json:"uid"`
	Username  string `json:"username"`
	Nickname  string `json:"nickname"`
	Avatar    string `json:"avatar"`
	CreatedAt string `json:"created_at"`
}

func (a *App) accountBindings(w http.ResponseWriter, r *http.Request) {
	ctx := r.Context()
	u := uid(r)
	rows, err := a.pool.Query(ctx, `SELECT bound_uid, bound_username, created_at
		FROM account_bindings WHERE user_uid = $1 ORDER BY created_at ASC`, u)
	if err != nil {
		fail(w, http.StatusInternalServerError, 500, "读取账号绑定失败")
		return
	}
	defer rows.Close()

	list := make([]accountBinding, 0, maxAccountBindings)
	for rows.Next() {
		var item accountBinding
		var createdAt time.Time
		if err := rows.Scan(&item.UID, &item.Username, &createdAt); err != nil {
			fail(w, http.StatusInternalServerError, 500, "读取账号绑定失败")
			return
		}
		item.CreatedAt = createdAt.Format(time.RFC3339)
		if user, err := a.mm.User(ctx, item.UID); err == nil {
			if user.Username != "" {
				item.Username = user.Username
			}
			item.Nickname = user.Nickname
			item.Avatar = user.Avatar
		}
		list = append(list, item)
	}
	if err := rows.Err(); err != nil {
		fail(w, http.StatusInternalServerError, 500, "读取账号绑定失败")
		return
	}
	ok(w, map[string]any{"list": list, "max": maxAccountBindings})
}

func (a *App) addAccountBinding(w http.ResponseWriter, r *http.Request) {
	var req struct {
		UserID int64 `json:"user_id"`
	}
	if err := decodeJSON(r, &req); err != nil || req.UserID <= 0 {
		fail(w, http.StatusBadRequest, 400, "请选择要绑定的账号")
		return
	}
	ctx := r.Context()
	self := uid(r)
	if req.UserID == self {
		fail(w, http.StatusBadRequest, 400, "不能绑定当前账号")
		return
	}
	target, err := a.mm.User(ctx, req.UserID)
	if err != nil {
		fail(w, http.StatusBadRequest, 400, "绑定的账号不存在")
		return
	}
	me, err := a.mm.User(ctx, self)
	if err != nil {
		fail(w, http.StatusBadGateway, 502, err.Error())
		return
	}

	tx, err := a.pool.Begin(ctx)
	if err != nil {
		fail(w, http.StatusInternalServerError, 500, "绑定失败")
		return
	}
	defer tx.Rollback(ctx)

	low, high := self, req.UserID
	if low > high {
		low, high = high, low
	}
	if _, err := tx.Exec(ctx, `SELECT pg_advisory_xact_lock($1)`, low); err != nil {
		fail(w, http.StatusInternalServerError, 500, "绑定失败")
		return
	}
	if _, err := tx.Exec(ctx, `SELECT pg_advisory_xact_lock($1)`, high); err != nil {
		fail(w, http.StatusInternalServerError, 500, "绑定失败")
		return
	}

	var selfCount, targetCount int
	if err := tx.QueryRow(ctx, `SELECT COUNT(*) FROM account_bindings WHERE user_uid = $1`, self).Scan(&selfCount); err != nil {
		fail(w, http.StatusInternalServerError, 500, "绑定失败")
		return
	}
	if selfCount >= maxAccountBindings {
		fail(w, http.StatusBadRequest, 400, "当前账号最多绑定 2 个账号")
		return
	}
	if err := tx.QueryRow(ctx, `SELECT COUNT(*) FROM account_bindings WHERE user_uid = $1`, req.UserID).Scan(&targetCount); err != nil {
		fail(w, http.StatusInternalServerError, 500, "绑定失败")
		return
	}
	if targetCount >= maxAccountBindings {
		fail(w, http.StatusBadRequest, 400, "对方账号已绑定 2 个账号")
		return
	}

	if _, err := tx.Exec(ctx, `INSERT INTO account_bindings (user_uid, bound_uid, bound_username) VALUES ($1, $2, $3)
		ON CONFLICT (user_uid, bound_uid) DO NOTHING`, self, req.UserID, target.Username); err != nil {
		fail(w, http.StatusInternalServerError, 500, "绑定失败")
		return
	}
	if _, err := tx.Exec(ctx, `INSERT INTO account_bindings (user_uid, bound_uid, bound_username) VALUES ($1, $2, $3)
		ON CONFLICT (user_uid, bound_uid) DO NOTHING`, req.UserID, self, me.Username); err != nil {
		fail(w, http.StatusInternalServerError, 500, "绑定失败")
		return
	}
	if err := tx.Commit(ctx); err != nil {
		fail(w, http.StatusInternalServerError, 500, "绑定失败")
		return
	}
	ok(w, map[string]any{"uid": req.UserID})
}

func (a *App) removeAccountBinding(w http.ResponseWriter, r *http.Request) {
	target, err := pathID(r, "uid")
	if err != nil || target <= 0 {
		fail(w, http.StatusBadRequest, 400, "参数不正确")
		return
	}
	self := uid(r)
	ctx := r.Context()
	if _, err := a.pool.Exec(ctx, `DELETE FROM account_bindings
		WHERE (user_uid = $1 AND bound_uid = $2) OR (user_uid = $2 AND bound_uid = $1)`, self, target); err != nil {
		fail(w, http.StatusInternalServerError, 500, "解除绑定失败")
		return
	}
	ok(w, map[string]any{"uid": target})
}
