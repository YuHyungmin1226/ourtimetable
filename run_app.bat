@echo off
setlocal enabledelayedexpansion
title OurTimetable Launcher

set "PROJECT_DIR=%~dp0"
set "FRONTEND_DIR=%PROJECT_DIR%frontend"
set "JAVA_EXE="
set "MVN_CMD="
set "NPM_CMD="

echo ======================================================
echo    OurTimetable Launcher
echo ======================================================
echo.

if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
)
if not defined JAVA_EXE (
    for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-17*") do if exist "%%~D\bin\java.exe" if not defined JAVA_EXE set "JAVA_EXE=%%~D\bin\java.exe"
)
if not defined JAVA_EXE (
    for /f "delims=" %%I in ('where java.exe 2^>nul') do if not defined JAVA_EXE set "JAVA_EXE=%%I"
)
if defined JAVA_EXE (
    for %%D in ("%JAVA_EXE%\..\..") do set "JAVA_HOME=%%~fD"
    set "PATH=%JAVA_HOME%\bin;%PATH%"
)

if exist "%USERPROFILE%\maven\apache-maven-3.9.6\bin\mvn.cmd" set "MVN_CMD=%USERPROFILE%\maven\apache-maven-3.9.6\bin\mvn.cmd"
if not defined MVN_CMD (
    for /f "delims=" %%I in ('where mvn.cmd 2^>nul') do if not defined MVN_CMD set "MVN_CMD=%%I"
)
if not defined MVN_CMD (
    for /f "delims=" %%I in ('where mvn.bat 2^>nul') do if not defined MVN_CMD set "MVN_CMD=%%I"
)
if not defined MVN_CMD (
    for /f "delims=" %%I in ('where mvn 2^>nul') do if not defined MVN_CMD set "MVN_CMD=%%I"
)

if exist "C:\Program Files\nodejs\npm.cmd" set "NPM_CMD=C:\Program Files\nodejs\npm.cmd"
if not defined NPM_CMD (
    for /f "delims=" %%I in ('where npm.cmd 2^>nul') do if not defined NPM_CMD set "NPM_CMD=%%I"
)
if not defined NPM_CMD (
    for /f "delims=" %%I in ('where npm 2^>nul') do if not defined NPM_CMD set "NPM_CMD=%%I"
)

echo [Check] Java:  %JAVA_EXE%
echo [Check] Maven: %MVN_CMD%
echo [Check] npm:   %NPM_CMD%
echo.

set "HAS_ERROR=0"
if not defined JAVA_EXE (
    echo [Error] Java 17 or newer was not found. Set JAVA_HOME or add java.exe to PATH.
    set "HAS_ERROR=1"
)
if not defined MVN_CMD (
    echo [Error] Maven was not found. Install Maven or add mvn.cmd to PATH.
    set "HAS_ERROR=1"
)
if not defined NPM_CMD (
    echo [Error] npm was not found. Install Node.js or add npm.cmd to PATH.
    set "HAS_ERROR=1"
)
if "%HAS_ERROR%"=="1" (
    echo.
    echo Install the missing tool^(s^) and run this file again.
    pause
    exit /b 1
)

if not defined OURTIMETABLE_ADMIN_USERNAME (
    set /p "OURTIMETABLE_ADMIN_USERNAME=Set admin username: "
)
if not defined OURTIMETABLE_ADMIN_PASSWORD (
    set /p "OURTIMETABLE_ADMIN_PASSWORD=Set admin password (do not use admin1234): "
)
if not defined OURTIMETABLE_ADMIN_USERNAME (
    echo [Error] Admin username is required.
    pause
    exit /b 1
)
if not defined OURTIMETABLE_ADMIN_PASSWORD (
    echo [Error] Admin password is required.
    pause
    exit /b 1
)
if "%OURTIMETABLE_ADMIN_PASSWORD%"=="admin1234" (
    echo [Error] The default password admin1234 is not allowed for service operation.
    pause
    exit /b 1
)

if not exist "%FRONTEND_DIR%\package.json" (
    echo [Error] frontend\package.json was not found.
    pause
    exit /b 1
)

echo [Action] Starting backend server...
start "OurTimetable Backend" /D "%PROJECT_DIR%" cmd /k call "%MVN_CMD%" spring-boot:run

echo [Action] Preparing frontend...
if not exist "%FRONTEND_DIR%\node_modules\.bin\vite.cmd" (
    pushd "%FRONTEND_DIR%"
    call "%NPM_CMD%" ci
    if errorlevel 1 (
        popd
        echo [Error] npm install failed.
        pause
        exit /b 1
    )
    popd
)

echo [Action] Starting frontend server...
start "OurTimetable Frontend" /D "%FRONTEND_DIR%" cmd /k call "%NPM_CMD%" run dev

echo.
echo ------------------------------------------------------
echo  Launch commands sent.
echo  Frontend: http://localhost:5173
echo  Backend:  http://localhost:8080
echo ------------------------------------------------------
echo.
exit /b 0
