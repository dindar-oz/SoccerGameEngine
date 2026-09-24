@echo off
rem Usage: soccer run [options] [teamA] [teamB]
rem        soccer tournament [options] team1 team2 ...
rem        soccer test
setlocal EnableDelayedExpansion
cd /d "%~dp0"

set "CMD=%~1"
if "%CMD%"=="" set "CMD=run"
if not "%~1"=="" shift

if /i "%CMD%"=="run" (set "MAIN=soccer.SoccerMatch" & set "SRC=src")
if /i "%CMD%"=="tournament" (set "MAIN=soccer.Tournament" & set "SRC=src")
if /i "%CMD%"=="test" (set "MAIN=soccer.internal.EngineTests" & set "SRC=src test")
if not defined MAIN (
    echo Unknown command "%CMD%". Use: run, tournament or test.
    exit /b 2
)

if exist build\classes rmdir /s /q build\classes
mkdir build\classes
(for %%d in (%SRC%) do for /f "delims=" %%f in ('dir /s /b "%%d\*.java"') do (set "f=%%f" & echo "!f:\=/!")) > build\sources.txt
javac -nowarn -encoding UTF-8 -d build\classes -cp "lib\*" @build\sources.txt
if errorlevel 1 exit /b 1

rem Collect the remaining arguments (shift does not update %%*).
set "ARGS="
:collect
if "%~1"=="" goto launch
set ARGS=!ARGS! %1
shift
goto collect

:launch
java -cp "build\classes;lib\*" %MAIN% !ARGS!
exit /b %errorlevel%
