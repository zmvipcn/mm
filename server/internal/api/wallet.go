package api

import (
	"crypto/rand"
	"database/sql"
	"encoding/hex"
	"fmt"
	"net/http"
	"strconv"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/model"
	"github.com/zmvipcn/mm/server/internal/util"
	"golang.org/x/crypto/bcrypt"
)

const (
	welcomeBonus      int64 = 1000
	maxTransferAmount int64 = 1000000
	maxAdjustAmount   int64 = 1000000000
	tradeMaxFail            = 5
	tradeLockDuration       = 15 * time.Minute
)

type walletInfo struct {
	UID               int    `json:"uid"`
	Balance           int64  `json:"balance"`
	TradePasswordSet  bool   `json:"trade_password_set"`
	TradePasswordTime string `json:"trade_password_set_at,omitempty"`
}

func ensureWalletTx(tx txLike, uid int) error {
	walletSQL := "INSERT IGNORE INTO wallets (uid, balance) VALUES (?, ?)"
	txSQL := `INSERT IGNORE INTO wallet_transactions
			(trade_no, uid, type, amount, balance_after, remark) VALUES (?, ?, 'welcome', ?, ?, ?)`
	if tx.Dialect() == "postgres" {
		walletSQL = "INSERT INTO wallets (uid, balance) VALUES (?, ?) ON CONFLICT (uid) DO NOTHING"
		txSQL = `INSERT INTO wallet_transactions
			(trade_no, uid, type, amount, balance_after, remark) VALUES (?, ?, 'welcome', ?, ?, ?)
			ON CONFLICT DO NOTHING`
	}
	res, err := tx.Exec(walletSQL, uid, welcomeBonus)
	if err != nil {
		return err
	}
	if n, _ := res.RowsAffected(); n > 0 {
		_, err = tx.Exec(txSQL,
			fmt.Sprintf("welcome-%d", uid), uid, welcomeBonus, welcomeBonus, "新用户赠送")
	}
	return err
}

func (a *App) ensureWallet(uid int) error {
	tx, err := a.DB.Begin()
	if err != nil {
		return err
	}
	defer tx.Rollback()
	if err := ensureWalletTx(tx, uid); err != nil {
		return err
	}
	return tx.Commit()
}

func (a *App) readWallet(uid int) (walletInfo, error) {
	var w walletInfo
	var setAt sql.NullTime
	err := a.DB.QueryRow("SELECT uid, balance, trade_password_hash <> '', trade_password_set_at FROM wallets WHERE uid = ?", uid).
		Scan(&w.UID, &w.Balance, &w.TradePasswordSet, &setAt)
	if err != nil {
		return w, err
	}
	if setAt.Valid {
		w.TradePasswordTime = setAt.Time.Format(time.RFC3339)
	}
	return w, nil
}

func (a *App) WalletInfo(c *gin.Context) {
	uid := currentUID(c)
	if err := a.ensureWallet(uid); err != nil {
		util.ServerError(c, "读取钱包失败")
		return
	}
	w, err := a.readWallet(uid)
	if err != nil {
		util.ServerError(c, "读取钱包失败")
		return
	}
	util.OK(c, w)
}

func (a *App) WalletTransactions(c *gin.Context) {
	uid := currentUID(c)
	if err := a.ensureWallet(uid); err != nil {
		util.ServerError(c, "读取账单失败")
		return
	}
	page := atoiDefault(c.Query("page"), 1)
	size := atoiDefault(c.Query("size"), 20)
	if page < 1 {
		page = 1
	}
	if size < 1 || size > 100 {
		size = 20
	}
	var total int
	if err := a.DB.QueryRow("SELECT COUNT(*) FROM wallet_transactions WHERE uid = ?", uid).Scan(&total); err != nil {
		util.ServerError(c, "读取账单失败")
		return
	}
	rows, err := a.DB.Query(`SELECT t.id, t.trade_no, t.uid, t.type, t.amount, t.balance_after,
			t.counterparty_uid, COALESCE(NULLIF(u.nickname, ''), u.username, ''), t.remark, t.created_at
		FROM wallet_transactions t
		LEFT JOIN users u ON u.uid = t.counterparty_uid
		WHERE t.uid = ? ORDER BY t.id DESC LIMIT ? OFFSET ?`, uid, size, (page-1)*size)
	if err != nil {
		util.ServerError(c, "读取账单失败")
		return
	}
	defer rows.Close()
	list := make([]model.WalletTransaction, 0)
	for rows.Next() {
		var t model.WalletTransaction
		if err := rows.Scan(&t.ID, &t.TradeNo, &t.UID, &t.Type, &t.Amount, &t.BalanceAfter,
			&t.CounterpartyUID, &t.CounterpartyName, &t.Remark, &t.CreatedAt); err == nil {
			list = append(list, t)
		}
	}
	util.OK(c, gin.H{"list": list, "total": total, "page": page, "size": size})
}

