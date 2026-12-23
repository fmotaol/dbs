@echo off
setlocal enabledelayedexpansion

echo ==========================================
echo Iniciando processo de fetch e pull...
echo ==========================================

git fetch --all 2>&1
set "FETCH_ERR=!errorlevel!"
if !FETCH_ERR! neq 0 (
    set "ERRO_MSG=git fetch --all falhou"
    goto :erro
)

echo.
echo Branches disponiveis:
git branch -a 2>&1
set "BRANCH_ERR=!errorlevel!"
if !BRANCH_ERR! neq 0 (
    set "ERRO_MSG=git branch -a falhou"
    set "PULL_ERR=!BRANCH_ERR!"
    goto :erro
)
echo.

REM --- detecta a branch atual ---
set "CURRENT_BRANCH="
for /f "delims=" %%B in ('git rev-parse --abbrev-ref HEAD 2^>nul') do set "CURRENT_BRANCH=%%B"
if "!CURRENT_BRANCH!"=="" set "CURRENT_BRANCH=main"

set /p branch="Digite a branch para pull (enter para !CURRENT_BRANCH!): "

if "!branch!"=="" set "branch=!CURRENT_BRANCH!"

echo.
echo Realizando pull da branch !branch!

git pull origin !branch! 2>&1
set "PULL_ERR=!errorlevel!"
if !PULL_ERR! neq 0 (
    set "ERRO_MSG=git pull origin !branch! falhou"
    goto :erro
)

echo.
echo ==========================================
echo Fetch/Pull concluido!
echo ==========================================
timeout /t 5 /nobreak >nul
goto :eof

:erro
echo.
echo ==========================================
echo ERRO detectado: !ERRO_MSG! (codigo !PULL_ERR!)
echo ==========================================
echo Pressione Ctrl+C para cancelar ou aguarde 5 segundos...
timeout /t 5 /nobreak >nul
exit /b 1