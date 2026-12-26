#!/usr/bin/env bash
cd "$(dirname "$0")/.."
source scripts/env.sh
target=${1:?host or arm}
work="$out/jpeg-$target"
compiler=gcc
flags="-fPIC -ffunction-sections -fdata-sections -O3"
extra=()
case "$target" in
    arm)
        compiler="$ndk/toolchains/arm-linux-androideabi-4.9/prebuilt/linux-x86_64/bin/arm-linux-androideabi-gcc"
        flags+=" --sysroot=$ndk/platforms/android-9/arch-arm -march=armv7-a -mfloat-abi=softfp -mfpu=vfpv3-d16 -marm -DSIZE_MAX=__SIZE_MAX__"
        extra=(-DCMAKE_SYSTEM_NAME=Linux -DCMAKE_SYSTEM_PROCESSOR=arm)
        lib="$out/package/lib/armeabi-v7a"
        ;;
    host)
        flags+=" -I$JAVA_HOME/include -I$JAVA_HOME/include/linux"
        lib="$out/host"
        ;;
    *) exit 2 ;;
esac
mkdir -p "$lib"
cmake -S "$jpeg" -B "$work" "${extra[@]}" -DCMAKE_C_COMPILER="$compiler" \
    -DCMAKE_C_FLAGS="$flags" -DCMAKE_BUILD_TYPE=Release \
    -DWITH_SIMD=OFF -DWITH_TURBOJPEG=OFF -DWITH_TOOLS=OFF -DENABLE_SHARED=OFF \
    -DENABLE_STATIC=ON -DWITH_ARITH_ENC=OFF -DWITH_ARITH_DEC=OFF \
    > "$out/configure-$target.log"
cmake --build "$work" --target jpeg-static -j4 > "$out/compile-$target.log"
# shellcheck disable=SC2086
"$compiler" $flags -I"$work" -I"$jpeg/src" -std=c99 -Wall -Wextra -Werror \
    -shared -fvisibility=hidden -Wl,-z,defs,--gc-sections,--exclude-libs,ALL,-soname,libroll67.so \
    native/crop.c "$work/libjpeg.a" -lm -lz -o "$lib/libroll67.so"
