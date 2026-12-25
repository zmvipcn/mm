package api

import (
	"context"
	"fmt"
	"net/http"
	"strconv"
	"strings"
	"time"
)

func moneyText(v float64, digits int) string {
	return fmt.Sprintf("%.*f", digits, v)
}

func (a *App) fundNotify(ctx context.Context, u int64, typ, title, content, link string) {
	_, _ = a.pool.Exec(ctx, `INSERT INTO notifications (uid, type, title, content, link)
		VALUES ($1, $2, $3, $4, $5)`, u, typ, title, content, link)
}

func (a *App) realName(ctx context.Context, u int64) string {
	var name string
	_ = a.pool.QueryRow(ctx, `SELECT real_name FROM member_profiles WHERE uid = $1`, u).Scan(&name)
	if strings.TrimSpace(name) == "" {
		name = "ID:" + strconv.FormatInt(u, 10)
	}
	return name
}

func parseDate(s string) (time.Time, bool) {
	t, err := time.ParseInLocation("2006-01-02", strings.TrimSpace(s), shanghaiLoc)
	return t, err == nil
}

func (a *App) editInvestor(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "投资人关系 ID 不正确")
		return
	}
	var req struct {
		StartDate string `json:"start_date"`
		Notes     string `json:"notes"`
		Password  string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	u := uid(r)
	if err := a.checkSecondPassword(r.Context(), u, req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	var investorID int64
	var oldStart, oldNotes string
	if err := a.pool.QueryRow(r.Context(), `SELECT investor_id, start_date::text, notes FROM profit_sharing
		WHERE id = $1 AND manager_id = $2`, id, u).Scan(&investorID, &oldStart, &oldNotes); err != nil {
		fail(w, 404, 404, "无权修改此投资人信息")
		return
	}
	newStart := strings.TrimSpace(req.StartDate)
	if newStart == "" {
		newStart = oldStart
	}
	if _, ok := parseDate(newStart); !ok {
		fail(w, 400, 400, "开始日期格式不正确")
		return
	}
	var exists bool
	_ = a.pool.QueryRow(r.Context(), `SELECT EXISTS(SELECT 1 FROM investor_change_requests
		WHERE investor_rel_id = $1 AND status = 'pending')`, id).Scan(&exists)
	if exists {
		fail(w, 400, 400, "该投资人已有待确认的修改请求")
		return
	}
	_, err = a.pool.Exec(r.Context(), `INSERT INTO investor_change_requests
		(investor_rel_id, manager_id, investor_id, old_start_date, new_start_date, old_notes, new_notes, status)
		VALUES ($1,$2,$3,$4,$5,$6,$7,'pending')`,
		id, u, investorID, oldStart, newStart, oldNotes, strings.TrimSpace(req.Notes))
	if err != nil {
		fail(w, 500, 500, "提交修改请求失败")
		return
	}
	a.fundNotify(r.Context(), investorID, "investor_change", "投资人信息修改请求",
		a.realName(r.Context(), u)+" 提交了投资人信息修改请求，请确认", "/transfers")
	ok(w, map[string]any{"success": true, "message": "修改请求已发送，等待投资人确认！"})
}

func (a *App) removeInvestor(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "投资人关系 ID 不正确")
		return
	}
	var req struct {
		Password string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	u := uid(r)
	if err := a.checkSecondPassword(r.Context(), u, req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	var investorID int64
	var start string
	if err := a.pool.QueryRow(r.Context(), `SELECT investor_id, start_date::text FROM profit_sharing
		WHERE id = $1 AND manager_id = $2`, id, u).Scan(&investorID, &start); err != nil {
		fail(w, 404, 404, "无权移除此投资人")
		return
	}
	var in, out float64
	_ = a.pool.QueryRow(r.Context(), `SELECT
		COALESCE(SUM(CASE WHEN transfer_type = 'in' THEN shares ELSE 0 END), 0)::float8,
		COALESCE(SUM(CASE WHEN transfer_type = 'out' THEN shares ELSE 0 END), 0)::float8
		FROM transfers WHERE from_uid = $1 AND to_uid = $2 AND confirmed = 1 AND transfer_date >= $3`,
		u, investorID, start).Scan(&in, &out)
	total := in - out
	if total >= 0.001 {
		fail(w, 400, 400, "份额必须低于0.001才能移除！当前份额："+moneyText(total, 4))
		return
	}
	if _, err := a.pool.Exec(r.Context(), `UPDATE profit_sharing SET status = 'inactive', end_date = CURRENT_DATE, updated_at = NOW()
		WHERE id = $1`, id); err != nil {
		fail(w, 500, 500, "移除投资人失败")
		return
	}
	a.fundNotify(r.Context(), investorID, "investor_removed", "投资人关系已终止",
		"【"+a.realName(r.Context(), u)+"】已终止与您的投资人关系", "/transfers")
	ok(w, map[string]any{"success": true, "message": "投资人已移除！"})
}

func (a *App) loadChangeRequest(w http.ResponseWriter, r *http.Request) (int64, map[string]any, bool) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "请求 ID 不正确")
		return 0, nil, false
	}
	row, err := a.queryOne(r.Context(), `SELECT id, investor_rel_id, manager_id, investor_id,
		old_start_date::text AS old_start_date, new_start_date::text AS new_start_date, old_notes, new_notes, status
		FROM investor_change_requests WHERE id = $1 AND manager_id = $2 AND status = 'pending'`, id, uid(r))
	if err != nil {
		fail(w, 404, 404, "修改请求不存在或已处理")
		return 0, nil, false
	}
	return id, row, true
}

