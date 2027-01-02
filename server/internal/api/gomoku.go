package api

import (
	"context"
	"fmt"
	"math/rand"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

const (
	gomokuSize    = 15
	gomokuTurnSec = 30
)

type gomokuRoom struct {
	ID           int64
	Code         string
	Status       string
	HostUID      int
	HostName     string
	GuestUID     int
	GuestName    string
	Board        string
	History      string
	Turn         int
	Winner       int
	WinLine      string
	MoveCount    int
	TurnSeconds  int
	TurnDeadline time.Time
	HostRematch  bool
	GuestRematch bool
	CreatedAt    time.Time
}

func emptyGomokuBoard() string {
	return strings.Repeat("0", gomokuSize*gomokuSize)
}

func gomokuWinLine(board string, r, c, color int) string {
	dirs := [][2]int{{1, 0}, {0, 1}, {1, 1}, {1, -1}}
	for _, d := range dirs {
		cells := [][2]int{{r, c}}
		for side := -1; side <= 1; side += 2 {
			rr, cc := r+d[0]*side, c+d[1]*side
			for rr >= 0 && rr < gomokuSize && cc >= 0 && cc < gomokuSize &&
				int(board[rr*gomokuSize+cc]-'0') == color {
				cells = append(cells, [2]int{rr, cc})
				rr += d[0] * side
				cc += d[1] * side
			}
		}
		if len(cells) >= 5 {
			parts := make([]string, 0, len(cells))
			for _, cell := range cells {
				parts = append(parts, fmt.Sprintf("%d,%d", cell[0], cell[1]))
			}
			return strings.Join(parts, ";")
		}
	}
	return ""
}

func (a *App) gomokuLoadRoom(where string, args ...any) (*gomokuRoom, error) {
	row := a.DB.QueryRow(`SELECT id, code, status, host_uid, host_name, guest_uid, guest_name,
		board, history, turn, winner, win_line, move_count, turn_seconds,
		COALESCE(turn_deadline, created_at), host_rematch, guest_rematch, created_at
		FROM mini_gomoku_rooms WHERE `+where+` ORDER BY id DESC LIMIT 1`, args...)
	var rm gomokuRoom
	if err := row.Scan(&rm.ID, &rm.Code, &rm.Status, &rm.HostUID, &rm.HostName, &rm.GuestUID, &rm.GuestName,
		&rm.Board, &rm.History, &rm.Turn, &rm.Winner, &rm.WinLine, &rm.MoveCount, &rm.TurnSeconds,
		&rm.TurnDeadline, &rm.HostRematch, &rm.GuestRematch, &rm.CreatedAt); err != nil {
		return nil, err
	}
	return &rm, nil
}

func (a *App) gomokuSettleTimeout(ctx context.Context, rm *gomokuRoom) {
	if rm.Status != "playing" {
		return
	}
	if !rm.TurnDeadline.Before(time.Now()) {
		return
	}
	winner := 3 - rm.Turn
	rm.Status = "finished"
	rm.Winner = winner
	rm.WinLine = ""
	rm.HostRematch = false
	rm.GuestRematch = false
	_, _ = a.DB.ExecContext(ctx, `UPDATE mini_gomoku_rooms SET status=?, winner=?, win_line='',
		host_rematch=FALSE, guest_rematch=FALSE, updated_at=NOW() WHERE id=?`, rm.Status, winner, rm.ID)
}

func gomokuStateJSON(rm *gomokuRoom, uid int) gin.H {
	color := 0
	if uid == rm.HostUID {
		color = 1
	} else if uid == rm.GuestUID && rm.GuestUID > 0 {
		color = 2
	}
	leftMs := int64(0)
	if rm.Status == "playing" {
		leftMs = time.Until(rm.TurnDeadline).Milliseconds()
		if leftMs < 0 {
			leftMs = 0
		}
	}
	return gin.H{
		"id":             rm.ID,
		"code":           rm.Code,
		"status":         rm.Status,
		"host_uid":       rm.HostUID,
		"host_name":      rm.HostName,
		"guest_uid":      rm.GuestUID,
		"guest_name":     rm.GuestName,
		"my_color":       color,
		"board":          rm.Board,
		"turn":           rm.Turn,
		"winner":         rm.Winner,
		"win_line":       rm.WinLine,
		"move_count":     rm.MoveCount,
		"turn_seconds":   rm.TurnSeconds,
		"turn_left_ms":   leftMs,
		"turn_deadline":  rm.TurnDeadline.UTC().Format(time.RFC3339Nano),
		"host_rematch":   rm.HostRematch,
		"guest_rematch":  rm.GuestRematch,
		"history":        rm.History,
		"server_time_ms": time.Now().UnixMilli(),
	}
}

func (a *App) gomokuUser(ctx *gin.Context, uid int) (string, string) {
	name := fmt.Sprintf("UID %d", uid)
	var nickname, account string
	if err := a.DB.QueryRow(`SELECT COALESCE(nickname,''), COALESCE(username,'') FROM users WHERE uid = ?`, uid).Scan(&nickname, &account); err == nil {
		if strings.TrimSpace(nickname) != "" {
			name = nickname
		} else if strings.TrimSpace(account) != "" {
			name = account
		}
	}
	return name, ""
}

func (a *App) gomokuFindActive(uid int) *gomokuRoom {
	rm, err := a.gomokuLoadRoom(`(status = 'waiting' AND host_uid = ?) OR (status IN ('waiting','playing') AND guest_uid = ?)`, uid, uid)
	if err != nil {
		return nil
	}
	if rm.Status == "waiting" && rm.HostUID == uid {
		if rm.CreatedAt.Before(time.Now().Add(-10 * time.Minute)) {
			_, _ = a.DB.Exec(`UPDATE mini_gomoku_rooms SET status='closed', updated_at=NOW() WHERE id=?`, rm.ID)
			return nil
		}
	}
	return rm
}

func (a *App) MiniGomokuCurrent(c *gin.Context) {
	uid := currentUID(c)
	rm := a.gomokuFindActive(uid)
	if rm == nil {
		util.OK(c, gin.H{"room": nil})
		return
	}
	a.gomokuSettleTimeout(c.Request.Context(), rm)
	util.OK(c, gin.H{"room": gomokuStateJSON(rm, uid)})
}

func (a *App) MiniGomokuMatch(c *gin.Context) {
	uid := currentUID(c)
	ctx := c.Request.Context()
	if rm := a.gomokuFindActive(uid); rm != nil {
		a.gomokuSettleTimeout(ctx, rm)
		util.OK(c, gin.H{"room": gomokuStateJSON(rm, uid)})
		return
	}
	waiting, err := a.gomokuLoadRoom(`status = 'waiting' AND host_uid <> ? AND guest_uid = 0`, uid)
	if err == nil && waiting != nil {
		name, _ := a.gomokuUser(c, uid)
		// 清理超时未开始的等待房间
		if waiting.CreatedAt.Before(time.Now().Add(-10 * time.Minute)) {
			_, _ = a.DB.Exec(`UPDATE mini_gomoku_rooms SET status='closed', updated_at=NOW() WHERE id=?`, waiting.ID)
		} else {
			res, err := a.DB.ExecContext(ctx, `UPDATE mini_gomoku_rooms SET guest_uid=?, guest_name=?, status='playing',
				board=?, history='', turn=1, winner=0, win_line='', move_count=0,
				turn_deadline=NOW() + (? * INTERVAL '1 second'), updated_at=NOW()
				WHERE id=? AND status='waiting' AND guest_uid=0`, uid, name, emptyGomokuBoard(), gomokuTurnSec, waiting.ID)
			if err == nil {
				if n, _ := res.RowsAffected(); n > 0 {
					rm, _ := a.gomokuLoadRoom(`id = ?`, waiting.ID)
					util.OK(c, gin.H{"room": gomokuStateJSON(rm, uid)})
					return
				}
			}
		}
	}
	name, _ := a.gomokuUser(c, uid)
	code := fmt.Sprintf("%06d", rand.Intn(1000000))
	res, err := a.DB.ExecContext(ctx, `INSERT INTO mini_gomoku_rooms
		(code, status, host_uid, host_name, board, turn_seconds, turn_deadline, updated_at)
		VALUES (?, 'waiting', ?, ?, ?, ?, NOW(), NOW())`, code, uid, name, emptyGomokuBoard(), gomokuTurnSec)
	if err != nil {
		util.ServerError(c, "创建房间失败")
		return
	}
	id, _ := res.LastInsertId()
	rm, _ := a.gomokuLoadRoom(`id = ?`, id)
	util.OK(c, gin.H{"room": gomokuStateJSON(rm, uid)})
}

func (a *App) MiniGomokuJoin(c *gin.Context) {
	uid := currentUID(c)
	ctx := c.Request.Context()
	var req struct {
		Code string `json:"code"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	code := strings.TrimSpace(req.Code)
	if code == "" {
		util.BadRequest(c, "请输入房间号")
		return
	}
	rm, err := a.gomokuLoadRoom(`code = ? AND status = 'waiting' AND guest_uid = 0 AND host_uid <> ?`, code, uid)
	if err != nil || rm == nil {
		util.BadRequest(c, "房间不存在或已开始")
		return
	}
	name, _ := a.gomokuUser(c, uid)
	res, err := a.DB.ExecContext(ctx, `UPDATE mini_gomoku_rooms SET guest_uid=?, guest_name=?, status='playing',
		board=?, history='', turn=1, winner=0, win_line='', move_count=0,
		turn_deadline=NOW() + (? * INTERVAL '1 second'), updated_at=NOW()
		WHERE id=? AND status='waiting' AND guest_uid=0`, uid, name, emptyGomokuBoard(), gomokuTurnSec, rm.ID)
	if err != nil {
		util.ServerError(c, "加入房间失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.BadRequest(c, "房间不存在或已开始")
		return
	}
	rm, _ = a.gomokuLoadRoom(`id = ?`, rm.ID)
	util.OK(c, gin.H{"room": gomokuStateJSON(rm, uid)})
}

func (a *App) gomokuRoomForUser(uid int, id int64) *gomokuRoom {
	rm, err := a.gomokuLoadRoom(`id = ? AND (host_uid = ? OR guest_uid = ?)`, id, uid, uid)
	if err != nil {
		return nil
	}
	return rm
}

func (a *App) MiniGomokuState(c *gin.Context) {
	uid := currentUID(c)
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	rm := a.gomokuRoomForUser(uid, id)
	if rm == nil {
		util.NotFound(c, "房间不存在")
		return
	}
	a.gomokuSettleTimeout(c.Request.Context(), rm)
	util.OK(c, gin.H{"room": gomokuStateJSON(rm, uid)})
}

func (a *App) MiniGomokuMove(c *gin.Context) {
	uid := currentUID(c)
	ctx := c.Request.Context()
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	rm := a.gomokuRoomForUser(uid, id)
	if rm == nil {
		util.NotFound(c, "房间不存在")
		return
	}
	a.gomokuSettleTimeout(ctx, rm)
	var req struct {
		Row int `json:"row"`
		Col int `json:"col"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	if rm.Status != "playing" {
		util.BadRequest(c, "对局未在进行中")
		return
	}
	color := 0
	if uid == rm.HostUID {
		color = 1
	} else if uid == rm.GuestUID {
		color = 2
	}
	if color != rm.Turn {
		util.BadRequest(c, "还没轮到你落子")
		return
	}
	if req.Row < 0 || req.Row >= gomokuSize || req.Col < 0 || req.Col >= gomokuSize {
		util.BadRequest(c, "落子位置不合法")
		return
	}
	idx := req.Row*gomokuSize + req.Col
	board := []byte(rm.Board)
	if len(board) != gomokuSize*gomokuSize {
		board = []byte(emptyGomokuBoard())
	}
	if board[idx] != '0' {
		util.BadRequest(c, "该位置已有棋子")
		return
	}
	board[idx] = byte('0' + color)
	nextBoard := string(board)
	history := rm.History
	if history != "" {
		history += ";"
	}
	history += fmt.Sprintf("%d,%d,%d", req.Row, req.Col, color)
	moveCount := rm.MoveCount + 1
	status := "playing"
	winner := 0
	winLine := gomokuWinLine(nextBoard, req.Row, req.Col, color)
	if winLine != "" {
		status = "finished"
		winner = color
	} else if moveCount >= gomokuSize*gomokuSize {
		status = "finished"
		winner = 0
	}
	nextTurn := 3 - color
	deadlineSQL := "NOW() + (? * INTERVAL '1 second')"
	if status != "playing" {
		deadlineSQL = "NOW()"
	}
	q := `UPDATE mini_gomoku_rooms SET board=?, history=?, move_count=?, turn=?, status=?, winner=?, win_line=?,
		host_rematch=FALSE, guest_rematch=FALSE, turn_deadline=` + deadlineSQL + `, updated_at=NOW() WHERE id=? AND turn=? AND move_count=?`
	args := []any{nextBoard, history, moveCount, nextTurn, status, winner, winLine, rm.ID, rm.Turn, rm.MoveCount}
	if status == "playing" {
		args = []any{nextBoard, history, moveCount, nextTurn, status, winner, winLine, gomokuTurnSec, rm.ID, rm.Turn, rm.MoveCount}
	}
	res, err := a.DB.ExecContext(ctx, q, args...)
	if err != nil {
		util.ServerError(c, "落子失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.BadRequest(c, "棋盘状态已变化，请重试")
		return
	}
	rm, _ = a.gomokuLoadRoom(`id = ?`, rm.ID)
	util.OK(c, gin.H{"room": gomokuStateJSON(rm, uid)})
}

func (a *App) MiniGomokuLeave(c *gin.Context) {
	uid := currentUID(c)
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	rm := a.gomokuRoomForUser(uid, id)
	if rm == nil {
		util.NotFound(c, "房间不存在")
		return
	}
	if rm.Status == "waiting" {
		_, _ = a.DB.Exec(`UPDATE mini_gomoku_rooms SET status='closed', updated_at=NOW() WHERE id=?`, rm.ID)
	} else if rm.Status == "playing" {
		winner := 1
		if uid == rm.HostUID {
			winner = 2
		}
		_, _ = a.DB.Exec(`UPDATE mini_gomoku_rooms SET status='finished', winner=?, win_line='', updated_at=NOW() WHERE id=?`, winner, rm.ID)
	}
	util.OK(c, gin.H{"ok": true})
}

func (a *App) MiniGomokuRematch(c *gin.Context) {
	uid := currentUID(c)
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	rm := a.gomokuRoomForUser(uid, id)
	if rm == nil {
		util.NotFound(c, "房间不存在")
		return
	}
	if rm.Status != "finished" {
		util.BadRequest(c, "对局尚未结束")
		return
	}
	col := "host_rematch"
	if uid == rm.GuestUID {
		col = "guest_rematch"
	}
	_, _ = a.DB.Exec(`UPDATE mini_gomoku_rooms SET `+col+`=TRUE, updated_at=NOW() WHERE id=?`, rm.ID)
	rm, _ = a.gomokuLoadRoom(`id = ?`, rm.ID)
	if rm.HostRematch && rm.GuestRematch {
		_, _ = a.DB.Exec(`UPDATE mini_gomoku_rooms SET board=?, history='', turn=1, winner=0, win_line='',
			move_count=0, status='playing', host_rematch=FALSE, guest_rematch=FALSE,
			turn_deadline=NOW() + (? * INTERVAL '1 second'), updated_at=NOW() WHERE id=?`, emptyGomokuBoard(), gomokuTurnSec, rm.ID)
		rm, _ = a.gomokuLoadRoom(`id = ?`, rm.ID)
	}
	util.OK(c, gin.H{"room": gomokuStateJSON(rm, uid)})
}
