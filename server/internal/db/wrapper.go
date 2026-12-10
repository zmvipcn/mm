package db

import (
	"context"
	"database/sql"
	"fmt"
	"strconv"
	"strings"
)

// DB wraps *sql.DB and rewrites MySQL-style placeholders for PostgreSQL.
type DB struct {
	*sql.DB
	driver string
}

// Tx wraps *sql.Tx and rewrites MySQL-style placeholders for PostgreSQL.
type Tx struct {
	*sql.Tx
	driver string
}

func (d *DB) Dialect() string { return d.driver }

func (d *DB) bind(query string) string {
	if d.driver == "postgres" {
		return Rebind(query)
	}
	return query
}

func (d *DB) Exec(query string, args ...any) (sql.Result, error) {
	return d.DB.Exec(d.bind(query), args...)
}

func (d *DB) ExecContext(ctx context.Context, query string, args ...any) (sql.Result, error) {
	return d.DB.ExecContext(ctx, d.bind(query), args...)
}

func (d *DB) Query(query string, args ...any) (*sql.Rows, error) {
	return d.DB.Query(d.bind(query), args...)
}

func (d *DB) QueryContext(ctx context.Context, query string, args ...any) (*sql.Rows, error) {
	return d.DB.QueryContext(ctx, d.bind(query), args...)
}

func (d *DB) QueryRow(query string, args ...any) *sql.Row {
	return d.DB.QueryRow(d.bind(query), args...)
}

func (d *DB) QueryRowContext(ctx context.Context, query string, args ...any) *sql.Row {
	return d.DB.QueryRowContext(ctx, d.bind(query), args...)
}

func (d *DB) Begin() (*Tx, error) {
	tx, err := d.DB.Begin()
	if err != nil {
		return nil, err
	}
	return &Tx{Tx: tx, driver: d.driver}, nil
}

func (d *DB) BeginTx(ctx context.Context, opts *sql.TxOptions) (*Tx, error) {
	tx, err := d.DB.BeginTx(ctx, opts)
	if err != nil {
		return nil, err
	}
	return &Tx{Tx: tx, driver: d.driver}, nil
}

// InsertReturningID inserts a row and returns its auto-increment/identity id.
func (d *DB) InsertReturningID(query string, args ...any) (int64, error) {
	return insertReturningID(d, d.driver, query, args...)
}

func (t *Tx) Dialect() string { return t.driver }

func (t *Tx) bind(query string) string {
	if t.driver == "postgres" {
		return Rebind(query)
	}
	return query
}

func (t *Tx) Exec(query string, args ...any) (sql.Result, error) {
	return t.Tx.Exec(t.bind(query), args...)
}

func (t *Tx) ExecContext(ctx context.Context, query string, args ...any) (sql.Result, error) {
	return t.Tx.ExecContext(ctx, t.bind(query), args...)
}

func (t *Tx) Query(query string, args ...any) (*sql.Rows, error) {
	return t.Tx.Query(t.bind(query), args...)
}

func (t *Tx) QueryContext(ctx context.Context, query string, args ...any) (*sql.Rows, error) {
	return t.Tx.QueryContext(ctx, t.bind(query), args...)
}

func (t *Tx) QueryRow(query string, args ...any) *sql.Row {
	return t.Tx.QueryRow(t.bind(query), args...)
}

func (t *Tx) QueryRowContext(ctx context.Context, query string, args ...any) *sql.Row {
	return t.Tx.QueryRowContext(ctx, t.bind(query), args...)
}

func (t *Tx) InsertReturningID(query string, args ...any) (int64, error) {
	return insertReturningID(t, t.driver, query, args...)
}

type execQueryRower interface {
	Exec(query string, args ...any) (sql.Result, error)
	QueryRow(query string, args ...any) *sql.Row
}

func insertReturningID(q execQueryRower, driver, query string, args ...any) (int64, error) {
	if driver != "postgres" {
		res, err := q.Exec(query, args...)
		if err != nil {
			return 0, err
		}
		return res.LastInsertId()
	}
	var id int64
	if err := q.QueryRow(strings.TrimSpace(query)+" RETURNING id", args...).Scan(&id); err != nil {
		return 0, err
	}
	return id, nil
}

// Rebind converts MySQL-style ? placeholders to PostgreSQL $1, $2 ... while
// leaving quoted strings and comments untouched.
func Rebind(query string) string {
	if !strings.Contains(query, "?") {
		return query
	}
	var b strings.Builder
	b.Grow(len(query) + 8)
	n := 0
	for i := 0; i < len(query); i++ {
		c := query[i]
		switch c {
		case '\'':
			b.WriteByte(c)
			i++
			for ; i < len(query); i++ {
				b.WriteByte(query[i])
				if query[i] == '\\' && i+1 < len(query) {
					i++
					b.WriteByte(query[i])
					continue
				}
				if query[i] == '\'' {
					if i+1 < len(query) && query[i+1] == '\'' {
						i++
						b.WriteByte(query[i])
						continue
					}
					break
				}
			}
		case '"':
			b.WriteByte(c)
			i++
			for ; i < len(query); i++ {
				b.WriteByte(query[i])
				if query[i] == '"' {
					if i+1 < len(query) && query[i+1] == '"' {
						i++
						b.WriteByte(query[i])
						continue
					}
					break
				}
			}
		case '-':
			if i+1 < len(query) && query[i+1] == '-' {
				for ; i < len(query) && query[i] != '\n'; i++ {
					b.WriteByte(query[i])
				}
				if i < len(query) {
					b.WriteByte(query[i])
				}
			} else {
				b.WriteByte(c)
			}
		case '/':
			if i+1 < len(query) && query[i+1] == '*' {
				b.WriteString("/*")
				i += 2
				for ; i+1 < len(query) && !(query[i] == '*' && query[i+1] == '/'); i++ {
					b.WriteByte(query[i])
				}
				if i+1 < len(query) {
					b.WriteString("*/")
					i++
				}
			} else {
				b.WriteByte(c)
			}
		case '?':
			n++
			b.WriteByte('$')
			b.WriteString(strconv.Itoa(n))
		default:
			b.WriteByte(c)
		}
	}
	return b.String()
}

func (d *DB) InsertIgnore(table string, columns []string, values ...any) (sql.Result, error) {
	placeholders := make([]string, len(values))
	for i := range placeholders {
		placeholders[i] = "?"
	}
	q := fmt.Sprintf("INSERT INTO %s (%s) VALUES (%s)",
		table, strings.Join(columns, ", "), strings.Join(placeholders, ", "))
	if d.driver == "postgres" {
		q += " ON CONFLICT DO NOTHING"
	} else {
		q = "INSERT IGNORE" + strings.TrimPrefix(q, "INSERT")
	}
	return d.Exec(q, values...)
}
