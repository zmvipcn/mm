package api

import (
	"context"
	"encoding/json"
	"log"
	"net/http"
	"time"

	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/zmvipcn/zmvip888/server/internal/config"
)

type App struct {
	cfg  config.Config
	pool *pgxpool.Pool
}

func New(cfg config.Config, pool *pgxpool.Pool) *App {
	return &App{cfg: cfg, pool: pool}
}

func (a *App) Router() http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /healthz", a.healthz)
	mux.HandleFunc("GET /api", a.info)
	mux.HandleFunc("GET /api/", a.info)
	mux.HandleFunc("GET /api/healthz", a.healthz)
	mux.HandleFunc("GET /api/readyz", a.readyz)
	mux.HandleFunc("GET /api/site/config", a.siteConfig)
	mux.HandleFunc("GET /api/stats", a.stats)
	return a.cors(a.logRequests(mux))
}

func (a *App) healthz(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, http.StatusOK, envelope{
		Code:    0,
		Message: "ok",
		Data: map[string]any{
			"status":  "ok",
			"service": "zmvip888",
			"version": "0.1.0",
			"time":    time.Now().Format(time.RFC3339),
		},
	})
}

func (a *App) readyz(w http.ResponseWriter, r *http.Request) {
	ctx, cancel := context.WithTimeout(r.Context(), 2*time.Second)
	defer cancel()
	if err := a.pool.Ping(ctx); err != nil {
		writeJSON(w, http.StatusServiceUnavailable, envelope{
			Code:    503,
			Message: "postgres unavailable",
			Data:    map[string]any{"status": "degraded", "postgres": false},
		})
		return
	}
	writeJSON(w, http.StatusOK, envelope{
		Code:    0,
		Message: "ok",
		Data:    map[string]any{"status": "ready", "postgres": true},
	})
}

func (a *App) info(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, http.StatusOK, envelope{
		Code:    0,
		Message: "ok",
		Data: map[string]any{
			"name":       "888.zmvip.cn API",
			"status":     "ok",
			"public_url": a.cfg.PublicURL,
			"health":     "/api/healthz",
			"ready":      "/api/readyz",
		},
	})
}

func (a *App) siteConfig(w http.ResponseWriter, r *http.Request) {
	writeJSON(w, http.StatusOK, envelope{
		Code:    0,
		Message: "ok",
		Data: map[string]any{
			"name":        "888.zmvip.cn",
			"domain":      "888.zmvip.cn",
			"description": "面向原 888.zmvip.cn 迁移的新一代跨端平台",
			"version":     "0.1.0",
			"stack":       []string{"Vue 3", "Go", "ArkUI-X", "ArkTS", "PostgreSQL", "DuckDB"},
		},
	})
}

func (a *App) stats(w http.ResponseWriter, r *http.Request) {
	ctx, cancel := context.WithTimeout(r.Context(), 3*time.Second)
	defer cancel()

	count := func(query string) (int64, error) {
		var n int64
		err := a.pool.QueryRow(ctx, query).Scan(&n)
		return n, err
	}
	users, err := count(`SELECT COUNT(*) FROM users`)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, envelope{Code: 500, Message: "读取统计失败", Data: nil})
		return
	}
	conversations, err := count(`SELECT COUNT(*) FROM conversations`)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, envelope{Code: 500, Message: "读取统计失败", Data: nil})
		return
	}
	messages, err := count(`SELECT COUNT(*) FROM messages WHERE deleted = 0`)
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, envelope{Code: 500, Message: "读取统计失败", Data: nil})
		return
	}
	writeJSON(w, http.StatusOK, envelope{
		Code:    0,
		Message: "ok",
		Data: map[string]any{
			"users":         users,
			"conversations": conversations,
			"messages":      messages,
			"postgres":      true,
		},
	})
}

type envelope struct {
	Code    int    `json:"code"`
	Message string `json:"message"`
	Data    any    `json:"data"`
}

func writeJSON(w http.ResponseWriter, status int, body envelope) {
	w.Header().Set("Content-Type", "application/json; charset=utf-8")
	w.WriteHeader(status)
	_ = json.NewEncoder(w).Encode(body)
}

func (a *App) cors(next http.Handler) http.Handler {
	allowed := make(map[string]bool, len(a.cfg.CORSOrigins))
	for _, origin := range a.cfg.CORSOrigins {
		allowed[origin] = true
	}
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		origin := r.Header.Get("Origin")
		if origin != "" && (allowed[origin] || allowed["*"]) {
			w.Header().Set("Access-Control-Allow-Origin", origin)
			w.Header().Set("Access-Control-Allow-Credentials", "true")
			w.Header().Set("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Request-Id")
			w.Header().Set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
			w.Header().Set("Vary", "Origin")
		}
		if r.Method == http.MethodOptions {
			w.WriteHeader(http.StatusNoContent)
			return
		}
		next.ServeHTTP(w, r)
	})
}

type statusWriter struct {
	http.ResponseWriter
	status int
}

func (w *statusWriter) WriteHeader(code int) {
	w.status = code
	w.ResponseWriter.WriteHeader(code)
}

func (a *App) logRequests(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		started := time.Now()
		sw := &statusWriter{ResponseWriter: w, status: http.StatusOK}
		next.ServeHTTP(sw, r)
		log.Printf("%s %s %d %s", r.Method, r.URL.Path, sw.status, time.Since(started).Round(time.Millisecond))
	})
}
