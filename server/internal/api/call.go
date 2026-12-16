package api

import (
	"crypto/hmac"
	"crypto/sha256"
	"encoding/base64"
	"fmt"
	"strconv"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/util"
)

func localCallKey(secret string, a, b int) string {
	if a > b {
		a, b = b, a
	}
	mac := hmac.New(sha256.New, []byte(secret))
	fmt.Fprintf(mac, "mm-local-call:v1:%d:%d", a, b)
	return base64.StdEncoding.EncodeToString(mac.Sum(nil))
}

func (a *App) LocalCallKey(c *gin.Context) {
	peerUID, _ := strconv.Atoi(c.Query("peer_uid"))
	uid := currentUID(c)
	if peerUID <= 0 || peerUID == uid {
		util.BadRequest(c, "请选择通话对象")
		return
	}
	var friend int
	_ = a.DB.QueryRow("SELECT COUNT(*) FROM friendships WHERE user_uid = ? AND friend_uid = ?", uid, peerUID).Scan(&friend)
	if friend == 0 {
		util.Fail(c, 403, "仅好友之间可以建立本地通话")
		return
	}
	util.OK(c, gin.H{"key": localCallKey(a.Cfg.JWTSecret, uid, peerUID)})
}

func (a *App) LocalCallKeys(c *gin.Context) {
	uid := currentUID(c)
	friends, err := a.listFriends(uid)
	if err != nil {
		util.ServerError(c, "读取本地通话密钥失败")
		return
	}
	keys := make(map[string]string, len(friends))
	for _, friend := range friends {
		keys[strconv.Itoa(friend.UID)] = localCallKey(a.Cfg.JWTSecret, uid, friend.UID)
	}
	util.OK(c, keys)
}
