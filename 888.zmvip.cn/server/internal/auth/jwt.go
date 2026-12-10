package auth

import (
	"crypto/hmac"
	"crypto/sha256"
	"encoding/base64"
	"encoding/json"
	"errors"
	"strings"
	"time"
)

type Claims struct {
	UID int64 `json:"uid"`
	Exp int64 `json:"exp"`
	Iat int64 `json:"iat"`
}

func Issue(secret string, uid int64, hours int) (string, error) {
	if strings.TrimSpace(secret) == "" {
		return "", errors.New("JWT_SECRET 未配置")
	}
	if hours <= 0 {
		hours = 168
	}
	now := time.Now()
	claims := Claims{UID: uid, Iat: now.Unix(), Exp: now.Add(time.Duration(hours) * time.Hour).Unix()}
	header := map[string]string{"alg": "HS256", "typ": "JWT"}
	rawHeader, _ := json.Marshal(header)
	rawClaims, _ := json.Marshal(claims)
	unsigned := b64(rawHeader) + "." + b64(rawClaims)
	return unsigned + "." + sign(secret, unsigned), nil
}

func Parse(secret, token string) (Claims, error) {
	var claims Claims
	parts := strings.Split(token, ".")
	if len(parts) != 3 {
		return claims, errors.New("登录状态无效")
	}
	unsigned := parts[0] + "." + parts[1]
	expected := sign(secret, unsigned)
	if !hmac.Equal([]byte(expected), []byte(parts[2])) {
		return claims, errors.New("登录状态无效")
	}
	raw, err := base64.RawURLEncoding.DecodeString(parts[1])
	if err != nil {
		return claims, errors.New("登录状态无效")
	}
	if err := json.Unmarshal(raw, &claims); err != nil {
		return claims, errors.New("登录状态无效")
	}
	if claims.UID <= 0 || claims.Exp < time.Now().Unix() {
		return claims, errors.New("登录已过期")
	}
	return claims, nil
}

func b64(raw []byte) string {
	return base64.RawURLEncoding.EncodeToString(raw)
}

func sign(secret, data string) string {
	mac := hmac.New(sha256.New, []byte(secret))
	mac.Write([]byte(data))
	return b64(mac.Sum(nil))
}