func (a *App) changeRequestPassword(w http.ResponseWriter, r *http.Request) bool {
	var req struct {
		Password string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return false
	}
	if err := a.checkSecondPassword(r.Context(), uid(r), req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return false
	}
	return true
}

func (a *App) cancelChangeRequest(w http.ResponseWriter, r *http.Request) {
	id, row, okLoad := a.loadChangeRequest(w, r)
	if !okLoad {
		return
	}
	if !a.changeRequestPassword(w, r) {
		return
	}
	_, err := a.pool.Exec(r.Context(), `UPDATE investor_change_requests SET status = 'cancelled' WHERE id = $1`, id)
	if err != nil {
		fail(w, 500, 500, "撤销修改请求失败")
		return
	}
	investorID, _ := toInt64(row["investor_id"])
	a.fundNotify(r.Context(), investorID, "investor_change", "投资人信息修改请求已撤销",
		"【"+a.realName(r.Context(), uid(r))+"】撤销了投资人信息修改请求", "/transfers")
	ok(w, map[string]any{"success": true, "message": "修改请求已撤销！"})
}

func (a *App) confirmChangeRequest(w http.ResponseWriter, r *http.Request) {
	id, row, okLoad := a.loadChangeRequest(w, r)
	if !okLoad {
		return
	}
	if !a.changeRequestPassword(w, r) {
		return
	}
	relID, _ := toInt64(row["investor_rel_id"])
	newStart, _ := row["new_start_date"].(string)
	newNotes, _ := row["new_notes"].(string)
	t, _ := parseDate(newStart)
	_, err := a.pool.Exec(r.Context(), `UPDATE profit_sharing SET start_date = $2, notes = $3, updated_at = NOW() WHERE id = $1`,
		relID, t, newNotes)
	if err == nil {
		_, err = a.pool.Exec(r.Context(), `UPDATE investor_change_requests SET status = 'confirmed' WHERE id = $1`, id)
	}
	if err != nil {
		fail(w, 500, 500, "确认修改请求失败")
		return
	}
	investorID, _ := toInt64(row["investor_id"])
	a.fundNotify(r.Context(), investorID, "investor_change", "投资人信息修改已确认",
		"【"+a.realName(r.Context(), uid(r))+"】已确认投资人信息修改", "/transfers")
	ok(w, map[string]any{"success": true, "message": "修改请求已确认！"})
}

