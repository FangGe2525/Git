@echo off
rem Start MySQL + backend + web preview in one go.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start-all.ps1" %*
pause
