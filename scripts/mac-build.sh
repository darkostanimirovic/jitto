#!/bin/bash
set -euo pipefail
python=${1:-"$HOME/.venvs/jitto/bin/python"}
python=$("$python" -c 'import rawpy, tifffile, numpy, sys; print(sys.executable)')
cd "$(dirname "$0")/.."
app="$PWD/build/Jitto Lab.app"
res="$app/Contents/Resources"
jdk=$(/usr/libexec/java_home -v '17+')
jpeg=$(brew --prefix jpeg-turbo)
rm -rf "$app"
mkdir -p "$res/classes" "$app/Contents/MacOS"
cp desktop/mac/Info.plist "$app/Contents/"
cp desktop/mac/run.sh scripts/dng.py assets/back.png "$res/"
scripts/mac-kernels.sh "$res"
art=docs/identity/silver
cp "$art/lab-template-16.png" "$res/LabTemplate.png"
cp "$art/lab-template-32.png" "$res/LabTemplate@2x.png"
icon=$(mktemp -d "${TMPDIR:-/tmp}/jitto-icon.XXXXXXXX")
trap 'rm -r -- "$icon"' EXIT
mkdir "$icon/JittoLab.iconset"
for side in 16 32 128 256 512; do
    png="$icon/JittoLab.iconset/icon_${side}x${side}"
    if [[ $side == 16 ]]; then
        cp "$art/lab-16.png" "$png.png"
    else
        sips -z "$side" "$side" "$art/lab-1024.png" --out "$png.png" >/dev/null
    fi
    sips -z "$((2*side))" "$((2*side))" "$art/lab-1024.png" --out "$png@2x.png" >/dev/null
done
iconutil -c icns "$icon/JittoLab.iconset" -o "$res/JittoLab.icns"
printf '%s\n' "$python" > "$res/python-path"
cc -std=c99 -O3 -fPIC -dynamiclib -I"$jdk/include" -I"$jdk/include/darwin" -I"$jpeg/include" \
   native/crop.c "$jpeg/lib/libjpeg.a" -lz -o "$res/libjitto.dylib"
"$jdk/bin/javac" --release 17 -d "$res/classes" core/dev/jitto/camera/*.java desktop/dev/jitto/camera/*.java
xcrun swiftc -O desktop/mac/*.swift -o "$app/Contents/MacOS/JittoLab"
codesign -f -s - "$res/libjitto.dylib"
codesign -f -s - "$app"
codesign --verify --deep --strict "$app"
echo "$app"
