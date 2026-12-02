package com.gen5w.drawer;

import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Keeps the drawer off the rear camera: the drawer takes both its windows away whenever the camera may
 * be showing, and brings them back only once it is sure the camera has gone (CameraRule says when).
 *
 * What it reads: the car's reverse and camera signals, the camera app's window shown or hidden, the
 * camera app in front, and the car's reverse status. While the camera is off it still looks twice a
 * second at what is in front and at the reverse status, so a missed signal does not leave the drawer
 * up. The reverse status is read on a thread of its own (nothing else the drawer does can hold it up),
 * and times come from the monotonic clock (the car sets the wall clock from GPS, which can jump).
 *
 * The car's own names for those signals and for the reverse status are in CarSignals, which build.sh
 * makes from a local file that is not published (README.md, Building from source).
 */
final class Camera {
    interface Listener {
        void camera(boolean on);
    }

    static final String REVERSE_ON = CarSignals.REVERSE_ON;
    static final String REVERSE_OFF = CarSignals.REVERSE_OFF;
    /** (named in HMG-API's documentation: the car's reverse view starts) */
    static final String CAMERA_APP_START = "com.hkmc.intent.action.CAMERA_APP_START";
    static final String SVM_ON = CarSignals.SURROUND_ON;
    static final String SVM_OFF = CarSignals.SURROUND_OFF;
    static final String PARKINGVIEW_ON = CarSignals.PARKING_ON;
    static final String PARKINGVIEW_OFF = CarSignals.PARKING_OFF;
    /** A window shown or hidden: which activity (EXTRA_COMPONENT), and whether it shows now (EXTRA_VISIBLE). */
    static final String WINDOW_VISIBILITY = CarSignals.WINDOW;
    static final String EXTRA_COMPONENT = CarSignals.WINDOW_COMPONENT;
    static final String EXTRA_VISIBLE = CarSignals.WINDOW_VISIBLE;
    /** The factory camera apps (named in HMG-API's tile manager mod). */
    static final String[] CAMERA_APPS = {"com.hkmc.system.app.rearcamera", "com.hkmc.av.app.rearcamera"};

    /** While the camera is on: how often it checks whether it has gone. */
    private static final long CHECK_MS = 700;
    /** While the camera is off: how often it looks at what is in front and at the reverse status. */
    private static final long WATCH_MS = 500;

    private final Context c;
    private final Listener listener;
    private final CameraRule rule = new CameraRule();
    private Object pgs;
    private Method reverseStatus;
    private boolean pgsTried;
    private HandlerThread thread;
    private Handler reader;
    /** A reverse status read is under way (one at a time: a stuck read never piles up more). */
    private boolean reading;

