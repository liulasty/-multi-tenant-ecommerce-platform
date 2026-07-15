# Code Review 时必查的 10 条

> 适用于 PR 审查，按检查优先级排序。前 5 条 **P0 阻断**，后 5 条 **P1 重要**。

---

## P0: 阻断合并（必须通过）

### 1. 密码/密钥硬编码
**查:** YAML/Properties/Java 文件中是否有字面量密码、密钥、Token

```yaml
# ❌ 禁止
spring.datasource.password: root123456
jwt.secret: your-256-bit-secret

# ✅ 正确
spring.datasource.password: ${DB_PASSWORD}
jwt.secret: ${JWT_SECRET}
```

**CI 工具:** `tools/ci-checks/secret-detection/ci-secret-scan.sh`（pre-commit + CI 自动拦截）

---

### 2. 空 catch / 静默失败
**查:** catch 块是否空实现或只打了一行注释

```java
// ❌ 禁止 — 等于没处理
try { risky(); } catch (Exception e) {}

// ✅ 正确
try { risky(); } catch (Exception e) {
    log.error("操作失败, context={}", tenantId, e);
    throw new BusinessException("操作失败", e);
}
```

**Checkstyle:** `tools/ci-checks/checkstyle/empty-catch-check.xml`（`mvn validate` 拦截）

---

### 3. 异步任务 / MQ 上下文传递
**查:** @Async/@RabbitListener/@Scheduled 方法是否显式设置 tenantId

```java
// ❌ 禁止 — ThreadLocal 不会自动继承
@Async
public void processAsync() {
    // TenantContext.getTenantId() → null！
}

// ✅ 正确 — 从参数显式设置
@Async
public void processAsync(String tenantId, ...) {
    TenantContext.setTenantId(tenantId);
    try { ... } finally { TenantContext.clear(); }
}
```

---

### 4. 多租户数据隔离
**查:** Redis Key 是否通过 `TenantKeyHelper` 构建，分布式锁 Key 是否带租户前缀

```java
// ❌ 禁止
redisTemplate.opsForValue().get("product:" + productId);
rLock = redissonClient.getLock("order:create:" + userId);

// ✅ 正确
redisTemplate.opsForValue().get(
    TenantKeyHelper.buildRedisKey("product", productId.toString()));
rLock = redissonClient.getLock(
    TenantKeyHelper.buildRedisKey("lock:order:create", userId.toString()));
```

---

### 5. 安全基线
**查:**
- CORS 是否只允许受信域名（不设为 `*`）
- 用户输入输出是否经过转义
- SQL 是否使用参数化查询（`#{}` 而非 `${}`）
- Gateway 白名单路由是否合理（`/api/admin/**` 需要认证）

---

## P1: 强烈建议修复

### 6. ThreadLocal 清理
**查:** `TenantContext.setTenantId()` 是否配对 `finally { TenantContext.clear(); }`

```java
// ✅ 必须用 try-finally 包裹
TenantContext.setTenantId(tenantId);
try {
    // 业务逻辑
} finally {
    TenantContext.clear();
}
```

---

### 7. 接口契约一致
**查:**
- 接口变更后 OpenAPI 文档是否同步更新（`docs/api-contracts/openapi-core.yaml`）
- 新增枚举值是否通知前端团队
- 错误码是否文档化

---

### 8. MQ 消息投递可靠性
**查:**
- 消息体是否包含 `tenantId` 字段
- `publisher-confirm` 和 `publisher-returns` 是否配置
- 消费者是否有重试和死信策略

---

### 9. 异常日志包含上下文
**查:** 异常日志是否包含了定位问题所需的上下文（tenantId、业务 ID、请求参数）

```java
// ❌ 不足 — 无法定位哪个租户出了问题
log.error("操作失败", e);

// ✅ 完整
log.error("库存扣减失败, tenantId={}, productId={}, quantity={}",
        tenantId, productId, quantity, e);
```

---

### 10. 配置环境变量化
**查:** 新增的配置项是否支持环境变量覆盖（`${VAR:default}`）

```yaml
# ✅ 好的实践: 环境变量 + 开发期默认值
feature:
  timeout-seconds: ${FEATURE_TIMEOUT:30}
  retry-count: ${FEATURE_RETRY:3}
```

---

## 速查表

| # | 检查项 | 优先级 | 自动检测 | 违反后果 |
|---|--------|--------|----------|----------|
| 1 | 密码/密钥硬编码 | **P0** | ✅ CI 扫描 | 安全漏洞 |
| 2 | 空 catch | **P0** | ✅ Checkstyle | 问题不可追踪 |
| 3 | 异步上下文丢失 | **P0** | ❌ 人工 | 数据损坏/隔离失效 |
| 4 | 数据隔离失效 | **P0** | ❌ 人工 | 租户数据交叉 |
| 5 | 安全基线 | **P0** | ✅ CI | XSS/注入/CORS 漏洞 |
| 6 | ThreadLocal 清理 | P1 | ❌ 人工 | 内存泄漏/上下文污染 |
| 7 | 接口契约同步 | P1 | ❌ 人工 | 前后端不匹配 |
| 8 | MQ 可靠性 | P1 | ❌ 人工 | 消息丢失 |
| 9 | 异常日志上下文 | P1 | ❌ 人工 | 排查困难 |
| 10 | 配置环境变量化 | P1 | ❌ 人工 | 运维困难 |

---

> **将此清单贴在 PR 模板中:** 创建 `.github/PULL_REQUEST_TEMPLATE.md` 后每次提 PR 自动加载。
