# 租户管理服务 — API 接口文档

> 服务端口：8081 | 所属模块：tenant-admin-service
> Controller：TenantController / TenantDatasourceController / TenantFeatureController / TenantMonitorController

---

## 公共说明

### 统一返回结构

```json
{
  "code": 200,
  "message": "Success",
  "data": { ... },        // 业务数据，可能为 null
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
| 401 | 未认证 / Token 无效 |
| 403 | 无权限 / 租户已停用 |
| 404 | 资源不存在 |
| 500 | 服务器内部错误 |

### 网关白名单

`/api/admin/**` 路径在网关白名单中，无需 JWT 鉴权。

---

## 租户管理 — TenantController

#### 1. 创建租户

- **请求方式**：`POST`
- **访问地址**：`/api/admin/tenants`
- **请求体**（JSON Body）：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户业务标识，全局唯一 |
| `tenantName` | String | 是 | 租户名称 |
| `contactName` | String | 否 | 联系人姓名 |
| `contactPhone` | String | 否 | 联系手机号 |
| `contactEmail` | String | 否 | 联系邮箱 |
| `expireTime` | LocalDateTime | 否 | 到期时间 |
| `maxUserCount` | Integer | 否 | 最大用户数 |
| `remark` | String | 否 | 备注 |

- **响应**：`Result<TenantInfo>`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "tenantId": "T001",
    "tenantName": "Demo Merchant",
    "contactName": "Demo Admin",
    "contactPhone": "13800138000",
    "contactEmail": "admin@demo-merchant.com",
    "status": 1,
    "expireTime": null,
    "maxUserCount": 100,
    "remark": "Demo tenant",
    "createTime": "2026-07-15T06:30:50",
    "updateTime": "2026-07-15T06:30:50"
  }
}
```

- **业务说明**：创建租户时自动在 DynamiDataSource 中注册数据源、在 Redis 中缓存租户状态、写入默认数据源配置。状态默认 `ENABLED(1)`。

---

#### 2. 更新租户信息

- **请求方式**：`PUT`
- **访问地址**：`/api/admin/tenants/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 租户记录主键 ID |

- **请求体**（全部可选）：

| 参数名 | 类型 | 说明 |
|--------|------|------|
| `tenantName` | String | 租户名称 |
| `contactName` | String | 联系人 |
| `contactPhone` | String | 联系电话 |
| `contactEmail` | String | 联系邮箱 |
| `expireTime` | LocalDateTime | 到期时间 |
| `maxUserCount` | Integer | 最大用户数 |
| `remark` | String | 备注 |

- **响应**：`Result<TenantInfo>`

---

#### 3. 启用租户

- **请求方式**：`PUT`
- **访问地址**：`/api/admin/tenants/{tenantId}/enable`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **业务说明**：更新 DB 状态为 ENABLED，同步写入 Redis `tenant:status:{tenantId}`（1h TTL）。
- **响应**：`Result<Void>`

---

#### 4. 停用租户

- **请求方式**：`PUT`
- **访问地址**：`/api/admin/tenants/{tenantId}/disable`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **业务说明**：更新 DB 状态为 DISABLED，同步写入 Redis（无 TTL，持久生效）。网关 `TenantStatusGlobalFilter` 会拦截已停用租户的请求。
- **响应**：`Result<Void>`

---

#### 5. 删除租户

- **请求方式**：`DELETE`
- **访问地址**：`/api/admin/tenants/{tenantId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **业务说明**：从 DynamicDataSource 移除数据源、删除 `tenant_datasource_config` 记录、删除 `tenant_info`。
- **响应**：`Result<Void>`

---

#### 6. 根据主键 ID 查询租户

- **请求方式**：`GET`
- **访问地址**：`/api/admin/tenants/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 租户记录主键 |

- **响应**：`Result<TenantInfo>`

---

#### 7. 根据 TenantId 查询租户

- **请求方式**：`GET`
- **访问地址**：`/api/admin/tenants/tenantId/{tenantId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户业务 ID |

- **响应**：`Result<TenantInfo>`

---

#### 8. 分页查询租户列表

- **请求方式**：`GET`
- **访问地址**：`/api/admin/tenants/page`
- **查询参数**：

| 参数名 | 类型 | 必填 | 默认值 | 说明 |
|--------|------|------|--------|------|
| `pageNum` | int | 否 | 1 | 页码 |
| `pageSize` | int | 否 | 10 | 每页条数 |
| `sortField` | String | 否 | - | 排序字段（白名单校验） |
| `sortOrder` | String | 否 | - | `asc` / `desc` |
| `keyword` | String | 否 | - | 模糊搜索（租户名/ID/联系人） |
| `status` | Integer | 否 | - | 状态过滤（1=启用，0=停用） |

- **响应**：`Result<PageResponse<TenantInfo>>`

```json
{
  "code": 200,
  "data": {
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1,
    "list": [{ "tenantId": "T001", "tenantName": "Demo Merchant", ... }]
  }
}
```

- **业务说明**：`sortField` 有白名单校验（`id`, `tenant_id`, `tenant_name`, `status`, `create_time`, `update_time`, `expire_time`, `contact_name`, `max_user_count`），防止 SQL 注入。camelCase → snake_case 自动转换。

---

## 数据源配置 — TenantDatasourceController

#### 9. 配置租户数据源

- **请求方式**：`PUT`
- **访问地址**：`/api/admin/datasource/{tenantId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID（自动注入 request） |

- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `dbUrl` | String | 是 | JDBC 连接 URL |
| `dbUsername` | String | 是 | 数据库用户名 |
| `dbPassword` | String | 是 | 数据库密码 |
| `driverClassName` | String | 否 | 驱动类名（默认 `com.mysql.cj.jdbc.Driver`）|
| `maxPoolSize` | Integer | 否 | 连接池最大大小（默认 10） |

- **响应**：`Result<TenantDatasourceConfig>`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "tenantId": "T001",
    "dbUrl": "jdbc:mysql://localhost:3306/tenant_demo?...",
    "dbUsername": "root",
    "dbPassword": "****",
    "driverClassName": "com.mysql.cj.jdbc.Driver",
    "maxPoolSize": 10,
    "createTime": "...",
    "updateTime": "..."
  }
}
```

---

#### 10. 查询租户数据源配置

- **请求方式**：`GET`
- **访问地址**：`/api/admin/datasource/{tenantId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **响应**：`Result<TenantDatasourceConfig>`

---

#### 11. 校验数据源连接

- **请求方式**：`POST`
- **访问地址**：`/api/admin/datasource/{tenantId}/validate`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **响应**：`Result<Map>` → `{"tenantId":"T001","valid":true}`

---

#### 12. 删除数据源配置

- **请求方式**：`DELETE`
- **访问地址**：`/api/admin/datasource/{tenantId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **响应**：`Result<Void>`

---

## 功能开关 — TenantFeatureController

#### 13. 设置租户功能开关

- **请求方式**：`PUT`
- **访问地址**：`/api/admin/features/{tenantId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `featureKey` | String | 是 | 功能标识，如 `seckill` / `es_search` / `mq_async` |
| `enabled` | Boolean | 是 | 是否启用 |

- **响应**：`Result<TenantFeatureFlag>`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "tenantId": "T001",
    "featureKey": "es_search",
    "enabled": true,
    "createTime": "...",
    "updateTime": "..."
  }
}
```

---

#### 14. 查询租户全部功能开关

- **请求方式**：`GET`
- **访问地址**：`/api/admin/features/{tenantId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **响应**：`Result<List<TenantFeatureFlag>>`

---

#### 15. 查询单个功能开关状态

- **请求方式**：`GET`
- **访问地址**：`/api/admin/features/{tenantId}/{featureKey}/enabled`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |
| `featureKey` | String | 是 | 功能标识 |

- **响应**：`Result<Map>` → `{"tenantId":"T001","featureKey":"es_search","enabled":true}`

---

## 监控 — TenantMonitorController

#### 16. 查询连接池状态

- **请求方式**：`GET`
- **访问地址**：`/api/admin/monitor/{tenantId}/connection-pool`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **响应**：`Result<TenantMonitorVO>`

```json
{
  "code": 200,
  "data": {
    "tenantId": "T001",
    "activeConnections": 3,
    "idleConnections": 7,
    "totalConnections": 10,
    "threadsAwaiting": 0,
    "qps": 25.5,
    "cacheHitRate": 0.89
  }
}
```

---

#### 17. 记录监控指标

- **请求方式**：`POST`
- **访问地址**：`/api/admin/monitor/{tenantId}/metrics?key=qps&value=25.5`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **查询参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `key` | String | 是 | 指标 Key，如 `qps` / `connection_usage` / `cache_hit_rate` |
| `value` | String | 是 | 指标值 |

- **响应**：`Result<Void>`

---

#### 18. 查询历史监控指标

- **请求方式**：`GET`
- **访问地址**：`/api/admin/monitor/{tenantId}/metrics`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `tenantId` | String | 是 | 租户 ID |

- **查询参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `key` | String | 否 | 按指标 Key 过滤 |
| `from` | LocalDateTime | 否 | 开始时间（ISO 格式）|
| `to` | LocalDateTime | 否 | 结束时间（ISO 格式）|

- **响应**：`Result<List<TenantMetrics>>`

```json
{
  "code": 200,
  "data": [
    {
      "id": 1,
      "tenantId": "T001",
      "metricsKey": "qps",
      "metricsValue": "25.5",
      "recordTime": "2026-07-15T06:30:00"
    }
  ]
}
```

---

## 实体字段参考

### TenantInfo

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | Long | 主键 |
| `tenantId` | String | 业务租户 ID |
| `tenantName` | String | 租户名称 |
| `contactName` | String | 联系人 |
| `contactPhone` | String | 联系电话 |
| `contactEmail` | String | 联系邮箱 |
| `status` | Integer | 1=ENABLED, 0=DISABLED |
| `expireTime` | LocalDateTime | 到期时间 |
| `maxUserCount` | Integer | 最大用户数 |
| `remark` | String | 备注 |
| `createTime` | LocalDateTime | 创建时间 |
| `updateTime` | LocalDateTime | 更新时间 |

### TenantDatasourceConfig

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | Long | 主键 |
| `tenantId` | String | 租户 ID |
| `dbUrl` | String | JDBC URL |
| `dbUsername` | String | 数据库用户名 |
| `dbPassword` | String | 数据库密码 |
| `driverClassName` | String | JDBC 驱动 |
| `maxPoolSize` | Integer | 连接池大小 |
| `createTime` / `updateTime` | LocalDateTime | 时间戳 |

### TenantFeatureFlag

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | Long | 主键 |
| `tenantId` | String | 租户 ID |
| `featureKey` | String | 功能标识 |
| `enabled` | Boolean | 是否启用 |
| `createTime` / `updateTime` | LocalDateTime | 时间戳 |

### TenantMonitorVO

| 字段 | 类型 | 说明 |
|------|------|------|
| `tenantId` | String | 租户 ID |
| `activeConnections` | Integer | 活跃连接数 |
| `idleConnections` | Integer | 空闲连接数 |
| `totalConnections` | Integer | 总连接数 |
| `threadsAwaiting` | Integer | 等待线程数 |
| `qps` | Double | 每秒查询数 |
| `cacheHitRate` | Double | 缓存命中率 |
