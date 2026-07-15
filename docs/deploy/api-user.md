# 用户服务 — API 接口文档

> 服务端口：8085 | 所属模块：user-service
> Controller：AuthController / UserController

---

## 公共说明

### 统一返回结构

```json
{
  "code": 200,
  "message": "Success",
  "data": { ... },        // 业务数据
  "timestamp": 1784097000000
}
```

### 通用请求头

| Header | 必填 | 说明 |
|--------|------|------|
| `X-Tenant-Id` | 是 | 租户 ID |
| `Authorization` | 是（白名单路径除外） | `Bearer {JWT}` |

### 全局错误码

| code | 说明 |
|------|------|
| 200 | 成功 |
| 400 | 请求参数错误 |
| 401 | 未认证 / Token 无效 / 过期 |
| 403 | 账号已禁用 |
| 404 | 资源不存在 |
| 429 | 登录过于频繁（限流）|
| 500 | 服务器内部错误 |

### 网关白名单

`/api/auth/register` 和 `/api/auth/login` 在网关白名单中，无需 JWT 和 X-Tenant-Id。

---

## 认证 — AuthController

#### 1. 用户注册

- **请求方式**：`POST`
- **访问地址**：`/api/auth/register`
- **公共接口**：无需 JWT、无需 X-Tenant-Id
- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `username` | String | 是 | 用户名，3~64 字符 |
| `password` | String | 是 | 密码，6~128 字符，BCrypt 加密存储 |
| `phone` | String | 否 | 手机号 |
| `email` | String | 否 | 邮箱 |
| `nickName` | String | 否 | 昵称 |

- **响应**：`Result<Map>`

```json
{
  "code": 200,
  "message": "Registration successful",
  "data": {
    "userId": 1,
    "username": "admin"
  }
}
```

---

#### 2. 用户登录

- **请求方式**：`POST`
- **访问地址**：`/api/auth/login`
- **公共接口**：无需 JWT
- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `username` | String | 是 | 用户名 |
| `password` | String | 是 | 密码 |

- **响应**：`Result<LoginResponse>`

```json
{
  "code": 200,
  "data": {
    "token": "eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiIxIiwidXNlcm5hbWUiOiJhZG1pbiIsImlhdCI6MTc4NDA5NzMzMiwiZXhwIjoxNzg0MTgzNzMyfQ...",
    "userId": 1,
    "username": "admin",
    "nickName": "Administrator",
    "avatar": null
  }
}
```

- **业务说明**：
  - **IP 限流**：每分钟最多 10 次登录尝试（同一 IP）
  - **账号锁定**：同一账号连续 5 次密码错误，锁定 15 分钟
  - 密码使用 **BCrypt** 验证
  - 登录成功后生成 JWT Token，缓存至 Redis（key: `token:{userId}`，TTL 24h）
  - 响应中的 `token` 需在后续请求中以 `Authorization: Bearer {token}` 携带

---

#### 3. 退出登录

- **请求方式**：`POST`
- **访问地址**：`/api/auth/logout`
- **请求头**：`Authorization: Bearer {token}`
- **业务说明**：从 Redis 中删除 token，实现登出。
- **响应**：`Result<Void>`

---

#### 4. 刷新 Token

- **请求方式**：`POST`
- **访问地址**：`/api/auth/refresh`
- **请求头**：`Authorization: Bearer {token}`
- **业务说明**：验证旧 token 有效后，生成新 token（24h TTL），旧 token 从 Redis 删除。
- **响应**：`Result<LoginResponse>` — 返回新的 token 和用户信息

---

#### 5. 校验 Token

- **请求方式**：`GET`
- **访问地址**：`/api/auth/validate?token={token}`
- **查询参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `token` | String | 是 | JWT token |

- **响应**：`Result<Map>`

```json
{
  "code": 200,
  "data": {
    "userId": 1,
    "username": "admin",
    "tenantId": "T001"
  }
}
```

---

## 用户管理 — UserController

#### 6. 查询用户详情

- **请求方式**：`GET`
- **访问地址**：`/api/users/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 用户 ID |

- **响应**：`Result<UserVO>`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "username": "admin",
    "phone": null,
    "email": null,
    "nickName": "Administrator",
    "avatar": null,
    "status": 1,
    "lastLoginTime": "2026-07-15T06:36:19",
    "createTime": "2026-07-15T06:35:25"
  }
}
```

---

#### 7. 更新用户信息

- **请求方式**：`PUT`
- **访问地址**：`/api/users/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 用户 ID |

- **请求体**（全部可选）：

| 参数名 | 类型 | 说明 |
|--------|------|------|
| `phone` | String | 手机号 |
| `email` | String | 邮箱 |
| `nickName` | String | 昵称 |
| `avatar` | String | 头像 URL |

- **响应**：`Result<UserVO>`

---

#### 8. 停用用户

- **请求方式**：`PUT`
- **访问地址**：`/api/users/{id}/disable`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 用户 ID |

- **业务说明**：设置用户状态为 DISABLED(0)，用户将无法登录。
- **响应**：`Result<Void>`

---

## 实体字段参考

### LoginRequest

| 字段 | 类型 | 说明 |
|------|------|------|
| `username` | String | 用户名（必填）|
| `password` | String | 密码（必填）|

### LoginResponse

| 字段 | 类型 | 说明 |
|------|------|------|
| `token` | String | JWT Token（24h 有效期）|
| `userId` | Long | 用户 ID |
| `username` | String | 用户名 |
| `nickName` | String | 昵称 |
| `avatar` | String | 头像 URL |

### RegisterRequest

| 字段 | 类型 | 说明 |
|------|------|------|
| `username` | String | 用户名（3~64 字符，必填）|
| `password` | String | 密码（6~128 字符，必填）|
| `phone` | String | 手机号 |
| `email` | String | 邮箱 |
| `nickName` | String | 昵称 |

### UserVO

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | Long | 用户 ID |
| `username` | String | 用户名 |
| `phone` | String | 手机号 |
| `email` | String | 邮箱 |
| `nickName` | String | 昵称 |
| `avatar` | String | 头像 |
| `status` | Integer | 1=ENABLED, 0=DISABLED |
| `lastLoginTime` | LocalDateTime | 最后登录时间 |
| `createTime` | LocalDateTime | 创建时间 |
