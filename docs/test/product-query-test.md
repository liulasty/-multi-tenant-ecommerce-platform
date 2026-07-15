# 商品查询接口测试文档 (Product Query API Test Document)

## 概述

本文档对商品微服务（product-service，端口 8082）的查询类 API 进行完整测试覆盖。包括商品详情查询、分页列表查询、搜索、分类查询等功能，重点关注 Redis 缓存行为。

---

## 测试环境

| 项目 | 值 |
|------|-----|
| 服务地址 | `http://localhost:8082/api/products` |
| 请求头 | `X-Tenant-Id: test-tenant-001` |
| 数据库 | 租户独立 MySQL 库 |
| Redis | 本地 6379 |

---

## 1. 商品详情查询 (GET /api/products/{id})

### 1.1 正常场景

#### TC-PROD-001: 查询已启用的商品

**目的**：验证商品详情查询及缓存

**请求**：`GET /api/products/1001`

**预期响应**：
```
HTTP/1.1 200 OK

{
  "code": 200,
  "message": "Success",
  "data": {
    "id": 1001,
    "productName": "iPhone 15 Pro",
    "description": "最新款苹果手机",
    "categoryId": 10,
    "categoryName": "手机数码",
    "price": 8999.00,
    "imageUrl": "https://example.com/img/iphone15.png",
    "status": 1,
    "tags": "苹果,手机,5G",
    "totalStock": 100,
    "lockedStock": 0,
    "availableStock": 100,
    "createTime": "2024-07-01T10:00:00",
    "updateTime": "2024-07-10T14:30:00"
  }
}
```

**验证点**：
- [ ] HTTP 200，商品信息完整
- [ ] `status` = 1（ENABLED）
- [ ] 含分类名称 `categoryName`
- [ ] 含库存信息 `totalStock`、`lockedStock`、`availableStock`

#### TC-PROD-002: 查询草稿状态的商品

**请求**：`GET /api/products/1002`（status = 0, DRAFT）

**预期**：
- 返回商品信息，`status` = 0
- 草稿商品对普通用户不可见（但 API 层面返回数据，权限由上层控制）

#### TC-PROD-003: 查询已下架的商品

**请求**：`GET /api/products/1003`（status = 2, DISABLED）

**预期**：
- 返回商品信息，`status` = 2

### 1.2 Redis 缓存行为

#### TC-PROD-101: 首次查询缓存未命中

**目的**：验证第一次查询走 DB，结果写入缓存

**步骤**：
1. 清除 Redis 中 KEY `{tenantId}:product:1001`
2. 调用 `GET /api/products/1001`
3. 再次调用 `GET /api/products/1001`

**验证点**：
- [ ] 第一次查询时间较长（命中 DB，约 5-50ms）
- [ ] 第二次查询时间显著缩短（命中缓存，约 1-5ms）
- [ ] Redis 中存在 KEY `{tenantId}:product:1001`
- [ ] TTL 为 30-35 分钟（基础 30min + 随机偏移量）

#### TC-PROD-102: 缓存命中返回正确数据

**目的**：验证缓存内容与 DB 一致

**步骤**：
1. 查询商品获取缓存数据
2. 直接查询 DB 对比

**验证**：
- [ ] 缓存中的 JSON 与 DB 查询结果字段一致
- [ ] 价格、库存等数值字段精确匹配

#### TC-PROD-103: 缓存穿透防护

**目的**：验证对不存在商品的保护机制

**步骤**：
1. 查询 `GET /api/products/99999`（不存在的 ID）
2. 立即再次查询 `GET /api/products/99999`

**预期**：
- 第一次查询返回 404
- Redis 中 KEY `{tenantId}:product:99999` 的值为 null
- TTL 为 1 分钟（短过期，`NULL_CACHE_TTL`）
- 第二次查询直接返回 404，不会穿透到 DB

**验证**：查看日志，第二次查询不应出现 `selectById`

#### TC-PROD-104: 缓存雪崩防护（随机 TTL）

**目的**：验证缓存过期时间带随机偏移量

**步骤**：
1. 查询多个商品
2. 检查各商品的缓存 TTL

**验证点**：
- [ ] 缓存 TTL 在 30-34 分钟之间（30 + 随机 0-4）
- [ ] 各商品的 TTL 不完全相同

#### TC-PROD-105: 更新商品后缓存失效

**步骤**：
1. 查询商品 1001，确认缓存存在
2. 调用 `PUT /api/products/1001` 更新价格
3. 再次查询商品 1001

**验证点**：
- [ ] 更新 Redis 后 KEY 被删除（`evictProductCache`）
- [ ] 再次查询时从 DB 拉取新数据
- [ ] 返回的价格为更新后的值

#### TC-PROD-106: 商品上下架后缓存失效

**步骤**：
1. 查询商品 1001，确认缓存存在
2. 调用 `PUT /api/products/1001/disable`
3. 查询商品 1001

**验证**：
- [ ] 缓存被逐出
- [ ] 返回的商品 `status` = 2（DISABLED）

### 1.3 异常场景

#### TC-PROD-107: 查询不存在的商品

