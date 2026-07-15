# Config Refactoring — 环境变量迁移实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将 5 个微服务 + 1 个网关中所有硬编码的密码/密钥/连接地址迁移到环境变量，消除配置安全债。

**Architecture:** 轻量方案——环境变量 + application.yml 中 `${VAR:default}` 占位符。不引入 Spring Cloud Config 或其他配置中心（MVP 阶段避免过度设计）。所有敏感值统一命名规则 `TENANT_*`，非敏感环境变量用 `*_HOST`/`*_PORT` 模式统一管理。

**Tech Stack:** Spring Boot 3.2.5, Docker Compose, Maven

---

## 1. 环境变量命名规范

### 敏感值（不允许默认值，生产必须强制设置）

| 环境变量 | 目标服务 | 当前 YAML 中的值 |
|----------|----------|-------------------|
| `TENANT_DB_PASSWORD` | 全部 5 个服务 | `root` |
| `TENANT_RABBITMQ_PASSWORD` | product/order/cart/user | `guest` |
| `TENANT_DS_ENCRYPTION_KEY` | tenant-admin-service | `change-this-secret-key-in-production` |
| `TENANT_DEFAULT_ADMIN_PASSWORD` | tenant-admin-service | `Admin@123456`（PR 3.1 新增） |
| `TENANT_JWT_SECRET` | gateway + user-service | `YourSuperSecretKeyForJWT...` |

### 非敏感值（可带开发期默认值）

| 环境变量 | 目标服务 | 默认值 |
|----------|----------|--------|
| `TENANT_DB_HOST` | 全部 | `localhost` |
| `TENANT_DB_PORT` | 全部 | `3306` |
| `TENANT_DB_USERNAME` | 全部 | `root` |
| `TENANT_RABBITMQ_HOST` | product/order/cart/user | `localhost` |
| `TENANT_RABBITMQ_PORT` | product/order/cart/user | `5672` |
| `TENANT_RABBITMQ_USERNAME` | product/order/cart/user | `guest` |
| `TENANT_REDIS_HOST` | 全部 | `localhost` |
| `TENANT_REDIS_PORT` | 全部 | `6379` |

### 统一 JWT 配置路径

**当前问题：** gateway 用 `jwt.secret`，user-service 用 `user.jwt.secret` — 两个不同路径，但使用同一个密钥。

**方案：** 统一使用 `jwt.secret` 和 `jwt.expiration-hours` 两个属性路径，两边代码各自按自己的路径读取，但通过同一个环境变量 `TENANT_JWT_SECRET` 赋值：
```yaml
# gateway
jwt:
  secret: ${TENANT_JWT_SECRET}
# user-service  
user:
  jwt:
    secret: ${TENANT_JWT_SECRET}  # 同一个环境变量
```

---

## 2. .env.example 模板

根目录创建 `.env.example`（纳入版本控制，`.env` 本身加 `.gitignore`）：

```bash
# ==============================================================================
# 多租户电商平台 — 本地开发环境变量模板
# 复制为 .env 并根据本地环境修改
# ==============================================================================

# --- Database ---
TENANT_DB_HOST=localhost
TENANT_DB_PORT=3306
TENANT_DB_USERNAME=root
TENANT_DB_PASSWORD=root

# --- Redis ---
TENANT_REDIS_HOST=localhost
TENANT_REDIS_PORT=6379

# --- RabbitMQ ---
TENANT_RABBITMQ_HOST=localhost
TENANT_RABBITMQ_PORT=5672
TENANT_RABBITMQ_USERNAME=guest
TENANT_RABBITMQ_PASSWORD=guest

# --- JWT ---
TENANT_JWT_SECRET=YourSuperSecretKeyForJWTTokenGenerationMustBeAtLeast256BitsLong!

# --- Tenant Admin ---
TENANT_DS_ENCRYPTION_KEY=change-this-secret-key-in-production
TENANT_DEFAULT_ADMIN_PASSWORD=Admin@123456
```

---

## 2. 文件结构

| # | 文件 | 操作 | 说明 |
|---|------|------|------|
| 1 | `.env.example` | **创建** | 环境变量模板（入版本控制） |
| 2 | `.gitignore` | **修改** | 添加 `.env` 排除规则 |
| 3 | `docs/deploy/env-override.sh` | **创建** | env 文件加载脚本（Linux/Mac startup 用） |
| 4 | `start-all.bat` / `start-all.sh` | **修改** | 启动前 source .env |
| 5-9 | 各服务 `application.yml` × 5 | **修改** | ${VAR:default} 替换硬编码值 |
| 10 | `api-gateway application.yml` | **修改** | 消除 redis 重复定义 + 密码 env |
| 11 | `user-service application.yml` | **修改** | `user.jwt.secret` 改为引用 `TENANT_JWT_SECRET` |
| 12 | `docs/deploy/docker-compose.yml` | **修改** | 各 service 的 environment 块注入变量 |
| 13 | `tools/ci-checks/secret-detection/secrets-patterns.txt` | **修改** | 增加 `TENANT_DEFAULT_ADMIN_PASSWORD` 检测规则 |
| 14 | `docs/development-workflow-specification.md` | **修改** | 更新配置规范引用 |

