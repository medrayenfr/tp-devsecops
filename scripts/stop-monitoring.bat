@echo off
cd /d "%~dp0..\monitoring"
echo Arret de democyber + Prometheus + Grafana...
docker compose stop
docker compose ps
echo.
echo Tout est arrete. Pour relancer : double-clic sur start-monitoring.bat
pause
