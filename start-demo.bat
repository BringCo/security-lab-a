@echo off
chcp 65001 >nul
cd /d "%~dp0"
set "JAR=security-lab-a.jar"
if not exist "%JAR%" set "JAR=target\security-lab-a.jar"
if not exist "%JAR%" (
  echo [ERROR] security-lab-a.jar not found.
  pause
  exit /b 1
)
echo ==========================================================
echo  DEMO MODE - fast verification for peer testing
echo    lock after 5 failures, lock duration 10 seconds
echo    idle timeout 30 seconds
echo    password policy unchanged: 8+ chars, 4 classes, 90 days
echo  Local : http://127.0.0.1:8080
echo  Peers : http://YOUR-LAN-IP:8080
echo ==========================================================
java -jar "%JAR%" --app.security.lock-seconds=10 --app.security.session-timeout-seconds=30
echo.
echo [server stopped]
pause
