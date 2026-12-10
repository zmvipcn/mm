package main

import (
	"context"
	"database/sql"
	"fmt"
	"log"
	"os"
	"strconv"
	"strings"
	"time"

	_ "github.com/go-sql-driver/mysql"
	"github.com/jackc/pgx/v5"
	"github.com/zmvipcn/mm/server/internal/config"
	mmdb "github.com/zmvipcn/mm/server/internal/db"
)

var tables = []string{
	"users", "uid_free", "settings", "friend_requests", "friendships",
	"conversations", "conversation_members", "messages", "device_tokens",
	"app_releases", "feedback", "wallets", "wallet_transactions",
	"api_keys", "notices", "notice_sites",
}

func main() {
	mysqlDSN := strings.TrimSpace(os.Getenv("MYSQL_DSN"))
	pgURL := strings.TrimSpace(os.Getenv("DATABASE_URL"))
	if mysqlDSN == "" || pgURL == "" {
		log.Fatal("MYSQL_DSN and DATABASE_URL are required")
	}

	cfg := &config.Config{DBDriver: "postgres", PostgresURL: pgURL}
	pool, err := mmdb.Open(cfg)
	if err != nil {
		log.Fatalf("open postgres: %v", err)
	}
	if err := mmdb.Migrate(pool); err != nil {
		log.Fatalf("migrate postgres: %v", err)
	}
	_ = pool.Close()

	ctx := context.Background()
	my, err := sql.Open("mysql", mysqlDSN)
	if err != nil {
		log.Fatalf("open mysql: %v", err)
	}
	defer my.Close()
	if err := my.Ping(); err != nil {
		log.Fatalf("ping mysql: %v", err)
	}
	pg, err := pgx.Connect(ctx, pgURL)
	if err != nil {
		log.Fatalf("connect postgres: %v", err)
	}
	defer pg.Close(ctx)

	for _, table := range tables {
		if err := copyTable(ctx, my, pg, table); err != nil {
			log.Fatalf("copy %s: %v", table, err)
		}
	}
	for _, table := range tables {
		if _, err := pg.Exec(ctx, fmt.Sprintf(
			`SELECT setval(pg_get_serial_sequence('%s','id'), COALESCE((SELECT MAX(id) FROM %s), 1), (SELECT COUNT(*) > 0 FROM %s))`,
			table, table, table)); err != nil {
			if strings.Contains(err.Error(), "does not exist") || strings.Contains(err.Error(), "no sequence") {
				continue
			}
			log.Printf("setval %s: %v", table, err)
		}
	}
	for _, table := range tables {
		var n int64
		if err := pg.QueryRow(ctx, "SELECT COUNT(*) FROM "+table).Scan(&n); err != nil {
			log.Fatalf("count %s: %v", table, err)
		}
		fmt.Printf("%s\t%d\n", table, n)
	}
	fmt.Println("MIGRATION_OK")
}

func copyTable(ctx context.Context, my *sql.DB, pg *pgx.Conn, table string) error {
	types, cols, err := pgColumns(ctx, pg, table)
	if err != nil {
		return err
	}
	quoted := make([]string, len(cols))
	for i, c := range cols {
		quoted[i] = "`" + strings.ReplaceAll(c, "`", "``") + "`"
	}
	rows, err := my.Query("SELECT " + strings.Join(quoted, ",") + " FROM `" + table + "`")
	if err != nil {
		return err
	}
	defer rows.Close()

	values := make([]any, len(cols))
	ptrs := make([]any, len(cols))
	for i := range values {
		ptrs[i] = &values[i]
	}
	var copyRows [][]any
	for rows.Next() {
		if err := rows.Scan(ptrs...); err != nil {
			return err
		}
		out := make([]any, len(cols))
		for i, v := range values {
			out[i], err = convert(v, types[i])
			if err != nil {
				return fmt.Errorf("column %s: %w", cols[i], err)
			}
		}
		copyRows = append(copyRows, out)
	}
	if err := rows.Err(); err != nil {
		return err
	}
	if _, err := pg.Exec(ctx, "TRUNCATE TABLE "+pgx.Identifier{table}.Sanitize()+" RESTART IDENTITY CASCADE"); err != nil {
		return err
	}
	if len(copyRows) == 0 {
		fmt.Printf("%s\t0\n", table)
		return nil
	}
	n, err := pg.CopyFrom(ctx, pgx.Identifier{table}, cols, pgx.CopyFromRows(copyRows))
	if err != nil {
		return err
	}
	fmt.Printf("%s\t%d\n", table, n)
	return nil
}

func pgColumns(ctx context.Context, pg *pgx.Conn, table string) ([]string, []string, error) {
	rows, err := pg.Query(ctx, `SELECT column_name, data_type FROM information_schema.columns
		WHERE table_schema = 'public' AND table_name = $1 ORDER BY ordinal_position`, table)
	if err != nil {
		return nil, nil, err
	}
	defer rows.Close()
	var types, cols []string
	for rows.Next() {
		var name, typ string
		if err := rows.Scan(&name, &typ); err != nil {
			return nil, nil, err
		}
		cols = append(cols, name)
		types = append(types, typ)
	}
	return types, cols, rows.Err()
}

func convert(v any, typ string) (any, error) {
	if v == nil {
		return nil, nil
	}
	switch typ {
	case "smallint", "integer", "bigint":
		switch x := v.(type) {
		case int64:
			return x, nil
		case []byte:
			return strconv.ParseInt(string(x), 10, 64)
		case string:
			return strconv.ParseInt(x, 10, 64)
		}
	case "boolean":
		switch x := v.(type) {
		case []byte:
			return string(x) == "1" || strings.EqualFold(string(x), "true"), nil
		case string:
			return x == "1" || strings.EqualFold(x, "true"), nil
		case int64:
			return x != 0, nil
		}
	case "real", "double precision", "numeric":
		switch x := v.(type) {
		case []byte:
			return strconv.ParseFloat(string(x), 64)
		case string:
			return strconv.ParseFloat(x, 64)
		}
	case "timestamp with time zone", "timestamp without time zone", "date":
		if t, ok := v.(time.Time); ok {
			return t, nil
		}
		if b, ok := v.([]byte); ok {
			for _, layout := range []string{"2006-01-02 15:04:05.999999", "2006-01-02 15:04:05", "2006-01-02"} {
				if t, err := time.ParseInLocation(layout, string(b), time.Local); err == nil {
					return t, nil
				}
			}
			return string(b), nil
		}
	}
	switch x := v.(type) {
	case []byte:
		return string(x), nil
	default:
		return x, nil
	}
}
