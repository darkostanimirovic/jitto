#!/usr/bin/env bash
# Fast Linux checks with the system JDK and JPEG library. No camera SDK or signing key.
set -euo pipefail
cd "$(dirname "$0")/.."

for script in scripts/*.sh desktop/mac/*.sh; do
    bash -n "$script"
done
scripts/loc.sh

scratch=${TMPDIR:-"${XDG_CACHE_HOME:-$HOME/.cache}/jitto"}
mkdir -p "$scratch"
work=$(mktemp -d "$scratch/jitto-host.XXXXXXXX")
trap 'rm -r -- "$work"' EXIT
export PYTHONPYCACHEPREFIX="$work/pycache"
python3 -m py_compile scripts/*.py tests/*.py

jdk=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
cc -O3 -std=c99 -fPIC -shared -Wall -Wextra -Werror -I"$jdk/include" -I"$jdk/include/linux" \
    native/crop.c -ljpeg -lz -o "$work/libjitto.so"
"$jdk/bin/javac" --release 17 -d "$work" core/dev/jitto/camera/*.java desktop/dev/jitto/camera/*.java \
    tests/dev/jitto/camera/*.java tests/Fixture.java
java_cmd=("$jdk/bin/java" -Djava.awt.headless=true -cp "$work")
"${java_cmd[@]}" Fixture make "$work"
"${java_cmd[@]}" -Xmx24m -Djava.library.path="$work" dev.jitto.camera.Checks "$work"
"${java_cmd[@]}" Fixture verify "$work"
