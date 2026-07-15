# 功能开关面板 (Feature Flags)

## 页面定位

租户功能特性开关面板，属于平台管控能力。基础设施完整可用，并非临时占位页面。

**访问路径：** `/tenants/{tenantId}/features`

---

## 三个开关明细

存储介质：平台库 `tenant_feature_flag`

| 开关名称 | 存储 Key | 作用说明 | 当前状态 |
|----------|----------|----------|----------|
| 秒杀功能 | `seckill` | 控制租户能否创建秒杀活动、管理秒杀商品 | Flag 框架就绪；秒杀核心业务尚未开发（中长期规划） |
| ES 搜索引擎 | `es_search` | 控制租户是否启用 Elasticsearch 商品检索；product-service 内置降级逻辑：关闭时自动切换数据库模糊查询 | 底层条件注解 `spring.elasticsearch.enabled` 配套，可直接生效 |
| MQ 异步消息 | `mq_async` | 控制订单链路是否启用 RabbitMQ 异步流程；订单模块使用 `@ConditionalOnProperty` 隔离异步逻辑 | 配置体系已完备，开关可直接生效 |

---

## 整体架构机制

```
┌──────────────┐     PUT/GET /api/admin/features/{tenantId}     ┌──────────────────────┐
│  Admin UI    │ ──────────────────────────────────────────────▶ │  Tenant Admin Service │
│  FeatureFlags│ ◀────────────────────────────────────────────── │  (tenant_feature_flag)│
└──────────────┘                                                └──────────┬───────────┘
                                                                          │
                                                    ┌─────────────────────┴────────────┐
                                                    │  平台库 tenant_feature_flag      │
                                                    │  ┌──────────┬─────────┬────────┐│
                                                    │  │tenant_id │feature  │enabled ││
                                                    │  │          │_key     │        ││
                                                    │  ├──────────┼─────────┼────────┤│
                                                    │  │ T001     │seckill  │ true   ││
                                                    │  │ T002     │seckill  │ false  ││
                                                    │  └──────────┴─────────┴────────┘│
                                                    └──────────────────────────────────┘

  微服务查询流程:
  业务代码 → featureFlagApi.isFeatureEnabled(tenantId, "es_search")
           → GET /api/admin/features/{tenantId}/{featureKey}/enabled
           → 返回 boolean
```

### 关键设计决策

- **平台维度存储：** 开关数据存平台库 `tenant_feature_flag`，不属于租户业务库
- **运行时生效：** 所有微服务读取租户特性时，传入 tenantId 获取对应布尔值；切换开关无需重启服务
- **前端对接：** toggle 切换 → PUT 请求持久化到后端 → 业务代码下次读取即生效

---

## 演示与评审提示

- **ES 搜索、MQ 异步消息** 两个开关当前**可完整演示生效**
  - 关闭 `es_search`：商品搜索不走 ES，降级为 SQL 模糊查询
  - 关闭 `mq_async`：订单相关流程不再触发 MQ 异步（延迟取消、事件通知等）
- **秒杀开关**仅管控层就绪，秒杀业务逻辑尚未开发
  - 界面可以正常切换、数据库正常保存
  - 但打开后没有对应的秒杀页面与接口，评审演示时需要主动说明

---

## 后端 API

| 方法 | 路径 | 说明 |
|------|------|------|
| `GET` | `/api/admin/features/{tenantId}` | 获取租户所有功能开关 |
| `PUT` | `/api/admin/features/{tenantId}` | 设置租户某个功能开关 |
| `GET` | `/api/admin/features/{tenantId}/{featureKey}/enabled` | 检查租户某项功能是否启用 |

## 前端文件

| 文件 | 说明 |
|------|------|
| `frontend/admin-ui/src/views/feature/FeatureFlags.vue` | 功能开关管理页面 |
| `frontend/admin-ui/src/api/feature.js` | 功能开关 API 封装 |
| `frontend/admin-ui/src/router/index.js` | 路由 `/tenants/:tenantId/features` |
