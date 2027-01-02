package api

import (
	"bytes"
	"encoding/json"
	"fmt"
	"io"
	"log"
	"net/http"
	"net/url"
	"strconv"
	"strings"
	"sync"
	"time"
)

type huaweiTokenState struct {
	mu          sync.Mutex
	clientID    string
	accessToken string
	expiresAt   time.Time
}

var huaweiTokenCache = &huaweiTokenState{}

func (a *App) nativePushToUsers(uids []int, title, body string, data map[string]string) {
	s := a.settingsMap()
	if strings.TrimSpace(s["push_enabled"]) != "1" || strings.TrimSpace(s["push_huawei_enabled"]) != "1" {
		return
	}
	targets := make([]int, 0, len(uids))
	for _, uid := range uids {
		if uid <= 0 {
			continue
		}
		targets = append(targets, uid)
	}
	if len(targets) == 0 {
		return
	}
	tokens := a.deviceTokensForUsers(targets)
	if len(tokens) == 0 {
		return
	}
	if err := a.sendHuaweiPush(tokens, title, body, data); err != nil {
		log.Printf("[huawei-push] users=%v err=%v", targets, err)
	}
}

func (a *App) deviceTokensForUsers(uids []int) []string {
	seen := make(map[int]bool, len(uids))
	uniq := make([]int, 0, len(uids))
	for _, uid := range uids {
		if uid <= 0 || seen[uid] {
			continue
		}
		seen[uid] = true
		uniq = append(uniq, uid)
	}
	if len(uniq) == 0 {
		return nil
	}
	placeholders := strings.TrimSuffix(strings.Repeat("?,", len(uniq)), ",")
	args := make([]any, 0, len(uniq))
	for _, uid := range uniq {
		args = append(args, uid)
	}
	rows, err := a.DB.Query("SELECT token FROM device_tokens WHERE platform IN ('android','harmony') AND user_uid IN ("+placeholders+")", args...)
	if err != nil {
		return nil
	}
	defer rows.Close()
	out := make([]string, 0)
	for rows.Next() {
		var token string
		if err := rows.Scan(&token); err == nil {
			token = strings.TrimSpace(token)
			if token != "" {
				out = append(out, token)
			}
		}
	}
	return out
}

func (a *App) huaweiCredentials() (clientID, clientSecret string) {
	s := a.settingsMap()
	clientID = strings.TrimSpace(s["push_huawei_client_id"])
	clientSecret = strings.TrimSpace(s["push_huawei_client_secret"])
	if clientID == "" {
		clientID = strings.TrimSpace(s["push_huawei_app_id"])
	}
	if clientSecret == "" {
		clientSecret = strings.TrimSpace(s["push_huawei_app_secret"])
	}
	return clientID, clientSecret
}

func (a *App) huaweiAccessToken(force bool) (string, string, error) {
	clientID, clientSecret := a.huaweiCredentials()
	if clientID == "" || clientSecret == "" {
		return "", "", fmt.Errorf("华为推送凭据未配置")
	}
	huaweiTokenCache.mu.Lock()
	defer huaweiTokenCache.mu.Unlock()
	if !force && huaweiTokenCache.accessToken != "" && huaweiTokenCache.clientID == clientID &&
		time.Now().Before(huaweiTokenCache.expiresAt.Add(-60*time.Second)) {
		return huaweiTokenCache.accessToken, clientID, nil
	}
	form := url.Values{}
	form.Set("grant_type", "client_credentials")
	form.Set("client_id", clientID)
	form.Set("client_secret", clientSecret)
	client := &http.Client{Timeout: 15 * time.Second}
	resp, err := client.PostForm("https://oauth-login.cloud.huawei.com/oauth2/v3/token", form)
	if err != nil {
		return "", clientID, fmt.Errorf("获取华为访问令牌失败：%v", err)
	}
	defer resp.Body.Close()
	raw, _ := io.ReadAll(io.LimitReader(resp.Body, 16*1024))
	var result struct {
		AccessToken string `json:"access_token"`
		ExpiresIn   int    `json:"expires_in"`
	}
	_ = json.Unmarshal(raw, &result)
	if result.AccessToken == "" {
		return "", clientID, fmt.Errorf("获取华为访问令牌失败：%s", strings.TrimSpace(string(raw)))
	}
	if result.ExpiresIn <= 0 {
		result.ExpiresIn = 3600
	}
	huaweiTokenCache.accessToken = result.AccessToken
	huaweiTokenCache.expiresAt = time.Now().Add(time.Duration(result.ExpiresIn) * time.Second)
	huaweiTokenCache.clientID = clientID
	return result.AccessToken, clientID, nil
}

