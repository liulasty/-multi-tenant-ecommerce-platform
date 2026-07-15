# 订单生命周期业务文档 (Order Lifecycle)

## 一、概述

本文档定义多租户电商平台的订单全生命周期管理规范，涵盖状态定义、流转规则、业务约束及技术实现方案。

---

## 二、订单状态定义

订单状态由 `OrderStatus` 枚举定义，共 7 种状态：

| 编码 | 枚举值 | 说明 | 含义 |
|------|--------|------|------|
| 0 | `PENDING_PAYMENT` | 待支付 | 订单已创建，等待买家付款 |
| 1 | `PAID` | 已支付 | 买家已完成付款 |
| 2 | `SHIPPED` | 已发货 | 商家已发货 |
| 3 | `COMPLETED` | 已完成 | 买家确认收货完成 |
| 4 | `CANCELLED` | 已取消 | 订单已取消（终态） |
| 5 | `REFUNDING` | 退款中 | 买家申请退款处理中 |
| 6 | `REFUNDED` | 已退款 | 退款已完成（终态） |

---

## 三、状态流转规则

### 3.1 完整状态机

```
                 ┌──────────────────────────────────────────┐
                 │                                          │
                 ▼                                          │
  ┌──────────┐   ┌────────┐   ┌──────────┐   ┌────────────┐ │
  │PENDING   │──▶│  PAID   │──▶│ SHIPPED  │──▶│ COMPLETED  │ │
  │_PAYMENT  │   │  (1)    │   │  (2)     │   │   (3)      │ │
  │   (0)    │   └───┬────┘   └──────────┘   └─────┬──────┘ │
  └──┬───┬───┘       │                              │       │
     │   │           ├──────────────────────┐        │       │
     │   │           ▼                      ▼        ▼       │
     │   │      ┌──────────┐          ┌──────────┐       │
     │   └─────▶│ CANCELLED│          │REFUNDING │       │
     │          │   (4)    │          │   (5)    │       │
     │          └──────────┘          └────┬─────┘       │
     │                                     │             │
     │                                     ▼             │
     │                               ┌──────────┐        │
     │                               │ REFUNDED │        │
     │                               │   (6)    │────────┘
     │                               └──────────┘
     │
     └── 超过30分钟未支付 → 自动取消 ──▶ CANCELLED (4)
```

### 3.2 流转矩阵

| 当前状态 ↓ / 目标状态 → | 0 | 1 | 2 | 3 | 4 | 5 | 6 |
|---------------------------|---:|---:|---:|---:|---:|---:|---:|
| **0 PENDING_PAYMENT** | - | ✅ | ❌ | ❌ | ✅ | ❌ | ❌ |
| **1 PAID** | ❌ | - | ✅ | ❌ | ✅ | ✅ | ❌ |
| **2 SHIPPED** | ❌ | ❌ | - | ✅ | ❌ | ❌ | ❌ |
| **3 COMPLETED** | ❌ | ❌ | ❌ | - | ❌ | ✅ | ❌ |
| **4 CANCELLED** | ❌ | ❌ | ❌ | ❌ | - | ❌ | ❌ |
| **5 REFUNDING** | ❌ | ❌ | ❌ | ❌ | ❌ | - | ✅ |
| **6 REFUNDED** | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | - |

### 3.3 流转约束

1. **PENDING_PAYMENT (0)**：可流转到 PAID（付款）或 CANCELLED（取消）
2. **PAID (1)**：可流转到 SHIPPED（发货）、CANCELLED（取消）、REFUNDING（申请退款）
3. **SHIPPED (2)**：只能流转到 COMPLETED（确认收货）
4. **COMPLETED (3)**：只能流转到 REFUNDING（售后退款）
5. **CANCELLED (4)**：终态，不可流转
6. **REFUNDING (5)**：只能流转到 REFUNDED（退款完成）
7. **REFUNDED (6)**：终态，不可流转
8. **禁止**：状态不变（相同状态码流转）返回错误
9. **禁止**：跳状态流转（如从 PENDING_PAYMENT 直接到 SHIPPED）

---

## 四、订单编号规则

**格式**：`yyyyMMdd` + 8位随机数字

```
2024071412345678
├────────┴────────┘
  日期部分          随机部分
```

- 日期部分：订单创建日期，如 `20240714`
- 随机部分：8 位数字，0-99999999，前面补零
- 全局唯一性：日期 + 随机数，碰撞概率极低

**实现**：`String.format("%08d", ThreadLocalRandom.current().nextInt(100000000))`

---

## 五、字段说明

### 5.1 订单主表 (orders)

