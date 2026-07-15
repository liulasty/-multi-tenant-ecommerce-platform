# 高并发设计文档 (Concurrency Design)

## 一、概述

本文档详细描述多租户电商平台的高并发设计方案，涵盖分布式锁、多级限流、异步解耦、数据一致性等核心技术点。

---

## 二、整体架构

```
                         ┌──────────────────────────────┐
                         │        客户端请求              │
                         └──────────────┬───────────────┘
                                        │
                         ┌──────────────▼───────────────┐
                         │      API Gateway (8080)       │
                         │  ├── 全局限流 (Redis)          │
                         │  ├── 租户鉴权                  │
                         │  └── 路由转发                  │
                         └──────────────┬───────────────┘
                                        │
              ┌─────────────────────────┼─────────────────────────┐
              │                         │                         │
   ┌──────────▼──────────┐  ┌──────────▼──────────┐  ┌──────────▼──────────┐
   │   Product Service   │  │    Order Service     │  │    Cart Service      │
   │       (8082)        │  │       (8084)         │  │       (8083)         │
   │                     │  │                      │  │                      │
   │  ├ 商品编辑锁        │  │  ├ 订单创建锁          │  │  └ Redis Hash 原子   │
   │  ├ 库存扣减锁        │  │  ├ 用户级限流          │  │    操作 (无锁)       │
   │  ├ 缓存穿透防护      │  │  ├ 全局限流            │  │                     │
   │  └ ES/DB 双搜       │  │  ├ MQ 异步解耦         │  │                     │
   │                     │  │  └ 事务 + 补偿         │  │                     │
   └─────────────────────┘  └──────────────────────┘  └─────────────────────┘
```

---

## 三、分布式锁

### 3.1 锁总览

| 锁场景 | 锁 KEY | 等待时间 | 租约时间 | Redisson 实现 |
|--------|--------|----------|----------|---------------|
| 库存扣减 | `{tenant}:lock:inventory:deduct:{productId}` | 3s | 10s | `RLock` |
| 订单创建 | `{tenant}:lock:order:create:{userId}` | 3s | 10s | `RLock` |
| 商品编辑 | `{tenant}:lock:product:edit:{id}` | 3s | 10s | `RedissonLockHelper` |

### 3.2 库存扣减锁

**位置**：`InventoryServiceImpl.lockStock()` / `OrderServiceImpl.lockStock()`

**时序**：
```
线程A                                   线程B
  │                                      │
  ├─ lock("inventory:deduct:1001")       │
  │       ├─ 获取锁成功                   ├─ lock("inventory:deduct:1001")
  │       │                              │       ├─ 获取锁失败（等待）
  │       ├─ UPDATE inventory            │       │
  │       │   SET available=available-1  │       │
  │       │   WHERE product_id=1001      │       │
  │       │   AND available > 0          │       │
  │       │                              │       │
  │       ├─ 影响行数=1 → 成功            │       │
  │       │                              │       │
  │       └─ unlock()                    │       ├─ 获取锁成功
  │                                      │       │
  │                                      │       ├─ UPDATE inventory
  │                                      │       │   WHERE product_id=1001
  │                                      │       │   AND available > 0
  │                                      │       │
  │                                      │       └─ ...
```

**超卖防护 SQL**：
```sql
UPDATE inventory SET locked_stock = locked_stock + #{quantity},
                      available_stock = available_stock - #{quantity},
                      version = version + 1
WHERE product_id = #{productId}
  AND available_stock >= #{quantity}
```

- `available_stock >= #{quantity}` 条件在 SQL 层面保证不超卖
- 结合分布式锁，双重保障

### 3.3 订单创建锁

**位置**：`OrderServiceImpl.createOrder()`

```java
String lockKey = TenantKeyHelper.buildLockKey("order:create:" + userId);
RLock lock = redissonClient.getLock(lockKey);
lock.tryLock(3, 10, TimeUnit.SECONDS);  // 等3秒，锁10秒
```

**防止重复下单**：同一用户同一时刻只能有一个订单在创建中。恶意快速重复点击时，只有第一个请求获得锁，其余快速失败。

### 3.4 商品编辑锁

**位置**：`ProductServiceImpl.updateProduct()`

```java
String lockKey = TenantKeyHelper.buildLockKey("product:edit:" + id);
lockHelper.executeWithLock(lockKey, () -> {
    // 串行执行编辑逻辑
});
```

**防止并发编辑**：多人同时编辑同一商品时，串行执行，避免覆盖。

### 3.5 锁特性

