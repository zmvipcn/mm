package api

import (
	"io/fs"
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
}

func (a *App) fileRoot(scope string) (string, string, bool) {
	switch scope {
	case "", "uploads":
		return a.Cfg.UploadDir, "/uploads", true
	case "downloads":
		return a.Cfg.DownloadDir, "/downloads", true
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
		info, err := d.Info()
		if err != nil {
			return nil
		}
		all = append(all, fileEntry{
			Name:    d.Name(),
			Path:    rel,
			URL:     prefix + "/" + rel,
			Ext:     strings.ToLower(filepath.Ext(d.Name())),
			Size:    info.Size(),
			ModTime: info.ModTime(),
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
