package api

import (
	"context"
	"strconv"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
	"golang.org/x/crypto/bcrypt"
)

type adminUser struct {
	model.User
	RealName  string `json:"real_name"`
	Phone     string `json:"phone"`
	Email     string `json:"email"`
	Signature string `json:"signature"`
}

func toAdminUser(u model.User) adminUser {
	return adminUser{
		User:      u,
		RealName:  u.RealName,
		Phone:     u.Phone,
		Email:     u.Email,
		Signature: u.Signature,
	}
}

func roleRank(role string) int {
	switch role {
	case "super_admin":
		return 3
	case "admin":
		return 2
	case "user":
		return 1
	default:
		return 0
	}
}

func (a *App) AdminListUsers(c *gin.Context) {
	page := atoiDefault(c.Query("page"), 1)
	size := atoiDefault(c.Query("size"), 20)
	if page < 1 {
		page = 1
	}
	if size < 1 || size > 100 {
		size = 20
	}
	where := []string{"1=1"}
	args := []interface{}{}
	if q := strings.TrimSpace(c.Query("q")); q != "" {
		where = append(where, "(username LIKE ? OR nickname LIKE ? OR real_name LIKE ? OR phone LIKE ? OR email LIKE ? OR uid = ?)")
		like := "%" + q + "%"
		uid, _ := strconv.Atoi(q)
		args = append(args, like, like, like, like, like, uid)
	}
	if role := c.Query("role"); role != "" {
		where = append(where, "role = ?")
		args = append(args, role)
	}
	if group := c.Query("group"); group != "" {
		where = append(where, "user_group = ?")
		args = append(args, group)
	}
	if status := c.Query("status"); status != "" {
		where = append(where, "status = ?")
		args = append(args, atoiDefault(status, 1))
	}
	clause := strings.Join(where, " AND ")

	var total int
	if err := a.DB.QueryRow("SELECT COUNT(*) FROM users WHERE "+clause, args...).Scan(&total); err != nil {
		util.ServerError(c, "读取用户总数失败")
		return
	}
	listArgs := append(append([]interface{}{}, args...), size, (page-1)*size)
	rows, err := a.DB.Query(`SELECT id, uid, username, nickname, avatar, bio, real_name, phone, email, signature, role, user_group, status, created_at, last_seen_at
		FROM users WHERE `+clause+` ORDER BY uid ASC LIMIT ? OFFSET ?`, listArgs...)
	if err != nil {
		util.ServerError(c, "读取用户列表失败")
		return
	}
	defer rows.Close()
	users := make([]adminUser, 0)
	for rows.Next() {
		u, err := scanUser(rows)
		if err == nil {
			users = append(users, toAdminUser(u))
		}
	}
	util.OK(c, gin.H{"list": users, "total": total, "page": page, "size": size})
}

type adminCreateUserReq struct {
	Username  string `json:"username"`
	Password  string `json:"password"`
	Nickname  string `json:"nickname"`
	Role      string `json:"role"`
	UserGroup string `json:"user_group"`
}

func (a *App) AdminCreateUser(c *gin.Context) {
	var req adminCreateUserReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Username = strings.TrimSpace(req.Username)
	req.Nickname = strings.TrimSpace(req.Nickname)
	if !usernameRe.MatchString(req.Username) {
		util.BadRequest(c, "用户名需为 3-32 位字母、数字或下划线")
		return
	}
	if len(req.Password) < 6 || len(req.Password) > 64 {
		util.BadRequest(c, "密码长度需为 6-64 位")
		return
	}
	if req.Role == "" {
		req.Role = "user"
	}
	if req.Role != "user" && req.Role != "admin" {
		util.BadRequest(c, "角色不正确")
		return
	}
	if req.Role == "admin" && currentRole(c) != "super_admin" {
		util.Forbidden(c, "只有超级管理员可以创建管理员")
		return
	}
	if req.UserGroup == "" {
		req.UserGroup = "test"
	}
	if req.UserGroup != "test" && req.UserGroup != "trial" && req.UserGroup != "formal" {
		util.BadRequest(c, "用户分组不正确")
		return
	}
	if req.Nickname == "" {
		req.Nickname = req.Username
	}
	var exists int
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM users WHERE username = ?", req.Username).Scan(&exists)
	if exists > 0 {
		util.Fail(c, 409, "用户名已被占用")
		return
	}
	hash, err := bcrypt.GenerateFromPassword([]byte(req.Password), bcrypt.DefaultCost)
	if err != nil {
		util.ServerError(c, "生成密码失败")
		return
	}
	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "创建用户失败")
		return
	}
	defer tx.Rollback()
	uid, err := allocateUID(tx)
	if err != nil {
		util.ServerError(c, "分配用户ID失败")
		return
	}
	_, err = tx.Exec(`INSERT INTO users (uid, username, password_hash, nickname, role, user_group, status)
		VALUES (?, ?, ?, ?, ?, ?, 1)`, uid, req.Username, string(hash), req.Nickname, req.Role, req.UserGroup)
	if err != nil {
		util.ServerError(c, "创建用户失败")
		return
	}
	if req.Role == "admin" {
		if err := insertPermissionRows(tx, uid, defaultAdminPermissionKeys); err != nil {
			util.ServerError(c, "初始化管理员权限失败")
			return
		}
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "创建用户失败")
		return
	}
	u, _ := a.userByUID(uid)
	util.OK(c, toAdminUser(*u))
}

