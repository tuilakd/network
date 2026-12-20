@echo off
cd /d "%~dp0.."
chcp 65001 >nul
title Dong Goi ChatWave.jar

echo ========================================================
echo      DONG GOI CLIENT CHATWAVE (TUONG THICH JAVA 11+)
echo ========================================================
echo.

if exist "clientswing\clientswing\build\classes" (
    rmdir /s /q "clientswing\clientswing\build\classes"
)
mkdir "clientswing\clientswing\build\classes"

if exist "ChatWave.jar" (
    del /q "ChatWave.jar"
)

echo [1/3] Dang bien dich source code Client (Java 11+)...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$files = (Get-ChildItem -Recurse -Filter '*.java' clientswing\clientswing\src).FullName; javac --release 11 -encoding UTF-8 -d clientswing\clientswing\build\classes $files; exit $LASTEXITCODE"

if %errorlevel% neq 0 (
    echo [LOI] Bien dich that bai!
    pause
    exit /b 1
)

if exist "clientswing\clientswing\src\resources" (
    xcopy /E /I /Y "clientswing\clientswing\src\resources" "clientswing\clientswing\build\classes\resources" >nul
)

echo [2/3] Dang dong goi file ChatWave.jar...
jar --create --file ChatWave.jar --main-class chatwave.Main -C clientswing\clientswing\build\classes .

if %errorlevel% neq 0 (
    echo [LOI] Dong goi file JAR that bai!
    pause
    exit /b 1
)

echo [3/3] Dang tao file Chay_ChatWave.bat...
(
echo @echo off
echo cd /d "%%~dp0"
echo start "" javaw -jar ChatWave.jar
echo if errorlevel 1 ^(
echo     java -jar ChatWave.jar
echo     pause
echo ^)
) > "Chay_ChatWave.bat"

echo.
echo ========================================================
echo [THANH CONG] Da tao xong 2 file tai thu muc goc:
echo   1. ChatWave.jar        (double-click de mo truc tiep)
echo   2. Chay_ChatWave.bat   (double-click neu may chan .jar)
echo ========================================================
echo.
pause
