# Startup Guide — 启动指南

从头开始启动多租户电商平台的详细步骤。

Step-by-step instructions for starting the Multi-Tenant E-Commerce Platform from scratch.

---

## Table of Contents

1. [Prerequisites](#1-prerequisites)
2. [Step 1: Start Infrastructure](#2-step-1-start-infrastructure)
3. [Step 2: Initialize Databases](#3-step-2-initialize-databases)
4. [Step 3: Build All Services](#4-step-3-build-all-services)
5. [Step 4: Start Backend Services](#5-step-4-start-backend-services)
6. [Step 5: Start Frontend Applications](#6-step-5-start-frontend-applications)
7. [Step 6: Create a Tenant](#7-step-6-create-a-tenant)
8. [Step 7: Use the Merchant UI](#8-step-7-use-the-merchant-ui)
9. [Troubleshooting](#9-troubleshooting)

---

## 1. Prerequisites

Ensure the following are installed on your system:

| Tool | Minimum Version | Verification Command |
|------|----------------|---------------------|
| JDK | 17+ | `java -version` |
| Node.js | 18+ | `node --version` |
| Maven | 3.8+ | `mvn --version` |
| Docker Desktop | Latest | `docker --version` |
| Docker Compose | 2.x | `docker compose version` |
| MySQL Client | 8.0 | `mysql --version` |

---

## 步骤1：启动基础设施 / Step 1: Start Infrastructure

使用 Docker Compose 启动 MySQL、Redis、RabbitMQ。Elasticsearch 可选，可省略以节省资源。

Start MySQL, Redis, and RabbitMQ using Docker Compose. Elasticsearch is optional and can be omitted to save resources.

### Start all infrastructure services:

```bash
cd docs/deploy
docker compose up -d
```

### Start only required services (recommended for development):

```bash
cd docs/deploy
docker compose up -d mysql redis
```

### Verify services are running:

```bash
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
```

Expected output:
```
NAMES            STATUS                      PORTS
tenant-mysql     Up X minutes (healthy)      0.0.0.0:3306->3306/tcp
tenant-redis     Up X minutes (healthy)      0.0.0.0:6379->6379/tcp
tenant-rabbitmq  Up X minutes (healthy)      0.0.0.0:5672->5672/tcp, 0.0.0.0:15672->15672/tcp
```

### To start RabbitMQ separately (if needed):

```bash
docker compose up -d rabbitmq
```

### To stop infrastructure:

```bash
docker compose down
```

To also remove volumes (WARNING: destroys all data):

```bash
docker compose down -v
```

---

## 步骤2：初始化数据库 / Step 2: Initialize Databases

### 步骤 2a: Create the platform database schema

The platform schema contains shared tables for tenant registration and global configuration:

```bash
# Using MySQL client
mysql -h localhost -u root -proot < docs/database/platform-schema.sql
```

### 步骤 2b: Create a test tenant database

Create a dedicated database for a test tenant:

```bash
# Create the test tenant database
mysql -h localhost -u root -proot -e "CREATE DATABASE IF NOT EXISTS tenant_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

# Apply the tenant template schema
mysql -h localhost -u root -proot tenant_test < docs/database/tenant-template-schema.sql
```

### 步骤 2c: Verify databases

```bash
mysql -h localhost -u root -proot -e "SHOW DATABASES;"
```

Expected output includes:
```
+-------------------------+
| Database                |
+-------------------------+
| tenant_platform         |
| tenant_test             |
| mysql                   |
| sys                     |
+-------------------------+
```

### 步骤 2d: Verify tables exist

```bash
mysql -h localhost -u root -proot tenant_platform -e "SHOW TABLES;"
mysql -h localhost -u root -proot tenant_test -e "SHOW TABLES;"
```

---

## 步骤3：编译全部服务 / Step 3: Build All Services

### Build from the project root:

```bash
cd dynamic-tenant
mvn clean install -DskipTests
```

This compiles all modules and packages them as JAR files. The `-DskipTests` flag skips test execution to speed up the build.

### Build individual services (faster for development):

```bash
mvn clean install -pl api-gateway -DskipTests
mvn clean install -pl tenant-admin-service -DskipTests
mvn clean install -pl user-service -DskipTests
mvn clean install -pl product-service -DskipTests
mvn clean install -pl cart-service -DskipTests
mvn clean install -pl order-service -DskipTests
```

### If the build fails:

1. Check that JDK 17+ is active: `java -version`
2. Check that Maven uses the correct JDK: `mvn -version`
3. Clear Maven cache if dependency issues arise:
   ```bash
   mvn dependency:purge-local-repository
   ```
4. Rebuild with offline mode to use cached dependencies:
   ```bash
   mvn clean install -o -DskipTests
   ```

---

## 步骤4：启动后端服务 / Step 4: Start Backend Services

Services should be started in the order listed below due to inter-service dependencies.

### Method A: Using Maven (development)

Start each service in a separate terminal:

**Terminal 1 - API Gateway:**
```bash
cd dynamic-tenant
mvn -pl api-gateway spring-boot:run
```

**Terminal 2 - Tenant Admin Service:**
```bash
cd dynamic-tenant
mvn -pl tenant-admin-service spring-boot:run
```

**Terminal 3 - User Service:**
```bash
cd dynamic-tenant
mvn -pl user-service spring-boot:run
```

**Terminal 4 - Product Service:**
```bash
cd dynamic-tenant
mvn -pl product-service spring-boot:run
```

**Terminal 5 - Cart Service:**
```bash
cd dynamic-tenant
mvn -pl cart-service spring-boot:run
```

**Terminal 6 - Order Service:**
```bash
cd dynamic-tenant
mvn -pl order-service spring-boot:run
```

### Method B: Using JAR files (production-like)

Build the JARs first:

```bash
mvn clean package -DskipTests
```

Then run each service:

```bash
java -jar api-gateway/target/api-gateway-*.jar
java -jar tenant-admin-service/target/tenant-admin-service-*.jar
java -jar user-service/target/user-service-*.jar
java -jar product-service/target/product-service-*.jar
java -jar cart-service/target/cart-service-*.jar
java -jar order-service/target/order-service-*.jar
```

### Verify all services are running:

```bash
# Check each service health endpoint
curl http://localhost:8080/actuator/health
curl http://localhost:8081/actuator/health
curl http://localhost:8082/actuator/health
curl http://localhost:8083/actuator/health
curl http://localhost:8084/actuator/health
curl http://localhost:8085/actuator/health
```

Each should return `{"status":"UP"}`.

---

## 步骤5：启动前端应用 / Step 5: Start Frontend Applications

### Admin UI:

```bash
cd frontend/admin-ui
npm install     # First time only
npm run dev
```

The Admin UI starts on **http://localhost:5173**.

### Merchant UI:

```bash
cd frontend/merchant-ui
npm install     # First time only
npm run dev
```

The Merchant UI starts on **http://localhost:5174**.

---

## 步骤6：创建租户 / Step 6: Create a Tenant

### Using the Admin UI:

1. Open http://localhost:5173 in a browser
2. Login with the default admin credentials (configured in platform schema)
3. Navigate to **Tenants** section
4. Click **Create Tenant**
5. Fill in the tenant details:
   - **Name**: `Test Merchant`
   - **Domain**: `test.example.com`
   - **Status**: `Active`
6. Configure the tenant datasource:
   - **Database**: `tenant_test`
   - **Host**: `localhost`
   - **Port**: `3306`
   - **Username**: `root`
   - **Password**: `root`
7. Click **Save**
8. Note the generated **Tenant ID** (required for API calls)

### Using the API directly:

```bash
# Create a tenant
curl -X POST http://localhost:8080/api/admin/tenants \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Test Merchant",
    "domain": "test.example.com",
    "status": "ACTIVE"
  }'

# Configure datasource
curl -X PUT http://localhost:8080/api/admin/datasource/{tenantId} \
  -H "Content-Type: application/json" \
  -d '{
    "url": "jdbc:mysql://localhost:3306/tenant_test?useSSL=false&serverTimezone=UTC",
    "username": "root",
    "password": "root",
    "driverClassName": "com.mysql.cj.jdbc.Driver"
  }'

# Validate the datasource connection
curl -X POST http://localhost:8080/api/admin/datasource/{tenantId}/validate
```

### Verify tenant creation:

```bash
# List all tenants
curl http://localhost:8080/api/admin/tenants
```

---

## 步骤7：使用商户后台 / Step 7: Use the Merchant UI

1. Open http://localhost:5174 in a browser
2. Login using:
   - **Tenant ID**: The ID from [Step 6](#7-step-6-create-a-tenant)
   - **Email/Username**: Merchant credentials (created via Admin UI)
   - **Password**: Merchant credentials
3. Navigate through the dashboard:
   - **Products**: Add and manage products
   - **Orders**: View and process orders
   - **Customers**: View customer information
   - **Settings**: Configure store settings

### Test the API with headers:

All business API calls require the tenant ID and auth token as headers:

```bash
# Example: List products for a tenant
curl http://localhost:8080/api/products \
  -H "X-Tenant-Id: {tenantId}" \
  -H "Authorization: Bearer {jwt-token}"
```

---

## 9. Troubleshooting

### Service fails to start

| Symptom | Likely Cause | Solution |
|---------|-------------|----------|
| `MySQLConnection refused` | MySQL not running | `docker compose up -d mysql` |
| `RedisConnection refused` | Redis not running | `docker compose up -d redis` |
| `Port already in use` | Another process on the port | Check with `netstat -ano \| findstr :PORT` |
| `Schema not found` | Database not initialized | Run platform-schema.sql |
| `ClassNotFoundException` | Build failed | Run `mvn clean install -DskipTests` |
| `JWT signature mismatch` | JWT secret misconfigured | Check `jwt.secret` in user-service config |

### Docker issues

```bash
# Check container logs
docker logs tenant-mysql
docker logs tenant-redis

# Restart a container
docker restart tenant-mysql

# Rebuild containers (if images updated)
docker compose up -d --force-recreate
```

### Database connection issues

```bash
# Test MySQL connectivity
mysql -h localhost -u root -proot -e "SELECT 1"

# Verify MySQL container is healthy
docker ps --filter "name=tenant-mysql"

# Check MySQL logs
docker logs tenant-mysql --tail 50
```

### Port conflicts on Windows

```bash
# Find what is using a port
netstat -ano | findstr :8080

# Kill the process (replace PID with the actual process ID)
taskkill /PID <PID> /F
```

### Application logs

```bash
# View Spring Boot application logs (when running with Maven)
# Logs appear in the terminal where the service is running

# When running as JAR, redirect logs to a file:
java -jar service.jar > service.log 2>&1
```
