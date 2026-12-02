#!/system/bin/sh
# Shortcut Drawer postuninstall (root). Always exits 0.
# NEMESIS also runs this when it updates the drawer (old version out, new version in). During an
# update /data/gen5w-drawer is kept (the chosen shortcuts are in it; the new version's postinstall
# gives the folder to the new app); on a real uninstall it is deleted, with the keeper's NEMESIS
# service log.

# Tests (tests/scripts/run.sh) point the paths at a simulated unit; on the car R is empty.
R=${DRW_TEST_ROOT:-}
# An update: NEMESIS has the new drawer unpacked in its staging folder (its NEMESIS.data says
# id=gen5w-drawer), and the nemesis command running this is not an uninstall, so a stage left by an
# interrupted install cannot turn an uninstall into an update (as in EQ Engine and HMG-API).
is_update() {
    _cl=""
    if [ -n "$R" ]; then
        _cl=${DRW_TEST_CALLER:-}
    elif [ -f /proc/$PPID/cmdline ]; then
        read -r _cl < /proc/$PPID/cmdline
    fi
    case "$_cl" in
        *uninstall*) return 1 ;;
    esac
    for _nd in $R/data/local/tmp/nemesis/stage/gen5w-drawer/NEMESIS.data $R/data/local/tmp/nemesis/stage/gen5w-drawer/*/NEMESIS.data; do
        [ -f "$_nd" ] || continue
        while IFS= read -r _nl || [ -n "$_nl" ]; do
            case "$_nl" in
                id=gen5w-drawer|id=gen5w-drawer?) return 0 ;;
            esac
        done < "$_nd"
    done
    return 1
}
if ! is_update; then
    rm -rf $R/data/gen5w-drawer
    rm -rf $R/data/nemesis/logs/gen5w-drawer
fi
sync
exit 0
