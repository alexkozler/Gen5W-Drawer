package com.gen5w.drawer;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

/**
 * Where the drawer keeps its files. The NEMESIS package's postinstall makes /data/gen5w-drawer/settings
 * and gives it to the app, so the settings outlive an update (NEMESIS uninstalls the old app, which
 * deletes the app's own data, before installing the new one; learned in EQ Engine) and pre/postuninstall
 * carry them across. Without it (the HMG-API mod, which keeps the app's data on update) the app's own
 * files folder is used.
 */
final class Store {
    static final String DATA = "/data/gen5w-drawer";
    static final String SHARED = DATA + "/settings";

    private static File dir;

    private Store() {}

    static synchronized void init(Context c) {
        if (dir != null) return;
        File s = new File(SHARED);
        dir = s.isDirectory() && s.canWrite() ? s : c.getApplicationContext().getFilesDir();
    }

    /** Installed as the NEMESIS package (its postinstall made the shared folder; its uninstall removes it). */
    static synchronized boolean nemesisPackage() {
        return dir != null && dir.getPath().equals(SHARED);
    }

    /** The settings folder, or null before init. */
    static synchronized File dir() {
        return dir;
    }

    static Prefs load() {
        return Prefs.parse(read(new File(dir(), "settings.txt"), 64 * 1024));
    }

    static boolean save(Prefs p) {
        return write(new File(dir(), "settings.txt"), p.format());
    }

    /** A small text file, or null. */
    static String read(File f, int max) {
        if (f == null || !f.isFile() || f.length() > max) return null;
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) {
                o.write(b, 0, n);
                if (o.size() > max) return null;
            }
            return o.toString("UTF-8");
        } catch (Throwable t) {
            return null;
        } finally {
            Root.close(in);
        }
    }

    /** Writes to a new file, then moves it into place: a power cut leaves the old one or the new one, never half of one. */
    static boolean write(File f, String text) {
        if (f == null) return false;
        File tmp = new File(f.getPath() + ".new");
        FileOutputStream o = null;
        try {
            o = new FileOutputStream(tmp);
            o.write(text.getBytes("UTF-8"));
            o.getFD().sync();
            o.close();
            o = null;
            return tmp.renameTo(f);
        } catch (Throwable t) {
            DLog.e("could not write " + f, t);
            return false;
        } finally {
            Root.close(o);
        }
    }

    /**
     * Settings > Save logs to USB: the drawer's log, its settings, the catalog it found and the status, to
     * <stick>/DRAWER/<time>/ (through NEMESIS's root channel: Android 4.4 does not let an app write to a USB stick).
     * The folder's name, "" when no stick is plugged in, or null when it failed.
     */
    static String saveLogs(Context c) {
        List<String> sticks = Usb.roots();
        if (sticks.isEmpty()) return "";
        File staged = new File(c.getCacheDir(), "logs");
        staged.mkdirs();
        File[] old = staged.listFiles();
        if (old != null) for (File f : old) f.delete();
        write(new File(staged, "status.txt"), Status.report(c));
        for (String n : new String[] {"drawer.log", "drawer.log.1", "settings.txt", "catalog.txt", "crashes.txt", "crash.txt"}) {
            String t = read(new File(dir(), n), 1024 * 1024);
            if (t != null) write(new File(staged, n), t);
        }
        // the keeper's log for this car start (in RAM) and the install record
        String[][] more = {{"/dev/gen5w-drawer/keep.log", "keep.log"}, {DATA + "/state/events.log", "events.log"}};
        for (String[] m : more) {
            String t = read(new File(m[0]), 256 * 1024);
            if (t != null) write(new File(staged, m[1]), t);
        }
        String stamp = new java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(new java.util.Date());
        String to = sticks.get(0) + "/DRAWER/" + stamp;
        String out = Root.run("mkdir -p '" + to + "' && cp " + staged.getPath() + "/* '" + to + "/' && sync && echo saved");
        return out != null && out.contains("saved") ? "DRAWER/" + stamp : null;
    }
}
