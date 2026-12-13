package api

import (
	"context"
	"database/sql"
	"net/http"
	"regexp"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
	"golang.org/x/crypto/bcrypt"
)

var usernameRe = regexp.MustCompile(`^[a-zA-Z0-9_]{3,32}$`)
var phoneRe = regexp.MustCompile(`^\+?[0-9]{5,20}$`)
var emailRe = regexp.MustCompile(`^[^@\s]+@[^@\s]+\.[^@\s]+$`)

type registerReq struct {
	Username string `json:"username"`
	Password string `json:"password"`
	Nickname string `json:"nickname"`
}

func (a *App) Register(c *gin.Context) {
	if !a.settingEnabled("register_enabled") {
		util.Forbidden(c, "当前未开放注册，请联系管理员")
		return
	}
	var req registerReq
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
	if req.Nickname == "" {
		req.Nickname = req.Username
	}
	if len(req.Nickname) > 32 {
		util.BadRequest(c, "昵称最多 32 个字符")
		return
	}

	var exists int
	if err := a.DB.QueryRow("SELECT COUNT(*) FROM users WHERE username = ?", req.Username).Scan(&exists); err != nil {
		util.ServerError(c, "检查用户名失败")
		return
	}
	if exists > 0 {
		util.Fail(c, http.StatusConflict, "用户名已被占用")
		return
	}

	hash, err := bcrypt.GenerateFromPassword([]byte(req.Password), bcrypt.DefaultCost)
	if err != nil {
		util.ServerError(c, "生成密码失败")
		return
	}

	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "创建账号失败")
		return
	}
	defer tx.Rollback()

	uid, err := allocateUID(tx)
	if err != nil {
		util.ServerError(c, "分配用户ID失败")
		return
	}
	_, err = tx.Exec(`INSERT INTO users (uid, username, password_hash, nickname, role, user_group, status)
		VALUES (?, ?, ?, ?, 'user', 'test', 1)`, uid, req.Username, string(hash), req.Nickname)
	if err != nil {
		util.Fail(c, http.StatusConflict, "用户名已被占用")
		return
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "创建账号失败")
		return
	}

	u, err := a.userByUID(uid)
	if err != nil {
		util.ServerError(c, "读取账号失败")
		return
	}
	a.issueToken(c, u)
}

type loginReq struct {
	Account  string `json:"account"`
	Password string `json:"password"`
}

func (a *App) Login(c *gin.Context) {
	var req loginReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	user, status, message := a.authenticate(req.Account, req.Password)
	if user == nil {
		util.Fail(c, status, message)
		return
	}
	a.issueToken(c, user)
}

func (a *App) authenticate(account, password string) (*model.User, int, string) {
	account = strings.TrimSpace(account)
	if account == "" || password == "" {
		return nil, http.StatusBadRequest, "请输入账号和密码"
	}
	row := a.DB.QueryRow(`SELECT id, uid, username, nickname, avatar, bio, real_name, phone, email, signature, role, user_group, status, created_at, last_seen_at, password_hash
		FROM users WHERE username = ?`, account)
	u, err := scanUserLogin(row)
	if err == sql.ErrNoRows {
		if uid, e := strconv.Atoi(account); e == nil && uid >= 1000 {
			row = a.DB.QueryRow(`SELECT id, uid, username, nickname, avatar, bio, real_name, phone, email, signature, role, user_group, status, created_at, last_seen_at, password_hash
				FROM users WHERE uid = ?`, uid)
			u, err = scanUserLogin(row)
		}
	}
	if err != nil {
		return nil, http.StatusUnauthorized, "账号或密码错误"
	}
	if u.Status != 1 {
		return nil, http.StatusForbidden, "账号已被禁用"
	}
	if bcrypt.CompareHashAndPassword([]byte(u.PasswordHash), []byte(password)) != nil {
		return nil, http.StatusUnauthorized, "账号或密码错误"
	}
	_, _ = a.DB.Exec("UPDATE users SET last_seen_at = NOW() WHERE uid = ?", u.UID)
	user := u.User
	return &user, 0, ""
}

type loginUser struct {
	model.User
	PasswordHash string
}

func scanUserLogin(row interface{ Scan(...interface{}) error }) (*loginUser, error) {
	var u loginUser
	err := row.Scan(&u.ID, &u.UID, &u.Username, &u.Nickname, &u.Avatar, &u.Bio, &u.RealName, &u.Phone, &u.Email, &u.Signature, &u.Role, &u.UserGroup, &u.Status, &u.CreatedAt, &u.LastSeenAt, &u.PasswordHash)
	if err != nil {
		return nil, err
	}
	if u.LastSeenAt.Valid {
		u.LastSeenTxt = u.LastSeenAt.Time.Format(time.RFC3339)
	}
	return &u, nil
}

func (a *App) issueToken(c *gin.Context, u *model.User) {
	a.attachPermissions(u)
	token, _, expires, err := util.NewToken(a.Cfg.JWTSecret, u.UID, u.Username, u.Role, a.Cfg.JWTHours)
	if err != nil {
		util.ServerError(c, "生成登录凭证失败")
		return
	}
	util.OK(c, gin.H{
		"token":      token,
		"expires_at": expires.Format(time.RFC3339),
		"user":       u,
	})
}

