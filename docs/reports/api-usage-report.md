# API 接口使用报告

> 生成日期: 2026-07-25
> 扫描范围: 后端 6 个微服务 + 前端 2 个应用

---

## 一、系统概览

| 组件 | 端口 | 技术栈 | 状态 |
|------|------|--------|------|
| API Gateway | 8080 | Spring Cloud Gateway | ✅ UP |
| Tenant Admin Service | 8081 | Spring Boot + MyBatis-Plus | ✅ UP |
| Product Service | 8082 | Spring Boot + MyBatis-Plus | ✅ UP |
| Cart Service | 8083 | Spring Boot + MyBatis-Plus | ✅ UP |
| Order Service | 8084 | Spring Boot + MyBatis-Plus | ✅ UP |
| User Service | 8085 | Spring Boot + MyBatis-Plus | ✅ UP |
| Admin UI | 5173 | Vue 3 + Element Plus | ✅ UP |
| Merchant UI | 5174 | Vue 3 + Element Plus | ✅ UP |

基础设施: MySQL (3307) / Redis (6379) / RabbitMQ (5672)

---

## 二、后端 API 端点清单（62 个）

### 2.1 API Gateway (8080) — 1 个端点

| 方法 | 路径 | 控制器 | 方法名 | 前端使用 |
|------|------|--------|--------|----------|
| POST | /csp-report | CspReportController | receiveCspReport | — |

> Gateway 主要负责路由转发，/csp-report 为 CSP 违规报告接收端点。

### 2.2 Tenant Admin Service (8081) — 14 个端点

| 方法 | 路径 | 控制器 | 方法名 | 前端使用 |
|------|------|--------|--------|----------|
| POST | /api/admin/tenants | TenantController | createTenant | ✅ admin-ui |
| PUT | /api/admin/tenants/{id} | TenantController | updateTenant | ✅ admin-ui |
| PUT | /api/admin/tenants/tenantId/{tenantId} | TenantController | updateTenantByTenantId | — |
| PUT | /api/admin/tenants/{tenantId}/enable | TenantController | enableTenant | ✅ admin-ui |
| PUT | /api/admin/tenants/{tenantId}/disable | TenantController | disableTenant | ✅ admin-ui |
| DELETE | /api/admin/tenants/{tenantId} | TenantController | deleteTenant | ✅ admin-ui |
| GET | /api/admin/tenants/{id} | TenantController | getTenantById | ✅ admin-ui |
| GET | /api/admin/tenants/tenantId/{tenantId} | TenantController | getTenantByTenantId | — |
| GET | /api/admin/tenants/page | TenantController | listTenants | ✅ admin-ui |
| PUT | /api/admin/datasource/{tenantId} | TenantDatasourceController | configureDatasource | ✅ admin-ui |
| GET | /api/admin/datasource/{tenantId} | TenantDatasourceController | getDatasourceConfig | ✅ admin-ui |
| POST | /api/admin/datasource/{tenantId}/validate | TenantDatasourceController | validateConnection | ✅ admin-ui |
| DELETE | /api/admin/datasource/{tenantId} | TenantDatasourceController | removeDatasource | — |
| PUT | /api/admin/features/{tenantId} | TenantFeatureController | setFeatureFlag | ✅ admin-ui |
| GET | /api/admin/features/{tenantId} | TenantFeatureController | getFeatureFlags | ✅ admin-ui |
| GET | /api/admin/features/{tenantId}/{featureKey}/enabled | TenantFeatureController | isFeatureEnabled | ✅ admin-ui |
| GET | /api/admin/monitor/{tenantId}/connection-pool | TenantMonitorController | getConnectionPoolStatus | ✅ admin-ui |
| POST | /api/admin/monitor/{tenantId}/metrics | TenantMonitorController | recordMetrics | — |
| GET | /api/admin/monitor/{tenantId}/metrics | TenantMonitorController | getMetrics | ✅ admin-ui |

### 2.3 Product Service (8082) — 19 个端点

