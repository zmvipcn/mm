package db

import (
	"database/sql"
	"embed"
	"fmt"
	"log"
	"strings"
	"time"

	"github.com/zmvipcn/mm/server/internal/config"
	"golang.org/x/crypto/bcrypt"

	_ "github.com/go-sql-driver/mysql"
)

//go:embed migrations/*.sql
var migrationFS embed.FS

func Open(cfg *config.Config) (*sql.DB, error) {
	pool, err := sql.Open("mysql", cfg.MySQLDSN)
	if err != nil {
		return nil, err
	}
	pool.SetMaxOpenConns(30)
	pool.SetMaxIdleConns(10)
	pool.SetConnMaxLifetime(time.Hour)
	if err := pool.Ping(); err != nil {
		return nil, err
	}
	return pool, nil
}

func Migrate(pool *sql.DB) error {
	entries, err := migrationFS.ReadDir("migrations")
	if err != nil {
		return err
	}
	for _, entry := range entries {
		if entry.IsDir() || !strings.HasSuffix(entry.Name(), ".sql") {
			continue
		}
		raw, err := migrationFS.ReadFile("migrations/" + entry.Name())
		if err != nil {
			return err
		}
		for _, stmt := range strings.Split(string(raw), ";") {
			stmt = strings.TrimSpace(stmt)
			if stmt == "" {
				continue
			}
			if _, err := pool.Exec(stmt); err != nil {
				return fmt.Errorf("migration %s: %w", entry.Name(), err)
			}
		}
	}
	return nil
}

func SeedAdmin(pool *sql.DB, cfg *config.Config) error {
	var count int
	if err := pool.QueryRow("SELECT COUNT(*) FROM users WHERE uid = 1000").Scan(&count); err != nil {
		return err
	}
	if count > 0 {
		return nil
	}
	if cfg.AdminPassword == "" {
		return fmt.Errorf("ADMIN_PASSWORD is required for initial admin seed")
	}
	hash, err := bcrypt.GenerateFromPassword([]byte(cfg.AdminPassword), bcrypt.DefaultCost)
	if err != nil {
		return err
	}
	_, err = pool.Exec(`INSERT INTO users (uid, username, password_hash, nickname, role, user_group, status)
		VALUES (1000, ?, ?, '超级管理员', 'super_admin', 'formal', 1)`,
		cfg.AdminUsername, string(hash))
	if err != nil {
		return err
	}
	if _, err := pool.Exec("INSERT INTO settings (k, v) VALUES ('uid_seq', '1000') ON DUPLICATE KEY UPDATE v = GREATEST(v, '1000')"); err != nil {
		return err
	}
	log.Printf("seeded super admin uid=1000 username=%s", cfg.AdminUsername)
	return nil
}