type adminUpdateUserReq struct {
	Nickname  *string `json:"nickname"`
	RealName  *string `json:"real_name"`
	Phone     *string `json:"phone"`
	Email     *string `json:"email"`
	Signature *string `json:"signature"`
	Role      *string `json:"role"`
	UserGroup *string `json:"user_group"`
	Status    *int    `json:"status"`
}

func (a *App) AdminUpdateUser(c *gin.Context) {
	uid, _ := strconv.Atoi(c.Param("uid"))
	if uid == 1000 && currentUID(c) != 1000 {
		util.Forbidden(c, "不能修改超级管理员")
		return
	}
	target, err := a.userByUID(uid)
	if err != nil || target == nil {
		util.NotFound(c, "用户不存在")
		return
	}
	actorRank := roleRank(currentRole(c))
	targetRank := roleRank(target.Role)
	var req adminUpdateUserReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	profileChanged := req.Nickname != nil || req.RealName != nil || req.Phone != nil ||
		req.Email != nil || req.Signature != nil || req.UserGroup != nil
	if profileChanged && !a.hasPermission(c, PermUsersEdit) {
		util.Forbidden(c, "没有编辑用户资料的权限")
		return
	}
	if req.Status != nil && *req.Status != target.Status && !a.hasPermission(c, PermUsersStatus) {
		util.Forbidden(c, "没有启用或禁用用户的权限")
		return
	}
	if req.Role != nil && *req.Role != target.Role && !a.hasPermission(c, PermUsersRole) {
		util.Forbidden(c, "没有调整用户角色的权限")
		return
	}
	sets := []string{}
	args := []interface{}{}
	if req.Nickname != nil {
		n := strings.TrimSpace(*req.Nickname)
		if n == "" || len([]rune(n)) > 32 {
			util.BadRequest(c, "昵称需为 1-32 个字符")
			return
		}
		sets = append(sets, "nickname = ?")
		args = append(args, n)
	}
	if req.RealName != nil {
		v := strings.TrimSpace(*req.RealName)
		if len([]rune(v)) > 50 {
			util.BadRequest(c, "真实姓名最多 50 个字符")
			return
		}
		sets = append(sets, "real_name = ?")
		args = append(args, v)
	}
	if req.Phone != nil {
		v := strings.TrimSpace(*req.Phone)
		if len(v) > 20 {
			util.BadRequest(c, "手机号最多 20 个字符")
			return
		}
		sets = append(sets, "phone = ?")
		args = append(args, v)
	}
	if req.Email != nil {
		v := strings.TrimSpace(*req.Email)
		if len(v) > 100 {
			util.BadRequest(c, "邮箱最多 100 个字符")
			return
		}
		sets = append(sets, "email = ?")
		args = append(args, v)
	}
	if req.Signature != nil {
		v := strings.TrimSpace(*req.Signature)
		if len([]rune(v)) > 100 {
			util.BadRequest(c, "个性签名最多 100 个字符")
			return
		}
		sets = append(sets, "signature = ?")
		args = append(args, v)
	}
	if req.Role != nil {
		if *req.Role != "user" && *req.Role != "admin" && *req.Role != "super_admin" {
			util.BadRequest(c, "角色不正确")
			return
		}
		if *req.Role != target.Role {
			if currentRole(c) != "super_admin" {
				util.Forbidden(c, "只有超级管理员可以调整角色")
				return
			}
			if actorRank <= targetRank {
				util.Forbidden(c, "只能调整权限低于自己的用户角色")
				return
			}
			if roleRank(*req.Role) >= actorRank {
				util.BadRequest(c, "不能设置为不低于自己的角色")
				return
			}
			sets = append(sets, "role = ?")
			args = append(args, *req.Role)
		}
	}
	if req.UserGroup != nil {
		if *req.UserGroup != "test" && *req.UserGroup != "trial" && *req.UserGroup != "formal" {
			util.BadRequest(c, "用户分组不正确")
			return
		}
		sets = append(sets, "user_group = ?")
		args = append(args, *req.UserGroup)
	}
	if req.Status != nil {
		if *req.Status != 0 && *req.Status != 1 {
			util.BadRequest(c, "状态不正确")
			return
		}
		if *req.Status != target.Status {
			if target.Role == "super_admin" && *req.Status != 1 {
				util.BadRequest(c, "超级管理员不可禁用")
				return
			}
			if actorRank <= targetRank {
				util.Forbidden(c, "只能操作权限低于自己的用户")
				return
			}
			sets = append(sets, "status = ?")
			args = append(args, *req.Status)
		}
	}
	if len(sets) == 0 {
		util.BadRequest(c, "没有需要更新的内容")
		return
	}
	args = append(args, uid)
	if _, err := a.DB.Exec("UPDATE users SET "+strings.Join(sets, ", ")+" WHERE uid = ?", args...); err != nil {
		util.ServerError(c, "更新用户失败")
		return
	}
	if req.Role != nil && *req.Role != target.Role {
		var permErr error
		if *req.Role == "admin" {
			permErr = a.replacePermissions(uid, defaultAdminPermissionKeys)
		} else {
			permErr = a.clearPermissions(uid)
		}
		if permErr != nil {
			util.ServerError(c, "初始化管理员权限失败")
			return
		}
	}
	u, _ := a.userByUID(uid)
	util.OK(c, toAdminUser(*u))
}

