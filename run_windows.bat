@echo off
title VideoComposer

where java >nul 2>nul
if errorlevel 1 goto :nojava

echo Starting VideoComposer... (this may take a few seconds)
java -jar "%~dp0VideoComposer.jar"
if errorlevel 1 goto :runerror
goto :eof

:nojava
echo ============================================================
echo   Java was not found on this PC.
echo   Please install Java 21 or later.
echo   See README.md section "1. Install Java" for instructions.
echo   ( https://adoptium.net/ )
echo ============================================================
pause
exit /b 1

:runerror
echo ============================================================
echo   VideoComposer closed with an error.
echo   Please check your Java version is 21 or later
echo   (open Command Prompt and run: java -version)
echo   See the "Troubleshooting" section in README.md for details.
echo ============================================================
pause