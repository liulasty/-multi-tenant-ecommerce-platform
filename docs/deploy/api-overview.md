# API Overview — 接口总览

多租户电商平台全部API端点文档。所有业务接口需通过 API Gateway（8080）访问。

---

## 目录

1. [API 网关 / Gateway](#1-api-gateway-port-8080)
2. [租户管理 / Tenant Admin](#2-tenant-admin-api-prefix-apiadmin)
3. [商品服务 / Product](#3-product-api-prefix-apiproducts-apicategories-apiinventory)
4. [购物车 / Cart](#4-cart-api-prefix-apicart)
5. [订单 / Order](#5-order-api-prefix-apiorders)
6. [用户 / User](#6-user-api-prefix-apiauth-apiusers)
7. [公共请求头 / Common Headers](#7-common-request-headers)
8. [错误响应格式 / Error Response](#8-error-response-format)
9. [限流策略 / Rate Limiting](#9-rate-limiting)

---

## 1. API Gateway (Port 8080)

所有客户端请求必须经过API网关。网关处理：路由转发、JWT鉴权、租户状态拦截、全局限流。

| 路由前缀 | 目标服务 | 端口 |
|----------|----------|------|
| `/api/admin/**` | 租户管理服务 | 8081 |
| `/api/products/**` | 商品服务 | 8082 |
| `/api/categories/**` | 商品服务 | 8082 |
| `/api/inventory/**` | 商品服务 | 8082 |
| `/api/cart/**` | 购物车服务 | 8083 |
| `/api/orders/**` | 订单服务 | 8084 |
| `/api/auth/**` | 用户服务 | 8085 |
| `/api/users/**` | 用户服务 | 8085 |

**白名单路径（不校验JWT）**：

| 路径 | 说明 |
|------|------|
| `/api/auth/register` | 用户注册 |
| `/api/auth/login` | 用户登录 |
| `/actuator/**` | 健康检查 |
| `/swagger-ui/**` | Swagger 文档 |
| `/v3/api-docs/**` | OpenAPI 规范 |
| `/api/admin/**` | ~~租户管理（内部管理）~~ **注意：JWT 鉴权已启用** |

> 注意：`/api/admin/**` 路由强制校验 JWT，仅平台管理员账号可访问。旧文档标注为免鉴权有误，以代码实现为准。

---

## 2. Tenant Admin API (Prefix: `/api/admin`)

基础路径: `http://localhost:8080/api/admin`

### 租户管理 / Tenant Management

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/tenants/page` | 分页查询租户列表（支持keyword/status/sortField过滤） |
| POST | `/api/admin/tenants` | 创建租户 |
| GET | `/api/admin/tenants/{id}` | 按ID查询租户 |
| GET | `/api/admin/tenants/tenantId/{tenantId}` | 按tenantId查询租户 |
| PUT | `/api/admin/tenants/{id}` | 更新租户信息 |
| PUT | `/api/admin/tenants/{tenantId}/enable` | 启用租户 |
| PUT | `/api/admin/tenants/{tenantId}/disable` | 停用租户 |
| DELETE | `/api/admin/tenants/{tenantId}` | 删除租户 |

**创建租户请求体：**
```json
{
  "tenantId": "T001",
  "tenantName": "测试商户",
  "contactName": "联系人",
  "contactPhone": "13800138000",
  "contactEmail": "admin@test.com",
  "expireTime": "2027-12-31T23:59:59",
  "maxUserCount": 1000,
  "remark": "备注"
}
```

### 数据源配置 / Datasource

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/datasource/{tenantId}` | 查询租户数据源配置 |
| PUT | `/api/admin/datasource/{tenantId}` | 配置租户数据源连接 |
| POST | `/api/admin/datasource/{tenantId}/validate` | 测试数据源连接有效性 |
| DELETE | `/api/admin/datasource/{tenantId}` | 移除租户数据源 |

### 功能白名单 / Feature Flags

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/features/{tenantId}` | 查看租户功能开关 |
| PUT | `/api/admin/features/{tenantId}` | 设置功能开关 (seckill/es_search/mq_async) |
| GET | `/api/admin/features/{tenantId}/{featureKey}/enabled` | 检查某项功能是否开启 |

### 监控 / Monitoring

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/monitor/{tenantId}/connection-pool` | 连接池状态（活跃/空闲/等待） |
| POST | `/api/admin/monitor/{tenantId}/metrics` | 记录监控指标 |
| GET | `/api/admin/monitor/{tenantId}/metrics` | 查询监控指标历史 |

---

## 3. Product API (Prefix: `/api/products`, `/api/categories`, `/api/inventory`)

基础路径: `http://localhost:8080`

### 商品 / Products

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/products/page` | 分页查询商品（支持categoryId/status/keyword/priceMin/priceMax过滤） |
| GET | `/api/products/{id}` | 按ID查询商品详情 |
| POST | `/api/products` | 创建商品 |
| PUT | `/api/products/{id}` | 更新商品（使用分布式锁防并发） |
| PUT | `/api/products/{id}/enable` | 上架商品 |
| PUT | `/api/products/{id}/disable` | 下架商品 |
| DELETE | `/api/products/{id}` | 删除商品（软删除→DISABLED） |
| GET | `/api/products/search` | 搜索商品（ES降级到DB LIKE） |

**查询参数 (search)**:
`keyword`, `categoryId`, `priceMin`, `priceMax`

**创建商品请求体：**
```json
{
  "productName": "iPhone 15 Pro",
  "description": "最新款手机",
  "categoryId": 1,
  "price": 8999.00,
  "imageUrl": "https://example.com/img.png",
  "tags": "苹果,手机,5G"
}
```

### 分类 / Categories

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/categories` | 创建分类 |
| PUT | `/api/categories/{id}` | 更新分类 |
| DELETE | `/api/categories/{id}` | 删除分类（检查无商品引用） |
| GET | `/api/categories/{id}` | 查询分类 |
| GET | `/api/categories/tree` | 获取全部分类树形结构 |
| GET | `/api/categories` | 获取扁平分类列表（数组格式，无嵌套） |

### 库存 / Inventory

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/inventory/{productId}` | 查询库存 |
| POST | `/api/inventory/lock` | 锁定库存（分布式锁+乐观锁） |
| POST | `/api/inventory/release` | 释放锁定库存 |
| POST | `/api/inventory/deduct` | 确认扣减库存 |
| POST | `/api/inventory/{productId}/preload` | 预加载库存到Redis |
| GET | `/api/inventory/page` | 库存分页列表（支持keyword/productId过滤） |
| PUT | `/api/inventory/{productId}` | 库存调整（修改总库存/锁定库存/可用库存） |

---

## 4. Cart API (Prefix: `/api/cart`)

基础路径: `http://localhost:8080`

Redis Hash 存储，结构: `{tenantId}:cart:{userId}` field=`productId` value=CartItemVO JSON

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/cart/items` | 添加商品到购物车 |
| DELETE | `/api/cart/items/{productId}` | 移除商品 |
| PUT | `/api/cart/items/{productId}` | 修改商品数量 |
| GET | `/api/cart/items` | 获取购物车全部商品 |
| GET | `/api/cart/summary` | 购物车摘要（总数/总价/选中数） |
| PUT | `/api/cart/items/{productId}/select?selected=true/false` | 选中/取消选中某商品 |
| PUT | `/api/cart/select-all?selected=true/false` | 全选/全不选 |
| GET | `/api/cart/items/selected` | 获取已选中商品（用于结算） |
| DELETE | `/api/cart/clear` | 清空购物车 |

**添加商品请求体：**
```json
{
  "productId": 1001,
  "productName": "iPhone 15 Pro",
  "productImage": "https://example.com/img.png",
  "productPrice": 8999.00,
  "quantity": 2
}
```

---

## 5. Order API (Prefix: `/api/orders`)

基础路径: `http://localhost:8080`

### 订单管理 / Order Management

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/orders` | 创建订单（分布式锁+限流+库存锁定） |
| GET | `/api/orders/{id}` | 按ID查询订单 |
| GET | `/api/orders/no/{orderNo}` | 按单号查询订单 |
| GET | `/api/orders/page` | 分页查询订单（支持userId/status/startDate/endDate） |
| PUT | `/api/orders/{orderNo}/status` | 更新订单状态 |
| POST | `/api/orders/{orderNo}/cancel` | 取消订单（释放库存） |
| POST | `/api/orders/{orderNo}/pay` | 支付订单（模拟） |
| GET | `/api/orders/recent` | 查询近期订单（Redis ZSet热数据） |

**创建订单请求体：**
```json
{
  "receiverName": "张三",
  "receiverPhone": "13800138000",
  "receiverAddress": "北京市朝阳区",
  "remark": "请尽快发货",
  "items": [
    {
      "productId": 1001,
      "productName": "iPhone 15 Pro",
      "productImage": "https://example.com/img.png",
      "price": 8999.00,
      "quantity": 1
    }
  ]
}
```

### 订单状态机 / Order Lifecycle

| 编码 | 状态 | 说明 |
|------|------|------|
| 0 | PENDING_PAYMENT | 待支付 |
| 1 | PAID | 已支付 |
| 2 | SHIPPED | 已发货 |
| 3 | COMPLETED | 已完成 |
| 4 | CANCELLED | 已取消（终态） |
| 5 | REFUNDING | 退款中 |
| 6 | REFUNDED | 已退款（终态） |

**合法流转路径：**
```
PENDING(0) → PAID(1) → SHIPPED(2) → COMPLETED(3)
                                          ↘ REFUNDING(5) → REFUNDED(6)
          ↘ CANCELLED(4)
```

---

## 6. User API (Prefix: `/api/auth`, `/api/users`)

基础路径: `http://localhost:8080`

### 认证 / Authentication

| 方法 | 路径 | 说明 | JWT |
|------|------|------|-----|
| POST | `/api/auth/register` | 用户注册 | 不需要 |
| POST | `/api/auth/login` | 登录获取JWT | 不需要 |
| POST | `/api/auth/logout` | 登出（Redis失效Token） | 需要 |
| POST | `/api/auth/refresh` | 刷新Token | 需要 |
| GET | `/api/auth/validate` | 验证Token有效性 | 需要 |
| POST | `/api/auth/change-password` | 修改密码（需旧密码+新密码） | 需要 |

**登录请求/响应：**
```json
// POST /api/auth/login
{ "username": "merchant1", "password": "pass123456" }

// 响应
{ "code":200, "data":{ "token":"eyJ...", "userId":1, "username":"merchant1", "nickName":"商户", "avatar":null } }
```

### 用户管理 / User Management

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/users/{id}` | 查询用户信息 |
| PUT | `/api/users/{id}` | 更新用户信息 |
| PUT | `/api/users/{id}/disable` | 禁用用户 |
| GET | `/api/users/page` | 用户分页列表（支持keyword/status过滤） |
| PUT | `/api/users/{id}/enable` | 启用用户 |

---

## 7. 公共请求头 / Common Request Headers

| 请求头 | 必填 | 说明 | 示例 |
|--------|------|------|------|
| `X-Tenant-Id` | **是**（除admin路径） | 租户标识 | `T001` |
| `Authorization` | **是**（除白名单路径） | Bearer JWT令牌 | `Bearer eyJhbGci...` |
| `Content-Type` | **是**（POST/PUT） | 请求体格式 | `application/json` |

**从JWT中提取的透传头（由Gateway自动添加）：**

| 头 | 来源 | 说明 |
|----|------|------|
| `X-User-Id` | JWT subject | 用户ID |
| `X-Tenant-Id` | JWT claims.tenantId | 与请求头比对一致的租户ID |

---

## 8. 错误响应格式 / Error Response

所有接口返回统一格式：

```json
{
  "code": 400,
  "message": "具体错误描述",
  "data": null,
  "timestamp": 1720931400000,
  "success": false
}
```

### HTTP状态码 / HTTP Status Codes

| 状态码 | 说明 | 场景 |
|--------|------|------|
| 200 | 成功 | 正常业务响应（含错误如400/404也返回200，以body中code为准） |
| 401 | 未认证 | 缺少JWT或JWT过期 |
| 403 | 无权限 | 租户ID不匹配、租户已禁用 |
| 429 | 限流 | 请求频率超限 |
| 500 | 内部错误 | 未预期异常 |

### 业务错误码 / Business Error Codes

| code | message | 场景 |
|------|---------|------|
| 400 | Insufficient stock for product | 库存不足 |
| 400 | Cannot transition from PENDING_PAYMENT to ... | 非法订单状态流转 |
| 400 | Order must contain at least one item | 空订单 |
| 401 | Missing or invalid Authorization header | 未传JWT |
| 404 | Product not found / Order not found | 资源不存在 |
| 429 | Too many orders, please slow down | 用户级限流 |
| 429 | Please try again later | 分布式锁获取失败 |
| 429 | Account temporarily locked | 登录失败超限 |
| 403 | Tenant disabled, access denied | 租户已停用 |
| 403 | Tenant ID mismatch between token and request header | JWT租户与请求头不一致 |

---

## 9. 限流策略 / Rate Limiting

### 网关层（Spring Cloud Gateway RequestRateLimiter）

| API分组 | 令牌填充速率 | 突发容量 | 维度 |
|---------|-------------|----------|------|
| 租户管理 | 50 QPS | 100 | 租户 |
| 商品服务 | 100 QPS | 200 | 租户 |
| 购物车 | 50 QPS | 100 | 用户 |
| 订单服务 | 30 QPS | 60 | 用户 |
| 用户服务 | 50 QPS | 100 | 租户 |

### 业务层（Redisson RRateLimiter）

| 限流点 | 速率 | 实现 |
|--------|------|------|
| 用户下单 | 5 QPS | `checkUserRate()` |
| 全局限流 | 100 QPS | `checkGlobalRate()` |
| 单品抢购 | 1 QPS/用户/商品 | `checkProductRate()` |
| 登录-IP | 10次/分钟 | Redis INCR + EXPIRE |
| 登录-账号 | 5次/15分钟 | Redis INCR + EXPIRE |

---

## Swagger UI

| 服务 | Swagger地址 |
|------|-------------|
| API Gateway | http://localhost:8080/swagger-ui.html |
| 租户管理 | http://localhost:8081/swagger-ui.html |
| 商品服务 | http://localhost:8082/swagger-ui.html |
| 购物车 | http://localhost:8083/swagger-ui.html |
| 订单服务 | http://localhost:8084/swagger-ui.html |
| 用户服务 | http://localhost:8085/swagger-ui.html |
