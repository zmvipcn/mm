package api

import (
	"database/sql"
	"fmt"
	"io"
	"log"
	"mime/multipart"
	"net/http"
	"os"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"github.com/zmvipcn/mm/server/internal/util"
)

const maxAppPackageSize = 300 << 20

var appVersionRe = regexp.MustCompile(`^[0-9A-Za-z._-]{1,32}$`)

type AppRelease struct {
	ID           int64        `json:"id"`
	Platform     string       `json:"platform"`
	Version      string       `json:"version"`
	Build        int          `json:"build"`
	FileName     string       `json:"file_name"`
	FileURL      string       `json:"file_url"`
	FileSize     int64        `json:"file_size"`
	Changelog    string       `json:"changelog"`
	ForceUpdate  bool         `json:"force_update"`
	TargetGroup  string       `json:"target_group"`
	TargetSite   int64        `json:"target_site"`
	Status       string       `json:"status"`
	Downloads    int          `json:"downloads"`
	CreatedBy    int          `json:"created_by"`
	CreatedAt    time.Time    `json:"created_at"`
	UpdatedAt    time.Time    `json:"updated_at"`
	PublishedAt  sql.NullTime `json:"-"`
	PublishedTxt string       `json:"published_at,omitempty"`
}

func scanAppRelease(row interface{ Scan(...interface{}) error }) (AppRelease, error) {
	var r AppRelease
	err := row.Scan(&r.ID, &r.Platform, &r.Version, &r.Build, &r.FileName, &r.FileURL,
		&r.FileSize, &r.Changelog, &r.ForceUpdate, &r.TargetGroup, &r.TargetSite, &r.Status,
		&r.Downloads, &r.CreatedBy, &r.CreatedAt, &r.UpdatedAt, &r.PublishedAt)
	if err != nil {
		return r, err
	}
	if r.PublishedAt.Valid {
		r.PublishedTxt = r.PublishedAt.Time.Format(time.RFC3339)
	}
	return r, nil
}

func validPlatform(p string) bool {
	return p == "android" || p == "android-admin" || p == "harmony" || p == "harmony-admin" || p == "ios"
}

func validTargetGroup(g string) bool {
	return g == "test" || g == "trial" || g == "formal" || g == "all"
}

func appFileExt(platform string) map[string]bool {
	switch platform {
	case "android", "android-admin":
		return map[string]bool{".apk": true}
	case "harmony", "harmony-admin":
		return map[string]bool{".hap": true, ".zip": true}
	case "ios":
		return map[string]bool{".ipa": true, ".zip": true}
	default:
		return map[string]bool{}
	}
}

func (a *App) AdminListApps(c *gin.Context) {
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
	if p := c.Query("platform"); validPlatform(p) {
		where = append(where, "platform = ?")
		args = append(args, p)
	}
	if s := c.Query("status"); s != "" {
		where = append(where, "status = ?")
		args = append(args, s)
	}
	if q := strings.TrimSpace(c.Query("q")); q != "" {
		where = append(where, "(version LIKE ? OR changelog LIKE ?)")
		like := "%" + q + "%"
		args = append(args, like, like)
	}
	clause := strings.Join(where, " AND ")
	var total int
	if err := a.DB.QueryRow("SELECT COUNT(*) FROM app_releases WHERE "+clause, args...).Scan(&total); err != nil {
		util.ServerError(c, "读取客户端版本失败")
		return
	}
	listArgs := append(append([]interface{}{}, args...), size, (page-1)*size)
	rows, err := a.DB.Query(`SELECT id, platform, version, build, file_name, file_url, file_size, changelog,
		force_update, target_group, target_site, status, downloads, created_by, created_at, updated_at, published_at
		FROM app_releases WHERE `+clause+` ORDER BY id DESC LIMIT ? OFFSET ?`, listArgs...)
	if err != nil {
		util.ServerError(c, "读取客户端版本失败")
		return
	}
	defer rows.Close()
	list := make([]AppRelease, 0)
	for rows.Next() {
		r, err := scanAppRelease(rows)
		if err == nil {
			list = append(list, r)
		}
	}
	util.OK(c, gin.H{"list": list, "total": total, "page": page, "size": size})
}

