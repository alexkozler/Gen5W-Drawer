#!/system/bin/sh
# Shortcut Drawer preinstall (root, before NEMESIS calls pm install). Always exits 0.
# Lets Android's package reader reach the apk: NEMESIS before 1.16.8 could leave /data/nemesis/apps
# at 0700 (root only), and pm hands the file to a reader that runs as an app user, which then cannot
# get in ("Failed to parse package"; learned in EQ Engine). If (and only if) the folder is exactly
# 0700, it is set to 0711 (enter a known path; no listing, no writing) and put back after 40 s.

# Tests (tests/scripts/run.sh) point the paths at a simulated unit; on the car R is empty.
R=${DRW_TEST_ROOT:-}
APPS=$R/data/nemesis/apps
OPENED=""
set -- $(ls -ld "$APPS" 2>/dev/null)
if [ "$1" = "drwx------" ]; then
    chmod 711 "$APPS" && OPENED=1
fi
if [ -n "$OPENED" ] && [ -z "$R" ]; then
    ( sleep 40
      chmod 700 "$APPS"
      sync ) < /dev/null > /dev/null 2>&1 &
fi
exit 0
