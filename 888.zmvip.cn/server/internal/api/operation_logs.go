package api

import (
	"context"
	"net/http"
	"strconv"
	"time"
)

type operationLogRow struct {
	ID        int64  `json:"id"`
	Action    string `json:"action"`
	Detail    string `json:"detail"`
	Method    string `json:"method"`
	Path      string `json:"path"`
	CreatedAt string `json:"created_at"`
}

func (a *App) operationLogs(w http.ResponseWriter, r *http.Request) {
	limit := 100
	if v, err := strconv.Atoi(r.URL.Query().Get("limit")); err == nil && v > 0 {
		limit = v
	}
	if limit > 200 {
		limit = 200
	}
	ctx, cancel := context.WithTimeout(r.Context(), 3*time.Second)
	defer cancel()
	rows, err := a.pool.Query(ctx,
		`SELECT id, action, detail, method, path, created_at FROM operation_logs WHERE uid = $1 ORDER BY created_at DESC, id DESC LIMIT $2`,
		uid(r), limit)
	if err != nil {
		fail(w, http.StatusInternalServerError, 500, "读取操作日志失败")
		return
	}
	defer rows.Close()
	list := make([]operationLogRow, 0, limit)
	for rows.Next() {
		var row operationLogRow
		var created time.Time
		if err := rows.Scan(&row.ID, &row.Action, &row.Detail, &row.Method, &row.Path, &created); err != nil {
			fail(w, http.StatusInternalServerError, 500, "读取操作日志失败")
			return
		}
		row.CreatedAt = created.Format(time.RFC3339)
		list = append(list, row)
	}
	if err := rows.Err(); err != nil {
		fail(w, http.StatusInternalServerError, 500, "读取操作日志失败")
		return
	}
	ok(w, list)
}
