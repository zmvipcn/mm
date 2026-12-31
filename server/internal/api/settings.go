package api

import (
	"strconv"
	"strings"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

var settingDefaults = map[string]string{
	"site_name":                 "MM",
	"site_description":          "跨平台即时通讯",
	"announcement":              "",
	"support_email":             "",
	"register_enabled":          "1",
	"maintenance_mode":          "0",
	"feedback_enabled":          "1",
	"app_download_note":         "Android 下载后如提示风险，请在系统设置中允许安装未知来源应用。",
	"smtp_enabled":              "0",
	"smtp_host":                 "",
	"smtp_port":                 "465",
	"smtp_username":             "",
	"smtp_password":             "",
	"smtp_secure":               "ssl",
	"smtp_from":                 "",
	"smtp_from_name":            "MM",
	"sms_enabled":               "0",
	"sms_provider":              "aliyun",
	"aliyun_access_key_id":      "",
	"aliyun_access_key_secret":  "",
	"aliyun_sign_name":          "",
	"aliyun_template_code":      "",
	"tencent_secret_id":         "",
	"tencent_secret_key":        "",
	"tencent_sdk_app_id":        "",
	"tencent_sign_name":         "",
	"tencent_template_id":       "",
	"push_enabled":              "0",
	"push_badge_mode":           "number",
	"push_content_mode":         "signal",
	"push_xiaomi_enabled":       "0",
	"push_xiaomi_app_id":        "",
	"push_xiaomi_app_key":       "",
	"push_xiaomi_app_secret":    "",
	"push_huawei_enabled":       "0",
	"push_huawei_app_id":        "",
	"push_huawei_app_secret":    "",
	"push_huawei_client_id":     "",
	"push_huawei_client_secret": "",
	"push_huawei_uplink_hmac":   "",
	"push_huawei_receipt_key":   "",
	"push_honor_enabled":        "0",
	"push_honor_app_id":         "",
	"push_honor_app_secret":     "",
	"push_honor_client_id":      "",
	"push_honor_client_secret":  "",
	"push_oppo_enabled":         "0",
	"push_oppo_app_key":         "",
	"push_oppo_master_secret":   "",
	"push_vivo_enabled":         "0",
	"push_vivo_app_id":          "",
	"push_vivo_app_key":         "",
	"push_vivo_app_secret":      "",
	"push_fcm_enabled":          "0",
	"push_fcm_project_id":       "",
	"push_fcm_service_account":  "",
}

var settingSecrets = map[string]bool{
	"smtp_password":             true,
	"aliyun_access_key_secret":  true,
	"tencent_secret_key":        true,
	"push_xiaomi_app_secret":    true,
	"push_huawei_app_secret":    true,
	"push_huawei_client_secret": true,
	"push_huawei_uplink_hmac":   true,
	"push_huawei_receipt_key":   true,
	"push_honor_app_secret":     true,
	"push_honor_client_secret":  true,
	"push_oppo_master_secret":   true,
	"push_vivo_app_secret":      true,
	"push_fcm_service_account":  true,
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
	"smtp_enabled",
	"smtp_host",
	"smtp_port",
	"smtp_username",
	"smtp_password",
	"smtp_secure",
	"smtp_from",
	"smtp_from_name",
	"sms_enabled",
	"sms_provider",
	"aliyun_access_key_id",
	"aliyun_access_key_secret",
	"aliyun_sign_name",
	"aliyun_template_code",
	"tencent_secret_id",
	"tencent_secret_key",
	"tencent_sdk_app_id",
	"tencent_sign_name",
	"tencent_template_id",
	"push_enabled",
	"push_badge_mode",
	"push_content_mode",
	"push_xiaomi_enabled",
	"push_xiaomi_app_id",
	"push_xiaomi_app_key",
	"push_xiaomi_app_secret",
	"push_huawei_enabled",
	"push_huawei_app_id",
	"push_huawei_app_secret",
	"push_huawei_client_id",
	"push_huawei_client_secret",
	"push_huawei_uplink_hmac",
	"push_huawei_receipt_key",
	"push_honor_enabled",
	"push_honor_app_id",
	"push_honor_app_secret",
	"push_honor_client_id",
	"push_honor_client_secret",
	"push_oppo_enabled",
	"push_oppo_app_key",
	"push_oppo_master_secret",
	"push_vivo_enabled",
	"push_vivo_app_id",
	"push_vivo_app_key",
	"push_vivo_app_secret",
	"push_fcm_enabled",
	"push_fcm_project_id",
	"push_fcm_service_account",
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

func (a *App) adminSettingsMap() map[string]string {
	out := a.settingsMap()
	for key := range settingSecrets {
		if strings.TrimSpace(out[key]) != "" {
			out[key+"_set"] = "1"
		} else {
			out[key+"_set"] = "0"
		}
		out[key] = ""
	}
	return out
}

func (a *App) AdminGetSettings(c *gin.Context) {
	util.OK(c, a.nonPushSettingsMap())
}

func (a *App) nonPushSettingsMap() map[string]string {
	out := a.adminSettingsMap()
	for key := range out {
		if strings.HasPrefix(key, "push_") || key == "push_enabled" {
			delete(out, key)
		}
	}
	return out
}

func (a *App) pushSettingsMap() map[string]string {
	out := make(map[string]string)
	for key, value := range a.adminSettingsMap() {
		if strings.HasPrefix(key, "push_") || key == "push_enabled" {
			out[key] = value
		}
	}
	return out
}

func (a *App) AdminGetPushSettings(c *gin.Context) {
	util.OK(c, a.pushSettingsMap())
}

func (a *App) AdminUpdateSettings(c *gin.Context) {
	a.updateSettings(c, false)
}

func (a *App) AdminUpdatePushSettings(c *gin.Context) {
	a.updateSettings(c, true)
}

func (a *App) updateSettings(c *gin.Context, onlyPush bool) {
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
		if onlyPush {
			if !strings.HasPrefix(k, "push_") {
				continue
			}
		} else if strings.HasPrefix(k, "push_") {
			continue
		}
		if settingSecrets[k] {
			if v == "" {
				continue
			}
			limit := 500
			if k == "push_fcm_service_account" {
				limit = 8000
			}
			if len([]rune(v)) > limit {
				util.BadRequest(c, "密钥配置过长")
				return
			}
		} else {
			v = strings.TrimSpace(v)
			if len([]rune(v)) > 2000 {
				util.BadRequest(c, "配置内容过长")
				return
			}
		}
		if strings.HasSuffix(k, "_enabled") || k == "maintenance_mode" {
			if v != "0" && v != "1" {
				util.BadRequest(c, "开关配置只能为 0 或 1")
				return
			}
		}
		if k == "push_badge_mode" && v != "number" && v != "dot" && v != "off" {
			util.BadRequest(c, "角标模式不正确")
			return
		}
		if k == "push_content_mode" && v != "content" && v != "signal" {
			util.BadRequest(c, "推送内容模式不正确")
			return
		}
		if k == "smtp_secure" && v != "ssl" && v != "starttls" && v != "none" {
			util.BadRequest(c, "邮箱加密方式不正确")
			return
		}
		if k == "sms_provider" && v != "aliyun" && v != "tencent" {
			util.BadRequest(c, "短信服务商不正确")
			return
		}
		if k == "smtp_port" && v != "" {
			if n, err := strconv.Atoi(v); err != nil || n < 1 || n > 65535 {
				util.BadRequest(c, "邮箱端口不正确")
				return
			}
		}
		if _, err := tx.Exec("INSERT INTO settings (k, v) VALUES (?, ?) ON CONFLICT (k) DO UPDATE SET v = EXCLUDED.v", k, v); err != nil {
			util.ServerError(c, "保存配置失败")
			return
		}
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "保存配置失败")
		return
	}
	if onlyPush {
		util.OK(c, a.pushSettingsMap())
		return
	}
	util.OK(c, a.nonPushSettingsMap())
}
