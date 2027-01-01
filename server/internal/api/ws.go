package api

import (
	"encoding/json"
	"log"
	"net/http"
	"strconv"
	"strings"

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
	a.Hub.OnConnect = func(uid int) {
		a.deliverPendingInvite(uid)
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
	a.Hub.OnCall = func(uid int, signal ws.CallSignal) {
		if signal.TargetUID == uid {
			return
		}
		switch signal.Action {
		case "invite", "accept", "offer", "answer", "ice", "reject", "busy", "hangup", "cancel", "end", "diag":
		default:
			return
		}
		if signal.Media != "" && signal.Media != "audio" && signal.Media != "video" {
			return
		}
		if signal.Action == "diag" {
			log.Printf("call diag from=%d target=%d conv=%d payload=%s", uid, signal.TargetUID, signal.ConversationID, string(signal.Payload))
			return
		}
		member, _, err := a.isConversationMember(signal.ConversationID, uid)
		if err != nil || !member {
			return
		}
		targetMember, _, err := a.isConversationMember(signal.ConversationID, signal.TargetUID)
		if err != nil || !targetMember {
			return
		}
		payload := json.RawMessage(signal.Payload)
		if len(payload) == 0 || !json.Valid(payload) {
			payload = json.RawMessage("{}")
		}
		online := a.Hub.IsOnline(signal.TargetUID)
		log.Printf("call signal from=%d target=%d conv=%d action=%s media=%s online=%v",
			uid, signal.TargetUID, signal.ConversationID, signal.Action, signal.Media, online)
		if signal.Action == "ice" {
			log.Printf("call ice from=%d target=%d payload=%s", uid, signal.TargetUID, string(payload))
		}
		if signal.Action == "offer" || signal.Action == "answer" {
			log.Printf("call sdp from=%d target=%d action=%s payload=%s", uid, signal.TargetUID, signal.Action, string(payload))
		}
		if !online {
			if signal.Action == "hangup" || signal.Action == "cancel" || signal.Action == "end" {
				a.clearPendingInvite(signal.TargetUID)
			}
			if signal.Action == "invite" {
				a.storePendingInvite(signal.TargetUID, uid, signal, payload)
				var meta struct {
					FromName   string `json:"from_name"`
					FromAvatar string `json:"from_avatar"`
				}
				_ = json.Unmarshal(payload, &meta)
				fromName := strings.TrimSpace(meta.FromName)
				if fromName == "" {
					fromName = "MM 用户"
				}
				title := "语音通话邀请"
				if signal.Media == "video" {
					title = "视频通话邀请"
				}
				body := fromName + " 正在呼叫你，点击接听"
				data := map[string]string{
					"type":            "call_invite",
					"call_id":         signal.CallID,
					"conversation_id": strconv.FormatInt(signal.ConversationID, 10),
					"media":           signal.Media,
					"from_uid":        strconv.Itoa(uid),
					"from_name":       fromName,
					"from_avatar":     meta.FromAvatar,
					"title":           title,
					"body":            body,
				}
				go a.nativeCallPushToUser(signal.TargetUID, title, body, data)
				if a.Hub.IsOnline(signal.TargetUID) {
					a.deliverPendingInvite(signal.TargetUID)
				}
				a.Hub.SendToUser(uid, ws.Event{Type: "call", Data: gin.H{
					"call_id":         signal.CallID,
					"conversation_id": signal.ConversationID,
					"from_uid":        signal.TargetUID,
					"action":          "ringing",
					"media":           signal.Media,
					"payload":         json.RawMessage("{}"),
				}})
			}
			return
		}
		if signal.Action == "invite" {
			a.Hub.SendToUser(uid, ws.Event{Type: "call", Data: gin.H{
				"call_id":         signal.CallID,
				"conversation_id": signal.ConversationID,
				"from_uid":        signal.TargetUID,
				"action":          "ringing",
				"media":           signal.Media,
				"payload":         json.RawMessage("{}"),
			}})
		}
		a.Hub.SendToUser(signal.TargetUID, ws.Event{Type: "call", Data: gin.H{
			"call_id":         signal.CallID,
			"conversation_id": signal.ConversationID,
			"from_uid":        uid,
			"action":          signal.Action,
			"media":           signal.Media,
			"payload":         payload,
		}})
	}
	client := ws.NewClient(a.Hub, claims.UID, conn)
	go client.Run()
}
