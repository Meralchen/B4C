@echo off
setlocal
rem The logo is UTF-8 block art: switch the console to UTF-8 before printing.
chcp 65001 >nul
rem FPS Craft server launcher.
rem pushd/popd (not cd /d) so this also works from a UNC network share.
pushd "%~dp0"
if errorlevel 1 (
  echo [FPS Craft] Could not enter the server folder. Copy the pack to a local disk.
  exit /b 1
)

echo(
echo(█▀▀▀▀█▄      ██     ▄█▀▀▀█▀             ▀▀▀▀█▀▀▀▀                   ▄    ██          ██            ██      ▄██     ▄█▀▀▀█▀
echo(  █     █    ▄█ █   ▄█▀                       █      ▄▄▄▄▄  ▄▄    ▄▄▄▄█▄▄  ▄▄ ▄▄    ▄▄ ██    ▄▄▄▄    █▀█     █ █   ▄█▀
echo(  █▄▄▄▄▀▀   ▄▀  █   ██                        █      ▀   █▄  ▀█▄ █▀  ██    ██  ▀█▄ █▀  ██  ▄█▀  ██   █ █▄   █▀ █   ██
echo(  █    ▀█  █▀   █   ██            ▀▀▀▀        █      ▄▄▄▄██    ██▀   ██    ██    ██▀   ██  █▄▄▄▄▄█   █  █  █▀  █   ██
echo(  █     █▀▀▀▀▀▀▀█▀▀ ▀█                        █     █▀   ██   ▄█▀█   ██    ██   ▄█▀█   ██  █▄        █  ▀█▄█   █   ▀█
echo(  █▄▄▄▄█▀       █    ▀▀█▄▄▄█                  █     ▀█▄▄▀▀█ ▄█▀   █▄  █▄▄  ██ ▄█▀   █▄ ██   ▀█▄▄▄█   █   ██    █    ▀▀█▄▄▄█
echo(

where java >nul 2>nul
if errorlevel 1 (
  echo [FPS Craft] Java 21 was not found on PATH. Install Temurin 21 and try again.
  popd
  exit /b 1
)

for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do set JAVAVER=%%v
echo [FPS Craft] Java %JAVAVER%

if not exist fabric-server-launch.jar (
  echo [FPS Craft] fabric-server-launch.jar is missing. Unzip the pack completely.
  popd
  exit /b 1
)

echo [FPS Craft] Starting server on port 25565 ...
java -Xms1G -Xmx2G -XX:+UseG1GC -jar fabric-server-launch.jar nogui
set EXITCODE=%ERRORLEVEL%
popd
if not "%EXITCODE%"=="0" (
  echo [FPS Craft] Server exited with code %EXITCODE%.
  exit /b %EXITCODE%
)
