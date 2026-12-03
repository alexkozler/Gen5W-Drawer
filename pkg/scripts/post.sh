#!/system/bin/sh
# Shortcut Drawer postinstall (root, cwd = /data/nemesis/apps/gen5w-drawer). Always exits 0.
# Makes /data/gen5w-drawer/settings and gives it to the app, so the shortcuts chosen in the drawer
# outlive an update (NEMESIS uninstalls the old app, which deletes the app's own data, before it
# installs the new one). postuninstall keeps that folder during an update and deletes it on a real
# uninstall. NEMESIS starts the keeper (bin/keep.sh) right after this.

umask 022
# Tests (tests/scripts/run.sh) point the paths at a simulated unit; on the car R is empty.
R=${DRW_TEST_ROOT:-}
PKG=com.gen5w.drawer
D=$R/data/gen5w-drawer
SET=$D/settings
mkdir -p $SET $D/state
chown root:root $D $D/state
chmod 755 $D $D/state
# Owner of the app's data folder (toolbox ls -ld: the owner is the 2nd field). The app may get a new
# user id when it is installed again, so the folder and its files are given to it each time.
OWNER=""
if [ -d $R/data/data/$PKG ]; then
    set -- $(ls -ld $R/data/data/$PKG)
    OWNER=$2
fi
if [ -n "$OWNER" ]; then
    chown $OWNER:$OWNER $SET
    for f in $SET/*; do
        [ -f "$f" ] && chown $OWNER:$OWNER "$f" && chmod 600 "$f"
    done
    chmod 700 $SET
else
    # no owner known: the app uses its own files folder (the shortcuts then last until an update)
    chmod 700 $SET
fi
# a pid file from before the update names a process that is gone
rm -f $SET/service.pid
read up rest < $R/proc/uptime
echo "${up%%.*} installed Shortcut Drawer 0.3.1 (settings folder owner ${OWNER:-unknown})" >> $D/state/events.log
chmod 644 $D/state/events.log
sync
exit 0
