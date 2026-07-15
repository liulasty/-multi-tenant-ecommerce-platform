# CI 检查工具集

> 用于自动化多租户平台开发流程规范中的可检测项。

## 目录

1. [密钥硬编码检测](#1-密钥硬编码检测)
2. [空 catch / Checkstyle 规则](#2-空-catch--checkstyle-规则)
3. [SonarQube 自定义规则](#3-sonarqube-自定义规则)
4. [安全响应头 Filter](#4-安全响应头-filter)
5. [接入 CI 流水线](#5-接入-ci-流水线)

---

## 1. 密钥硬编码检测

**目录:** `secret-detection/`

**文件:**

| 文件 | 用途 |
|------|------|
| `ci-secret-scan.sh` | CI 扫描脚本，支持暂存/全仓库两种模式 |
| `secrets-patterns.txt` | 自定义正则规则库 |
| `install-pre-commit-hook.sh` | 一键安装 pre-commit hook |

### 本地接入

```bash
# 安装 pre-commit hook
bash tools/ci-checks/secret-detection/install-pre-commit-hook.sh

# 手动扫描暂存文件
bash tools/ci-checks/secret-detection/ci-secret-scan.sh

# 跳过检测(特殊场景)
git commit -m "feat: ... [skip-secret-scan]" --no-verify
```

### CI 接入

```bash
# 全仓库扫描
bash tools/ci-checks/secret-detection/ci-secret-scan.sh --ci
```

### 集成到 Maven 构建

```xml
<!-- pom.xml: 绑定到 validate 阶段 -->
<plugin>
    <groupId>org.codehaus.mojo</groupId>
    <artifactId>exec-maven-plugin</artifactId>
    <version>3.4.1</version>
    <executions>
        <execution>
            <id>secret-scan</id>
            <phase>validate</phase>
            <goals><goal>exec</goal></goals>
            <configuration>
                <executable>bash</executable>
                <arguments>
                    <argument>tools/ci-checks/secret-detection/ci-secret-scan.sh</argument>
                    <argument>--ci</argument>
                </arguments>
            </configuration>
        </execution>
    </executions>
</plugin>
```

---

## 2. 空 catch / Checkstyle 规则

**目录:** `checkstyle/`

**文件:**

| 文件 | 用途 |
|------|------|
| `empty-catch-check.xml` | Checkstyle 规则配置，检测空 catch 块 |

### Maven 接入

```xml
<!-- pom.xml (parent 或每个服务模块) -->
<build>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-checkstyle-plugin</artifactId>
            <version>3.5.0</version>
            <configuration>
                <configLocation>tools/ci-checks/checkstyle/empty-catch-check.xml</configLocation>
                <failOnViolation>true</failOnViolation>
                <violationSeverity>error</violationSeverity>
            </configuration>
            <executions>
                <execution>
                    <id>checkstyle-validate</id>
                    <phase>validate</phase>
                    <goals><goal>check</goal></goals>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

**依赖:**

```xml
<dependency>
    <groupId>com.puppycrawl.tools</groupId>
    <artifactId>checkstyle</artifactId>
    <version>10.18.2</version>
    <scope>build</scope>
</dependency>
```

### 手动运行

```bash
mvn validate
```

---

## 3. SonarQube 自定义规则

**目录:** `sonarqube/`

**文件:**

| 文件 | 用途 |
|------|------|
| `sonar-rules.xml` | 自定义规则定义（参考用，需导入 SonarQube） |

### 接入方式

1. 安装 SonarQube（本地或 CI）
2. 创建质量配置（Quality Profile）
3. 将 `DT-RULE-01` 至 `DT-RULE-08` 添加到质量配置
4. 在项目根目录创建 `sonar-project.properties`:

```properties
sonar.projectKey=dynamic-tenant
sonar.projectName=Multi-Tenant E-Commerce Platform
sonar.host.url=http://localhost:9000
sonar.sourceEncoding=UTF-8
sonar.sources=.
sonar.java.binaries=.
sonar.inclusions=**/*.java,**/*.xml
sonar.exclusions=**/target/**
```

**规则速查:**

| ID | 规则 | Severity | 类型 |
|----|------|----------|------|
| DT-RULE-01 | 空 catch 块禁止 | BLOCKER | BUG |
| DT-RULE-02 | @Async 未显式传递 tenantId | CRITICAL | CODE_SMELL |
| DT-RULE-03 | MyBatis SQL 注入 | CRITICAL | VULNERABILITY |
| DT-RULE-04 | Redis Key 未用 TenantKeyHelper | BLOCKER | BUG |
| DT-RULE-05 | 硬编码密码/密钥 | BLOCKER | VULNERABILITY |
| DT-RULE-06 | MQ 消息体未携带 tenantId | CRITICAL | BUG |
| DT-RULE-07 | ThreadLocal 未清理 | BLOCKER | BUG |
| DT-RULE-08 | 锁 Key 未包含租户 ID | CRITICAL | BUG |

---

## 4. 安全响应头 Filter

**目录:** `security-headers/`

**文件:**

| 文件 | 用途 |
|------|------|
| `SecurityHeadersGatewayFilter.java` | Spring Cloud Gateway 全局 Filter |

### 接入方式

1. 将 `SecurityHeadersGatewayFilter.java` 复制到 `api-gateway` 模块:

```
api-gateway/src/main/java/com/tenant/ecommerce/gateway/filter/
```

2. Spring Boot 自动扫描 `@Component`，无需额外配置

3. 如需生产环境 HSTS，设置环境变量：

```bash
export PRODUCTION=true
```

### Filter 覆盖的安全响应头

| 头名称 | 值 | 作用 |
|--------|-----|------|
| `X-Content-Type-Options` | `nosniff` | 禁止 MIME 嗅探 |
| `X-Frame-Options` | `DENY` | 防止点击劫持 |
| `X-XSS-Protection` | `1; mode=block` | XSS 过滤 |
| `Strict-Transport-Security` | `max-age=31536000; includeSubDomains` | 强制 HTTPS |
| `Content-Security-Policy` | `default-src 'self'...` | 内容安全策略 |
| `Referrer-Policy` | `strict-origin-when-cross-origin` | 来源引用控制 |
| `Permissions-Policy` | `camera=(), microphone=()...` | 功能权限控制 |
| `Cache-Control` | `no-store` | 敏感数据不缓存 |
| `X-Permitted-Cross-Domain-Policies` | `none` | Flash 跨域禁止 |

---

## 5. 接入 CI 流水线

### GitHub Actions 示例

```yaml
# .github/workflows/ci-checks.yml
name: CI Checks

on:
  pull_request:
    branches: [ main, develop ]
  push:
    branches: [ main, develop ]

jobs:
  security-scan:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - name: 密钥硬编码检测
        run: bash tools/ci-checks/secret-detection/ci-secret-scan.sh --ci

  checkstyle:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'
          cache: maven
      - name: Checkstyle 验证
        run: mvn validate -DskipTests

  sonarqube:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: SonarQube 扫描
        run: mvn verify sonar:sonar -Dsonar.host.url=${{ secrets.SONAR_HOST_URL }}
```

### 接入清单

- [ ] GitHub Actions: 复制 `.github/workflows/ci-checks.yml`
- [ ] Secret 扫描: 运行 `install-pre-commit-hook.sh`
- [ ] Checkstyle: 在项目中添加 `maven-checkstyle-plugin` 配置
- [ ] SonarQube: 导入自定义规则 + 配置 `sonar-project.properties`
- [ ] 安全头 Filter: 复制 `SecurityHeadersGatewayFilter.java` 到网关模块
