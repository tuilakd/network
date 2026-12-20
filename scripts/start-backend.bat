@echo off
setlocal EnableDelayedExpansion
cd /d "%~dp0.."
chcp 65001 >nul
title Mini Messenger - Backend Server

if not exist ".env" (
    copy /Y ".env.example" ".env" >nul
    echo [THONG BAO] Da tao file .env tu .env.example.
    echo Hay mo file .env, dien DB_PASSWORD, JWT_SECRET, ADMIN_PASSWORD, MAIL_USERNAME, MAIL_PASSWORD roi chay lai.
    pause
    exit /b 1
)

:: Nap bien moi truong tu file .env (bo qua dong trong va dong bat dau bang #)
for /f "usebackq tokens=1,* delims==" %%A in (".env") do (
    set "env_key=%%A"
    set "env_val=%%B"
    if defined env_key (
        if not "!env_key:~0,1!"=="#" (
            rem Bo dau ngoac kep bao quanh gia tri neu co
            if defined env_val (
                set "env_val=!env_val:"=!"
            )
            set "!env_key!=!env_val!"
        )
    )
)

echo ========================================================
echo       KHOI DONG BACKEND SERVER (SPRING BOOT)
echo ========================================================
echo.

:: Chon JDK: uu tien JAVA_HOME cua may; neu khong hop le thi thu JDK do Gradle tai ve;
:: neu van khong co thi dung java trong PATH.
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" goto java_ok
if exist "C:\Users\admin\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2\bin\java.exe" (
    set "JAVA_HOME=C:\Users\admin\.gradle\jdks\eclipse_adoptium-17-amd64-windows.2"
    goto java_ok
)
set "JAVA_HOME="
:java_ok
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"

:: 1. Kiem tra Java
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo [LOI] Khong tim thay Java! Vui long cai JDK 17 va dat bien moi truong JAVA_HOME.
    pause
    exit /b 1
)

:: 2. Kiem tra Docker & khoi dong MySQL (neu co Docker)
where docker >nul 2>&1
if %errorlevel% equ 0 (
    echo [1/2] Dang kiem tra container MySQL qua Docker...
    docker compose up -d mysql >nul 2>&1
    if %errorlevel% equ 0 (
        echo [OK] MySQL Docker container da san sang tai cong 3306!
    ) else (
        echo [CANH BAO] Khong the khoi dong Docker MySQL, se thu ket noi MySQL co san tren may.
    )
) else (
    echo [THONG TIN] Khong tim thay Docker, he thong se su dung MySQL Server co san tren may.
)

:: 3. Khoi dong Spring Boot
echo.
echo [2/2] Dang khoi dong Backend Spring Boot tai http://localhost:8080 ...
if defined MAIL_USERNAME (
    echo [MAIL] Da nap MAIL_USERNAME: !MAIL_USERNAME!
) else (
    echo [MAIL] Khong co MAIL_USERNAME - OTP se in ra console cua server.
)
echo Nhan Ctrl+C de dung server.
echo.
call gradlew.bat :network-backend:bootRun

if %errorlevel% neq 0 (
    echo.
    echo [LOI] Backend bi dung hoac xay ra loi khi khoi dong!
    pause
)