package cache

import (
	"context"
	"time"

	"github.com/redis/go-redis/v9"
	"github.com/zmvipcn/mm/server/internal/config"
)

type Cache struct {
	Client *redis.Client
}

func New(cfg *config.Config) (*Cache, error) {
	client := redis.NewClient(&redis.Options{
		Addr:     cfg.RedisAddr,
		Password: cfg.RedisPassword,
		DB:       cfg.RedisDB,
	})
	if err := client.Ping(context.Background()).Err(); err != nil {
		return nil, err
	}
	return &Cache{Client: client}, nil
}

func (c *Cache) SetOnline(ctx context.Context, uid int) {
	c.Client.Set(ctx, presenceKey(uid), "1", 90*time.Second)
}

func (c *Cache) SetOffline(ctx context.Context, uid int) {
	c.Client.Del(ctx, presenceKey(uid))
}

func (c *Cache) IsOnline(ctx context.Context, uid int) bool {
	n, err := c.Client.Exists(ctx, presenceKey(uid)).Result()
	return err == nil && n > 0
}

func (c *Cache) BlacklistToken(ctx context.Context, jti string, ttl time.Duration) {
	if ttl <= 0 {
		ttl = time.Hour
	}
	c.Client.Set(ctx, "jwt:black:"+jti, "1", ttl)
}

func (c *Cache) IsTokenBlacklisted(ctx context.Context, jti string) bool {
	n, err := c.Client.Exists(ctx, "jwt:black:"+jti).Result()
	return err == nil && n > 0
}

func presenceKey(uid int) string {
	return "presence:" + itoa(uid)
}

func itoa(v int) string {
	if v == 0 {
		return "0"
	}
	buf := [12]byte{}
	i := len(buf)
	neg := v < 0
	if neg {
		v = -v
	}
	for v > 0 {
		i--
		buf[i] = byte('0' + v%10)
		v /= 10
	}
	if neg {
		i--
		buf[i] = '-'
	}
	return string(buf[i:])
}
