@echo off
chcp 65001 >nul
cd /d "%~dp0"
set "JAR=security-lab-a.jar"
if not exist "%JAR%" set "JAR=target\security-lab-a.jar"
if not exist "%JAR%" (
  echo [ERROR] security-lab-a.jar not found.
  echo         run: mvn -DskipTests package
  pause
  exit /b 1
)
echo ==========================================================
echo  Security Lab A - Authentication Module
echo  Policy: 8+ chars 4 classes / 90-day rotation
echo          5 failures = 10 min lock / 15 min idle timeout
echo  Local : http://127.0.0.1:8080
echo  Peers : http://YOUR-LAN-IP:8080
echo ==========================================================
java -jar "%JAR%" %*
echo.
echo [server stopped]
pause
