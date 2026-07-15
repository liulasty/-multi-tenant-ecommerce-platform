# 商品服务 — API 接口文档

> 服务端口：8082 | 所属模块：product-service
> Controller：ProductController / CategoryController / InventoryController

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

### 全局错误码

| code | 说明 |
|------|------|
| 200 | 成功 |
| 400 | 请求参数错误 / 库存不足 |
| 401 | 未认证 / Token 无效 |
| 404 | 商品/分类不存在 |
| 429 | 请求过于频繁 |
| 500 | 服务器内部错误 |

---

## 商品管理 — ProductController

#### 1. 创建商品

- **请求方式**：`POST`
- **访问地址**：`/api/products`
- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productName` | String | 是 | 商品名称 |
| `description` | String | 否 | 商品描述 |
| `categoryId` | Long | 是 | 所属分类 ID |
| `price` | BigDecimal | 是 | 单价（正数）|
| `imageUrl` | String | 否 | 商品图片 URL |
| `tags` | String | 否 | 逗号分隔的标签 |

- **业务说明**：创建商品时自动创建初始库存记录（0 库存）。新建商品状态默认为 DRAFT。
- **响应**：`Result<ProductVO>`

```json
{
  "code": 200,
  "data": {
    "id": 1001,
    "productName": "Wireless Bluetooth Headphones",
    "description": "High-quality wireless headphones...",
    "categoryId": 1,
    "categoryName": "Electronics",
    "price": 299.00,
    "imageUrl": "/images/headphones.jpg",
    "status": 2,
    "tags": "electronics,audio,wireless",
    "totalStock": 0,
    "lockedStock": 0,
    "availableStock": 0,
    "createTime": "...",
    "updateTime": "..."
  }
}
```

---

#### 2. 更新商品

- **请求方式**：`PUT`
- **访问地址**：`/api/products/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 商品 ID |

- **请求体**（全部可选）：

| 参数名 | 类型 | 说明 |
|--------|------|------|
| `productName` | String | 商品名称 |
| `description` | String | 描述 |
| `categoryId` | Long | 分类 ID |
| `price` | BigDecimal | 单价 |
| `imageUrl` | String | 图片 URL |
| `tags` | String | 标签 |

- **业务说明**：使用 Redisson 分布式锁 `product:edit:{id}`（wait 3s, lease 10s）防止并发编辑。更新后自动清除 Redis 缓存。
- **响应**：`Result<ProductVO>`

---

#### 3. 上架商品

- **请求方式**：`PUT`
- **访问地址**：`/api/products/{id}/enable`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 商品 ID |

- **响应**：`Result<ProductVO>` — 状态变为 `ENABLED(1)`

---

#### 4. 下架商品

- **请求方式**：`PUT`
- **访问地址**：`/api/products/{id}/disable`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 商品 ID |

- **响应**：`Result<ProductVO>` — 状态变为 `DISABLED(0)`

---

#### 5. 删除商品

- **请求方式**：`DELETE`
- **访问地址**：`/api/products/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 商品 ID |

- **业务说明**：软删除（设置状态 DISABLED），清除 Redis 缓存，删除 ES 索引。
- **响应**：`Result<Void>`

---

#### 6. 查询商品详情

- **请求方式**：`GET`
- **访问地址**：`/api/products/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 商品 ID |

- **响应**：`Result<ProductVO>`

```json
{
  "code": 200,
  "data": {
    "id": 1001,
    "productName": "Wireless Bluetooth Headphones",
    "description": "High-quality wireless headphones...",
    "categoryId": 1,
    "categoryName": "Electronics",
    "price": 299.00,
    "status": 1,
    "tags": "electronics,audio,wireless",
    "totalStock": 500,
    "lockedStock": 0,
    "availableStock": 500,
    "createTime": "2026-07-15T06:30:00",
    "updateTime": "2026-07-15T06:30:00"
  }
}
```

- **缓存策略**：
  - 优先查 Redis（key: `{tenantId}:product:{id}`）
  - 缓存未命中 → 查 DB → 写入缓存（TTL 30min + 随机 0~4min）防雪崩
  - DB 也不存在 → 缓存空值（TTL 1min）防穿透

---

#### 7. 分页查询商品列表

- **请求方式**：`GET`
- **访问地址**：`/api/products/page`
- **查询参数**：

| 参数名 | 类型 | 必填 | 默认值 | 说明 |
|--------|------|------|--------|------|
| `pageNum` | int | 否 | 1 | 页码 |
| `pageSize` | int | 否 | 10 | 每页条数 |
| `categoryId` | Long | 否 | - | 分类过滤 |
| `status` | Integer | 否 | - | 状态过滤 |
| `keyword` | String | 否 | - | 按名称模糊搜索 |
| `priceMin` | BigDecimal | 否 | - | 最低价格 |
| `priceMax` | BigDecimal | 否 | - | 最高价格 |
| `sortField` | String | 否 | - | 排序字段（camelCase 自动转 snake_case）|
| `sortOrder` | String | 否 | - | `asc` / `desc` |

- **缓存**：列表结果缓存 5min + 随机偏移，key 包含全量过滤参数。
- **响应**：`Result<PageResponse<ProductVO>>`

---

#### 8. 搜索商品

