@echo off
rem Create the GitHub Release and upload the jar from release\. Logic in publish-release.ps1.
setlocal
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0publish-release.ps1" %*
if errorlevel 1 pause