| 方法 | 路径 | 控制器 | 方法名 | 前端使用 |
|------|------|--------|--------|----------|
| POST | /api/products | ProductController | createProduct | ✅ merchant-ui |
| PUT | /api/products/{id} | ProductController | updateProduct | ✅ merchant-ui |
| PUT | /api/products/{id}/enable | ProductController | enableProduct | ✅ merchant-ui |
| PUT | /api/products/{id}/disable | ProductController | disableProduct | ✅ merchant-ui |
| DELETE | /api/products/{id} | ProductController | deleteProduct | ✅ merchant-ui |
| GET | /api/products/{id} | ProductController | getProductById | ✅ merchant-ui |
| GET | /api/products/page | ProductController | listProducts | ✅ merchant-ui |
| GET | /api/products/search | ProductController | searchProducts | — |
| POST | /api/categories | CategoryController | createCategory | ✅ merchant-ui |
| PUT | /api/categories/{id} | CategoryController | updateCategory | ✅ merchant-ui |
| DELETE | /api/categories/{id} | CategoryController | deleteCategory | ✅ merchant-ui |
| GET | /api/categories/{id} | CategoryController | getCategoryById | — |
| GET | /api/categories | CategoryController | listAllCategories | — |
| GET | /api/categories/tree | CategoryController | listAllCategoriesAsTree | ✅ merchant-ui |
| GET | /api/inventory/page | InventoryController | getInventoryPage | ✅ merchant-ui |
| GET | /api/inventory/{productId} | InventoryController | getStock | ✅ merchant-ui |
| POST | /api/inventory/lock | InventoryController | lockStock | — |
| POST | /api/inventory/release | InventoryController | releaseStock | — |
| POST | /api/inventory/deduct | InventoryController | deductConfirmedStock | — |
| PUT | /api/inventory/{productId} | InventoryController | adjustStock | ✅ merchant-ui |
| POST | /api/inventory/{productId}/preload | InventoryController | preloadStockToRedis | ✅ merchant-ui |

### 2.4 Cart Service (8083) — 9 个端点

| 方法 | 路径 | 控制器 | 方法名 | 前端使用 |
|------|------|--------|--------|----------|
| POST | /api/cart/items | CartController | addToCart | ✅ merchant-ui |
| DELETE | /api/cart/items/{productId} | CartController | removeFromCart | ✅ merchant-ui |
| PUT | /api/cart/items/{productId} | CartController | updateQuantity | ✅ merchant-ui |
| GET | /api/cart/items | CartController | getCartItems | ✅ merchant-ui |
| GET | /api/cart/summary | CartController | getCartSummary | ✅ merchant-ui |
| PUT | /api/cart/items/{productId}/select | CartController | toggleSelect | ✅ merchant-ui |
| PUT | /api/cart/select-all | CartController | selectAll | ✅ merchant-ui |
| GET | /api/cart/items/selected | CartController | getSelectedItems | ✅ merchant-ui |
| DELETE | /api/cart/clear | CartController | clearCart | ✅ merchant-ui |

### 2.5 Order Service (8084) — 8 个端点

| 方法 | 路径 | 控制器 | 方法名 | 前端使用 |
|------|------|--------|--------|----------|
| POST | /api/orders | OrderController | createOrder | ✅ merchant-ui |
| GET | /api/orders/{id} | OrderController | getOrderById | — |
| GET | /api/orders/no/{orderNo} | OrderController | getOrderByOrderNo | ✅ merchant-ui |
| GET | /api/orders/page | OrderController | getUserOrders | ✅ merchant-ui |
| PUT | /api/orders/{orderNo}/status | OrderController | updateOrderStatus | ✅ merchant-ui |
| POST | /api/orders/{orderNo}/cancel | OrderController | cancelOrder | ✅ merchant-ui |
| POST | /api/orders/{orderNo}/pay | OrderController | processPayment | ✅ merchant-ui |
| GET | /api/orders/recent | OrderController | getRecentOrders | — |

### 2.6 User Service (8085) — 11 个端点

