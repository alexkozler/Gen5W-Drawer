#!/system/bin/sh
# Shortcut Drawer keeper (NEMESIS service gen5w-drawer/keep and HMG-API service "keep"; root, at every
# car start). Waits until Android has finished starting, starts the drawer's service (it is not
# exported, so only root's am can start it before the app has ever been opened), then checks every
# 30 seconds that the service's process is still there and starts it again if not: at most 5 times
# per car start, so a drawer that keeps failing is left alone. A USB stick with a DRAWER-OFF file
# stops the drawer for the rest of the car start. It changes nothing else, and writes only to RAM.
# Toolbox only: no grep, sed, awk, head, tail, printf, readlink or busybox.

# Tests (tests/scripts/run.sh) point the paths at a simulated unit; on the car R is empty.
R=${DRW_TEST_ROOT:-}
PROC=$R/proc
PKG=com.gen5w.drawer
SVC=$PKG/.DrawerService
# the keeper's pid and its log for this car start, in RAM (nothing is left on flash)
STATE=$R/dev/gen5w-drawer
PIDS="$R/data/gen5w-drawer/settings/service.pid $R/data/data/$PKG/files/service.pid"
ROUNDS=${DRW_TEST_ROUNDS:-0}
if [ -n "$R" ]; then
    am() { "$R/stubs/am" "$@"; }
    getprop() { "$R/stubs/getprop" "$@"; }
    sleep() { :; }
fi

mkdir -p $STATE 2>/dev/null
chmod 755 $STATE 2>/dev/null
echo $$ > $STATE/keep.pid 2>/dev/null

log() {
    read up rest < $PROC/uptime
    echo "${up%%.*} $*" >> $STATE/keep.log 2>/dev/null
    chmod 644 $STATE/keep.log 2>/dev/null
}

# the drawer's process is running: a pid file names a live process whose command line is the app's
alive() {
    for f in $PIDS; do
        [ -f "$f" ] || continue
        p=""
        read -r p < "$f"
        case "$p" in
            ''|*[!0-9]*) continue ;;
        esac
        [ -f $PROC/$p/cmdline ] || continue
        c=""
        read -r c < $PROC/$p/cmdline
        case "$c" in
            $PKG|$PKG?*) return 0 ;;
        esac
    done
    return 1
}


start() {
    am startservice -n $SVC > /dev/null 2>&1 < /dev/null
}

# The off switch that needs no screen: a USB stick with a file named DRAWER-OFF at its top level. The
# drawer is then stopped (both its windows go with it) and not started again in this car start.
OFF=""
off_stick() {
    for d in $R/mnt/media_rw/usb0 $R/mnt/media_rw/usb1 $R/mnt/media_rw/usb2 $R/mnt/media_rw/usb3 \
             $R/storage/usb0 $R/storage/usb1 $R/storage/usb2 $R/storage/usb3; do
        # (Windows saves a new empty file as DRAWER-OFF.txt)
        [ -f "$d/DRAWER-OFF" ] || [ -f "$d/DRAWER-OFF.txt" ] && return 0
    done
    return 1
}
stop_drawer() {
    OFF=1
    am force-stop $PKG > /dev/null 2>&1 < /dev/null
    log "DRAWER-OFF found on a USB stick: the drawer is stopped for this car start"
}

i=0
while [ "$(getprop sys.boot_completed)" != 1 ] && [ $i -lt 300 ]; do
    sleep 2
    i=$((i + 1))
done
# keep.log is a short record of this car start only
rm -f $STATE/keep.log
log "keeper started"
if off_stick; then
    stop_drawer
else
    alive || { start; log "started the drawer"; }
fi

tries=0
n=0
again=0
# Every TICK seconds it looks for the off switch; every EVERY ticks (30 s), whether the drawer still
# runs. After 5 restarts it only waits (it does not end: a service manager that restarts a service
# that ended would start the drawer again).
TICK=${DRW_TEST_TICK:-5}
EVERY=${DRW_TEST_EVERY:-6}
while :; do
    sleep $TICK
    n=$((n + 1))
    if [ -n "$OFF" ]; then
        # something started it again (its settings were opened, say): the switch still holds
        if alive; then
            am force-stop $PKG > /dev/null 2>&1 < /dev/null
            again=$((again + 1))
            [ $again -le 3 ] && log "the drawer was started again after DRAWER-OFF: stopped again"
        fi
    elif off_stick; then
        stop_drawer
    elif [ $((n % EVERY)) = 0 ] && [ $tries -le 5 ] && ! alive; then
        if [ $tries -eq 5 ]; then
            log "the drawer stopped again: not started any more in this car start"
            tries=6
        else
            tries=$((tries + 1))
            start
            log "the drawer was not running: started again ($tries of 5)"
        fi
    fi
    [ "$ROUNDS" -gt 0 ] && [ $n -ge "$ROUNDS" ] && break
done
rm -f $STATE/keep.pid
exit 0
