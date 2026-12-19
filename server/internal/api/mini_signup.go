package api

import (
	"database/sql"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

type signupEvent struct {
	ID          int        `json:"id"`
	Title       string     `json:"title"`
	Description string     `json:"description"`
	Location    string     `json:"location"`
	StartAt     *time.Time `json:"start_at"`
	EndAt       *time.Time `json:"end_at"`
	Capacity    int        `json:"capacity"`
	Status      string     `json:"status"`
	Registered  int        `json:"registered"`
	Mine        bool       `json:"mine"`
	CreatedAt   time.Time  `json:"created_at"`
	UpdatedAt   time.Time  `json:"updated_at"`
}

type signupRegistration struct {
	ID        int       `json:"id"`
	EventID   int       `json:"event_id"`
	UID       int       `json:"uid"`
	Name      string    `json:"name"`
	Phone     string    `json:"phone"`
	Remark    string    `json:"remark"`
	Username  string    `json:"username"`
	Nickname  string    `json:"nickname"`
	CreatedAt time.Time `json:"created_at"`
}

type signupMyItem struct {
	ID        int        `json:"id"`
	EventID   int        `json:"event_id"`
	Title     string     `json:"title"`
	Location  string     `json:"location"`
	StartAt   *time.Time `json:"start_at"`
	EndAt     *time.Time `json:"end_at"`
	Name      string     `json:"name"`
	Phone     string     `json:"phone"`
	Remark    string     `json:"remark"`
	CreatedAt time.Time  `json:"created_at"`
}

func scanSignupEvent(scan func(...any) error) (signupEvent, error) {
	var item signupEvent
	var start, end sql.NullTime
	err := scan(
		&item.ID, &item.Title, &item.Description, &item.Location, &start, &end,
		&item.Capacity, &item.Status, &item.Registered, &item.Mine,
		&item.CreatedAt, &item.UpdatedAt,
	)
	if start.Valid {
		item.StartAt = &start.Time
	}
	if end.Valid {
		item.EndAt = &end.Time
	}
	return item, err
}

const signupEventSelect = `SELECT e.id, e.title, e.description, e.location, e.start_at, e.end_at,
	e.capacity, e.status,
	(SELECT COUNT(*) FROM mini_signup_registrations r WHERE r.event_id = e.id) AS registered,
	EXISTS(SELECT 1 FROM mini_signup_registrations m WHERE m.event_id = e.id AND m.uid = ?) AS mine,
	e.created_at, e.updated_at
	FROM mini_signup_events e`

// SignupListEvents lists published events for the current user.
func (a *App) SignupListEvents(c *gin.Context) {
	uid := currentUID(c)
	rows, err := a.DB.Query(signupEventSelect+` WHERE e.status = 'published'
		ORDER BY COALESCE(e.start_at, e.created_at) ASC`, uid)
	if err != nil {
		util.ServerError(c, "读取活动失败")
		return
	}
	defer rows.Close()

	list := make([]signupEvent, 0)
	for rows.Next() {
		item, err := scanSignupEvent(rows.Scan)
		if err != nil {
			util.ServerError(c, "读取活动失败")
			return
		}
		list = append(list, item)
	}
	util.OK(c, gin.H{"list": list})
}

// SignupEventDetail returns a single published event with my status.
func (a *App) SignupEventDetail(c *gin.Context) {
	id, err := strconv.Atoi(c.Param("id"))
	if err != nil || id <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	uid := currentUID(c)
	row := a.DB.QueryRow(signupEventSelect+` WHERE e.id = ? AND e.status = 'published'`, uid, id)
	item, err := scanSignupEvent(row.Scan)
	if err == sql.ErrNoRows {
		util.NotFound(c, "活动不存在")
		return
	}
	if err != nil {
		util.ServerError(c, "读取活动失败")
		return
	}
	util.OK(c, item)
}

// SignupMyRegistrations lists my registrations.
func (a *App) SignupMyRegistrations(c *gin.Context) {
	uid := currentUID(c)
	rows, err := a.DB.Query(`SELECT r.id, r.event_id, e.title, e.location, e.start_at, e.end_at,
		r.name, r.phone, r.remark, r.created_at
		FROM mini_signup_registrations r
		JOIN mini_signup_events e ON e.id = r.event_id
		WHERE r.uid = ?
		ORDER BY r.created_at DESC`, uid)
	if err != nil {
		util.ServerError(c, "读取报名记录失败")
		return
	}
	defer rows.Close()

	list := make([]signupMyItem, 0)
	for rows.Next() {
		var item signupMyItem
		var start, end sql.NullTime
		if err := rows.Scan(&item.ID, &item.EventID, &item.Title, &item.Location, &start, &end,
			&item.Name, &item.Phone, &item.Remark, &item.CreatedAt); err != nil {
			util.ServerError(c, "读取报名记录失败")
			return
		}
		if start.Valid {
			item.StartAt = &start.Time
		}
		if end.Valid {
			item.EndAt = &end.Time
		}
		list = append(list, item)
	}
	util.OK(c, gin.H{"list": list})
}

// SignupRegister registers the current user for an event.
func (a *App) SignupRegister(c *gin.Context) {
	eventID, err := strconv.Atoi(c.Param("id"))
	if err != nil || eventID <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	var req struct {
		Name   string `json:"name"`
		Phone  string `json:"phone"`
		Remark string `json:"remark"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Name = strings.TrimSpace(req.Name)
	req.Phone = strings.TrimSpace(req.Phone)
	req.Remark = strings.TrimSpace(req.Remark)
	if req.Name == "" || req.Phone == "" {
		util.BadRequest(c, "请填写姓名和手机号")
		return
	}
	if len([]rune(req.Name)) > 32 || len(req.Phone) > 32 || len([]rune(req.Remark)) > 120 {
		util.BadRequest(c, "填写内容过长")
		return
	}

	uid := currentUID(c)
	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "报名失败")
		return
	}
	defer tx.Rollback()

	var capacity int
	var status string
	if err := tx.QueryRow(`SELECT capacity, status FROM mini_signup_events WHERE id = ? FOR UPDATE`, eventID).
		Scan(&capacity, &status); err != nil {
		if err == sql.ErrNoRows {
			util.NotFound(c, "活动不存在")
			return
		}
		util.ServerError(c, "报名失败")
		return
	}
	if status != "published" {
		util.BadRequest(c, "该活动暂未开放报名")
		return
	}

	var mine int
	if err := tx.QueryRow(`SELECT COUNT(*) FROM mini_signup_registrations WHERE event_id = ? AND uid = ?`,
		eventID, uid).Scan(&mine); err != nil {
		util.ServerError(c, "报名失败")
		return
	}
	if mine == 0 && capacity > 0 {
		var count int
		if err := tx.QueryRow(`SELECT COUNT(*) FROM mini_signup_registrations WHERE event_id = ?`, eventID).
			Scan(&count); err != nil {
			util.ServerError(c, "报名失败")
			return
		}
		if count >= capacity {
			util.BadRequest(c, "报名人数已满")
			return
		}
	}

	if _, err := tx.Exec(`INSERT INTO mini_signup_registrations (event_id, uid, name, phone, remark)
		VALUES (?, ?, ?, ?, ?)
		ON CONFLICT (event_id, uid) DO UPDATE SET name = EXCLUDED.name, phone = EXCLUDED.phone, remark = EXCLUDED.remark`,
		eventID, uid, req.Name, req.Phone, req.Remark); err != nil {
		util.ServerError(c, "报名失败")
		return
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "报名失败")
		return
	}
	util.OK(c, gin.H{"event_id": eventID, "registered": true})
}

// SignupCancel cancels my registration.
func (a *App) SignupCancel(c *gin.Context) {
	eventID, err := strconv.Atoi(c.Param("id"))
	if err != nil || eventID <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	uid := currentUID(c)
	if _, err := a.DB.Exec(`DELETE FROM mini_signup_registrations WHERE event_id = ? AND uid = ?`,
		eventID, uid); err != nil {
		util.ServerError(c, "取消报名失败")
		return
	}
	util.OK(c, gin.H{"event_id": eventID, "registered": false})
}

type signupEventReq struct {
	Title       string `json:"title"`
	Description string `json:"description"`
	Location    string `json:"location"`
	StartAt     string `json:"start_at"`
	EndAt       string `json:"end_at"`
	Capacity    int    `json:"capacity"`
	Status      string `json:"status"`
}

func parseSignupTime(raw string) (*time.Time, error) {
	value := strings.TrimSpace(raw)
	if value == "" {
		return nil, nil
	}
	parsed, err := time.Parse(time.RFC3339, value)
	if err != nil {
		return nil, err
	}
	return &parsed, nil
}

func (req *signupEventReq) normalize() (start, end any, ok bool, message string) {
	req.Title = strings.TrimSpace(req.Title)
	req.Description = strings.TrimSpace(req.Description)
	req.Location = strings.TrimSpace(req.Location)
	req.Status = strings.TrimSpace(req.Status)
	if req.Status == "" {
		req.Status = "published"
	}
	if req.Status != "published" && req.Status != "draft" && req.Status != "closed" {
		return nil, nil, false, "状态只能是 published、draft 或 closed"
	}
	if req.Title == "" {
		return nil, nil, false, "请填写活动标题"
	}
	if len([]rune(req.Title)) > 120 {
		return nil, nil, false, "活动标题过长"
	}
	if req.Capacity < 0 {
		return nil, nil, false, "人数上限不能为负数"
	}
	startTime, err := parseSignupTime(req.StartAt)
	if err != nil {
		return nil, nil, false, "开始时间格式不正确"
	}
	endTime, err := parseSignupTime(req.EndAt)
	if err != nil {
		return nil, nil, false, "结束时间格式不正确"
	}
	if startTime != nil {
		start = *startTime
	}
	if endTime != nil {
		end = *endTime
	}
	return start, end, true, ""
}

// AdminSignupListEvents lists all events.
func (a *App) AdminSignupListEvents(c *gin.Context) {
	keyword := strings.TrimSpace(c.Query("keyword"))
	where := ""
	args := make([]any, 0, 1)
	if keyword != "" {
		where = " WHERE (e.title ILIKE ? OR e.location ILIKE ?)"
		like := "%" + keyword + "%"
		args = append(args, like, like)
	}
	rows, err := a.DB.Query(signupEventSelect+where+` ORDER BY COALESCE(e.start_at, e.created_at) DESC`, append([]any{0}, args...)...)
	if err != nil {
		util.ServerError(c, "读取活动失败")
		return
	}
	defer rows.Close()

	list := make([]signupEvent, 0)
	for rows.Next() {
		item, err := scanSignupEvent(rows.Scan)
		if err != nil {
			util.ServerError(c, "读取活动失败")
			return
		}
		list = append(list, item)
	}
	util.OK(c, gin.H{"list": list, "total": len(list)})
}

// AdminCreateSignupEvent creates an event.
func (a *App) AdminCreateSignupEvent(c *gin.Context) {
	var req signupEventReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	start, end, ok, message := req.normalize()
	if !ok {
		util.BadRequest(c, message)
		return
	}
	id, err := a.DB.InsertReturningID(`INSERT INTO mini_signup_events
		(title, description, location, start_at, end_at, capacity, status)
		VALUES (?, ?, ?, ?, ?, ?, ?)`,
		req.Title, req.Description, req.Location, start, end, req.Capacity, req.Status)
	if err != nil {
		util.ServerError(c, "创建活动失败")
		return
	}
	row := a.DB.QueryRow(signupEventSelect+` WHERE e.id = ?`, 0, id)
	item, err := scanSignupEvent(row.Scan)
	if err != nil {
		util.ServerError(c, "读取活动失败")
		return
	}
	util.OK(c, item)
}

// AdminUpdateSignupEvent updates an event.
func (a *App) AdminUpdateSignupEvent(c *gin.Context) {
	id, err := strconv.Atoi(c.Param("id"))
	if err != nil || id <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	var req signupEventReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	start, end, ok, message := req.normalize()
	if !ok {
		util.BadRequest(c, message)
		return
	}
	res, err := a.DB.Exec(`UPDATE mini_signup_events SET
		title = ?, description = ?, location = ?, start_at = ?, end_at = ?,
		capacity = ?, status = ?, updated_at = NOW()
		WHERE id = ?`,
		req.Title, req.Description, req.Location, start, end, req.Capacity, req.Status, id)
	if err != nil {
		util.ServerError(c, "更新活动失败")
		return
	}
	if n, _ := res.RowsAffected(); n == 0 {
		util.NotFound(c, "活动不存在")
		return
	}
	row := a.DB.QueryRow(signupEventSelect+` WHERE e.id = ?`, 0, id)
	item, err := scanSignupEvent(row.Scan)
	if err != nil {
		util.ServerError(c, "读取活动失败")
		return
	}
	util.OK(c, item)
}

// AdminDeleteSignupEvent deletes an event and its registrations.
func (a *App) AdminDeleteSignupEvent(c *gin.Context) {
	id, err := strconv.Atoi(c.Param("id"))
	if err != nil || id <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	if _, err := a.DB.Exec(`DELETE FROM mini_signup_events WHERE id = ?`, id); err != nil {
		util.ServerError(c, "删除活动失败")
		return
	}
	util.OK(c, gin.H{"id": id})
}

// AdminSignupRegistrations lists registrations for an event.
func (a *App) AdminSignupRegistrations(c *gin.Context) {
	eventID, err := strconv.Atoi(c.Param("id"))
	if err != nil || eventID <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	rows, err := a.DB.Query(`SELECT r.id, r.event_id, r.uid, r.name, r.phone, r.remark, r.created_at,
		COALESCE(u.username, ''), COALESCE(u.nickname, '')
		FROM mini_signup_registrations r
		LEFT JOIN users u ON u.uid = r.uid
		WHERE r.event_id = ?
		ORDER BY r.created_at DESC`, eventID)
	if err != nil {
		util.ServerError(c, "读取报名名单失败")
		return
	}
	defer rows.Close()

	list := make([]signupRegistration, 0)
	for rows.Next() {
		var item signupRegistration
		if err := rows.Scan(&item.ID, &item.EventID, &item.UID, &item.Name, &item.Phone,
			&item.Remark, &item.CreatedAt, &item.Username, &item.Nickname); err != nil {
			util.ServerError(c, "读取报名名单失败")
			return
		}
		list = append(list, item)
	}
	util.OK(c, gin.H{"list": list, "total": len(list)})
}

// AdminDeleteSignupRegistration removes a registration.
func (a *App) AdminDeleteSignupRegistration(c *gin.Context) {
	id, err := strconv.Atoi(c.Param("id"))
	if err != nil || id <= 0 {
		util.BadRequest(c, "参数不正确")
		return
	}
	if _, err := a.DB.Exec(`DELETE FROM mini_signup_registrations WHERE id = ?`, id); err != nil {
		util.ServerError(c, "删除报名失败")
		return
	}
	util.OK(c, gin.H{"id": id})
}
