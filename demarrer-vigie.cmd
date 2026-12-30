@echo off
rem Lance l'API et le site Vigie. Double-cliquer sur ce fichier suffit.
rem Pour changer les cles : demarrer-vigie.cmd -NouvellesCles
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\demarrer-vigie.ps1" %*
exit /b %errorlevel%
