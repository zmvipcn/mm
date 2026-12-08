package api

import (
	"io/fs"
	"net/http"
	"os"
	"path/filepath"
	"sort"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

type fileEntry struct {
	Name    string    `json:"name"`
	Path    string    `json:"path"`
	URL     string    `json:"url"`
	Ext     string    `json:"ext"`
	Size    int64     `json:"size"`
	ModTime time.Time `json:"mod_time"`
	Private bool      `json:"private,omitempty"`
	Kind    string    `json:"kind"`
}

var fileKindExts = map[string]map[string]bool{
	"image":    setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "heic", "heif"),
	"audio":    setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "amr", "wma"),
	"video":    setOf("mp4", "mov", "avi", "mkv", "webm", "m4v", "3gp", "flv"),
	"document": setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf"),
	"archive":  setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz"),
}

func setOf(values ...string) map[string]bool {
	out := make(map[string]bool, len(values))
	for _, v := range values {
		out[v] = true
	}
	return out
}

func fileKind(ext string) string {
	ext = strings.TrimPrefix(strings.ToLower(ext), ".")
	for kind, exts := range fileKindExts {
		if exts[ext] {
			return kind
		}
	}
	return "other"
}

func (a *App) fileRoot(scope string) (string, string, bool) {
	switch scope {
	case "", "uploads":
		return a.Cfg.UploadDir, "/uploads", true
	case "downloads":
		return a.Cfg.DownloadDir, "/downloads", true
	case "private":
		return a.Cfg.PrivateDir, "", true
	default:
		return "", "", false
	}
}

func (a *App) AdminListFiles(c *gin.Context) {
	scope := c.DefaultQuery("scope", "uploads")
	root, prefix, ok := a.fileRoot(scope)
	if !ok {
		util.BadRequest(c, "文件范围不正确")
		return
	}
	page := atoiDefault(c.Query("page"), 1)
	size := atoiDefault(c.Query("size"), 30)
	if page < 1 {
		page = 1
	}
	if size < 1 || size > 200 {
		size = 30
	}
	query := strings.ToLower(strings.TrimSpace(c.Query("q")))
	kind := strings.ToLower(strings.TrimSpace(c.Query("kind")))
	if kind == "all" {
		kind = ""
	}
	if err := os.MkdirAll(root, 0o755); err != nil {
		util.ServerError(c, "创建目录失败")
		return
	}
	all := make([]fileEntry, 0)
	var totalSize int64
	err := filepath.WalkDir(root, func(path string, d fs.DirEntry, err error) error {
		if err != nil || d.IsDir() {
			return nil
		}
		rel, err := filepath.Rel(root, path)
		if err != nil {
			return nil
		}
		rel = filepath.ToSlash(rel)
		if query != "" && !strings.Contains(strings.ToLower(rel), query) {
			return nil
		}
		ext := strings.ToLower(filepath.Ext(d.Name()))
		if kind != "" && fileKind(ext) != kind {
			return nil
		}
		info, err := d.Info()
		if err != nil {
			return nil
		}
		url := ""
		if prefix != "" {
			url = prefix + "/" + rel
		}
		all = append(all, fileEntry{
			Name:    d.Name(),
			Path:    rel,
			URL:     url,
			Ext:     ext,
			Kind:    fileKind(ext),
			Size:    info.Size(),
			ModTime: info.ModTime(),
			Private: prefix == "",
		})
		totalSize += info.Size()
		return nil
	})
	if err != nil {
		util.ServerError(c, "读取文件列表失败")
		return
	}
	sort.Slice(all, func(i, j int) bool { return all[i].ModTime.After(all[j].ModTime) })
	total := len(all)
	start := (page - 1) * size
	if start > total {
		start = total
	}
	end := start + size
	if end > total {
		end = total
	}
	util.OK(c, gin.H{
		"list":       all[start:end],
		"total":      total,
		"page":       page,
		"size":       size,
		"total_size": totalSize,
	})
}