- **请求方式**：`GET`
- **访问地址**：`/api/products/search`
- **查询参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `keyword` | String | 否 | 搜索关键词 |
| `categoryId` | Long | 否 | 分类过滤 |
| `priceMin` | BigDecimal | 否 | 最低价格 |
| `priceMax` | BigDecimal | 否 | 最高价格 |

- **响应**：`Result<List<ProductVO>>`
- **业务说明**：优先 Elasticsearch 全文检索；ES 不可用时自动降级到 DB `LIKE` 查询（匹配商品名称、描述、标签）。降级日志: `ES search failed, falling back to DB`。

---

## 分类管理 — CategoryController

#### 9. 创建分类

- **请求方式**：`POST`
- **访问地址**：`/api/categories`
- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `categoryName` | String | 是 | 分类名称 |
| `parentId` | Long | 否 | 父分类 ID（0=根节点）|
| `sortOrder` | Integer | 否 | 排序序号 |

- **响应**：`Result<Category>`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "categoryName": "Electronics",
    "parentId": 0,
    "sortOrder": 1,
    "createTime": "...",
    "updateTime": "..."
  }
}
```

---

#### 10. 更新分类

- **请求方式**：`PUT`
- **访问地址**：`/api/categories/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 分类 ID |

- **请求体**：同创建
- **响应**：`Result<Category>`

---

#### 11. 删除分类

- **请求方式**：`DELETE`
- **访问地址**：`/api/categories/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 分类 ID |

- **响应**：`Result<Void>`

---

#### 12. 查询分类详情

- **请求方式**：`GET`
- **访问地址**：`/api/categories/{id}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `id` | Long | 是 | 分类 ID |

- **响应**：`Result<Category>`

---

#### 13. 查询全部分类树

- **请求方式**：`GET`
- **访问地址**：`/api/categories/tree`
- **响应**：`Result<List<Map<String,Object>>>` — 以树形结构返回全部分类，支持多级嵌套

---

## 库存管理 — InventoryController

#### 14. 查询库存

- **请求方式**：`GET`
- **访问地址**：`/api/inventory/{productId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |

- **响应**：`Result<Inventory>`

```json
{
  "code": 200,
  "data": {
    "id": 1,
    "productId": 1001,
    "totalStock": 500,
    "lockedStock": 0,
    "availableStock": 500,
    "version": 0,
    "createTime": "...",
    "updateTime": "..."
  }
}
```

---

#### 15. 锁定库存

- **请求方式**：`POST`
- **访问地址**：`/api/inventory/lock`
- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |
| `quantity` | Integer | 是 | 锁定量（≥1）|

- **业务说明**：原子操作 `UPDATE inventory SET available_stock = available_stock - qty, locked_stock = locked_stock + qty, version = version + 1 WHERE product_id = ? AND available_stock >= qty`。返回影响行数 0 表示库存不足。
- **响应**：`Result<Inventory>`

---

#### 16. 释放库存

- **请求方式**：`POST`
- **访问地址**：`/api/inventory/release?productId=1001&quantity=2`
- **查询参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |
| `quantity` | Integer | 是 | 释放数量 |

- **业务说明**：`UPDATE inventory SET available_stock = available_stock + qty, locked_stock = locked_stock - qty, version = version + 1 WHERE product_id = ? AND locked_stock >= qty`。用于取消/退款时回退库存。
- **响应**：`Result<Inventory>`

---

#### 17. 确认扣减库存

- **请求方式**：`POST`
- **访问地址**：`/api/inventory/deduct`
- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |
| `quantity` | Integer | 是 | 扣减数量（≥1）|

- **业务说明**：确认订单后最终扣减 `total_stock`，已锁定的库存转为实际出库。
- **响应**：`Result<Inventory>`

---

#### 18. 预加载库存至 Redis

- **请求方式**：`POST`
- **访问地址**：`/api/inventory/{productId}/preload`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |

- **业务说明**：将数据库中的库存值预加载到 Redis，用于高并发场景下的库存读操作。
- **响应**：`Result<Void>`

---

## 实体字段参考

### ProductVO

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | Long | 商品 ID |
| `productName` | String | 商品名称 |
| `description` | String | 描述 |
| `categoryId` | Long | 分类 ID |
| `categoryName` | String | 分类名称 |
| `price` | BigDecimal | 单价 |
| `imageUrl` | String | 图片 URL |
| `status` | Integer | 0=DISABLED, 1=ENABLED, 2=DRAFT |
| `tags` | String | 逗号分隔标签 |
| `totalStock` | Integer | 总库存 |
| `lockedStock` | Integer | 已锁库存 |
| `availableStock` | Integer | 可用库存 |
| `createTime` / `updateTime` | LocalDateTime | 时间戳 |

### Category

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | Long | 分类 ID |
| `categoryName` | String | 分类名称 |
| `parentId` | Long | 父分类 ID |
| `sortOrder` | Integer | 排序号 |
| `createTime` / `updateTime` | LocalDateTime | 时间戳 |

### Inventory

| 字段 | 类型 | 说明 |
|------|------|------|
| `id` | Long | 主键 |
| `productId` | Long | 商品 ID |
| `totalStock` | Integer | 总库存 |
| `lockedStock` | Integer | 已锁库存 |
| `availableStock` | Integer | 可用库存 |
| `version` | Integer | 乐观锁版本号 |
| `createTime` / `updateTime` | LocalDateTime | 时间戳 |