| 方法 | 路径 | 控制器 | 方法名 | 前端使用 |
|------|------|--------|--------|----------|
| POST | /api/auth/login | AuthController | login | ✅ admin-ui / ✅ merchant-ui |
| POST | /api/auth/register | AuthController | register | ✅ admin-ui / ✅ merchant-ui |
| POST | /api/auth/logout | AuthController | logout | ✅ admin-ui |
| POST | /api/auth/refresh | AuthController | refresh | — |
| POST | /api/auth/change-password | AuthController | changePassword | — |
| GET | /api/auth/validate | AuthController | validateToken | ✅ merchant-ui |
| GET | /api/users/{id} | UserController | getUserById | ✅ merchant-ui |
| PUT | /api/users/{id} | UserController | updateUser | ✅ merchant-ui |
| PUT | /api/users/{id}/disable | UserController | disableUser | ✅ merchant-ui |
| GET | /api/users/page | UserController | getUserPage | ✅ merchant-ui |
| PUT | /api/users/{id}/enable | UserController | enableUser | ✅ merchant-ui |

---

## 三、前端模块使用分析

### 3.1 Admin UI (5173) — 平台管理后台

| 路由 | 页面组件 | 使用的 API 模块 |
|------|----------|----------------|
| /login | LoginView | auth (login) |
| /dashboard | DashboardView | tenant (list) |
| /tenants | TenantList | tenant (CRUD + enable/disable) |
| /tenants/create | TenantCreate | tenant (create) |
| /tenants/:id/edit | TenantEdit | tenant (get, update) |
| /tenants/:tenantId/datasource | DatasourceConfig | datasource (get, update, validate) |
| /tenants/:tenantId/features | FeatureFlags | feature (get, update) |
| /tenants/:tenantId/monitor | MonitorView | monitor (connection-pool, metrics) |

**使用的后端服务:** User Service (auth) + Tenant Admin Service (全部)  
**覆盖的端点:** 18 个 (含 auth)

### 3.2 Merchant UI (5174) — 商户运营后台

| 路由 | 页面组件 | 使用的 API 模块 |
|------|----------|----------------|
| /login | LoginView | auth (login) |
| /dashboard | DashboardView | product (page), inventory (page), order (page) |
| /shop | ProductShop | product (page) |
| /shop/products/:id | ProductDetail | product (getById), cart (add) |
| /products | ProductList | product (list, delete, enable/disable), category (tree) |
| /products/create | ProductCreate | product (create), category (tree) |
| /products/:id/edit | ProductEdit | product (getById, update), category (tree) |
| /cart | CartView | cart (全部), order (create) |
| /categories | CategoryManagement | category (tree, CRUD) |
| /inventory | InventoryView | inventory (page, adjust, preload) |
| /orders | OrderList | order (page, cancel, status) |
| /orders/:orderNo | OrderDetail | order (getByNo, cancel, status) |
| /users | UserManagement | user (page, update, status), auth (register) |

**使用的后端服务:** User Service + Product Service + Cart Service + Order Service  
**覆盖的端点:** 42 个

---

## 四、覆盖率分析

### 4.1 按服务统计

| 服务 | 总端点 | 前端使用 | 未使用 | 使用率 |
|------|--------|---------|--------|--------|
| API Gateway | 1 | 0 | 1 | 0% |
| Tenant Admin | 19 | 14 | 5 | 74% |
| Product | 21 | 13 | 8 | 62% |
| Cart | 9 | 9 | 0 | 100% |
| Order | 8 | 7 | 1 | 88% |
| User | 11 | 10 | 1 | 91% |
| **合计** | **69** | **53** | **16** | **77%** |

### 4.2 未在任意前端中使用的端点（16 个）

这些端点可能用于内部调用或未来扩展：

| 服务 | 端点 | 说明 |
|------|------|------|
| Gateway | POST /csp-report | CSP 安全报告 |
| Admin | PUT .../tenantId/{tenantId} | 更新(按租户ID) |
| Admin | GET .../tenantId/{tenantId} | 查询(按租户ID) |
| Admin | DELETE /api/admin/datasource/{tenantId} | 删除数据源 |
| Admin | POST /api/admin/monitor/{tenantId}/metrics | 记录指标 |
| Product | GET /api/products/search | 搜索商品 |
| Product | GET /api/categories/{id} | 按ID查分类 |
| Product | GET /api/categories | 列所有分类 |
| Product | POST /api/inventory/lock | 锁定库存(内部) |
| Product | POST /api/inventory/release | 释放库存(内部) |
| Product | POST /api/inventory/deduct | 扣减库存(内部) |
| Order | GET /api/orders/{id} | 按ID查订单 |
| Order | GET /api/orders/recent | 近期订单 |
| User | POST /api/auth/refresh | 刷新Token |
| User | POST /api/auth/change-password | 改密(需前端支持) |

