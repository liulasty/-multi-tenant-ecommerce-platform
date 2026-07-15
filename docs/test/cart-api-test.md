# 购物车接口测试文档 (Cart API Test Document)

## 概述

本文档对购物车微服务（cart-service，端口 8083）的完整 API 进行测试覆盖。购物车基于 Redis Hash 存储，定时同步到数据库。

---

## 测试环境

| 项目 | 值 |
|------|-----|
| 服务地址 | `http://localhost:8083/api/cart` |
| 请求头 | `X-Tenant-Id: test-tenant-001` |
| Redis | 本地 6379，Hash 结构 |

---

## Redis 数据结构

```
KEY: {tenantId}:cart:{userId}        # Hash，整个购物车
FIELD: {productId}                    # 商品 ID
VALUE: { "productId": 1, "productName": "...", "quantity": 2, "selected": true }

KEY: cart:active-users                # Set，活跃用户跟踪
MEMBER: {userId}
```

---

## 1. 添加购物车 (POST /api/cart/items)

### 1.1 正常场景

#### TC-CART-001: 添加新商品到购物车

**目的**：验证首次添加商品

**请求**：
```
POST /api/cart/items
X-Tenant-Id: test-tenant-001
Content-Type: application/json

{
  "productId": 1001,
  "productName": "iPhone 15 Pro",
  "productImage": "https://example.com/img/iphone15.png",
  "productPrice": 8999.00,
  "quantity": 1
}
```

**预期响应**：
```
HTTP/1.1 200 OK

{
  "code": 200,
  "message": "Success",
  "data": {
    "productId": 1001,
    "productName": "iPhone 15 Pro",
    "productImage": "https://example.com/img/iphone15.png",
    "productPrice": 8999.00,
    "quantity": 1,
    "selected": true
  }
}
```

**验证点**：
- [ ] HTTP 200
- [ ] 返回的 CartItemVO 字段正确
- [ ] `selected` 默认为 true
- [ ] Redis Hash 中 KEY `{tenantId}:cart:{userId}` 的 field `1001` 存在
- [ ] Redis TTL 为 30 天
- [ ] `cart:active-users` Set 中包含该 userId

#### TC-CART-002: 添加已存在的商品（数量累加）

**目的**：验证同一商品再次添加时数量累加

**前置**：购物车已有商品 1001，数量 1

**请求**：再次添加商品 1001，quantity = 2

**预期**：
- 返回 `quantity` = 3（1 + 2）
- Redis Hash 中 field 1001 的值已更新

#### TC-CART-003: 添加第二个商品

**目的**：验证购物车能存放多个商品

**请求**：添加商品 2001 "手机保护壳"，quantity = 2

**预期**：
- 购物车包含 2 件商品
- Redis Hash 有 2 个 field

### 1.2 参数验证异常

#### TC-CART-101: 缺少 productId

**请求体**：`{"quantity": 1}`

**预期**：
```json
{
  "code": 400,
  "message": "Product ID is required"
}
```

#### TC-CART-102: 缺少 quantity

**请求体**：`{"productId": 1001}`

**预期**：code = 400

#### TC-CART-103: quantity 为 0

**请求体**：`{"productId": 1001, "quantity": 0}`

**预期**：code = 400，"Quantity must be at least 1"

#### TC-CART-104: quantity 为负数

**请求体**：`{"productId": 1001, "quantity": -1}`

**预期**：code = 400

---

## 2. 查询购物车

### 2.1 获取全部购物车商品 (GET /api/cart/items)

#### TC-CART-201: 购物车有商品

**前置**：购物车已有 2 件商品

**请求**：`GET /api/cart/items`

**预期**：
- 返回包含 2 件商品的列表
- 每件商品字段完整（productId, productName, productPrice, quantity, selected）

#### TC-CART-202: 购物车为空

**前置**：购物车无商品

**请求**：`GET /api/cart/items`

**预期**：空数组 `[]`

#### TC-CART-203: TTL 续期验证

**操作**：访问购物车后检查 Redis TTL

**验证**：每次操作后 TTL 重置为 30 天

### 2.2 获取购物车摘要 (GET /api/cart/summary)

#### TC-CART-204: 摘要计算正确

**前置**：购物车有商品 1001（¥8999.00 × 1，已选中）和 2001（¥99.00 × 2，未选中）

