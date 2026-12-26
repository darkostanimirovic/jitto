# Sourced by the other scripts from the repository root.
set -euo pipefail
tools=${ROLL67_TOOLS:-"$PWD/.tools"}
export JAVA_HOME=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
export PATH="$JAVA_HOME/bin:$PATH"
bt="$tools/android-11"
platform="$tools/android-2.3.3_r02-linux/android.jar"
ndk="$tools/android-ndk-r14b"
jpeg="$tools/libjpeg-turbo-3.2.2"
out="$PWD/build"
mkdir -p "$out"
