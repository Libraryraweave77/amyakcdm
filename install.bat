@echo off
setlocal
cd /d "%~dp0"
title Manga Voiceover - install

set "PY="
where py >nul 2>nul && set "PY=py -3"
if not defined PY (
    where python >nul 2>nul && set "PY=python"
)
if not defined PY (
    echo Python was not found.
    echo Install Python 3.10 or newer from https://www.python.org/downloads/
    echo and tick "Add python.exe to PATH" in the installer, then run this file again.
    goto :fail
)

if not exist ".venv\Scripts\python.exe" (
    echo Creating a private Python environment in .venv ...
    %PY% -m venv .venv || goto :fail
)

echo Downloading dependencies, this can take a few minutes ...
".venv\Scripts\python.exe" -m pip install --upgrade pip || goto :fail
".venv\Scripts\python.exe" -m pip install -r requirements.txt || goto :fail

echo.
echo Everything is installed. Start the program with run.bat
pause
exit /b 0

:fail
echo.
echo Installation did not finish. See the message above.
pause
exit /b 1
