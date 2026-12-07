@echo off
setlocal
rem ---- Thin wrapper: packaging lives in tools\release.py (single implementation).
rem ---- Output: dist\swing-element-ui-<version>.jar (zero runtime deps).
rem ---- Needs Python 3 on PATH. Keep this file pure ASCII and CRLF.
cd /d "%~dp0"
python "%~dp0tools\release.py" package
exit /b %errorlevel%
