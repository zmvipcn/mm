package config

import (
	"os"
	"strconv"
	"strings"

	"github.com/joho/godotenv"
)

type Config struct {
	AppEnv        string
	Host          string
	Port          string
	DBDriver      string
	MySQLDSN      string
	PostgresURL   string
	RedisAddr     string
	RedisPassword string
	RedisDB       int
	JWTSecret     string
	JWTHours      int
	UploadDir     string
	DownloadDir   string
	PrivateDir    string
	PublicBaseURL string
	AdminUsername string
	AdminPassword string
	CORSOrigins   []string
}

func Load() *Config {
	_ = godotenv.Load()

	return &Config{
		AppEnv:        env("APP_ENV", "development"),
		Host:          env("APP_HOST", "127.0.0.1"),
		Port:          env("APP_PORT", "18080"),
		DBDriver:      env("DB_DRIVER", "mysql"),
		MySQLDSN:      env("MYSQL_DSN", ""),
		PostgresURL:   env("DATABASE_URL", ""),
		RedisAddr:     env("REDIS_ADDR", "127.0.0.1:6379"),
		RedisPassword: env("REDIS_PASSWORD", ""),
		RedisDB:       envInt("REDIS_DB", 0),
		JWTSecret:     env("JWT_SECRET", "change-me-in-production-mm-zmvip-cn"),
		JWTHours:      envInt("JWT_HOURS", 168),
		UploadDir:     env("UPLOAD_DIR", "./uploads"),
		DownloadDir:   env("DOWNLOAD_DIR", "./downloads"),
		PrivateDir:    env("PRIVATE_DIR", "./private"),
		PublicBaseURL: strings.TrimRight(env("PUBLIC_BASE_URL", "http://localhost:18080"), "/"),
		AdminUsername: env("ADMIN_USERNAME", "admin"),
		AdminPassword: env("ADMIN_PASSWORD", ""),
		CORSOrigins:   strings.Split(env("CORS_ORIGINS", "http://localhost:5173,http://127.0.0.1:5173"), ","),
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
	if err != nil {
		return fallback
	}
	return v
}
