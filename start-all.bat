@echo off
chcp 65001 >nul
REM ===========================================================================
REM Multi-Tenant E-Commerce Platform — One-click Startup Script (Windows)
REM ===========================================================================
REM Prerequisites: java 17+, maven 3.8+, node 18+, docker desktop
REM ===========================================================================

setlocal enabledelayedexpansion
set "ROOT_DIR=%~dp0"
cd /d "%ROOT_DIR%"

echo ===========================================
echo  Multi-Tenant E-Commerce Platform Startup
echo ===========================================

REM ---- Step 1: Infrastructure ----
echo.
echo [1/6] Starting infrastructure (MySQL, Redis, RabbitMQ)...
cd /d "%ROOT_DIR%docs\deploy"
docker compose up -d mysql redis rabbitmq 2>nul
if %errorlevel% neq 0 (
    docker-compose up -d mysql redis rabbitmq
)
cd /d "%ROOT_DIR%"

echo Waiting for MySQL to become healthy...
:wait_mysql
docker exec tenant-mysql mysqladmin ping -h localhost -u root -proot --silent >nul 2>&1
if %errorlevel% neq 0 (
    timeout /t 3 /nobreak >nul
    goto wait_mysql
)
echo MySQL is ready.

echo Waiting for Redis...
:wait_redis
docker exec tenant-redis redis-cli ping 2>nul | find "PONG" >nul
if %errorlevel% neq 0 (
    timeout /t 2 /nobreak >nul
    goto wait_redis
)
echo Redis is ready.

REM ---- Step 2: Database Initialization ----
echo.
echo [2/6] Initializing databases...
docker exec -i tenant-mysql mysql -u root -proot < "%ROOT_DIR%docs\database\platform-schema.sql" 2>nul
docker exec -i tenant-mysql mysql -u root -proot < "%ROOT_DIR%docs\database\seed.sql" 2>nul

REM ---- Step 3: Build ----
echo.
echo [3/6] Building all modules...
call mvn clean install -DskipTests -q

REM ---- Step 4: Start Microservices ----
echo.
echo [4/6] Starting backend services...

REM Create logs directory
if not exist "%ROOT_DIR%logs" mkdir "%ROOT_DIR%logs"

echo   ^>^> API Gateway (port 8080)...
start "api-gateway" cmd /c "cd /d "%ROOT_DIR%" && mvn -pl api-gateway spring-boot:run -q > logs\api-gateway.log 2>&1"

echo   ^>^> Tenant Admin Service (port 8081)...
start "tenant-admin" cmd /c "cd /d "%ROOT_DIR%" && mvn -pl tenant-admin-service spring-boot:run -q > logs\tenant-admin.log 2>&1"

echo   ^>^> User Service (port 8085)...
start "user-service" cmd /c "cd /d "%ROOT_DIR%" && mvn -pl user-service spring-boot:run -q > logs\user-service.log 2>&1"

echo   ^>^> Product Service (port 8082)...
start "product-service" cmd /c "cd /d "%ROOT_DIR%" && mvn -pl product-service spring-boot:run -q > logs\product-service.log 2>&1"

echo   ^>^> Cart Service (port 8083)...
start "cart-service" cmd /c "cd /d "%ROOT_DIR%" && mvn -pl cart-service spring-boot:run -q > logs\cart-service.log 2>&1"

echo   ^>^> Order Service (port 8084)...
start "order-service" cmd /c "cd /d "%ROOT_DIR%" && mvn -pl order-service spring-boot:run -q > logs\order-service.log 2>&1"

REM Wait a moment for gateway to start
echo.
echo Waiting for API Gateway to be ready...
timeout /t 15 /nobreak >nul

REM ---- Step 5: Frontend ----
echo.
echo [5/6] Starting frontend applications...

start "admin-ui" cmd /c "cd /d "%ROOT_DIR%frontend\admin-ui" && npm install --silent 2>nul && npm run dev"

start "merchant-ui" cmd /c "cd /d "%ROOT_DIR%frontend\merchant-ui" && npm install --silent 2>nul && npm run dev"

REM ---- Step 6: Summary ----
echo.
echo [6/6] All services started!
echo ===========================================
echo  Backend Services:
echo    API Gateway:     http://localhost:8080
echo    Tenant Admin:    http://localhost:8081
echo    Product Service: http://localhost:8082
echo    Cart Service:    http://localhost:8083
echo    Order Service:   http://localhost:8084
echo    User Service:    http://localhost:8085
echo.
echo  Frontend Applications:
echo    Admin UI:        http://localhost:5173
echo    Merchant UI:     http://localhost:5174
echo.
echo  Demo Credentials:
echo    Tenant ID:       T001
echo    Username:        admin
echo    Password:        admin123
echo ===========================================
echo.
echo To stop: close the service windows or use docker compose down
pause
