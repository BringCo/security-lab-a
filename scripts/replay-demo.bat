@echo off
chcp 65001 >nul
cd /d "%~dp0"
set "B=http://127.0.0.1:8080"
set "U=replay_demo"
set "P=Aa123456!"

echo ============================================================
echo  REPLAY DEMO : old credential must return 401
echo  (record this window with PixPin)
echo ============================================================
echo.
echo [1/5] ensure account exists (409 = already exists, that is fine)
curl -s -o nul -w "      HTTP %%{http_code}\n" -H "Content-Type: application/json" -d "{\"username\":\"%U%\",\"password\":\"%P%\"}" %B%/api/register
echo.
echo [2/5] login and save session cookie
curl -s -c ck.txt -H "Content-Type: application/json" -d "{\"username\":\"%U%\",\"password\":\"%P%\"}" %B%/api/login
echo.
echo.
echo [3/5] request with VALID cookie  : expect HTTP 200
curl -s -o nul -w "      HTTP %%{http_code}\n" -b ck.txt %B%/api/me
echo.
echo [4/5] logout (server calls session.invalidate)
curl -s -o nul -w "      HTTP %%{http_code}\n" -X POST -b ck.txt %B%/api/logout
echo.
echo [5/5] REPLAY the OLD cookie  : expect HTTP 401
curl -s -b ck.txt -w "\n      HTTP %%{http_code}\n" %B%/api/me
echo.
echo ============================================================
echo  Expected: step3 = 200, step5 = 401
echo ============================================================
del ck.txt /q 2>nul
pause
