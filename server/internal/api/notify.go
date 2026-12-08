package api

import (
	"bytes"
	"crypto/hmac"
	"crypto/rand"
	"crypto/sha1"
	"crypto/sha256"
	"crypto/tls"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"mime"
	"net"
	"net/http"
	"net/mail"
	"net/smtp"
	"net/url"
	"sort"
	"strings"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

func randomCode(digits int) string {
	buf := make([]byte, digits)
	_, _ = rand.Read(buf)
	out := make([]byte, digits)
	for i, b := range buf {
		out[i] = byte('0' + int(b)%10)
	}
	return string(out)
}

func (a *App) sendMail(to, subject, body string) error {
	if _, err := mail.ParseAddress(to); err != nil {
		return fmt.Errorf("收件邮箱格式不正确")
	}
	s := a.settingsMap()
	host := strings.TrimSpace(s["smtp_host"])
	port := strings.TrimSpace(s["smtp_port"])
	user := strings.TrimSpace(s["smtp_username"])
	pass := s["smtp_password"]
	from := strings.TrimSpace(s["smtp_from"])
	if from == "" {
		from = user
	}
	if host == "" || port == "" || from == "" {
		return fmt.Errorf("SMTP 配置不完整")
	}
	secure := strings.ToLower(strings.TrimSpace(s["smtp_secure"]))
	addr := net.JoinHostPort(host, port)
	var conn net.Conn
	var err error
	if secure == "ssl" {
		conn, err = tls.DialWithDialer(&net.Dialer{Timeout: 15 * time.Second}, "tcp", addr, &tls.Config{ServerName: host})
	} else {
		conn, err = net.DialTimeout("tcp", addr, 15*time.Second)
	}
	if err != nil {
		return fmt.Errorf("连接 SMTP 服务器失败：%v", err)
	}
	defer conn.Close()
	_ = conn.SetDeadline(time.Now().Add(30 * time.Second))
	client, err := smtp.NewClient(conn, host)
	if err != nil {
		return fmt.Errorf("初始化 SMTP 失败：%v", err)
	}
	defer client.Close()
	if secure == "starttls" {
		if err := client.StartTLS(&tls.Config{ServerName: host}); err != nil {
			return fmt.Errorf("STARTTLS 失败：%v", err)
		}
	}
	if user != "" {
		if err := client.Auth(smtp.PlainAuth("", user, pass, host)); err != nil {
			return fmt.Errorf("SMTP 认证失败：%v", err)
		}
	}
	if err := client.Mail(from); err != nil {
		return fmt.Errorf("设置发件人失败：%v", err)
	}
	if err := client.Rcpt(to); err != nil {
		return fmt.Errorf("设置收件人失败：%v", err)
	}
	w, err := client.Data()
	if err != nil {
		return fmt.Errorf("准备邮件内容失败：%v", err)
	}
	var encoded bytes.Buffer
	encoder := base64.NewEncoder(base64.StdEncoding, &encoded)
	_, _ = encoder.Write([]byte(body))
	_ = encoder.Close()
	var msg strings.Builder
	fmt.Fprintf(&msg, "From: %s\r\n", formatMailAddress(s["smtp_from_name"], from))
	fmt.Fprintf(&msg, "To: %s\r\n", to)
	fmt.Fprintf(&msg, "Subject: %s\r\n", mime.QEncoding.Encode("utf-8", subject))
	fmt.Fprintf(&msg, "Date: %s\r\n", time.Now().Format(time.RFC1123Z))
	fmt.Fprintf(&msg, "MIME-Version: 1.0\r\n")
	fmt.Fprintf(&msg, "Content-Type: text/html; charset=UTF-8\r\n")
	fmt.Fprintf(&msg, "Content-Transfer-Encoding: base64\r\n\r\n")
	encodedText := encoded.String()
	for len(encodedText) > 76 {
		fmt.Fprintf(&msg, "%s\r\n", encodedText[:76])
		encodedText = encodedText[76:]
	}
	fmt.Fprintf(&msg, "%s\r\n", encodedText)
	if _, err := io.WriteString(w, msg.String()); err != nil {
		return fmt.Errorf("写入邮件内容失败：%v", err)
	}
	if err := w.Close(); err != nil {
		return fmt.Errorf("提交邮件失败：%v", err)
	}
	_ = client.Quit()
	return nil
}

func formatMailAddress(name, address string) string {
	if strings.TrimSpace(name) == "" {
		return address
	}
	return fmt.Sprintf("%s <%s>", mime.QEncoding.Encode("utf-8", name), address)
}

func normalizePhone(raw string) (string, error) {
	s := strings.TrimSpace(raw)
	replacer := strings.NewReplacer(" ", "", "-", "", "(", "", ")", "")
	s = replacer.Replace(s)
	s = strings.TrimPrefix(s, "+")
	s = strings.TrimPrefix(s, "86")
	if len(s) != 11 || !strings.HasPrefix(s, "1") {
		return "", fmt.Errorf("手机号格式不正确")
	}
	for _, r := range s {
		if r < '0' || r > '9' {
			return "", fmt.Errorf("手机号格式不正确")
		}
	}
	return s, nil
}

func (a *App) sendAliyunSMS(phone, code string) error {
	s := a.settingsMap()
	keyID := strings.TrimSpace(s["aliyun_access_key_id"])
	keySecret := s["aliyun_access_key_secret"]
	signName := strings.TrimSpace(s["aliyun_sign_name"])
	template := strings.TrimSpace(s["aliyun_template_code"])
	if keyID == "" || keySecret == "" || signName == "" || template == "" {
		return fmt.Errorf("阿里云短信配置不完整")
	}
	params := map[string]string{
		"AccessKeyId":      keyID,
		"Action":           "SendSms",
		"Format":           "JSON",
		"PhoneNumbers":     phone,
		"RegionId":         "cn-hangzhou",
		"SignName":         signName,
		"SignatureMethod":  "HMAC-SHA1",
		"SignatureNonce":   randomCode(16),
		"SignatureVersion": "1.0",
		"TemplateCode":     template,
		"TemplateParam":    `{"code":"` + code + `"}`,
		"Timestamp":        time.Now().UTC().Format("2006-01-02T15:04:05Z"),
		"Version":          "2017-05-25",
	}
	keys := make([]string, 0, len(params))
	for k := range params {
		keys = append(keys, k)
	}
	sort.Strings(keys)
	parts := make([]string, 0, len(keys))
	for _, k := range keys {
		parts = append(parts, aliyunEncode(k)+"="+aliyunEncode(params[k]))
	}
	canonical := strings.Join(parts, "&")
	stringToSign := "GET&%2F&" + aliyunEncode(canonical)
	mac := hmac.New(sha1.New, []byte(keySecret+"&"))
	_, _ = mac.Write([]byte(stringToSign))
	signature := base64.StdEncoding.EncodeToString(mac.Sum(nil))
	endpoint := "https://dysmsapi.aliyuncs.com/?Signature=" + aliyunEncode(signature) + "&" + canonical
	req, err := http.NewRequest(http.MethodGet, endpoint, nil)
	if err != nil {
		return err
	}
	client := &http.Client{Timeout: 20 * time.Second}
	resp, err := client.Do(req)
	if err != nil {
		return fmt.Errorf("请求阿里云短信失败：%v", err)
	}
	defer resp.Body.Close()
	raw, _ := io.ReadAll(io.LimitReader(resp.Body, 64*1024))
	var result struct {
		Code    string `json:"Code"`
		Message string `json:"Message"`
	}
	_ = json.Unmarshal(raw, &result)
	if result.Code != "OK" {
		if result.Message == "" {
			result.Message = strings.TrimSpace(string(raw))
		}
		return fmt.Errorf("阿里云短信发送失败：%s", result.Message)
	}
	return nil
}

func aliyunEncode(s string) string {
	e := url.QueryEscape(s)
	e = strings.ReplaceAll(e, "+", "%20")
	e = strings.ReplaceAll(e, "*", "%2A")
	e = strings.ReplaceAll(e, "%7E", "~")
	return e
}

func sha256Hex(data []byte) string {
	sum := sha256.Sum256(data)
	return hex.EncodeToString(sum[:])
}

func hmacSHA256(key []byte, data string) []byte {
	mac := hmac.New(sha256.New, key)
	_, _ = mac.Write([]byte(data))
	return mac.Sum(nil)
}

func (a *App) sendTencentSMS(phone, code string) error {
	s := a.settingsMap()
	secretID := strings.TrimSpace(s["tencent_secret_id"])
	secretKey := s["tencent_secret_key"]
	appID := strings.TrimSpace(s["tencent_sdk_app_id"])
	signName := strings.TrimSpace(s["tencent_sign_name"])
	templateID := strings.TrimSpace(s["tencent_template_id"])
	if secretID == "" || secretKey == "" || appID == "" || signName == "" || templateID == "" {
		return fmt.Errorf("腾讯云短信配置不完整")
	}
	payload, _ := json.Marshal(map[string]interface{}{
		"PhoneNumberSet":   []string{"+86" + phone},
		"SmsSdkAppId":      appID,
		"SignName":         signName,
		"TemplateId":       templateID,
		"TemplateParamSet": []string{code},
	})
	timestamp := time.Now().Unix()
	date := time.Unix(timestamp, 0).UTC().Format("2006-01-02")
	host := "sms.tencentcloudapi.com"
	hashedPayload := sha256Hex(payload)
	canonicalHeaders := "content-type:application/json; charset=utf-8\nhost:" + host + "\n"
	canonicalRequest := "POST\n/\n\n" + canonicalHeaders + "\ncontent-type;host\n" + hashedPayload
	stringToSign := fmt.Sprintf("TC3-HMAC-SHA256\n%d\n%s/sms/tc3_request\n%s", timestamp, date, sha256Hex([]byte(canonicalRequest)))
	secretDate := hmacSHA256([]byte("TC3"+secretKey), date)
	secretService := hmacSHA256(secretDate, "sms")
	secretSigning := hmacSHA256(secretService, "tc3_request")
	signature := hex.EncodeToString(hmacSHA256(secretSigning, stringToSign))
	authorization := fmt.Sprintf("TC3-HMAC-SHA256 Credential=%s/%s/sms/tc3_request, SignedHeaders=content-type;host, Signature=%s",
		secretID, date, signature)
	req, err := http.NewRequest(http.MethodPost, "https://"+host, bytes.NewReader(payload))
	if err != nil {
		return err
	}
	req.Header.Set("Authorization", authorization)
	req.Header.Set("Content-Type", "application/json; charset=utf-8")
	req.Header.Set("Host", host)
	req.Header.Set("X-TC-Action", "SendSms")
	req.Header.Set("X-TC-Version", "2021-01-11")
	req.Header.Set("X-TC-Timestamp", fmt.Sprintf("%d", timestamp))
	req.Header.Set("X-TC-Region", "ap-guangzhou")
	client := &http.Client{Timeout: 20 * time.Second}
	resp, err := client.Do(req)
	if err != nil {
		return fmt.Errorf("请求腾讯云短信失败：%v", err)
	}
	defer resp.Body.Close()
	raw, _ := io.ReadAll(io.LimitReader(resp.Body, 64*1024))
	var result struct {
		Response struct {
			Error *struct {
				Code    string `json:"Code"`
				Message string `json:"Message"`
			} `json:"Error"`
			SendStatusSet []struct {
				Code    string `json:"Code"`
				Message string `json:"Message"`
			} `json:"SendStatusSet"`
		} `json:"Response"`
	}
	_ = json.Unmarshal(raw, &result)
	if result.Response.Error != nil {
		return fmt.Errorf("腾讯云短信发送失败：%s", result.Response.Error.Message)
	}
	if len(result.Response.SendStatusSet) == 0 {
		return fmt.Errorf("腾讯云短信发送失败：%s", strings.TrimSpace(string(raw)))
	}
	status := result.Response.SendStatusSet[0]
	if status.Code != "Ok" {
		return fmt.Errorf("腾讯云短信发送失败：%s", status.Message)
	}
	return nil
}

func (a *App) sendSMS(phone, code string) error {
	provider := strings.ToLower(strings.TrimSpace(a.settingValue("sms_provider")))
	if provider == "tencent" {
		return a.sendTencentSMS(phone, code)
	}
	return a.sendAliyunSMS(phone, code)
}

func (a *App) AdminTestEmail(c *gin.Context) {
	var req struct {
		To string `json:"to"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	req.To = strings.TrimSpace(req.To)
	if req.To == "" {
		util.BadRequest(c, "请填写收件邮箱")
		return
	}
	if !a.settingEnabled("smtp_enabled") || a.settingValue("smtp_enabled") == "0" {
		util.BadRequest(c, "请先启用并保存邮箱配置")
		return
	}
	body := `<div style="font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',sans-serif;max-width:520px;margin:0 auto;padding:24px">
<h2 style="color:#4F46E5;margin:0 0 12px">邮件配置测试</h2>
<p style="color:#334155;line-height:1.7">这是一封来自 <b>` + a.settingValue("site_name") + `</b> 的测试邮件。</p>
<p style="color:#64748b;font-size:13px">收到此邮件说明 SMTP 配置已生效，可以用于发送验证码与通知。</p>
</div>`
	if err := a.sendMail(req.To, "MM 邮件配置测试", body); err != nil {
		util.Fail(c, http.StatusBadRequest, err.Error())
		return
	}
	util.OK(c, gin.H{"message": "测试邮件已发送", "to": req.To})
}

func (a *App) AdminTestSMS(c *gin.Context) {
	var req struct {
		Phone string `json:"phone"`
	}
	if err := c.ShouldBindJSON(&req); err != nil {
		util.BadRequest(c, "参数格式不正确")
		return
	}
	phone, err := normalizePhone(req.Phone)
	if err != nil {
		util.BadRequest(c, err.Error())
		return
	}
	if a.settingValue("sms_enabled") == "0" {
		util.BadRequest(c, "请先启用并保存短信配置")
		return
	}
	code := randomCode(6)
	if err := a.sendSMS(phone, code); err != nil {
		util.Fail(c, http.StatusBadRequest, err.Error())
		return
	}
	util.OK(c, gin.H{"message": "测试短信已发送", "phone": phone})
}
