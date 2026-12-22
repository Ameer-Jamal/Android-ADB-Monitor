#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
mkdir -p build/test
javac -d build/test app/src/main/java/dev/ameer/debugmonitor/Sockets.java tests/SocketsTest.java
java -ea -cp build/test dev.ameer.debugmonitor.SocketsTest
