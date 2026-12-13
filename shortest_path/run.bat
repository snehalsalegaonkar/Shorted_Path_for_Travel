@echo off
cd /d "%~dp0backend"
if not exist out mkdir out
javac -d out src\dsa\*.java src\MainServer.java
if errorlevel 1 (
    echo Compilation failed. Make sure Java JDK is installed.
    pause
    exit /b 1
)
java -cp out MainServer
pause
