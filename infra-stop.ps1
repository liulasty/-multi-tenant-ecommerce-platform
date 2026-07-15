# ===========================================================================
# 关闭基础设施 (MySQL + Redis + RabbitMQ)
# ===========================================================================

$RootDir = Split-Path -Parent $MyInvocation.MyCommand.Path

Write-Host "正在关闭基础设施容器 ..."
docker compose -f "$RootDir\docs\deploy\docker-compose.yml" down

Write-Host ""
Write-Host "容器已关闭。"
Write-Host "如需同时删除数据(重置环境)，请运行:"
Write-Host "  docker compose -f docs\deploy\docker-compose.yml down -v"
