#!/usr/bin/env bash
cd "$(dirname "$0")/.."
source scripts/env.sh
scripts/codec.sh host
mkdir -p "$out/test"
javac -d "$out/test" tests/Fixture.java
javac -Xlint:-options -source 7 -target 7 -bootclasspath "$platform" -d "$out/test" $(find core tests/dev -name '*.java')
work=$(mktemp -d "$out/test.XXXXXXXX")
trap 'rm -rf "$work"' EXIT
java -Djava.awt.headless=true -cp "$out/test" Fixture make "$work"
java -Xmx24m -Djava.library.path="$out/host" -cp "$out/test" dev.jitto.camera.Checks "$work"
java -Djava.awt.headless=true -cp "$out/test" Fixture verify "$work"
