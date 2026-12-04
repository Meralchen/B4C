@echo off
setlocal EnableExtensions
rem B4C TaxtixleMC server launcher. Requires Java __JAVA__ or newer.
rem   start.bat                 heap from MEM, default 4G
rem   set MEM=6G, then run start.bat, to give the server more heap
rem
rem Plain ASCII and CRLF on purpose: cmd.exe mis-parses UTF-8 block art and
rem LF-only batch files, which showed up as "Der Befehl ..." errors and an
rem empty -Xms. Keep this file 7-bit with Windows line endings.
if not defined B4C_SERVER_HOME set "B4C_SERVER_HOME=%~dp0"
pushd "%B4C_SERVER_HOME%"
if errorlevel 1 (
  echo [B4C TaxtixleMC] Could not enter the server folder. Copy the pack to a local disk.
  exit /b 1
)

echo(
echo ==================================================================
echo   B4C TaxtixleMC  -  dedicated server
echo ==================================================================
echo(

rem MEM must be digits then K, M or G and never zero: 4G, 6G, 4096M.
if not defined MEM set "MEM=4G"
set "MEM_LAST="
set "MEM_NUM="
if not "%MEM:~1,1%"=="" set "MEM_LAST=%MEM:~-1%"
if defined MEM_LAST set "MEM_NUM=%MEM:~0,-1%"
set "MEM_OK=1"
if not defined MEM_LAST set "MEM_OK="
if defined MEM_LAST if /i not "%MEM_LAST%"=="K" if /i not "%MEM_LAST%"=="M" if /i not "%MEM_LAST%"=="G" set "MEM_OK="
if not defined MEM_NUM set "MEM_OK="
if "%MEM_NUM:~0,1%"=="0" set "MEM_OK="
set "MEM_REST=%MEM_NUM%"
set "MEM_REST=%MEM_REST:0=%"
set "MEM_REST=%MEM_REST:1=%"
set "MEM_REST=%MEM_REST:2=%"
set "MEM_REST=%MEM_REST:3=%"
set "MEM_REST=%MEM_REST:4=%"
set "MEM_REST=%MEM_REST:5=%"
set "MEM_REST=%MEM_REST:6=%"
set "MEM_REST=%MEM_REST:7=%"
set "MEM_REST=%MEM_REST:8=%"
set "MEM_REST=%MEM_REST:9=%"
if defined MEM_REST set "MEM_OK="
if not defined MEM_OK (
  echo [B4C TaxtixleMC] The MEM value is not a Java size like 4G; using 4G.
  set "MEM=4G"
)

set "JAVA_EXE=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

"%JAVA_EXE%" -version >nul 2>&1
if errorlevel 1 (
  echo [B4C TaxtixleMC] Java __JAVA__ or newer was not found.
  echo [B4C TaxtixleMC] Install Temurin __JAVA__ or newer, then set JAVA_HOME to it.
  pause
  popd
  exit /b 1
)

set "JAVA_VER_FILE=%TEMP%\fpscraft-java-%RANDOM%%RANDOM%.txt"
"%JAVA_EXE%" -version 2>"%JAVA_VER_FILE%"
set "JAVA_VER="
for /f "tokens=3" %%v in ('findstr /i "version" "%JAVA_VER_FILE%"') do if not defined JAVA_VER set "JAVA_VER=%%~v"
del "%JAVA_VER_FILE%" >nul 2>&1
if not defined JAVA_VER (
  echo [B4C TaxtixleMC] Could not read the Java version from "%JAVA_EXE%".
  echo [B4C TaxtixleMC] Install Temurin __JAVA__ or newer, then set JAVA_HOME to it.
  pause
  popd
  exit /b 1
)

set "JAVA_MAJOR="
for /f "tokens=1 delims=." %%v in ("%JAVA_VER%") do set "JAVA_MAJOR=%%v"
if "%JAVA_MAJOR%"=="1" for /f "tokens=2 delims=." %%v in ("%JAVA_VER%") do set "JAVA_MAJOR=%%v"
set "JAVA_MAJOR_OK=1"
for /f "delims=0123456789" %%v in ("%JAVA_MAJOR%") do set "JAVA_MAJOR_OK="
if not defined JAVA_MAJOR_OK set "JAVA_MAJOR=0"
if not defined JAVA_MAJOR set "JAVA_MAJOR=0"
if %JAVA_MAJOR% LSS __JAVA__ (
  echo [B4C TaxtixleMC] This java is version %JAVA_VER%; the server needs __JAVA__ or newer.
  echo [B4C TaxtixleMC] Point JAVA_HOME at a newer JDK and run this again.
  pause
  popd
  exit /b 1
)
echo [B4C TaxtixleMC] Java %JAVA_VER% detected.

if exist fabric-server-launch.jar goto have_launcher
echo [B4C TaxtixleMC] Downloading the Fabric __LOADER__ launcher for Minecraft __MC__ ...
where curl >nul 2>nul
if errorlevel 1 goto download_with_powershell
curl -fsSL -o fabric-server-launch.jar https://meta.fabricmc.net/v2/versions/loader/__MC__/__LOADER__/1.0.1/server/jar
goto check_launcher
:download_with_powershell
powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -UseBasicParsing -Uri 'https://meta.fabricmc.net/v2/versions/loader/__MC__/__LOADER__/1.0.1/server/jar' -OutFile 'fabric-server-launch.jar'"
:check_launcher
if exist fabric-server-launch.jar goto have_launcher
echo [B4C TaxtixleMC] fabric-server-launch.jar is missing and could not be downloaded.
echo [B4C TaxtixleMC] Get it from https://fabricmc.net/use/server/ and put it in this folder.
pause
popd
exit /b 1
:have_launcher

echo [B4C TaxtixleMC] Starting the server on port 25565 with %MEM% heap ...
"%JAVA_EXE%" -Xms%MEM% -Xmx%MEM% -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1 -jar fabric-server-launch.jar nogui
set "EXITCODE=%ERRORLEVEL%"
popd
if not "%EXITCODE%"=="0" echo [B4C TaxtixleMC] The server exited with code %EXITCODE%.
pause
exit /b %EXITCODE%
