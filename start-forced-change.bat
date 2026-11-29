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
echo  FORCED CHANGE MODE - password max age = 0 days
echo  After login every API returns 403 except change-password
echo  Local : http://127.0.0.1:8080
echo ==========================================================
java -jar "%JAR%" --app.security.password-max-age-days=0
echo.
echo [server stopped]
pause
