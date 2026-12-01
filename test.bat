@echo off
REM Iris PCA + AOP: testleri derler ve calistirir (Windows).
cd /d "%~dp0"
chcp 65001 >nul
if exist build rmdir /s /q build
javac --release 17 -encoding UTF-8 -parameters -d build\classes -sourcepath src\main\java src\main\java\com\irispca\Main.java src\main\java\com\irispca\Benchmark.java
if errorlevel 1 exit /b 1
javac --release 17 -encoding UTF-8 -parameters -d build\test-classes -cp build\classes -sourcepath src\test\java src\test\java\com\irispca\testing\TestRunner.java
if errorlevel 1 exit /b 1
java -Dstdout.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -cp build\classes;build\test-classes com.irispca.testing.TestRunner
