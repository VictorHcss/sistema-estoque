@echo off
rem Para todos os conteineres do sistema. Os dados do banco sao mantidos.
cd /d "%~dp0"
echo Parando o sistema de estoque...
docker compose down
echo.
echo Sistema parado. Os dados do banco foram mantidos.
ping -n 6 127.0.0.1 >nul
