# 多租户缓存策略文档 (Cache Strategy)

## 一、概述

本文档定义多租户电商平台的缓存架构、租户隔离策略、各业务模块的缓存方案以及缓存防护机制。

---

## 二、缓存架构

### 2.1 整体架构

```
┌─────────────┐    ┌──────────────────────────────────────┐
│  应用服务    │    │         缓存层 (Redis 7.x)             │
│             │    │                                        │
│  Product ───┼───▶│  {tenant}:product:{id}            String │
│  Service    │    │  {tenant}:product:list:{params}  String │
│             │    │  {tenant}:category:{id}           String │
│             │    │  {tenant}:category:all            String │
│             │    │                                        │
│  Cart ──────┼───▶│  {tenant}:cart:{userId}            Hash │
│  Service    │    │  cart:active-users                 Set   │
│             │    │                                        │
│  Order ─────┼───▶│  {tenant}:orders:hot:{userId}      ZSet  │
│  Service    │    │  {tenant}:order:{id}               String │
│             │    │                                        │
│  User ──────┼───▶│  token:{userId}                    String │
│  Service    │    │  login:rate:ip:{ip}                String │
│             │    │  login:rate:user:{username}        String │
│             │    │  {tenant}:user:{id}               String │
└─────────────┘    └──────────────────────────────────────┘
```

### 2.2 租户隔离机制

所有业务缓存 KEY 都通过 `TenantKeyHelper.buildRedisKey()` 自动添加 `{tenantId}:` 前缀：

```java
// TenantKeyHelper.java
public static String buildRedisKey(String prefix, String suffix) {
    String tenantId = TenantContext.getTenantId();  // 自动获取当前租户
    return tenantId + ":" + prefix + ":" + suffix;
}
```

**示例**：
- 租户 `T001` 的商品 1001 缓存：`T001:product:1001`
- 租户 `T002` 的商品 1001 缓存：`T002:product:1001`
- 两个 KEY 完全隔离，互不影响

---

## 三、各模块缓存方案

### 3.1 商品服务缓存

| 缓存项 | Redis 结构 | KEY 模式 | TTL | 说明 |
|--------|-----------|----------|-----|------|
| 商品详情 | String | `{tenant}:product:{id}` | 30min + 随机偏移 | LRU 淘汰 |
| 商品列表 | String | `{tenant}:product:list:{page}:{size}:{cat}:{status}:{kw}:{min}:{max}` | 5min + 随机偏移 | 含过滤参数的组合 KEY |
| null 缓存 | String | `{tenant}:product:{id}` | 1min | 缓存穿透防护 |
| 分类信息 | String | `{tenant}:category:{id}` | 60min | 基础数据，变动少 |
| 分类全量 | String | `{tenant}:category:all` | 60min | 树形结构全量缓存 |

#### 商品详情缓存流程

```
请求 GET /api/products/{id}
    │
    ├──▶ Redis GET {tenant}:product:{id}
    │       │
    │       ├── 命中且为 ProductVO ──▶ 直接返回
    │       │
    │       ├── 命中但为 null ──▶ 抛 404（穿透防护）
    │       │
    │       └── 未命中 ──▶ 查询 DB
    │               │
    │               ├── 存在 ──▶ Redis SET (TTL 30-34min) ──▶ 返回
    │               │
    │               └── 不存在 ──▶ Redis SET null (TTL 1min) ──▶ 抛 404
    │
    └──▶ 更新/删除时 Redis DEL {tenant}:product:{id}
```

### 3.2 购物车缓存

| 缓存项 | Redis 结构 | KEY 模式 | TTL | 说明 |
|--------|-----------|----------|-----|------|
| 购物车 | Hash | `{tenant}:cart:{userId}` | 30天 | field=productId, value=JSON |
| 活跃用户 | Set | `cart:active-users` | 30天 | 跟踪有购物车的用户 |

#### Hash 结构示例

```
KEY: T001:cart:10001
─────────────────────────────
field: "1001" → value: '{"productId":1001,"productName":"iPhone","quantity":2,"selected":true}'
field: "2001" → value: '{"productId":2001,"productName":"手机壳","quantity":3,"selected":false}'
```

#### 购物车操作流程

- **添加商品**：HSET cartKey field value，expire 续期，SADD active-users
- **查询购物车**：HGETALL cartKey → 解析 JSON → 返回列表
- **修改数量**：HSET cartKey field newValue
- **删除商品**：HDEL cartKey field
- **清空**：DEL cartKey

#### 持久化策略

每 5 分钟（`@Scheduled cron = "0 */5 * * * *"`）：
1. 从 Redis 读取各活跃用户的购物车
2. UPSERT 写入 `cart_item` 表（INSERT ... ON DUPLICATE KEY UPDATE）
3. 检查 30 天未操作的购物车，清理 Redis 和 DB 数据

### 3.3 订单缓存

| 缓存项 | Redis 结构 | KEY 模式 | TTL | 说明 |
|--------|-----------|----------|-----|------|
| 热点订单索引 | ZSet | `{tenant}:orders:hot:{userId}` | 30天 | member=orderNo, score=时间戳 |
| 订单详情 | String | `{tenant}:order:{id}` | 10min | 活跃订单（可选） |

#### ZSet 排序查询

```
ZREVRANGE {tenant}:orders:hot:{userId} 0 9  ← 最近 10 条订单
```

