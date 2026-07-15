#!/usr/bin/env bash
# ===========================================================================
# 关闭基础设施 (MySQL + Redis + RabbitMQ)
# ===========================================================================
set -euo pipefail

cd "$(dirname "$0")/docs/deploy"

echo "正在关闭基础设施容器 ..."
docker compose down 2>/dev/null || docker-compose down

echo ""
echo "容器已关闭。"
echo "如需同时删除数据（重置环境），请运行:"
echo "  docker compose down -v"
