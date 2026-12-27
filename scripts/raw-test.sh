#!/usr/bin/env bash
# Supply a folder with the two original raw.pixls.us fixtures. Run test.sh first.
cd "$(dirname "$0")/.."
source scripts/env.sh
src=${1:?supply absolute path to the fixtures}
work=$(mktemp -d "$out/raw.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
cp "$src"/{783,979}.ARW "$work/"
(cd "$work" && sha256sum -c - <<'SUMS'
cb4d97c2691762545e6c9f7cbe3f7ecd8fffb7cebe9e8a5add5dd58ab2c86f6a  783.ARW
d96dc154ed8811d52548dab52d32f9e25a654b574ce702325fae47c86e2a624a  979.ARW
SUMS
)
java -Djava.awt.headless=true -cp "$out/test" Fixture make "$work"
java -Xmx24m -Djava.library.path="$out/host" -cp "$out/test" dev.jitto.camera.ArwChecks "$work"
if [[ $# -gt 1 ]]; then
    serial=$2
    [[ $serial =~ ^emulator-[0-9]+$ ]] || exit 2
    dev=(adb -P "${ANDROID_ADB_SERVER_PORT:-5037}" -s "$serial")
    pkg=$("${dev[@]}" shell pm path dev.jitto.camera | tr -d '\r' | sed 's/^package://')
    test -n "$pkg"
    remote=/sdcard/$(basename "$work")
    "$bt/d8" --min-api 10 --lib "$platform" --classpath "$out/classes" --output "$work/checks.zip" "$out/test/dev/jitto/camera/"{ArwChecks,ChecksRecovery}*.class
    "${dev[@]}" shell mkdir "$remote"
    "${dev[@]}" push "$work/large.jpg" "$work"/{783,979}.ARW "$remote/"
    "${dev[@]}" push "$work/checks.zip" /data/local/tmp/jitto-raw.zip
    "${dev[@]}" shell "dalvikvm -Xmx24m -Djava.library.path=/data/data/dev.jitto.camera/lib -cp $pkg:/data/local/tmp/jitto-raw.zip dev.jitto.camera.ArwChecks $remote" | tee "$work/result"
    test "$(grep -c 'PASS RAW' "$work/result")" = 2
    for n in 783 979; do
        "${dev[@]}" pull "$remote/card$n/JITTO/R0000001/F01.ARW" "$work/device.ARW"
        cmp "$work/device.ARW" "$work/card$n/JITTO/R0000001/F01.ARW"
    done
    "${dev[@]}" shell "rm -r $remote"
fi
