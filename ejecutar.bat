@echo off
chcp 65001 >nul
title StreamFlix - Sistema de recomendacion
cd /d "%~dp0"
echo.
echo  StreamFlix - Sistema de recomendacion de peliculas (Java)
echo  ---------------------------------------------------------
where javac >nul 2>nul
if %errorlevel%==0 (
  echo  Compilando el codigo fuente...
  if exist bin rmdir /s /q bin
  dir /s /b src\*.java > fuentes.txt
  javac -encoding UTF-8 -d bin @fuentes.txt
  del fuentes.txt
  if errorlevel 1 ( echo  Error al compilar. & pause & exit /b 1 )
  set CP=bin
) else (
  echo  No se encontro javac. Se usa el archivo streamflix.jar ya compilado.
  set CP=streamflix.jar
)
echo  Ejecutando el proceso completo (tarda cerca de 1 minuto)...
echo.
java -Dfile.encoding=UTF-8 -cp %CP% streamflix.Main %*
if errorlevel 1 ( echo  El programa termino con error. & pause & exit /b 1 )
echo.
echo  Listo. Resultados en la carpeta resultados\.
echo  Para ver la pagina con los calculos de Java, ejecute iniciar_servidor.bat
pause
