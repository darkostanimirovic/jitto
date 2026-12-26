#!/usr/bin/env bash
# Run after test.sh with the two test originals and the optional Python DNG dependencies.
cd "$(dirname "$0")/.."
source scripts/env.sh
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
    diff -r -x "*.SRC" "$work/$mode-camera/ROLL67/R0000001" "$work/Result/R0000001"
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
