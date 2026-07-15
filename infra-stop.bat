@echo off
REM ===========================================================================
REM Stop infrastructure (MySQL + Redis + RabbitMQ)
REM ===========================================================================

cd /d "%~dp0docs\deploy"

echo Stopping infrastructure containers ...
docker compose down 2>nul
if %errorlevel% neq 0 (
    docker-compose down
)

echo.
echo Containers stopped.
echo To reset all data: docker compose -f docs\deploy\docker-compose.yml down -v
pause
