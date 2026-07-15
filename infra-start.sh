#!/usr/bin/env bash
# ===========================================================================
# 启动基础设施 (MySQL + Redis + RabbitMQ)
# 用于 IDEA 中启动微服务前，先在终端运行此脚本准备环境
# 用法: ./infra-start.sh         (全部启动)
#       ./infra-start.sh min     (仅 MySQL + Redis)
# ===========================================================================
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT_DIR/docs/deploy"

echo "============================================"
echo " 多租户平台 — 基础设施启动脚本"
echo "============================================"
echo ""

# ---- 启动容器 ----
if [ "${1:-}" = "min" ]; then
  echo "[1/3] 启动 MySQL + Redis ..."
  docker compose up -d mysql redis 2>/dev/null || docker-compose up -d mysql redis
else
  echo "[1/3] 启动 MySQL + Redis + RabbitMQ ..."
  docker compose up -d mysql redis rabbitmq 2>/dev/null || docker-compose up -d mysql redis rabbitmq
fi

# ---- 等待 MySQL 就绪 ----
echo ""
echo "[2/3] 等待 MySQL 就绪 ..."
until docker exec tenant-mysql mysqladmin ping -h localhost -u root -proot --silent 2>/dev/null; do
  sleep 3
done
echo "  MySQL 已就绪 (localhost:3306)"

echo "等待 Redis ..."
until docker exec tenant-redis redis-cli ping 2>/dev/null | grep -q PONG; do
  sleep 2
done
echo "  Redis 已就绪 (localhost:6379)"

# ---- 初始化数据库 ----
echo ""
echo "[3/3] 初始化平台数据库 ..."
if docker exec -i tenant-mysql mysql -u root -proot < "$ROOT_DIR/docs/database/platform-schema.sql" 2>/dev/null; then
  echo "  平台库表结构已导入"
else
  echo "  平台库表结构可能已存在，跳过"
fi

if docker exec -i tenant-mysql mysql -u root -proot < "$ROOT_DIR/docs/database/seed.sql" 2>/dev/null; then
  echo "  种子数据已导入"
else
  echo "  种子数据可能已存在，跳过"
fi

echo ""
echo "============================================"
echo " 基础设施已就绪"
echo "============================================"
echo "  MySQL:      localhost:3306  (root/root)"
echo "  Redis:      localhost:6379"
if [ "${1:-}" != "min" ]; then
  echo "  RabbitMQ:   localhost:5672 (guest/guest)"
  echo "  RabbitMQ管理: http://localhost:15672"
fi
echo ""
echo " 现在可以在 IDEA 中启动微服务了"
echo " 关闭容器: ./infra-stop.sh"
echo "============================================"