| 特性 | 支持情况 | 说明 |
|------|----------|------|
| 可重入 | ✅ | Redisson RLock 可重入 |
| 自动续期 | ✅ | Watchdog 机制（默认 30s 续期） |
| 超时释放 | ✅ | `leaseTime` 参数控制 |
| 公平性 | ❌ | 非公平锁（默认） |
| 读写分离 | ❌ | 使用互斥锁 |

---

## 四、多级限流

### 4.1 三层防护架构

```
层1: 网关层 (API Gateway)
  ├── RequestRateLimiter (Redis)
  ├── 全局限流：各 API 组独立配额
  └── KEY 维度：租户 ID / 客户端 IP

层2: 应用层 (微服务)
  ├── Redisson RRateLimiter (Redis)
  ├── 用户级限流：5 QPS/用户（下单接口）
  └── 全局限流：100 QPS（下单接口）

层3: 业务层 (登录)
  ├── Redis INCR + TTL
  ├── IP 级：10 次/分钟（登录）
  └── 账号级：5 次/15分钟（登录，超限锁定）
```

### 4.2 网关限流配置

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: order-service
          uri: http://localhost:8084
          predicates:
            - Path=/api/orders/**
          filters:
            - name: RequestRateLimiter
              args:
                key-resolver: "#{@tenantKeyResolver}"
                redis-rate-limiter.replenishRate: 30    # 令牌填充速率
                redis-rate-limiter.burstCapacity: 60    # 突发容量
```

| 路由 | replenishRate | burstCapacity | 维度 |
|------|-------------|---------------|------|
| `/api/admin/**` | 50 | 100 | 租户 |
| `/api/products/**` | 100 | 200 | 租户 |
| `/api/cart/**` | 50 | 100 | 用户 |
| `/api/orders/**` | 30 | 60 | 用户 |
| `/api/auth/**` | 20 | 40 | IP |

### 4.3 业务层限流（RRateLimiter）

```java
// 用户级限流：5 QPS
RRateLimiter userLimiter = redissonClient.getRateLimiter("ratelimit:user:" + userId);
userLimiter.trySetRate(RateType.OVERALL, 5, 1, RateIntervalUnit.SECONDS);
if (!userLimiter.tryAcquire()) {
    throw new RateLimitExceededException("Too many orders, please slow down");
}
```

**特性**：
- 基于 Redis 的分布式令牌桶
- 跨服务实例共享限流状态
- 自动过期清理

### 4.4 限流响应

```json
// HTTP 429 Too Many Requests
{
  "code": 429,
  "message": "Too many orders, please slow down",
  "data": null,
  "timestamp": 1720931400000
}
```

---

## 五、异步解耦 (RabbitMQ)

### 5.1 消息架构

```
┌─────────────┐     ┌───────────────┐     ┌─────────────┐
│ Order       │────▶│ DirectExchange│────▶│ created     │
│ Service     │     │ order.exchange│     │ .queue      │───▶ OrderEventConsumer
│             │     │               │     ├─────────────┤
│             │     │               │────▶│ inventory   │
│             │     │               │     │ .queue      │───▶ OrderEventConsumer
│             │     │               │     ├─────────────┤
│             │     │               │────▶│ delay.queue │───▶ (DLQ)
│             │     │               │     │             │
│             │     │               │     │ TTL=30min   │───▶ OrderDelayConsumer
└─────────────┘     └───────────────┘     └─────────────┘
```

### 5.2 消息定义

| 队列 | 路由 KEY | 说明 | 消费者 |
|------|----------|------|--------|
| `order.created.queue` | `order.created` | 订单创建通知 | `OrderEventConsumer.handleOrderCreated()` |
| `order.inventory.queue` | `order.inventory` | 库存扣减 | `OrderEventConsumer.handleInventoryDeduct()` |
| `order.delay.queue` | `order.delay` | 延迟取消队列 | `OrderDelayConsumer`（实际消费 DLQ） |

### 5.3 延迟消息实现

订单创建时发送 TTL=30min 的延迟消息：

```java
rabbitTemplate.convertAndSend(ORDER_EXCHANGE, ORDER_DELAY_ROUTING_KEY,
    order, message -> {
        message.getMessageProperties().setExpiration(
            String.valueOf(delayMinutes * 60 * 1000));
        return message;
    });
```

消息过期后进入 DLQ（Dead Letter Queue），`OrderDelayConsumer` 消费并判断是否自动取消。

### 5.4 消息可靠性

| 保证 | 实现 | 说明 |
|------|------|------|
| 生产者确认 | ConfirmCallback | 异步确认消息到达 Exchange |
| 队列持久化 | `durable=true` | 消息持久化到磁盘 |
| 消费者重试 | `max-attempts: 3` | 消费失败重试 3 次 |
| 死信处理 | DLQ | 重试失败进入死信队列 |

### 5.5 降级策略

MQ 不可用时，系统自动降级：

```java
public void publishOrderCreated(Order order) {
    try {
        rabbitTemplate.convertAndSend(...);
    } catch (Exception e) {
        log.error("MQ unavailable, order {} created without notification", order.getOrderNo());
        // 核心业务不受影响，仅丢失异步通知
    }
}
```

同时 `OrderTimerService.autoCancelExpiredOrders()` 作为定时补偿机制兜底。

---

## 六、数据一致性

### 6.1 分布式事务方案

采用 **最大努力通知 + 定时补偿** 模式（而非强一致性分布式事务）：

```
订单创建流程：
┌──────────────────────────────────────────────────────┐
│  @Transactional                                      │
│                                                      │
│  1. INSERT INTO orders                               │
│  2. INSERT INTO order_item                              │
│  3. UPDATE inventory (锁定库存)                       │
│                                                      │
│  ── 事务提交 ──                                      │
│                                                      │
│  4. Redis ZSet 添加（允许失败）                        │
│  5. MQ 发送（允许失败）                               │
└──────────────────────────────────────────────────────┘
```

**核心原则**：
1. DB 操作为核心，在同一事务内保证 ACID
2. 缓存和 MQ 为辅助，允许最终一致
3. 补偿机制兜底（定时任务、延迟消息）

### 6.2 库存一致性

```
下单：  available_stock -= qty, locked_stock += qty
取消：  available_stock += qty, locked_stock -= qty
确认收货：total_stock   -= qty, locked_stock -= qty
```

SQL 中的乐观锁条件防止超卖：
```sql
WHERE product_id = ? AND available_stock >= ?
```

### 6.3 补偿机制

| 场景 | 补偿方式 | 频率 | 说明 |
|------|----------|------|------|
| 订单超时未支付 | `OrderTimerService` | 每分钟 | 扫描 PENDING_PAYMENT + 超时，自动取消 |
| MQ 消息丢失 | 同左定时任务 | 每分钟 | MQ 延迟消息 + 定时任务双保险 |
| 缓存不一致 | TTL 自动过期 | 按 TTL | 缓存自动过期后从 DB 拉取新数据 |

---

## 七、并发性能指标

| 场景 | 目标 QPS | 限流阈值 | 锁等待 |
|------|----------|----------|--------|
| 商品浏览（读） | 5000+ | 网关 100 QPS/租户 | 无需锁 |
| 添加购物车 | 2000+ | 网关 50 QPS/用户 | 无需锁 |
| 下单（写） | 500+ | 业务层 5 QPS/用户 | 3s 等待 |
| 库存扣减 | 500+ | 依赖下单限流 | 3s 等待 |
| 用户登录 | 200+ | 10 次/分钟/IP | 无需锁 |

---

## 八、Redis Key 汇总

| KEY 模式 | 用途 | 数据结构 | TTL | 所属服务 |
|----------|------|----------|-----|----------|
| `{tenant}:product:{id}` | 商品详情 | String | 30min | product |
| `{tenant}:product:list:{params}` | 商品列表 | String | 5min | product |
| `{tenant}:category:{id}` | 分类 | String | 60min | product |
| `{tenant}:cart:{userId}` | 购物车 | Hash | 30天 | cart |
| `cart:active-users` | 活跃用户 | Set | 30天 | cart |
| `{tenant}:orders:hot:{userId}` | 热点订单 | ZSet | 30天 | order |
| `token:{userId}` | JWT Token | String | 24h | user |
| `login:rate:ip:{ip}` | 登录限流-IP | String | 1min | user |
| `{tenant}:lock:order:create:{userId}` | 分布式锁 | Lock | 10s | order |
| `{tenant}:lock:inventory:deduct:{prodId}` | 分布式锁 | Lock | 10s | order/product |
| `{tenant}:lock:product:edit:{id}` | 分布式锁 | Lock | 10s | product |
| `{tenant}:lock:ratelimit:user:{userId}` | 限流器 | RateLimiter | - | order |

**注意**：所有 `{tenant}` 前缀由 `TenantKeyHelper.buildRedisKey()` 自动添加，实现租户级别的缓存和数据隔离。