func (a *App) sendHuaweiPush(tokens []string, title, body string, data map[string]string) error {
	if len(tokens) == 0 {
		return nil
	}
	title = strings.TrimSpace(title)
	body = strings.TrimSpace(body)
	if title == "" {
		title = "MM"
	}
	if body == "" {
		body = "你有一条新消息"
	}
	const batchSize = 1000
	var lastErr error
	for start := 0; start < len(tokens); start += batchSize {
		end := start + batchSize
		if end > len(tokens) {
			end = len(tokens)
		}
		if err := a.sendHuaweiPushBatch(tokens[start:end], title, body, data); err != nil {
			lastErr = err
		}
	}
	return lastErr
}

func huaweiClickAction(data map[string]string) map[string]any {
	conv := strings.TrimSpace(data["conversation_id"])
	if conv == "" {
		return map[string]any{"type": 3}
	}
	uri := "intent://open?conversation_id=" + url.QueryEscape(conv) +
		"#Intent;scheme=mm;package=cn.zmvip.mm;end"
	return map[string]any{"type": 1, "intent": uri}
}

func huaweiNotifyID(data map[string]string) int {
	raw := strings.TrimSpace(data["conversation_id"])
	if raw == "" {
		return 0
	}
	id, err := strconv.ParseInt(raw, 10, 64)
	if err != nil || id <= 0 || id > 2147483647 {
		return 0
	}
	return int(id)
}

func (a *App) sendHuaweiPushBatch(tokens []string, title, body string, data map[string]string) error {
	click := huaweiClickAction(data)
	androidNotification := map[string]any{
		"title":                   title,
		"body":                    body,
		"foreground_show":         false,
		"channel_id":              "mm_messages",
		"click_action":            click,
		"badge":                   map[string]any{"add_num": 1, "class": "cn.zmvip.mm.MainActivity"},
		"default_sound":           true,
		"default_vibrate_timings": true,
		"use_default_vibrate":     true,
		"use_default_light":       true,
	}
	if id := huaweiNotifyID(data); id > 0 {
		androidNotification["notify_id"] = id
	}
	message := map[string]any{
		"notification": map[string]any{
			"title":        title,
			"body":         body,
			"click_action": click,
		},
		"android": map[string]any{
			"collapse_key": -1,
			"urgency":      "HIGH",
			"category":     "IM",
			"ttl":          "86400s",
			"notification": androidNotification,
		},
		"token": tokens,
	}
	if len(data) > 0 {
		encoded, _ := json.Marshal(data)
		message["data"] = string(encoded)
	}
	return a.postHuaweiMessage(message, len(tokens))
}

func (a *App) nativeCallPushToUser(uid int, title, body string, data map[string]string) {
	s := a.settingsMap()
	if strings.TrimSpace(s["push_enabled"]) != "1" || strings.TrimSpace(s["push_huawei_enabled"]) != "1" {
		return
	}
	if uid <= 0 {
		return
	}
	tokens := a.deviceTokensForUsers([]int{uid})
	if len(tokens) == 0 {
		return
	}
	if err := a.sendHuaweiCallPush(tokens, title, body, data); err != nil {
		log.Printf("[huawei-push] call uid=%d err=%v", uid, err)
	}
}