func (a *App) AdminDeleteUser(c *gin.Context) {
	uid, _ := strconv.Atoi(c.Param("uid"))
	if uid == 1000 {
		util.Forbidden(c, "不能删除超级管理员")
		return
	}
	if uid == currentUID(c) {
		util.BadRequest(c, "不能删除自己")
		return
	}
	target, err := a.userByUID(uid)
	if err != nil || target == nil {
		util.NotFound(c, "用户不存在")
		return
	}
	if roleRank(currentRole(c)) <= roleRank(target.Role) {
		util.Forbidden(c, "只能删除权限低于自己的用户")
		return
	}
	if !a.checkTradePasswordOrFail(c, c.GetHeader("X-Trade-Password")) {
		return
	}
	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "删除用户失败")
		return
	}
	defer tx.Rollback()
	if _, err := tx.Exec("INSERT INTO uid_free (uid) VALUES (?) ON CONFLICT (uid) DO NOTHING", uid); err != nil {
		util.ServerError(c, "删除用户失败")
		return
	}
	for _, stmt := range []string{
		"DELETE FROM friendships WHERE user_uid = ? OR friend_uid = ?",
		"DELETE FROM friend_requests WHERE from_uid = ? OR to_uid = ?",
		"DELETE FROM device_tokens WHERE user_uid = ?",
		"DELETE FROM admin_permissions WHERE uid = ?",
	} {
		var e error
		if stmt == "DELETE FROM friendships WHERE user_uid = ? OR friend_uid = ?" || stmt == "DELETE FROM friend_requests WHERE from_uid = ? OR to_uid = ?" {
			_, e = tx.Exec(stmt, uid, uid)
		} else {
			_, e = tx.Exec(stmt, uid)
		}
		if e != nil {
			util.ServerError(c, "删除用户失败")
			return
		}
	}
	rows, err := tx.Query("SELECT conversation_id FROM conversation_members WHERE user_uid = ?", uid)
	if err != nil {
		util.ServerError(c, "删除用户失败")
		return
	}
	var convIDs []int64
	for rows.Next() {
		var cid int64
		if rows.Scan(&cid) == nil {
			convIDs = append(convIDs, cid)
		}
	}
	rows.Close()
	if _, err := tx.Exec("DELETE FROM conversation_members WHERE user_uid = ?", uid); err != nil {
		util.ServerError(c, "删除用户失败")
		return
	}
	for _, cid := range convIDs {
		var owner int
		_ = tx.QueryRow("SELECT owner_uid FROM conversations WHERE id = ?", cid).Scan(&owner)
		var remaining int
		_ = tx.QueryRow("SELECT COUNT(*) FROM conversation_members WHERE conversation_id = ?", cid).Scan(&remaining)
		if remaining == 0 {
			_, _ = tx.Exec("DELETE FROM messages WHERE conversation_id = ?", cid)
			_, _ = tx.Exec("DELETE FROM conversations WHERE id = ?", cid)
			continue
		}
		if owner == uid {
			var next int
			if err := tx.QueryRow("SELECT user_uid FROM conversation_members WHERE conversation_id = ? ORDER BY joined_at ASC LIMIT 1", cid).Scan(&next); err == nil {
				_, _ = tx.Exec("UPDATE conversations SET owner_uid = ? WHERE id = ?", next, cid)
				_, _ = tx.Exec("UPDATE conversation_members SET role = 'owner' WHERE conversation_id = ? AND user_uid = ?", cid, next)
			}
		}
	}
	if _, err := tx.Exec("DELETE FROM wallets WHERE uid = ?", uid); err != nil {
		util.ServerError(c, "删除用户失败")
		return
	}
	if _, err := tx.Exec("DELETE FROM wallet_transactions WHERE uid = ?", uid); err != nil {
		util.ServerError(c, "删除用户失败")
		return
	}
	if _, err := tx.Exec("DELETE FROM users WHERE uid = ?", uid); err != nil {
		util.ServerError(c, "删除用户失败")
		return
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "删除用户失败")
		return
	}
	util.OK(c, nil)
}