**请求**：`GET /api/products/99999`

**预期**：
```json
{
  "code": 404,
  "message": "Product not found: 99999"
}
```

#### TC-PROD-108: 商品 ID 为负数

**请求**：`GET /api/products/-1`

**预期**：404 或 400（取决于 ID 生成策略）

---

## 2. 商品分页列表 (GET /api/products/page)

### 2.1 正常场景

#### TC-PROD-201: 默认分页查询

**请求**：`GET /api/products/page?pageNum=1&pageSize=10`

**预期**：
```json
{
  "code": 200,
  "data": {
    "total": 50,
    "pageNum": 1,
    "pageSize": 10,
    "pages": 5,
    "list": [
      {
        "id": 1001,
        "productName": "iPhone 15 Pro",
        "categoryId": 10,
        "categoryName": "手机数码",
        "price": 8999.00,
        "status": 1,
        "availableStock": 100,
        "createTime": "..."
      }
    ]
  }
}
```

**验证点**：
- [ ] 返回商品列表，含分类名称和库存信息
- [ ] 按 updateTime 倒序排列（默认排序）
- [ ] `total` 正确反映数据库总数

#### TC-PROD-202: 按分类过滤

**请求**：`GET /api/products/page?categoryId=10&pageNum=1&pageSize=10`

**预期**：
- 仅返回 categoryId = 10 的商品
- 每件商品的 `categoryName` 正确

#### TC-PROD-203: 按状态过滤

**请求**：`GET /api/products/page?status=1&pageNum=1&pageSize=10`

**预期**：
- 仅返回 status = 1（ENABLED）的商品

#### TC-PROD-204: 关键字模糊搜索

**请求**：`GET /api/products/page?keyword=iPhone&pageNum=1&pageSize=10`

**预期**：
- 返回商品名称包含 "iPhone" 的商品

#### TC-PROD-205: 价格区间过滤

**请求**：`GET /api/products/page?priceMin=1000&priceMax=5000&pageNum=1&pageSize=10`

**预期**：
- 仅返回价格在 1000~5000 之间的商品

#### TC-PROD-206: 多条件组合过滤

**请求**：`GET /api/products/page?categoryId=10&status=1&keyword=手机&priceMin=1000&priceMax=10000&pageNum=1&pageSize=10`

**预期**：所有条件叠加生效

#### TC-PROD-207: 自定义排序

**请求**：`GET /api/products/page?sortField=price&sortOrder=asc&pageNum=1&pageSize=10`

**预期**：按价格升序排列

#### TC-PROD-208: 自定义排序（降序）

**请求**：`GET /api/products/page?sortField=price&sortOrder=desc&pageNum=1&pageSize=10`

**预期**：按价格降序排列

### 2.2 分页边界

#### TC-PROD-209: 第一页

**请求**：`GET /api/products/page?pageNum=1&pageSize=5`

**预期**：返回前 5 条

#### TC-PROD-210: 最后一页（不足 pageSize）

**请求**：`GET /api/products/page?pageNum=5&pageSize=10`

**预期**：返回不足 10 条，pages 计算正确

#### TC-PROD-211: 超出最大页数

**请求**：`GET /api/products/page?pageNum=100&pageSize=10`

**预期**：空列表，total 不变

#### TC-PROD-212: pageSize 为 1

**请求**：`GET /api/products/page?pageNum=1&pageSize=1`

**预期**：返回 1 条

### 2.3 缓存行为

#### TC-PROD-213: 列表缓存命中

**步骤**：
1. 查询分页列表，确认缓存 KEY 写入 Redis
2. 使用相同参数再次查询

**验证**：
- [ ] 第二次查询时间更短（缓存命中）
- [ ] 缓存 KEY 为 `{tenantId}:product:list:{pageNum}:{pageSize}:{categoryId}:{status}:{keyword}:{priceMin}:{priceMax}`
- [ ] TTL 为 5-6 分钟（5 + 随机偏移量）

#### TC-PROD-214: 不同参数不同缓存

**步骤**：
1. 查询 `pageNum=1&pageSize=10`
2. 查询 `pageNum=2&pageSize=10`

**验证**：
- [ ] 两次的缓存 KEY 不同
- [ ] 各自独立缓存

---

## 3. 商品搜索 (GET /api/products/search)

### 3.1 正常场景

#### TC-PROD-301: 关键字搜索

**请求**：`GET /api/products/search?keyword=手机`

**预期**：
```json
{
  "code": 200,
  "data": [
    {
      "id": 1001,
      "productName": "iPhone 15 Pro",
      "price": 8999.00,
      "status": 1,
      ...
    }
  ]
}
```

**验证点**：
- [ ] 商品名称包含 "手机" 关键字
- [ ] 搜索范围包括：productName、description、tags
- [ ] 仅返回 ENABLED（status=1）的商品

#### TC-PROD-302: 分类 + 关键字搜索

**请求**：`GET /api/products/search?keyword=耳机&categoryId=20`

**预期**：仅返回 categoryId=20 且名称含 "耳机" 的商品

