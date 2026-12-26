#!/bin/bash
set -euo pipefail
python=${1:-"$HOME/.venvs/roll67/bin/python"}
python=$("$python" -c 'import rawpy, tifffile, numpy, sys; print(sys.executable)')
cd "$(dirname "$0")/.."
app="$PWD/build/Roll67 Importer.app"
res="$app/Contents/Resources"
jdk=$(/usr/libexec/java_home -v '17+')
jpeg=$(brew --prefix jpeg-turbo)
rm -rf "$app"
mkdir -p "$res/classes" "$app/Contents/MacOS"
cp desktop/mac/Info.plist "$app/Contents/"
cp desktop/mac/run.sh scripts/dng.py assets/back.png "$res/"
scripts/mac-kernels.sh "$res"
icon=$(mktemp -d "${TMPDIR:-/tmp}/roll67-icon.XXXXXXXX")
trap 'rm -r -- "$icon"' EXIT
mkdir "$icon/Roll67.iconset"
for side in 16 32 128 256 512; do
    png="$icon/Roll67.iconset/icon_${side}x${side}"
    sips -z "$side" "$side" res/drawable/icon.png --out "$png.png" >/dev/null
    sips -z "$((2*side))" "$((2*side))" res/drawable/icon.png --out "$png@2x.png" >/dev/null
done
iconutil -c icns "$icon/Roll67.iconset" -o "$res/Roll67.icns"
printf '%s\n' "$python" > "$res/python-path"
cc -std=c99 -O3 -fPIC -dynamiclib -I"$jdk/include" -I"$jdk/include/darwin" -I"$jpeg/include" \
   native/crop.c "$jpeg/lib/libjpeg.a" -lz -o "$res/libroll67.dylib"
"$jdk/bin/javac" --release 17 -d "$res/classes" core/dev/roll67/*.java desktop/dev/roll67/*.java
xcrun swiftc -O desktop/mac/*.swift -o "$app/Contents/MacOS/Roll67Importer"
codesign -f -s - "$res/libroll67.dylib"
codesign -f -s - "$app"
codesign --verify --deep --strict "$app"
echo "$app"