func (a *App) rejectChangeRequest(w http.ResponseWriter, r *http.Request) {
	id, row, okLoad := a.loadChangeRequest(w, r)
	if !okLoad {
		return
	}
	if !a.changeRequestPassword(w, r) {
		return
	}
	if _, err := a.pool.Exec(r.Context(), `UPDATE investor_change_requests SET status = 'rejected' WHERE id = $1`, id); err != nil {
		fail(w, 500, 500, "拒绝修改请求失败")
		return
	}
	investorID, _ := toInt64(row["investor_id"])
	a.fundNotify(r.Context(), investorID, "investor_change", "投资人信息修改被拒绝",
		"【"+a.realName(r.Context(), uid(r))+"】拒绝了你的人信息修改请求", "/transfers")
	ok(w, map[string]any{"success": true, "message": "修改请求已拒绝！"})
}

func (a *App) toggleProduct(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "产品 ID 不正确")
		return
	}
	var name string
	if err := a.pool.QueryRow(r.Context(), `SELECT name FROM products WHERE id = $1`, id).Scan(&name); err != nil {
		fail(w, 404, 404, "产品不存在")
		return
	}
	if name == "A0" {
		fail(w, 400, 400, "该产品不可禁用")
		return
	}
	u := uid(r)
	var status int
	err = a.pool.QueryRow(r.Context(), `SELECT status FROM user_products WHERE uid = $1 AND product_id = $2`, u, id).Scan(&status)
	if err != nil {
		_, err = a.pool.Exec(r.Context(), `INSERT INTO user_products (uid, product_id, status) VALUES ($1, $2, 0)`, u, id)
	} else {
		next := 1
		if status == 1 {
			next = 0
		}
		_, err = a.pool.Exec(r.Context(), `UPDATE user_products SET status = $3, updated_at = NOW() WHERE uid = $1 AND product_id = $2`, u, id, next)
	}
	if err != nil {
		fail(w, 500, 500, "切换产品状态失败")
		return
	}
	ok(w, map[string]any{"success": true})
}

func (a *App) loadOwnTransfer(w http.ResponseWriter, r *http.Request) (int64, map[string]any, bool) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "转账记录 ID 不正确")
		return 0, nil, false
	}
	row, err := a.queryOne(r.Context(), `SELECT id, from_uid, to_uid, amount::float8, transfer_type, transfer_date::text,
		notes, confirmed, delete_requested, delete_requester_id
		FROM transfers WHERE id = $1 AND (from_uid = $2 OR to_uid = $2)`, id, uid(r))
	if err != nil {
		fail(w, 404, 404, "转账记录不存在")
		return 0, nil, false
	}
	return id, row, true
}

func (a *App) fundTransferPassword(w http.ResponseWriter, r *http.Request) bool {
	var req struct {
		Password string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return false
	}
	if err := a.checkSecondPassword(r.Context(), uid(r), req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return false
	}
	return true
}

func (a *App) confirmFundTransfer(w http.ResponseWriter, r *http.Request) {
	id, row, okLoad := a.loadOwnTransfer(w, r)
	if !okLoad {
		return
	}
	u := uid(r)
	fromUID, _ := toInt64(row["from_uid"])
	if fromUID != u {
		fail(w, 403, 403, "您没有权限确认此转账记录")
		return
	}
	if confirmed, _ := toInt64(row["confirmed"]); confirmed == 1 {
		fail(w, 400, 400, "该转账记录已确认")
		return
	}
	if !a.fundTransferPassword(w, r) {
		return
	}
	if _, err := a.pool.Exec(r.Context(), `UPDATE transfers SET confirmed = 1, confirmed_by_from = 1, confirmed_at = NOW(), updated_at = NOW() WHERE id = $1`, id); err != nil {
		fail(w, 500, 500, "确认转账失败")
		return
	}
	toUID, _ := toInt64(row["to_uid"])
	tradeType, _ := row["transfer_type"].(string)
	if tradeType == "in" {
		var relID int64
		var status string
		transferDate, _ := row["transfer_date"].(string)
		if _, valid := parseDate(transferDate); !valid {
			transferDate = time.Now().In(shanghaiLoc).Format("2006-01-02")
		}
		err := a.pool.QueryRow(r.Context(), `SELECT id, status FROM profit_sharing WHERE manager_id = $1 AND investor_id = $2`, u, toUID).Scan(&relID, &status)
		if err != nil {
			_, _ = a.pool.Exec(r.Context(), `INSERT INTO profit_sharing (manager_id, investor_id, start_date, status, notes)
				VALUES ($1, $2, $3, 'active', '资金转入自动添加')`, u, toUID, transferDate)
		} else if status != "active" {
			_, _ = a.pool.Exec(r.Context(), `UPDATE profit_sharing SET status = 'active', start_date = $2, updated_at = NOW() WHERE id = $1`, relID, transferDate)
		}
	}
	a.generateNetValues(r.Context(), fromUID)
	confirmDate, _ := row["transfer_date"].(string)
	if _, valid := parseDate(confirmDate); !valid {
		confirmDate = time.Now().In(shanghaiLoc).Format("2006-01-02")
	}
	a.recomputeAvailableCash(r.Context(), fromUID, confirmDate)
	amount, _ := row["amount"].(float64)
	a.fundNotify(r.Context(), toUID, "transfer_confirmed", "资金记录已确认",
		"【"+a.realName(r.Context(), u)+"】确认了一笔资金记录：¥"+moneyText(amount, 2), "/transfers")
	ok(w, map[string]any{"success": true, "message": "已确认转账记录！"})
}

