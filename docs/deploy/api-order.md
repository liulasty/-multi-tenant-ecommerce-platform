# 订单服务 — API 接口文档

> 服务端口：8084 | 所属模块：order-service
> Controller：OrderController

---

## 公共说明

### 统一返回结构

```json
{
  "code": 200,
  "message": "Success",
  "data": { ... },
  "timestamp": 1784097000000
}
```

### 通用请求头

| Header | 必填 | 说明 |
|--------|------|------|
| `X-Tenant-Id` | 是 | 租户 ID |
| `Authorization` | 是 | `Bearer {JWT}` |
| `X-User-Id` | 由网关注入 | JWT subject 中的用户 ID |

### 全局错误码

| code | 说明 |
|------|------|
| 200 | 成功 |
| 400 | 参数错误 / 库存不足 / 非法状态流转 |
| 401 | 未认证 / 无 X-User-Id |
| 404 | 订单不存在 |
| 429 | 下单过于频繁（限流）|
| 500 | 服务器内部错误 |

---

## 订单状态机

```
PENDING_PAYMENT(0) ──→ PAID(1) ──→ SHIPPED(2) ──→ COMPLETED(3)
                          │                              │
                          │                              ▼
                          │                       REFUNDING(5) ──→ REFUNDED(6)
                          │
                          ▼
                    CANCELLED(4)
```

| from | to | 条件 |
|------|----|------|
| PENDING_PAYMENT(0) | PAID(1) | 用户支付 |
| PENDING_PAYMENT(0) | CANCELLED(4) | 手动取消 / 超时自动取消 |
| PAID(1) | SHIPPED(2) | 商家发货 |
| PAID(1) | CANCELLED(4) | 未发货前取消 |
| PAID(1) | REFUNDING(5) | 申请退款 |
| SHIPPED(2) | COMPLETED(3) | 确认收货 |
| COMPLETED(3) | REFUNDING(5) | 售后退款 |
| REFUNDING(5) | REFUNDED(6) | 退款完成 |

---

## 订单 — OrderController

#### 1. 创建订单

- **请求方式**：`POST`
- **访问地址**：`/api/orders`
- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `userId` | Long | 否 | 用户 ID（由服务端从 X-User-Id 头获取）|
| `receiverName` | String | 是 | 收货人姓名 |
| `receiverPhone` | String | 是 | 收货人电话 |
| `receiverAddress` | String | 是 | 收货地址 |
| `remark` | String | 否 | 订单备注 |
| `items` | List\<OrderItemDTO\> | 是 | 订单商品列表 |

**OrderItemDTO**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |
| `productName` | String | 否 | 商品名称 |
| `productImage` | String | 否 | 商品图片 URL |
| `price` | BigDecimal | 是 | 单价（正数）|
| `quantity` | Integer | 是 | 数量（≥1）|

- **响应**：`Result<OrderVO>`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "orderNo": "2026071535911678",
    "userId": 1,
    "totalAmount": 250.00,
    "statusCode": 0,
    "statusDesc": "PENDING_PAYMENT",
    "receiverName": "Test Receiver",
    "receiverPhone": "13800138000",
    "receiverAddress": "123 Test St",
    "remark": "Test order",
    "items": [
      {
        "id": 1,
        "productId": 1001,
        "productName": "Test Product A",
        "price": 100.00,
        "quantity": 2,
        "subtotal": 200.00
      }
    ],
    "paymentTime": null,
    "shipTime": null,
    "completeTime": null,
    "cancelTime": null,
    "createTime": "2026-07-15T06:30:00",
    "updateTime": "2026-07-15T06:30:00"
  }
}
```

- **业务说明**：
  1. **分布式锁**：`Redisson` 锁 `order:create:{userId}`（wait 3s, lease 10s），防止重复下单
  2. **限流**：用户级 5 QPS + 全局 100 QPS（`OrderRateLimiter`）
  3. **库存扣减**：原子 SQL `UPDATE inventory SET available_stock -= ?, locked_stock += ? WHERE product_id = ? AND available_stock >= ?`，不足时抛 400 异常
  4. **持久化**：订单写入 MySQL（`orders` + `order_item`），同一事务内完成
  5. **热数据**：订单号写入 Redis ZSet `{tenantId}:orders:hot:{userId}`（30 天 TTL）
  6. **MQ 事件**：发布 `order.created` 事件 + `order.delay.check`（TTL 30min，到期间自动取消）

---

#### 2. 根据 ID 查询订单

- **请求方式**：`GET`
- **访问地址**：`/api/orders/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 订单主键 ID |

- **响应**：`Result<OrderVO>` — 含完整的商品明细 `items`

---

#### 3. 根据订单号查询

