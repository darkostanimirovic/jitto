#!/usr/bin/env bash
set -euo pipefail
if [[ $# != 2 ]]; then
    echo "Usage: $0 CARD_OR_ORIGINAL DESTINATION" >&2
    exit 2
fi
repo=$(cd "$(dirname "$0")/.." && pwd)
export ROLL67_PYTHON=${ROLL67_PYTHON:-python3} ROLL67_CONVERTER="$repo/scripts/dng.py"
cache="${XDG_CACHE_HOME:-$HOME/.cache}/roll67"
mkdir -p "$cache"
work=$(mktemp -d "$cache/run.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
case $(uname -s) in
    Darwin)
        jdk=${JAVA_HOME:-$(/usr/libexec/java_home)}
        jpeg=$(brew --prefix jpeg-turbo)
        flags=(-dynamiclib -I"$jdk/include/darwin" -I"$jpeg/include" -L"$jpeg/lib")
        library=libroll67.dylib ;;
    Linux)
        jdk=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
        flags=(-shared -I"$jdk/include/linux")
        library=libroll67.so ;;
    *) echo "Requires macOS or Linux" >&2; exit 2 ;;
esac
cc -std=c99 -O3 -fPIC -I"$jdk/include" "${flags[@]}" "$repo/native/crop.c" -ljpeg -lz -o "$work/$library"
"$jdk/bin/javac" --release 17 -d "$work" "$repo"/core/dev/roll67/*.java "$repo"/desktop/dev/roll67/*.java
"$jdk/bin/java" -Xmx64m -Djava.library.path="$work" -cp "$work" dev.roll67.Import "$1" "$2"
