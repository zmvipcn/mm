package api

import (
	"context"
	"crypto/sha256"
	"encoding/hex"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"os"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
	"time"
)

const maxAppUpload = 200 << 20

var appVersionPattern = regexp.MustCompile(`[^0-9A-Za-z._-]`)

func (a *App) adminUploadAppVersion(w http.ResponseWriter, r *http.Request) {
	r.Body = http.MaxBytesReader(w, r.Body, maxAppUpload+(8<<20))
	if err := r.ParseMultipartForm(32 << 20); err != nil {
		fail(w, 400, 400, "上传文件过大或格式不正确")
		return
	}
	file, header, err := r.FormFile("file")
	if err != nil {
		file, header, err = r.FormFile("apk")
	}
	if err != nil {
		fail(w, 400, 400, "请选择 APK 文件")
		return
	}
	defer file.Close()
	if !strings.HasSuffix(strings.ToLower(header.Filename), ".apk") {
		fail(w, 400, 400, "只允许上传 APK 文件")
		return
	}

	version := strings.TrimSpace(r.FormValue("version"))
	versionCode := parseIntDefault(r.FormValue("version_code"), 0)
	platform := strings.TrimSpace(r.FormValue("platform"))
	if platform == "" {
		platform = "android"
	}
	if version == "" || versionCode <= 0 {
		fail(w, 400, 400, "请填写版本号和版本代码")
		return
	}
	updateLog := strings.TrimSpace(r.FormValue("update_log"))
	isForce := parseIntDefault(r.FormValue("is_force"), 0)
	status := parseIntDefault(r.FormValue("status"), 1)
	pushTest := parseIntDefault(r.FormValue("push_test"), 0)
	pushEarly := parseIntDefault(r.FormValue("push_early"), 0)
	pushFormal := parseIntDefault(r.FormValue("push_formal"), 0)
	if platform == "android" {
		pushTest = 1
	}

	safeVersion := appVersionPattern.ReplaceAllString(version, "_")
	name := fmt.Sprintf("app_v%s_%d.apk", safeVersion, time.Now().Unix())
	dest := filepath.Join(a.cfg.DownloadDir, name)
	if err := os.MkdirAll(a.cfg.DownloadDir, 0o755); err != nil {
		fail(w, 500, 500, "创建下载目录失败")
		return
	}
	tmp := dest + ".part"
	out, err := os.OpenFile(tmp, os.O_CREATE|os.O_WRONLY|os.O_TRUNC, 0o644)
	if err != nil {
		fail(w, 500, 500, "保存安装包失败")
		return
	}
	hasher := sha256.New()
	written, copyErr := io.Copy(io.MultiWriter(out, hasher), io.LimitReader(file, maxAppUpload+1))
	closeErr := out.Close()
	if copyErr != nil || closeErr != nil {
		_ = os.Remove(tmp)
		fail(w, 500, 500, "保存安装包失败")
		return
	}
	if written > maxAppUpload {
		_ = os.Remove(tmp)
		fail(w, 400, 400, "安装包不能超过 200MB")
		return
	}
	if err := os.Rename(tmp, dest); err != nil {
		_ = os.Remove(tmp)
		fail(w, 500, 500, "保存安装包失败")
		return
	}
	sum := hex.EncodeToString(hasher.Sum(nil))
	publicPath := strings.TrimRight(a.cfg.PublicURL, "/") + "/downloads/" + url.PathEscape(name)
	fileSize := written

	var id int64
	err = a.pool.QueryRow(r.Context(), `INSERT INTO app_versions
		(version, version_code, platform, file_path, file_size, sha256, update_log, is_force, status, push_test, push_early, push_formal)
		VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12) RETURNING id`,
		version, versionCode, platform, publicPath, fileSize, sum, updateLog,
		isForce, status, pushTest, pushEarly, pushFormal).Scan(&id)
	if err != nil {
		_ = os.Remove(dest)
		fail(w, 500, 500, "写入版本记录失败")
		return
	}
	if platform == "android" && pushTest == 1 {
		_, _ = a.pool.Exec(r.Context(), `UPDATE app_versions SET push_test_at = NOW() WHERE id = $1`, id)
	}
	a.refreshLatestAll(r.Context())
	ok(w, map[string]any{"id": id, "file_path": publicPath, "file_size": fileSize, "sha256": sum})
}

