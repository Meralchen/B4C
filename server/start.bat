@echo off
setlocal EnableExtensions
rem FPS Craft server launcher for this checkout. Requires Java 17 or newer.
rem
rem Plain ASCII and CRLF on purpose: cmd.exe mis-parses UTF-8 block art and
rem LF-only batch files, which showed up as "Der Befehl ..." errors and an
rem empty -Xms. Keep this file 7-bit with Windows line endings.
rem pushd/popd (not cd /d) so this also works from a UNC network share.
pushd "%~dp0"
if errorlevel 1 (
  echo [FPS Craft] Could not enter the server folder. Copy the pack to a local disk.
  exit /b 1
)

echo(
echo ==================================================================
echo   FPS Craft  -  dedicated server
echo ==================================================================
echo(

set "JAVA_EXE=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"

"%JAVA_EXE%" -version >nul 2>&1
if errorlevel 1 (
  echo [FPS Craft] Java 17 or newer was not found.
  echo [FPS Craft] Install Temurin 21, then set JAVA_HOME to its folder.
  pause
  popd
  exit /b 1
)

set "JAVA_VER_FILE=%TEMP%\fpscraft-java-version.txt"
"%JAVA_EXE%" -version 2>"%JAVA_VER_FILE%"
set "JAVA_VER="
for /f "tokens=3" %%v in ('findstr /i "version" "%JAVA_VER_FILE%"') do if not defined JAVA_VER set "JAVA_VER=%%~v"
del "%JAVA_VER_FILE%" >nul 2>&1
if not defined JAVA_VER (
  echo [FPS Craft] Could not read the Java version from "%JAVA_EXE%".
  echo [FPS Craft] Install Temurin 21, then set JAVA_HOME to its folder.
  pause
  popd
  exit /b 1
)
echo [FPS Craft] Java %JAVA_VER% detected.

if not exist fabric-server-launch.jar (
  echo [FPS Craft] fabric-server-launch.jar is missing. Unzip the pack completely.
  pause
  popd
  exit /b 1
)

echo [FPS Craft] Starting the server on port 25565 ...
"%JAVA_EXE%" -Xms1G -Xmx2G -XX:+UseG1GC -jar fabric-server-launch.jar nogui
set "EXITCODE=%ERRORLEVEL%"
popd
if not "%EXITCODE%"=="0" (
  echo [FPS Craft] The server exited with code %EXITCODE%.
  pause
)
exit /b %EXITCODE%
