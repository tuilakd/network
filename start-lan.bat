@echo off
chcp 65001 >nul
title ChatWave LAN Server

echo [1/3] Mo cong Firewall cho ChatWave (TCP 8080, UDP 8888)...
netsh advfirewall firewall delete rule name="ChatWave LAN 8080" >nul 2>&1
netsh advfirewall firewall delete rule name="ChatWave Discovery 8888" >nul 2>&1
netsh advfirewall firewall add rule name="ChatWave LAN 8080" dir=in action=allow protocol=TCP localport=8080 >nul 2>&1
netsh advfirewall firewall add rule name="ChatWave Discovery 8888" dir=in action=allow protocol=UDP localport=8888 >nul 2>&1

echo [2/3] Dang lay dia chi IP mang LAN...
set "IP="
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /c:"IPv4"') do (
    if not defined IP set "IP=%%a"
)
if defined IP set "IP=%IP: =%"

echo ========================================================
echo   ChatWave LAN Server
echo   URL thu cong (du phong): http://%IP%:8080
echo   UDP Discovery:           dang bat tren cong 8888
echo ========================================================

echo [3/3] Khoi dong Backend Spring Boot...
if exist "%~dp0start-backend.bat" (
    call "%~dp0start-backend.bat"
) else if exist "%~dp0gradlew.bat" (
    cd /d "%~dp0"
    call gradlew.bat :network-backend:bootRun
) else (
    cd /d "%~dp0network-backend"
    call ..\gradlew.bat bootRun
)

echo.
echo [LOI] Backend bi dung hoac gap loi khi khoi dong!
pause