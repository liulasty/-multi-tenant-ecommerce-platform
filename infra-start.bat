@echo off
REM ===========================================================================
REM Start infrastructure (MySQL + Redis + RabbitMQ)
REM Run this before starting microservices in IDEA
REM Usage: infra-start.bat          (full stack)
REM        infra-start.bat min      (MySQL + Redis only)
REM ===========================================================================

setlocal enabledelayedexpansion
set "ROOT_DIR=%~dp0"

cd /d "%ROOT_DIR%docs\deploy" 2>nul || (
    echo [ERROR] Run from project root directory
    exit /b 1
)

echo ============================================
echo  Multi-Tenant Platform - Infrastructure
echo ============================================
echo.

if /i "%1"=="min" (
    echo [1/3] Starting MySQL + Redis ...
    docker compose up -d mysql redis 2>nul
    if !errorlevel! neq 0 (
        docker-compose up -d mysql redis
    )
) else (
    echo [1/3] Starting MySQL + Redis + RabbitMQ ...
    docker compose up -d mysql redis rabbitmq 2>nul
    if !errorlevel! neq 0 (
        docker-compose up -d mysql redis rabbitmq
    )
)

echo.
echo [2/3] Waiting for MySQL ...
:wait_mysql
docker exec tenant-mysql mysqladmin ping -h localhost -u root -proot --silent >nul 2>&1
if !errorlevel! neq 0 (
    timeout /t 3 /nobreak >nul
    goto wait_mysql
)
echo   MySQL ready (localhost:3306)

echo Waiting for Redis ...
:wait_redis
docker exec tenant-redis redis-cli ping 2>nul | find "PONG" >nul
if !errorlevel! neq 0 (
    timeout /t 2 /nobreak >nul
    goto wait_redis
)
echo   Redis ready (localhost:6379)

echo.
echo [3/3] Initializing database schema ...
docker exec -i tenant-mysql mysql -u root -proot < "%ROOT_DIR%docs\database\platform-schema.sql" >nul 2>&1
if !errorlevel! equ 0 (
    echo   Platform schema imported
) else (
    echo   Platform schema skipped (may already exist)
)

docker exec -i tenant-mysql mysql -u root -proot < "%ROOT_DIR%docs\database\seed.sql" >nul 2>&1
if !errorlevel! equ 0 (
    echo   Seed data imported
) else (
    echo   Seed data skipped (may already exist)
)

echo.
echo ============================================
echo  Infrastructure ready!
echo ============================================
echo  MySQL:      localhost:3306  (root/root)
echo  Redis:      localhost:6379
if /i not "%1"=="min" (
    echo  RabbitMQ:   localhost:5672 (guest/guest)
    echo  RabbitMQ UI: http://localhost:15672
)
echo.
echo  Now start microservices in IDEA
echo  Stop: infra-stop.bat
echo ============================================
