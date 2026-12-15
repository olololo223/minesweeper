@echo off
chcp 65001 >nul
cd /d "%~dp0"

rem Общий секрет JWT должен совпадать у web-сервера и игрового сервера.
if "%MINESWEEPER_JWT_SECRET%"=="" set MINESWEEPER_JWT_SECRET=minesweeper-dev-secret-change-me-in-production-2026

echo Starting web server (REST API + JWT) on http://localhost:8080 ...
java "-Dfile.encoding=UTF-8" "-Dstdout.encoding=UTF-8" ^
     -jar web\target\minesweeper-web-1.0-SNAPSHOT.jar
