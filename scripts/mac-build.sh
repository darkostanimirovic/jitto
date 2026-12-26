#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
python=${1:-"$HOME/.venvs/roll67/bin/python"}
"$python" -c 'import rawpy, tifffile, numpy'
app="$PWD/build/Roll67 Importer.app"
res="$app/Contents/Resources"
jdk=$(/usr/libexec/java_home -v '17+')
jpeg=$(brew --prefix jpeg-turbo)
rm -rf "$app"
mkdir -p "$res/classes" "$app/Contents/MacOS"
cp desktop/mac/Info.plist "$app/Contents/"
cp desktop/mac/run.sh scripts/dng.py "$res/"
printf '%s\n' "$python" > "$res/python-path"
cc -std=c99 -O3 -fPIC -dynamiclib -I"$jdk/include" -I"$jdk/include/darwin" -I"$jpeg/include" \
   native/crop.c "$jpeg/lib/libjpeg.a" -lz -o "$res/libroll67.dylib"
"$jdk/bin/javac" --release 17 -d "$res/classes" core/dev/roll67/*.java desktop/dev/roll67/*.java
xcrun swiftc -O desktop/mac/main.swift -o "$app/Contents/MacOS/Roll67Importer"
codesign -f -s - "$res/libroll67.dylib"
codesign -f -s - "$app"
codesign --verify --deep --strict "$app"
echo "$app"
