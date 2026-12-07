package api

import (
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

type Feedback struct {
	ID        int64     `json:"id"`
	UserUID   int       `json:"user_uid"`
	Type      string    `json:"type"`
	Content   string    `json:"content"`
	Contact   string    `json:"contact"`
	Status    string    `json:"status"`
	Reply     string    `json:"reply"`
	CreatedAt time.Time `json:"created_at"`
	UpdatedAt time.Time `json:"updated_at"`
	Nickname  string    `json:"nickname,omitempty"`
	Username  string    `json:"username,omitempty"`
}

func scanFeedback(row interface{ Scan(...interface{}) error }) (Feedback, error) {
	var f Feedback
	var reply sqlNullString
	err := row.Scan(&f.ID, &f.UserUID, &f.Type, &f.Content, &f.Contact, &f.Status, &reply, &f.CreatedAt, &f.UpdatedAt, &f.Nickname, &f.Username)
	if err != nil {
		return f, err
	}
	f.Reply = reply.String
	return f, nil
}

type sqlNullString struct {
	String string
	Valid  bool
}

func (s *sqlNullString) Scan(value interface{}) error {
	if value == nil {
		s.String = ""
		s.Valid = false
		return nil
	}
	switch v := value.(type) {
	case []byte:
		s.String = string(v)
	case string:
		s.String = v
	default:
		s.String = ""
	}
	s.Valid = true
	return nil
}

type feedbackReq struct {
	Type    string `json:"type"`
	Content string `json:"content"`
	Contact string `json:"contact"`
}

func (a *App) SubmitFeedback(c *gin.Context) {
	if !a.settingEnabled("feedback_enabled") {
		util.Forbidden(c, "反馈功能暂未开放")
		return
	}
	var req feedbackReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Content = strings.TrimSpace(req.Content)
	req.Contact = strings.TrimSpace(req.Contact)
	if req.Type != "bug" && req.Type != "feature" && req.Type != "other" {
		req.Type = "other"
	}
	if len([]rune(req.Content)) < 2 || len([]rune(req.Content)) > 2000 {
		util.BadRequest(c, "反馈内容需为 2-2000 个字符")
		return
	}
	if len([]rune(req.Contact)) > 128 {
		util.BadRequest(c, "联系方式过长")
		return
	}
	if _, err := a.DB.Exec("INSERT INTO feedback (user_uid, type, content, contact) VALUES (?, ?, ?, ?)",
		currentUID(c), req.Type, req.Content, req.Contact); err != nil {
		util.ServerError(c, "提交反馈失败")
		return
	}
	util.OK(c, gin.H{"status": "pending"})
}

func (a *App) AdminListFeedback(c *gin.Context) {
	page := atoiDefault(c.Query("page"), 1)
	size := atoiDefault(c.Query("size"), 20)
	if page < 1 {
		page = 1
	}
	if size < 1 || size > 100 {
		size = 20
	}
	where := []string{"1=1"}
	args := []interface{}{}
	if s := c.Query("status"); s != "" {
		where = append(where, "f.status = ?")
		args = append(args, s)
	}
	if q := strings.TrimSpace(c.Query("q")); q != "" {
		where = append(where, "(f.content LIKE ? OR u.nickname LIKE ? OR u.username LIKE ?)")
		like := "%" + q + "%"
		args = append(args, like, like, like)
	}
	clause := strings.Join(where, " AND ")
	var total int
	if err := a.DB.QueryRow("SELECT COUNT(*) FROM feedback f LEFT JOIN users u ON u.uid = f.user_uid WHERE "+clause, args...).Scan(&total); err != nil {
		util.ServerError(c, "读取反馈失败")
		return
	}
	listArgs := append(append([]interface{}{}, args...), size, (page-1)*size)
	rows, err := a.DB.Query(`SELECT f.id, f.user_uid, f.type, f.content, f.contact, f.status, f.reply, f.created_at, f.updated_at,
		COALESCE(u.nickname,''), COALESCE(u.username,'')
		FROM feedback f LEFT JOIN users u ON u.uid = f.user_uid
		WHERE `+clause+` ORDER BY f.id DESC LIMIT ? OFFSET ?`, listArgs...)
	if err != nil {
		util.ServerError(c, "读取反馈失败")
		return
	}
	defer rows.Close()
	list := make([]Feedback, 0)
	for rows.Next() {
		f, err := scanFeedback(rows)
		if err == nil {
			list = append(list, f)
		}
	}
	util.OK(c, gin.H{"list": list, "total": total, "page": page, "size": size})
}

type feedbackUpdateReq struct {
	Status *string `json:"status"`
	Reply  *string `json:"reply"`
}

func (a *App) AdminUpdateFeedback(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	var req feedbackUpdateReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	sets := []string{}
	args := []interface{}{}
	if req.Status != nil {
		if *req.Status != "pending" && *req.Status != "processing" && *req.Status != "done" {
			util.BadRequest(c, "状态不正确")
			return
		}
		sets = append(sets, "status = ?")
		args = append(args, *req.Status)
	}
	if req.Reply != nil {
		sets = append(sets, "reply = ?")
		args = append(args, strings.TrimSpace(*req.Reply))
	}
	if len(sets) == 0 {
		util.BadRequest(c, "没有需要更新的内容")
		return
	}
	args = append(args, id)
	res, err := a.DB.Exec("UPDATE feedback SET "+strings.Join(sets, ", ")+" WHERE id = ?", args...)
	if err != nil {
		util.ServerError(c, "保存反馈失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "反馈不存在")
		return
	}
	util.OK(c, nil)
}

func (a *App) AdminDeleteFeedback(c *gin.Context) {
	id, _ := strconv.ParseInt(c.Param("id"), 10, 64)
	if _, err := a.DB.Exec("DELETE FROM feedback WHERE id = ?", id); err != nil {
		util.ServerError(c, "删除反馈失败")
		return
	}
	util.OK(c, nil)
}
