#!/usr/bin/env bash
# Run after test.sh with the two test originals and the optional Python DNG dependencies.
cd "$(dirname "$0")/.."
source scripts/env.sh
unset ROLL67_ARCHIVE ROLL67_KEEP_ARW ROLL67_DNG
src=${1:?supply absolute path to the fixtures}
work=$(mktemp -d "$out/import.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
cp "$src"/{783,979}.ARW "$work/"
java -Djava.awt.headless=true -cp "$out/test" Fixture make "$work"
java -Xmx24m -Djava.library.path="$out/host" -cp "$out/test" dev.roll67.ArwChecks "$work"
for mode in RAW PAIR; do
    card="$work/$mode-import"
    ln "$work/979.ARW" "$card/DCIM/100MSDCF/DSC00001.ARW"
    if [[ $mode == PAIR ]]; then
        ln "$work/large.jpg" "$card/DCIM/100MSDCF/DSC00001.JPG"
    fi
    scripts/import.sh "$card" "$work/Result"
    scripts/import.sh "$card" "$work/Result" | grep '0 saved, .* identical, 0 failed'
    diff -r -x "*.SRC" -x ".*.verified" "$work/$mode-camera/ROLL67/R0000001" "$work/Result/R0000001"
done
cp "$work/large.jpg" "$work/PAIR-import/DCIM/100MSDCF/DSC99999.JPG"
ROLL67_ARCHIVE=1 scripts/import.sh "$work/PAIR-import" "$work/Archive"
backup="$work/Archive/Originals/R0000001"
cmp "$work/979.ARW" "$backup/F01-DSC00001.ARW"
cmp "$work/large.jpg" "$backup/F01-DSC00001.JPG"
test "$(find "$backup" -type f | wc -l)" = 4
ROLL67_ARCHIVE=1 scripts/import.sh "$work/PAIR-import" "$work/Archive" | grep '0 saved, 5 identical, 0 failed'
printf damaged > "$work/Archive/R0000001/F01.ARW"
if ROLL67_ARCHIVE=1 scripts/import.sh "$work/PAIR-import" "$work/Archive"; then exit 1; fi
grep -qx damaged "$work/Archive/R0000001/F01.ARW"
# Archived, local DNG-only and retained ARW policies. Existing outputs remain untouched.
for mode in camera import; do
    card="$work/PAIR-$mode"
    out="$work/DNG only $mode"
    roll="$out/R0000001"
    if [[ $mode == camera ]]; then
        ln "$work/979.ARW" "$card/DCIM/100MSDCF/DSC00001.ARW"
        ln "$work/large.jpg" "$card/DCIM/100MSDCF/DSC00001.JPG"
    fi
    env ROLL67_DNG=1 ROLL67_KEEP_ARW=0 scripts/import.sh "$card" "$out"
    test -s "$roll/F01.JPG" && test -s "$roll/F01.DNG" || exit 1
    test ! -e "$roll/F01.ARW"
    test ! -e "$out/Originals"
    # No converter available on the second pass. A cache miss would fail the import.
    env ROLL67_DNG=1 ROLL67_KEEP_ARW=0 ROLL67_PYTHON=/missing scripts/import.sh "$card" "$out" |
        grep '0 saved, 2 identical, 0 failed'
    env ROLL67_ARCHIVE=1 ROLL67_DNG=1 ROLL67_KEEP_ARW=1 scripts/import.sh "$card" "$out"
    cmp "$roll/F01.ARW" "$work/Result/R0000001/F01.ARW"
    cmp "$out/Originals/R0000001/F01-DSC00001.ARW" "$work/979.ARW"
    env ROLL67_DNG=1 ROLL67_KEEP_ARW=0 scripts/import.sh "$card" "$out"
    cmp "$roll/F01.ARW" "$work/Result/R0000001/F01.ARW"
done
cmp "$work/DNG only camera/R0000001/F01.DNG" "$work/DNG only import/R0000001/F01.DNG"
# Never silently drop RAW, including an invalid choice from an older configuration.
env ROLL67_DNG=0 ROLL67_KEEP_ARW=0 scripts/import.sh "$work/RAW-import" "$work/Fallback"
cmp "$work/Fallback/R0000001/F01.ARW" "$work/Result/R0000001/F01.ARW"
test ! -e "$work/Fallback/R0000001/F01.DNG"
printf damaged > "$work/DNG only import/R0000001/F01.DNG"
if env ROLL67_DNG=1 ROLL67_KEEP_ARW=0 scripts/import.sh "$work/PAIR-import" "$work/DNG only import"; then exit 1; fi
grep -qx damaged "$work/DNG only import/R0000001/F01.DNG"
if env ROLL67_DNG=1 ROLL67_KEEP_ARW=0 ROLL67_PYTHON=/missing scripts/import.sh "$work/RAW-import" "$work/Broken"; then exit 1; fi
test -z "$(find "$work/Broken" -type f -print -quit)"
test -z "$(find "$work" -name '.roll67-*' -print -quit)"
echo "PASS configurable storage, DNG verification, cache and failure cleanup"
scripts/import.sh "$work/card783" "$work/Legacy"
python3 scripts/dng.py "$work/Legacy"
python3 scripts/dng.py "$work/Result"
python3 - "$work" <<'PY'
from pathlib import Path
import sys
import rawpy
import numpy as np
work = Path(sys.argv[1])
for n, folder in [(783, "Legacy"), (979, "Result")]:
    with rawpy.imread(str(work / f"{n}.ARW")) as original:
        with rawpy.imread(str(work / folder / "R0000001/F01.DNG")) as output:
            assert np.array_equal(original.raw_image[92:3932, 768:5248], output.raw_image)
            assert original.white_level == output.white_level
            assert original.black_level_per_channel == output.black_level_per_channel
            print("PASS DNG", n)
PY
echo conflict > "$work/Result/R0000001/F01.JPG"
if scripts/import.sh "$work/PAIR-import" "$work/Result" 2>&1; then exit 1; fi
grep -qx conflict "$work/Result/R0000001/F01.JPG"
echo "PASS import and overwrite protection"
python3 tests/orientation.py "$work"
