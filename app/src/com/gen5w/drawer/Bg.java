package com.gen5w.drawer;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Process;

/**
 * One background thread for everything slow: file reads and writes, the root channel, the package
 * list. The screen's own thread then only draws and follows the finger. Jobs run one at a time, in
 * the order they were posted (as in EQ Engine).
 */
final class Bg {
    private static Handler io;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Bg() {}

    private static synchronized Handler io() {
        if (io == null) {
            HandlerThread t = new HandlerThread("drawer-io", Process.THREAD_PRIORITY_BACKGROUND);
            t.start();
            io = new Handler(t.getLooper());
        }
        return io;
    }

    /** Runs r on the background thread. */
    static void run(Runnable r) {
        io().post(r);
    }

    /** Runs r on the screen's (main) thread. */
    static void main(Runnable r) {
        MAIN.post(r);
    }

    static void mainLater(Runnable r, long ms) {
        MAIN.postDelayed(r, ms);
    }

    static void cancel(Runnable r) {
        MAIN.removeCallbacks(r);
    }
}