type setTradePasswordReq struct {
	OldPassword string `json:"old_password"`
	NewPassword string `json:"new_password"`
	Password    string `json:"password"`
}

func tradePasswordValid(p string) bool {
	if len(p) != 6 {
		return false
	}
	for _, r := range p {
		if r < '0' || r > '9' {
			return false
		}
	}
	return true
}

func (a *App) SetTradePassword(c *gin.Context) {
	uid := currentUID(c)
	var req setTradePasswordReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	newPassword := req.NewPassword
	oldPassword := req.OldPassword
	if newPassword == "" {
		newPassword = req.Password
	}
	if !tradePasswordValid(newPassword) {
		util.BadRequest(c, "交易密码需为 6 位数字")
		return
	}
	if err := a.ensureWallet(uid); err != nil {
		util.ServerError(c, "设置交易密码失败")
		return
	}
	var hash string
	if err := a.DB.QueryRow("SELECT trade_password_hash FROM wallets WHERE uid = ?", uid).Scan(&hash); err != nil {
		util.ServerError(c, "设置交易密码失败")
		return
	}
	if hash != "" {
		if !tradePasswordValid(oldPassword) {
			util.BadRequest(c, "请输入原交易密码")
			return
		}
		ok, msg := a.checkTradePassword(uid, oldPassword)
		if !ok {
			util.BadRequest(c, msg)
			return
		}
		if bcrypt.CompareHashAndPassword([]byte(hash), []byte(newPassword)) == nil {
			util.BadRequest(c, "新交易密码不能与原密码相同")
			return
		}
	}
	newHash, err := bcrypt.GenerateFromPassword([]byte(newPassword), bcrypt.DefaultCost)
	if err != nil {
		util.ServerError(c, "设置交易密码失败")
		return
	}
	if _, err := a.DB.Exec(`UPDATE wallets SET trade_password_hash = ?, trade_password_set_at = NOW(),
		trade_fail_count = 0, trade_locked_until = NULL WHERE uid = ?`, string(newHash), uid); err != nil {
		util.ServerError(c, "设置交易密码失败")
		return
	}
	util.OK(c, gin.H{"trade_password_set": true})
}

type verifyTradePasswordReq struct {
	Password string `json:"password"`
}

func (a *App) VerifyTradePassword(c *gin.Context) {
	var req verifyTradePasswordReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	if !tradePasswordValid(req.Password) {
		util.BadRequest(c, "交易密码需为 6 位数字")
		return
	}
	ok, msg := a.checkTradePassword(currentUID(c), req.Password)
	if !ok {
		util.Fail(c, http.StatusBadRequest, msg)
		return
	}
	util.OK(c, gin.H{"valid": true})
}

func (a *App) OpenVerifyTradePassword(c *gin.Context) {
	uid64, err := strconv.ParseInt(c.Param("uid"), 10, 64)
	if err != nil || uid64 <= 0 {
		util.BadRequest(c, "用户不存在")
		return
	}
	var req verifyTradePasswordReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	if !tradePasswordValid(req.Password) {
		util.BadRequest(c, "交易密码需为 6 位数字")
		return
	}
	ok, msg := a.checkTradePassword(int(uid64), req.Password)
	if !ok {
		util.Fail(c, http.StatusBadRequest, msg)
		return
	}
	util.OK(c, gin.H{"valid": true})
}

func (a *App) checkTradePasswordOrFail(c *gin.Context, password string) bool {
	password = strings.TrimSpace(password)
	if password == "" {
		password = strings.TrimSpace(c.GetHeader("X-Trade-Password"))
	}
	if password == "" {
		util.Fail(c, http.StatusBadRequest, "请输入交易密码")
		return false
	}
	if !tradePasswordValid(password) {
		util.Fail(c, http.StatusBadRequest, "交易密码需为 6 位数字")
		return false
	}
	ok, msg := a.checkTradePassword(currentUID(c), password)
	if !ok {
		util.Fail(c, http.StatusBadRequest, msg)
		return false
	}
	return true
}

