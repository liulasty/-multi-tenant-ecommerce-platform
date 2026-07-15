# 下单接口测试文档 (Order API Test Document)

## 概述

本文档对订单微服务（order-service，端口 8084）的下单相关 API 进行完整测试覆盖，包括功能测试、异常场景测试、并发测试和集成测试。

---

## 测试环境

| 项目 | 值 |
|------|-----|
| 服务地址 | `http://localhost:8084/api/orders`（直连）/ `http://localhost:8080/api/orders`（网关） |
| 请求头 | `X-Tenant-Id: test-tenant-001` |
| 请求头 | `Content-Type: application/json` |
| 数据库 | MySQL 8.0 `tenant_platform` 库 |
| Redis | 本地 6379 |
| RabbitMQ | 本地 5672（可选） |

---

## 1. 创建订单 (POST /api/orders)

### 1.1 正常场景

#### TC-ORDER-001: 创建普通商品订单成功

**目的**：验证正常创建订单流程

**请求**：
```
POST /api/orders
X-Tenant-Id: test-tenant-001
Content-Type: application/json

{
  "receiverName": "张三",
  "receiverPhone": "13800138000",
  "receiverAddress": "北京市朝阳区建国路88号",
  "remark": "请尽快发货",
  "items": [
    {
      "productId": 1001,
      "productName": "iPhone 15 Pro",
      "productImage": "https://example.com/img/iphone15.png",
      "price": 8999.00,
      "quantity": 1
    },
    {
      "productId": 2001,
      "productName": "手机保护壳",
      "productImage": "https://example.com/img/case.png",
      "price": 99.00,
      "quantity": 2
    }
  ]
}
```

**预期响应**：
```
HTTP/1.1 200 OK

{
  "code": 200,
  "message": "Success",
  "data": {
    "id": 1,
    "orderNo": "2024071412345678",
    "userId": 12345,
    "totalAmount": 9197.00,
    "statusCode": 0,
    "statusDesc": "PENDING_PAYMENT",
    "receiverName": "张三",
    "receiverPhone": "13800138000",
    "receiverAddress": "北京市朝阳区建国路88号",
    "remark": "请尽快发货",
    "items": [
      {
        "id": 1,
        "productId": 1001,
        "productName": "iPhone 15 Pro",
        "productImage": "https://example.com/img/iphone15.png",
        "price": 8999.00,
        "quantity": 1,
        "subtotal": 8999.00
      },
      {
        "id": 2,
        "productId": 2001,
        "productName": "手机保护壳",
        "productImage": "https://example.com/img/case.png",
        "price": 99.00,
        "quantity": 2,
        "subtotal": 198.00
      }
    ],
    "paymentTime": null,
    "shipTime": null,
    "completeTime": null,
    "cancelTime": null,
    "createTime": "2024-07-14T10:30:00",
    "updateTime": "2024-07-14T10:30:00"
  },
  "timestamp": 1720931400000
}
```

**验证点**：
- [ ] 返回 HTTP 200
- [ ] `orderNo` 格式为 `yyyyMMdd` + 8位随机数字
- [ ] `statusCode` = 0（PENDING_PAYMENT）
- [ ] `totalAmount` = 单价×数量 的总和（8999×1 + 99×2 = 9197.00）
- [ ] `items` 列表包含两个商品条目，subtotal 计算正确
- [ ] 数据库 `orders` 表生成对应记录
- [ ] 数据库 `order_item` 表生成对应明细记录
- [ ] Redis ZSet `{tenantId}:orders:hot:{userId}` 中添加了该 orderNo
- [ ] 库存表中对应商品的 locked_stock 增加，available_stock 减少
- [ ] RabbitMQ 发送了 order.created 事件（如启用 MQ）

#### TC-ORDER-002: 创建单商品订单成功

**目的**：验证最小粒度订单（仅一个商品）

**请求**：
```json
{
  "receiverName": "李四",
  "receiverPhone": "13900139000",
  "receiverAddress": "上海市浦东新区陆家嘴",
  "items": [
    {
      "productId": 3001,
      "productName": "无线耳机",
      "price": 1299.00,
      "quantity": 1
    }
  ]
}
```

**预期**：
- HTTP 200，总金额 1299.00，状态 PENDING_PAYMENT

#### TC-ORDER-003: 订单含备注信息

**目的**：验证备注字段正确存储和返回

**请求**：带 remark 字段的完整请求

