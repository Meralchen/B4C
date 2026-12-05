@echo off
setlocal EnableExtensions
rem Stops every game server that start.bat started. Each supervisor window is
rem titled B4C-<map>, and taskkill /T also ends the Java server it runs.
cd /d "%~dp0"
if errorlevel 1 (
  echo [B4C TaxtixleMC] Could not enter the server folder.
  exit /b 1
)

set "B4C_MAPS=chalet house gta-5-galaxy-super-yacht frutiger-aero-mall-1-1 frutiger-aero-spawn"
set "STOPPED="
for %%m in (%B4C_MAPS%) do (
  taskkill /F /T /FI "WINDOWTITLE eq B4C-%%m" >nul 2>&1
  if not errorlevel 1 (
    echo stopped %%m
    set "STOPPED=1"
  )
)
if not defined STOPPED echo nothing was running
exit /b 0