| 字段 | 类型 | 说明 | 约束 |
|------|------|------|------|
| id | BIGINT | 主键 | AUTO_INCREMENT |
| order_no | VARCHAR(50) | 订单号 | UNIQUE, NOT NULL |
| user_id | BIGINT | 买家用户ID | NOT NULL, INDEX |
| total_amount | DECIMAL(10,2) | 订单总金额 | NOT NULL |
| status | TINYINT | 订单状态 (0-6) | NOT NULL, INDEX |
| receiver_name | VARCHAR(100) | 收货人姓名 | |
| receiver_phone | VARCHAR(20) | 收货人电话 | |
| receiver_address | VARCHAR(500) | 收货地址 | |
| remark | VARCHAR(500) | 订单备注 | |
| payment_time | DATETIME | 付款时间 | |
| ship_time | DATETIME | 发货时间 | |
| complete_time | DATETIME | 完成时间 | |
| cancel_time | DATETIME | 取消时间 | |
| create_time | DATETIME | 创建时间 | NOT NULL |
| update_time | DATETIME | 更新时间 | NOT NULL |

### 5.2 订单明细表 (order_item)

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT | 主键 |
| order_id | BIGINT | 订单ID, FK |
| product_id | BIGINT | 商品ID |
| product_name | VARCHAR(200) | 商品名（快照） |
| product_image | VARCHAR(500) | 商品图片（快照） |
| price | DECIMAL(10,2) | 下单时单价 |
| quantity | INT | 数量 |
| subtotal | DECIMAL(10,2) | 小计 = price × quantity |

---

## 六、关键业务规则

### 6.1 下单

1. 用户必须已登录（JWT 认证）
2. 请求头必须携带 `X-Tenant-Id`
3. 至少包含一个商品，每个商品数量 ≥ 1
4. 收货信息必填（姓名、电话、地址）
5. 创建时自动设置 `status = 0`（PENDING_PAYMENT）
6. 订单总金额 = Σ(单价 × 数量)
7. 下单时锁定库存（locked_stock += quantity, available_stock -= quantity）
8. 分布式锁防止同一用户重复下单
9. 用户级限流（默认 5 QPS）和全局限流（默认 100 QPS）

### 6.2 支付

1. 仅 PENDING_PAYMENT 状态的订单可支付
2. 支付成功后设置 `paymentTime`
3. 实际环境下对接支付网关（当前为模拟）

### 6.3 取消

1. PENDING_PAYMENT 和 PAID 状态的订单可取消
2. 取消后释放对应库存（locked_stock, available_stock 恢复）
3. COMPLETED、CANCELLED、REFUNDED 不可取消
4. 超过 30 分钟未支付的订单自动取消

### 6.4 退款

1. PAID、COMPLETED 状态的订单可申请退款
2. 退款完成后释放库存
3. 退款使用补偿机制处理

### 6.5 自动取消

1. 定时任务 `OrderTimerService.autoCancelExpiredOrders()` 每分钟执行
2. 查询 `status=0 AND createTime < now - 30min` 的订单
3. 自动取消并释放库存
4. 兜底机制：RabbitMQ 延迟消息（DLQ）自动取消

---

## 七、数据一致性保障

### 7.1 「订单创建 + 库存锁定」原子性

```
@Transactional(rollbackFor = Exception.class)
Order createOrder() {
    1. INSERT INTO orders          ← DB 操作
    2. INSERT INTO order_item      ← DB 操作
    3. UPDATE inventory SET ...    ← DB 操作（同事务）
    4. Redis ZSet 添加             ← 缓存操作（允许最终一致）
    5. MQ 发送消息                  ← 异步通知（允许失败）
}
```

- 步骤 1-3 在同一数据库事务内，保证原子性
- 步骤 4-5 在事务外执行，失败不影响核心数据
- 定时任务作为补偿机制兜底

### 7.2 库存一致性

| 库存字段 | 含义 | 计算公式 |
|----------|------|----------|
| total_stock | 总库存 | 初始值 |
| locked_stock | 已锁定（未支付订单占用） | = total_stock - available_stock |
| available_stock | 可用库存 | 剩余可售数量 |

**库存变更规则**：
- 下单锁定：locked_stock += qty, available_stock -= qty
- 取消释放：locked_stock -= qty, available_stock += qty
- 确认扣减：total_stock -= qty, locked_stock -= qty

---

## 八、热点数据缓存策略

近 30 天的订单为热点数据，使用 Redis ZSet 缓存：

```
KEY: {tenantId}:orders:hot:{userId}
MEMBER: orderNo (订单号)
SCORE: 创建时间戳 (用于排序)
```

- 下单时写入 ZSet
- 状态更新时刷新 ZSet score
- 查询近期订单时优先读 ZSet（Redis），降级到 DB
- TTL：30 天

---

## 九、异常处理

| 场景 | 异常 | HTTP 状态码 | 处理方式 |
|------|------|-------------|----------|
| 重复下单 | LockAcquisitionException | 429 | "Please try again later" |
| 频率超限 | RateLimitExceededException | 429 | "Too many orders, please slow down" |
| 库存不足 | BusinessException | 200 (code=400) | 事务回滚 |
| 非法状态流转 | BusinessException | 200 (code=400) | 返回错误消息 |
| 订单不存在 | BusinessException | 200 (code=404) | "Order not found" |
| 缺租户头 | BusinessException | 200 (code=401) | "Tenant context not set" |