- **请求方式**：`GET`
- **访问地址**：`/api/orders/no/{orderNo}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `orderNo` | String | 是 | 订单号（格式：`yyyyMMdd` + 8 位随机数）|

- **响应**：`Result<OrderVO>`

---

#### 4. 分页查询用户订单

- **请求方式**：`GET`
- **访问地址**：`/api/orders/page`
- **查询参数**：

| 参数名 | 类型 | 必填 | 默认值 | 说明 |
|--------|------|------|--------|------|
| `pageNum` | int | 否 | 1 | 页码 |
| `pageSize` | int | 否 | 10 | 每页条数 |
| `userId` | Long | 否 | - | 用户 ID 过滤 |
| `status` | Integer | 否 | - | 订单状态过滤 |
| `startDate` | LocalDateTime | 否 | - | 开始时间 |
| `endDate` | LocalDateTime | 否 | - | 结束时间 |

- **响应**：`Result<PageResponse<OrderVO>>`

```json
{
  "code": 200,
  "data": {
    "total": 1,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 1,
    "list": [ { "orderNo": "2026071535911678", ... } ]
  }
}
```

---

#### 5. 更新订单状态（状态机流转）

- **请求方式**：`PUT`
- **访问地址**：`/api/orders/{orderNo}/status`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `orderNo` | String | 是 | 订单号 |

- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `newStatus` | Integer | 是 | 目标状态码（参见状态机）|
| `remark` | String | 否 | 操作备注 |

- **状态机校验**：`validateStatusTransition()` 枚举所有合法流转，非法返回 400 错误
- **自动操作**：CANCELLED/REFUNDED 时自动释放库存；PAID 时记录支付时间；SHIPPED/COMPLETED 时记录相应时间戳
- **响应**：`Result<OrderVO>`

---

#### 6. 取消订单

- **请求方式**：`POST`
- **访问地址**：`/api/orders/{orderNo}/cancel`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `orderNo` | String | 是 | 订单号 |

- **业务说明**：
  - 可取消状态：PENDING_PAYMENT / PAID / REFUNDING
  - 不可取消状态：COMPLETED / CANCELLED / REFUNDED（返回 400）
  - 取消后自动释放所有商品库存（原子 SQL `releaseStock`）
- **响应**：`Result<OrderVO>` — 状态变为 `CANCELLED(4)`

---

#### 7. 支付订单

- **请求方式**：`POST`
- **访问地址**：`/api/orders/{orderNo}/pay`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `orderNo` | String | 是 | 订单号 |

- **业务说明**：仅允许 PENDING_PAYMENT 状态订单支付。当前为模拟支付（无真实支付网关对接），设置状态为 PAID 并记录支付时间。
- **响应**：`Result<OrderVO>` — 状态变为 `PAID(1)`

---

#### 8. 查询近期订单（热数据优先）

- **请求方式**：`GET`
- **访问地址**：`/api/orders/recent?userId=1&page=1&size=10`
- **查询参数**：

| 参数名 | 类型 | 必填 | 默认值 | 说明 |
|--------|------|------|--------|------|
| `userId` | Long | 是 | - | 用户 ID |
| `page` | int | 否 | 1 | 页码 |
| `size` | int | 否 | 10 | 每页条数 |

- **响应**：`Result<PageResponse<OrderVO>>`
- **缓存策略**：
  1. 先查 Redis ZSet `{tenantId}:orders:hot:{userId}`（30 天窗口）
  2. 按 ZSet 中的 orderNo 批量查 DB
  3. 保持 ZSet 时间逆序
  4. ZSet 未命中时回退 DB 分页查询

---

## 实体字段参考

### OrderVO

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | Long | 订单 ID |
| `orderNo` | String | 订单号 |
| `userId` | Long | 用户 ID |
| `totalAmount` | BigDecimal | 订单总金额 |
| `statusCode` | Integer | 状态码 |
| `statusDesc` | String | 状态描述 |
| `receiverName` | String | 收货人 |
| `receiverPhone` | String | 收货电话 |
| `receiverAddress` | String | 收货地址 |
| `remark` | String | 备注 |
| `items` | List\<OrderItemVO\> | 订单商品明细 |
| `paymentTime` | LocalDateTime | 支付时间 |
| `shipTime` | LocalDateTime | 发货时间 |
| `completeTime` | LocalDateTime | 完成时间 |
| `cancelTime` | LocalDateTime | 取消时间 |
| `createTime` / `updateTime` | LocalDateTime | 时间戳 |

### OrderItemVO

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | Long | 明细 ID |
| `productId` | Long | 商品 ID |
| `productName` | String | 商品名称 |
| `productImage` | String | 商品图片 |
| `price` | BigDecimal | 单价 |
| `quantity` | Integer | 数量 |
| `subtotal` | BigDecimal | 小计 |

### OrderPageRequest (extends PageRequest)

| 字段 | 类型 | 说明 |
|------|------|------|
| `pageNum` | int | 页码 |
| `pageSize` | int | 每页条数 |
| `userId` | Long | 用户 ID 过滤 |
| `status` | Integer | 状态过滤 |
| `startDate` | LocalDateTime | 开始时间 |
| `endDate` | LocalDateTime | 结束时间 |

### OrderStatus 枚举

| code | name | 说明 |
|------|------|------|
| 0 | PENDING_PAYMENT | 待支付 |
| 1 | PAID | 已支付 |
| 2 | SHIPPED | 已发货 |
| 3 | COMPLETED | 已完成 |
| 4 | CANCELLED | 已取消 |
| 5 | REFUNDING | 退款中 |
| 6 | REFUNDED | 已退款 |