---

## 3. 各服务 YAML 改动清单

### 统一替换模式

每个 `application.yml` 中的敏感字段按以下模式替换:

```yaml
# 修改前
spring:
  datasource:
    url: jdbc:mysql://localhost:3307/tenant_platform?...
    username: root
    password: root

# 修改后
spring:
  datasource:
    url: jdbc:mysql://${TENANT_DB_HOST:localhost}:${TENANT_DB_PORT:3306}/tenant_platform?...
    username: ${TENANT_DB_USERNAME:root}
    password: ${TENANT_DB_PASSWORD}
```

### 各服务具体改动点

**tenant-admin-service:**
- `spring.datasource.password` → `${TENANT_DB_PASSWORD}`
- `spring.datasource.url` → 使用 `${TENANT_DB_HOST}` + `${TENANT_DB_PORT}`
- `tenant.db.host/port/username/password` → 对应环境变量
- `tenant.default-admin.initial-password` → `${TENANT_DEFAULT_ADMIN_PASSWORD}`
- `tenant.datasource.encryption.secret-key` → `${TENANT_DS_ENCRYPTION_KEY}`
- `spring.rabbitmq.password` → `${TENANT_RABBITMQ_PASSWORD}`

**api-gateway:**
- `jwt.secret` → `${TENANT_JWT_SECRET}`（已有 `${JWT_SECRET:...}`，统一更名为 `TENANT_JWT_SECRET`）
- `spring.data.redis` 和 `spring.redis` 重复定义 → 合并为仅保留 `spring.data.redis`，删除顶层 `spring.redis`

**user-service:**
- `spring.datasource.password` → `${TENANT_DB_PASSWORD}`
- `user.jwt.secret` → `${TENANT_JWT_SECRET}`（从硬编码改为环境变量引用）
- `spring.rabbitmq.password` → `${TENANT_RABBITMQ_PASSWORD}`

**product-service, cart-service, order-service:**
- `spring.datasource.password` → `${TENANT_DB_PASSWORD}`
- `spring.rabbitmq.password` → `${TENANT_RABBITMQ_PASSWORD}`

---

## 4. Docker Compose 注入

修改 `docs/deploy/docker-compose.yml`，为每个 service 添加 `environment` 块:

```yaml
services:
  tenant-admin:
    # ... existing config
    environment:
      - TENANT_DB_HOST=mysql
      - TENANT_DB_PORT=3306
      - TENANT_DB_USERNAME=root
      - TENANT_DB_PASSWORD=${DB_PASSWORD:-root}
      - TENANT_DS_ENCRYPTION_KEY=${DS_ENCRYPTION_KEY:-change-this-secret-key}
      - TENANT_DEFAULT_ADMIN_PASSWORD=${DEFAULT_ADMIN_PWD:-Admin@123456}
```

各服务只注入自己需要的变量（不必全部注入）。`docker-compose.yml` 本身使用 `- VAR:${HOST_VAR:-default}` 模式引用宿主机的环境变量。

---

## 5. 启动脚本注入

**start-all.sh (Linux/Mac):**
```bash
# 自动加载 .env（如果存在）
if [ -f .env ]; then
  set -a
  source .env
  set +a
fi
```

**start-all.bat (Windows):**
```batch
@echo off
REM 从 .env 文件加载环境变量（如果有）
if exist .env (
  for /f "usebackq delims=" %%a in (.env) do set %%a
)
```

---

## 6. CI 密钥扫描规则更新

在 `tools/ci-checks/secret-detection/secrets-patterns.txt` 中：

新增规则：
```
# PR 3.1 新增的默认管理员密码 — 必须走环境变量
tenant\.default-admin\.initial-password:\s*['\"]?(?!\$\{)[^'\"\s]+|HIGH|默认管理员密码使用了字面值而非环境变量引用
```

已有规则确认能覆盖：
- `password:\s*['\"]?(?!\$\{)[^'\"\s]{4,}['\"]?$` — 会检测 `password: root` ✅
- `secret-key:\s*...` — 会检测 `secret-key: change-this-secret` ✅
- `jwt\.secret:\s*...` — 会检测 `jwt.secret: YourSuperSecret` ✅
  - 但注意：`user.jwt.secret` 也会被匹配，因为 `jwt\.secret` 正则匹配包含 `user.jwt.secret`。需要确认。

