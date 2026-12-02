@echo off
rem The logo is UTF-8 block art: switch the console to UTF-8 before printing.
chcp 65001 >nul
cd /d "%~dp0"
if "%MEM%"=="" set MEM=4G

echo(
echo(█▀▀▀▀█▄      ██     ▄█▀▀▀█▀             ▀▀▀▀█▀▀▀▀                   ▄    ██          ██            ██      ▄██     ▄█▀▀▀█▀
echo(  █     █    ▄█ █   ▄█▀                       █      ▄▄▄▄▄  ▄▄    ▄▄▄▄█▄▄  ▄▄ ▄▄    ▄▄ ██    ▄▄▄▄    █▀█     █ █   ▄█▀
echo(  █▄▄▄▄▀▀   ▄▀  █   ██                        █      ▀   █▄  ▀█▄ █▀  ██    ██  ▀█▄ █▀  ██  ▄█▀  ██   █ █▄   █▀ █   ██
echo(  █    ▀█  █▀   █   ██            ▀▀▀▀        █      ▄▄▄▄██    ██▀   ██    ██    ██▀   ██  █▄▄▄▄▄█   █  █  █▀  █   ██
echo(  █     █▀▀▀▀▀▀▀█▀▀ ▀█                        █     █▀   ██   ▄█▀█   ██    ██   ▄█▀█   ██  █▄        █  ▀█▄█   █   ▀█
echo(  █▄▄▄▄█▀       █    ▀▀█▄▄▄█                  █     ▀█▄▄▀▀█ ▄█▀   █▄  █▄▄  ██ ▄█▀   █▄ ██   ▀█▄▄▄█   █   ██    █    ▀▀█▄▄▄█
echo(

set "JAVA_EXE=java"
if not "%JAVA_HOME%"=="" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

"%JAVA_EXE%" -version >nul 2>&1
if errorlevel 1 (
  echo FPS Craft needs Java 17 or newer, but java was not found.
  echo Install a JDK 17 or 21 and set JAVA_HOME to it.
  pause
  exit /b 1
)

set "JAVA_OUT=%TEMP%\fpscraft-java-version.txt"
"%JAVA_EXE%" -version 2>"%JAVA_OUT%"
set "JAVAVER="
for /f "tokens=3" %%v in ('findstr /i "version" "%JAVA_OUT%"') do if not defined JAVAVER set "JAVAVER=%%~v"
del "%JAVA_OUT%" >nul 2>&1
if not defined JAVAVER (
  echo Could not read the Java version from "%JAVA_EXE%".
  echo Install a JDK 17 or 21 and set JAVA_HOME to it.
  pause
  exit /b 1
)

for /f "tokens=1 delims=." %%a in ("%JAVAVER%") do set "JAVAMAJOR=%%a"
if "%JAVAMAJOR%"=="1" for /f "tokens=2 delims=." %%a in ("%JAVAVER%") do set "JAVAMAJOR=%%a"
set "JAVAMAJOR_OK=1"
for /f "delims=0123456789" %%a in ("%JAVAMAJOR%") do set "JAVAMAJOR_OK="
if not defined JAVAMAJOR_OK set "JAVAMAJOR=0"
if %JAVAMAJOR% LSS 17 (
  echo FPS Craft needs Java 17 or newer, but this java is version %JAVAVER%.
  echo Point JAVA_HOME at a JDK 17 or 21: set JAVA_HOME=C:\Program Files\Java\jdk-17
  pause
  exit /b 1
)

if not exist fabric-server-launch.jar (
  echo downloading Fabric __LOADER__ for Minecraft __MC__ ...
  curl -fsSL -o fabric-server-launch.jar https://meta.fabricmc.net/v2/versions/loader/__MC__/__LOADER__/1.0.1/server/jar
)
"%JAVA_EXE%" -Xms%MEM% -Xmx%MEM% -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1 -jar fabric-server-launch.jar nogui
pause
