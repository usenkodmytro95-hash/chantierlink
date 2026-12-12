#!/bin/sh
# Builds both desktop applications. Requires a JDK 21, no third-party libraries.
set -eu
cd "$(dirname "$0")/.."
rm -rf build dist
mkdir -p build dist
javac --release 21 -Xlint:all -d build client/src/chantierlink/*.java
jar --create --file dist/chantierlink-organizer.jar --main-class chantierlink.OrganizerApp -C build .
jar --create --file dist/chantierlink-worker.jar --main-class chantierlink.WorkerApp -C build .
(cd dist && sha256sum *.jar > SHA256SUMS)
