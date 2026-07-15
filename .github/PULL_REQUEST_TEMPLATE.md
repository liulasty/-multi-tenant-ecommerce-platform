## 概述

<!-- 简要描述本次 PR 的内容和目的 -->

## 变更类型

- [ ] 新功能 (feature)
- [ ] Bug 修复 (bugfix)
- [ ] 重构 (refactor)
- [ ] 配置/CI (config/ci)
- [ ] 文档 (docs)

## Code Review 自查清单

<!-- 参考 docs/cr-checklist-10.md 完整说明 -->

### P0（必须通过）

- [ ] **密码/密钥硬编码**: 无字面量密码、密钥、Token 硬编码在配置或代码中
- [ ] **空 catch**: catch 块有日志或异常抛出，无空 catch
- [ ] **异步上下文**: @Async/@RabbitListener/@Scheduled 显式传递 tenantId
- [ ] **数据隔离**: Redis Key 通过 TenantKeyHelper 构建，不使用手动拼接
- [ ] **安全基线**: CORS 受信、XSS 转义、SQL 参数化、Gateway 白名单合理

### P1（强烈建议）

- [ ] **ThreadLocal 清理**: setTenantId 配对 finally { clear() }
- [ ] **接口契约**: OpenAPI 文档已同步更新
- [ ] **MQ 可靠性**: 消息体含 tenantId，confirm/returns 已配置
- [ ] **异常日志**: 包含 tenantId 等定位上下文
- [ ] **配置**: 新增配置项支持环境变量覆盖

## 测试

- [ ] 本地编译通过: `mvn clean install -DskipTests`
- [ ] 单元测试通过: `mvn test`
- [ ] P0 集成测试通过: `mvn test -Dgroups=P0-Blocker`

## 关联文档

<!-- 更新了哪些文档 -->
- [ ] OpenAPI 契约: `docs/api-contracts/openapi-core.yaml`
- [ ] 启动指南 / 配置指南
- [ ] 本 PR 不需要更新文档

## 备注

<!-- 需要 reviewer 特别关注的变更或说明 -->