func (a *App) checkTradePassword(uid int, password string) (bool, string) {
	tx, err := a.DB.Begin()
	if err != nil {
		return false, "交易密码校验失败"
	}
	defer tx.Rollback()
	if err := ensureWalletTx(tx, uid); err != nil {
		return false, "交易密码校验失败"
	}
	var hash string
	var fails int
	var lockedUntil sql.NullTime
	if err := tx.QueryRow("SELECT trade_password_hash, trade_fail_count, trade_locked_until FROM wallets WHERE uid = ? FOR UPDATE", uid).
		Scan(&hash, &fails, &lockedUntil); err != nil {
		return false, "交易密码校验失败"
	}
	if hash == "" {
		return false, "请先设置交易密码"
	}
	now := time.Now()
	if lockedUntil.Valid && lockedUntil.Time.After(now) {
		minutes := int(lockedUntil.Time.Sub(now).Minutes()) + 1
		return false, fmt.Sprintf("交易密码错误次数过多，请 %d 分钟后再试", minutes)
	}
	if lockedUntil.Valid {
		fails = 0
	}
	if bcrypt.CompareHashAndPassword([]byte(hash), []byte(password)) != nil {
		fails++
		if fails >= tradeMaxFail {
			until := now.Add(tradeLockDuration)
			_, _ = tx.Exec("UPDATE wallets SET trade_fail_count = 0, trade_locked_until = ? WHERE uid = ?", until, uid)
			_ = tx.Commit()
			return false, "交易密码错误次数过多，已锁定 15 分钟"
		}
		_, _ = tx.Exec("UPDATE wallets SET trade_fail_count = ?, trade_locked_until = NULL WHERE uid = ?", fails, uid)
		_ = tx.Commit()
		return false, fmt.Sprintf("交易密码错误，还可尝试 %d 次", tradeMaxFail-fails)
	}
	if _, err := tx.Exec("UPDATE wallets SET trade_fail_count = 0, trade_locked_until = NULL WHERE uid = ?", uid); err != nil {
		return false, "交易密码校验失败"
	}
	if err := tx.Commit(); err != nil {
		return false, "交易密码校验失败"
	}
	return true, ""
}

type transferReq struct {
	ToUID    int    `json:"to_uid"`
	Amount   int64  `json:"amount"`
	Password string `json:"password"`
	Remark   string `json:"remark"`
}

func newTradeNo() string {
	buf := make([]byte, 8)
	_, _ = rand.Read(buf)
	return fmt.Sprintf("%d%s", time.Now().UnixNano(), hex.EncodeToString(buf))
}

func (a *App) Transfer(c *gin.Context) {
	uid := currentUID(c)
	var req transferReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Remark = strings.TrimSpace(req.Remark)
	if req.ToUID == uid {
		util.BadRequest(c, "不能转账给自己")
		return
	}
	if req.ToUID <= 0 {
		util.BadRequest(c, "请选择收款用户")
		return
	}
	if req.Amount <= 0 || req.Amount > maxTransferAmount {
		util.BadRequest(c, fmt.Sprintf("转账数量需为 1-%d M豆", maxTransferAmount))
		return
	}
	if len([]rune(req.Remark)) > 60 {
		util.BadRequest(c, "转账备注最多 60 个字符")
		return
	}
	if !tradePasswordValid(req.Password) {
		util.BadRequest(c, "请输入 6 位数字交易密码")
		return
	}
	target, err := a.userByUID(req.ToUID)
	if err == sql.ErrNoRows || (target != nil && target.Status != 1) {
		util.NotFound(c, "收款用户不存在或已禁用")
		return
	}
	if err != nil {
		util.ServerError(c, "读取收款用户失败")
		return
	}
	if ok, msg := a.checkTradePassword(uid, req.Password); !ok {
		util.BadRequest(c, msg)
		return
	}

	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "转账失败")
		return
	}
	defer tx.Rollback()
	if err := ensureWalletTx(tx, uid); err != nil {
		util.ServerError(c, "转账失败")
		return
	}
	if err := ensureWalletTx(tx, req.ToUID); err != nil {
		util.ServerError(c, "转账失败")
		return
	}
	rows, err := tx.Query("SELECT uid, balance FROM wallets WHERE uid IN (?, ?) ORDER BY uid FOR UPDATE", uid, req.ToUID)
	if err != nil {
		util.ServerError(c, "转账失败")
		return
	}
	balances := map[int]int64{}
	for rows.Next() {
		var u int
		var b int64
		if err := rows.Scan(&u, &b); err == nil {
			balances[u] = b
		}
	}
	rows.Close()
	senderBalance := balances[uid]
	targetBalance := balances[req.ToUID]
	if senderBalance < req.Amount {
		util.BadRequest(c, "M豆余额不足")
		return
	}
	senderAfter := senderBalance - req.Amount
	targetAfter := targetBalance + req.Amount
	tradeNo := newTradeNo()
	if _, err := tx.Exec("UPDATE wallets SET balance = ? WHERE uid = ?", senderAfter, uid); err != nil {
		util.ServerError(c, "转账失败")
		return
	}
	if _, err := tx.Exec("UPDATE wallets SET balance = ? WHERE uid = ?", targetAfter, req.ToUID); err != nil {
		util.ServerError(c, "转账失败")
		return
	}
	remark := req.Remark
	if remark == "" {
		remark = "M豆转账"
	}
	if _, err := tx.Exec(`INSERT INTO wallet_transactions
		(trade_no, uid, type, amount, balance_after, counterparty_uid, remark)
		VALUES (?, ?, 'transfer', ?, ?, ?, ?)`,
		tradeNo, uid, -req.Amount, senderAfter, req.ToUID, remark); err != nil {
		util.ServerError(c, "转账失败")
		return
	}
	if _, err := tx.Exec(`INSERT INTO wallet_transactions
		(trade_no, uid, type, amount, balance_after, counterparty_uid, remark)
		VALUES (?, ?, 'transfer', ?, ?, ?, ?)`,
		tradeNo, req.ToUID, req.Amount, targetAfter, uid, remark); err != nil {
		util.ServerError(c, "转账失败")
		return
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "转账失败")
		return
	}
	util.OK(c, gin.H{
		"trade_no":    tradeNo,
		"balance":     senderAfter,
		"to_uid":      req.ToUID,
		"to_nickname": target.Nickname,
		"amount":      req.Amount,
		"remark":      remark,
	})
}

