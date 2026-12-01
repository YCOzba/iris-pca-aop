@echo off
REM Iris PCA + AOP: derler ve calistirir (Windows).
REM Ornek: run.bat --demo-errors   |   run.bat --components 2   |   run.bat --help
cd /d "%~dp0"
chcp 65001 >nul
if exist build\classes rmdir /s /q build\classes
javac --release 17 -encoding UTF-8 -parameters -d build\classes -sourcepath src\main\java src\main\java\com\irispca\Main.java src\main\java\com\irispca\Benchmark.java
if errorlevel 1 exit /b 1
java -Dstdout.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -cp build\classes com.irispca.Main %*
