@echo off
setlocal EnableExtensions EnableDelayedExpansion
rem B4C TaxtixleMC launch script. Requires Java __JAVA__ or newer.
rem
rem   start.bat                    the five-map lobby: the queue on port 25566
rem                                plus one game server per bundled map
rem   set MEM=2G, then run start.bat       heap per map, default 1G
rem   set B4C_MIN_PLAYERS=12, then run start.bat
rem   set B4C_SINGLE_MAP=1, then run start.bat
rem                                one map: the level-name in server.properties
rem   stop-all.bat                 stops the servers this script started
rem
rem Plain ASCII and CRLF on purpose: cmd.exe mis-parses UTF-8 block art and
rem LF-only batch files, which showed up as "Der Befehl ..." errors and an
rem empty -Xms. Keep this file 7-bit with Windows line endings.

rem Supervisor mode: one hidden window per map restarts its game server.
if /i "%~1"=="supervise" goto supervise

set "JAVA_EXE=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

"%JAVA_EXE%" -version >nul 2>&1
if errorlevel 1 (
  echo [B4C TaxtixleMC] Java __JAVA__ or newer was not found.
  echo [B4C TaxtixleMC] Install Temurin __JAVA__ or newer, then set JAVA_HOME to it.
  pause
  exit /b 1
)

set "JAVA_VER_FILE=%TEMP%\b4c-java-%RANDOM%%RANDOM%.txt"
"%JAVA_EXE%" -version 2>"%JAVA_VER_FILE%"
set "JAVA_VER="
for /f "tokens=3" %%v in ('findstr /i "version" "%JAVA_VER_FILE%"') do if not defined JAVA_VER set "JAVA_VER=%%~v"
del "%JAVA_VER_FILE%" >nul 2>&1
if not defined JAVA_VER (
  echo [B4C TaxtixleMC] Could not read the Java version from "%JAVA_EXE%".
  echo [B4C TaxtixleMC] Install Temurin __JAVA__ or newer, then set JAVA_HOME to it.
  pause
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
  exit /b 1
)
echo [B4C TaxtixleMC] Java %JAVA_VER% detected.

rem A game server started by a supervisor keeps its own folder and one map;
rem every other launch brings up the whole rotation.
if defined B4C_SERVER_HOME goto single_map
if "%B4C_SINGLE_MAP%"=="1" goto single_map
goto start_all

rem ---------------------------------------------------------------------------
rem The five-map lobby. Same plan as start-all.sh: one supervisor per map, the
rem first one also runs the queue coordinator on 25566.
rem ---------------------------------------------------------------------------
:start_all
pushd "%~dp0"
if errorlevel 1 (
  echo [B4C TaxtixleMC] Could not enter the server folder. Copy the pack to a local disk.
  exit /b 1
)

