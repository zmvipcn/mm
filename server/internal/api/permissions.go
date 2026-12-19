package api

import (
	"database/sql"
	"sort"
	"strings"

	"github.com/gin-gonic/gin"
	mmdb "github.com/zmvipcn/mm/server/internal/db"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
)

type PermissionDef struct {
	Key         string `json:"key"`
	Label       string `json:"label"`
	Description string `json:"description"`
	SuperOnly   bool   `json:"super_only"`
}

type PermissionGroup struct {
	Key         string          `json:"key"`
	Label       string          `json:"label"`
	Permissions []PermissionDef `json:"permissions"`
}

const (
	PermDashboardView = "dashboard.view"

	PermUsersView          = "users.view"
	PermUsersCreate        = "users.create"
	PermUsersEdit          = "users.edit"
	PermUsersStatus        = "users.status"
	PermUsersResetPassword = "users.reset_password"
	PermUsersDelete        = "users.delete"
	PermUsersRole          = "users.role"
	PermUsersWalletView    = "users.wallet_view"
	PermUsersWalletAdjust  = "users.wallet_adjust"

	PermAppsView    = "apps.view"
	PermAppsUpload  = "apps.upload"
	PermAppsEdit    = "apps.edit"
	PermAppsPublish = "apps.publish"
	PermAppsOffline = "apps.offline"
	PermAppsDelete  = "apps.delete"

	PermMiniAppsView   = "miniapps.view"
	PermMiniAppsCreate = "miniapps.create"
	PermMiniAppsEdit   = "miniapps.edit"
	PermMiniAppsDelete = "miniapps.delete"

	PermSignupView   = "miniapps.signup.view"
	PermSignupEdit   = "miniapps.signup.edit"
	PermSignupDelete = "miniapps.signup.delete"

	PermFilesView     = "files.view"
	PermFilesUpload   = "files.upload"
	PermFilesDownload = "files.download"
	PermFilesDelete   = "files.delete"

	PermNoticesView   = "notices.view"
	PermNoticesCreate = "notices.create"
	PermNoticesDelete = "notices.delete"

	PermFeedbackView   = "feedback.view"
	PermFeedbackEdit   = "feedback.edit"
	PermFeedbackDelete = "feedback.delete"

	PermSubscriptionsView    = "subscriptions.view"
	PermSubscriptionsCreate  = "subscriptions.create"
	PermSubscriptionsEdit    = "subscriptions.edit"
	PermSubscriptionsModules = "subscriptions.modules"
	PermSubscriptionsPush    = "subscriptions.push"
	PermSubscriptionsDelete  = "subscriptions.delete"

	PermSystemMessagesView = "system_messages.view"
	PermSystemMessagesEdit = "system_messages.edit"
	PermSystemMessagesPush = "system_messages.push"

	PermSitesView = "sites.view"
	PermSitesEdit = "sites.edit"

	PermAPIKeysView   = "api_keys.view"
	PermAPIKeysCreate = "api_keys.create"
	PermAPIKeysEdit   = "api_keys.edit"
	PermAPIKeysRotate = "api_keys.rotate"
	PermAPIKeysDelete = "api_keys.delete"

	PermPushView = "push.view"
	PermPushEdit = "push.edit"

	PermSettingsView      = "settings.view"
	PermSettingsEdit      = "settings.edit"
	PermSettingsTestEmail = "settings.test_email"
	PermSettingsTestSMS   = "settings.test_sms"

	PermSystemInfo = "system.info"

	PermPermissionsManage = "permissions.manage"
)

