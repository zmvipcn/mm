package model

import (
	"database/sql"
	"encoding/json"
	"time"
)

type User struct {
	ID          int64        `json:"id"`
	UID         int          `json:"uid"`
	Username    string       `json:"username"`
	Nickname    string       `json:"nickname"`
	Avatar      string       `json:"avatar"`
	Bio         string       `json:"bio"`
	RealName    string       `json:"-"`
	Phone       string       `json:"-"`
	Email       string       `json:"-"`
	Signature   string       `json:"-"`
	Role        string       `json:"role"`
	UserGroup   string       `json:"user_group"`
	Status      int          `json:"status"`
	CreatedAt   time.Time    `json:"created_at"`
	LastSeenAt  sql.NullTime `json:"-"`
	LastSeenTxt string       `json:"last_seen_at,omitempty"`
	Permissions []string     `json:"permissions,omitempty"`
	IsSuper     bool         `json:"is_super,omitempty"`
}

type ContactUser struct {
	UID       int    `json:"uid"`
	Username  string `json:"username"`
	Nickname  string `json:"nickname"`
	Avatar    string `json:"avatar"`
	Bio       string `json:"bio"`
	Role      string `json:"role"`
	UserGroup string `json:"user_group"`
	Online    bool   `json:"online"`
	Remark    string `json:"remark,omitempty"`
}

type FriendRequest struct {
	ID        int64     `json:"id"`
	FromUID   int       `json:"from_uid"`
	ToUID     int       `json:"to_uid"`
	Message   string    `json:"message"`
	Status    string    `json:"status"`
	CreatedAt time.Time `json:"created_at"`
	FromUser  *User     `json:"from_user,omitempty"`
	ToUser    *User     `json:"to_user,omitempty"`
}

type Conversation struct {
	ID                int64                `json:"id"`
	Type              string               `json:"type"`
	Name              string               `json:"name"`
	Avatar            string               `json:"avatar"`
	OwnerUID          int                  `json:"owner_uid"`
	Announcement      string               `json:"announcement"`
	SubscriptionID    int64                `json:"subscription_id,omitempty"`
	Subscription      *SubscriptionAccount `json:"subscription,omitempty"`
	CreatedAt         time.Time            `json:"created_at"`
	UpdatedAt         time.Time            `json:"updated_at"`
	MemberCount       int                  `json:"member_count"`
	UnreadCount       int                  `json:"unread_count"`
	LastMessage       *Message             `json:"last_message,omitempty"`
	Members           []ContactUser        `json:"members,omitempty"`
	Peer              *ContactUser         `json:"peer,omitempty"`
	MyRole            string               `json:"my_role,omitempty"`
	LastReadMessageID int64                `json:"last_read_message_id"`
}

type SubscriptionAccount struct {
	ID             int64                `json:"id"`
	Name           string               `json:"name"`
	Avatar         string               `json:"avatar"`
	AvatarText     string               `json:"avatar_text"`
	Description    string               `json:"description"`
	Type           string               `json:"type"`
	Status         int                  `json:"status"`
	Sort           int                  `json:"sort"`
	CreatedBy      int                  `json:"created_by"`
	CreatedAt      time.Time            `json:"created_at"`
	UpdatedAt      time.Time            `json:"updated_at"`
	UserCount      int                  `json:"user_count"`
	ModuleCount    int                  `json:"module_count"`
	Menus          json.RawMessage      `json:"menus"`
	Modules        []SubscriptionModule `json:"modules,omitempty"`
	ConversationID int64                `json:"conversation_id,omitempty"`
}

type SubscriptionModule struct {
	ID        int64           `json:"id"`
	AccountID int64           `json:"account_id"`
	Type      string          `json:"type"`
	Title     string          `json:"title"`
	Content   string          `json:"content"`
	Image     string          `json:"image"`
	Link      string          `json:"link"`
	Items     json.RawMessage `json:"items,omitempty"`
	Sort      int             `json:"sort"`
	Enabled   int             `json:"enabled"`
	CreatedAt time.Time       `json:"created_at"`
	UpdatedAt time.Time       `json:"updated_at"`
}

type Message struct {
	ID             int64           `json:"id"`
	ConversationID int64           `json:"conversation_id"`
	SenderUID      int             `json:"sender_uid"`
	SenderName     string          `json:"sender_name,omitempty"`
	SenderAvatar   string          `json:"sender_avatar,omitempty"`
	Type           string          `json:"type"`
	Content        string          `json:"content"`
	Extra          json.RawMessage `json:"extra,omitempty"`
	CreatedAt      time.Time       `json:"created_at"`
}

type WalletTransaction struct {
	ID               int64     `json:"id"`
	TradeNo          string    `json:"trade_no"`
	UID              int       `json:"uid"`
	Type             string    `json:"type"`
	Amount           int64     `json:"amount"`
	BalanceAfter     int64     `json:"balance_after"`
	CounterpartyUID  int       `json:"counterparty_uid"`
	CounterpartyName string    `json:"counterparty_name,omitempty"`
	Remark           string    `json:"remark"`
	CreatedAt        time.Time `json:"created_at"`
}

type APIKey struct {
	ID         int64     `json:"id"`
	Name       string    `json:"name"`
	KeyPrefix  string    `json:"key_prefix"`
	Scopes     string    `json:"scopes"`
	Domains    string    `json:"domains"`
	Status     int       `json:"status"`
	Remark     string    `json:"remark"`
	LastUsedAt string    `json:"last_used_at,omitempty"`
	CreatedBy  int       `json:"created_by"`
	CreatedAt  time.Time `json:"created_at"`
	UpdatedAt  time.Time `json:"updated_at"`
}

type DeviceToken struct {
	UID      int    `json:"uid"`
	Platform string `json:"platform"`
	Token    string `json:"token"`
}