func (a *App) AdminCreateApp(c *gin.Context) {
	c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, maxAppPackageSize)
	platform := c.PostForm("platform")
	if !validPlatform(platform) {
		util.BadRequest(c, "客户端平台不正确")
		return
	}
	version := strings.TrimSpace(c.PostForm("version"))
	if !appVersionRe.MatchString(version) {
		util.BadRequest(c, "版本号格式不正确")
		return
	}
	build := atoiDefault(c.PostForm("build"), 0)
	changelog := strings.TrimSpace(c.PostForm("changelog"))
	force := c.PostForm("force_update") == "1" || c.PostForm("force_update") == "true"
	forceValue := 0
	if force {
		forceValue = 1
	}
	target := c.PostForm("target_group")
	if target == "" {
		target = "test"
	}
	if !validTargetGroup(target) {
		util.BadRequest(c, "推送分组不正确")
		return
	}
	targetSite := int64(atoiDefault(c.PostForm("target_site"), 0))
	if targetSite < 0 {
		util.BadRequest(c, "推送网站不正确")
		return
	}
	if targetSite > 0 {
		var n int
		if err := a.DB.QueryRow("SELECT COUNT(*) FROM api_keys WHERE id = ?", targetSite).Scan(&n); err != nil || n == 0 {
			util.BadRequest(c, "推送网站不存在")
			return
		}
	}
	header, err := c.FormFile("file")
	if err != nil {
		util.BadRequest(c, "请选择安装包文件")
		return
	}
	if header.Size <= 0 || header.Size > maxAppPackageSize {
		util.BadRequest(c, "安装包大小不能超过 300MB")
		return
	}
	ext := strings.ToLower(filepath.Ext(header.Filename))
	if !appFileExt(platform)[ext] {
		util.BadRequest(c, "安装包格式不正确")
		return
	}
	dir := filepath.Join(a.Cfg.DownloadDir, "apps", platform)
	if err := os.MkdirAll(dir, 0755); err != nil {
		log.Printf("admin create app: mkdir %s: %v", dir, err)
		util.ServerError(c, "创建安装包目录失败")
		return
	}
	name := fmt.Sprintf("%s-%d-%s%s", version, time.Now().Unix(), uuid.NewString()[:8], ext)
	dst := filepath.Join(dir, name)
	if err := saveMultipartFile(header, dst); err != nil {
		log.Printf("admin create app: save %s: %v", dst, err)
		util.ServerError(c, "保存安装包失败")
		return
	}
	url := "/downloads/apps/" + platform + "/" + name
	id, err := a.DB.InsertReturningID(`INSERT INTO app_releases
		(platform, version, build, file_name, file_url, file_size, changelog, force_update, target_group, target_site, status, created_by)
		VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'draft', ?)`,
		platform, version, build, header.Filename, url, header.Size, changelog, forceValue, target, targetSite, currentUID(c))
	if err != nil {
		log.Printf("admin create app: insert release %s %s build %d: %v", platform, version, build, err)
		_ = os.Remove(dst)
		util.ServerError(c, "保存客户端版本失败")
		return
	}
	row := a.DB.QueryRow(`SELECT id, platform, version, build, file_name, file_url, file_size, changelog,
		force_update, target_group, target_site, status, downloads, created_by, created_at, updated_at, published_at
		FROM app_releases WHERE id = ?`, id)
	r, err := scanAppRelease(row)
	if err != nil {
		util.ServerError(c, "读取客户端版本失败")
		return
	}
	util.OK(c, r)
}