func (a *App) adminUpdateAppVersion(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "版本 ID 不正确")
		return
	}
	var req struct {
		UpdateLog  *string `json:"update_log"`
		IsForce    *int    `json:"is_force"`
		Status     *int    `json:"status"`
		PushTest   *int    `json:"push_test"`
		PushEarly  *int    `json:"push_early"`
		PushFormal *int    `json:"push_formal"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	tag, err := a.pool.Exec(r.Context(), `UPDATE app_versions SET
		update_log = COALESCE($2, update_log),
		is_force = COALESCE($3, is_force),
		status = COALESCE($4, status),
		push_test = COALESCE($5, push_test),
		push_early = COALESCE($6, push_early),
		push_formal = COALESCE($7, push_formal),
		updated_at = NOW() WHERE id = $1`,
		id, req.UpdateLog, req.IsForce, req.Status, req.PushTest, req.PushEarly, req.PushFormal)
	if err != nil {
		fail(w, 500, 500, "更新版本失败")
		return
	}
	if tag.RowsAffected() == 0 {
		fail(w, 404, 404, "版本不存在")
		return
	}
	a.refreshLatestAll(r.Context())
	ok(w, map[string]any{"ok": true})
}

func (a *App) adminDeleteAppVersion(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "版本 ID 不正确")
		return
	}
	var filePath string
	err = a.pool.QueryRow(r.Context(), `DELETE FROM app_versions WHERE id = $1 RETURNING file_path`, id).Scan(&filePath)
	if err != nil {
		fail(w, 404, 404, "版本不存在")
		return
	}
	if filePath != "" {
		name := filepath.Base(filePath)
		if name != "." && name != string(filepath.Separator) {
			_ = os.Remove(filepath.Join(a.cfg.DownloadDir, name))
		}
	}
	a.refreshLatestAll(r.Context())
	ok(w, map[string]any{"ok": true})
}

func (a *App) refreshLatestAll(ctx context.Context) {
	a.refreshPlatformLatest(ctx, "android", "mm888-android-latest.apk")
	a.refreshPlatformLatest(ctx, "m888", "m888-android-latest.apk")
}

func (a *App) refreshPlatformLatest(ctx context.Context, platform, filename string) {
	latest := filepath.Join(a.cfg.DownloadDir, filename)
	var filePath string
	err := a.pool.QueryRow(ctx, `SELECT file_path FROM app_versions
		WHERE platform = $1 AND status = 1 ORDER BY version_code DESC LIMIT 1`, platform).Scan(&filePath)
	if err != nil {
		_ = os.Remove(latest)
		return
	}
	src := filepath.Join(a.cfg.DownloadDir, filepath.Base(filePath))
	if src == latest {
		return
	}
	if err := copyFile(src, latest); err != nil {
		return
	}
	_ = os.Chmod(latest, 0o644)
}

func copyFile(src, dst string) error {
	in, err := os.Open(src)
	if err != nil {
		return err
	}
	defer in.Close()
	tmp := dst + ".tmp"
	out, err := os.OpenFile(tmp, os.O_CREATE|os.O_WRONLY|os.O_TRUNC, 0o644)
	if err != nil {
		return err
	}
	_, copyErr := io.Copy(out, in)
	closeErr := out.Close()
	if copyErr != nil || closeErr != nil {
		_ = os.Remove(tmp)
		return fmt.Errorf("copy file: %w", copyErr)
	}
	return os.Rename(tmp, dst)
}

func parseIntDefault(raw string, fallback int) int {
	v, err := strconv.Atoi(strings.TrimSpace(raw))
	if err != nil {
		return fallback
	}
	return v
}
