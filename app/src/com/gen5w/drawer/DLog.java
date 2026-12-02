package com.gen5w.drawer;

import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The drawer's log: logcat (tag "Drawer") and a small file (Store.dir()/drawer.log, rolled at
 * 128 KB to drawer.log.1) that Settings > Save logs to USB copies. English only. It never records
 * what is on the screen, song titles, phone names or Bluetooth addresses: only the drawer's own
 * events, window states and the package ids it found.
 */
final class DLog {
    static final String TAG = "Drawer";
    private static final long ROLL = 128 * 1024;
    private static final SimpleDateFormat T = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);

    private DLog() {}

    static void i(String msg) {
        Log.i(TAG, msg);
        file("I", msg);
    }

    static void w(String msg) {
        Log.w(TAG, msg);
        file("W", msg);
    }

    static void e(String msg, Throwable t) {
        Log.e(TAG, msg, t);
        file("E", msg + (t == null ? "" : ": " + t));
    }

    private static void file(final String level, final String msg) {
        final String line;
        synchronized (T) {
            line = T.format(new Date()) + " " + level + " " + msg + "\n";
        }
        Bg.run(new Runnable() {
            public void run() {
                File d = Store.dir();
                if (d == null) return;
                File f = new File(d, "drawer.log");
                FileOutputStream o = null;
                try {
                    if (f.length() > ROLL) {
                        File old = new File(d, "drawer.log.1");
                        old.delete();
                        f.renameTo(old);
                    }
                    o = new FileOutputStream(f, true);
                    o.write(line.getBytes("UTF-8"));
                } catch (Throwable ignored) {
                } finally {
                    Root.close(o);
                }
            }
        });
    }
}
