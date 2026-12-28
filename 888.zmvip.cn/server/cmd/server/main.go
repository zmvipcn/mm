package main

import (
	"context"
	"errors"
	"log"
	"net/http"
	"os"
	"os/signal"
	"strings"
	"syscall"
	"time"

	"github.com/zmvipcn/zmvip888/server/internal/api"
	"github.com/zmvipcn/zmvip888/server/internal/config"
	"github.com/zmvipcn/zmvip888/server/internal/db"
)

func main() {
	cfg := config.Load()
	log.Printf("starting zmvip888 server env=%s addr=%s", cfg.Env, cfg.Addr)

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()

	pool, err := db.Open(ctx, cfg.DatabaseURL)
	if err != nil {
		log.Fatalf("connect postgres: %v", err)
	}
	defer pool.Close()

	if cfg.AutoMigrate {
		migrateCtx, cancel := context.WithTimeout(ctx, 45*time.Second)
		err = db.Migrate(migrateCtx, pool)
		cancel()
		if err != nil {
			log.Fatalf("migrate: %v", err)
		}
	}

	app := api.New(cfg, pool)
	app.StartFundNoticeWorker(ctx)
	app.StartIndexWorker(ctx)
	app.StartAutoAssetWorker(ctx)
	app.StartCorporateActionWorker(ctx)
	app.StartTradingCalendarWarmer(ctx)
	if cleanDate := strings.TrimSpace(os.Getenv("ASSET_CLEAN_DATE")); cleanDate != "" {
		app.CleanupPrematureAssets(ctx, cleanDate)
	}
	srv := &http.Server{
		Addr:              cfg.Addr,
		Handler:           app.Router(),
		ReadHeaderTimeout: time.Duration(cfg.ReadTimeout) * time.Second,
		ReadTimeout:       time.Duration(cfg.ReadTimeout) * time.Second,
		WriteTimeout:      time.Duration(cfg.WriteTimeout) * time.Second,
		IdleTimeout:       60 * time.Second,
	}

	go func() {
		log.Printf("listening on %s", cfg.Addr)
		if err := srv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			log.Fatalf("listen: %v", err)
		}
	}()

	<-ctx.Done()
	log.Printf("shutting down")
	shutdownCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	if err := srv.Shutdown(shutdownCtx); err != nil {
		log.Printf("shutdown: %v", err)
	}
}
