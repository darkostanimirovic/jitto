#!/usr/bin/env bash
cd "$(dirname "$0")/.."
source scripts/env.sh
serial=${1:?disposable emulator serial}
[[ $serial =~ ^emulator-[0-9]+$ ]] || exit 2
adb_cmd=(adb -P "${ANDROID_ADB_SERVER_PORT:-5037}" -s "$serial")
keys=${JITTO_KEYS:-"$HOME/.local/share/jitto"}
t="$out/panel"
mkdir -p "$t/classes"
javac -Xlint:-options -source 7 -target 7 -bootclasspath "$platform" -classpath "$out/classes" \
    -d "$t/classes" tests/android/*.java
"$bt/d8" --min-api 10 --lib "$platform" --classpath "$out/classes" --output "$t" $(find "$t/classes" -name '*.class')
"$bt/aapt" package -f -M tests/android/AndroidManifest.xml -I "$platform" -F "$t/test.apk"
(cd "$t" && zip -q test.apk classes.dex)
"$bt/apksigner" sign --ks "$keys/camera.p12" --ks-pass "file:$keys/pass" "$t/test.apk"
"${adb_cmd[@]}" install -r "$t/test.apk"
"${adb_cmd[@]}" push tests/android/finder-scene.png /sdcard/finder-scene.png
"${adb_cmd[@]}" shell am instrument -w dev.jitto.camera.test/dev.jitto.camera.PanelCheck | tee "$t/log"
grep -q 'status=PASS' "$t/log"
for name in finder-wind finder-rest settings advanced empty unmatched confirm plain thirds thirds-meter hidden finder-thirds start wind last ready cooldown saving process wound FILM grid finder-clear finder-grid loupe timer timer-running timer-finder; do
    "${adb_cmd[@]}" pull "/sdcard/$name.png" "$t/"
done
