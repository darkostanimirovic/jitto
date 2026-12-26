#!/bin/bash
set -euo pipefail
base=$(cd "$(dirname "$0")" && pwd)
export ROLL67_ARCHIVE=${ROLL67_ARCHIVE:-1}
export ROLL67_KEEP_ARW=${ROLL67_KEEP_ARW:-0}
export ROLL67_DNG=${ROLL67_DNG:-1}
if [[ $ROLL67_DNG == 1 ]]; then
    export ROLL67_PYTHON="$(cat "$base/python-path")" ROLL67_CONVERTER="$base/dng.py"
fi
jdk=$(/usr/libexec/java_home -v '17+')
exec "$jdk/bin/java" --enable-native-access=ALL-UNNAMED -Xmx64m -Djava.library.path="$base" -cp "$base/classes" dev.roll67.Import "$1" "$2"
