#!/bin/bash
set -euo pipefail
base=$(cd "$(dirname "$0")" && pwd)
export ROLL67_ARCHIVE=1
jdk=$(/usr/libexec/java_home -v '17+')
"$jdk/bin/java" --enable-native-access=ALL-UNNAMED -Xmx96m -Djava.library.path="$base" -cp "$base/classes" dev.roll67.Import "$1" "$2"
"$(cat "$base/python-path")" "$base/dng.py" "$2" --missing
