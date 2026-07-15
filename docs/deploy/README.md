# Multi-Tenant E-Commerce Platform - Deployment Guide
# 多租户电商平台 — 部署指南

---

## 项目概述 / Project Overview

多租户SaaS电商订单管理平台，基于Spring Cloud微服务架构。每个租户（商户）拥有独立物理数据库，通过自研动态数据源Starter实现请求级路由。平台支持Redis缓存购物车、分布式锁防超卖、RabbitMQ异步订单处理、ES商品检索。

A multi-tenant e-commerce platform built with Spring Boot microservices. Each tenant (merchant) gets an isolated database schema while sharing the same service instances. The platform supports dynamic data source routing, Redis-backed cart sessions, and distributed order processing.

## 架构图 / Architecture

```
 客户端 (Browser / API Client)
        |
        v
  API Gateway (8080)       ← JWT鉴权 / 租户状态拦截 / 全局限流
  /    |    |    |    \
  v    v    v    v    v
 TM   PS   CS   OS   US    ← 5个微服务
8081 8082 8083 8084 8085
        |
   DynamicDataSource        ← 自研Starter：按租户ID路由到独立物理库
        |
  +-----+------+
  |            |
平台库         租户独立库 (x N)
(元数据)      (一租户一库)
        |
  +-----+-----+-----+
  |     |     |     |
MySQL  Redis RabbitMQ ES(opt)
```

**图例 / Legend:**
- TM = Tenant Admin Service / 租户管理 (8081)
- PS = Product Service / 商品服务 (8082)
- CS = Cart Service / 购物车服务 (8083)
- OS = Order Service / 订单服务 (8084)
- US = User Service / 用户服务 (8085)

## 前置条件 / Prerequisites

- **JDK 17+** (Spring Boot 3.x 必需)
- **Node.js 18+** (前端工程)
- **Maven 3.8+** (后端构建)
- **Docker Desktop** (基础设施: MySQL, Redis, RabbitMQ)
- **MySQL Client** (数据库初始化)

## 快速启动 / Quick Start

```bash
# 1. 启动基础设施 (MySQL/Redis/RabbitMQ/ES)
docker-compose -f docs/deploy/docker-compose.yml up -d

# 2. 初始化平台数据库
mysql -h localhost -u root -proot < docs/database/platform-schema.sql

# 3. 创建测试租户库
mysql -h localhost -u root -proot -e "CREATE DATABASE IF NOT EXISTS tenant_test CHARACTER SET utf8mb4;"
mysql -h localhost -u root -proot tenant_test < docs/database/tenant-template-schema.sql

# 4. 编译全部后端服务
mvn clean install -DskipTests

# 5. 启动微服务（依次启动）
mvn -pl api-gateway spring-boot:run          # 网关 (8080)
mvn -pl tenant-admin-service spring-boot:run # 租户管理 (8081)
mvn -pl user-service spring-boot:run         # 用户服务 (8085)
mvn -pl product-service spring-boot:run      # 商品服务 (8082)
mvn -pl cart-service spring-boot:run         # 购物车 (8083)
mvn -pl order-service spring-boot:run        # 订单服务 (8084)

# 6. 启动前端
cd frontend/admin-ui && npm install && npm run dev      # 管理后台 (5173)
cd frontend/merchant-ui && npm install && npm run dev   # 商户后台 (5174)
```

## 访问地址 / Access URLs

| 组件 | URL | 端口 |
|------|-----|------|
| API Gateway | http://localhost:8080 | 8080 |
| 管理后台 (dev) | http://localhost:5173 | 5173 |
| 商户后台 (dev) | http://localhost:5174 | 5174 |
| Swagger (Gateway) | http://localhost:8080/swagger-ui.html | 8080 |
| Swagger (Admin) | http://localhost:8081/swagger-ui.html | 8081 |
| Swagger (Products) | http://localhost:8082/swagger-ui.html | 8082 |
| RabbitMQ 控制台 | http://localhost:15672 (guest/guest) | 15672 |

## 微服务列表 / Microservices

| 服务 | 端口 | 说明 |
|------|------|------|
| api-gateway | 8080 | API网关：限流、路由、JWT认证、租户状态拦截 |
| tenant-admin-service | 8081 | 租户管理：CRUD、数据源配置、功能白名单、连接池监控 |
| product-service | 8082 | 商品服务：商品/分类/库存CRUD、Redis缓存、ES搜索 |
| cart-service | 8083 | 购物车：Redis Hash存储、定时持久化、30天过期清理 |
| order-service | 8084 | 订单服务：状态机流转、分布式锁、MQ异步、超时自动取消 |
| user-service | 8085 | 用户服务：注册/登录、JWT令牌、登录限流 |

## 基础设施 / Infrastructure

| 服务 | 端口 | 用途 |
|------|------|------|
| MySQL 8.0 | 3306 | 主数据库（平台库 + 租户业务库） |
| Redis 7.x | 6379 | 购物车、限流、分布式锁、数据缓存 |
| RabbitMQ 3.x | 5672 | 消息队列（可选）：订单事件、库存扣减、延迟取消 |
| Elasticsearch 8.x | 9200 | 搜索引擎（可选）：商品全文检索 |

## 文档索引 / Documentation

- [配置指南 (中文)](configuration-guide.md) — 各服务详细配置说明
- [启动指南 (中文)](startup-guide.md) — 分步启动教程
- [API接口文档 (中文)](api-overview.md) — 全部API端点说明
- [数据库设计 (中文)](../database/README.md) — 平台库+租户模板库设计
- [订单生命周期 (中文)](../business/order-lifecycle.md) — 状态机与业务规则
- [缓存策略 (中文)](../business/cache-strategy.md) — Redis缓存方案与防护
- [高并发设计 (中文)](../business/concurrency-design.md) — 分布式锁与限流