**预期**：
- 响应中的 `remark` 字段与请求一致

### 1.2 参数验证异常

#### TC-ORDER-004: 缺少收货人姓名

**请求**：
```json
{
  "receiverPhone": "13800138000",
  "receiverAddress": "北京市",
  "items": [{"productId": 1, "price": 100, "quantity": 1}]
}
```

**预期响应**：
```
HTTP/1.1 200 OK
{
  "code": 400,
  "message": "Receiver name is required",
  "data": null,
  "timestamp": 1720931400000
}
```

#### TC-ORDER-005: 缺少收货人电话

**请求**：缺少 `receiverPhone` 字段

**预期**：`code` = 400，`message` 包含 "Receiver phone is required"

#### TC-ORDER-006: 缺少收货地址

**请求**：缺少 `receiverAddress` 字段

**预期**：`code` = 400

#### TC-ORDER-007: 商品列表为空

**请求**：
```json
{
  "receiverName": "张三",
  "receiverPhone": "13800138000",
  "receiverAddress": "北京市",
  "items": []
}
```

**预期**：返回 `BAD_REQUEST`，消息 "Order must contain at least one item"

#### TC-ORDER-008: 缺少商品列表

**请求**：不传 `items` 字段

**预期**：`code` = 400，`message` 包含 "Order items are required"

#### TC-ORDER-009: 商品数量为 0

**请求**：
```json
{
  "receiverName": "张三", "receiverPhone": "13800138000",
  "receiverAddress": "北京市",
  "items": [{"productId": 1, "price": 100, "quantity": 0}]
}
```

**预期**：`code` = 400，`message` 包含 "Quantity must be at least 1"

#### TC-ORDER-010: 商品价格为负数

**请求**：`price` = -100

**预期**：`code` = 400，`message` 包含 "Price must be positive"

#### TC-ORDER-011: 商品价格为零

**请求**：`price` = 0

**预期**：`code` = 400，`message` 包含 "Price must be positive"

#### TC-ORDER-012: 缺少商品 ID

**请求**：`items[0]` 中缺少 `productId`

**预期**：`code` = 400

#### TC-ORDER-013: 商品数量为负数

**请求**：`quantity` = -1

**预期**：`code` = 400

### 1.3 业务异常场景

#### TC-ORDER-014: 库存不足

**前置条件**：商品 `PRODUCT_ID` 的 available_stock = 0

**请求**：下单购买该商品

**预期**：
```
HTTP/1.1 200 OK
{
  "code": 400,
  "message": "Insufficient stock for product: PRODUCT_ID",
  ...
}
```

**验证**：
- [ ] 订单未创建（回滚）
- [ ] 库存未变化

#### TC-ORDER-015: 库存不足（部分商品）

**前置条件**：商品 A 库存充足，商品 B 库存不足

**请求**：同时购买 A 和 B

**预期**：
- 事务回滚，A 的库存不锁定
- 返回错误消息 "Insufficient stock for product: {B的ID}"

#### TC-ORDER-016: 缺少 X-Tenant-Id 请求头

**请求**：不传 `X-Tenant-Id` 头

**预期**：
- 可能返回 401（网关拦截）或 500（TenantContext 为 null）
- TenantContextFilter 未设置 tenantId 时，getCurrentUserId 抛出 UNAUTHORIZED 异常

---

## 2. 查询订单

### 2.1 按 ID 查询 (GET /api/orders/{id})

#### TC-ORDER-101: 查询存在的订单

**目的**：验证按 ID 查询订单

**请求**：`GET /api/orders/1`

**预期**：
- HTTP 200，返回订单完整信息，包含 items 列表

#### TC-ORDER-102: 查询不存在的订单

**请求**：`GET /api/orders/99999`

**预期**：
```
HTTP/1.1 200 OK
{
  "code": 404,
  "message": "Order not found: 99999",
  ...
}
```

### 2.2 按单号查询 (GET /api/orders/no/{orderNo})

#### TC-ORDER-103: 按单号查询已存在的订单

**请求**：`GET /api/orders/no/2024071412345678`

**预期**：
- HTTP 200，订单信息完整

#### TC-ORDER-104: 按单号查询不存在的订单

**请求**：`GET /api/orders/no/NONEXISTENT`

**预期**：
- `code` = 404

### 2.3 分页查询 (GET /api/orders/page)

#### TC-ORDER-105: 分页查询全部订单

**请求**：`GET /api/orders/page?pageNum=1&pageSize=10`

