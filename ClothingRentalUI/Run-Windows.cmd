@echo off
setlocal
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 (
    echo [ERROR] JDK 17+ is required (javac not found in PATH).
    pause
    exit /b 1
)

if not exist out mkdir out

echo Compiling ClothingRentalUI...
javac -encoding UTF-8 -cp "lib\gson-2.15.0.jar" -d out ^
    src\main\java\rental\model\*.java ^
    src\main\java\rental\controller\*.java ^
    src\main\java\rental\ui\*.java ^
    src\main\java\rental\Main.java

if errorlevel 1 (
    echo [ERROR] Compilation failed.
    pause
    exit /b 1
)

echo Starting ClothingRentalUI (connecting to http://127.0.0.1:8080)...
java -cp "out;lib\gson-2.15.0.jar" rental.Main
if errorlevel 1 pause
