package api

import (
	"encoding/json"
	"log"
	"sync"
	"time"

	"github.com/gin-gonic/gin"
	"github.com/zmvipcn/mm/server/internal/ws"
)

type pendingInvite struct {
	fromUID int
	callID  string
	convID  int64
	media   string
	payload json.RawMessage
	expires time.Time
}

type inviteStore struct {
	mu sync.Mutex
	m  map[int]pendingInvite
}

func (a *App) storePendingInvite(target, from int, signal ws.CallSignal, payload json.RawMessage) {
	a.invites.mu.Lock()
	if a.invites.m == nil {
		a.invites.m = make(map[int]pendingInvite)
	}
	a.invites.m[target] = pendingInvite{
		fromUID: from,
		callID:  signal.CallID,
		convID:  signal.ConversationID,
		media:   signal.Media,
		payload: payload,
		expires: time.Now().Add(65 * time.Second),
	}
	a.invites.mu.Unlock()
}

func (a *App) clearPendingInvite(uid int) {
	a.invites.mu.Lock()
	if a.invites.m != nil {
		delete(a.invites.m, uid)
	}
	a.invites.mu.Unlock()
}

func (a *App) takePendingInvite(uid int) (pendingInvite, bool) {
	a.invites.mu.Lock()
	defer a.invites.mu.Unlock()
	if a.invites.m == nil {
		return pendingInvite{}, false
	}
	item, ok := a.invites.m[uid]
	if !ok {
		return pendingInvite{}, false
	}
	delete(a.invites.m, uid)
	if time.Now().After(item.expires) {
		return pendingInvite{}, false
	}
	return item, true
}

func (a *App) deliverPendingInvite(uid int) {
	item, ok := a.takePendingInvite(uid)
	if !ok {
		return
	}
	payload := item.payload
	if len(payload) == 0 || !json.Valid(payload) {
		payload = json.RawMessage("{}")
	}
	log.Printf("call pending invite delivered uid=%d from=%d conv=%d call=%s", uid, item.fromUID, item.convID, item.callID)
	a.Hub.SendToUser(uid, ws.Event{Type: "call", Data: gin.H{
		"call_id":         item.callID,
		"conversation_id": item.convID,
		"from_uid":        item.fromUID,
		"action":          "invite",
		"media":           item.media,
		"payload":         payload,
	}})
}