var permissionCatalog = []PermissionGroup{
	{
		Key:   "dashboard",
		Label: "首页",
		Permissions: []PermissionDef{
			{Key: PermDashboardView, Label: "查看数据概览", Description: "查看首页统计、在线人数、待处理反馈数量"},
		},
	},
	{
		Key:   "users",
		Label: "用户管理",
		Permissions: []PermissionDef{
			{Key: PermUsersView, Label: "查看用户", Description: "查看用户列表、搜索和用户详情"},
			{Key: PermUsersCreate, Label: "新建用户", Description: "创建普通用户或管理员账号"},
			{Key: PermUsersEdit, Label: "编辑资料", Description: "修改昵称、真实姓名、手机、邮箱、签名和分组"},
			{Key: PermUsersStatus, Label: "启用/禁用", Description: "启用或禁用用户账号"},
			{Key: PermUsersResetPassword, Label: "重置密码", Description: "重置用户登录密码"},
			{Key: PermUsersDelete, Label: "删除用户", Description: "删除用户及其会话、钱包等数据"},
			{Key: PermUsersRole, Label: "调整角色", Description: "调整管理员角色", SuperOnly: true},
			{Key: PermUsersWalletView, Label: "查看 M豆", Description: "查看用户 M豆余额和流水"},
			{Key: PermUsersWalletAdjust, Label: "调整 M豆", Description: "增加或扣减用户 M豆余额"},
		},
	},
	{
		Key:   "apps",
		Label: "客户端管理",
		Permissions: []PermissionDef{
			{Key: PermAppsView, Label: "查看版本", Description: "查看客户端版本列表和发布记录"},
			{Key: PermAppsUpload, Label: "上传客户端", Description: "上传 APK/HAP 安装包并创建版本"},
			{Key: PermAppsEdit, Label: "编辑版本", Description: "修改版本说明、更新方式和目标范围"},
			{Key: PermAppsPublish, Label: "推送版本", Description: "向测试分组或全量用户发布版本"},
			{Key: PermAppsOffline, Label: "下线版本", Description: "下线已发布版本"},
			{Key: PermAppsDelete, Label: "删除版本", Description: "删除客户端版本和安装包"},
		},
	},
	{
		Key:   "miniapps",
		Label: "小程序",
		Permissions: []PermissionDef{
			{Key: PermMiniAppsView, Label: "查看小程序", Description: "查看 H5/WebView 小程序列表和配置"},
			{Key: PermMiniAppsCreate, Label: "新建小程序", Description: "创建新的 H5 小程序入口"},
			{Key: PermMiniAppsEdit, Label: "编辑小程序", Description: "修改小程序入口、版本、权限和发布分组"},
			{Key: PermMiniAppsDelete, Label: "删除小程序", Description: "删除小程序配置"},
		},
	},
	{
		Key:   "mini_signup",
		Label: "小程序 · 活动报名",
		Permissions: []PermissionDef{
			{Key: PermSignupView, Label: "查看活动/名单", Description: "查看活动列表与报名名单"},
			{Key: PermSignupEdit, Label: "编辑活动", Description: "创建、编辑活动及移除报名记录"},
			{Key: PermSignupDelete, Label: "删除活动", Description: "删除活动及其报名记录"},
		},
	},
	{
		Key:   "files",
		Label: "文件管理",
		Permissions: []PermissionDef{
			{Key: PermFilesView, Label: "查看文件", Description: "查看上传目录和私有文件列表"},
			{Key: PermFilesUpload, Label: "上传文件", Description: "上传私有文件"},
			{Key: PermFilesDownload, Label: "下载/打开", Description: "下载文件或打开文件链接"},
			{Key: PermFilesDelete, Label: "删除文件", Description: "删除服务器上的文件"},
		},
	},
	{
		Key:   "messages",
		Label: "消息与反馈",
		Permissions: []PermissionDef{
			{Key: PermNoticesView, Label: "查看通知", Description: "查看系统通知列表"},
			{Key: PermNoticesCreate, Label: "发布通知", Description: "创建并发送系统通知"},
			{Key: PermNoticesDelete, Label: "删除通知", Description: "删除系统通知"},
			{Key: PermFeedbackView, Label: "查看反馈", Description: "查看用户反馈"},
			{Key: PermFeedbackEdit, Label: "处理反馈", Description: "修改反馈状态和回复内容"},
			{Key: PermFeedbackDelete, Label: "删除反馈", Description: "删除用户反馈"},
		},
	},
	{
		Key:   "subscriptions",
		Label: "订阅号",
		Permissions: []PermissionDef{
			{Key: PermSubscriptionsView, Label: "查看订阅号", Description: "查看系统订阅号和自定义订阅号"},
			{Key: PermSubscriptionsCreate, Label: "新建订阅号", Description: "创建普通订阅号"},
			{Key: PermSubscriptionsEdit, Label: "编辑订阅号", Description: "修改订阅号基础资料"},
			{Key: PermSubscriptionsModules, Label: "聊天窗口配置", Description: "配置订阅号聊天窗口模块和底部菜单"},
			{Key: PermSubscriptionsPush, Label: "推送消息", Description: "向订阅号用户群发消息"},
			{Key: PermSubscriptionsDelete, Label: "删除订阅号", Description: "删除订阅号及其聊天记录"},
		},
	},
	{
		Key:   "system_messages",
		Label: "系统消息",
		Permissions: []PermissionDef{
			{Key: PermSystemMessagesView, Label: "查看系统消息", Description: "查看系统订阅号的推送接口、规则和发送记录"},
			{Key: PermSystemMessagesEdit, Label: "编辑系统消息", Description: "配置推送接口、触发规则、定时任务和转发 Webhook"},
			{Key: PermSystemMessagesPush, Label: "测试系统推送", Description: "向指定用户发送系统推送测试消息"},
		},
	},
	{
		Key:   "sites",
		Label: "网站授权",
		Permissions: []PermissionDef{
			{Key: PermSitesView, Label: "查看网站授权", Description: "查看第三方网站授权状态和配置"},
			{Key: PermSitesEdit, Label: "修改网站授权", Description: "开启或关闭网站登录、聊天等授权"},
		},
	},
	{
		Key:   "api_keys",
		Label: "API 密钥",
		Permissions: []PermissionDef{
			{Key: PermAPIKeysView, Label: "查看密钥", Description: "查看 API 密钥列表和权限范围"},
			{Key: PermAPIKeysCreate, Label: "新建密钥", Description: "创建新的 API 密钥"},
			{Key: PermAPIKeysEdit, Label: "编辑密钥", Description: "修改密钥名称、域名和权限范围"},
			{Key: PermAPIKeysRotate, Label: "轮换密钥", Description: "重新生成密钥内容"},
			{Key: PermAPIKeysDelete, Label: "删除密钥", Description: "删除 API 密钥"},
		},
	},
	{
		Key:   "push",
		Label: "推送配置",
		Permissions: []PermissionDef{
			{Key: PermPushView, Label: "查看推送配置", Description: "查看厂商推送参数和配置步骤"},
			{Key: PermPushEdit, Label: "修改推送配置", Description: "修改厂商推送参数和全局推送策略"},
		},
	},
	{
		Key:   "settings",
		Label: "系统配置",
		Permissions: []PermissionDef{
			{Key: PermSettingsView, Label: "查看系统配置", Description: "查看站点、注册、邮件和短信配置"},
			{Key: PermSettingsEdit, Label: "修改系统配置", Description: "保存站点、注册、邮件和短信配置"},
			{Key: PermSettingsTestEmail, Label: "测试邮件", Description: "发送测试邮件"},
			{Key: PermSettingsTestSMS, Label: "测试短信", Description: "发送测试短信"},
		},
	},
	{
		Key:   "system",
		Label: "系统",
		Permissions: []PermissionDef{
			{Key: PermSystemInfo, Label: "查看系统信息", Description: "查看服务器和运行环境信息"},
			{Key: PermPermissionsManage, Label: "管理员权限管理", Description: "为管理员分配详细操作权限", SuperOnly: true},
		},
	},
}