func (a *App) sendHuaweiCallPush(tokens []string, title, body string, data map[string]string) error {
	click := huaweiClickAction(data)
	encoded, _ := json.Marshal(data)

	// 数据消息：应用在后台时由 HmsMessageService 接收，本地发全屏来电通知并响铃。
	dataMessage := map[string]any{
		"android": map[string]any{
			"collapse_key": -1,
			"urgency":      "HIGH",
			"category":     "VOIP",
			"ttl":          "60s",
		},
		"token": tokens,
	}
	if len(data) > 0 {
		dataMessage["data"] = string(encoded)
	}
	dataErr := a.postHuaweiMessage(dataMessage, len(tokens))
	if dataErr != nil {
		log.Printf("[huawei-push] call data uid-tokens=%d err=%v", len(tokens), dataErr)
	}

	// 通知消息兜底：应用进程不在时由华为展示通知，避免完全错过来电。
	notification := map[string]any{
		"title":                   title,
		"body":                    body,
		"foreground_show":         false,
		"channel_id":              "mm_calls_push_v2",
		"click_action":            click,
		"notify_id":               2000002,
		"visibility":              "PUBLIC",
		"importance":              "HIGH",
		"default_sound":           true,
		"default_vibrate_timings": true,
		"use_default_vibrate":     true,
		"use_default_light":       true,
	}
	message := map[string]any{
		"notification": map[string]any{
			"title":        title,
			"body":         body,
			"click_action": click,
		},
		"android": map[string]any{
			"collapse_key": -1,
			"urgency":      "HIGH",
			"category":     "VOIP",
			"ttl":          "60s",
			"notification": notification,
		},
		"token": tokens,
	}
	if len(data) > 0 {
		message["data"] = string(encoded)
	}
	return a.postHuaweiMessage(message, len(tokens))
}

func (a *App) postHuaweiMessage(message map[string]any, tokenCount int) error {
	accessToken, clientID, err := a.huaweiAccessToken(false)
	if err != nil {
		return err
	}
	payload := map[string]any{"validate_only": false, "message": message}
	raw, _ := json.Marshal(payload)
	endpoint := "https://push-api.cloud.huawei.com/v1/" + url.PathEscape(clientID) + "/messages:send"
	req, err := http.NewRequest(http.MethodPost, endpoint, bytes.NewReader(raw))
	if err != nil {
		return err
	}
	req.Header.Set("Authorization", "Bearer "+accessToken)
	req.Header.Set("Content-Type", "application/json; charset=UTF-8")
	client := &http.Client{Timeout: 20 * time.Second}
	resp, err := client.Do(req)
	if err != nil {
		return fmt.Errorf("华为推送请求失败：%v", err)
	}
	defer resp.Body.Close()
	respRaw, _ := io.ReadAll(io.LimitReader(resp.Body, 16*1024))
	var result struct {
		Code      string `json:"code"`
		Msg       string `json:"msg"`
		RequestID string `json:"requestId"`
	}
	_ = json.Unmarshal(respRaw, &result)
	if resp.StatusCode == http.StatusUnauthorized || resp.StatusCode == http.StatusForbidden {
		_, _, _ = a.huaweiAccessToken(true)
	}
	if resp.StatusCode >= 300 || (result.Code != "" && result.Code != "80000000") {
		log.Printf("[huawei-push] failed http=%d code=%s msg=%s tokens=%d", resp.StatusCode, result.Code, result.Msg, tokenCount)
		return fmt.Errorf("华为推送失败：%s %s", result.Code, result.Msg)
	}
	return nil
}

func pushMessagePreview(msgType, content string) string {
	text := content
	switch msgType {
	case "image":
		text = "[图片]"
	case "video":
		text = "[视频]"
	case "audio":
		text = "[语音]"
	case "file":
		text = "[文件]"
	case "sticker":
		text = "[表情]"
	}
	text = strings.TrimSpace(text)
	runes := []rune(text)
	if len(runes) > 120 {
		text = string(runes[:120]) + "…"
	}
	return text
}
