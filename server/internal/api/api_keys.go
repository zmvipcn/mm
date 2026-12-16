package api

import (
	"crypto/rand"
	"crypto/sha256"
	"database/sql"
	"encoding/hex"
	"net"
	"net/url"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
)

const apiKeyScopeAll = "user:read,login,chat,wallet,feedback,notice,app"

var apiKeyScopeSet = map[string]bool{
	"user:read": true,
	"login":     true,
	"chat":      true,
	"wallet":    true,
	"feedback":  true,
	"notice":    true,
	"app":       true,
}

func newAPIKey() string {
	buf := make([]byte, 32)
	_, _ = rand.Read(buf)
	return "mm_" + hex.EncodeToString(buf)
}

func hashAPIKey(key string) string {
	sum := sha256.Sum256([]byte(key))
	return hex.EncodeToString(sum[:])
}

func apiKeyPrefix(key string) string {
	if len(key) > 12 {
		return key[:12]
	}
	return key
}

func normalizeAPIScopes(scopes []string) (string, bool) {
	clean := make([]string, 0, len(scopes))
	seen := map[string]bool{}
	for _, raw := range scopes {
		s := strings.TrimSpace(raw)
		if !apiKeyScopeSet[s] || seen[s] {
			continue
		}
		seen[s] = true
		clean = append(clean, s)
	}
	if len(clean) == 0 {
		return "", false
	}
	return strings.Join(clean, ","), true
}

func normalizeAPIDomain(raw string) string {
	s := strings.ToLower(strings.TrimSpace(raw))
	s = strings.TrimPrefix(s, "https://")
	s = strings.TrimPrefix(s, "http://")
	if i := strings.IndexAny(s, "/?#"); i >= 0 {
		s = s[:i]
	}
	s = strings.TrimPrefix(s, "*.")
	s = strings.TrimSuffix(s, ".")
	if s == "" {
		return ""
	}
	if h, _, err := net.SplitHostPort(s); err == nil {
		s = h
	}
	return strings.Trim(s, "[]")
}

func validAPIDomain(d string) bool {
	if d == "" || len(d) > 253 {
		return false
	}
	if d == "localhost" {
		return true
	}
	if strings.HasPrefix(d, ".") || strings.HasSuffix(d, ".") || strings.Contains(d, "..") {
		return false
	}
	for _, r := range d {
		if (r >= 'a' && r <= 'z') || (r >= '0' && r <= '9') || r == '-' || r == '.' || r == ':' {
			continue
		}
		return false
	}
	return strings.Contains(d, ".") || strings.Contains(d, ":")
}

func normalizeAPIDomains(domains []string) (string, bool) {
	clean := make([]string, 0, len(domains))
	seen := map[string]bool{}
	for _, raw := range domains {
		d := normalizeAPIDomain(raw)
		if d == "" {
			continue
		}
		if !validAPIDomain(d) {
			return "", false
		}
		if seen[d] {
			continue
		}
		seen[d] = true
		clean = append(clean, d)
		if len(clean) > 20 {
			return "", false
		}
	}
	return strings.Join(clean, ","), true
}

func requestOriginHost(c *gin.Context) string {
	for _, header := range []string{c.GetHeader("Origin"), c.GetHeader("Referer")} {
		header = strings.TrimSpace(header)
		if header == "" || header == "null" {
			continue
		}
		u, err := url.Parse(header)
		if err != nil || u.Host == "" {
			continue
		}
		return strings.ToLower(u.Hostname())
	}
	return ""
}

func apiDomainsAllow(domains, host string) bool {
	domains = strings.TrimSpace(domains)
	if domains == "" {
		return false
	}
	if host == "" {
		return false
	}
	for _, raw := range strings.Split(domains, ",") {
		d := strings.TrimSpace(raw)
		if d == "" {
			continue
		}
		if host == d || strings.HasSuffix(host, "."+d) {
			return true
		}
	}
	return false
}