var permissionDefs = func() map[string]PermissionDef {
	out := make(map[string]PermissionDef)
	for _, group := range permissionCatalog {
		for _, p := range group.Permissions {
			out[p.Key] = p
		}
	}
	return out
}()

var allPermissionKeys = func() []string {
	out := make([]string, 0, len(permissionDefs))
	for _, group := range permissionCatalog {
		for _, p := range group.Permissions {
			out = append(out, p.Key)
		}
	}
	return out
}()

var nonSuperPermissionKeys = func() []string {
	out := make([]string, 0, len(permissionDefs))
	for _, key := range allPermissionKeys {
		if !permissionDefs[key].SuperOnly {
			out = append(out, key)
		}
	}
	return out
}()

var defaultAdminPermissionKeys = []string{
	PermDashboardView,
	PermUsersView,
	PermUsersCreate,
	PermUsersEdit,
	PermUsersStatus,
	PermUsersResetPassword,
	PermUsersWalletView,
	PermAppsView,
	PermAppsUpload,
	PermAppsEdit,
	PermAppsPublish,
	PermAppsOffline,
	PermMiniAppsView,
	PermMiniAppsCreate,
	PermMiniAppsEdit,
	PermSignupView,
	PermSignupEdit,
	PermFilesView,
	PermFilesUpload,
	PermFilesDownload,
	PermNoticesView,
	PermNoticesCreate,
	PermFeedbackView,
	PermFeedbackEdit,
	PermSubscriptionsView,
	PermSubscriptionsCreate,
	PermSubscriptionsEdit,
	PermSubscriptionsModules,
	PermSubscriptionsPush,
	PermSystemMessagesView,
	PermSystemMessagesEdit,
	PermSystemMessagesPush,
	PermSitesView,
	PermPushView,
	PermSettingsView,
	PermSystemInfo,
}

