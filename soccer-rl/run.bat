@echo off
rem Сборка и запуск без Maven в Windows (нужна JDK 17+).
chcp 65001 > nul
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
dir /s /b src\main\java\*.java > sources.txt
javac -encoding UTF-8 -d out @sources.txt
if errorlevel 1 goto :eof
del sources.txt
java -Xmx1g -cp out soccer.Main %*
pause
