#!/usr/bin/env bash
cd "$(dirname "$0")/.."
source scripts/env.sh
rm -rf "$out"/{stubs,classes,package}
mkdir -p "$out"/{stubs,classes,package}
scripts/codec.sh arm
flags=(-Xlint:-options -source 7 -target 7 -bootclasspath "$platform")
javac "${flags[@]}" -d "$out/stubs" $(find stubs -name '*.java' | sort)
javac "${flags[@]}" -classpath "$out/stubs" -d "$out/classes" $(find core app -name '*.java' | sort)
"$bt/d8" --release --min-api 10 --lib "$platform" --classpath "$out/stubs" \
    --output "$out/package" $(find "$out/classes" -name '*.class' | sort)
"$bt/aapt" package -f -M AndroidManifest.xml -I "$platform" -S res -A assets -F "$out/app.zip"
(cd "$out/package" && zip -q -r "$out/app.zip" classes.dex lib)
"$bt/zipalign" -f 4 "$out/app.zip" "$out/aligned.apk"
keys=${JITTO_KEYS:-"$HOME/.local/share/jitto"}
(
    umask 077
    mkdir -p "$keys"
    if [[ ! -e "$keys/camera.p12" ]]; then
        openssl rand -hex 32 > "$keys/pass"
        keytool -genkeypair -keystore "$keys/camera.p12" -storetype PKCS12 -alias jitto \
            -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Jitto" -storepass:file "$keys/pass"
    fi
)
apk="$out/Jitto-Camera-0.6.2.apk"
cmp docs/identity/silver/camera-96.png res/drawable/icon.png
"$bt/apksigner" sign --ks "$keys/camera.p12" --ks-pass "file:$keys/pass" --min-sdk-version 10 \
    --v1-signing-enabled true --v2-signing-enabled false --v3-signing-enabled false \
    --v4-signing-enabled false --out "$apk" "$out/aligned.apk"
"$bt/apksigner" verify --verbose --min-sdk-version 10 "$apk"
"$bt/zipalign" -c 4 "$apk"
"$bt/aapt" dump badging "$apk" | grep -E '^(package|sdkVersion|targetSdkVersion|launchable-activity|native-code)'
"$bt/aapt" dump badging "$apk" | grep -q "launchable-activity:.*label='Jitto Camera 0.6.2'.*icon='res/drawable/icon.png'"
test "$(head -c 7 "$out/package/classes.dex" | tail -c 3)" = 035
(cd "$out" && sha256sum Jitto-Camera-0.6.2.apk | tee SHA256SUMS)
