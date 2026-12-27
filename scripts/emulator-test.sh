#!/usr/bin/env bash
# Use only a disposable ARM API 10 emulator. Requires build.sh and test.sh first.
cd "$(dirname "$0")/.."
source scripts/env.sh
serial=${1:?pass emulator-NNNN}
[[ $serial =~ ^emulator-[0-9]+$ ]] || exit 2
adb_cmd=(adb -P "${ANDROID_ADB_SERVER_PORT:-5037}" -s "$serial")
work=$(mktemp -d "$out/emu.XXXXXXXX")
remote=/sdcard/$(basename "$work")
trap 'rm -rf "$work"' EXIT
"${adb_cmd[@]}" install -r "$out/Jitto-Camera-0.5.3.apk"
"${adb_cmd[@]}" shell am start -n dev.roll67/.MainActivity
pkg=$("${adb_cmd[@]}" shell pm path dev.roll67 | tr -d '\r' | sed 's/^package://')
test -n "$pkg"
java -Djava.awt.headless=true -cp "$out/test" Fixture make "$work"
"$bt/d8" --min-api 10 --lib "$platform" --classpath "$out/classes" --output "$work/checks.zip" "$out/test/dev/roll67/"Checks*.class
"${adb_cmd[@]}" shell mkdir "$remote"
"${adb_cmd[@]}" push "$work/large.jpg" "$work/small.jpg" "$remote/"
"${adb_cmd[@]}" push "$work/checks.zip" /data/local/tmp/roll67-checks.zip
"${adb_cmd[@]}" shell "dalvikvm -Xmx24m -Djava.library.path=/data/data/dev.roll67/lib -cp $pkg:/data/local/tmp/roll67-checks.zip dev.roll67.Checks $remote" | tee "$work/result"
grep -q 'PASS .* checks' "$work/result"
for name in LANDSCAPE PORTRAIT SQUARE FILM SENSOR; do
    "${adb_cmd[@]}" pull "$remote/$name.JPG" "$work/"
done
java -Djava.awt.headless=true -cp "$out/test" Fixture verify "$work"
"${adb_cmd[@]}" shell "rm -r $remote"
