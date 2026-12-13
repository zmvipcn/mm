package api

import (
	"context"
	"database/sql"
	"net/http"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

type authUser struct {
	UID      int
	Username string
	Role     string
	Status   int
}

func (a *App) AuthRequired() gin.HandlerFunc {
	return func(c *gin.Context) {
		token := bearerToken(c)
		if token == "" {
			util.Unauthorized(c, "请先登录")
			c.Abort()
			return
		}
		claims, err := util.ParseToken(a.Cfg.JWTSecret, token)
		if err != nil {
			util.Unauthorized(c, "登录状态已失效")
			c.Abort()
			return
		}
		if a.Cache.IsTokenBlacklisted(context.Background(), claims.ID) {
			util.Unauthorized(c, "登录状态已退出")
			c.Abort()
			return
		}
		var u authUser
		err = a.DB.QueryRow("SELECT uid, username, role, status FROM users WHERE uid = ?", claims.UID).
			Scan(&u.UID, &u.Username, &u.Role, &u.Status)
		if err == sql.ErrNoRows {
			util.Unauthorized(c, "账号不存在")
			c.Abort()
			return
		}
		if err != nil {
			util.ServerError(c, "读取账号失败")
			c.Abort()
			return
		}
		if u.Status != 1 {
			util.Forbidden(c, "账号已被禁用")
			c.Abort()
			return
		}
		permissions := make(map[string]bool)
		if u.Role == "super_admin" {
			for _, key := range allPermissionKeys {
				permissions[key] = true
			}
		} else if u.Role == "admin" {
			set, err := a.permissionSetForUID(u.UID, u.Role)
			if err != nil {
				util.ServerError(c, "读取管理员权限失败")
				c.Abort()
				return
			}
			permissions = set
		}
		c.Set("uid", u.UID)
		c.Set("role", u.Role)
		c.Set("username", u.Username)
		c.Set("permissions", permissions)
		c.Set("is_super", u.Role == "super_admin")
		c.Set("jti", claims.ID)
		if claims.ExpiresAt != nil {
			c.Set("exp", claims.ExpiresAt.Time)
		}
		c.Next()
	}
}

func (a *App) AdminRequired() gin.HandlerFunc {
	return func(c *gin.Context) {
		role, _ := c.Get("role")
		r, _ := role.(string)
		if r != "admin" && r != "super_admin" {
			util.Forbidden(c, "需要管理员权限")
			c.Abort()
			return
		}
		c.Next()
	}
}

func bearerToken(c *gin.Context) string {
	header := c.GetHeader("Authorization")
	if strings.HasPrefix(header, "Bearer ") {
		return strings.TrimSpace(strings.TrimPrefix(header, "Bearer "))
	}
	if t := c.Query("token"); t != "" {
		return t
	}
	return ""
}

func currentUID(c *gin.Context) int {
	v, _ := c.Get("uid")
	uid, _ := v.(int)
	return uid
}

func currentRole(c *gin.Context) string {
	v, _ := c.Get("role")
	r, _ := v.(string)
	return r
}

func (a *App) isAdmin(c *gin.Context) bool {
	r := currentRole(c)
	return r == "admin" || r == "super_admin"
}

func abortStatus(c *gin.Context, status int) {
	c.AbortWithStatusJSON(status, gin.H{"code": status, "message": http.StatusText(status)})
}
