#!/bin/bash
set -euo pipefail
base=$(cd "$(dirname "$0")" && pwd)
export JITTO_ARCHIVE=${JITTO_ARCHIVE:-1}
export JITTO_KEEP_ARW=${JITTO_KEEP_ARW:-0}
export JITTO_DNG=${JITTO_DNG:-1}
if [[ $JITTO_DNG == 1 ]]; then
    export JITTO_PYTHON="$(cat "$base/python-path")" JITTO_CONVERTER="$base/dng.py"
fi
jdk=$(/usr/libexec/java_home -v '17+')
exec "$jdk/bin/java" --enable-native-access=ALL-UNNAMED -Xmx64m -Djava.library.path="$base" -cp "$base/classes" dev.jitto.camera.Import "$1" "$2"
