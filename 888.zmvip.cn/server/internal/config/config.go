package config

import (
	"os"
	"strconv"
	"strings"
)

type Config struct {
	Env                    string
	Addr                   string
	DatabaseURL            string
	AutoMigrate            bool
	PublicURL              string
	DownloadDir            string
	CORSOrigins            []string
	MMBaseURL              string
	MMAPIKey               string
	MMOrigin               string
	JWTSecret              string
	JWTHours               int
	ReadTimeout            int
	WriteTimeout           int
	FundNoticeDelaySeconds int
}

func Load() Config {
	return Config{
		Env:                    env("APP_ENV", "development"),
		Addr:                   env("APP_ADDR", "127.0.0.1:18081"),
		DatabaseURL:            env("DATABASE_URL", ""),
		AutoMigrate:            envBool("AUTO_MIGRATE", true),
		PublicURL:              strings.TrimRight(env("PUBLIC_URL", "http://127.0.0.1:5173"), "/"),
		DownloadDir:            env("DOWNLOAD_DIR", "../downloads"),
		CORSOrigins:            split(env("CORS_ORIGINS", "http://127.0.0.1:5173,http://localhost:5173")),
		MMBaseURL:              env("MM_BASE_URL", "https://mm.zmvip.cn"),
		MMAPIKey:               env("MM_API_KEY", ""),
		MMOrigin:               env("MM_ORIGIN", "https://888.zmvip.cn"),
		JWTSecret:              env("JWT_SECRET", ""),
		JWTHours:               envInt("JWT_HOURS", 168),
		ReadTimeout:            envInt("READ_TIMEOUT_SECONDS", 15),
		WriteTimeout:           envInt("WRITE_TIMEOUT_SECONDS", 30),
		FundNoticeDelaySeconds: envInt("FUND_NOTICE_DELAY_SECONDS", 1800),
	}
}

func env(key, fallback string) string {
	if v := strings.TrimSpace(os.Getenv(key)); v != "" {
		return v
	}
	return fallback
}

func envInt(key string, fallback int) int {
	v, err := strconv.Atoi(strings.TrimSpace(os.Getenv(key)))
	if err != nil || v <= 0 {
		return fallback
	}
	return v
}

func envBool(key string, fallback bool) bool {
	v := strings.ToLower(strings.TrimSpace(os.Getenv(key)))
	if v == "" {
		return fallback
	}
	return v == "1" || v == "true" || v == "yes" || v == "on"
}

func split(raw string) []string {
	parts := strings.Split(raw, ",")
	out := make([]string, 0, len(parts))
	for _, part := range parts {
		if p := strings.TrimSpace(part); p != "" {
			out = append(out, p)
		}
	}
	return out
}
