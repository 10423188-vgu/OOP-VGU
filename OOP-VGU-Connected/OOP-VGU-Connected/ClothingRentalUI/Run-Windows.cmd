@echo off
setlocal
cd /d "%~dp0" || exit /b 1

where java >nul 2>nul
if errorlevel 1 (
  echo Install JDK 17 or later, add Java to PATH, then open this file again.
  pause
  exit /b 1
)

where javac >nul 2>nul
if not errorlevel 1 (
  if not exist "out" mkdir "out"
  echo Compiling ClothingRentalUI...
  powershell -NoProfile -Command "$src = (Get-ChildItem -Path 'src\main\java' -Recurse -Filter '*.java').FullName; javac --release 17 -encoding UTF-8 -cp 'lib\gson-2.15.0.jar' -d 'out' $src"
  if errorlevel 1 (
    echo Compilation failed. Check JDK 17+ installation.
    pause
    exit /b 1
  )
  java -cp "out;lib\gson-2.15.0.jar" rental.Main
  if errorlevel 1 pause
  exit /b 0
)

if exist "target\ClothingRentalUI.jar" (
  java -cp "target\ClothingRentalUI.jar;lib\gson-2.15.0.jar" rental.Main
  if errorlevel 1 pause
  exit /b 0
)

echo JDK compiler (javac) not found. Install JDK 17+ or build with Maven first.
pause
exit /b 1