func (a *App) rejectFundTransfer(w http.ResponseWriter, r *http.Request) {
	id, row, okLoad := a.loadOwnTransfer(w, r)
	if !okLoad {
		return
	}
	u := uid(r)
	fromUID, _ := toInt64(row["from_uid"])
	if fromUID != u {
		fail(w, 403, 403, "您没有权限拒绝此转账记录")
		return
	}
	if confirmed, _ := toInt64(row["confirmed"]); confirmed == 1 {
		fail(w, 400, 400, "该记录已确认，无法拒绝")
		return
	}
	if !a.fundTransferPassword(w, r) {
		return
	}
	if _, err := a.pool.Exec(r.Context(), `DELETE FROM transfers WHERE id = $1`, id); err != nil {
		fail(w, 500, 500, "拒绝转账失败")
		return
	}
	toUID, _ := toInt64(row["to_uid"])
	amount, _ := row["amount"].(float64)
	a.fundNotify(r.Context(), toUID, "transfer_rejected", "资金申请被拒绝",
		"【"+a.realName(r.Context(), u)+"】拒绝了一笔资金申请：¥"+moneyText(amount, 2), "/transfers")
	ok(w, map[string]any{"success": true, "message": "已拒绝该申请！"})
}

func (a *App) requestDeleteTransfer(w http.ResponseWriter, r *http.Request) {
	id, row, okLoad := a.loadOwnTransfer(w, r)
	if !okLoad {
		return
	}
	u := uid(r)
	if confirmed, _ := toInt64(row["confirmed"]); confirmed != 1 {
		fail(w, 400, 400, "只能删除已确认的转账记录")
		return
	}
	if notes, _ := row["notes"].(string); notes == "初始资金" {
		fail(w, 400, 400, "初始资金记录不能删除")
		return
	}
	if !a.fundTransferPassword(w, r) {
		return
	}
	fromUID, _ := toInt64(row["from_uid"])
	toUID, _ := toInt64(row["to_uid"])
	if fromUID == u && toUID == u {
		if _, err := a.pool.Exec(r.Context(), `DELETE FROM transfers WHERE id = $1`, id); err != nil {
			fail(w, 500, 500, "删除转账失败")
			return
		}
		a.generateNetValues(r.Context(), u)
		ok(w, map[string]any{"success": true, "message": "已删除转账记录！"})
		return
	}
	if _, err := a.pool.Exec(r.Context(), `UPDATE transfers SET delete_requested = 1, delete_requested_at = NOW(),
		delete_requester_id = $2, updated_at = NOW() WHERE id = $1`, id, u); err != nil {
		fail(w, 500, 500, "提交删除申请失败")
		return
	}
	other := fromUID
	if u == fromUID {
		other = toUID
	}
	amount, _ := row["amount"].(float64)
	a.fundNotify(r.Context(), other, "delete_request", "转账记录删除申请",
		"【"+a.realName(r.Context(), u)+"】申请删除一笔转账记录：¥"+moneyText(amount, 2), "/transfers")
	ok(w, map[string]any{"success": true, "message": "已提交删除申请，等待对方确认！"})
}