**请求**：`GET /api/cart/summary`

**预期**：
```json
{
  "code": 200,
  "data": {
    "totalCount": 3,
    "totalPrice": 9197.00,
    "selectedCount": 1,
    "selectedTotalPrice": 8999.00
  }
}
```

**验证点**：
- [ ] `totalCount` = 1 + 2 = 3
- [ ] `totalPrice` = 8999 + 198 = 9197.00
- [ ] `selectedCount` = 1（仅 1001 被选中）
- [ ] `selectedTotalPrice` = 8999.00

#### TC-CART-205: 空购物车摘要

**前置**：购物车为空

**请求**：`GET /api/cart/summary`

**预期**：`totalCount` = 0, `totalPrice` = 0.00

### 2.3 获取已选中的商品 (GET /api/cart/items/selected)

#### TC-CART-206: 部分选中

**前置**：商品 1001 选中，2001 未选中

**请求**：`GET /api/cart/items/selected`

**预期**：仅返回商品 1001

#### TC-CART-207: 全选状态下获取

**前置**：所有商品已选中

**请求**：`GET /api/cart/items/selected`

**预期**：返回所有商品

#### TC-CART-208: 全不选状态下获取

**前置**：所有商品未选中

**请求**：`GET /api/cart/items/selected`

**预期**：空数组

---

## 3. 更新购物车

### 3.1 修改数量 (PUT /api/cart/items/{productId})

#### TC-CART-301: 修改已有商品数量

**请求**：`PUT /api/cart/items/1001`

```json
{"quantity": 5}
```

**预期**：
- 返回 CartItemVO，`quantity` = 5
- Redis Hash 更新

#### TC-CART-302: 修改不存在的商品

**请求**：`PUT /api/cart/items/99999`

```json
{"quantity": 1}
```

**预期**：
```json
{
  "code": 404,
  "message": "Product not found in cart: 99999"
}
```

#### TC-CART-303: 设数量为 0（删除商品）

**请求**：`PUT /api/cart/items/1001`

```json
{"quantity": 0}
```

**预期**：
- 商品从购物车移除
- 返回被移除的商品信息
- Redis Hash 中该 field 被删除

#### TC-CART-304: 设数量为负数

**请求**：`PUT /api/cart/items/1001`

```json
{"quantity": -1}
```

**预期**：code = 400，校验不通过

### 3.2 选中/取消选中

#### TC-CART-311: 取消选中某商品

**请求**：`PUT /api/cart/items/1001/select?selected=false`

**预期**：
- 返回 CartItemVO，`selected` = false

#### TC-CART-312: 选中某商品

**请求**：`PUT /api/cart/items/1001/select?selected=true`

**预期**：`selected` = true

#### TC-CART-313: 取消选中不存在的商品

**请求**：`PUT /api/cart/items/99999/select?selected=false`

**预期**：404

### 3.3 全选/全不选

#### TC-CART-321: 全选

**请求**：`PUT /api/cart/select-all?selected=true`

**预期**：
- 所有商品 `selected` = true
- 摘要中 `selectedCount` = `totalCount`

#### TC-CART-322: 全不选

**请求**：`PUT /api/cart/select-all?selected=false`

**预期**：
- 所有商品 `selected` = false
- 摘要中 `selectedCount` = 0

#### TC-CART-323: 空购物车全选

**前置**：购物车为空

**请求**：`PUT /api/cart/select-all?selected=true`

**预期**：成功（无操作）

---

## 4. 删除购物车商品

### 4.1 移除单个商品 (DELETE /api/cart/items/{productId})

#### TC-CART-401: 移除存在的商品

**请求**：`DELETE /api/cart/items/1001`

**预期**：
```
HTTP/1.1 200 OK
{"code": 200, "message": "Success"}
```

**验证**：
- [ ] Redis Hash 中 field 1001 被删除
- [ ] 购物车不再包含该商品

#### TC-CART-402: 移除不存在的商品

**请求**：`DELETE /api/cart/items/99999`

**预期**：
- 仍返回 200（幂等）
- 日志记录 "Product 99999 not found in cart"

### 4.2 清空购物车 (DELETE /api/cart/clear)

#### TC-CART-403: 清空非空购物车

**前置**：购物车有多件商品

**请求**：`DELETE /api/cart/clear`

