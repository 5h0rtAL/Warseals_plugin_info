@echo off
setlocal
title Warseals Server
cd /d "%~dp0"
rem Max RAM for the server. Change to 6G or 8G if your PC has plenty.
set MEMORY=4G
set PAPER_URL=https://fill-data.papermc.io/v1/objects/5ffef465eeeb5f2a3c23a24419d97c51afd7dbb4923ff42df9a3f58bba1ccfba/paper-1.21.11-132.jar

where java >nul 2>nul
if errorlevel 1 (
  echo Java 21 is required. Install it from https://adoptium.net/temurin/releases/?version=21
  pause
  exit /b 1
)

if not exist paper.jar (
  echo Downloading Paper 1.21.11...
  powershell -NoProfile -Command "Invoke-WebRequest -UseBasicParsing -Uri '%PAPER_URL%' -OutFile 'paper.jar'"
)
if not exist paper.jar (
  echo Download failed. Get Paper 1.21.11 from https://papermc.io/downloads/paper and save it here as paper.jar
  pause
  exit /b 1
)
if not exist plugins mkdir plugins
if not exist plugins\warseals-1.0.0.jar if exist ..\dist\warseals-1.0.0.jar copy ..\dist\warseals-1.0.0.jar plugins\ >nul

findstr /b /c:"eula=true" eula.txt >nul 2>nul
if not errorlevel 1 goto run
echo Running a Minecraft server requires accepting Mojang's EULA: https://aka.ms/MinecraftEULA
set /p ANSWER=Do you accept it? Type yes to continue: 
if /i not "%ANSWER%"=="yes" (
  echo Not accepted - exiting.
  pause
  exit /b 1
)
> eula.txt echo eula=true

:run
echo.
echo Players on your network connect to one of these (Multiplayer ^> Add Server):
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /c:"IPv4"') do echo   %%a
echo On this computer itself, use:  localhost
echo.
echo If Windows Firewall asks about Java: tick PRIVATE networks only, then Allow.
echo Type  stop  here to shut the server down safely.
echo.
java -Xms1G -Xmx%MEMORY% -jar paper.jar --nogui
pause
