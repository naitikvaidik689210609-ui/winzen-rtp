#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mvn -B clean package
JAR=target/WinZenRTP-1.2.0.jar
for f in META-INF/MANIFEST.MF plugin.yml config.yml messages.yml; do
    jar tf "$JAR" | grep -qx "$f" || { echo "Missing in JAR: $f"; exit 1; }
done
echo "OK: $JAR"
