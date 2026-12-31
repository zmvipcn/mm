package api

import (
	"fmt"
	"io"
	"log"
	"os"
	"path/filepath"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/google/uuid"
	"github.com/zmvipcn/mm/server/internal/util"
)

var allowedUploadExt = map[string]bool{
	".jpg": true, ".jpeg": true, ".png": true, ".gif": true, ".webp": true,
	".bmp": true, ".heic": true, ".heif": true, ".avif": true,
	".pdf": true, ".zip": true, ".rar": true, ".7z": true,
	".txt": true, ".md": true, ".csv": true, ".doc": true, ".docx": true, ".xls": true, ".xlsx": true,
	".ppt": true, ".pptx": true,
	".mp3": true, ".wav": true, ".aac": true, ".m4a": true, ".ogg": true, ".amr": true,
	".mp4": true, ".mov": true, ".m4v": true, ".webm": true, ".mkv": true, ".avi": true, ".3gp": true,
}

func (a *App) Upload(c *gin.Context) {
	file, err := c.FormFile("file")
	if err != nil {
		util.BadRequest(c, "请选择要上传的文件")
		return
	}
	if file.Size <= 0 || file.Size > 200<<20 {
		util.BadRequest(c, "文件大小不能超过 200MB")
		return
	}
	ext := strings.ToLower(filepath.Ext(file.Filename))
	if !allowedUploadExt[ext] {
		util.BadRequest(c, "不支持的文件类型")
		return
	}
	now := time.Now()
	dir := filepath.Join(a.Cfg.UploadDir, now.Format("2006"), now.Format("01"))
	if err := os.MkdirAll(dir, 0755); err != nil {
		util.ServerError(c, "创建上传目录失败")
		return
	}
	name := uuid.NewString() + ext
	dst := filepath.Join(dir, name)
	src, err := file.Open()
	if err != nil {
		util.ServerError(c, "读取文件失败")
		return
	}
	defer src.Close()
	out, err := os.Create(dst)
	if err != nil {
		util.ServerError(c, "保存文件失败")
		return
	}
	defer out.Close()
	if _, err := io.Copy(out, src); err != nil {
		util.ServerError(c, "保存文件失败")
		return
	}
	url := fmt.Sprintf("/uploads/%s/%s/%s", now.Format("2006"), now.Format("01"), name)
	util.OK(c, gin.H{
		"url":      url,
		"full_url": a.Cfg.PublicBaseURL + url,
		"name":     file.Filename,
		"size":     file.Size,
	})
}

type deviceReq struct {
	Platform string `json:"platform"`
	Token    string `json:"token"`
}

func (a *App) RegisterDevice(c *gin.Context) {
	var req deviceReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	if req.Token == "" || len(req.Token) > 240 {
		util.BadRequest(c, "设备令牌不正确")
		return
	}
	switch req.Platform {
	case "android", "harmony", "ios", "web":
	default:
		util.BadRequest(c, "平台不正确")
		return
	}
	_, err := a.DB.Exec(`INSERT INTO device_tokens (user_uid, platform, token) VALUES (?, ?, ?)
		ON CONFLICT (token) DO UPDATE SET user_uid = EXCLUDED.user_uid, platform = EXCLUDED.platform, updated_at = NOW()`,
		currentUID(c), req.Platform, req.Token)
	if err != nil {
		log.Printf("register device: uid=%d platform=%s: %v", currentUID(c), req.Platform, err)
		util.ServerError(c, "保存设备令牌失败")
		return
	}
	util.OK(c, nil)
}
