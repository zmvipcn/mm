package ws

import (
	"context"
	"encoding/json"
	"log"
	"sync"
	"time"

	"github.com/gorilla/websocket"
	"github.com/zmvipcn/mm/server/internal/cache"
)

type Event struct {
	Type string      `json:"type"`
	Data interface{} `json:"data,omitempty"`
}

type CallSignal struct {
	CallID         string
	ConversationID int64
	TargetUID      int
	Action         string
	Media          string
	Payload        json.RawMessage
}

type Hub struct {
	mu        sync.RWMutex
	clients   map[int]map[*Client]bool
	Cache     *cache.Cache
	OnTyping  func(uid int, conversationID int64)
	OnCall    func(uid int, signal CallSignal)
	OnConnect func(uid int)
}

func NewHub(c *cache.Cache) *Hub {
	return &Hub{clients: make(map[int]map[*Client]bool), Cache: c}
}

func (h *Hub) Add(c *Client) {
	h.mu.Lock()
	if h.clients[c.UID] == nil {
		h.clients[c.UID] = make(map[*Client]bool)
	}
	h.clients[c.UID][c] = true
	count := len(h.clients[c.UID])
	h.mu.Unlock()
	log.Printf("ws add uid=%d clients=%d", c.UID, count)
	h.Cache.SetOnline(context.Background(), c.UID)
	if h.OnConnect != nil {
		h.OnConnect(c.UID)
	}
}

func (h *Hub) Remove(c *Client) bool {
	h.mu.Lock()
	online := false
	remaining := 0
	if set, ok := h.clients[c.UID]; ok {
		delete(set, c)
		remaining = len(set)
		if remaining > 0 {
			online = true
		} else {
			delete(h.clients, c.UID)
		}
	}
	h.mu.Unlock()
	log.Printf("ws remove uid=%d remaining=%d", c.UID, remaining)
	if !online {
		h.Cache.SetOffline(context.Background(), c.UID)
	}
	return online
}

func (h *Hub) IsOnline(uid int) bool {
	h.mu.RLock()
	defer h.mu.RUnlock()
	return len(h.clients[uid]) > 0
}

func (h *Hub) SendToUser(uid int, event Event) {
	raw, err := json.Marshal(event)
	if err != nil {
		return
	}
	h.mu.Lock()
	defer h.mu.Unlock()
	for c := range h.clients[uid] {
		select {
		case c.Send <- raw:
		default:
			close(c.Send)
			delete(h.clients[uid], c)
		}
	}
}

func (h *Hub) SendToUsers(uids []int, event Event) {
	seen := make(map[int]bool, len(uids))
	for _, uid := range uids {
		if seen[uid] {
			continue
		}
		seen[uid] = true
		h.SendToUser(uid, event)
	}
}

type Client struct {
	UID  int
	Conn *websocket.Conn
	Send chan []byte
	Hub  *Hub
}

func NewClient(hub *Hub, uid int, conn *websocket.Conn) *Client {
	return &Client{UID: uid, Conn: conn, Send: make(chan []byte, 64), Hub: hub}
}

func (c *Client) Run() {
	c.Hub.Add(c)
	go c.writePump()
	c.readPump()
}

func (c *Client) readPump() {
	defer func() {
		c.Hub.Remove(c)
		c.Conn.Close()
	}()
	c.Conn.SetReadLimit(64 << 10)
	_ = c.Conn.SetReadDeadline(time.Now().Add(90 * time.Second))
	c.Conn.SetPongHandler(func(string) error {
		_ = c.Conn.SetReadDeadline(time.Now().Add(90 * time.Second))
		return nil
	})
	for {
		_, raw, err := c.Conn.ReadMessage()
		if err != nil {
			return
		}
		var msg struct {
			Type           string          `json:"type"`
			ConversationID int64           `json:"conversation_id"`
			CallID         string          `json:"call_id"`
			TargetUID      int             `json:"target_uid"`
			Action         string          `json:"action"`
			Media          string          `json:"media"`
			Payload        json.RawMessage `json:"payload"`
		}
		if err := json.Unmarshal(raw, &msg); err != nil {
			continue
		}
		switch msg.Type {
		case "ping":
			c.Hub.Cache.SetOnline(context.Background(), c.UID)
			c.trySend(Event{Type: "pong"})
		case "typing":
			if c.Hub.OnTyping != nil && msg.ConversationID > 0 {
				c.Hub.OnTyping(c.UID, msg.ConversationID)
			}
		case "call":
			if c.Hub.OnCall != nil && msg.TargetUID > 0 && msg.ConversationID > 0 && msg.CallID != "" {
				c.Hub.OnCall(c.UID, CallSignal{
					CallID:         msg.CallID,
					ConversationID: msg.ConversationID,
					TargetUID:      msg.TargetUID,
					Action:         msg.Action,
					Media:          msg.Media,
					Payload:        msg.Payload,
				})
			}
		}
	}
}

func (c *Client) writePump() {
	ticker := time.NewTicker(30 * time.Second)
	defer func() {
		ticker.Stop()
		c.Conn.Close()
	}()
	ready, _ := json.Marshal(Event{Type: "ready", Data: map[string]int{"uid": c.UID}})
	c.Conn.WriteMessage(websocket.TextMessage, ready)
	for {
		select {
		case raw, ok := <-c.Send:
			_ = c.Conn.SetWriteDeadline(time.Now().Add(10 * time.Second))
			if !ok {
				_ = c.Conn.WriteMessage(websocket.CloseMessage, []byte{})
				return
			}
			if err := c.Conn.WriteMessage(websocket.TextMessage, raw); err != nil {
				return
			}
		case <-ticker.C:
			_ = c.Conn.SetWriteDeadline(time.Now().Add(10 * time.Second))
			if err := c.Conn.WriteMessage(websocket.PingMessage, nil); err != nil {
				log.Printf("ws ping uid=%d failed: %v", c.UID, err)
				return
			}
		}
	}
}

func (c *Client) trySend(event Event) {
	raw, err := json.Marshal(event)
	if err != nil {
		return
	}
	select {
	case c.Send <- raw:
	default:
	}
}
