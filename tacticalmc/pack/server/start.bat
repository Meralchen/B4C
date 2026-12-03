@echo off
setlocal
rem Runs this checkout's server with the same launcher the packs ship, so there
rem is one implementation to fix. B4C_SERVER_HOME keeps it in this folder.
set "B4C_SERVER_HOME=%~dp0"
if not exist "%~dp0..\modpack\templates\start.bat" (
  echo [FPS Craft] This launcher needs the repository next to it.
  echo [FPS Craft] Use the server pack or gradlew runServer.
  exit /b 1
)
call "%~dp0..\modpack\templates\start.bat"
exit /b %ERRORLEVEL%
