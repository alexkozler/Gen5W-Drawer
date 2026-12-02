#!/system/bin/sh
# Shortcut Drawer preuninstall (root). Stops the keeper, so it does not start the drawer again while
# NEMESIS removes the app (removing the app ends the drawer itself). Always exits 0.

# Tests (tests/scripts/run.sh) point the paths at a simulated unit; on the car R is empty.
R=${DRW_TEST_ROOT:-}
PROC=$R/proc
if [ -n "$R" ]; then
    kill() { "$R/stubs/kill" "$@"; }
fi
D=$R/dev/gen5w-drawer
# only while its pid is still the keeper (the number may have been used again since)
if [ -f $D/keep.pid ]; then
    kp=""
    read -r kp < $D/keep.pid
    case "$kp" in
        ''|*[!0-9]*) kp="" ;;
    esac
    if [ -n "$kp" ] && [ -f $PROC/$kp/cmdline ]; then
        c=""
        read -r c < $PROC/$kp/cmdline
        case "$c" in
            *keep.sh*) kill $kp 2>/dev/null ;;
        esac
    fi
    rm -f $D/keep.pid
fi
exit 0
