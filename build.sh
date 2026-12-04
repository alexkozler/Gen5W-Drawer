#!/bin/sh
# Builds Shortcut Drawer: one app (APK), and from it
#   gen5w-drawer-<v>.zip               the NEMESIS package (NEMESIS 1.16.8 and later, before 1.17; the Package Store's file)
#   gen5w-drawer-stick-<v>.zip         a NEMESIS install stick (that package plus the stick's NEMESIS.data and README)
#   gen5w-drawer-hmgapi-<v>.zip        the HMG-API mod (signed with the author key; HMG-API 1.1.0 and later)
#   gen5w-drawer-hmgapi-stick-<v>.zip  a stick for HMG-API (HMGAPI/updates/ with the mod, and the README)
# Toolchain (as EQ Engine): javac (API 16 stubs, Java 8 bytecode), d8, aapt2 linked against the car's
# own framework-res.apk, Google's apksig (v1 signature, like every app on this unit). No NDK.
# Runs on Linux (Ubuntu 24.04, OpenJDK 21, python3 with Pillow, zip, dash, mksh), WSL or Docker:
#   docker run --rm -v "<repo>:/src" -w /src eqengine-build sh build.sh
set -e
HERE=$(cd "$(dirname "$0")" && pwd)
# Build tools (devtools/, not in git) and files copied from the car (car-files/, not in git: the
# factory's, never published), with the car's camera signal names (car-files/camera-signals.txt, never
# published either). Both can be moved with DRW_TOOLS and DRW_CAR.
T=${DRW_TOOLS:-$HERE/devtools}
CAR=${DRW_CAR:-$HERE/car-files}
ANDROID_JAR=$T/android-4.1.1.4.jar
FRAMEWORK_RES=$CAR/framework-res.apk
JDK_HOME=$(dirname "$(dirname "$(readlink -f "$(which javac)")")")
D8="java -cp $T/r8-8.13.25.jar com.android.tools.r8.D8"
AAPT2=$T/aapt2/aapt2
KEYS=${DRW_KEYS:-$HERE/keys}
for f in "$ANDROID_JAR" "$FRAMEWORK_RES" "$CAR/camera-signals.txt" "$AAPT2" "$T/r8-8.13.25.jar" "$T/apksig-8.13.2.jar"; do
    [ -f "$f" ] || { echo "missing $f (see README.md, Building from source)"; exit 1; }
done

