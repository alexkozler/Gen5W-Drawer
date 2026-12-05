package com.gen5w.drawer;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.Charset;

/**
 * Root commands through NEMESIS's root channel (/system/xbin/nemesis root -c ..., which any app may
 * use; learned in EQ Engine). The drawer needs root only to read what NEMESIS has installed, which
 * is in a root-only folder on some units, and to open an app that is not exported. Without NEMESIS
 * (an HMG-API-only head unit, HMG-API 2.0.0 or later) every call answers null and the drawer does without.
 * Call run() off the main thread.
 */
final class Root {
    static final String NEMESIS = "/system/xbin/nemesis";

    /** HMG-API 2.0.0 or later stands alone (Catalog): NEMESIS is not asked anything, even if its file is still there. */
    private static volatile boolean noNemesis;

    static void noNemesis(boolean yes) {
        if (yes != noNemesis) DLog.i(yes ? "NEMESIS: not used (HMG-API stands alone)" : "NEMESIS: used when there");
        noNemesis = yes;
    }

    /** NEMESIS's root channel refuses longer commands (SU_MAX_ARG 768, including the terminator). */
    static final int MAX_COMMAND = 767;

    /** The most output kept from one command. */
    private static final int MAX_OUT = 512 * 1024;

    /** A command that has not ended by then is stopped, so a stuck NEMESIS cannot hold up the drawer's work. */
    static final long TIMEOUT_MS = 20000;

    private static final Charset UTF8 = Charset.forName("UTF-8");

    private Root() {}

    static boolean available() {
        return !noNemesis && new File(NEMESIS).exists();
    }

    /**
     * Runs a shell command as root. Its output, or null when the channel is not there, the command
     * could not start or it took longer than TIMEOUT_MS. The exit code is not relied on (as in EQ
     * Engine): a caller that must know whether its command worked ends it with "&& echo <marker>"
     * and looks for the marker.
     */
    static String run(String command) {
        int bytes = command.getBytes(UTF8).length;
        if (bytes > MAX_COMMAND) {
            DLog.w("root command too long for NEMESIS (" + bytes + " bytes)");
            return null;
        }
        String[] r = exec(NEMESIS, "root", "-c", command);
        if (r == null) return null;
        if (!"0".equals(r[1]) && r[0].contains("daemon not running")) {
            DLog.w("root channel: " + r[0].trim());
            return null;
        }
        return r[0];
    }

    /**
     * Runs a program as the app's own user (`nemesis pkg-list` and `pkg-launch` reach NEMESIS's daemon
     * that way, without root -c): {output (stdout and stderr), exit code}, or null when it could not
     * start or was stopped after TIMEOUT_MS.
     */
    static String[] exec(String... argv) {
        if (noNemesis && NEMESIS.equals(argv[0])) return null;
        if (!new File(argv[0]).exists()) return null;
        Process p = null;
        Thread dog = null;
        final boolean[] state = new boolean[2]; // {ended, stopped}
        try {
            p = new ProcessBuilder(argv).redirectErrorStream(true).start();
            final Process proc = p;
            dog = new Thread("drawer-root-timeout") {
                public void run() {
                    try {
                        Thread.sleep(TIMEOUT_MS);
                    } catch (InterruptedException e) {
                        return;
                    }
                    synchronized (state) {
                        if (state[0]) return;
                        state[1] = true;
                    }
                    // ends the process and closes its pipes, so the read below returns
                    try {
                        proc.destroy();
                    } catch (Throwable ignored) {
                    }
                }
            };
            dog.setDaemon(true);
            dog.start();
            p.getOutputStream().close();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[8192];
            int k;
            while ((k = r.read(buf)) > 0) {
                if (sb.length() < MAX_OUT) sb.append(buf, 0, Math.min(k, MAX_OUT - sb.length()));
            }
            int rc = p.waitFor();
            synchronized (state) {
                state[0] = true;
                if (state[1]) {
                    DLog.w(argv[0] + " " + (argv.length > 1 ? argv[1] : "") + ": stopped after " + TIMEOUT_MS / 1000 + " s");
                    return null;
                }
            }
            return new String[] {sb.toString(), "" + rc};
        } catch (Throwable t) {
            synchronized (state) {
                state[0] = true;
            }
            DLog.w("could not run " + argv[0] + ": " + (state[1] ? "stopped after " + TIMEOUT_MS / 1000 + " s" : t.toString()));
            return null;
        } finally {
            if (dog != null) dog.interrupt();
            if (p != null) {
                try {
                    p.destroy();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    static void close(Closeable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (Throwable ignored) {
        }
    }
}