func scanAPIKey(row interface{ Scan(...interface{}) error }) (model.APIKey, error) {
	var k model.APIKey
	var lastUsed sql.NullTime
	err := row.Scan(&k.ID, &k.Name, &k.KeyPrefix, &k.Scopes, &k.Domains, &k.Status, &k.Remark,
		&lastUsed, &k.CreatedBy, &k.CreatedAt, &k.UpdatedAt)
	if err != nil {
		return k, err
	}
	if lastUsed.Valid {
		k.LastUsedAt = lastUsed.Time.Format(time.RFC3339)
	}
	return k, nil
}

func (a *App) AdminListAPIKeys(c *gin.Context) {
	page := atoiDefault(c.Query("page"), 1)
	size := atoiDefault(c.Query("size"), 20)
	if page < 1 {
		page = 1
	}
	if size < 1 || size > 100 {
		size = 20
	}
	where := ""
	args := []interface{}{}
	if q := strings.TrimSpace(c.Query("q")); q != "" {
		where = " WHERE name LIKE ? OR remark LIKE ? OR key_prefix LIKE ?"
		like := "%" + q + "%"
		args = append(args, like, like, like)
	}
	var total int
	if err := a.DB.QueryRow("SELECT COUNT(*) FROM api_keys"+where, args...).Scan(&total); err != nil {
		util.ServerError(c, "读取 API 密钥失败")
		return
	}
	queryArgs := append(append([]interface{}{}, args...), size, (page-1)*size)
	rows, err := a.DB.Query(`SELECT id, name, key_prefix, scopes, domains, status, remark, last_used_at,
			created_by, created_at, updated_at FROM api_keys`+where+
		" ORDER BY id DESC LIMIT ? OFFSET ?", queryArgs...)
	if err != nil {
		util.ServerError(c, "读取 API 密钥失败")
		return
	}
	defer rows.Close()
	list := make([]model.APIKey, 0)
	for rows.Next() {
		k, err := scanAPIKey(rows)
		if err == nil {
			list = append(list, k)
		}
	}
	util.OK(c, gin.H{"list": list, "total": total, "page": page, "size": size})
}

type apiKeyReq struct {
	Name          string   `json:"name"`
	Scopes        []string `json:"scopes"`
	Domains       []string `json:"domains"`
	Remark        string   `json:"remark"`
	Status        *int     `json:"status"`
	TradePassword string   `json:"trade_password"`
}

func (a *App) AdminCreateAPIKey(c *gin.Context) {
	var req apiKeyReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	req.Remark = strings.TrimSpace(req.Remark)
	if req.Name == "" || len([]rune(req.Name)) > 32 {
		util.BadRequest(c, "名称需为 1-32 个字符")
		return
	}
	if len([]rune(req.Remark)) > 120 {
		util.BadRequest(c, "备注最多 120 个字符")
		return
	}
	scopes, ok := normalizeAPIScopes(req.Scopes)
	if !ok {
		util.BadRequest(c, "请至少选择一个有效权限")
		return
	}
	domains, ok := normalizeAPIDomains(req.Domains)
	if !ok {
		util.BadRequest(c, "安全域名格式不正确")
		return
	}
	if domains == "" {
		util.BadRequest(c, "请至少填写一个安全域名")
		return
	}
	if !a.checkTradePasswordOrFail(c, req.TradePassword) {
		return
	}
	key := newAPIKey()
	id, err := a.DB.InsertReturningID(`INSERT INTO api_keys (name, key_prefix, key_hash, scopes, domains, status, remark, created_by)
		VALUES (?, ?, ?, ?, ?, 1, ?, ?)`, req.Name, apiKeyPrefix(key), hashAPIKey(key), scopes, domains, req.Remark, currentUID(c))
	if err != nil {
		util.ServerError(c, "创建 API 密钥失败")
		return
	}
	row := a.DB.QueryRow(`SELECT id, name, key_prefix, scopes, domains, status, remark, last_used_at,
		created_by, created_at, updated_at FROM api_keys WHERE id = ?`, id)
	k, err := scanAPIKey(row)
	if err != nil {
		util.ServerError(c, "读取 API 密钥失败")
		return
	}
	util.OK(c, gin.H{"key": key, "item": k})
}

