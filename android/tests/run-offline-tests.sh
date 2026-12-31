#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=build/offline-tests
mkdir -p "$out/core" "$out/vision" "$out/tests"
javac --release 17 -d "$out/core" core/src/main/java/com/vehicortex/inspector/*.java core/src/main/java/com/vehicortex/vehicle/*.java
javac --release 17 -d "$out/vision" vision/src/main/java/com/vehicortex/inspector/*.java
javac --release 17 -cp "$out/core:$out/vision" -d "$out/tests" tests/OfflineCoreTest.java
java -cp "$out/core:$out/vision:$out/tests" com.vehicortex.inspector.OfflineCoreTest