#### TC-PROD-303: 价格区间搜索

**请求**：`GET /api/products/search?priceMin=500&priceMax=2000`

**预期**：仅返回价格 500~2000 的商品

### 3.2 ES 搜索（可选）

#### TC-PROD-304: ES 搜索启用时

**前置**：`spring.elasticsearch.enabled=true`

**请求**：`GET /api/products/search?keyword=手机`

**预期**：
- 调用 `ProductSearchService.searchProducts()` ES 查询
- 返回结果按 ES 评分排序

#### TC-PROD-305: ES 不可用时降级到 DB

**前置**：ES 未启动 或 `spring.elasticsearch.enabled=false`

**请求**：`GET /api/products/search?keyword=手机`

**预期**：
- `NoOpProductSearchService` 返回空列表或抛出异常
- 降级到 DB LIKE 查询
- 日志记录 "ES search failed, falling back to DB"

### 3.3 边界场景

#### TC-PROD-306: 搜索无匹配

**请求**：`GET /api/products/search?keyword=不存在的商品`

**预期**：空数组 `[]`

#### TC-PROD-307: 关键字为空

**请求**：`GET /api/products/search?keyword=`

**预期**：返回所有已启用的商品

#### TC-PROD-308: 价格下限大于上限

**请求**：`GET /api/products/search?priceMin=5000&priceMax=1000`

**预期**：空数组（无满足条件的商品）

---

## 4. 分类查询

### 4.1 单分类查询 (GET /api/categories/{id})

#### TC-PROD-401: 查询存在的分类

**请求**：`GET /api/categories/10`

**预期**：
- HTTP 200，返回分类信息（id, categoryName, parentId, sortOrder）

#### TC-PROD-402: 缓存行为

**步骤**：
- 查询分类 → 缓存写入 Redis KEY `{tenantId}:category:10`，TTL 1 小时
- 再次查询 → 缓存命中
- 修改分类 → 缓存逐出

### 4.2 全部分类树 (GET /api/categories/tree)

#### TC-PROD-403: 获取分类树

**请求**：`GET /api/categories/tree`

**预期**：
```json
{
  "code": 200,
  "data": [
    {
      "id": 1,
      "categoryName": "电子产品",
      "parentId": 0,
      "children": [
        { "id": 10, "categoryName": "手机数码", "parentId": 1, "children": [] },
        { "id": 11, "categoryName": "电脑办公", "parentId": 1, "children": [] }
      ]
    }
  ]
}
```

---

## 5. 并发测试

#### TC-PROD-501: 并发编辑同一商品

**目的**：验证 Redisson 分布式锁防止并发编辑

**操作**：10 个线程同时编辑商品 1001 的价格

**预期**：
- 串行执行（同一时间仅 1 个线程获得锁）
- 最终价格为最后执行线程的值
- 数据库 version 或 updateTime 正确
- 日志显示分布式锁获取和释放

#### TC-PROD-502: 并发查询缓存无竞态

**操作**：100 个线程同时查询同一商品详情

**预期**：
- 所有请求成功返回
- 缓存只写入一次（或虽然多次但值一致）
- 无异常

---

## 6. 安全测试

#### TC-PROD-601: 缺少 X-Tenant-Id

**请求**：不传 `X-Tenant-Id` 头

**预期**：
- 网关层返回 401（TenantIdFilter 要求必需）
- TenantContext.getTenantId() 为 null 时，缓存 KEY 不带租户前缀

#### TC-PROD-602: SQL 注入尝试

**请求**：`GET /api/products/page?keyword=' OR 1=1 -- `

**预期**：
- MyBatis Plus 参数化查询，安全
- 返回含单引号字符的搜索匹配结果（或空）

---

## 7. 测试数据准备

```sql
-- 插入分类
INSERT INTO category (id, category_name, parent_id, sort_order) VALUES
(1, '电子产品', 0, 1),
(10, '手机数码', 1, 1),
(11, '电脑办公', 1, 2),
(20, '音频设备', 0, 2);

-- 插入商品
INSERT INTO product (id, product_name, description, category_id, price, status, tags) VALUES
(1001, 'iPhone 15 Pro', '最新款苹果手机', 10, 8999.00, 1, '苹果,手机,5G'),
(1002, 'MacBook Pro', '高性能笔记本', 11, 14999.00, 1, '苹果,笔记本'),
(1003, 'AirPods Pro', '降噪耳机', 20, 1999.00, 2, '耳机,降噪,苹果');

-- 插入库存
INSERT INTO inventory (product_id, total_stock, locked_stock, available_stock, version) VALUES
(1001, 100, 0, 100, 0),
(1002, 50, 0, 50, 0),
(1003, 0, 0, 0, 0);
```

---

## 8. 测试结果记录

| 编号 | 名称 | 结果 | 备注 |
|-----|------|------|------|
| TC-PROD-001 | 查询已启用商品 | ✅/❌ | |
| TC-PROD-101 | 缓存未命中→命中 | ✅/❌ | |
| TC-PROD-103 | 缓存穿透防护 | ✅/❌ | |
| ... | ... | ... | |