func (a *App) AdminUpdateAPIKey(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	var req apiKeyReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	req.Remark = strings.TrimSpace(req.Remark)
	if req.Name == "" || len([]rune(req.Name)) > 32 {
		util.BadRequest(c, "名称需为 1-32 个字符")
		return
	}
	if len([]rune(req.Remark)) > 120 {
		util.BadRequest(c, "备注最多 120 个字符")
		return
	}
	scopes, ok := normalizeAPIScopes(req.Scopes)
	if !ok {
		util.BadRequest(c, "请至少选择一个有效权限")
		return
	}
	domains, ok := normalizeAPIDomains(req.Domains)
	if !ok {
		util.BadRequest(c, "安全域名格式不正确")
		return
	}
	if domains == "" {
		util.BadRequest(c, "请至少填写一个安全域名")
		return
	}
	status := 1
	if req.Status != nil {
		if *req.Status != 0 && *req.Status != 1 {
			util.BadRequest(c, "状态不正确")
			return
		}
		status = *req.Status
	}
	if !a.checkTradePasswordOrFail(c, req.TradePassword) {
		return
	}
	res, err := a.DB.Exec("UPDATE api_keys SET name = ?, scopes = ?, domains = ?, status = ?, remark = ? WHERE id = ?",
		req.Name, scopes, domains, status, req.Remark, id)
	if err != nil {
		util.ServerError(c, "更新 API 密钥失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "API 密钥不存在")
		return
	}
	row := a.DB.QueryRow(`SELECT id, name, key_prefix, scopes, domains, status, remark, last_used_at,
		created_by, created_at, updated_at FROM api_keys WHERE id = ?`, id)
	k, err := scanAPIKey(row)
	if err != nil {
		util.ServerError(c, "读取 API 密钥失败")
		return
	}
	util.OK(c, k)
}

func (a *App) AdminDeleteAPIKey(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if !a.checkTradePasswordOrFail(c, c.GetHeader("X-Trade-Password")) {
		return
	}
	res, err := a.DB.Exec("DELETE FROM api_keys WHERE id = ?", id)
	if err != nil {
		util.ServerError(c, "删除 API 密钥失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "API 密钥不存在")
		return
	}
	util.OK(c, nil)
}

func (a *App) AdminRotateAPIKey(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if !a.checkTradePasswordOrFail(c, c.GetHeader("X-Trade-Password")) {
		return
	}
	key := newAPIKey()
	res, err := a.DB.Exec("UPDATE api_keys SET key_prefix = ?, key_hash = ? WHERE id = ?",
		apiKeyPrefix(key), hashAPIKey(key), id)
	if err != nil {
		util.ServerError(c, "轮换 API 密钥失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "API 密钥不存在")
		return
	}
	row := a.DB.QueryRow(`SELECT id, name, key_prefix, scopes, domains, status, remark, last_used_at,
		created_by, created_at, updated_at FROM api_keys WHERE id = ?`, id)
	k, err := scanAPIKey(row)
	if err != nil {
		util.ServerError(c, "读取 API 密钥失败")
		return
	}
	util.OK(c, gin.H{"key": key, "item": k})
}

func (a *App) APIKeyAuth() gin.HandlerFunc {
	return func(c *gin.Context) {
		key := strings.TrimSpace(c.GetHeader("X-Api-Key"))
		if key == "" {
			util.Unauthorized(c, "缺少 X-Api-Key 请求头")
			c.Abort()
			return
		}
		var id int64
		var scopes string
		var domains string
		var status int
		err := a.DB.QueryRow("SELECT id, scopes, domains, status FROM api_keys WHERE key_hash = ?", hashAPIKey(key)).
			Scan(&id, &scopes, &domains, &status)
		if err == sql.ErrNoRows {
			util.Unauthorized(c, "API 密钥无效")
			c.Abort()
			return
		}
		if err != nil {
			util.ServerError(c, "校验 API 密钥失败")
			c.Abort()
			return
		}
		if status != 1 {
			util.Unauthorized(c, "API 密钥已停用")
			c.Abort()
			return
		}
		host := requestOriginHost(c)
		if strings.TrimSpace(domains) == "" {
			util.Forbidden(c, "该密钥未配置安全域名，禁止调用")
			c.Abort()
			return
		}
		if host == "" {
			util.Forbidden(c, "请求缺少 Origin/Referer，必须来自已授权的安全域名")
			c.Abort()
			return
		}
		if !apiDomainsAllow(domains, host) {
			util.Forbidden(c, "请求域名未获得 API 密钥授权")
			c.Abort()
			return
		}
		_, _ = a.DB.Exec("UPDATE api_keys SET last_used_at = NOW() WHERE id = ?", id)
		c.Set("api_key_id", id)
		c.Set("api_key_scopes", scopes)
		c.Next()
	}
}

func (a *App) APIScope(scope string) gin.HandlerFunc {
	return func(c *gin.Context) {
		v, _ := c.Get("api_key_scopes")
		scopes, _ := v.(string)
		for _, s := range strings.Split(scopes, ",") {
			if strings.TrimSpace(s) == scope {
				c.Next()
				return
			}
		}
		util.Forbidden(c, "API 密钥缺少权限："+scope)
		c.Abort()
	}
}

func (a *App) OpenLogin(c *gin.Context) {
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

func (a *App) OpenUserFriends(c *gin.Context) {
	uid, err := strconv.Atoi(c.Param("uid"))
	if err != nil || uid <= 0 {
		util.BadRequest(c, "用户ID不正确")
		return
	}
	u, err := a.userByUID(uid)
	if err != nil || u == nil || u.Status != 1 {
		util.NotFound(c, "用户不存在")
		return
	}
	friends, err := a.listFriends(uid)
	if err != nil {
		util.ServerError(c, "读取好友失败")
		return
	}
	util.OK(c, friends)
}

func (a *App) OpenUserInfo(c *gin.Context) {
	uid, err := strconv.Atoi(c.Param("uid"))
	if err != nil {
		util.BadRequest(c, "用户ID不正确")
		return
	}
	u, err := a.userByUID(uid)
	if err != nil || u == nil || u.Status != 1 {
		util.NotFound(c, "用户不存在")
		return
	}
	util.OK(c, gin.H{
		"uid":        u.UID,
		"username":   u.Username,
		"nickname":   u.Nickname,
		"avatar":     u.Avatar,
		"bio":        u.Bio,
		"real_name":  u.RealName,
		"phone":      u.Phone,
		"email":      u.Email,
		"signature":  u.Signature,
		"role":       u.Role,
		"user_group": u.UserGroup,
		"online":     a.Cache.IsOnline(c.Request.Context(), u.UID),
		"created_at": u.CreatedAt,
	})
}

func (a *App) OpenMe(c *gin.Context) {
	u, err := a.userByUID(currentUID(c))
	if err != nil || u == nil {
		util.NotFound(c, "账号不存在")
		return
	}
	util.OK(c, gin.H{
		"uid":          u.UID,
		"username":     u.Username,
		"nickname":     u.Nickname,
		"avatar":       u.Avatar,
		"bio":          u.Bio,
		"real_name":    u.RealName,
		"phone":        u.Phone,
		"email":        u.Email,
		"signature":    u.Signature,
		"role":         u.Role,
		"user_group":   u.UserGroup,
		"status":       u.Status,
		"created_at":   u.CreatedAt,
		"last_seen_at": u.LastSeenTxt,
	})
}

func (a *App) OpenAPIInfo(c *gin.Context) {
	util.OK(c, gin.H{
		"name":    "MM Open API",
		"version": "v1",
		"scopes":  []string{"user:read", "login", "chat", "wallet", "feedback", "notice", "app"},
		"headers": gin.H{"X-Api-Key": "API 密钥", "Authorization": "登录后返回的 Bearer Token"},
		"endpoints": []string{
			"POST /api/open/login",
			"GET /api/open/users/:uid",
			"GET /api/open/users/:uid/friends",
			"GET /api/open/me",
			"GET /api/open/me/contacts",
			"PUT /api/open/me/contacts",
			"GET /api/open/friends",
			"GET /api/open/conversations",
			"GET /api/open/conversations/:id/messages",
			"POST /api/open/conversations/:id/messages",
			"GET /api/open/wallet",
			"GET /api/open/wallet/transactions",
			"POST /api/open/wallet/transfer",
			"POST /api/open/feedback",
			"GET /api/open/notices",
			"POST /api/open/system-push",
			"POST /api/open/system-push/:slug",
			"GET /api/open/app/latest",
		},
	})
}
