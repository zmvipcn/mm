package api

import (
	"net/http"

	"github.com/gin-gonic/gin"
	"github.com/gorilla/websocket"
	"github.com/zmvipcn/mm/server/internal/util"
	"github.com/zmvipcn/mm/server/internal/ws"
)

var upgrader = websocket.Upgrader{
	ReadBufferSize:  4096,
	WriteBufferSize: 4096,
	CheckOrigin:     func(r *http.Request) bool { return true },
}

func (a *App) ServeWS(c *gin.Context) {
	token := c.Query("token")
	if token == "" {
		token = bearerToken(c)
	}
	claims, err := util.ParseToken(a.Cfg.JWTSecret, token)
	if err != nil {
		util.Unauthorized(c, "登录状态已失效")
		return
	}
	if a.Cache.IsTokenBlacklisted(c.Request.Context(), claims.ID) {
		util.Unauthorized(c, "登录状态已退出")
		return
	}
	var status int
	if err := a.DB.QueryRow("SELECT status FROM users WHERE uid = ?", claims.UID).Scan(&status); err != nil || status != 1 {
		util.Forbidden(c, "账号不可用")
		return
	}

	conn, err := upgrader.Upgrade(c.Writer, c.Request, nil)
	if err != nil {
		return
	}
	a.Hub.OnTyping = func(uid int, conversationID int64) {
		member, _, err := a.isConversationMember(conversationID, uid)
		if err != nil || !member {
			return
		}
		ids, err := a.conversationMemberIDs(conversationID)
		if err != nil {
			return
		}
		targets := make([]int, 0, len(ids))
		for _, id := range ids {
			if id != uid {
				targets = append(targets, id)
			}
		}
		a.Hub.SendToUsers(targets, ws.Event{Type: "typing", Data: gin.H{
			"conversation_id": conversationID,
			"user_uid":        uid,
		}})
	}
	client := ws.NewClient(a.Hub, claims.UID, conn)
	go client.Run()
}
