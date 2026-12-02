package com.gen5w.drawer;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.widget.Toast;

/**
 * Opens a shortcut. The fast way is Android's own (startActivity, about as quick as the home screen):
 * used when the shortcut is one exported activity. Everything else goes the way NEMESIS Manager opens
 * a package: `nemesis pkg-launch <id>` (NEMESIS 1.16.9-1.17.x: `am start` as root for each [app.N],
 * shell apps, instance services); slower (an `am` process starts), but it reaches what Android alone cannot.
 */
final class Launcher {
    private Launcher() {}

    /** Call on the main thread. */
    static void open(final Context c, final Entry e) {
        DLog.i("open " + e);
        final boolean triedDirect = e.component != null && (e.direct || e.launchId == null);
        if (triedDirect && direct(c, e)) return;
        if (e.launchId == null && e.component == null) {
            failed(c, e);
            return;
        }
        Bg.run(new Runnable() {
            public void run() {
                boolean ok = false;
                if (e.launchId != null) ok = pkgLaunch(e.launchId);
                // NEMESIS could not open it: the screen the shortcut names, Android's way, then as root
                if (!ok && e.component != null && !triedDirect) ok = direct(c, e);
                if (!ok && e.component != null) ok = amStart(e.component, e.tab);
                if (!ok) {
                    Bg.main(new Runnable() {
                        public void run() {
                            failed(c, e);
                        }
                    });
                }
            }
        });
    }

    private static boolean direct(Context c, Entry e) {
        ComponentName cn = ComponentName.unflattenFromString(e.component);
        if (cn == null) return false;
        try {
            ActivityInfo ai = c.getPackageManager().getActivityInfo(cn, 0);
            if (!ai.exported || !ai.isEnabled()) {
                DLog.i("  " + cn.flattenToShortString() + " is not exported or not enabled: another way");
                return false;
            }
            Intent i = new Intent(Intent.ACTION_MAIN).setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (e.tab >= 0) {
                // a screen that opens on a tab reads it when it starts: start it afresh, not brought back on another tab
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra("tab", e.tab);
            } else {
                i.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            }
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            DLog.w("  start " + e.component + ": " + t);
            return false;
        }
    }

    private static boolean pkgLaunch(String id) {
        String[] r = Root.exec(Nemesis.CLI, "pkg-launch", id);
        boolean ok = r != null && "0".equals(r[1]);
        DLog.i("  pkg-launch " + id + ": " + (r == null ? "did not run" : "exit " + r[1] + ", " + r[0].trim()));
        return ok;
    }

    /** What amStart's command prints last when `am` ran to its end. */
    private static final String AM_DONE = "@drawer-am-done";

    /**
     * An activity that is not exported, through the root channel (only components NEMESIS accepts: no
     * quote, CR or LF). Neither NEMESIS's exit code nor `am start`'s is relied on: it worked when `am`
     * printed no "Error" and the marker shows the command ran to its end.
     */
    private static boolean amStart(String comp, int tab) {
        if (comp.indexOf('\'') >= 0 || comp.indexOf('\n') >= 0 || comp.indexOf('\r') >= 0) return false;
        // 0x10000000 FLAG_ACTIVITY_NEW_TASK, 0x8000 FLAG_ACTIVITY_CLEAR_TASK
        String extra = tab >= 0 ? " -f 0x10008000 --ei tab " + tab : " -f 0x10000000";
        String out = Root.run("am start -n '" + comp + "'" + extra + " 2>&1 < /dev/null; echo " + AM_DONE);
        boolean ok = out != null && out.contains(AM_DONE) && !out.contains("Error");
        DLog.i("  am start " + comp + ": " + (out == null ? "no root" : out.replace(AM_DONE, "").trim()));
        return ok;
    }

    private static void failed(Context c, Entry e) {
        Toast.makeText(c, L.s(R.string.drawer_cannot_open, e.name), Toast.LENGTH_LONG).show();
    }
}
