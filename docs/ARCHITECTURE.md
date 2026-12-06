# 系统架构

## 总览

```
浏览器 / Android / HarmonyOS / iOS
        │  HTTPS + WebSocket (/api)
        ▼
      Nginx  ── 静态资源 web/dist、/uploads、SSL
        │  proxy_pass 127.0.0.1:18080
        ▼
     Go (Gin) ── JWT 鉴权、REST API、WebSocket Hub
        │
        ├── MySQL 8：用户、好友、会话、消息、设备令牌
        └── Redis 8：在线状态 presence:*、JWT jti 黑名单
```

后端为单进程服务，WebSocket 连接与 HTTP 共用端口；横向扩容时需将 Hub 广播改为 Redis Pub/Sub。

## 后端目录

```
server/
├── cmd/server/main.go          启动、优雅退出
├── internal/config             读取 .env
├── internal/db                 连接、内嵌迁移、超管种子
├── internal/model              领域模型
├── internal/util               JWT、统一响应
├── internal/cache              Redis 在线状态 / 黑名单
├── internal/ws                 连接 Hub、Client 读写泵
└── internal/api                路由与各业务 Handler
```

## 认证与权限

- 密码使用 bcrypt 哈希；登录支持用户名或 UID。
- JWT HS256，载荷含 `uid/username/role/jti/exp`，默认 168 小时。
- 退出登录将 `jti` 写入 Redis 黑名单（TTL 到令牌过期）。
- 中间件校验 token、黑名单、用户 `status=1`。
- 管理接口要求角色 `admin` 或 `super_admin`；超级管理员 UID 固定 1000，不可删除。
- CORS 白名单由 `CORS_ORIGINS` 控制。

## UID 分配

- `settings.uid_seq` 保存已分配的最大 UID，初始 `1000`（保留给超管）。
- 注册时从 `uid_free` 取最小可用 UID；没有则 `uid_seq + 1`。
- 删除用户时将其 UID 写入 `uid_free`，实现 ID 回收复用。
- 事务内完成分配与插入，避免并发重复。

## 数据模型

| 表 | 作用 |
| --- | --- |
| `users` | 账号、资料、角色、用户分组、状态 |
| `uid_free` | 可复用 UID 池 |
| `settings` | `uid_seq` 等键值配置 |
| `friend_requests` | 好友申请，`(from_uid,to_uid)` 唯一 |
| `friendships` | 双向好友关系，一行代表一个方向 |
| `conversations` | 单聊/群聊；单聊以 `direct_key=min_max` 唯一 |
| `conversation_members` | 成员、群内角色、最后已读消息 |
| `messages` | 文本/图片/文件/系统消息，`extra` 存附件元数据 |
| `device_tokens` | APNs / FCM / 鸿蒙推送令牌 |

消息表按 `(conversation_id, id)` 建索引，历史消息使用 `before_id` 游标分页。
当前未对消息表做分区；数据量大后可按月分区或归档冷数据。

## 实时通信

- 客户端连接 `wss://mm.zmvip.cn/api/ws?token=...`。
- Hub 维护 `uid -> 多个连接`（支持多端同时在线），写入带缓冲，慢客户端不会阻塞广播。
- 在线状态写入 Redis `presence:<uid>` 并设置 TTL，心跳 `ping` 续期。
- 事件：`message`、`conversation`、`conversation_updated`、`friend_request`、`friend_accepted`、`typing`、`read`、`pong`。
- 前端 30 秒心跳，断线 3 秒自动重连；服务端 90 秒读超时。

## 文件上传

- `POST /api/upload`，单文件上限 25MB（Nginx 与后端同时限制）。
- 按年月分目录：`uploads/2026/12/<uuid>.<ext>`。
- 返回相对路径与 `full_url`；Nginx 以 `/uploads/` alias 直接静态托管。
- 生产环境建议增加扩展名/MIME 白名单与图片压缩。

## 前端

- Vue 3 + Vite + TypeScript + Pinia + Vue Router + Element Plus。
- `stores/auth.ts` 持久化 token/user；`stores/chat.ts` 管理会话、消息、好友、在线与 WebSocket。
- Axios 拦截器统一注入 token、解包 `data`、401 跳登录。
- 路由守卫限制未登录访问；管理页额外校验角色。
- 响应式布局：桌面双栏（会话列表 + 聊天窗），移动端单栏切换。

## 部署与安全

- systemd 以 `www` 用户运行，`NoNewPrivileges`、`PrivateTmp`。
- `.env` 权限 600；`keys/` 权限 700，签名文件不入库。
- Nginx 启用 HSTS，复用 `*.zmvip.cn` 通配符证书，HTTP 自动跳转 HTTPS。
- 数据库/Redis 仅监听 127.0.0.1，使用独立账号与密码。
- 建议后续补充：登录失败限流、消息内容审核、审计日志、数据库定期备份。