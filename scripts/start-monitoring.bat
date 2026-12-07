@echo off
cd /d "%~dp0..\monitoring"
echo Demarrage de democyber + Prometheus + Grafana (premier lancement : 3-5 min)...
docker compose up -d --build
docker compose ps
timeout /t 25 >nul
start http://localhost:8080
start http://localhost:9090/targets
start http://localhost:3001
echo.
echo App : http://localhost:8080   Prometheus : http://localhost:9090   Grafana : http://localhost:3001 (admin/admin)
pause