    private final BroadcastReceiver rx = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent i) {
            try {
                received(i);
            } catch (Throwable t) {
                // a malformed broadcast (anyone can send one): taken as "camera on", never a crash
                DLog.e("camera broadcast", t);
                seen("unreadable broadcast");
            }
        }
    };

    private final Runnable poll = new Runnable() {
        public void run() {
            look();
        }
    };

    Camera(Context c, Listener l) {
        this.c = c;
        this.listener = l;
    }

    void start() {
        thread = new HandlerThread("drawer-camera");
        thread.start();
        reader = new Handler(thread.getLooper());
        IntentFilter f = new IntentFilter();
        for (String a : new String[] {REVERSE_ON, REVERSE_OFF, CAMERA_APP_START, SVM_ON, SVM_OFF, PARKINGVIEW_ON, PARKINGVIEW_OFF, WINDOW_VISIBILITY}) {
            f.addAction(a);
        }
        f.setPriority(1000);
        c.registerReceiver(rx, f);
        look();
    }

    void stop() {
        try {
            c.unregisterReceiver(rx);
        } catch (Throwable ignored) {
        }
        Bg.cancel(poll);
        if (thread != null) thread.quit();
    }

    boolean on() {
        return rule.on();
    }

    /** Called on the main thread right before the drawer opens: a last look. */
    boolean showingNow() {
        if (rule.on()) return true;
        if (cameraInFront()) {
            seen("in front");
            return true;
        }
        return false;
    }

    private void received(Intent i) {
        String a = i.getAction();
        if (a == null) return;
        long now = SystemClock.elapsedRealtime();
        if (a.equals(WINDOW_VISIBILITY)) {
            Object cn = i.getParcelableExtra(EXTRA_COMPONENT);
            if (!(cn instanceof ComponentName) || !isCameraApp(((ComponentName) cn).getPackageName())) return;
            boolean v = i.getBooleanExtra(EXTRA_VISIBLE, false);
            DLog.i("camera window " + (v ? "shown" : "hidden"));
            if (rule.window(v, now)) stepAside("camera window shown");
            look();
        } else if (a.equals(REVERSE_OFF) || a.equals(SVM_OFF) || a.equals(PARKINGVIEW_OFF)) {
            rule.release(a.equals(REVERSE_OFF) ? CameraRule.REVERSE : a.equals(SVM_OFF) ? CameraRule.SVM : CameraRule.PARKING);
            DLog.i("camera: " + a);
            look();
        } else {
            boolean turned = a.equals(REVERSE_ON) ? rule.hold(CameraRule.REVERSE, now)
                    : a.equals(SVM_ON) ? rule.hold(CameraRule.SVM, now)
                    : a.equals(PARKINGVIEW_ON) ? rule.hold(CameraRule.PARKING, now) : rule.seen(now);
            if (turned) stepAside(a);
            look();
        }
    }

    private void seen(String why) {
        if (rule.seen(SystemClock.elapsedRealtime())) stepAside(why);
        look();
    }

    private void stepAside(String why) {
        DLog.i("camera on (" + why + "): the drawer steps aside");
        listener.camera(true);
    }

    /**
     * One look, then the next one scheduled: what is in front at once (main thread), then the reverse
     * status (camera thread), then the rule decides on the main thread.
     */
    private void look() {
        Bg.cancel(poll);
        boolean front = cameraInFront();
        if (front && rule.seen(SystemClock.elapsedRealtime())) stepAside("in front");
        if (reading || reader == null) {
            // the last read has not answered yet: look again later (while on, the drawer simply stays away)
            Bg.mainLater(poll, rule.on() ? CHECK_MS : WATCH_MS);
            return;
        }
        reading = true;
        reader.post(new Runnable() {
            public void run() {
                final Boolean rev = reversing();
                Bg.main(new Runnable() {
                    public void run() {
                        reading = false;
                        decide(rev);
                    }
                });
            }
        });
    }

    private void decide(Boolean rev) {
        long now = SystemClock.elapsedRealtime();
        boolean front = cameraInFront();
        if (!rule.on()) {
            if (Boolean.TRUE.equals(rev) && rule.seen(now)) stepAside("reverse status");
            else if (front && rule.seen(now)) stepAside("in front");
        } else if (rule.decide(now, front, rev)) {
            DLog.i("camera off (reverse status " + (rev == null ? "not readable" : rev) + "): the drawer is back");
            listener.camera(false);
        } else if (rule.note != null) {
            DLog.i("camera: " + rule.note + "; still away for: " + rule.why());
        }
        Bg.cancel(poll);
        Bg.mainLater(poll, rule.on() ? CHECK_MS : WATCH_MS);
    }

    static boolean isCameraApp(String pkg) {
        for (String p : CAMERA_APPS) if (p.equals(pkg)) return true;
        return false;
    }

    @SuppressWarnings("deprecation")
    private boolean cameraInFront() {
        try {
            ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            List<ActivityManager.RunningTaskInfo> t = am.getRunningTasks(1);
            return t != null && !t.isEmpty() && t.get(0).topActivity != null && isCameraApp(t.get(0).topActivity.getPackageName());
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * The car's reverse status (CarSignals names the class and the method that read it), or null when it
     * cannot be read. On the camera thread only.
     */
    private Boolean reversing() {
        if (!pgsTried) {
            pgsTried = true;
            try {
                Class<?> k = Class.forName(CarSignals.STATUS_CLASS);
                Method m = k.getMethod(CarSignals.STATUS_METHOD);
                pgs = k.getConstructor(Context.class).newInstance(c.getApplicationContext());
                reverseStatus = m;
                DLog.i("reverse status: readable");
            } catch (Throwable t) {
                DLog.i("reverse status: not readable (" + t + ")");
            }
        }
        if (pgs == null || reverseStatus == null) return null;
        try {
            Object r = reverseStatus.invoke(pgs);
            return r instanceof Boolean ? (Boolean) r : null;
        } catch (Throwable t) {
            return null;
        }
    }
}
