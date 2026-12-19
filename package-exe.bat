@echo off
chcp 65001 >nul
title Dong Goi ChatWave.exe
cd /d "%~dp0"

echo ========================================================
echo      DONG GOI CHATWAVE THANH BAN CHAY .EXE (KEM JAVA)
echo ========================================================
echo.

if not exist "ChatWave.jar" (
    echo [LOI] Khong tim thay ChatWave.jar! Hay chay package-client.bat truoc.
    pause
    exit /b 1
)

if exist "build-input" (
    rmdir /s /q "build-input"
)
mkdir "build-input"
copy /y "ChatWave.jar" "build-input\" >nul

if exist "dist\ChatWave" (
    rmdir /s /q "dist\ChatWave"
)
if not exist "dist" (
    mkdir "dist"
)

echo [1/2] Dang tao ban ung dung doc lap ChatWave.exe...
jpackage ^
  --type app-image ^
  --name ChatWave ^
  --input build-input ^
  --main-jar ChatWave.jar ^
  --main-class chatwave.Main ^
  --dest dist ^
  --win-console

if %errorlevel% neq 0 (
    echo [LOI] Dong goi that bai!
    pause
    exit /b 1
)

rmdir /s /q "build-input"

echo.
echo ========================================================
echo [THANH CONG] Da tao xong tai: dist\ChatWave\ChatWave.exe
echo Nen ca thu muc dist\ChatWave thanh file .zip roi gui cho ban!
echo ========================================================
echo.
pause