type resetPasswordReq struct {
	Password      string `json:"password"`
	TradePassword string `json:"trade_password"`
}

func (a *App) AdminResetPassword(c *gin.Context) {
	uid, _ := strconv.Atoi(c.Param("uid"))
	target, err := a.userByUID(uid)
	if err != nil || target == nil {
		util.NotFound(c, "用户不存在")
		return
	}
	if uid != currentUID(c) && roleRank(currentRole(c)) <= roleRank(target.Role) {
		util.Forbidden(c, "只能重置权限低于自己的用户密码")
		return
	}
	var req resetPasswordReq
	if err := c.ShouldBindJSON(&req); err != nil || len(req.Password) < 6 || len(req.Password) > 64 {
		util.BadRequest(c, "密码长度需为 6-64 位")
		return
	}
	if !a.checkTradePasswordOrFail(c, req.TradePassword) {
		return
	}
	hash, err := bcrypt.GenerateFromPassword([]byte(req.Password), bcrypt.DefaultCost)
	if err != nil {
		util.ServerError(c, "重置密码失败")
		return
	}
	res, err := a.DB.Exec("UPDATE users SET password_hash = ? WHERE uid = ?", string(hash), uid)
	if err != nil {
		util.ServerError(c, "重置密码失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "用户不存在")
		return
	}
	util.OK(c, nil)
}

func (a *App) AdminStats(c *gin.Context) {
	var total, disabled, admins, messages, conversations, apps, feedbackPending int
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM users").Scan(&total)
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM users WHERE status = 0").Scan(&disabled)
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM users WHERE role IN ('admin','super_admin')").Scan(&admins)
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM messages WHERE deleted = 0").Scan(&messages)
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM conversations").Scan(&conversations)
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM app_releases").Scan(&apps)
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM feedback WHERE status = 'pending'").Scan(&feedbackPending)
	groupCounts := map[string]int{"test": 0, "trial": 0, "formal": 0}
	rows, err := a.DB.Query("SELECT user_group, COUNT(*) FROM users GROUP BY user_group")
	if err == nil {
		for rows.Next() {
			var g string
			var n int
			if rows.Scan(&g, &n) == nil {
				groupCounts[g] = n
			}
		}
		rows.Close()
	}
	online := 0
	if keys, err := a.Cache.Client.Keys(context.Background(), "presence:*").Result(); err == nil {
		online = len(keys)
	}
	util.OK(c, gin.H{
		"users":            total,
		"disabled":         disabled,
		"admins":           admins,
		"messages":         messages,
		"conversations":    conversations,
		"online":           online,
		"groups":           groupCounts,
		"apps":             apps,
		"feedback_pending": feedbackPending,
	})
}
