@echo off
setlocal enabledelayedexpansion
title Comsigan - Launcher (Auto-Path)

echo ======================================================
echo    Comsigan Timetable System - Launcher
echo ======================================================
echo.

:: Define absolute paths
set JAVA_EXE="C:\Program Files\Microsoft\jdk-17.0.18.8-hotspot\bin\java.exe"
set MVN_CMD="%USERPROFILE%\maven\apache-maven-3.9.6\bin\mvn.cmd"
set NPM_CMD="C:\Program Files\nodejs\npm.cmd"

:: Verify paths
echo [Check] Verifying paths...
if not exist %JAVA_EXE% (
    echo [Error] Java not found at %JAVA_EXE%
    pause & exit /b
)
if not exist %MVN_CMD% (
    echo [Error] Maven not found at %MVN_CMD%
    pause & exit /b
)
if not exist %NPM_CMD% (
    echo [Error] npm not found at %NPM_CMD%
    :: Try fallback for npm
    where npm >nul 2>&1
    if %errorlevel% == 0 (
        for /f "tokens=*" %%i in ('where npm') do set NPM_CMD="%%i"
        echo [Info] Found npm in PATH: !NPM_CMD!
    ) else (
        pause & exit /b
    )
)

echo [OK] All paths verified.
echo.

:: Start Backend
echo [Action] Starting Backend Server...
start "Comsigan-Backend" cmd /k "echo Starting Spring Boot... & %MVN_CMD% spring-boot:run"

:: Start Frontend
echo [Action] Starting Frontend Server...
if not exist "frontend\node_modules" (
    echo [Info] Installing dependencies...
    pushd frontend
    call %NPM_CMD% install
    popd
)
start "Comsigan-Frontend" cmd /k "cd /d "%~dp0frontend" & echo Starting Vite... & %NPM_CMD% run dev"

echo.
echo ------------------------------------------------------
echo  Launch commands sent. 
echo  Dashboard: http://localhost:5173
echo  API: http://localhost:8080
echo ------------------------------------------------------
echo.
pause
