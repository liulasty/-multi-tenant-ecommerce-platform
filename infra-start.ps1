# ===========================================================================
# 启动基础设施 (MySQL + Redis + RabbitMQ)
# 用于 IDEA 中启动微服务前，先在 PowerShell 中运行此脚本准备环境
# 用法: ./infra-start.ps1
#       ./infra-start.ps1 -Minimal  (仅 MySQL + Redis)
# ===========================================================================

param([switch]$Minimal)

$RootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$DeployDir = Join-Path $RootDir "docs\deploy"

Write-Host "============================================"
Write-Host " 多租户平台 - 基础设施启动脚本"
Write-Host "============================================"
Write-Host ""

# Step 1: Start containers
if ($Minimal) {
    Write-Host "[1/3] 启动 MySQL + Redis ..."
    docker compose -f "$DeployDir\docker-compose.yml" up -d mysql redis
} else {
    Write-Host "[1/3] 启动 MySQL + Redis + RabbitMQ ..."
    docker compose -f "$DeployDir\docker-compose.yml" up -d mysql redis rabbitmq
}

# Step 2: Wait for MySQL
Write-Host ""
Write-Host "[2/3] 等待 MySQL 就绪 ..."
do {
    Start-Sleep -Seconds 3
    $ping = docker exec tenant-mysql mysqladmin ping -h localhost -u root -proot --silent 2>$null
} while ($LASTEXITCODE -ne 0)
Write-Host "  MySQL 已就绪 (localhost:3306)"

Write-Host "等待 Redis ..."
do {
    Start-Sleep -Seconds 2
    $pong = docker exec tenant-redis redis-cli ping 2>$null
} while ($pong -ne "PONG")
Write-Host "  Redis 已就绪 (localhost:6379)"

# Step 3: Initialize database
Write-Host ""
Write-Host "[3/3] 初始化平台数据库 ..."

$schemaResult = Get-Content "$RootDir\docs\database\platform-schema.sql" | docker exec -i tenant-mysql mysql -u root -proot 2>$null
if ($LASTEXITCODE -eq 0) {
    Write-Host "  平台库表结构已导入"
} else {
    Write-Host "  平台库表结构可能已存在，跳过"
}

$seedResult = Get-Content "$RootDir\docs\database\seed.sql" | docker exec -i tenant-mysql mysql -u root -proot 2>$null
if ($LASTEXITCODE -eq 0) {
    Write-Host "  种子数据已导入"
} else {
    Write-Host "  种子数据可能已存在，跳过"
}

Write-Host ""
Write-Host "============================================"
Write-Host " 基础设施已就绪"
Write-Host "============================================"
Write-Host "  MySQL:      localhost:3306  (root/root)"
Write-Host "  Redis:      localhost:6379"
if (-not $Minimal) {
    Write-Host "  RabbitMQ:   localhost:5672 (guest/guest)"
    Write-Host "  RabbitMQ管理: http://localhost:15672"
}
Write-Host ""
Write-Host " 现在可以在 IDEA 中启动微服务了"
Write-Host " 关闭: ./infra-stop.ps1"
Write-Host "============================================"
