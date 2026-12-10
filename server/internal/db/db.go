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
	_ "github.com/jackc/pgx/v5/stdlib"
)

//go:embed migrations/*.sql
var migrationFS embed.FS

//go:embed migrations_pg/*.sql
var migrationPGFS embed.FS

func Open(cfg *config.Config) (*DB, error) {
	driver := strings.ToLower(strings.TrimSpace(cfg.DBDriver))
	if driver == "" {
		driver = "mysql"
	}
	var (
		pool *sql.DB
		err  error
	)
	switch driver {
	case "postgres", "postgresql", "pg":
		driver = "postgres"
		pool, err = sql.Open("pgx", cfg.PostgresURL)
	default:
		driver = "mysql"
		pool, err = sql.Open("mysql", cfg.MySQLDSN)
	}
	if err != nil {
		return nil, err
	}
	pool.SetMaxOpenConns(30)
	pool.SetMaxIdleConns(10)
	pool.SetConnMaxLifetime(time.Hour)
	if err := pool.Ping(); err != nil {
		pool.Close()
		return nil, err
	}
	return &DB{DB: pool, driver: driver}, nil
}

func Migrate(pool *DB) error {
	if pool.Dialect() == "postgres" {
		return migratePostgres(pool)
	}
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

func migratePostgres(pool *DB) error {
	entries, err := migrationPGFS.ReadDir("migrations_pg")
	if err != nil {
		return err
	}
	for _, entry := range entries {
		if entry.IsDir() || !strings.HasSuffix(entry.Name(), ".sql") {
			continue
		}
		raw, err := migrationPGFS.ReadFile("migrations_pg/" + entry.Name())
		if err != nil {
			return err
		}
		for _, stmt := range splitSQL(string(raw)) {
			if _, err := pool.Exec(stmt); err != nil {
				return fmt.Errorf("migration %s: %w", entry.Name(), err)
			}
		}
	}
	return nil
}

func splitSQL(src string) []string {
	var out []string
	var b strings.Builder
	inS, inD, inLine, inBlock := false, false, false, false
	dollar := ""
	for i := 0; i < len(src); i++ {
		c := src[i]
		if dollar != "" {
			if strings.HasPrefix(src[i:], dollar) {
				b.WriteString(dollar)
				i += len(dollar) - 1
				dollar = ""
			} else {
				b.WriteByte(c)
			}
			continue
		}
		if inLine {
			b.WriteByte(c)
			if c == '\n' {
				inLine = false
			}
			continue
		}
		if inBlock {
			b.WriteByte(c)
			if c == '*' && i+1 < len(src) && src[i+1] == '/' {
				i++
				b.WriteByte('/')
				inBlock = false
			}
			continue
		}
		if inS {
			b.WriteByte(c)
			if c == '\'' {
				if i+1 < len(src) && src[i+1] == '\'' {
					i++
					b.WriteByte(src[i])
				} else {
					inS = false
				}
			}
			continue
		}
		if inD {
			b.WriteByte(c)
			if c == '"' {
				inD = false
			}
			continue
		}
		switch c {
		case '$':
			j := i + 1
			for j < len(src) && (src[j] == '_' || src[j] >= 'a' && src[j] <= 'z' || src[j] >= 'A' && src[j] <= 'Z' || src[j] >= '0' && src[j] <= '9') {
				j++
			}
			if j < len(src) && src[j] == '$' {
				dollar = src[i : j+1]
				b.WriteString(dollar)
				i = j
			} else {
				b.WriteByte(c)
			}
		case '\'':
			inS = true
			b.WriteByte(c)
		case '"':
			inD = true
			b.WriteByte(c)
		case '-':
			if i+1 < len(src) && src[i+1] == '-' {
				inLine = true
				b.WriteString("--")
				i++
			} else {
				b.WriteByte(c)
			}
		case '/':
			if i+1 < len(src) && src[i+1] == '*' {
				inBlock = true
				b.WriteString("/*")
				i++
			} else {
				b.WriteByte(c)
			}
		case ';':
			if s := strings.TrimSpace(b.String()); s != "" {
				out = append(out, s)
			}
			b.Reset()
		default:
			b.WriteByte(c)
		}
	}
	if s := strings.TrimSpace(b.String()); s != "" {
		out = append(out, s)
	}
	return out
}

func SeedAdmin(pool *DB, cfg *config.Config) error {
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
	seqSQL := "INSERT INTO settings (k, v) VALUES ('uid_seq', '1000') ON DUPLICATE KEY UPDATE v = GREATEST(v, '1000')"
	if pool.Dialect() == "postgres" {
		seqSQL = "INSERT INTO settings (k, v) VALUES ('uid_seq', '1000') ON CONFLICT (k) DO UPDATE SET v = GREATEST(settings.v::int, 1000)::text"
	}
	if _, err := pool.Exec(seqSQL); err != nil {
		return err
	}
	log.Printf("seeded super admin uid=1000 username=%s", cfg.AdminUsername)
	return nil
}