func isPermissionKey(key string) bool {
	_, ok := permissionDefs[key]
	return ok
}

func (a *App) permissionKeysForUID(uid int, role string) ([]string, error) {
	if role == "super_admin" {
		out := make([]string, len(allPermissionKeys))
		copy(out, allPermissionKeys)
		return out, nil
	}
	rows, err := a.DB.Query("SELECT permission FROM admin_permissions WHERE uid = ? ORDER BY permission", uid)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	out := make([]string, 0)
	for rows.Next() {
		var key string
		if err := rows.Scan(&key); err != nil {
			return nil, err
		}
		if isPermissionKey(key) {
			out = append(out, key)
		}
	}
	return out, rows.Err()
}

func (a *App) permissionSetForUID(uid int, role string) (map[string]bool, error) {
	keys, err := a.permissionKeysForUID(uid, role)
	if err != nil {
		return nil, err
	}
	set := make(map[string]bool, len(keys))
	for _, key := range keys {
		set[key] = true
	}
	return set, nil
}

func (a *App) attachPermissions(u *model.User) {
	if u == nil {
		return
	}
	u.IsSuper = u.Role == "super_admin"
	keys, err := a.permissionKeysForUID(u.UID, u.Role)
	if err == nil {
		u.Permissions = keys
	}
}

func (a *App) hasPermission(c *gin.Context, key string) bool {
	if currentRole(c) == "super_admin" {
		return true
	}
	v, ok := c.Get("permissions")
	if !ok {
		return false
	}
	set, ok := v.(map[string]bool)
	return ok && set[key]
}

func (a *App) RequirePermission(key string) gin.HandlerFunc {
	return func(c *gin.Context) {
		if a.hasPermission(c, key) {
			c.Next()
			return
		}
		util.Forbidden(c, "没有该操作权限")
		c.Abort()
	}
}

func (a *App) RequireAnyPermission(keys ...string) gin.HandlerFunc {
	return func(c *gin.Context) {
		if currentRole(c) == "super_admin" {
			c.Next()
			return
		}
		for _, key := range keys {
			if a.hasPermission(c, key) {
				c.Next()
				return
			}
		}
		util.Forbidden(c, "没有该操作权限")
		c.Abort()
	}
}

func (a *App) SuperOnly() gin.HandlerFunc {
	return func(c *gin.Context) {
		if currentRole(c) != "super_admin" {
			util.Forbidden(c, "需要超级管理员权限")
			c.Abort()
			return
		}
		c.Next()
	}
}

type permissionExecer interface {
	Exec(query string, args ...any) (sql.Result, error)
}

func insertPermissionRows(exec permissionExecer, uid int, keys []string) error {
	for _, key := range keys {
		if _, err := exec.Exec("INSERT INTO admin_permissions (uid, permission) VALUES (?, ?) ON CONFLICT (uid, permission) DO NOTHING", uid, key); err != nil {
			return err
		}
	}
	return nil
}

func (a *App) replacePermissions(uid int, keys []string) error {
	tx, err := a.DB.Begin()
	if err != nil {
		return err
	}
	defer tx.Rollback()
	if _, err := tx.Exec("DELETE FROM admin_permissions WHERE uid = ?", uid); err != nil {
		return err
	}
	if err := insertPermissionRows(tx, uid, keys); err != nil {
		return err
	}
	return tx.Commit()
}

func (a *App) clearPermissions(uid int) error {
	_, err := a.DB.Exec("DELETE FROM admin_permissions WHERE uid = ?", uid)
	return err
}

func (a *App) grantDefaultPermissions(uid int) error {
	return a.replacePermissions(uid, defaultAdminPermissionKeys)
}

type adminPermissionUser struct {
	UID         int      `json:"uid"`
	Username    string   `json:"username"`
	Nickname    string   `json:"nickname"`
	Avatar      string   `json:"avatar"`
	Role        string   `json:"role"`
	Status      int      `json:"status"`
	Permissions []string `json:"permissions"`
	IsSuper     bool     `json:"is_super"`
}