# The version, from the package. Every other place that carries it must say the same, or the build
# stops before it deletes anything.
VER=$(sed -n 's/^package-version=//p' "$HERE/pkg/NEMESIS.data")
[ -n "$VER" ] || { echo "no package-version in pkg/NEMESIS.data"; exit 1; }
for chk in \
    "app/src/com/gen5w/drawer/Version.java:static final String NAME = \"$VER\";" \
    "app/AndroidManifest.xml:android:versionName=\"$VER\"" \
    "hmgapi/mod.json:\"version\": \"$VER\"" \
    "stick/README-DRAWER.txt:Shortcut Drawer $VER" \
    "pkg/scripts/post.sh:installed Shortcut Drawer $VER"; do
    f=${chk%%:*}
    want=${chk#*:}
    grep -qF "$want" "$HERE/$f" || { echo "version mismatch: $f does not have '$want' (pkg/NEMESIS.data says $VER)"; exit 1; }
done

# Reproducible zips: one fixed time for every file (SOURCE_DATE_EPOCH, else 2020-01-01 UTC), modes set
# here (a Windows checkout shows every file as 777), a sorted order. The same source gives the same bytes.
EPOCH=${SOURCE_DATE_EPOCH:-1577836800}
export TZ=UTC LC_ALL=C
stamp() { find "$@" -exec touch -h -d "@$EPOCH" {} + ; }

echo "== checks"
python3 "$HERE/tests/meta/check_meta.py" "$HERE/pkg/NEMESIS.data"
python3 "$HERE/tests/lang/check_lang.py" "$HERE"
sh "$HERE/tests/java/run.sh"
for s in dash bash mksh; do
    if command -v $s >/dev/null; then bash "$HERE/tests/scripts/run.sh" $s; else echo "($s not installed: scripts not tested with it)"; fi
done

B=$HERE/build
rm -rf "$B"
mkdir -p "$B/classes" "$B/dex" "$B/res" "$B/tool" "$B/icons"

# the icons: the committed favicon and launcher icons must be what tools/icon/make_favicon.py draws
# (after changing it, run it with pkg/favicon.png --app app/res, in this build's container); HMG-API's
# tiles are drawn here for the mod
python3 "$HERE/tools/icon/make_favicon.py" "$B/icons/favicon.png" --app "$B/icons/res" --hmgapi "$B/icons/hmgapi"
for f in pkg/favicon.png:favicon.png app/res/drawable-mdpi/ic_launcher.png:res/drawable-mdpi/ic_launcher.png \
         app/res/drawable-hdpi/ic_launcher.png:res/drawable-hdpi/ic_launcher.png \
         app/res/drawable-xhdpi/ic_launcher.png:res/drawable-xhdpi/ic_launcher.png; do
    cmp -s "$HERE/${f%%:*}" "$B/icons/${f#*:}" || { echo "${f%%:*} is not what tools/icon/make_favicon.py draws: run it again (see build.sh)"; exit 1; }
done

echo "== app"
$AAPT2 compile --dir "$HERE/app/res" -o "$B/res/res.zip"
$AAPT2 link -I "$FRAMEWORK_RES" --manifest "$HERE/app/AndroidManifest.xml" \
    --min-sdk-version 19 --target-sdk-version 19 --no-auto-version --java "$B/gen" -o "$B/res.apk" "$B/res/res.zip"
python3 "$HERE/tools/carsignals/make_signals.py" "$CAR/camera-signals.txt" "$B/gen/com/gen5w/drawer/CarSignals.java" "$HERE"
javac --release 8 -encoding UTF-8 -Xlint:-options -cp "$ANDROID_JAR" -d "$B/classes" \
    $(find "$HERE/app/src" "$B/gen" -name '*.java' | sort)
$D8 --min-api 19 --release --lib "$ANDROID_JAR" --lib "$JDK_HOME" --output "$B/dex" $(find "$B/classes" -name '*.class' | sort)
cp "$B/res.apk" "$B/unsigned.apk"
stamp "$B/dex"
(cd "$B/dex" && zip -q -X "$B/unsigned.apk" classes.dex)

# The keys: the app's (updates install over the app only with the same key) and the HMG-API author
# key (HMG-API updates a mod only when the same key signed it). Neither is ever committed; both must
# be backed up. A missing key stops the build; DRW_NEW_KEY=1 makes new ones (first build only).
if [ ! -f "$KEYS/drawer.keystore" ] || [ ! -f "$KEYS/hmgapi-author.key" ]; then
    if [ "${DRW_NEW_KEY:-}" != 1 ]; then
        echo "keys/drawer.keystore or keys/hmgapi-author.key is missing. Restore them (README.md, Building from source); DRW_NEW_KEY=1 makes new ones." >&2
        exit 1
    fi
fi
mkdir -p "$KEYS"
javac --release 8 -Xlint:-options -cp "$T/apksig-8.13.2.jar" -d "$B/tool" "$HERE/tools/apktool/ApkTool.java" "$HERE/tools/modsign/ModSign.java"
if [ ! -f "$KEYS/drawer.keystore" ]; then
    keytool -genkeypair -keystore "$KEYS/drawer.keystore" -storetype JKS -alias drawer -keyalg RSA -keysize 2048 \
        -validity 10000 -storepass drawer -keypass drawer -dname 'CN=Shortcut Drawer,O=Gen5W Drawer,C=US' 2>/dev/null
    echo "made keys/drawer.keystore: back it up"
fi
if [ ! -f "$KEYS/hmgapi-author.key" ]; then
    java -cp "$B/tool" ModSign keygen "$KEYS/hmgapi-author.key"
fi
java -cp "$T/apksig-8.13.2.jar:$B/tool" ApkTool sign "$B/unsigned.apk" "$B/Drawer.apk" "$KEYS/drawer.keystore" drawer drawer 9
java -cp "$T/apksig-8.13.2.jar:$B/tool" ApkTool verify "$B/Drawer.apk" 19

# the favicon: NEMESIS shows the generic icon for anything but a PNG or JPEG of at most 256 KiB
[ $(stat -c %s "$HERE/pkg/favicon.png") -le 262144 ] || { echo "pkg/favicon.png is over 256 KiB"; exit 1; }
[ "$(head -c 8 "$HERE/pkg/favicon.png" | od -An -tx1 | tr -d ' \n')" = 89504e470d0a1a0a ] || { echo "pkg/favicon.png is not a PNG"; exit 1; }

rm -f "$HERE"/gen5w-drawer-*.zip

echo "== NEMESIS package"
P=$B/nemesis
mkdir -p "$P/app" "$P/bin" "$P/scripts"
cp "$HERE/pkg/NEMESIS.data" "$HERE/pkg/favicon.png" "$P/"
cp "$B/Drawer.apk" "$P/app/"
cp "$HERE/pkg/bin/keep.sh" "$P/bin/"
cp "$HERE/pkg/scripts/"*.sh "$P/scripts/"
find "$P" -type d -exec chmod 755 {} +
find "$P" -type f -exec chmod 644 {} +
chmod 755 "$P/bin/"* "$P/scripts/"*.sh
stamp "$P"
(cd "$P" && { echo NEMESIS.data; find favicon.png app bin scripts -type f | sort; } | zip -q -X -D -@ "$HERE/gen5w-drawer-$VER.zip")
S=$B/stick
mkdir -p "$S/packages"
cp "$HERE/gen5w-drawer-$VER.zip" "$S/packages/gen5w-drawer.zip"
printf '[nemesis]\nversion=1.0\ntype=install\npath=packages/gen5w-drawer.zip\n' > "$S/NEMESIS.data"
cp "$HERE/stick/README-DRAWER.txt" "$S/"
chmod 644 "$S/NEMESIS.data" "$S/README-DRAWER.txt" "$S/packages/gen5w-drawer.zip"
stamp "$S"
(cd "$S" && printf 'NEMESIS.data\nREADME-DRAWER.txt\npackages/gen5w-drawer.zip\n' | zip -q -X -D -@ "$HERE/gen5w-drawer-stick-$VER.zip")

echo "== HMG-API mod"
M=$B/hmgapi/gen5w-drawer
mkdir -p "$M/app" "$M/bin" "$M/icons"
cp "$HERE/hmgapi/mod.json" "$HERE/hmgapi/settings.json" "$M/"
cp "$B/Drawer.apk" "$M/app/"
cp "$HERE/pkg/bin/keep.sh" "$M/bin/"
cp "$B/icons/hmgapi/"*.png "$M/icons/"
python3 "$HERE/tests/meta/check_mod.py" "$M"
find "$M" -type d -exec chmod 755 {} +
find "$M" -type f -exec chmod 644 {} +
chmod 755 "$M/bin/"*
stamp "$M"
java -cp "$B/tool" ModSign sign "$M" "$KEYS/hmgapi-author.key"
java -cp "$B/tool" ModSign verify "$M"
stamp "$M"
# files at the zip's root, no top folder (HMG-API's mkmodpkg.sh does the same)
(cd "$M" && find . -type f | sed 's#^\./##' | sort | zip -q -X -D -@ "$HERE/gen5w-drawer-hmgapi-$VER.zip")
H=$B/hmgapi-stick
mkdir -p "$H/HMGAPI/updates"
cp "$HERE/gen5w-drawer-hmgapi-$VER.zip" "$H/HMGAPI/updates/gen5w-drawer-$VER.zip"
cp "$HERE/stick/README-DRAWER.txt" "$H/"
chmod 644 "$H/README-DRAWER.txt" "$H/HMGAPI/updates/"*
stamp "$H"
(cd "$H" && printf 'HMGAPI/updates/gen5w-drawer-%s.zip\nREADME-DRAWER.txt\n' "$VER" | zip -q -X -D -@ "$HERE/gen5w-drawer-hmgapi-stick-$VER.zip")

echo "== built"
for z in "$HERE"/gen5w-drawer-*"$VER".zip; do
    set -- $(sha256sum "$z")
    echo "  ${z##*/}  $1"
done