### 4.3 关键发现

1. **购物车服务覆盖率 100%** — 所有 9 个端点均被 merchant-ui 使用
2. **用户服务覆盖率 91%** — 仅 change-password 和 refresh 未对接
3. **库存锁操作未对接前端** — lock/release/deduct 为订单服务内部调用，无需前端
4. **Gateway 的 CSP report** — 安全功能，无需前端调用
5. **后续优化** — searchProducts、getCategories/{id}、getCategories/list 可通过 UI 补全

---

## 五、功能验证摘要

| 功能 | 方法 | 结果 |
|------|------|------|
| 用户登录 (POST /api/auth/login) | admin / admin123 | ✅ 200 + JWT Token |
| 商品分页 (GET /api/products/page) | T001 tenant | ✅ 200, 7 products |
| 分类列表 (GET /api/categories) | T001 tenant | ✅ 200, 4 categories |
| 分类树 (GET /api/categories/tree) | T001 tenant | ✅ 可用 |
| 购物车加商品 (POST /api/cart/items) | productId=1001, qty=2 | ✅ 200 |
| 购物车查看 (GET /api/cart/items) | userId=1 | ✅ 200, 显示商品 |
| 订单列表 (GET /api/orders/page) | userId=1 | ✅ 200, 0 orders |
| 网关健康 (GET /actuator/health) | — | ✅ UP (全部6服务) |
| 租户管理 (POST /api/admin/tenants) | T015 | ✅ 200 (Redis降级测试) |
| Redis 降级 | 停止 Redis 后创建 | ✅ 业务不中断 |

---

## 六、架构图

```
┌─────────────────────────────────────────────────────────┐
│                       客户端                              │
│  ┌──────────┐  ┌──────────────┐                         │
│  │ Admin UI │  │ Merchant UI  │                         │
│  │ :5173    │  │ :5174        │                         │
│  └────┬─────┘  └──────┬───────┘                         │
│       │               │                                 │
│       └───────┬───────┘                                 │
│               ▼                                          │
│       ┌──────────────┐                                  │
│       │ API Gateway  │ :8080                            │
│       └──────┬───────┘                                  │
└──────────────┼──────────────────────────────────────────┘
               │
     ┌─────────┼─────────┬──────────┬─────────┬─────────┐
     ▼         ▼         ▼          ▼         ▼         ▼
 ┌──────┐ ┌────────┐ ┌───────┐ ┌────────┐ ┌───────┐ ┌────────┐
 │User  │ │ Tenant │ │Product│ │  Cart   │ │ Order │ │Gateway │
 │Svc   │ │ Admin  │ │ Svc   │ │  Svc    │ │ Svc   │ │(CSP)   │
 │:8085 │ │ :8081  │ │ :8082 │ │  :8083  │ │ :8084 │ │ :8080  │
 └──┬───┘ └───┬────┘ └───┬───┘ └───┬────┘ └───┬───┘ └────────┘
    │         │          │         │          │
    └─────────┴──────────┴─────────┴──────────┘
                         │
                         ▼
              ┌───────────────────┐
              │   MySQL :3307     │
              │   Redis :6379     │
              │   RabbitMQ :5672  │
              └───────────────────┘
```

---

## 七、数据统计

| 指标 | 数值 |
|------|------|
| 后端服务数 | 6 |
| 前端应用数 | 2 |
| API 端点总数 | 69 |
| 前端已使用端点 | 53 |
| 未使用端点 | 16 |
| 整体使用率 | 77% |
| 控制器类总数 | 12 |
| 功能验证用例 | 10 |
| 验证通过 | 10/10 (100%) |

---

*报告由 Claude Code 自动生成*