**预期**：
```json
{
  "code": 200,
  "data": {
    "total": 50,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 5,
    "list": [...]
  }
}
```

#### TC-ORDER-106: 按用户 ID 过滤

**请求**：`GET /api/orders/page?userId=12345&pageNum=1&pageSize=10`

**预期**：仅返回该用户的订单

#### TC-ORDER-107: 按订单状态过滤

**请求**：`GET /api/orders/page?status=0&pageNum=1&pageSize=10`

**预期**：仅返回 PENDING_PAYMENT（status=0）的订单

#### TC-ORDER-108: 按时间范围过滤

**请求**：`GET /api/orders/page?startDate=2024-07-01T00:00:00&endDate=2024-07-14T23:59:59&pageNum=1&pageSize=10`

**预期**：仅返回指定时间范围内的订单

#### TC-ORDER-109: 组合过滤

**请求**：同时使用 userId + status + startDate + endDate 过滤

**预期**：所有过滤条件叠加生效

### 2.4 近期订单查询 (GET /api/orders/recent)

#### TC-ORDER-110: 查询近期订单（命中 Redis ZSet 缓存）

**前置**：用户 12345 有近 30 天内的订单，已存入 Redis ZSet

**请求**：`GET /api/orders/recent?userId=12345&page=1&size=10`

**预期**：
- 从 Redis ZSet 返回分页结果
- 订单按时间倒序排列
- `total` 返回 ZSet 中的总数

#### TC-ORDER-111: 近期订单查询（缓存未命中，回退 DB）

**前置**：用户 12345 的 Redis ZSet 已过期（超过 30 天未访问）

**请求**：`GET /api/orders/recent?userId=12345&page=1&size=10`

**预期**：
- 降级至 MySQL 分页查询
- 返回正确的分页结果

#### TC-ORDER-112: 近期订单查询 - 用户无订单

**请求**：`GET /api/orders/recent?userId=99999&page=1&size=10`

**预期**：空列表，total = 0

---

## 3. 订单状态变更

### 3.1 支付订单 (POST /api/orders/{orderNo}/pay)

#### TC-ORDER-201: 支付待支付订单成功

**前置**：订单状态为 PENDING_PAYMENT（0）

**请求**：`POST /api/orders/2024071412345678/pay`

**预期**：
- `statusCode` 变为 1（PAID）
- `paymentTime` 不为 null
- 数据库状态更新为 PAID

#### TC-ORDER-202: 支付已支付的订单（重复支付）

**前置**：订单状态已为 PAID

**请求**：`POST /api/orders/{orderNo}/pay`

**预期**：
- `code` = 400
- message 包含 "not in PENDING_PAYMENT state"

#### TC-ORDER-203: 支付已取消的订单

**前置**：订单已取消

**预期**：返回 400 错误

#### TC-ORDER-204: 支付已完成的订单

**前置**：订单已完成

**预期**：返回 400 错误

### 3.2 取消订单 (POST /api/orders/{orderNo}/cancel)

#### TC-ORDER-205: 取消待支付订单

**前置**：订单为 PENDING_PAYMENT

**请求**：`POST /api/orders/2024071412345678/cancel`

**预期**：
- `statusCode` = 4（CANCELLED）
- `cancelTime` 不为 null
- 库存释放：locked_stock 减少，available_stock 增加
- （如启用 MQ）发送订单取消通知

#### TC-ORDER-206: 取消已支付的订单

**前置**：订单为 PAID

**请求**：取消该订单

**预期**：
- 取消成功，进入 CANCELLED 状态
- 库存释放

#### TC-ORDER-207: 取消已完成的订单

**前置**：订单为 COMPLETED

**预期**：
- 返回 400，消息 "Order cannot be cancelled in its current state"

#### TC-ORDER-208: 取消已取消的订单（重复取消）

**前置**：订单已 CANCELLED

**预期**：
- 返回 400

### 3.3 更新订单状态 (PUT /api/orders/{orderNo}/status)

#### TC-ORDER-209: 有效状态流转：待支付→已支付

**请求体**：`{"newStatus": 1}`

**预期**：成功，statusCode = 1

#### TC-ORDER-210: 有效状态流转：已支付→已发货

**前置**：订单 PAID
**请求体**：`{"newStatus": 2}`

**预期**：成功，statusCode = 2，shipTime 不为 null

#### TC-ORDER-211: 有效状态流转：已发货→已完成

