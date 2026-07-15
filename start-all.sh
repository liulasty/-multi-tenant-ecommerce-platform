#!/usr/bin/env bash
# ============================================================================
# Multi-Tenant E-Commerce Platform — One-click Startup Script (Linux/Mac)
# ============================================================================
# Prerequisites: java 17+, maven 3.8+, node 18+, docker, docker-compose, mysql client
# ============================================================================
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT_DIR"

echo "==========================================="
echo " Multi-Tenant E-Commerce Platform Startup"
echo "==========================================="

# ---- Step 1: Infrastructure ----
echo ""
echo "[1/6] Starting infrastructure (MySQL, Redis, RabbitMQ)..."
cd docs/deploy
docker compose up -d mysql redis rabbitmq 2>/dev/null || docker-compose up -d mysql redis rabbitmq
cd "$ROOT_DIR"

echo "Waiting for MySQL to become healthy..."
until docker exec tenant-mysql mysqladmin ping -h localhost -u root -proot --silent 2>/dev/null; do
  sleep 3
done
echo "MySQL is ready."

echo "Waiting for Redis..."
until docker exec tenant-redis redis-cli ping 2>/dev/null | grep -q PONG; do
  sleep 2
done
echo "Redis is ready."

# ---- Step 2: Database Initialization ----
echo ""
echo "[2/6] Initializing databases..."
docker exec -i tenant-mysql mysql -u root -proot < docs/database/platform-schema.sql 2>/dev/null || echo "Schema may already exist — continuing..."
docker exec -i tenant-mysql mysql -u root -proot < docs/database/seed.sql 2>/dev/null || echo "Seed data may already exist — continuing..."

# ---- Step 3: Build ----
echo ""
echo "[3/6] Building all modules..."
mvn clean install -DskipTests -q

# ---- Step 4: Start Microservices ----
echo ""
echo "[4/6] Starting backend services..."

echo "  → API Gateway (port 8080)..."
mvn -pl api-gateway spring-boot:run -q > logs/api-gateway.log 2>&1 &
GATEWAY_PID=$!

echo "  → Tenant Admin Service (port 8081)..."
mvn -pl tenant-admin-service spring-boot:run -q > logs/tenant-admin.log 2>&1 &
TENANT_PID=$!

echo "  → User Service (port 8085)..."
mvn -pl user-service spring-boot:run -q > logs/user-service.log 2>&1 &
USER_PID=$!

echo "  → Product Service (port 8082)..."
mvn -pl product-service spring-boot:run -q > logs/product-service.log 2>&1 &
PRODUCT_PID=$!

echo "  → Cart Service (port 8083)..."
mvn -pl cart-service spring-boot:run -q > logs/cart-service.log 2>&1 &
CART_PID=$!

echo "  → Order Service (port 8084)..."
mvn -pl order-service spring-boot:run -q > logs/order-service.log 2>&1 &
ORDER_PID=$!

# Wait for API Gateway to be ready
echo ""
echo "Waiting for API Gateway to be ready..."
for i in $(seq 1 30); do
  if curl -s http://localhost:8080/actuator/health 2>/dev/null | grep -q UP; then
    echo "API Gateway is ready."
    break
  fi
  sleep 2
done

# ---- Step 5: Frontend ----
echo ""
echo "[5/6] Starting frontend applications..."
cd frontend/admin-ui
npm install --silent 2>/dev/null
npm run dev -- --host 0.0.0.0 > /dev/null 2>&1 &
ADMIN_UI_PID=$!
cd "$ROOT_DIR"

cd frontend/merchant-ui
npm install --silent 2>/dev/null
npm run dev -- --host 0.0.0.0 > /dev/null 2>&1 &
MERCHANT_UI_PID=$!
cd "$ROOT_DIR"

# ---- Step 6: Summary ----
echo ""
echo "[6/6] All services started!"
echo "==========================================="
echo " Backend Services:"
echo "   API Gateway:     http://localhost:8080"
echo "   Tenant Admin:    http://localhost:8081"
echo "   Product Service: http://localhost:8082"
echo "   Cart Service:    http://localhost:8083"
echo "   Order Service:   http://localhost:8084"
echo "   User Service:    http://localhost:8085"
echo ""
echo " Frontend Applications:"
echo "   Admin UI:        http://localhost:5173"
echo "   Merchant UI:     http://localhost:5174"
echo ""
echo " Demo Credentials:"
echo "   Tenant ID:       T001"
echo "   Username:        admin"
echo "   Password:        admin123"
echo "==========================================="
echo ""
echo "To stop all services: kill $GATEWAY_PID $TENANT_PID $USER_PID $PRODUCT_PID $CART_PID $ORDER_PID"
echo "Logs are in ./logs/"