检查 `jwt\.secret` 正则：`jwt\.secret:\s*['\"]?(?!\$\{)[^'\"\s]{8,}` — 匹配 `jwt.secret: xxx` 和 `user.jwt.secret: xxx`。如果在 `user.jwt.secret: ${TENANT_JWT_SECRET}` 中，`${TENANT_JWT_SECRET}` 有 `${` 前缀，会被 `(?!\$\{)` 断言跳过。✅ 通过。

---

## 7. 共享配置评估

**方案：** 不引入 Spring Cloud Config，不使用 bootstrap.yml。改用以下轻量策略：

1. **环境变量约定优先**：所有跨服务共享的配置（DB 连接参数、Redis 地址、JWT 密钥）统一用 `TENANT_*` 环境变量，各服务各自引用
2. **profile 覆盖**：保留 `application-dev.yml` 模式（已有 tenant-admin-service 和 product-service 使用），新增共享 profile 文件场景时用 `spring.profiles.include` 引用
3. **构建期模板**：如后续需要统一管理非敏感配置，可在 parent POM 中用 `maven-resources-plugin` 做 resource filtering（当前阶段不需要）

**不采用 Spring Cloud Config 的理由：** 项目中无配置中心基础设施，引入后每个服务需加依赖 + 启动依赖 config-server，6 个服务都依赖一个配置服务本身就是单点。对于 MVP 阶段，环境变量 + Docker Compose 就能满足需求。

---

## 8. 任务列表

### Task 1: 创建环境变量模板 + 更新 .gitignore

- [ ] 创建 `.env.example`（见上文第 2 节）
- [ ] `.gitignore` 中添加 `.env`（如果还不存在）

### Task 2: 修改 tenant-admin-service application.yml

- [ ] 替换 `spring.datasource.password` 为 `${TENANT_DB_PASSWORD}`
- [ ] 替换 `spring.datasource.url` 为 `${TENANT_DB_HOST:localhost}:${TENANT_DB_PORT:3306}`
- [ ] 替换 `tenant.db.*` 四个属性为环境变量
- [ ] 替换 `tenant.default-admin.initial-password` 为 `${TENANT_DEFAULT_ADMIN_PASSWORD}`
- [ ] 替换 `tenant.datasource.encryption.secret-key` 为 `${TENANT_DS_ENCRYPTION_KEY}`
- [ ] 替换 `spring.rabbitmq.password` 为 `${TENANT_RABBITMQ_PASSWORD}`

### Task 3: 修改 api-gateway application.yml

- [ ] 替换 `jwt.secret` 环境变量名: `JWT_SECRET` → `TENANT_JWT_SECRET`
- [ ] 检查 `spring.data.redis` 和 `spring.redis` 重复: 删除顶层 `spring.redis` 块，只保留 `spring.data.redis`

### Task 4: 修改 user-service application.yml

- [ ] 替换 `spring.datasource.password` 为 `${TENANT_DB_PASSWORD}`
- [ ] 替换 `user.jwt.secret` 为 `${TENANT_JWT_SECRET}`（当前是硬编码字面值）
- [ ] 替换 `spring.rabbitmq.password` 为 `${TENANT_RABBITMQ_PASSWORD}`

### Task 5: 修改 product-service / cart-service / order-service application.yml

- [ ] 替换各自 `spring.datasource.password` 为 `${TENANT_DB_PASSWORD}`
- [ ] 替换各自 `spring.rabbitmq.password` 为 `${TENANT_RABBITMQ_PASSWORD}`

### Task 6: 更新 Docker Compose

- [ ] 为 `docs/deploy/docker-compose.yml` 中每个 service 添加 environment 注入块

### Task 7: 更新 CI 扫描规则

- [ ] `tools/ci-checks/secret-detection/secrets-patterns.txt` 增加 `initial-password` 检测规则

### Task 8: 更新规范文档

- [ ] `docs/development-workflow-specification.md` 中更新配置规范示例

---

## 自检清单

- [ ] 每个服务编译通过: `mvn compile -pl <service> -DskipTests`
- [ ] 全项目编译通过: `mvn compile -DskipTests`
- [ ] 单元测试通过: `mvn test -pl product-service,cart-service,order-service -Dsurefire.failIfNoSpecifiedTests=false`
- [ ] CI 扫描能检测到新的 `TENANT_DEFAULT_ADMIN_PASSWORD` 硬编码
- [ ] `.env.example` 入版本库，`.env` 在 `.gitignore` 中
- [ ] `start-all.sh` / `start-all.bat` 能加载 `.env`
- [ ] Docker Compose 各服务 environment 块只注入需要的变量
