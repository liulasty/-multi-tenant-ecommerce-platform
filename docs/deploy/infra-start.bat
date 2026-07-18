@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
title 多租户电商平台 - 基础设施启动脚本

echo ============================================
echo  多租户电商平台 - 基础设施一键启动
echo ============================================
echo.

:: Check Docker
where docker >nul 2>nul
if %ERRORLEVEL% neq 0 (
    echo [错误] 未找到 Docker，请先安装 Docker Desktop
    echo       下载地址: https://www.docker.com/products/docker-desktop/
    pause
    exit /b 1
)

:: Check docker-compose or docker compose
docker compose version >nul 2>nul
if %ERRORLEVEL% neq 0 (
    docker-compose --version >nul 2>nul
    if %ERRORLEVEL% neq 0 (
        echo [错误] 未找到 docker-compose 命令
        pause
        exit /b 1
    )
    set COMPOSE_CMD=docker-compose
) else (
    set COMPOSE_CMD=docker compose
)

set COMPOSE_FILE=%~dp0docker-compose.yml

:: Verify docker-compose.yml exists
if not exist "%COMPOSE_FILE%" (
    echo [错误] 未找到 docker-compose.yml
    echo       期望路径: %COMPOSE_FILE%
    pause
    exit /b 1
)

echo [步骤 1/3] 启动 MySQL、Redis、RabbitMQ...
echo.
%COMPOSE_CMD% -f "%COMPOSE_FILE%" up -d mysql redis rabbitmq
if %ERRORLEVEL% neq 0 (
    echo [错误] 容器启动失败，请检查 Docker 是否正常运行
    pause
    exit /b 1
)
echo.

:: Wait for services to be ready
echo [步骤 2/3] 等待服务就绪...
echo.
echo 等待 MySQL 就绪...
docker exec tenant-mysql mysqladmin ping -h localhost -u root -proot --silent 2>nul
if %ERRORLEVEL% neq 0 (
    timeout /t 15 /nobreak >nul
    docker exec tenant-mysql mysqladmin ping -h localhost -u root -proot --silent 2>nul || (
        echo [警告] MySQL 未在规定时间内就绪，请稍后手动检查
    )
)
echo MySQL 就绪

echo 等待 Redis 就绪...
for /l %%i in (1,1,10) do (
    docker exec tenant-redis redis-cli ping >nul 2>nul
    if !ERRORLEVEL! equ 0 (
        echo Redis 就绪
        goto :redis_ready
    )
    timeout /t 2 /nobreak >nul
)
:redis_ready

echo 等待 RabbitMQ 就绪...
for /l %%i in (1,1,15) do (
    docker exec tenant-rabbitmq rabbitmqctl status >nul 2>nul
    if !ERRORLEVEL! equ 0 (
        echo RabbitMQ 就绪
        goto :mq_ready
    )
    timeout /t 2 /nobreak >nul
)
:mq_ready

echo.
echo [步骤 3/3] 验证服务状态...
echo.
docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
echo.

:: Set ErrorLevel to 0 for the check after the loop
ver >nul

echo ============================================
echo  基础设施启动完成！
echo ============================================
echo.
echo  服务访问地址:
echo  ┌──────────────────┬──────────────────────────────┬──────────┐
echo  │ 服务              │ 地址                         │ 端口      │
echo  ├──────────────────┼──────────────────────────────┼──────────┤
echo  │ MySQL 8.0        │ jdbc:mysql://localhost:3307   │ 3307     │
echo  │ Redis 7.2        │ redis://localhost:6379        │ 6379     │
echo  │ RabbitMQ 3.12    │ amqp://localhost:5672         │ 5672     │
echo  │ RabbitMQ 管理台  │ http://localhost:15672        │ 15672    │
echo  └──────────────────┴──────────────────────────────┴──────────┘
echo.
echo  默认账号密码:
echo  ┌──────────────────┬──────────────────────────────┐
echo  │ 服务              │ 账号密码                      │
echo  ├──────────────────┼──────────────────────────────┤
echo  │ MySQL root        │ root / root                   │
echo  │ RabbitMQ 管理台   │ guest / guest                 │
echo  └──────────────────┴──────────────────────────────┘
echo.
echo  停止服务: docker compose -f "%COMPOSE_FILE%" down
echo  停止并清除数据: docker compose -f "%COMPOSE_FILE%" down -v
echo.
echo  提示: 启动后端服务前，请先执行数据库初始化:
echo        mysql -h localhost -P 3307 -u root -proot ^< docs\database\platform-schema.sql
echo.
echo  一键启动完成！
echo ============================================

pause
