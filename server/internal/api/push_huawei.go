package api

import (
	"crypto/hmac"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"io"
	"log"
	"net/http"
	"strings"

	"github.com/gin-gonic/gin"
)

const huaweiUplinkMaxBody = 1 << 20

// HuaweiUplink 接收华为 Push Kit 推送的“上行消息”。
// 在 AGC 推送服务 -> 配置 -> 接收上行消息 -> 接收地址 填写：
// https://mm.zmvip.cn/api/push/huawei/uplink
func (a *App) HuaweiUplink(c *gin.Context) {
	a.huaweiCallback(c, "uplink")
}

// HuaweiReceipt 接收华为 Push Kit 的推送送达回执。
// 在 AGC 推送服务 -> 配置 -> 应用回执状态 -> 回执地址 填写：
// https://mm.zmvip.cn/api/push/huawei/receipt
func (a *App) HuaweiReceipt(c *gin.Context) {
	a.huaweiCallback(c, "receipt")
}

func (a *App) huaweiCallback(c *gin.Context, kind string) {
	if c.Request.Method == http.MethodGet {
		c.JSON(http.StatusOK, gin.H{"code": 0, "message": "success"})
		return
	}

	body, err := io.ReadAll(io.LimitReader(c.Request.Body, huaweiUplinkMaxBody))
	if err != nil {
		c.JSON(http.StatusOK, gin.H{"code": 0, "message": "success"})
		return
	}

	secretKey := "push_huawei_uplink_hmac"
	if kind == "receipt" {
		secretKey = "push_huawei_receipt_key"
	}
	secret := strings.TrimSpace(a.settingValue(secretKey))
	signature := firstHeader(c,
		"X-Huawei-Signature",
		"X-HW-Signature",
		"X-Signature",
		"Signature",
	)

	verify := "-"
	if signature != "" && secret != "" {
		if huaweiSignatureValid(body, secret, signature) {
			verify = "ok"
		} else {
			verify = "invalid"
		}
	}

	log.Printf("[huawei-push] %s ip=%s bytes=%d sig=%t verify=%s body=%s",
		kind, c.ClientIP(), len(body), signature != "", verify, truncateForLog(string(body), 512))

	c.JSON(http.StatusOK, gin.H{"code": 0, "message": "success"})
}

func firstHeader(c *gin.Context, names ...string) string {
	for _, name := range names {
		if v := strings.TrimSpace(c.GetHeader(name)); v != "" {
			return v
		}
	}
	return ""
}

func huaweiSignatureValid(body []byte, secret, signature string) bool {
	mac := hmac.New(sha256.New, []byte(secret))
	mac.Write(body)
	sum := mac.Sum(nil)

	candidates := []string{
		hex.EncodeToString(sum),
		base64.StdEncoding.EncodeToString(sum),
		base64.RawStdEncoding.EncodeToString(sum),
	}
	signature = strings.TrimSpace(signature)
	for _, want := range candidates {
		if hmac.Equal([]byte(strings.ToLower(signature)), []byte(strings.ToLower(want))) {
			return true
		}
	}
	return false
}

func truncateForLog(s string, max int) string {
	if len(s) <= max {
		return s
	}
	return s[:max] + "..."
}
