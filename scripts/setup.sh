#!/usr/bin/env bash
cd "$(dirname "$0")/.."
source scripts/env.sh
mkdir -p "$tools"
cd "$tools"
fetch() {
    local name=$1 url=$2 hash=$3
    if [[ ! -f $name ]]; then
        curl -fLsS --retry 3 "$url" -o "$name.part"
        mv "$name.part" "$name"
    fi
    echo "$hash  $name" | sha256sum -c -
}
google=https://dl.google.com/android/repository
fetch android.zip "$google/android-2.3.3_r02-linux.zip" 54bdb0f1ca06ba5747061ddeea20f431af72c448334fd4d3d7f84ea2ccd29fea
fetch tools.zip "$google/build-tools_r30.0.3-linux.zip" 24593500aa95d2f99fb4f10658aae7e65cb519be6cd33fa164f15f27f3c4a2d6
fetch ndk14.zip "$google/android-ndk-r14b-linux-x86_64.zip" 0ecc2017802924cf81fffc0f51d342e3e69de6343da892ac9fa1cd79bc106024
fetch jpeg.tar.gz https://github.com/libjpeg-turbo/libjpeg-turbo/releases/download/3.2.2/libjpeg-turbo-3.2.2.tar.gz 6d47c2b56790451c118a7a5d6a905c7a0f0ca51ba7adeaf5321f576d95ed385a
unzip -qo android.zip
unzip -qo tools.zip
unzip -qo ndk14.zip 'android-ndk-r14b/toolchains/arm-linux-androideabi-4.9/prebuilt/linux-x86_64/*' \
    'android-ndk-r14b/platforms/android-9/arch-arm/*' 'android-ndk-r14b/source.properties'
tar -xzf jpeg.tar.gz
