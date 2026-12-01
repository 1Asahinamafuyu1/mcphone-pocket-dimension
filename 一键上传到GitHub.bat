@echo off
rem One-click upload of this folder to GitHub. The logic lives in upload-to-github.ps1.
setlocal
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0upload-to-github.ps1"
if errorlevel 1 pause
