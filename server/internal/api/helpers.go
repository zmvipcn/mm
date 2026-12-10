package api

import (
	"database/sql"
	"strconv"
	"time"

	"github.com/zmvipcn/mm/server/internal/model"
)

type txLike interface {
	Exec(query string, args ...any) (sql.Result, error)
	Query(query string, args ...any) (*sql.Rows, error)
	QueryRow(query string, args ...any) *sql.Row
	Dialect() string
}

func scanUser(row interface{ Scan(...interface{}) error }) (model.User, error) {
	var u model.User
	err := row.Scan(&u.ID, &u.UID, &u.Username, &u.Nickname, &u.Avatar, &u.Bio, &u.RealName, &u.Phone, &u.Email, &u.Signature, &u.Role, &u.UserGroup, &u.Status, &u.CreatedAt, &u.LastSeenAt)
	if err != nil {
		return u, err
	}
	if u.LastSeenAt.Valid {
		u.LastSeenTxt = u.LastSeenAt.Time.Format(time.RFC3339)
	}
	return u, nil
}

func (a *App) userByUID(uid int) (*model.User, error) {
	row := a.DB.QueryRow(`SELECT id, uid, username, nickname, avatar, bio, real_name, phone, email, signature, role, user_group, status, created_at, last_seen_at
		FROM users WHERE uid = ?`, uid)
	u, err := scanUser(row)
	if err != nil {
		return nil, err
	}
	return &u, nil
}

func (a *App) userByUsername(username string) (*model.User, error) {
	row := a.DB.QueryRow(`SELECT id, uid, username, nickname, avatar, bio, real_name, phone, email, signature, role, user_group, status, created_at, last_seen_at
		FROM users WHERE username = ?`, username)
	u, err := scanUser(row)
	if err != nil {
		return nil, err
	}
	return &u, nil
}

func allocateUID(tx txLike) (int, error) {
	cast := "CAST(v AS UNSIGNED)"
	if tx.Dialect() == "postgres" {
		cast = "CAST(v AS INTEGER)"
	}
	var seq int
	if err := tx.QueryRow("SELECT " + cast + " FROM settings WHERE k = 'uid_seq' FOR UPDATE").Scan(&seq); err != nil {
		return 0, err
	}
	var free sql.NullInt64
	if err := tx.QueryRow("SELECT MIN(uid) FROM uid_free").Scan(&free); err != nil {
		return 0, err
	}
	if free.Valid && free.Int64 >= 1001 {
		if _, err := tx.Exec("DELETE FROM uid_free WHERE uid = ?", free.Int64); err != nil {
			return 0, err
		}
		return int(free.Int64), nil
	}
	var maxUID int
	if err := tx.QueryRow("SELECT COALESCE(MAX(uid), 1000) FROM users").Scan(&maxUID); err != nil {
		return 0, err
	}
	next := seq + 1
	if maxUID+1 > next {
		next = maxUID + 1
	}
	if next < 1001 {
		next = 1001
	}
	if _, err := tx.Exec("UPDATE settings SET v = ? WHERE k = 'uid_seq'", strconv.Itoa(next)); err != nil {
		return 0, err
	}
	return next, nil
}

func (a *App) conversationMemberIDs(conversationID int64) ([]int, error) {
	rows, err := a.DB.Query("SELECT user_uid FROM conversation_members WHERE conversation_id = ?", conversationID)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var uids []int
	for rows.Next() {
		var uid int
		if err := rows.Scan(&uid); err != nil {
			return nil, err
		}
		uids = append(uids, uid)
	}
	return uids, rows.Err()
}

func (a *App) isConversationMember(conversationID int64, uid int) (bool, string, error) {
	var role string
	err := a.DB.QueryRow("SELECT role FROM conversation_members WHERE conversation_id = ? AND user_uid = ?", conversationID, uid).Scan(&role)
	if err == sql.ErrNoRows {
		return false, "", nil
	}
	if err != nil {
		return false, "", err
	}
	return true, role, nil
}

func atoiDefault(s string, def int) int {
	v, err := strconv.Atoi(s)
	if err != nil {
		return def
	}
	return v
}

func nowRFC3339() string {
	return time.Now().Format(time.RFC3339)
}
