@echo off
cd /d "%~dp0"
start "" javaw -jar ChatWave.jar
if errorlevel 1 (
    java -jar ChatWave.jar
    pause
)
