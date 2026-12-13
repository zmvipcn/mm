package main

import (
	"context"
	"log"
	"net"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/zmvipcn/mm/server/internal/api"
	"github.com/zmvipcn/mm/server/internal/cache"
	"github.com/zmvipcn/mm/server/internal/config"
	mmdb "github.com/zmvipcn/mm/server/internal/db"
	"github.com/zmvipcn/mm/server/internal/ws"
)

func main() {
	cfg := config.Load()
	if cfg.PostgresURL == "" {
		log.Fatal("DATABASE_URL is required")
	}

	if err := os.MkdirAll(cfg.UploadDir, 0755); err != nil {
		log.Fatalf("create upload dir: %v", err)
	}

	pool, err := mmdb.Open(cfg)
	if err != nil {
		log.Fatalf("connect database: %v", err)
	}
	defer pool.Close()

	if err := mmdb.Migrate(pool); err != nil {
		log.Fatalf("migrate: %v", err)
	}
	if err := mmdb.SeedAdmin(pool, cfg); err != nil {
		log.Fatalf("seed admin: %v", err)
	}
	if err := api.SeedAdminPermissions(pool); err != nil {
		log.Fatalf("seed admin permissions: %v", err)
	}

	redisCache, err := cache.New(cfg)
	if err != nil {
		log.Fatalf("connect redis: %v", err)
	}

	hub := ws.NewHub(redisCache)
	app := api.New(cfg, pool, redisCache, hub)
	go api.RunSystemPushScheduler(app)

	addr := net.JoinHostPort(cfg.Host, cfg.Port)
	srv := &http.Server{
		Addr:              addr,
		Handler:           app.Router(),
		ReadHeaderTimeout: 10 * time.Second,
	}

	go func() {
		log.Printf("mm server listening on %s (env=%s)", addr, cfg.AppEnv)
		if err := srv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
			log.Fatalf("listen: %v", err)
		}
	}()

	quit := make(chan os.Signal, 1)
	signal.Notify(quit, syscall.SIGINT, syscall.SIGTERM)
	<-quit
	log.Println("shutting down...")
	ctx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	_ = srv.Shutdown(ctx)
}