**预期**：
- Redis KEY `{tenantId}:cart:{userId}` 被删除
- 购物车查询返回空

#### TC-CART-404: 清空空购物车

**前置**：购物车为空

**请求**：`DELETE /api/cart/clear`

**预期**：成功（幂等操作）

---

## 5. 数据同步测试（定时任务）

#### TC-CART-501: 定时同步 Redis → DB

**目的**：验证 `CartSyncServiceImpl` 定时任务

**前置**：
- 购物车有 2 件已选中的商品
- 等待 `cart.sync.cron = 0 */5 * * * *`（或手动触发）

**预期**：
- 数据库 `cart_item` 表生成对应的 2 条记录
- Redis 数据未丢失

#### TC-CART-502: 同步后数据一致性

**步骤**：
1. 添加商品到购物车（Redis）
2. 等待定时同步
3. 比较 Redis 和 DB 数据

**验证**：
- [ ] 数据一致（productId, quantity 等）
- [ ] 无重复记录

#### TC-CART-503: 30 天过期清理

**目的**：验证长时间未操作的购物车自动清理

**验证方法**：
- 模拟 Redis 中 TTL 到期的购物车
- 定时任务扫描并清理
- 30 天前的 Redis 和 DB 记录均被删除

---

## 6. 购物车完整业务流程

#### TC-CART-601: 完整购物车→下单流程

**步骤**：
1. 添加商品 A（¥100 × 2）
2. 添加商品 B（¥50 × 3）
3. 取消选中商品 B
4. 修改商品 A 数量为 3
5. 查看摘要：totalCount=6, selectedCount=3, selectedTotalPrice=300
6. 获取选中商品列表（给下单使用）
7. 下单成功
8. 清空购物车

**预期**：每一步操作正确，最终购物车为空

---

## 7. 并发测试

#### TC-CART-701: 并发添加同一商品

**操作**：10 个并发线程同时添加同一商品

**预期**：
- Redis Hash 的 HSET 操作是原子的
- 最终数量为各线程 quantity 之和（或最后一次覆盖，取决于实现）
- 当前实现使用 HSET（覆盖），所以最终结果为最后一个线程的值

#### TC-CART-702: 并发清空和添加

**操作**：线程 A 清空购物车，线程 B 添加商品

**预期**：
- 最终状态一致
- 无脏数据

---

## 8. 安全测试

#### TC-CART-801: 跨租户隔离

**目的**：验证不同租户的购物车互不干扰

**步骤**：
1. 租户 A 添加商品 1001 到购物车
2. 使用租户 B 的 X-Tenant-Id 查询购物车

**验证**：
- [ ] 租户 B 看到的是空购物车（Redis KEY 不同）
- [ ] KEY 格式：`{tenantA}:cart:{userId}` vs `{tenantB}:cart:{userId}`

#### TC-CART-802: 跨用户隔离

**目的**：验证同一租户不同用户的购物车互不干扰

**步骤**：
1. 用户 A 添加商品
2. 用户 B 查看购物车

**验证**：
- [ ] 用户 B 的购物车为空（Hash KEY 不同，含不同 userId）

---

## 9. 测试数据验证

#### Redis 验证命令

```bash
# 查看购物车全部内容
HGETALL {tenantId}:cart:{userId}

# 查看单个商品
HGET {tenantId}:cart:{userId} {productId}

# 查看 TTL
TTL {tenantId}:cart:{userId}

# 查看活跃用户
SMEMBERS cart:active-users
```

#### DB 验证

```sql
-- 查看同步后的购物车数据
SELECT * FROM cart_item WHERE user_id = ?;
```

---

## 10. 测试结果记录

| 编号 | 名称 | 结果 | 备注 |
|-----|------|------|------|
| TC-CART-001 | 添加新商品 | ✅/❌ | |
| TC-CART-002 | 添加已存在商品（累加） | ✅/❌ | |
| TC-CART-201 | 查询购物车列表 | ✅/❌ | |
| TC-CART-204 | 摘要计算 | ✅/❌ | |
| TC-CART-301 | 修改数量 | ✅/❌ | |
| TC-CART-401 | 移除商品 | ✅/❌ | |
| TC-CART-403 | 清空购物车 | ✅/❌ | |
| TC-CART-501 | 定时同步 | ✅/❌ | |
| TC-CART-801 | 跨租户隔离 | ✅/❌ | |