**前置**：订单 SHIPPED
**请求体**：`{"newStatus": 3}`

**预期**：成功，completeTime 不为 null

#### TC-ORDER-212: 有效状态流转：已完成→退款中

**前置**：订单 COMPLETED
**请求体**：`{"newStatus": 5}`

**预期**：成功，statusCode = 5

#### TC-ORDER-213: 有效状态流转：退款中→已退款

**前置**：订单 REFUNDING
**请求体**：`{"newStatus": 6}`

**预期**：成功，statusCode = 6，库存释放

#### TC-ORDER-214: 无效状态流转：待支付→已发货（跳过支付）

**请求体**：`{"newStatus": 2}`

**预期**：返回 400

#### TC-ORDER-215: 无效状态流转：待支付→已完成

**请求体**：`{"newStatus": 3}`

**预期**：返回 400

#### TC-ORDER-216: 无效状态流转：已取消→已支付

**前置**：订单为 CANCELLED
**请求体**：`{"newStatus": 1}`

**预期**：返回 400

#### TC-ORDER-217: 状态不变（相同状态）

**前置**：订单为 PENDING_PAYMENT
**请求体**：`{"newStatus": 0}`

**预期**：返回 400，"Order is already in status: PENDING_PAYMENT"

#### TC-ORDER-218: 更新状态时附备注

**请求体**：`{"newStatus": 1, "remark": "线下转账支付"}`

**预期**：状态更新，remark 写入

#### TC-ORDER-219: 订单不存在时更新状态

**请求体**：`{"orderNo": "NONEXISTENT", "newStatus": 1}`

**预期**：404

---

## 4. 并发与分布式锁测试

### 4.1 重复下单防护

#### TC-ORDER-301: 同一用户快速重复下单

**目的**：验证分布式锁防止重复下单

**操作**：对同一用户并发发送 3 个创建订单请求（相同商品）

**预期**：
- 仅 1 个请求成功创建订单
- 其他 2 个请求返回 `LockAcquisitionException`："Please try again later"
- 库存只扣减一次

**验证**：
- [ ] 数据库 orders 表仅 1 条记录
- [ ] 库存 locked_stock 仅增加 1 次

### 4.2 库存超卖防护

#### TC-ORDER-302: 库存仅 1 件时多人并发下单

**前置**：商品库存 available_stock = 1

**操作**：10 个并发线程同时下单购买该商品

**预期**：
- 仅 1 个订单创建成功
- 其余 9 个返回库存不足错误
- 最终库存 available_stock = 0, locked_stock = 1

### 4.3 限流

#### TC-ORDER-303: 用户下单频率超限

**前置**：`order.rate-limit.user-max-per-second = 5`

**操作**：同一用户在 1 秒内发送 6 个下单请求

**预期**：
- 前 5 个请求正常处理
- 第 6 个请求返回 `RateLimitExceededException`："Too many orders, please slow down"
- HTTP 状态码 429（由 GlobalExceptionHandler 处理）

**验证**：Redis RRateLimiter 中 `{tenantId}:lock:ratelimit:user:{userId}` 限流生效

#### TC-ORDER-304: 全局 QPS 限流

**前置**：`order.rate-limit.global-max-per-second = 100`

**操作**：模拟超过 100 QPS 的请求

**预期**：
- 超出部分返回限流错误
- 消息 "System is busy, please try again later"

---

## 5. 超时未支付自动取消

#### TC-ORDER-401: 订单超时自动取消

**前置**：`order.payment-timeout-minutes = 30`（为测试可改为 1 分钟）

**步骤**：
1. 创建订单，状态 PENDING_PAYMENT
2. 等待配置的超时时间
3. `OrderTimerService.autoCancelExpiredOrders()` 定时任务（每分钟执行）扫描到该订单

**预期**：
- 订单状态变为 CANCELLED
- `cancelTime` 被设置
- 库存释放

#### TC-ORDER-402: 超时机制不处理已支付订单

**前置**：订单已 PAID

**操作**：等待超过超时时间

**预期**：
- 订单状态不变，仍为 PAID
- scheduled 任务只处理 PENDING_PAYMENT 状态的订单

---

## 6. RabbitMQ 异步处理测试

#### TC-ORDER-501: 下单后 MQ 消息发送

**前置**：RabbitMQ 已启用（`spring.rabbitmq.enabled=true`）

**操作**：创建订单