func (a *App) confirmDeleteTransfer(w http.ResponseWriter, r *http.Request) {
	id, row, okLoad := a.loadOwnTransfer(w, r)
	if !okLoad {
		return
	}
	u := uid(r)
	if notes, _ := row["notes"].(string); notes == "初始资金" {
		fail(w, 400, 400, "初始资金记录不能删除")
		return
	}
	if req, _ := toInt64(row["delete_requested"]); req != 1 {
		fail(w, 400, 400, "该记录没有删除请求")
		return
	}
	if !a.fundTransferPassword(w, r) {
		return
	}
	if _, err := a.pool.Exec(r.Context(), `DELETE FROM transfers WHERE id = $1`, id); err != nil {
		fail(w, 500, 500, "确认删除失败")
		return
	}
	fromUID, _ := toInt64(row["from_uid"])
	toUID, _ := toInt64(row["to_uid"])
	a.generateNetValues(r.Context(), fromUID)
	other := toUID
	if u == toUID {
		other = fromUID
	}
	amount, _ := row["amount"].(float64)
	a.fundNotify(r.Context(), other, "delete_confirmed", "转账记录已删除",
		"【"+a.realName(r.Context(), u)+"】确认删除了一笔转账记录：¥"+moneyText(amount, 2), "/transfers")
	ok(w, map[string]any{"success": true, "message": "已确认删除转账记录！"})
}

func (a *App) cancelDeleteTransfer(w http.ResponseWriter, r *http.Request) {
	id, row, okLoad := a.loadOwnTransfer(w, r)
	if !okLoad {
		return
	}
	u := uid(r)
	if req, _ := toInt64(row["delete_requested"]); req != 1 {
		fail(w, 400, 400, "该记录没有删除请求")
		return
	}
	if requester, _ := toInt64(row["delete_requester_id"]); requester != u {
		fail(w, 403, 403, "只能撤销自己发起的删除申请")
		return
	}
	if !a.fundTransferPassword(w, r) {
		return
	}
	if _, err := a.pool.Exec(r.Context(), `UPDATE transfers SET delete_requested = 0, delete_requested_at = NULL,
		delete_requester_id = 0, updated_at = NOW() WHERE id = $1`, id); err != nil {
		fail(w, 500, 500, "撤销删除申请失败")
		return
	}
	ok(w, map[string]any{"success": true, "message": "已撤销删除申请！"})
}

func (a *App) cancelFundTransfer(w http.ResponseWriter, r *http.Request) {
	id, err := pathID(r, "id")
	if err != nil {
		fail(w, 400, 400, "转账记录 ID 不正确")
		return
	}
	var req struct {
		Password string `json:"password"`
	}
	if err := decodeJSON(r, &req); err != nil {
		fail(w, 400, 400, "参数格式不正确")
		return
	}
	u := uid(r)
	var fromUID int64
	var confirmed int
	if err := a.pool.QueryRow(r.Context(), `SELECT from_uid, confirmed FROM transfers WHERE id = $1`, id).Scan(&fromUID, &confirmed); err != nil {
		fail(w, 404, 404, "转账记录不存在")
		return
	}
	if fromUID != u {
		fail(w, 403, 403, "您没有权限撤销此记录")
		return
	}
	if confirmed == 1 {
		fail(w, 400, 400, "已确认的记录不能撤销")
		return
	}
	if err := a.checkSecondPassword(r.Context(), u, req.Password); err != nil {
		fail(w, 400, 400, err.Error())
		return
	}
	if _, err := a.pool.Exec(r.Context(), `DELETE FROM transfers WHERE id = $1`, id); err != nil {
		fail(w, 500, 500, "撤销申请失败")
		return
	}
	ok(w, map[string]any{"success": true, "message": "已撤销投资记录！"})
}