按时间戳倒序排列，实现快速分页查询热点订单。

#### 查询路径

```
GET /api/orders/recent?userId=12345&page=1&size=10
    │
    ├──▶ Redis ZREVRANGE {tenant}:orders:hot:12345 0 9
    │       │
    │       ├── 有数据 ──▶ 按 orderNo 查 DB (WHERE order_no IN (...))
    │       │              → 组装结果
    │       │              → 返回（含 ZSet size 作为 total）
    │       │
    │       └── 无数据/过期 ──▶ 降级 DB 分页查询
    │                          → 返回
```

### 3.4 用户缓存

| 缓存项 | Redis 结构 | KEY 模式 | TTL | 说明 |
|--------|-----------|----------|-----|------|
| JWT Token | String | `token:{userId}` | 24h | token 有效性 |
| 用户信息 | String | `{tenant}:user:{id}` | 60min | 基础信息缓存 |
| 登录限流-IP | String | `login:rate:ip:{ip}` | 1min | 10次/分钟 |
| 登录限流-用户 | String | `login:rate:user:{username}` | 15min | 5次/15分钟 |

---

## 四、缓存防护机制

### 4.1 缓存穿透防护

**问题**：查询不存在的数据，每次都穿透到 DB。

**方案**：缓存 null 值（短 TTL）。

```
查询 ID=99999（不存在）
  → 第1次：DB 查询返回 null → Redis SET null TTL=1min
  → 第2次：Redis GET 返回 null → 直接返回 404（不查 DB）
  → 1分钟后：缓存过期 → 允许再次查 DB
```

**代码实现**：
```java
Object cached = redisTemplate.opsForValue().get(cacheKey);
if (cached != null) {
    // 缓存命中（包括 null 值）
    if (cached instanceof ProductVO vo) return vo;
    throw new BusinessException(NOT_FOUND, "Product not found");
}
// 未命中，查 DB...
```

### 4.2 缓存击穿防护

**问题**：热点 key 在失效瞬间大量请求打到 DB。

**方案**：
- 热点数据不设置过期时间（如分类数据），由更新操作主动失效
- 使用互斥锁（分布式锁）重建缓存（当前未实现，适用于极高并发场景）

### 4.3 缓存雪崩防护

**问题**：大量 key 在同一时间过期。

**方案**：随机 TTL 偏移。

```java
// Product 详情：30min 基础 + 0-4min 随机
long ttl = PRODUCT_CACHE_TTL + ttlRandom.nextInt(5);
redisTemplate.opsForValue().set(cacheKey, vo, ttl, TimeUnit.MINUTES);

// 列表缓存：5min 基础 + 0-1min 随机
long ttl = PRODUCT_LIST_CACHE_TTL + ttlRandom.nextInt(2);
```

**各模块随机偏移量**：

| 缓存项 | 基础 TTL | 随机偏移 | 实际范围 |
|--------|----------|----------|----------|
| 商品详情 | 30 min | 0-4 min | 30-34 min |
| 商品列表 | 5 min | 0-1 min | 5-6 min |
| 分类缓存 | 60 min | 0-5 min | 60-65 min |
| 用户信息 | 60 min | 0-5 min | 60-65 min |

### 4.4 缓存预热

**场景**：秒杀/热销商品需要提前加载库存到 Redis。

**接口**：`POST /api/inventory/{productId}/preload`

**操作**：
```java
// InventoryService.preloadStockToRedis()
Inventory inv = inventoryMapper.findByProductId(productId);
redisTemplate.opsForValue().set(
    TenantKeyHelper.buildRedisKey("stock", productId.toString()),
    String.valueOf(inv.getAvailableStock()),
    1, TimeUnit.HOURS);
```

---

## 五、淘汰策略

| 缓存类型 | 淘汰策略 | 说明 |
|----------|----------|------|
| 商品详情 | LRU + TTL | Redis 全局 LRU + 每 key TTL |
| 商品列表 | TTL | 短 TTL（5min），自动过期 |
| 购物车 | TTL | 30天自动过期 |
| 订单 ZSet | TTL | 30天自动过期 |
| Token | TTL | 24小时过期 |
| 限流记录 | TTL | 分钟级自动过期 |

---

## 六、监控指标

通过 Micrometer + Prometheus 监控以下缓存指标：

| 指标 | 说明 | 标签 |
|------|------|------|
| `tenant.cache.hit.rate` | 缓存命中率 | tenant, cache_type |
| `tenant.redis.memory.usage` | Redis 内存占用 | tenant |
| `tenant.cache.key.count` | 缓存 key 数量 | tenant |
| `tenant.lock.contention` | 锁竞争次数 | tenant, lock_type |

---

## 七、Redis 配置要求

```yaml
spring:
  data:
    redis:
      host: localhost
      port: 6379
      timeout: 3000ms
      lettuce:
        pool:
          max-active: 16
          max-idle: 8
          min-idle: 4

redisson:
  single-server-config:
    address: redis://localhost:6379
    connection-pool-size: 16
    connection-minimum-idle-size: 4
    timeout: 3000
```

推荐 Redis 配置：
- `maxmemory-policy: allkeys-lru`（全局 LRU 淘汰）
- `maxmemory: 4gb`（根据实际数据量调整）
- `save ""`（禁用 RDB，纯缓存场景不须持久化）