func saveMultipartFile(file *multipart.FileHeader, dst string) error {
	src, err := file.Open()
	if err != nil {
		return err
	}
	defer src.Close()
	out, err := os.Create(dst)
	if err != nil {
		return err
	}
	defer out.Close()
	_, err = io.Copy(out, src)
	return err
}

type adminUpdateAppReq struct {
	Version     *string `json:"version"`
	Build       *int    `json:"build"`
	Changelog   *string `json:"changelog"`
	ForceUpdate *bool   `json:"force_update"`
	TargetGroup *string `json:"target_group"`
	TargetSite  *int64  `json:"target_site"`
	Status      *string `json:"status"`
}

func (a *App) AdminUpdateApp(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	var req adminUpdateAppReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	var currentStatus string
	if err := a.DB.QueryRow("SELECT status FROM app_releases WHERE id = ?", id).Scan(&currentStatus); err != nil {
		util.NotFound(c, "版本不存在")
		return
	}
	if (req.TargetGroup != nil || req.TargetSite != nil) && currentStatus == "published" && !a.hasPermission(c, PermAppsPublish) {
		util.Forbidden(c, "没有推送版本的权限")
		return
	}
	sets := []string{}
	args := []interface{}{}
	if req.Version != nil {
		v := strings.TrimSpace(*req.Version)
		if !appVersionRe.MatchString(v) {
			util.BadRequest(c, "版本号格式不正确")
			return
		}
		sets = append(sets, "version = ?")
		args = append(args, v)
	}
	if req.Build != nil {
		if *req.Build < 0 {
			util.BadRequest(c, "构建号不正确")
			return
		}
		sets = append(sets, "build = ?")
		args = append(args, *req.Build)
	}
	if req.Changelog != nil {
		sets = append(sets, "changelog = ?")
		args = append(args, strings.TrimSpace(*req.Changelog))
	}
	if req.ForceUpdate != nil {
		sets = append(sets, "force_update = ?")
		v := 0
		if *req.ForceUpdate {
			v = 1
		}
		args = append(args, v)
	}
	if req.TargetGroup != nil {
		if !validTargetGroup(*req.TargetGroup) {
			util.BadRequest(c, "推送分组不正确")
			return
		}
		sets = append(sets, "target_group = ?")
		args = append(args, *req.TargetGroup)
	}
	if req.TargetSite != nil {
		if *req.TargetSite < 0 {
			util.BadRequest(c, "推送网站不正确")
			return
		}
		if *req.TargetSite > 0 {
			var n int
			if err := a.DB.QueryRow("SELECT COUNT(*) FROM api_keys WHERE id = ?", *req.TargetSite).Scan(&n); err != nil || n == 0 {
				util.BadRequest(c, "推送网站不存在")
				return
			}
		}
		sets = append(sets, "target_site = ?")
		args = append(args, *req.TargetSite)
	}
	if req.Status != nil {
		if *req.Status != "draft" && *req.Status != "published" && *req.Status != "offline" {
			util.BadRequest(c, "状态不正确")
			return
		}
		if *req.Status != currentStatus {
			switch *req.Status {
			case "published":
				if !a.hasPermission(c, PermAppsPublish) {
					util.Forbidden(c, "没有推送版本的权限")
					return
				}
			case "offline", "draft":
				if !a.hasPermission(c, PermAppsOffline) {
					util.Forbidden(c, "没有下线版本的权限")
					return
				}
			}
		}
		sets = append(sets, "status = ?")
		args = append(args, *req.Status)
		if *req.Status == "published" {
			sets = append(sets, "published_at = NOW()")
		}
	}
	if len(sets) == 0 {
		util.BadRequest(c, "没有需要更新的内容")
		return
	}
	args = append(args, id)
	res, err := a.DB.Exec("UPDATE app_releases SET "+strings.Join(sets, ", ")+" WHERE id = ?", args...)
	if err != nil {
		util.ServerError(c, "保存客户端版本失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "版本不存在")
		return
	}
	a.respondAppRelease(c, id)
}

type pushAppReq struct {
	TargetGroup string `json:"target_group"`
	TargetSite  *int64 `json:"target_site"`
}

func (a *App) AdminPushApp(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	var req pushAppReq
	_ = c.ShouldBindJSON(&req)
	if req.TargetGroup == "" {
		_ = a.DB.QueryRow("SELECT target_group FROM app_releases WHERE id = ?", id).Scan(&req.TargetGroup)
	}
	if !validTargetGroup(req.TargetGroup) {
		util.BadRequest(c, "推送分组不正确")
		return
	}
	if req.TargetSite != nil {
		if *req.TargetSite < 0 {
			util.BadRequest(c, "推送网站不正确")
			return
		}
		if *req.TargetSite > 0 {
			var n int
			if err := a.DB.QueryRow("SELECT COUNT(*) FROM api_keys WHERE id = ?", *req.TargetSite).Scan(&n); err != nil || n == 0 {
				util.BadRequest(c, "推送网站不存在")
				return
			}
		}
	}
	var res sql.Result
	var err error
	if req.TargetSite != nil {
		res, err = a.DB.Exec(`UPDATE app_releases SET status = 'published', target_group = ?, target_site = ?, published_at = NOW() WHERE id = ?`,
			req.TargetGroup, *req.TargetSite, id)
	} else {
		res, err = a.DB.Exec(`UPDATE app_releases SET status = 'published', target_group = ?, published_at = NOW() WHERE id = ?`,
			req.TargetGroup, id)
	}
	if err != nil {
		util.ServerError(c, "推送失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "版本不存在")
		return
	}
	a.respondAppRelease(c, id)
}

func (a *App) AdminOfflineApp(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	res, err := a.DB.Exec("UPDATE app_releases SET status = 'offline' WHERE id = ?", id)
	if err != nil {
		util.ServerError(c, "下线失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "版本不存在")
		return
	}
	a.respondAppRelease(c, id)
}

func (a *App) AdminDeleteApp(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	var fileURL string
	if err := a.DB.QueryRow("SELECT file_url FROM app_releases WHERE id = ?", id).Scan(&fileURL); err != nil {
		util.NotFound(c, "版本不存在")
		return
	}
	if _, err := a.DB.Exec("DELETE FROM app_releases WHERE id = ?", id); err != nil {
		util.ServerError(c, "删除失败")
		return
	}
	if strings.HasPrefix(fileURL, "/downloads/") {
		rel := strings.TrimPrefix(fileURL, "/downloads/")
		full := filepath.Join(a.Cfg.DownloadDir, filepath.FromSlash(rel))
		if strings.HasPrefix(full, filepath.Clean(a.Cfg.DownloadDir)+string(os.PathSeparator)) {
			_ = os.Remove(full)
		}
	}
	util.OK(c, nil)
}

func (a *App) respondAppRelease(c *gin.Context, id int64) {
	row := a.DB.QueryRow(`SELECT id, platform, version, build, file_name, file_url, file_size, changelog,
		force_update, target_group, target_site, status, downloads, created_by, created_at, updated_at, published_at
		FROM app_releases WHERE id = ?`, id)
	r, err := scanAppRelease(row)
	if err != nil {
		util.ServerError(c, "读取客户端版本失败")
		return
	}
	util.OK(c, r)
}

func (a *App) AppLatest(c *gin.Context) {
	platform := c.DefaultQuery("platform", "android")
	if !validPlatform(platform) {
		util.BadRequest(c, "客户端平台不正确")
		return
	}
	group := c.DefaultQuery("group", "formal")
	rows, err := a.DB.Query(`SELECT id, platform, version, build, file_name, file_url, file_size, changelog,
		force_update, target_group, target_site, status, downloads, created_by, created_at, updated_at, published_at
		FROM app_releases WHERE platform = ? AND status = 'published' AND target_site = 0
		ORDER BY build DESC, id DESC`, platform)
	if err != nil {
		util.ServerError(c, "读取客户端版本失败")
		return
	}
	defer rows.Close()
	var latest *AppRelease
	for rows.Next() {
		r, err := scanAppRelease(rows)
		if err != nil {
			continue
		}
		// 管理端始终获取最新的管理端构建，避免因推送分组不同而检测不到更新。
		adminBypass := platform == "android-admin" && group == "all"
		if !adminBypass && r.TargetGroup != "all" && r.TargetGroup != group {
			continue
		}
		latest = &r
		break
	}
	currentVersion := strings.TrimSpace(c.Query("version"))
	currentBuild := atoiDefault(c.Query("build"), 0)
	updateAvailable := latest != nil
	if latest != nil && currentVersion != "" {
		cmp := compareVersion(latest.Version, currentVersion)
		updateAvailable = cmp > 0 || (cmp == 0 && latest.Build > currentBuild)
	}
	util.OK(c, gin.H{"release": latest, "update_available": updateAvailable})
}

func (a *App) OpenAppLatest(c *gin.Context) {
	keyID, _ := c.Get("api_key_id")
	siteID, _ := keyID.(int64)
	var allowed int
	if err := a.DB.QueryRow("SELECT allow_app FROM api_keys WHERE id = ?", siteID).Scan(&allowed); err != nil {
		util.ServerError(c, "读取网站授权失败")
		return
	}
	if allowed != 1 {
		util.Forbidden(c, "该网站未获得 APP 推送授权")
		return
	}
	platform := c.DefaultQuery("platform", "android")
	if !validPlatform(platform) {
		util.BadRequest(c, "客户端平台不正确")
		return
	}
	group := c.DefaultQuery("group", "all")
	if !validTargetGroup(group) {
		util.BadRequest(c, "推送分组不正确")
		return
	}
	rows, err := a.DB.Query(`SELECT id, platform, version, build, file_name, file_url, file_size, changelog,
		force_update, target_group, target_site, status, downloads, created_by, created_at, updated_at, published_at
		FROM app_releases WHERE platform = ? AND status = 'published' AND target_site = ?
		ORDER BY build DESC, id DESC`, platform, siteID)
	if err != nil {
		util.ServerError(c, "读取客户端版本失败")
		return
	}
	defer rows.Close()
	var latest *AppRelease
	for rows.Next() {
		r, err := scanAppRelease(rows)
		if err != nil {
			continue
		}
		if r.TargetGroup != "all" && r.TargetGroup != group {
			continue
		}
		latest = &r
		break
	}
	util.OK(c, gin.H{"release": latest})
}

func (a *App) AppDownload(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	var fileURL string
	if err := a.DB.QueryRow("SELECT file_url FROM app_releases WHERE id = ? AND status = 'published'", id).Scan(&fileURL); err != nil {
		util.NotFound(c, "安装包不存在")
		return
	}
	_, _ = a.DB.Exec("UPDATE app_releases SET downloads = downloads + 1 WHERE id = ?", id)
	c.Redirect(http.StatusFound, fileURL)
}

func compareVersion(a, b string) int {
	pa := strings.FieldsFunc(a, func(r rune) bool { return r == '.' || r == '-' || r == '_' })
	pb := strings.FieldsFunc(b, func(r rune) bool { return r == '.' || r == '-' || r == '_' })
	n := len(pa)
	if len(pb) > n {
		n = len(pb)
	}
	for i := 0; i < n; i++ {
		var x, y int
		if i < len(pa) {
			x, _ = strconv.Atoi(pa[i])
		}
		if i < len(pb) {
			y, _ = strconv.Atoi(pb[i])
		}
		if x > y {
			return 1
		}
		if x < y {
			return -1
		}
	}
	return 0
}
