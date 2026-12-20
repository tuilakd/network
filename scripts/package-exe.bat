@echo off
cd /d "%~dp0.."
chcp 65001 >nul
title Dong Goi ChatWave.exe

set "JAVA_HOME="
set "ROOT=%CD%"
set "JAR_FILE=%ROOT%\ChatWave.jar"
set "PKG_CLIENT=%ROOT%\scripts\package-client.bat"
set "INPUT_DIR=%ROOT%\build-input"
set "DIST_ROOT=%ROOT%\dist"
set "APP_DIR=%DIST_ROOT%\ChatWave"
set "EXE_FILE=%APP_DIR%\ChatWave.exe"

echo ========================================================
echo      DONG GOI CHATWAVE THANH BAN CHAY .EXE - KEM JAVA
echo ========================================================
echo.

jpackage --version >nul 2>&1
if errorlevel 1 (
    echo [LOI] Khong tim thay jpackage! Hay kiem tra JDK 17+ va PATH.
    goto :fail
)

if exist "%PKG_CLIENT%" (
    echo [1/3] Dang cap nhat ChatWave.jar tu ma nguon Swing...
    call "%PKG_CLIENT%" < nul
    if errorlevel 1 (
        echo [LOI] Build ChatWave.jar that bai!
        goto :fail
    )
) else (
    if not exist "%JAR_FILE%" (
        echo [LOI] Khong tim thay ChatWave.jar va scripts\package-client.bat!
        goto :fail
    )
    echo [1/3] Khong thay package-client.bat, dung tam ChatWave.jar hien co.
)

if not exist "%JAR_FILE%" (
    echo [LOI] Sau khi build van khong thay ChatWave.jar!
    goto :fail
)

echo.
echo [2/3] Chuan bi thu muc sach cho jpackage...
if exist "%INPUT_DIR%" rmdir /s /q "%INPUT_DIR%"
mkdir "%INPUT_DIR%"
if errorlevel 1 goto :fail

copy /y "%JAR_FILE%" "%INPUT_DIR%\ChatWave.jar" >nul
if errorlevel 1 (
    echo [LOI] Khong copy duoc ChatWave.jar, co the file dang bi khoa.
    goto :fail
)

if exist "%APP_DIR%" rmdir /s /q "%APP_DIR%"
if not exist "%DIST_ROOT%" mkdir "%DIST_ROOT%"

echo [3/3] Dang tao ban ung dung doc lap ChatWave.exe...
jpackage ^
  --type app-image ^
  --name ChatWave ^
  --input "%INPUT_DIR%" ^
  --main-jar ChatWave.jar ^
  --main-class chatwave.Main ^
  --dest "%DIST_ROOT%" ^
  --win-console

if errorlevel 1 (
    echo [LOI] Dong goi jpackage that bai!
    goto :fail
)

if exist "%INPUT_DIR%" rmdir /s /q "%INPUT_DIR%"

echo.
echo ========================================================
echo [THANH CONG] Da tao xong: %EXE_FILE%
echo Thu muc ban chay: dist\ChatWave
echo ========================================================
pause
exit /b 0

:fail
if exist "%INPUT_DIR%" rmdir /s /q "%INPUT_DIR%"
pause
exit /b 1