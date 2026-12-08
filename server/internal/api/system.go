package api

import (
	"context"
	"runtime"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

var appStartedAt = time.Now()

func (a *App) AdminSystemInfo(c *gin.Context) {
	ctx, cancel := context.WithTimeout(c.Request.Context(), 2*time.Second)
	defer cancel()

	dbOK := a.DB.PingContext(ctx) == nil
	redisOK := false
	if a.Cache != nil && a.Cache.Client != nil {
		redisOK = a.Cache.Client.Ping(ctx).Err() == nil
	}

	count := func(query string) int {
		var n int
		_ = a.DB.QueryRow(query).Scan(&n)
		return n
	}

	util.OK(c, gin.H{
		"app_env":         a.Cfg.AppEnv,
		"port":            a.Cfg.Port,
		"public_base_url": a.Cfg.PublicBaseURL,
		"go_version":      runtime.Version(),
		"os":              runtime.GOOS,
		"arch":            runtime.GOARCH,
		"cpu":             runtime.NumCPU(),
		"goroutines":      runtime.NumGoroutine(),
		"uptime_seconds":  int64(time.Since(appStartedAt).Seconds()),
		"server_time":     time.Now().Format(time.RFC3339),
		"db_ok":           dbOK,
		"redis_ok":        redisOK,
		"users":           count("SELECT COUNT(*) FROM users"),
		"conversations":   count("SELECT COUNT(*) FROM conversations"),
		"messages":        count("SELECT COUNT(*) FROM messages"),
		"api_keys":        count("SELECT COUNT(*) FROM api_keys"),
		"app_releases":    count("SELECT COUNT(*) FROM app_releases"),
		"upload_dir":      a.Cfg.UploadDir,
		"download_dir":    a.Cfg.DownloadDir,
		"private_dir":     a.Cfg.PrivateDir,
	})
}
