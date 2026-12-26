#!/bin/bash
# Exercise the actual SwiftUI hierarchy in offscreen windows on a logged-in Mac.
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d "${TMPDIR:-/tmp}/roll67-mac.XXXXXXXX")
trap 'rm -r -- "$work"' EXIT
album="$work/library/R0000001"
mkdir -p "$album"
cp assets/back.png "$work/back.png"
cp docs/identity/silver/lab-template-16.png "$work/LabTemplate.png"
cp docs/identity/silver/lab-template-32.png "$work/LabTemplate@2x.png"
scripts/mac-kernels.sh "$work"
sips -s format jpeg assets/back.png --out "$album/F01.JPG" >/dev/null
cp "$album/F01.JPG" "$album/F02.JPG"
ln -s F02.JPG "$album/F03.JPG"
xcrun swiftc -D SNAPSHOT desktop/mac/*.swift tests/mac/*.swift -o "$work/screens"
"$work/screens" "$work/library" "$work/screenshots"
test -s "$work/screenshots/develop.png"
