# HTTP / WebSocket API

- Base URL：`https://mm.zmvip.cn/api`
- 根路径 `GET /api` 返回 API 服务信息；健康检查为 `GET /api/healthz`
- 除注册、登录、健康检查外，均需请求头 `Authorization: Bearer <JWT>`
- 请求/响应均为 `application/json`（上传接口为 `multipart/form-data`）

## 统一响应

```json
{ "code": 0, "message": "ok", "data": {} }
```

`code != 0` 表示业务失败，HTTP 状态码同时反映错误类型（400/401/403/404/409/500）。
JWT 默认有效期 168 小时，退出登录后 `jti` 进入 Redis 黑名单。

## 认证

| 方法 | 路径 | Body | 说明 |
| --- | --- | --- | --- |
| POST | `/auth/register` | `{username,password,nickname}` | 用户名 3-32 位字母/数字/下划线，密码 6-64 位 |
| POST | `/auth/login` | `{account,password}` | `account` 可为用户名或用户 ID |
| GET | `/auth/me` | - | 返回 `{user, online}` |
| POST | `/auth/logout` | - | 令牌加入黑名单 |
| PUT | `/auth/password` | `{old_password,new_password}` | 修改密码 |
| PUT | `/users/me` | `{nickname,avatar,bio}` | 修改资料 |

登录/注册成功返回：

```json
{ "token": "...", "expires_at": "2026-12-14T03:00:00+08:00", "user": { "uid": 1001, "...": "..." } }
```

用户对象字段：`id, uid, username, nickname, avatar, bio, role, user_group, status, created_at, last_seen_at`。
`role`：`user | admin | super_admin`；`user_group`：`test | trial | formal`。

## 用户与在线状态

| 方法 | 路径 | 参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/users/search?q=` | 用户名/昵称/UID | 最多 20 条 |
| GET | `/users/:uid` | - | `{user, online, is_friend}` |
| GET | `/presence?uids=1000,1001` | 逗号分隔 | `{ "1000": true }` |

## 好友

| 方法 | 路径 | Body | 说明 |
| --- | --- | --- | --- |
| GET | `/friends` | - | 好友列表（含在线状态、备注） |
| GET | `/friends/requests` | - | `{incoming,outgoing}` |
| POST | `/friends/requests` | `{to_uid,message}` | 双方互相申请时自动成为好友 |
| POST | `/friends/requests/:id/accept` | - | 接受申请 |
| POST | `/friends/requests/:id/reject` | - | 拒绝申请 |
| DELETE | `/friends/:uid` | - | 删除好友 |

## 会话与消息

| 方法 | 路径 | Body/参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/conversations` | - | 会话列表（含最后一条消息、未读数） |
| POST | `/conversations/direct` | `{peer_uid}` | 获取或创建单聊 |
| POST | `/conversations/group` | `{name,member_uids}` | 创建群聊 |
| GET | `/conversations/:id` | - | 会话详情 |
| GET | `/conversations/:id/messages?before_id=&limit=` | 默认 30 条 | 历史消息（倒序分页） |
| POST | `/conversations/:id/messages` | `{type,content,extra}` | `type`：`text/image/file` |
| POST | `/conversations/:id/read` | `{message_id}` | 标记已读 |
| POST | `/conversations/:id/members` | `{member_uids}` | 群主/管理员加人 |
| DELETE | `/conversations/:id/members/:uid` | - | 移除群成员 |
| POST | `/conversations/:id/leave` | - | 退出群聊 |

## 上传与推送设备

| 方法 | 路径 | Body | 说明 |
| --- | --- | --- | --- |
| POST | `/upload` | `multipart/form-data: file` | 最大 25MB，返回 `{url,full_url,name,size}` |
| POST | `/devices` | `{platform,token}` | 注册 APNs / FCM / 鸿蒙推送令牌 |

## 管理后台（admin / super_admin）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/admin/users?q=&role=&group=&status=&page=&size=` | 用户分页，返回 `{list,total,page,size}` |
| POST | `/admin/users` | `{username,password,nickname,role,user_group}` |
| PUT | `/admin/users/:uid` | 修改昵称/角色/分组/状态 |
| DELETE | `/admin/users/:uid` | 删除用户，UID 进入回收池；1000 不可删 |
| POST | `/admin/users/:uid/reset-password` | `{password}` |
| GET | `/admin/stats` | `{users,disabled,admins,messages,conversations,online,groups}` |

## WebSocket

连接：`wss://mm.zmvip.cn/api/ws?token=<JWT>`

客户端消息：

```json
{ "type": "ping" }
{ "type": "typing", "conversation_id": 12 }
```

服务端事件：

| type | data | 说明 |
| --- | --- | --- |
| `ready` | `{uid}` | 连接建立 |
| `pong` | - | 心跳响应 |
| `message` | Message | 新消息（发往所有会话成员，含发送者） |
| `conversation` | Conversation | 新会话 |
| `conversation_updated` | `{conversation_id}` | 群成员/信息变更 |
| `friend_request` | `{from_uid,...}` | 新好友申请 |
| `friend_accepted` | `{uid,conversation_id}` | 好友申请通过 |
| `typing` | `{conversation_id,user_uid}` | 对方正在输入 |
| `read` | `{conversation_id,user_uid,message_id}` | 已读回执 |

心跳：客户端每 30 秒发送 `ping`；服务端 90 秒无数据会断开，客户端自动 3 秒重连。