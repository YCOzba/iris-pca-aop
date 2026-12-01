#!/usr/bin/env sh
# Iris PCA + AOP: testleri derler ve çalıştırır (Linux/macOS).
set -e
cd "$(dirname "$0")"
rm -rf build
javac --release 17 -encoding UTF-8 -parameters -d build/classes -sourcepath src/main/java \
    src/main/java/com/irispca/Main.java src/main/java/com/irispca/Benchmark.java
javac --release 17 -encoding UTF-8 -parameters -d build/test-classes -cp build/classes \
    -sourcepath src/test/java src/test/java/com/irispca/testing/TestRunner.java
java -cp build/classes:build/test-classes com.irispca.testing.TestRunner