echo(
echo ==================================================================
echo   B4C TaxtixleMC  -  lobby plus one game server per map
echo ==================================================================
echo(

netstat -ano | findstr /c:":25566 " | findstr /i "LISTENING" >nul 2>&1
if not errorlevel 1 (
  echo [B4C TaxtixleMC] Something is already listening on the lobby port 25566.
  echo [B4C TaxtixleMC] Run stop-all.bat first, or stop that other server.
  popd
  exit /b 1
)

if not defined MEM set "MEM=1G"
set "MEM_DEFAULT=1G"
call :normalize_mem

if not exist server.properties (
  echo [B4C TaxtixleMC] server.properties is missing.
  popd
  exit /b 1
)
call :ensure_launcher
if errorlevel 1 (
  popd
  exit /b 1
)

if not defined B4C_TICKET_SECRET for /f "usebackq delims=" %%s in (`powershell -NoProfile -Command "[guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')"`) do if not defined B4C_TICKET_SECRET set "B4C_TICKET_SECRET=%%s"
if not defined B4C_TICKET_SECRET (
  echo [B4C TaxtixleMC] Could not create the ticket secret. PowerShell is needed once.
  popd
  exit /b 1
)
if not defined B4C_MIN_PLAYERS set "B4C_MIN_PLAYERS=2"

powershell -NoProfile -ExecutionPolicy Bypass -Command "$p='config\tacticalmc.json'; $d=@{}; if (Test-Path -LiteralPath $p) { try { $o = Get-Content -LiteralPath $p -Raw | ConvertFrom-Json } catch { $o = $null }; if ($o) { $o.PSObject.Properties | ForEach-Object { $d[$_.Name] = $_.Value } } }; $d['matchmakingSecret'] = $env:B4C_TICKET_SECRET; $d['minPlayersToStart'] = [int]$env:B4C_MIN_PLAYERS; New-Item -ItemType Directory -Force -Path 'config' | Out-Null; $d | ConvertTo-Json -Depth 20 | Set-Content -LiteralPath $p -Encoding ASCII"
if errorlevel 1 (
  echo [B4C TaxtixleMC] Could not write config\tacticalmc.json.
  popd
  exit /b 1
)

rem A launcher run is the operator's acceptance of Mojang's EULA.
>eula.txt echo # Launching this pack accepts https://aka.ms/MinecraftEULA
>>eula.txt echo eula=true

if not exist logs mkdir logs
if exist "config\tacticalmc\ready" rd /s /q "config\tacticalmc\ready"
mkdir "config\tacticalmc\ready" 2>nul
mkdir "config\voicechat" 2>nul
if not defined B4C_VOICE_PORT set "B4C_VOICE_PORT=24454"
>config\voicechat\voicechat-server.properties echo port=%B4C_VOICE_PORT%

set "B4C_MAPS=chalet:25565 house:25573 gta-5-galaxy-super-yacht:25570 frutiger-aero-mall-1-1:25571 frutiger-aero-spawn:25572"
set "GAME_PORTS="
for %%m in (%B4C_MAPS%) do for /f "tokens=1,2 delims=:" %%a in ("%%m") do (
  if defined GAME_PORTS (
    set "GAME_PORTS=!GAME_PORTS!,%%a=%%b"
  ) else (
    set "GAME_PORTS=%%a=%%b"
  )
)

call :mem_mb
set /a NEED_MB=MEM_MB * 5
for /f "usebackq delims=" %%t in (`powershell -NoProfile -Command "[int]([math]::Floor((Get-CimInstance Win32_OperatingSystem).TotalVisibleMemorySize / 1024))"`) do set "TOTAL_MB=%%t"
if not defined TOTAL_MB goto memory_checked
if %NEED_MB% GTR %TOTAL_MB% (
  echo warning: MEM=%MEM% per server x 5 maps needs %NEED_MB%M,
  echo          this host has %TOTAL_MB%M. Lower it, for example set MEM=2G
)
:memory_checked

rem The first server plays chalet and hosts the lobby coordinator.
echo chalet      game 25565  lobby 25566
start "B4C-chalet" /min /d "%~dp0." cmd /c call "%~f0" supervise "%~dp0logs\start-chalet.log" "-Db4c.gamePorts=%GAME_PORTS%"

set "SKIP_FIRST=1"
set "MAP_INDEX=0"
for %%m in (%B4C_MAPS%) do (
  if defined SKIP_FIRST (
    set "SKIP_FIRST="
  ) else (
    call :start_map "%%m"
    if errorlevel 1 goto launch_failed
  )
)

for /l %%i in (1,1,90) do (
  powershell -NoProfile -Command "try { $null = Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:25566/health' -TimeoutSec 2; exit 0 } catch { exit 1 }" >nul 2>&1
  if not errorlevel 1 goto health_ready
  ping -n 3 127.0.0.1 >nul
)
:health_ready
echo(
echo Lobby health, maps appear as each world passes its boot check:
powershell -NoProfile -Command "try { (Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:25566/health' -TimeoutSec 5).Content } catch { }"
echo(
echo Logs: logs\start-*.log    Stop: stop-all.bat
echo Join 127.0.0.1:25566 in Minecraft; 25565 is chalet's game server.
echo(
pause
popd
exit /b 0

:launch_failed
echo [B4C TaxtixleMC] A map server folder could not be prepared. See the messages above.
echo [B4C TaxtixleMC] Run stop-all.bat to stop the servers that did start.
popd
exit /b 1

rem ---------------------------------------------------------------------------
rem One map in this folder. Reached by a supervisor, B4C_SINGLE_MAP=1, or the
rem repository's pack\server\start.bat wrapper.
rem ---------------------------------------------------------------------------
:single_map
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

if not defined MEM set "MEM=4G"
set "MEM_DEFAULT=4G"
call :normalize_mem

call :ensure_launcher
if errorlevel 1 (
  if not defined B4C_NO_PAUSE pause
  popd
  exit /b 1
)

echo [B4C TaxtixleMC] Starting the server with %MEM% heap ...
"%JAVA_EXE%" -Xms%MEM% -Xmx%MEM% -XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:+UnlockExperimentalVMOptions -XX:+DisableExplicitGC -XX:+AlwaysPreTouch -XX:G1NewSizePercent=30 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=20 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1 -Dusing.aikars.flags=https://mcflags.emc.gs %B4C_JVM_ARGS% -jar fabric-server-launch.jar nogui
set "EXITCODE=%ERRORLEVEL%"
popd
if not "%EXITCODE%"=="0" echo [B4C TaxtixleMC] The server exited with code %EXITCODE%.
if not defined B4C_NO_PAUSE pause
exit /b %EXITCODE%

rem ---------------------------------------------------------------------------
rem Helpers
rem ---------------------------------------------------------------------------
:normalize_mem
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
  echo [B4C TaxtixleMC] The MEM value is not a Java size like 2G; using %MEM_DEFAULT%.
  set "MEM=%MEM_DEFAULT%"
)
exit /b 0

rem MEM in megabytes, for the host memory warning.
:mem_mb
set "MEM_MB="
set "MEM_VALUE=%MEM:~0,-1%"
set "MEM_UNIT=%MEM:~-1%"
if /i "%MEM_UNIT%"=="G" set /a MEM_MB=MEM_VALUE * 1024
if /i "%MEM_UNIT%"=="M" set "MEM_MB=%MEM_VALUE%"
if /i "%MEM_UNIT%"=="K" set /a MEM_MB=MEM_VALUE / 1024
exit /b 0

rem Download the Fabric launcher once, in the folder the caller sits in.
:ensure_launcher
if exist fabric-server-launch.jar exit /b 0
echo [B4C TaxtixleMC] Downloading the Fabric __LOADER__ launcher for Minecraft __MC__ ...
where curl >nul 2>nul
if errorlevel 1 goto launcher_powershell
curl -fsSL -o fabric-server-launch.jar https://meta.fabricmc.net/v2/versions/loader/__MC__/__LOADER__/1.0.1/server/jar
goto launcher_check
:launcher_powershell
powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -UseBasicParsing -Uri 'https://meta.fabricmc.net/v2/versions/loader/__MC__/__LOADER__/1.0.1/server/jar' -OutFile 'fabric-server-launch.jar'"
:launcher_check
if exist fabric-server-launch.jar exit /b 0
echo [B4C TaxtixleMC] fabric-server-launch.jar is missing and could not be downloaded.
echo [B4C TaxtixleMC] Get it from https://fabricmc.net/use/server/ and put it in this folder.
exit /b 1

rem One map folder, the Windows take on the loop in start-all.sh. Junctions keep
rem the shared jars, mods and ready markers out of each copy; a copy is the
rem fallback when a link cannot be made.
:start_map
for /f "tokens=1,2 delims=:" %%a in ("%~1") do (
  set "MAP_ID=%%a"
  set "MAP_PORT=%%b"
)
set "MAP_HOME=%~dp0run-%MAP_ID%"
if exist "%MAP_HOME%" rd /s /q "%MAP_HOME%"
mkdir "%MAP_HOME%\config" 2>nul

mklink /J "%MAP_HOME%\mods" "%~dp0mods" >nul 2>&1
if errorlevel 1 (
  echo [B4C TaxtixleMC] Linking mods for %MAP_ID% failed; copying them instead.
  xcopy "%~dp0mods" "%MAP_HOME%\mods" /E /I /Y /Q >nul
)
mklink /J "%MAP_HOME%\%MAP_ID%" "%~dp0%MAP_ID%" >nul 2>&1
if errorlevel 1 (
  echo [B4C TaxtixleMC] Linking the %MAP_ID% world failed; copying it instead.
  xcopy "%~dp0%MAP_ID%" "%MAP_HOME%\%MAP_ID%" /E /I /Y /Q >nul
)
mklink /H "%MAP_HOME%\fabric-server-launch.jar" "%~dp0fabric-server-launch.jar" >nul 2>&1
if errorlevel 1 copy /Y "%~dp0fabric-server-launch.jar" "%MAP_HOME%" >nul
xcopy "%~dp0config" "%MAP_HOME%\config" /E /I /Y /Q >nul

if exist "%MAP_HOME%\config\tacticalmc\ready" rd /s /q "%MAP_HOME%\config\tacticalmc\ready"
mklink /J "%MAP_HOME%\config\tacticalmc\ready" "%~dp0config\tacticalmc\ready" >nul 2>&1
if errorlevel 1 (
  echo [B4C TaxtixleMC] warning: %MAP_ID% cannot share the ready folder with the lobby.
  mkdir "%MAP_HOME%\config\tacticalmc\ready" 2>nul
)

if exist "%~dp0eula.txt" copy /Y "%~dp0eula.txt" "%MAP_HOME%\eula.txt" >nul

powershell -NoProfile -ExecutionPolicy Bypass -Command "$src='%~dp0server.properties'; $out='%MAP_HOME%\server.properties'; $level='%MAP_ID%'; $port='%MAP_PORT%'; $lines = Get-Content -LiteralPath $src; $o = @(); foreach ($l in $lines) { if ($l -match '^level-name=') { $o += 'level-name=' + $level } elseif ($l -match '^server-port=') { $o += 'server-port=' + $port } else { $o += $l } }; if (-not ($o -match '^level-name=')) { $o += 'level-name=' + $level }; if (-not ($o -match '^server-port=')) { $o += 'server-port=' + $port }; Set-Content -LiteralPath $out -Value $o -Encoding ASCII"
if errorlevel 1 (
  echo [B4C TaxtixleMC] Could not write server.properties for %MAP_ID%.
  exit /b 1
)

set /a VOICE_PORT=B4C_VOICE_PORT + 1 + MAP_INDEX
mkdir "%MAP_HOME%\config\voicechat" 2>nul
>"%MAP_HOME%\config\voicechat\voicechat-server.properties" echo port=%VOICE_PORT%

start "B4C-%MAP_ID%" /min /d "%MAP_HOME%" cmd /c call "%~f0" supervise "%~dp0logs\start-%MAP_ID%.log" "-Db4c.gamePorts=%GAME_PORTS% -Db4c.matchmaking=false"
echo %MAP_ID%  game %MAP_PORT%
set /a MAP_INDEX+=1
exit /b 0

rem The supervisor keeps one map up: restart it ten seconds after it stops.
rem start-all.sh does this with a shell loop; this is the Windows version.
:supervise
setlocal
set "B4C_SERVER_HOME=%CD%"
set "B4C_LOG=%~2"
set "B4C_JVM_ARGS=%~3"
set "B4C_NO_PAUSE=1"
:sv_loop
call "%~f0" >>"%B4C_LOG%" 2>&1
echo [supervisor] game server stopped, restarting in 10s>>"%B4C_LOG%"
ping -n 11 127.0.0.1 >nul
goto sv_loop
