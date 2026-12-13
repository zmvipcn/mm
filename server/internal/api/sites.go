package api

import (
	"database/sql"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

type SiteAuth struct {
	ID          int64  `json:"id"`
	Name        string `json:"name"`
	Domains     string `json:"domains"`
	Status      int    `json:"status"`
	AllowNotice bool   `json:"allow_notice"`
	AllowApp    bool   `json:"allow_app"`
	LastUsedAt  string `json:"last_used_at,omitempty"`
}

func (a *App) AdminListSites(c *gin.Context) {
	rows, err := a.DB.Query(`SELECT id, name, domains, status, allow_notice, allow_app, last_used_at
		FROM api_keys ORDER BY id DESC`)
	if err != nil {
		util.ServerError(c, "读取网站授权失败")
		return
	}
	defer rows.Close()
	list := make([]SiteAuth, 0)
	for rows.Next() {
		var s SiteAuth
		var last sql.NullTime
		if err := rows.Scan(&s.ID, &s.Name, &s.Domains, &s.Status, &s.AllowNotice, &s.AllowApp, &last); err != nil {
			continue
		}
		if last.Valid {
			s.LastUsedAt = last.Time.Format(time.RFC3339)
		}
		list = append(list, s)
	}
	util.OK(c, gin.H{"list": list, "total": len(list)})
}

type siteAuthReq struct {
	AllowNotice *bool `json:"allow_notice"`
	AllowApp    *bool `json:"allow_app"`
}

func (a *App) AdminUpdateSite(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if id <= 0 {
		util.BadRequest(c, "网站ID不正确")
		return
	}
	var req siteAuthReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	sets := []string{}
	args := []interface{}{}
	if req.AllowNotice != nil {
		sets = append(sets, "allow_notice = ?")
		args = append(args, boolToSmallint(*req.AllowNotice))
	}
	if req.AllowApp != nil {
		sets = append(sets, "allow_app = ?")
		args = append(args, boolToSmallint(*req.AllowApp))
	}
	if len(sets) == 0 {
		util.BadRequest(c, "没有需要更新的内容")
		return
	}
	args = append(args, id)
	res, err := a.DB.Exec("UPDATE api_keys SET "+strings.Join(sets, ", ")+" WHERE id = ?", args...)
	if err != nil {
		util.ServerError(c, "保存网站授权失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "网站不存在")
		return
	}
	var s SiteAuth
	var last sql.NullTime
	if err := a.DB.QueryRow(`SELECT id, name, domains, status, allow_notice, allow_app, last_used_at
		FROM api_keys WHERE id = ?`, id).Scan(&s.ID, &s.Name, &s.Domains, &s.Status, &s.AllowNotice, &s.AllowApp, &last); err != nil {
		util.ServerError(c, "读取网站授权失败")
		return
	}
	if last.Valid {
		s.LastUsedAt = last.Time.Format(time.RFC3339)
	}
	util.OK(c, s)
}

func boolToSmallint(v bool) int {
	if v {
		return 1
	}
	return 0
}
