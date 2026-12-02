@echo off
setlocal
rem Runs this checkout's server with the same launcher the packs ship, so there
rem is one implementation to fix. B4C_SERVER_HOME keeps it in this folder.
set "B4C_SERVER_HOME=%~dp0"
call "%~dp0..\modpack\templates\start.bat"
exit /b %ERRORLEVEL%
