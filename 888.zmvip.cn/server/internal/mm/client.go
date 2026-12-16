package mm

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"strings"
	"time"
)

type Client struct {
	baseURL string
	apiKey  string
	origin  string
	http    *http.Client
}

type User struct {
	UID       int64  `json:"uid"`
	Username  string `json:"username"`
	Nickname  string `json:"nickname"`
	Avatar    string `json:"avatar"`
	Bio       string `json:"bio"`
	RealName  string `json:"real_name"`
	Phone     string `json:"phone"`
	Email     string `json:"email"`
	Signature string `json:"signature"`
	Role      string `json:"role"`
	UserGroup string `json:"user_group"`
	Status    int    `json:"status"`
	CreatedAt string `json:"created_at"`
}

type Friend struct {
	UID       int64  `json:"uid"`
	Username  string `json:"username"`
	Nickname  string `json:"nickname"`
	Avatar    string `json:"avatar"`
	Remark    string `json:"remark"`
	Role      string `json:"role"`
	UserGroup string `json:"user_group"`
}

type LoginResult struct {
	Token     string `json:"token"`
	ExpiresAt string `json:"expires_at"`
	User      User   `json:"user"`
}

func New(baseURL, apiKey, origin string) *Client {
	return &Client{
		baseURL: strings.TrimRight(baseURL, "/"),
		apiKey:  apiKey,
		origin:  origin,
		http:    &http.Client{Timeout: 12 * time.Second},
	}
}

func (c *Client) Login(ctx context.Context, account, password string) (LoginResult, error) {
	var out LoginResult
	err := c.do(ctx, http.MethodPost, "/api/open/login", map[string]any{
		"account":  account,
		"password": password,
	}, &out)
	return out, err
}

func (c *Client) VerifyTradePassword(ctx context.Context, uid int64, password string) error {
	return c.do(ctx, http.MethodPost, fmt.Sprintf("/api/open/users/%d/trade-password/verify", uid), map[string]any{
		"password": password,
	}, nil)
}

func (c *Client) User(ctx context.Context, uid int64) (User, error) {
	var out User
	err := c.do(ctx, http.MethodGet, fmt.Sprintf("/api/open/users/%d", uid), nil, &out)
	return out, err
}

func (c *Client) Friends(ctx context.Context, uid int64) ([]Friend, error) {
	var out []Friend
	err := c.do(ctx, http.MethodGet, fmt.Sprintf("/api/open/users/%d/friends", uid), nil, &out)
	return out, err
}

func (c *Client) SystemPush(ctx context.Context, slug string, payload map[string]any) error {
	return c.do(ctx, http.MethodPost, "/api/open/system-push/"+slug, payload, nil)
}

func (c *Client) do(ctx context.Context, method, path string, body any, out any) error {
	var reader io.Reader
	if body != nil {
		raw, err := json.Marshal(body)
		if err != nil {
			return err
		}
		reader = bytes.NewReader(raw)
	}
	req, err := http.NewRequestWithContext(ctx, method, c.baseURL+path, reader)
	if err != nil {
		return err
	}
	req.Header.Set("Accept", "application/json")
	req.Header.Set("X-Api-Key", c.apiKey)
	req.Header.Set("Origin", c.origin)
	if body != nil {
		req.Header.Set("Content-Type", "application/json")
	}
	resp, err := c.http.Do(req)
	if err != nil {
		return fmt.Errorf("请求 MM 失败: %w", err)
	}
	defer resp.Body.Close()
	raw, err := io.ReadAll(io.LimitReader(resp.Body, 4<<20))
	if err != nil {
		return err
	}
	var env struct {
		Code    int             `json:"code"`
		Message string          `json:"message"`
		Data    json.RawMessage `json:"data"`
	}
	if err := json.Unmarshal(raw, &env); err != nil {
		return fmt.Errorf("MM 返回格式异常")
	}
	if env.Code != 0 {
		if env.Message == "" {
			env.Message = "MM 请求失败"
		}
		return fmt.Errorf("%s", env.Message)
	}
	if out == nil {
		return nil
	}
	if len(env.Data) == 0 || string(env.Data) == "null" {
		return fmt.Errorf("MM 返回数据为空")
	}
	return json.Unmarshal(env.Data, out)
}
