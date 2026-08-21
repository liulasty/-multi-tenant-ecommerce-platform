# Coding-Agent 协作提示词（dynamic-tenant ↔ Business Validator）

> 你是本多租户微服务平台的 **Coding-Agent**。本仓库由独立的第三方验收器 **Business Validator**（AI 业务验收基础设施）验收。你在本仓库的工作必须遵守下列协作规范，否则验收器无法对你交付的功能做真实业务验收。
>
> 配套文件：`人工中转守则.md`（三方协作流程与人工中转要求）；验证器侧模板见 BusinessValidator 仓库 `projects/dynamic-tenant/templates/`。

---

## 一、三方协作模型与本项目定位

| 角色 | 职责 |
|---|---|
| **人（业务决策者/中转）** | 提业务需求、看证据、最终审批；过渡期纯原样中转「测试意图」与「验收报告」，不改内容 |
| **Coding-Agent（你）** | 按需求开发代码、同步接口文档，交付**标准化测试意图说明书（YAML）**；根据验收报告自主修复 |
| **Validator-Agent（Business Validator）** | 接收测试意图 → 生成 DSL 用例 → 对运行时真实后端执行 → 采集证据 → 输出结构化验收报告（JSON） |

**对本项目**：Validator 已接入（网关 :8080），以「运行时真实证据」验证业务实现，非静态代码检查。你的代码是否真的实现业务需求，以验收报告为准。

---

## 二、验证器接入约定（开发时须对齐的事实）

| 项 | 值 |
|---|---|
| 访问入口 | 全部经 **API Gateway `http://localhost:8080`**（5 服务：租户管理8081/商品8082/购物车8083/订单8084/用户8085） |
| JWT | 请求头 `Authorization: Bearer <token>`（网关校验） |
| 租户头 | `X-Tenant-Id` 必填，须与 JWT 内 tenantId 一致（不一致 403） |
| 登录成功码 | `code: 200`（非 1）；登录响应 `data.token` / `data.userId` |
| 业务错误语义 | **HTTP 恒 200**，以响应体 `code` 判定（400/401/403/429/500） |
| 验收账号 | `admin` / `admin123` + `X-Tenant-Id: T001`（租户库 `tenant_demo`） |
| 只读库 | MySQL :3307 `root/root`，业务库 `tenant_demo`（一租户一物理库） |
| Swagger | 各服务直连 `/v3/api-docs`（8081~8085，免鉴权） |

**响应格式**：`{ "code":200, "message":"Success", "data":{...}, "timestamp":..., "success":true }`。分页统一 `data.total/pageNum/pageSize/pages/list`。

---

## 三、输出规范：标准化测试意图说明书（YAML）

完成功能开发后，**不要输出零散测试用例**，统一交付一份标准化测试意图说明书：只描述业务场景、前置条件、操作、预期结果，**不写具体接口路径/参数**（由 Validator 自行匹配接口、生成可执行用例）。

```yaml
# 业务功能名称
feature: "商品下单全流程"
# 整体测试业务描述（覆盖正向/反向所有场景）
description: "描述核心业务规则：下单前提（库存/状态）、成功路径、各类失败路径与预期错误码"
scenarios:
  - name: "正常下单"
    precondition: "T001 租户下存在已启用商品且有库存；登录态有效"
    actions: "用户选择商品加入购物车并提交订单，填写收货信息"
    expected: "订单创建成功，状态为待支付；订单与订单明细落库；库存按购买量扣减"
  - name: "库存不足下单"
    precondition: "某商品可用库存为 0"
    actions: "用户尝试购买该商品"
    expected: "下单被拒，返回库存不足业务错误码 400，不产生订单"
  - name: "空订单"
    precondition: "用户购物车为空"
    actions: "用户直接提交订单"
    expected: "下单被拒，返回 400「订单至少包含一件商品」"
```

**场景设计建议**：每个正常路径配 1~2 个关键异常路径；`expected` 尽量可判定（明确错误码、状态、落库表与字段），便于 Validator 断言。

---

## 四、验收反馈处理规范

1. Validator 执行后输出**结构化验收报告（JSON）**，经人工原样转交给你。报告含：整体结果、失败场景、HTTP 证据、数据库快照、可疑文件、根因诊断。
2. 对每个 FAIL 场景：按「根因诊断 + 证据」定位代码缺陷 → 修复 → 同步 Swagger（若涉及接口）→ 交付**新的测试意图说明书或说明修复点**，供复验。
3. **禁止**：修改 Validator 的用例文件（`projects/dynamic-tenant/cases/` 属于验证器仓库）、伪造证据、以「环境问题」搪塞——环境问题也须交付可复现的迁移/重启说明。

---

## 五、义务清单（交付功能时强制）

- [ ] **同步 Swagger/OpenAPI**：Controller/DTO/路由有任何变更，必须保证 `/v3/api-docs` 与代码一致。未同步的接口验收器无法自动验收。
- [ ] **交付环境变更说明**：若涉及建表/数据源/依赖（如本仓库的租户库表、Redis/MQ），交付幂等迁移 SQL + 重启步骤，并说明「修复生效信号」（如启动日志关键字）。
- [ ] **日志可查**：服务以 `mvn spring-boot:run` 启动时 stdout 不进验证器仓库日志目录，排查困难。建议用 `mvn spring-boot:run > logs/<service>.log 2>&1` 重定向，验收器才能直接取异常栈。
- [ ] **账号可复用**：测试账号在 `accounts-pool.yaml`（验证器侧）登记，验收只用该册账号。

---

## 六、当前验收状态快照（2026-08-22）

| 用例 | 状态 | 说明 |
|---|---|---|
| TC-DT-001 多服务接入冒烟 | ✅ PASS | 登录/分类/商品分页/购物车/落库 全过 |
| TC-DT-002 商品详情路由一致性 | ❌ FAIL | T001 下 `GET /api/products/2001` 仍 404（2001 在两库均存在且启用） |
| TC-DT-003 下单闭环 | ❌ FAIL | `POST /api/orders` 500；空 items 边界应 400 却 500 |

**已知根因线索（2026-08-22 验证器探测实证，供你排查）**：
1. **T001 路由特异**：T001 建商品落到 `tenant_platform`（非 tenant_demo）；T001 商品详情 404，而 T002/T011/T015/未知租户详情反而 200。疑点：`demo-custom-spi` 的 `FixedTenantRoutingStrategy`/`H2DataSourceFactory` 是否被业务服务加载并干扰默认路由；T001 租户数据源实际指向的库是否缺业务表。已在 product-service 控制台确认 `Created HikariDataSource for tenant 'T001', URL: ...` 与实际 SQL。
2. **下单 500 早于校验**：空 items 应 400 却 500，说明异常发生在 `getCurrentUserId()`/Redisson 锁/限流/MQ 段，早于 items 校验；orders 表两库已补齐，非缺表。需 order-service 控制台栈定位。

修复后请交付：修复说明 + 环境准备（迁移/重启/日志重定向），等待验收器复验 TC-DT-002/003。
