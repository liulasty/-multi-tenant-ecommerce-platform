# Configuration Guide — 配置指南

本文档详细说明多租户电商平台各微服务和基础设施的配置项。

This document details the configuration for all microservices and infrastructure components in the Multi-Tenant E-Commerce Platform.

---

## 目录 / Table of Contents

1. [Common Configuration Pattern](#common-configuration-pattern)
2. [API Gateway](#api-gateway-port-8080)
3. [Tenant Admin Service](#tenant-admin-service-port-8081)
4. [Product Service](#product-service-port-8082)
5. [Cart Service](#cart-service-port-8083)
6. [Order Service](#order-service-port-8084)
7. [User Service](#user-service-port-8085)
8. [Feature Flags](#feature-flags)
9. [Environment Variables](#environment-variables)
10. [Frontend Configuration](#frontend-configuration)

---

## 通用配置模式 / Common Configuration Pattern

All backend services share a common configuration structure. Below is the template applied across services:

```yaml
# application.yml (common pattern)
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/tenant_platform?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
    username: root
    password: root
    driver-class-name: com.mysql.cj.jdbc.Driver
    hikari:
      maximum-pool-size: 10
      minimum-idle: 5
      idle-timeout: 300000
      connection-timeout: 20000

  data:
    redis:
      host: localhost
      port: 6379
      timeout: 3000
      lettuce:
        pool:
          max-active: 16
          max-idle: 8
          min-idle: 4

  jpa:
    hibernate:
      ddl-auto: update
    show-sql: false
    properties:
      hibernate:
        dialect: org.hibernate.dialect.MySQLDialect
        format_sql: true

server:
  tomcat:
    threads:
      max: 200
      min-spare: 10
    connection-timeout: 5000
```

---

## API 网关 / API Gateway (Port 8080)

**File:** `api-gateway/src/main/resources/application.yml`

```yaml
server:
  port: 8080

spring:
  cloud:
    gateway:
      routes:
        - id: tenant-admin
          uri: http://localhost:8081
          predicates:
            - Path=/api/admin/**
          filters:
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 50
                redis-rate-limiter.burstCapacity: 100

        - id: product-service
          uri: http://localhost:8082
          predicates:
            - Path=/api/products/**,/api/categories/**,/api/inventory/**
          filters:
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 100
                redis-rate-limiter.burstCapacity: 200

        - id: cart-service
          uri: http://localhost:8083
          predicates:
            - Path=/api/cart/**
          filters:
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 100
                redis-rate-limiter.burstCapacity: 200

        - id: order-service
          uri: http://localhost:8084
          predicates:
            - Path=/api/orders/**
          filters:
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 50
                redis-rate-limiter.burstCapacity: 100

        - id: user-service
          uri: http://localhost:8085
          predicates:
            - Path=/api/auth/**,/api/users/**
          filters:
            - name: RequestRateLimiter
              args:
                redis-rate-limiter.replenishRate: 30
                redis-rate-limiter.burstCapacity: 60

  redis:
    host: localhost
    port: 6379

jwt:
  secret: your-256-bit-secret-key-here-change-in-production
  expiration: 86400000
```

**Rate Limiting Defaults:**

| Route | Replenish Rate (QPS) | Burst Capacity |
|-------|---------------------|----------------|
| Tenant Admin | 50 | 100 |
| Products | 100 | 200 |
| Cart | 100 | 200 |
| Orders | 50 | 100 |
| Auth | 30 | 60 |

---

## 租户管理服务 / Tenant Admin Service (Port 8081)

**File:** `tenant-admin-service/src/main/resources/application.yml`

```yaml
server:
  port: 8081

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/tenant_platform?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
    username: root
    password: root
    driver-class-name: com.mysql.cj.jdbc.Driver

  jpa:
    hibernate:
      ddl-auto: update
    properties:
      hibernate:
        dialect: org.hibernate.dialect.MySQLDialect

tenant:
  datasource:
    enabled: true
    # Default connection pool settings for dynamically created tenant datasources
    hikari:
      maximum-pool-size: 5
      minimum-idle: 2
      idle-timeout: 600000
      max-lifetime: 1800000
      connection-timeout: 10000
    # Encryption key for datasource password storage
    encryption:
      secret-key: change-this-secret-key-in-production
    # Connection validation
    validation:
      enabled: true
      query: SELECT 1
      timeout: 5000

spring:
  elasticsearch:
    enabled: false
```

---

## 商品服务 / Product Service (Port 8082)

**File:** `product-service/src/main/resources/application.yml`

```yaml
server:
  port: 8082

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/tenant_platform?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
    username: root
    password: root

  jpa:
    hibernate:
      ddl-auto: update
    properties:
      hibernate:
        dialect: org.hibernate.dialect.MySQLDialect

  data:
    redis:
      host: localhost
      port: 6379

tenant:
  datasource:
    enabled: true
    hikari:
      maximum-pool-size: 10
      minimum-idle: 3

product:
  search:
    default-page-size: 20
    max-page-size: 100
  image:
    max-size-mb: 5
    allowed-types: image/jpeg,image/png,image/webp
  cache:
    ttl-seconds: 300
```

---

## 购物车服务 / Cart Service (Port 8083)

**File:** `cart-service/src/main/resources/application.yml`

```yaml
server:
  port: 8083

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/tenant_platform?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
    username: root
    password: root

  data:
    redis:
      host: localhost
      port: 6379
      timeout: 3000
      lettuce:
        pool:
          max-active: 20
          max-idle: 10
          min-idle: 5

tenant:
  datasource:
    enabled: true

cart:
  max-items-per-cart: 50
  item-ttl-hours: 72
  cleanup:
    cron: "0 0 3 * * ?"   # Daily at 3 AM
```

---

## 订单服务 / Order Service (Port 8084)

**File:** `order-service/src/main/resources/application.yml`

```yaml
server:
  port: 8084

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/tenant_platform?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
    username: root
    password: root

  data:
    redis:
      host: localhost
      port: 6379

tenant:
  datasource:
    enabled: true
    hikari:
      maximum-pool-size: 15
      minimum-idle: 5

order:
  distributed-lock:
    lease-time: 30000
    wait-time: 5000
  rate-limit:
    capacity: 20
    refill-per-minute: 10
  payment:
    timeout-minutes: 30
  cleanup:
    cron: "0 0 2 * * ?"   # Daily at 2 AM
```

---

## 用户服务 / User Service (Port 8085)

**File:** `user-service/src/main/resources/application.yml`

```yaml
server:
  port: 8085

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/tenant_platform?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
    username: root
    password: root

  data:
    redis:
      host: localhost
      port: 6379

tenant:
  datasource:
    enabled: true

jwt:
  secret: your-256-bit-secret-key-here-change-in-production
  expiration: 86400000      # 24 hours in milliseconds
  refresh-expiration: 604800000  # 7 days in milliseconds

user:
  login:
    max-attempts: 5
    lockout-duration-minutes: 15
  password:
    min-length: 8
    require-special-char: true
    require-number: true
  rate-limit:
    login-capacity: 10
    login-refill-per-minute: 5
```

---

## Feature Flags

Feature flags control optional infrastructure and behavior. Configure via environment variables or `application.yml`.

| Flag | Default | Description |
|------|---------|-------------|
| `tenant.datasource.enabled` | `true` | Enable dynamic tenant datasource routing |
| `spring.elasticsearch.enabled` | `false` | Enable Elasticsearch integration (search indexing) |
| `spring.rabbitmq.enabled` | `false` | Enable RabbitMQ for async messaging |
| `tenant.datasource.encryption.enabled` | `true` | Encrypt datasource passwords at rest |
| `order.distributed-lock.enabled` | `true` | Enable Redis-based distributed locking for orders |
| `cart.cleanup.enabled` | `true` | Enable scheduled cart cleanup job |

---

## Environment Variables

Common environment variables that can override default configurations:

```bash
# Database
DB_URL=jdbc:mysql://localhost:3306/tenant_platform?useSSL=false&serverTimezone=UTC
DB_USERNAME=root
DB_PASSWORD=root

# Redis
REDIS_HOST=localhost
REDIS_PORT=6379

# RabbitMQ (optional)
RABBITMQ_HOST=localhost
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=guest
RABBITMQ_PASSWORD=guest

# JWT (user-service)
JWT_SECRET=your-256-bit-secret-key
JWT_EXPIRATION=86400000

# Tenant Datasource
TENANT_DS_ENABLED=true
TENANT_DS_ENCRYPTION_KEY=change-this-secret-key

# Elasticsearch (optional)
ES_HOST=localhost
ES_PORT=9200

# Logging
LOGGING_LEVEL_ROOT=INFO
LOGGING_LEVEL_COM_TENANT=DEBUG
```

---

## RabbitMQ Configuration (Optional)

To enable RabbitMQ, set `spring.rabbitmq.enabled=true` and configure:

```yaml
spring:
  rabbitmq:
    host: localhost
    port: 5672
    username: guest
    password: guest
    virtual-host: /
    listener:
      simple:
        concurrency: 3
        max-concurrency: 10
        prefetch: 5
        retry:
          enabled: true
          max-attempts: 3
          initial-interval: 2000
          multiplier: 2.0
```

**Queues:**

| Queue Name | Binding | Description |
|------------|---------|-------------|
| `order.created` | `order.exchange` | Order creation events |
| `order.paid` | `order.exchange` | Payment confirmation events |
| `inventory.deduct` | `inventory.exchange` | Inventory deduction requests |
| `notification.email` | `notification.exchange` | Email notifications |

---

## Frontend Configuration

### Admin UI

**File:** `frontend/admin-ui/.env`

```env
VITE_API_BASE_URL=http://localhost:8080
VITE_APP_TITLE=Admin Dashboard
VITE_APP_VERSION=1.0.0
```

### Merchant UI

**File:** `frontend/merchant-ui/.env`

```env
VITE_API_BASE_URL=http://localhost:8080
VITE_APP_TITLE=Merchant Dashboard
VITE_APP_VERSION=1.0.0
```

### CORS Configuration (API Gateway)

```yaml
spring:
  cloud:
    gateway:
      globalcors:
        cors-configurations:
          '[/**]':
            allowed-origins:
              - http://localhost:5173
              - http://localhost:5174
            allowed-methods:
              - GET
              - POST
              - PUT
              - DELETE
              - OPTIONS
            allowed-headers: '*'
            allow-credentials: true
```

---

## Production Considerations

For production deployment, update the following:

1. **JWT Secret**: Generate a cryptographically strong random key (minimum 256 bits)
2. **Database Passwords**: Use strong, unique passwords per environment
3. **Redis Password**: Configure `requirepass` in Redis
4. **TLS/SSL**: Enable HTTPS on the API Gateway
5. **Connection Pool Sizing**: Adjust based on expected concurrent load
6. **Datasource Encryption Key**: Change the default encryption key for tenant credentials
7. **Rate Limiting**: Tune replenishRate and burstCapacity based on load testing