func (a *App) AdminGetWallet(c *gin.Context) {
	uid, err := strconv.Atoi(c.Param("uid"))
	if err != nil {
		util.BadRequest(c, "用户ID不正确")
		return
	}
	target, err := a.userByUID(uid)
	if err != nil || target == nil {
		util.NotFound(c, "用户不存在")
		return
	}
	if roleRank(currentRole(c)) < roleRank(target.Role) {
		util.Forbidden(c, "无权查看该用户钱包")
		return
	}
	if err := a.ensureWallet(uid); err != nil {
		util.ServerError(c, "读取钱包失败")
		return
	}
	w, err := a.readWallet(uid)
	if err != nil {
		util.ServerError(c, "读取钱包失败")
		return
	}
	util.OK(c, gin.H{"wallet": w, "user": toAdminUser(*target)})
}

type adjustWalletReq struct {
	Amount        int64  `json:"amount"`
	Remark        string `json:"remark"`
	TradePassword string `json:"trade_password"`
}

func (a *App) AdminAdjustWallet(c *gin.Context) {
	uid, err := strconv.Atoi(c.Param("uid"))
	if err != nil {
		util.BadRequest(c, "用户ID不正确")
		return
	}
	target, err := a.userByUID(uid)
	if err != nil || target == nil {
		util.NotFound(c, "用户不存在")
		return
	}
	if roleRank(currentRole(c)) <= roleRank(target.Role) {
		util.Forbidden(c, "只能调整权限低于自己的用户M豆")
		return
	}
	var req adjustWalletReq
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.Remark = strings.TrimSpace(req.Remark)
	if req.Amount == 0 {
		util.BadRequest(c, "调整数量不能为 0")
		return
	}
	if req.Amount > maxAdjustAmount || req.Amount < -maxAdjustAmount {
		util.BadRequest(c, "单次调整数量超出范围")
		return
	}
	if len([]rune(req.Remark)) > 60 {
		util.BadRequest(c, "备注最多 60 个字符")
		return
	}
	if req.Remark == "" {
		req.Remark = "管理员调整"
	}
	if !a.checkTradePasswordOrFail(c, req.TradePassword) {
		return
	}

	tx, err := a.DB.Begin()
	if err != nil {
		util.ServerError(c, "调整失败")
		return
	}
	defer tx.Rollback()
	if err := ensureWalletTx(tx, uid); err != nil {
		util.ServerError(c, "调整失败")
		return
	}
	var balance int64
	if err := tx.QueryRow("SELECT balance FROM wallets WHERE uid = ? FOR UPDATE", uid).Scan(&balance); err != nil {
		util.ServerError(c, "调整失败")
		return
	}
	next := balance + req.Amount
	if next < 0 {
		util.BadRequest(c, "调整后余额不能为负数")
		return
	}
	if _, err := tx.Exec("UPDATE wallets SET balance = ? WHERE uid = ?", next, uid); err != nil {
		util.ServerError(c, "调整失败")
		return
	}
	if _, err := tx.Exec(`INSERT INTO wallet_transactions
		(trade_no, uid, type, amount, balance_after, remark) VALUES (?, ?, 'admin_adjust', ?, ?, ?)`,
		newTradeNo(), uid, req.Amount, next, req.Remark); err != nil {
		util.ServerError(c, "调整失败")
		return
	}
	if err := tx.Commit(); err != nil {
		util.ServerError(c, "调整失败")
		return
	}
	w, _ := a.readWallet(uid)
	util.OK(c, w)
}