func (a *App) AdminGetPermissions(c *gin.Context) {
	rows, err := a.DB.Query(`SELECT uid, username, nickname, avatar, role, status
		FROM users WHERE role IN ('admin','super_admin')
		ORDER BY CASE role WHEN 'super_admin' THEN 0 ELSE 1 END, uid ASC`)
	if err != nil {
		util.ServerError(c, "读取管理员列表失败")
		return
	}
	defer rows.Close()
	admins := make([]adminPermissionUser, 0)
	for rows.Next() {
		var u adminPermissionUser
		if err := rows.Scan(&u.UID, &u.Username, &u.Nickname, &u.Avatar, &u.Role, &u.Status); err != nil {
			util.ServerError(c, "读取管理员列表失败")
			return
		}
		u.IsSuper = u.Role == "super_admin"
		keys, err := a.permissionKeysForUID(u.UID, u.Role)
		if err != nil {
			util.ServerError(c, "读取管理员权限失败")
			return
		}
		u.Permissions = keys
		admins = append(admins, u)
	}
	if err := rows.Err(); err != nil {
		util.ServerError(c, "读取管理员列表失败")
		return
	}
	util.OK(c, gin.H{"groups": permissionCatalog, "admins": admins})
}

type updatePermissionsReq struct {
	Permissions []string `json:"permissions"`
}

func (a *App) AdminUpdatePermissions(c *gin.Context) {
	uid := atoiDefault(c.Param("uid"), 0)
	if uid <= 0 {
		util.BadRequest(c, "管理员 ID 不正确")
		return
	}
	target, err := a.userByUID(uid)
	if err != nil || target == nil {
		util.NotFound(c, "管理员不存在")
		return
	}
	if target.Role != "admin" {
		util.BadRequest(c, "只能为普通管理员分配权限")
		return
	}
	var req updatePermissionsReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	seen := make(map[string]bool, len(req.Permissions))
	keys := make([]string, 0, len(req.Permissions))
	for _, raw := range req.Permissions {
		key := strings.TrimSpace(raw)
		if key == "" || seen[key] {
			continue
		}
		def, ok := permissionDefs[key]
		if !ok {
			util.BadRequest(c, "包含未知权限："+key)
			return
		}
		if def.SuperOnly {
			util.BadRequest(c, "该权限仅超级管理员拥有")
			return
		}
		seen[key] = true
		keys = append(keys, key)
	}
	sort.Strings(keys)
	if err := a.replacePermissions(uid, keys); err != nil {
		util.ServerError(c, "保存管理员权限失败")
		return
	}
	util.OK(c, gin.H{"uid": uid, "permissions": keys})
}

func seedPermissionMarkerDone(db *mmdb.DB, key string) (bool, error) {
	var n int
	if err := db.QueryRow("SELECT COUNT(*) FROM settings WHERE k = ?", key).Scan(&n); err != nil {
		return false, err
	}
	return n > 0, nil
}

func seedAdminUIDs(db *mmdb.DB) ([]int, error) {
	rows, err := db.Query("SELECT uid FROM users WHERE role = 'admin'")
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	uids := make([]int, 0)
	for rows.Next() {
		var uid int
		if err := rows.Scan(&uid); err != nil {
			return nil, err
		}
		uids = append(uids, uid)
	}
	return uids, rows.Err()
}

func seedPermissionRows(db *mmdb.DB, marker string, keys []string) error {
	done, err := seedPermissionMarkerDone(db, marker)
	if err != nil || done {
		return err
	}
	uids, err := seedAdminUIDs(db)
	if err != nil {
		return err
	}
	tx, err := db.Begin()
	if err != nil {
		return err
	}
	defer tx.Rollback()
	for _, uid := range uids {
		if err := insertPermissionRows(tx, uid, keys); err != nil {
			return err
		}
	}
	if _, err := tx.Exec("INSERT INTO settings (k, v) VALUES (?, ?) ON CONFLICT (k) DO NOTHING", marker, "1"); err != nil {
		return err
	}
	return tx.Commit()
}

func SeedAdminPermissions(db *mmdb.DB) error {
	if err := seedPermissionRows(db, "admin_permissions_seeded_v1", nonSuperPermissionKeys); err != nil {
		return err
	}
	if err := seedPermissionRows(db, "admin_permissions_seeded_v2", []string{
		PermSystemMessagesView,
		PermSystemMessagesEdit,
		PermSystemMessagesPush,
	}); err != nil {
		return err
	}
	if err := seedPermissionRows(db, "admin_permissions_seeded_v3", []string{
		PermMiniAppsView,
		PermMiniAppsCreate,
		PermMiniAppsEdit,
		PermMiniAppsDelete,
	}); err != nil {
		return err
	}
	return seedPermissionRows(db, "admin_permissions_seeded_v4", []string{
		PermSignupView,
		PermSignupEdit,
		PermSignupDelete,
	})
}
