#!/bin/sh
# Runs the tests of the drawer's pure-Java parts (no Android classes) on this PC. Run by the build.
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
ROOT=$HERE/../..
SRC=$ROOT/app/src/com/gen5w/drawer
OUT=$HERE/out
rm -rf "$OUT"
mkdir -p "$OUT"
javac --release 8 -encoding UTF-8 -Xlint:-options -d "$OUT" \
    "$SRC/Letter.java" "$SRC/Ini.java" "$SRC/Prefs.java" "$SRC/Entry.java" "$SRC/Nemesis.java" "$SRC/HmgApi.java" "$SRC/Dedupe.java" "$SRC/CarScreens.java" "$SRC/Json.java" "$SRC/CameraRule.java" "$SRC/CrashGuard.java" \
    "$HERE/com/gen5w/drawer/PureTest.java"
java -cp "$OUT" com.gen5w.drawer.PureTest
rm -rf "$OUT"