func (a *App) AdminDeleteFile(c *gin.Context) {
	scope := c.DefaultQuery("scope", "uploads")
	root, _, ok := a.fileRoot(scope)
	if !ok {
		util.BadRequest(c, "文件范围不正确")
		return
	}
	rel := strings.TrimSpace(c.Query("path"))
	if rel == "" {
		util.BadRequest(c, "缺少文件路径")
		return
	}
	rel = filepath.Clean(filepath.FromSlash(rel))
	if rel == "." || rel == ".." || strings.HasPrefix(rel, ".."+string(os.PathSeparator)) {
		util.BadRequest(c, "文件路径不正确")
		return
	}
	full := filepath.Join(root, rel)
	cleanRoot := filepath.Clean(root) + string(os.PathSeparator)
	if !strings.HasPrefix(full, cleanRoot) {
		util.BadRequest(c, "文件路径不正确")
		return
	}
	info, err := os.Stat(full)
	if err != nil || info.IsDir() {
		util.NotFound(c, "文件不存在")
		return
	}
	if err := os.Remove(full); err != nil {
		util.ServerError(c, "删除文件失败")
		return
	}
	for dir := filepath.Dir(full); strings.HasPrefix(dir, cleanRoot); dir = filepath.Dir(dir) {
		if err := os.Remove(dir); err != nil {
			break
		}
	}
	util.OK(c, nil)
}

func (a *App) AdminUploadFile(c *gin.Context) {
	scope := c.DefaultQuery("scope", "private")
	if scope != "private" {
		util.BadRequest(c, "仅支持上传管理端安装包")
		return
	}
	root, _, ok := a.fileRoot(scope)
	if !ok {
		util.BadRequest(c, "文件范围不正确")
		return
	}
	c.Request.Body = http.MaxBytesReader(c.Writer, c.Request.Body, maxAppPackageSize+(1<<20))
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
	if ext != ".hap" && ext != ".zip" && ext != ".apk" {
		util.BadRequest(c, "安装包格式不正确")
		return
	}
	dir := filepath.Join(root, "admin-apps")
	if err := os.MkdirAll(dir, 0o755); err != nil {
		util.ServerError(c, "创建目录失败")
		return
	}
	name := time.Now().Format("20060102-150405") + "-" + filepath.Base(header.Filename)
	dest := filepath.Join(dir, name)
	if err := c.SaveUploadedFile(header, dest); err != nil {
		util.ServerError(c, "保存文件失败")
		return
	}
	info, err := os.Stat(dest)
	if err != nil {
		util.ServerError(c, "读取文件失败")
		return
	}
	util.OK(c, fileEntry{
		Name:    name,
		Path:    filepath.ToSlash(filepath.Join("admin-apps", name)),
		Ext:     ext,
		Size:    info.Size(),
		ModTime: info.ModTime(),
		Private: true,
	})
}

func (a *App) AdminDownloadFile(c *gin.Context) {
	scope := c.DefaultQuery("scope", "private")
	root, _, ok := a.fileRoot(scope)
	if !ok {
		util.BadRequest(c, "文件范围不正确")
		return
	}
	rel := strings.TrimSpace(c.Query("path"))
	full, ok := safeFileJoin(root, rel)
	if !ok {
		util.BadRequest(c, "文件路径不正确")
		return
	}
	info, err := os.Stat(full)
	if err != nil || info.IsDir() {
		util.NotFound(c, "文件不存在")
		return
	}
	c.FileAttachment(full, info.Name())
}

func safeFileJoin(root, rel string) (string, bool) {
	rel = filepath.Clean(filepath.FromSlash(strings.TrimSpace(rel)))
	if rel == "." || rel == ".." || strings.HasPrefix(rel, ".."+string(os.PathSeparator)) {
		return "", false
	}
	full := filepath.Join(root, rel)
	cleanRoot := filepath.Clean(root) + string(os.PathSeparator)
	if !strings.HasPrefix(full, cleanRoot) {
		return "", false
	}
	return full, true
}
