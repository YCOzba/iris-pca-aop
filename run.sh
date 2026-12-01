#!/usr/bin/env sh
# Iris PCA + AOP: derler ve çalıştırır (Linux/macOS). Örnek: ./run.sh --demo-errors
set -e
cd "$(dirname "$0")"
rm -rf build/classes
javac --release 17 -encoding UTF-8 -parameters -d build/classes -sourcepath src/main/java \
    src/main/java/com/irispca/Main.java src/main/java/com/irispca/Benchmark.java
java -cp build/classes com.irispca.Main "$@"
