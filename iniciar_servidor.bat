@echo off
chcp 65001 >nul
title StreamFlix - Servidor web
cd /d "%~dp0"
set CP=bin
if not exist bin\streamflix\servidor\ServidorWeb.class set CP=streamflix.jar
echo  Iniciando el servidor Java en http://localhost:8080 ...
start "" "http://localhost:8080"
java -Dfile.encoding=UTF-8 -cp %CP% streamflix.servidor.ServidorWeb 8080
pause