**预期**：
- `OrderEventPublisher.publishOrderCreated()` 发送消息到 `order.created.queue`
- `OrderEventConsumer.handleOrderCreated()` 消费消息，记录日志

#### TC-ORDER-502: MQ 不可用降级

**前置**：RabbitMQ 未启动

**操作**：创建订单

**预期**：
- 订单创建成功（核心业务不受 MQ 影响）
- `publishOrderCreated` 捕获异常并记录错误日志
- 业务数据一致（无丢失）

#### TC-ORDER-503: 延迟消息自动取消

**前置**：RabbitMQ 已启用

**操作**：创建订单，等待 30 分钟（payment-timeout-minutes）

**预期**：
- `publishOrderDelayCheck` 发送 TTL 为 30 分钟的延迟消息
- 消息过期后进入 DLQ
- `OrderDelayConsumer` 消费，若订单仍为 PENDING_PAYMENT，自动取消
- `OrderTimerService` 作为兜底补偿机制

---

## 7. 分布式事务测试

#### TC-ORDER-601: 下单过程异常回滚

**目的**：验证「订单创建 + 库存扣减」的原子性

**操作**：在 `createOrder` 事务中模拟异常（如库存扣减失败）

**预期**：
- 事务回滚，orders 表无新增记录
- order_item 表无新增记录
- 库存 unchanged

#### TC-ORDER-602: 库存扣减失败时订单回滚

**前置**：商品 ID 不存在

**请求**：创建订单，items 中包含不存在的 productId

**预期**：
- `updateStockLock` 更新影响行数为 0
- 抛出 BusinessException
- 事务回滚，订单不创建

---

## 8. Redis 缓存测试

#### TC-ORDER-701: 热数据 ZSet 缓存写入

**操作**：创建订单

**验证**：
- [ ] Redis KEY `{tenantId}:orders:hot:{userId}` 存在
- [ ] ZSet member 为 orderNo
- [ ] score 为创建时间戳
- [ ] TTL 为 30 天

#### TC-ORDER-702: 订单状态更新后 ZSet 缓存刷新

**操作**：更新订单状态

**验证**：
- [ ] 如果 ZSet 存在，score 更新为当前时间戳（ZSet 排序更新）

#### TC-ORDER-703: 近期订单优先查缓存

**操作**：`GET /api/orders/recent`

**验证**：
- [ ] 请求命中 Redis ZSet
- [ ] 不会触发 DB 查询（通过日志确认）
- [ ] 返回结果正确

---

## 9. 安全测试

#### TC-ORDER-801: 缺少认证 Token

**请求**：不传 `Authorization` 头

**预期**：
- 网关返回 401 或 403（取决于网关配置）
- 如果绕过网关直连 service，需服务自行校验

#### TC-ORDER-802: 订单号枚举尝试

**操作**：连续请求不同的 orderNo

**验证**：
- 不存在则返回 404，不泄露其他信息
- 不存在的订单号不可用于遍历

---

## 10. 订单状态流转图（完整验证）

| 当前状态 | 可流转目标 | 不可流转 |
|----------|-----------|---------|
| PENDING_PAYMENT (0) | PAID (1), CANCELLED (4) | 其他所有状态 |
| PAID (1) | SHIPPED (2), CANCELLED (4), REFUNDING (5) | PENDING_PAYMENT, COMPLETED, REFUNDED |
| SHIPPED (2) | COMPLETED (3) | 其他所有状态 |
| COMPLETED (3) | REFUNDING (5) | 其他所有状态 |
| CANCELLED (4) | 无（终态） | 所有状态 |
| REFUNDING (5) | REFUNDED (6) | 其他所有状态 |
| REFUNDED (6) | 无（终态） | 所有状态 |

---

## 11. 测试数据准备脚本

```sql
-- 插入测试商品和库存
INSERT INTO product (id, product_name, price, status) VALUES (1001, 'iPhone 15 Pro', 8999.00, 1);
INSERT INTO product (id, product_name, price, status) VALUES (2001, '手机保护壳', 99.00, 1);
INSERT INTO inventory (product_id, total_stock, locked_stock, available_stock, version)
VALUES (1001, 100, 0, 100, 0), (2001, 500, 0, 500, 0);
```

---

## 12. 测试结果记录

| 编号 | 名称 | 结果 | 备注 |
|-----|------|------|------|
| TC-ORDER-001 | 创建订单成功 | ✅/❌ | |
| TC-ORDER-002 | 单商品订单 | ✅/❌ | |
| ... | ... | ... | |
