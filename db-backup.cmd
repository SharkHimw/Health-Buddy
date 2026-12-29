@echo off
node "%~dp0scripts\database.mjs" backup "%~1"
set "db_result=%errorlevel%"
pause
exit /b %db_result%