func (a *App) Me(c *gin.Context) {
	u, err := a.userByUID(currentUID(c))
	if err != nil {
		util.NotFound(c, "账号不存在")
		return
	}
	a.attachPermissions(u)
	util.OK(c, gin.H{"user": u, "online": a.Cache.IsOnline(context.Background(), u.UID)})
}

func (a *App) Logout(c *gin.Context) {
	jti, _ := c.Get("jti")
	exp, _ := c.Get("exp")
	if id, ok := jti.(string); ok && id != "" {
		ttl := time.Hour
		if t, ok := exp.(time.Time); ok {
			ttl = time.Until(t)
		}
		a.Cache.BlacklistToken(context.Background(), id, ttl)
	}
	util.OK(c, nil)
}

type changePasswordReq struct {
	OldPassword string `json:"old_password"`
	NewPassword string `json:"new_password"`
}

func (a *App) ChangePassword(c *gin.Context) {
	var req changePasswordReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	if len(req.NewPassword) < 6 || len(req.NewPassword) > 64 {
		util.BadRequest(c, "新密码长度需为 6-64 位")
		return
	}
	var hash string
	if err := a.DB.QueryRow("SELECT password_hash FROM users WHERE uid = ?", currentUID(c)).Scan(&hash); err != nil {
		util.NotFound(c, "账号不存在")
		return
	}
	if bcrypt.CompareHashAndPassword([]byte(hash), []byte(req.OldPassword)) != nil {
		util.BadRequest(c, "原密码不正确")
		return
	}
	newHash, err := bcrypt.GenerateFromPassword([]byte(req.NewPassword), bcrypt.DefaultCost)
	if err != nil {
		util.ServerError(c, "修改密码失败")
		return
	}
	if _, err := a.DB.Exec("UPDATE users SET password_hash = ? WHERE uid = ?", string(newHash), currentUID(c)); err != nil {
		util.ServerError(c, "修改密码失败")
		return
	}
	util.OK(c, nil)
}

type updateProfileReq struct {
	Nickname string `json:"nickname"`
	Avatar   string `json:"avatar"`
	Bio      string `json:"bio"`
}

func (a *App) UpdateProfile(c *gin.Context) {
	var req updateProfileReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Nickname = strings.TrimSpace(req.Nickname)
	if req.Nickname == "" || len(req.Nickname) > 32 {
		util.BadRequest(c, "昵称需为 1-32 个字符")
		return
	}
	if len(req.Bio) > 120 {
		util.BadRequest(c, "个性签名最多 120 个字符")
		return
	}
	_, err := a.DB.Exec("UPDATE users SET nickname = ?, avatar = ?, bio = ? WHERE uid = ?",
		req.Nickname, strings.TrimSpace(req.Avatar), strings.TrimSpace(req.Bio), currentUID(c))
	if err != nil {
		util.ServerError(c, "更新资料失败")
		return
	}
	u, _ := a.userByUID(currentUID(c))
	util.OK(c, gin.H{"user": u})
}

type contactsReq struct {
	Phone string `json:"phone"`
	Email string `json:"email"`
}

func (a *App) GetMyContacts(c *gin.Context) {
	var phone, email string
	if err := a.DB.QueryRow("SELECT phone, email FROM users WHERE uid = ?", currentUID(c)).
		Scan(&phone, &email); err != nil {
		util.NotFound(c, "账号不存在")
		return
	}
	util.OK(c, gin.H{"phone": phone, "email": email})
}

func (a *App) UpdateMyContacts(c *gin.Context) {
	var req contactsReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	uid := currentUID(c)
	phone := strings.TrimSpace(req.Phone)
	email := strings.TrimSpace(req.Email)
	if phone != "" && !phoneRe.MatchString(phone) {
		util.BadRequest(c, "手机号格式不正确")
		return
	}
	if len(email) > 120 || (email != "" && !emailRe.MatchString(email)) {
		util.BadRequest(c, "邮箱格式不正确")
		return
	}
	if phone != "" {
		var other int
		err := a.DB.QueryRow("SELECT uid FROM users WHERE phone = ? AND uid <> ? LIMIT 1", phone, uid).Scan(&other)
		if err == nil {
			util.BadRequest(c, "该手机号已被其他账号绑定")
			return
		}
		if err != sql.ErrNoRows {
			util.ServerError(c, "校验手机号失败")
			return
		}
	}
	if email != "" {
		var other int
		err := a.DB.QueryRow("SELECT uid FROM users WHERE email = ? AND uid <> ? LIMIT 1", email, uid).Scan(&other)
		if err == nil {
			util.BadRequest(c, "该邮箱已被其他账号绑定")
			return
		}
		if err != sql.ErrNoRows {
			util.ServerError(c, "校验邮箱失败")
			return
		}
	}
	if _, err := a.DB.Exec("UPDATE users SET phone = ?, email = ? WHERE uid = ?", phone, email, uid); err != nil {
		util.ServerError(c, "保存联系方式失败")
		return
	}
	util.OK(c, gin.H{"phone": phone, "email": email})
}
