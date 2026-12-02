#!/bin/bash
# Compile-check the port with javac -encoding UTF-8 --release 8. Usage: tools/check.sh [filter-regex]
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
CP=/opt/gradle-8.14.3/lib/gson-2.10.jar
javac -encoding UTF-8 --release 8 -proc:none -nowarn -Xmaxerrs 100000 -XDrawDiagnostics \
  -cp "$CP" -d "$OUT" $(find src/main/java stubs -name '*.java') 2>&1
