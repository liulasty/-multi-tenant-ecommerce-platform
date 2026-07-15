# 购物车服务 — API 接口文档

> 服务端口：8083 | 所属模块：cart-service
> Controller：CartController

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
| 400 | 请求参数错误 |
| 401 | 未认证 / Token 无效 |
| 404 | 购物车中未找到商品 |
| 500 | 服务器内部错误 |

---

## 购物车 — CartController

> **存储架构**：购物车数据存储在 Redis Hash 中。
> key: `{tenantId}:cart:{userId}`，field: `{productId}`，value: JSON 序列化的 `CartItemVO`。
> TTL: 30 天，每次操作自动刷新。

---

#### 1. 添加商品到购物车

- **请求方式**：`POST`
- **访问地址**：`/api/cart/items`
- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |
| `productName` | String | 否 | 商品名称 |
| `productImage` | String | 否 | 商品图片 |
| `productPrice` | BigDecimal | 否 | 商品单价 |
| `quantity` | Integer | 是 | 数量（≥1）|

- **业务说明**：如果商品已在购物车中，累加数量；否则新插入。每次操作刷新购物车 30 天 TTL。同步记录活跃用户到 `cart:active-users` Set。
- **响应**：`Result<CartItemVO>`

```json
{
  "code": 200,
  "data": {
    "productId": 1001,
    "productName": "Wireless Bluetooth Headphones",
    "productImage": "/images/headphones.jpg",
    "productPrice": 299.00,
    "quantity": 2,
    "selected": true
  }
}
```

---

#### 2. 从购物车移除商品

- **请求方式**：`DELETE`
- **访问地址**：`/api/cart/items/{productId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |

- **响应**：`Result<Void>`

---

#### 3. 更新购物车商品数量

- **请求方式**：`PUT`
- **访问地址**：`/api/cart/items/{productId}`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |

- **请求体**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `quantity` | Integer | 是 | 新数量（设为 0 则移除该商品）|

- **响应**：`Result<CartItemVO>`

---

#### 4. 获取购物车全部商品

- **请求方式**：`GET`
- **访问地址**：`/api/cart/items`
- **响应**：`Result<List<CartItemVO>>`

```json
{
  "code": 200,
  "data": [
    {
      "productId": 1001,
      "productName": "Wireless Bluetooth Headphones",
      "productPrice": 299.00,
      "quantity": 2,
      "selected": true
    }
  ]
}
```

---

#### 5. 获取购物车摘要

- **请求方式**：`GET`
- **访问地址**：`/api/cart/summary`
- **响应**：`Result<CartSummaryVO>`

```json
{
  "code": 200,
  "data": {
    "totalCount": 5,
    "totalPrice": 499.00,
    "selectedCount": 3,
    "selectedTotalPrice": 350.00
  }
}
```

- **业务说明**：`totalCount` 为所有商品数量之和，`selectedTotalPrice` 仅为已选中商品的金额合计。

---

#### 6. 切换商品选中状态

- **请求方式**：`PUT`
- **访问地址**：`/api/cart/items/{productId}/select?selected=true`
- **路径参数**：

| 参数名 | 类型 | 必填 | 说明 |
|--------|------|------|------|
| `productId` | Long | 是 | 商品 ID |

- **查询参数**：

| 参数名 | 类型 | 必填 | 默认值 | 说明 |
|--------|------|------|--------|------|
| `selected` | boolean | 否 | true | 选中(true) / 取消选中(false) |

- **响应**：`Result<CartItemVO>`

---

#### 7. 全选 / 取消全选

- **请求方式**：`PUT`
- **访问地址**：`/api/cart/select-all?selected=true`
- **查询参数**：

| 参数名 | 类型 | 必填 | 默认值 | 说明 |
|--------|------|------|--------|------|
| `selected` | boolean | 否 | true | 全选(true) / 取消全选(false) |

- **响应**：`Result<Void>`

---

#### 8. 获取已选商品列表

- **请求方式**：`GET`
- **访问地址**：`/api/cart/items/selected`
- **业务说明**：返回 `selected` 为 true 的商品列表，用于下单前确认。
- **响应**：`Result<List<CartItemVO>>`

---

#### 9. 清空购物车

- **请求方式**：`DELETE`
- **访问地址**：`/api/cart/clear`
- **响应**：`Result<Void>`

---

## 实体字段参考

### CartItemVO

| 字段 | 类型 | 说明 |
|------|------|------|
| `productId` | Long | 商品 ID |
| `productName` | String | 商品名称 |
| `productImage` | String | 商品图片 |
| `productPrice` | BigDecimal | 单价 |
| `quantity` | Integer | 数量 |
| `selected` | Boolean | 是否选中 |

### CartSummaryVO

| 字段 | 类型 | 说明 |
|------|------|------|
| `totalCount` | Integer | 购物车商品总数 |
| `totalPrice` | BigDecimal | 购物车商品总价 |
| `selectedCount` | Integer | 已选中商品数量 |
| `selectedTotalPrice` | BigDecimal | 已选中商品总价 |

### CartAddRequest

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `productId` | Long | 是 | 商品 ID |
| `productName` | String | 否 | 商品名称 |
| `productImage` | String | 否 | 商品图片 |
| `productPrice` | BigDecimal | 否 | 单价 |
| `quantity` | Integer | 是 | 数量（≥1）|

### CartUpdateRequest

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `quantity` | Integer | 是 | 新数量（0=移除）|
