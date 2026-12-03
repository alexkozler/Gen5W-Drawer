#!/bin/bash
# Tests of the package's shell scripts (pkg/bin/keep.sh, pkg/scripts/*.sh) under the shell named in $1
# (dash, bash, mksh), against a simulated unit (DRW_TEST_ROOT) with stand-ins for the car's programs.
# First a check that they use only what the head unit's toolbox has.
#   bash tests/scripts/run.sh mksh
SH=${1:-sh}
ROOT=$(cd "$(dirname "$0")/../.." && pwd)
T=$(mktemp -d /tmp/drwtest.XXXXXX)
trap 'rm -rf "$T"' EXIT
pass=0; fail=0
ok() { if eval "$2"; then pass=$((pass + 1)); else fail=$((fail + 1)); echo "  FAIL ($SH) $1"; fi; }
SCRIPTS="$ROOT/pkg/bin/keep.sh $ROOT/pkg/scripts/pre.sh $ROOT/pkg/scripts/post.sh $ROOT/pkg/scripts/preun.sh $ROOT/pkg/scripts/postun.sh"

# ---- toolbox only: none of these is on the unit (EQ Engine's and HMG-API's lists)
NOT="grep|sed|awk|head|tail|printf|readlink|busybox|cut|tr|wc|sort|find|xargs|expr|basename|dirname|seq|stat|which"
for f in $SCRIPTS; do
    n=0
    while IFS= read -r line; do
        n=$((n + 1))
        code=${line%%#*}
        if [[ "$code" =~ (^|[\;\&\|\(\{\`]|then|do|else|\$\()[[:space:]]*($NOT)([[:space:]]|$) ]]; then
            fail=$((fail + 1)); echo "  FAIL ${f#$ROOT/}:$n uses ${BASH_REMATCH[2]} (not on the head unit): $line"
        fi
    done < "$f"
    case "$(head -c 16 "$f")" in
        '#!/system/bin/sh') pass=$((pass + 1)) ;;
        *) fail=$((fail + 1)); echo "  FAIL ${f#$ROOT/}: first line is not #!/system/bin/sh" ;;
    esac
    if LC_ALL=C grep -q $'\r' "$f"; then fail=$((fail + 1)); echo "  FAIL ${f#$ROOT/}: CRLF line ends"; fi
    $SH -n "$f" || { fail=$((fail + 1)); echo "  FAIL ${f#$ROOT/}: $SH cannot read it"; }
done

# ---- a simulated unit
unit() {
    rm -rf "$T/r"
    R=$T/r
    mkdir -p $R/stubs $R/bin $R/proc $R/data/data/com.gen5w.drawer/files $R/data/nemesis/apps $R/data/nemesis/logs/gen5w-drawer $R/dev
    echo "1234.56 999.00" > $R/proc/uptime
    # (DRW_TEST_PLUG: a stick with DRAWER-OFF is plugged in right after the drawer is first started)
    cat > $R/stubs/am <<'S'
#!/bin/sh
echo "am $*" >> "$DRW_TEST_ROOT/am.log"
if [ -n "$DRW_TEST_PLUG" ] && [ "$1" = startservice ]; then
    mkdir -p "$DRW_TEST_ROOT/mnt/media_rw/usb1" && : > "$DRW_TEST_ROOT/mnt/media_rw/usb1/DRAWER-OFF"
fi
S
    cat > $R/stubs/getprop <<'S'
#!/bin/sh
[ "$1" = sys.boot_completed ] && echo 1
exit 0
S
    cat > $R/stubs/kill <<'S'
#!/bin/sh
for a in "$@"; do echo "kill $a" >> "$DRW_TEST_ROOT/kill.log"; rm -rf "$DRW_TEST_ROOT/proc/$a"; done
S
    # chown to the app's user, who does not exist here
    cat > $R/bin/chown <<'S'
#!/bin/sh
echo "chown $*" >> "$DRW_TEST_ROOT/chown.log"
S
    # toolbox ls -ld: mode, owner, group, date, time, name (no link count)
    cat > $R/bin/ls <<'S'
#!/bin/sh
if [ "$1" = -ld ] && [ $# = 2 ]; then
    [ -e "$2" ] || { echo "$2: No such file or directory" >&2; exit 1; }
    exec stat -c "%A %U %G 2026-12-02 19:34 %n" "$2"
fi
exec /bin/ls "$@"
S
    chmod 755 $R/stubs/* $R/bin/*
}
# (the keeper checks the drawer at every tick here, not every 6th)
run() { (cd "${CWD:-$R}" && DRW_TEST_ROOT=$R DRW_TEST_EVERY=${DRW_TEST_EVERY:-1} PATH="$R/bin:$PATH" "$SH" "$@" > "$R/out.txt" 2>&1 < /dev/null); }
count() { [ -f "$1" ] && wc -l < "$1" | tr -d ' ' || echo 0; }

# ---- preinstall: a 0700 apps folder is opened to 0711; any other mode is left alone
unit
chmod 700 $R/data/nemesis/apps
run $ROOT/pkg/scripts/pre.sh
ok "pre: 0700 apps folder opened" '[ "$(stat -c %a $R/data/nemesis/apps)" = 711 ]'
unit
chmod 755 $R/data/nemesis/apps
run $ROOT/pkg/scripts/pre.sh
ok "pre: 0755 apps folder left alone" '[ "$(stat -c %a $R/data/nemesis/apps)" = 755 ]'

# ---- postinstall: the settings folder is made and given to the app; old pid file gone; a note
unit
mkdir -p $R/data/gen5w-drawer/settings
echo "shortcuts=nemesis:eqengine" > $R/data/gen5w-drawer/settings/settings.txt
echo 999 > $R/data/gen5w-drawer/settings/service.pid
CWD=$R/data/nemesis/apps run $ROOT/pkg/scripts/post.sh
ok "post: exits 0" '[ $? = 0 ]'
ok "post: settings folder 0700" '[ "$(stat -c %a $R/data/gen5w-drawer/settings)" = 700 ]'
ok "post: settings kept" '[ "$(cat $R/data/gen5w-drawer/settings/settings.txt)" = shortcuts=nemesis:eqengine ]'
ok "post: settings file 0600" '[ "$(stat -c %a $R/data/gen5w-drawer/settings/settings.txt)" = 600 ]'
ok "post: old pid file removed" '[ ! -f $R/data/gen5w-drawer/settings/service.pid ]'
OWN=$(stat -c %U $R/data/data/com.gen5w.drawer)
ok "post: folder given to the app's owner" "grep -qxF \"chown $OWN:$OWN $R/data/gen5w-drawer/settings\" $R/chown.log"
ok "post: state folder 0755" '[ "$(stat -c %a $R/data/gen5w-drawer/state)" = 755 ]'
ok "post: install noted" '[ "$(cat $R/data/gen5w-drawer/state/events.log)" = "1234 installed Shortcut Drawer 0.2.0 (settings folder owner $OWN)" ]'
unit
rm -rf $R/data/data/com.gen5w.drawer
run $ROOT/pkg/scripts/post.sh
ok "post: no app folder: no chown, still 0700" '! grep -q settings $R/chown.log && [ "$(stat -c %a $R/data/gen5w-drawer/settings)" = 700 ]'

# ---- preuninstall: stops the keeper only while its pid is still the keeper
unit
mkdir -p $R/dev/gen5w-drawer $R/proc/4321 $R/proc/77
echo 4321 > $R/dev/gen5w-drawer/keep.pid
printf '/system/bin/sh\0/data/nemesis/apps/gen5w-drawer/bin/keep.sh\0' > $R/proc/4321/cmdline
run $ROOT/pkg/scripts/preun.sh
ok "preun: keeper stopped" '[ "$(cat $R/kill.log 2>/dev/null)" = "kill 4321" ]'
ok "preun: pid file removed" '[ ! -f $R/dev/gen5w-drawer/keep.pid ]'
unit
mkdir -p $R/dev/gen5w-drawer $R/proc/77
echo 77 > $R/dev/gen5w-drawer/keep.pid
printf 'com.android.phone\0' > $R/proc/77/cmdline
run $ROOT/pkg/scripts/preun.sh
ok "preun: a reused pid is not stopped" '[ ! -f $R/kill.log ]'
unit
mkdir -p $R/dev/gen5w-drawer
echo "1;rm -rf /" > $R/dev/gen5w-drawer/keep.pid
run $ROOT/pkg/scripts/preun.sh
ok "preun: a bad pid file is ignored" '[ ! -f $R/kill.log ] && [ $(cat $R/out.txt | wc -c) = 0 ]'
unit
run $ROOT/pkg/scripts/preun.sh
ok "preun: no keeper is fine" '[ ! -f $R/kill.log ]'

# ---- postuninstall: kept during an update, deleted on an uninstall
stage() {
    mkdir -p $R/data/local/tmp/nemesis/stage/gen5w-drawer
    printf '[nemesis]\nversion=1.2\nid=%s\n' "$1" > $R/data/local/tmp/nemesis/stage/gen5w-drawer/NEMESIS.data
}
unit
mkdir -p $R/data/gen5w-drawer/settings
run $ROOT/pkg/scripts/postun.sh
ok "postun: uninstall deletes the folder" '[ ! -d $R/data/gen5w-drawer ]'
ok "postun: uninstall deletes the service log" '[ ! -d $R/data/nemesis/logs/gen5w-drawer ]'
unit
mkdir -p $R/data/gen5w-drawer/settings
stage gen5w-drawer
DRW_TEST_CALLER="nemesis pkg-install /mnt/media_rw/usb0/packages/gen5w-drawer.zip" run $ROOT/pkg/scripts/postun.sh
ok "postun: update keeps the folder" '[ -d $R/data/gen5w-drawer/settings ]'
unit
mkdir -p $R/data/gen5w-drawer/settings
stage gen5w-drawer
DRW_TEST_CALLER="nemesis pkg-uninstall gen5w-drawer" run $ROOT/pkg/scripts/postun.sh
ok "postun: an uninstall with an old stage left deletes it" '[ ! -d $R/data/gen5w-drawer ]'
unit
mkdir -p $R/data/gen5w-drawer/settings
stage eqengine
DRW_TEST_CALLER="nemesis pkg-install x.zip" run $ROOT/pkg/scripts/postun.sh
ok "postun: another package's stage is not an update" '[ ! -d $R/data/gen5w-drawer ]'

# ---- the keeper
unit
DRW_TEST_ROUNDS=2 run $ROOT/pkg/bin/keep.sh
ok "keep: starts the drawer" '[ "$(head -1 $R/am.log)" = "am startservice -n com.gen5w.drawer/.DrawerService" ]'
ok "keep: starts it again when it is not running" '[ "$(count $R/am.log)" = 3 ]'
ok "keep: logs to RAM" '[ "$(head -1 $R/dev/gen5w-drawer/keep.log)" = "1234 keeper started" ]'
ok "keep: pid file removed at the end" '[ ! -f $R/dev/gen5w-drawer/keep.pid ]'
unit
mkdir -p $R/proc/555
printf 'com.gen5w.drawer\0' > $R/proc/555/cmdline
echo 555 > $R/data/data/com.gen5w.drawer/files/service.pid
DRW_TEST_ROUNDS=3 run $ROOT/pkg/bin/keep.sh
ok "keep: a running drawer is left alone" '[ ! -f $R/am.log ]'
unit
mkdir -p $R/data/gen5w-drawer/settings $R/proc/556
printf 'com.gen5w.drawer\0' > $R/proc/556/cmdline
echo 556 > $R/data/gen5w-drawer/settings/service.pid
DRW_TEST_ROUNDS=3 run $ROOT/pkg/bin/keep.sh
ok "keep: finds the pid in the shared settings folder" '[ ! -f $R/am.log ]'
unit
mkdir -p $R/proc/557
printf 'com.android.phone\0' > $R/proc/557/cmdline
echo 557 > $R/data/data/com.gen5w.drawer/files/service.pid
DRW_TEST_ROUNDS=1 run $ROOT/pkg/bin/keep.sh
ok "keep: a reused pid is not the drawer" '[ "$(count $R/am.log)" = 2 ]'
unit
DRW_TEST_ROUNDS=12 run $ROOT/pkg/bin/keep.sh
ok "keep: at most 5 restarts per car start" '[ "$(count $R/am.log)" = 6 ]'
ok "keep: says when it gives up" '[ "$(tail -1 $R/dev/gen5w-drawer/keep.log)" = "1234 the drawer stopped again: not started any more in this car start" ]'
unit
DRW_TEST_EVERY=6 DRW_TEST_ROUNDS=12 run $ROOT/pkg/bin/keep.sh
ok "keep: checks the drawer every 6th tick (30 s)" '[ "$(count $R/am.log)" = 3 ]'

# ---- the off switch with no screen: a USB stick with DRAWER-OFF
unit
mkdir -p $R/mnt/media_rw/usb0
: > $R/mnt/media_rw/usb0/DRAWER-OFF
DRW_TEST_ROUNDS=4 run $ROOT/pkg/bin/keep.sh
ok "off stick at start: the drawer is stopped, never started" '[ "$(cat $R/am.log)" = "am force-stop com.gen5w.drawer" ]'
ok "off stick: logged" 'grep -q "DRAWER-OFF found on a USB stick" $R/dev/gen5w-drawer/keep.log'
unit
DRW_TEST_PLUG=1 DRW_TEST_ROUNDS=8 run $ROOT/pkg/bin/keep.sh
ok "off stick plugged in later: stopped at the next tick, not started again" \
    '[ "$(cat $R/am.log | tr "\n" ";")" = "am startservice -n com.gen5w.drawer/.DrawerService;am force-stop com.gen5w.drawer;" ]'
unit
mkdir -p $R/storage/usb2
: > $R/storage/usb2/DRAWER-OFF
DRW_TEST_ROUNDS=2 run $ROOT/pkg/bin/keep.sh
ok "off stick under /storage too" '[ "$(cat $R/am.log)" = "am force-stop com.gen5w.drawer" ]'
unit
mkdir -p $R/mnt/media_rw/usb3
: > $R/mnt/media_rw/usb3/DRAWER-OFF.txt
DRW_TEST_ROUNDS=2 run $ROOT/pkg/bin/keep.sh
ok "off stick: DRAWER-OFF.txt counts too" '[ "$(cat $R/am.log)" = "am force-stop com.gen5w.drawer" ]'
unit
mkdir -p $R/mnt/media_rw/usb0/DRAWER-OFF
DRW_TEST_ROUNDS=2 run $ROOT/pkg/bin/keep.sh
ok "a folder named DRAWER-OFF is not the switch" '! grep -q force-stop $R/am.log'
# started again after the switch (its settings opened, say): stopped again at every tick (this am stub
# does not end the process, so it is still there each time), logged only the first 3 times
unit
mkdir -p $R/mnt/media_rw/usb0 $R/proc/558
: > $R/mnt/media_rw/usb0/DRAWER-OFF
printf 'com.gen5w.drawer\0' > $R/proc/558/cmdline
echo 558 > $R/data/data/com.gen5w.drawer/files/service.pid
DRW_TEST_ROUNDS=5 run $ROOT/pkg/bin/keep.sh
ok "off stick: a drawer started again is stopped again" '[ "$(count $R/am.log)" = 6 ] && ! grep -q startservice $R/am.log'
ok "off stick: stopping it again is logged 3 times at most" \
    '[ "$(grep -c "started again after DRAWER-OFF" $R/dev/gen5w-drawer/keep.log)" = 3 ]'

# ---- never /system: the scripts and the app name /system only for the shell and NEMESIS's command,
# and never mount or remount anything (a package that changes nothing there cannot stop Android starting)
for f in $SCRIPTS "$ROOT"/app/src/com/gen5w/drawer/*.java "$ROOT"/hmgapi/mod.json; do
    n=0
    while IFS= read -r line; do
        n=$((n + 1))
        rest=${line//\#!\/system\/bin\/sh/}
        rest=${rest//\/system\/xbin\/nemesis/}
        if [[ "$rest" == */system* ]]; then
            fail=$((fail + 1)); echo "  FAIL ${f#$ROOT/}:$n names /system: $line"
        fi
        if [[ "$line" =~ (^|[^A-Za-z_])(re)?mount([^A-Za-z_]|$) ]] && [[ ! "$line" =~ ^[[:space:]]*(#|\*|//) ]]; then
            fail=$((fail + 1)); echo "  FAIL ${f#$ROOT/}:$n mounts: $line"
        fi
    done < "$f"
done
pass=$((pass + 1))

echo "scripts ($SH): $pass passed, $fail failed"
[ $fail = 0 ]
