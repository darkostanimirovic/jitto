#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."
destination=${1:?pass an absolute resource directory}
work=$(mktemp -d "${TMPDIR:-/tmp}/roll67-metal.XXXXXXXX")
trap 'rm -r -- "$work"' EXIT
xcrun -sdk macosx metal -fcikernel -c desktop/mac/Darkroom.metal -o "$work/Darkroom.air"
xcrun -sdk macosx metallib -cikernel "$work/Darkroom.air" -o "$destination/Darkroom.metallib"
cp -R desktop/mac/Stocks "$destination/"
