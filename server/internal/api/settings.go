package api

import (
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

var settingDefaults = map[string]string{
	"site_name":         "MM",
	"site_description":  "跨平台即时通讯",
	"announcement":      "",
	"support_email":     "",
	"register_enabled":  "1",
	"maintenance_mode":  "0",
	"feedback_enabled":  "1",
	"app_download_note": "Android 下载后如提示风险，请在系统设置中允许安装未知来源应用。",
}

var settingEditable = []string{
	"site_name",
	"site_description",
	"announcement",
	"support_email",
	"register_enabled",
	"maintenance_mode",
	"feedback_enabled",
	"app_download_note",
}

func (a *App) settingValue(key string) string {
	fallback := settingDefaults[key]
	var v string
	if err := a.DB.QueryRow("SELECT v FROM settings WHERE k = ?", key).Scan(&v); err != nil {
		return fallback
	}
	return v
}

func (a *App) settingEnabled(key string) bool {
	v := strings.TrimSpace(a.settingValue(key))
	return v == "" || v == "1" || strings.EqualFold(v, "true")
}

func (a *App) settingsMap() map[string]string {
	out := make(map[string]string, len(settingDefaults))
	for k, fallback := range settingDefaults {
		out[k] = fallback
		var v string
		if err := a.DB.QueryRow("SELECT v FROM settings WHERE k = ?", k).Scan(&v); err == nil {
			out[k] = v
		}
	}
	return out
}

func (a *App) SiteConfig(c *gin.Context) {
	s := a.settingsMap()
	util.OK(c, gin.H{
		"site_name":         s["site_name"],
		"site_description":  s["site_description"],
		"announcement":      s["announcement"],
		"support_email":     s["support_email"],
		"register_enabled":  s["register_enabled"] == "1",
		"maintenance_mode":  s["maintenance_mode"] == "1",
		"feedback_enabled":  s["feedback_enabled"] == "1",
		"app_download_note": s["app_download_note"],
	})
}

func (a *App) AdminGetSettings(c *gin.Context) {
	util.OK(c, a.settingsMap())
}

func (a *App) AdminUpdateSettings(c *gin.Context) {
	var req map[string]string
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	allowed := make(map[string]bool, len(settingEditable))
	for _, k := range settingEditable {
		allowed[k] = true
	}
	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "保存配置失败")
		return
	}
	defer tx.Rollback()
	for k, v := range req {
		if !allowed[k] {
			continue
		}
		v = strings.TrimSpace(v)
		if len([]rune(v)) > 2000 {
			util.BadRequest(c, "配置内容过长")
			return
		}
		if k == "register_enabled" || k == "maintenance_mode" || k == "feedback_enabled" {
			if v != "0" && v != "1" {
				util.BadRequest(c, "开关配置只能为 0 或 1")
				return
			}
		}
		if _, err := tx.Exec("INSERT INTO settings (k, v) VALUES (?, ?) ON DUPLICATE KEY UPDATE v = VALUES(v)", k, v); err != nil {
			util.ServerError(c, "保存配置失败")
			return
		}
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "保存配置失败")
		return
	}
	util.OK(c, a.settingsMap())
}
