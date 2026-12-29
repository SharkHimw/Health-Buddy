@echo off
node "%~dp0scripts\database.mjs" init "%~1"
set "db_result=%errorlevel%"
pause
exit /b %db_result%
