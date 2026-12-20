package api

import (
	"net/url"
	"regexp"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

var miniAppIDPattern = regexp.MustCompile(`^[a-zA-Z0-9_-]{2,64}$`)

type miniApp struct {
	ID          int       `json:"id"`
	AppID       string    `json:"app_id"`
	Name        string    `json:"name"`
	Description string    `json:"description"`
	Icon        string    `json:"icon"`
	EntryURL    string    `json:"entry_url"`
	Version     string    `json:"version"`
	Permissions []string  `json:"permissions"`
	TargetGroup string    `json:"target_group"`
	Sort        int       `json:"sort"`
	Enabled     bool      `json:"enabled"`
	CreatedAt   time.Time `json:"created_at"`
	UpdatedAt   time.Time `json:"updated_at"`
}

const miniAppColumns = `id, app_id, name, description, icon, entry_url, version, permissions, target_group, sort, enabled, created_at, updated_at`

func splitPermissions(raw string) []string {
	out := make([]string, 0)
	for _, item := range strings.Split(raw, ",") {
		item = strings.TrimSpace(item)
		if item != "" {
			out = append(out, item)
		}
	}
	return out
}

func scanMiniApp(scan func(...any) error) (miniApp, error) {
	var item miniApp
	var perms string
	err := scan(
		&item.ID, &item.AppID, &item.Name, &item.Description, &item.Icon,
		&item.EntryURL, &item.Version, &perms, &item.TargetGroup, &item.Sort,
		&item.Enabled, &item.CreatedAt, &item.UpdatedAt,
	)
	item.Permissions = splitPermissions(perms)
	return item, err
}

type miniAppReq struct {
	AppID       string   `json:"app_id"`
	Name        string   `json:"name"`
	Description string   `json:"description"`
	Icon        string   `json:"icon"`
	EntryURL    string   `json:"entry_url"`
	Version     string   `json:"version"`
	Permissions []string `json:"permissions"`
	TargetGroup string   `json:"target_group"`
	Sort        int      `json:"sort"`
	Enabled     *bool    `json:"enabled"`
}

func normalizeMiniAppReq(req *miniAppReq) (bool, string) {
	req.AppID = strings.TrimSpace(req.AppID)
	req.Name = strings.TrimSpace(req.Name)
	req.Description = strings.TrimSpace(req.Description)
	req.Icon = strings.TrimSpace(req.Icon)
	req.EntryURL = strings.TrimSpace(req.EntryURL)
	req.Version = strings.TrimSpace(req.Version)
	req.TargetGroup = strings.TrimSpace(req.TargetGroup)
	if req.Version == "" {
		req.Version = "1.0.0"
	}
	if req.TargetGroup == "" {
		req.TargetGroup = "all"
	}
	if req.TargetGroup != "all" && req.TargetGroup != "test" && req.TargetGroup != "formal" {
		return false, "目标分组只能是 all、test 或 formal"
	}
	if req.AppID == "" || !miniAppIDPattern.MatchString(req.AppID) {
		return false, "app_id 需为 2-64 位字母、数字、下划线或短横线"
	}
	if req.Name == "" {
		return false, "请填写小程序名称"
	}
	if req.EntryURL == "" {
		return false, "请填写入口地址"
	}
	u, err := url.Parse(req.EntryURL)
	if err != nil || (u.Scheme != "https" && u.Scheme != "http") || u.Host == "" {
		return false, "入口地址必须是 http(s) 链接"
	}
	if strings.HasPrefix(u.Path, "/mini/") {
		prefix := "/mini/" + req.AppID + "/"
		if u.Path != "/mini/"+req.AppID && !strings.HasPrefix(u.Path, prefix) {
			return false, "小程序入口必须放在自己的 /mini/" + req.AppID + "/ 目录下"
		}
	}
	return true, ""
}

// ListMiniApps returns enabled mini-apps visible to the current user.
func (a *App) ListMiniApps(c *gin.Context) {
	uid := currentUID(c)
	group := "test"
	_ = a.DB.QueryRow(`SELECT user_group FROM users WHERE uid = ?`, uid).Scan(&group)
	group = strings.TrimSpace(group)
	if group == "" {
		group = "test"
	}

	rows, err := a.DB.Query(`SELECT `+miniAppColumns+`
		FROM mini_apps
		WHERE enabled = TRUE AND (target_group = 'all' OR target_group = ?)
		ORDER BY sort DESC, id ASC`, group)
	if err != nil {
		util.ServerError(c, "读取小程序失败")
		return
	}
	defer rows.Close()

	list := make([]miniApp, 0)
	for rows.Next() {
		item, err := scanMiniApp(rows.Scan)
		if err != nil {
			util.ServerError(c, "读取小程序失败")
			return
		}
		list = append(list, item)
	}
	util.OK(c, gin.H{"list": list})
}

// AdminListMiniApps lists all mini-apps for the admin console.
func (a *App) AdminListMiniApps(c *gin.Context) {
	keyword := strings.TrimSpace(c.Query("keyword"))
	where := ""
	args := make([]any, 0)
	if keyword != "" {
		where = " WHERE app_id ILIKE ? OR name ILIKE ?"
		like := "%" + keyword + "%"
		args = append(args, like, like)
	}

	rows, err := a.DB.Query(`SELECT `+miniAppColumns+` FROM mini_apps`+where+` ORDER BY sort DESC, id ASC`, args...)
	if err != nil {
		util.ServerError(c, "读取小程序失败")
		return
	}
	defer rows.Close()

	list := make([]miniApp, 0)
	for rows.Next() {
		item, err := scanMiniApp(rows.Scan)
		if err != nil {
			util.ServerError(c, "读取小程序失败")
			return
		}
		list = append(list, item)
	}
	util.OK(c, gin.H{"list": list, "total": len(list)})
}

// AdminCreateMiniApp creates a mini-app.
func (a *App) AdminCreateMiniApp(c *gin.Context) {
	var req miniAppReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	if ok, msg := normalizeMiniAppReq(&req); !ok {
		util.BadRequest(c, msg)
		return
	}
	enabled := true
	if req.Enabled != nil {
		enabled = *req.Enabled
	}
	id, err := a.DB.InsertReturningID(`INSERT INTO mini_apps
		(app_id, name, description, icon, entry_url, version, permissions, target_group, sort, enabled)
		VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
		req.AppID, req.Name, req.Description, req.Icon, req.EntryURL, req.Version,
		strings.Join(req.Permissions, ","), req.TargetGroup, req.Sort, enabled)
	if err != nil {
		if strings.Contains(strings.ToLower(err.Error()), "duplicate") || strings.Contains(err.Error(), "unique") {
			util.BadRequest(c, "该 app_id 已存在")
			return
		}
		util.ServerError(c, "创建小程序失败")
		return
	}
	item, err := a.miniAppByID(int(id))
	if err != nil {
		util.ServerError(c, "读取小程序失败")
		return
	}
	util.OK(c, item)
}

// AdminUpdateMiniApp updates a mini-app.
func (a *App) AdminUpdateMiniApp(c *gin.Context) {
	id, err := strconv.Atoi(c.Param("id"))
	if err != nil || id <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	var req miniAppReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	if ok, msg := normalizeMiniAppReq(&req); !ok {
		util.BadRequest(c, msg)
		return
	}
	enabled := true
	if req.Enabled != nil {
		enabled = *req.Enabled
	}
	res, err := a.DB.Exec(`UPDATE mini_apps SET
		app_id = ?, name = ?, description = ?, icon = ?, entry_url = ?, version = ?,
		permissions = ?, target_group = ?, sort = ?, enabled = ?, updated_at = NOW()
		WHERE id = ?`,
		req.AppID, req.Name, req.Description, req.Icon, req.EntryURL, req.Version,
		strings.Join(req.Permissions, ","), req.TargetGroup, req.Sort, enabled, id)
	if err != nil {
		if strings.Contains(strings.ToLower(err.Error()), "duplicate") || strings.Contains(err.Error(), "unique") {
			util.BadRequest(c, "该 app_id 已存在")
			return
		}
		util.ServerError(c, "更新小程序失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "小程序不存在")
		return
	}
	item, err := a.miniAppByID(id)
	if err != nil {
		util.ServerError(c, "读取小程序失败")
		return
	}
	util.OK(c, item)
}

// AdminDeleteMiniApp deletes a mini-app.
func (a *App) AdminDeleteMiniApp(c *gin.Context) {
	id, err := strconv.Atoi(c.Param("id"))
	if err != nil || id <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	if _, err := a.DB.Exec(`DELETE FROM mini_apps WHERE id = ?`, id); err != nil {
		util.ServerError(c, "删除小程序失败")
		return
	}
	util.OK(c, gin.H{"id": id})
}

func (a *App) miniAppByID(id int) (miniApp, error) {
	row := a.DB.QueryRow(`SELECT `+miniAppColumns+` FROM mini_apps WHERE id = ?`, id)
	return scanMiniApp(row.Scan)
}
