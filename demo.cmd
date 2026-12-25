@echo off
rem Doble clic per arrencar la demo amb servidor (Docker Desktop, PostgreSQL i el backend). Vegeu CREDENCIALS.md.
rem Per esborrar la base de dades i tornar a les dades inicials: demo.cmd -Reinicia
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0server\demo.ps1" %*
