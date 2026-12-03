@echo off
setlocal
rem Sobe o sistema inteiro (banco, API e front-end) e abre o navegador.
rem Uso: de dois cliques neste arquivo, ou rode "iniciar" no terminal.
cd /d "%~dp0"
title Sistema de estoque

echo.
echo === Sistema de estoque ===
echo.

rem 1. Docker esta disponivel?
where docker >nul 2>&1
if errorlevel 1 (
  echo [ERRO] Docker nao encontrado. Instale o Docker Desktop:
  echo        https://www.docker.com/products/docker-desktop/
  goto :falha
)

rem 2. Docker esta rodando? Se nao, tenta abrir o Docker Desktop e espera.
docker info >nul 2>&1
if not errorlevel 1 goto :docker_ok

echo Docker Desktop nao esta aberto. Tentando abrir...
set "DOCKER_EXE="
for %%P in ("%ProgramFiles%\Docker\Docker\Docker Desktop.exe" "%LOCALAPPDATA%\Programs\Docker\Docker\Docker Desktop.exe" "%LOCALAPPDATA%\Docker\Docker Desktop.exe") do (
  if exist %%P set "DOCKER_EXE=%%~P"
)
if not defined DOCKER_EXE (
  echo [ERRO] Nao achei o Docker Desktop. Abra-o manualmente e rode este arquivo de novo.
  goto :falha
)
start "" "%DOCKER_EXE%"

echo Aguardando o Docker iniciar (pode levar 1 minuto)...
set /a TENTATIVAS=0
:espera_docker
ping -n 4 127.0.0.1 >nul
docker info >nul 2>&1
if not errorlevel 1 goto :docker_ok
set /a TENTATIVAS+=1
if %TENTATIVAS% geq 60 (
  echo [ERRO] O Docker nao iniciou a tempo. Abra o Docker Desktop e tente de novo.
  goto :falha
)
goto :espera_docker

:docker_ok
echo Docker OK.
echo.

rem 3. Sobe os conteineres em segundo plano.
echo Subindo banco, API e front-end...
docker compose up -d
if errorlevel 1 (
  echo [ERRO] Falha ao subir os conteineres. Veja a mensagem acima.
  goto :falha
)

rem 4. Espera API e front-end responderem.
echo.
echo Aguardando a API e o front-end ficarem prontos.
echo (Na primeira vez demora alguns minutos: o Docker baixa as dependencias.)
set /a TENTATIVAS=0
:espera_app
ping -n 4 127.0.0.1 >nul
curl -sf -o nul http://localhost:8080/api/health >nul 2>&1
if errorlevel 1 goto :ainda_nao
curl -s -o nul http://localhost:5173 >nul 2>&1
if errorlevel 1 goto :ainda_nao
goto :pronto
:ainda_nao
set /a TENTATIVAS+=1
<nul set /p "=."
if %TENTATIVAS% geq 200 (
  echo.
  echo [ERRO] O sistema nao respondeu em 10 minutos. Veja os logs com:
  echo        docker compose logs
  goto :falha
)
goto :espera_app

:pronto
echo.
echo.
echo Pronto! Abrindo http://localhost:5173
start "" http://localhost:5173
echo.
echo - Para parar:      parar.cmd  (ou "docker compose down")
echo - Para ver os logs: docker compose logs -f
echo.
ping -n 11 127.0.0.1 >nul
exit /b 0

:falha
echo.
pause
exit /b 1
