#!/usr/bin/env bash
# build.sh <core jar of Processing>: makes dist/Automatio.zip and dist/Automatio.txt
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p dist/classes dist/Automatio/library dist/Automatio/src
javac --release 17 -Xlint:all -Werror -cp "$1" -d dist/classes src/automatio/*.java
jar cf dist/Automatio/library/Automatio.jar -C dist/classes .
javadoc -quiet -Xdoclint:all,-missing -cp "$1" -d dist/Automatio/reference src/automatio/*.java
cp -r examples library.properties LICENSE README.md dist/Automatio/
cp -r src/automatio dist/Automatio/src/
cp library.properties dist/Automatio.txt
(cd dist && jar cfM Automatio.zip Automatio)
