package com.gen5w.drawer;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.IBinder;
import android.os.Process;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * The drawer itself: two windows over every screen, owned by this service.
 *
 * - The pull area (PullStrip): thin and invisible, along the top edge (or the bottom one). A finger that
 *   goes down there and moves into the screen pulls the drawer after it.
 * - The drawer (Shade): the whole screen, dimmed, with the card of shortcuts coming out of that edge.
 *   Added once and kept hidden (no picture, no touches) while closed, so a pull follows the finger at once.
 *
 * Both are TYPE_SYSTEM_ALERT windows, over the app in front (Android Auto and CarPlay too). While the
 * rear camera may be showing (Camera), both windows are taken away.
 */
public final class DrawerService extends Service implements Shade.Host, PullStrip.Puller, Camera.Listener {
    static final String OPEN = "com.gen5w.drawer.OPEN";
    static final String RELOAD = "com.gen5w.drawer.RELOAD";
    static final String CLOSE = "com.gen5w.drawer.CLOSE";
    /** Open it, or close it when it is open (the star key's action, a held button). */
    static final String TOGGLE = "com.gen5w.drawer.TOGGLE";

    static final int TYPE = WindowManager.LayoutParams.TYPE_SYSTEM_ALERT;
    /** The pull area's share of its edge for left / center / right. */
    static final float AREA_SHARE = 1f / 3f;

    private static volatile String problem;
    private static volatile boolean running;
    /** It crashed CrashGuard.MAX times in this car start: no windows until the head unit restarts. */
    private static volatile boolean crashedOut;

    private WindowManager wm;
    private PullStrip strip;
    private WindowManager.LayoutParams stripLp;
    private boolean stripAdded;
    private Shade shade;
    private WindowManager.LayoutParams shadeLp;
    private boolean shadeAdded, shadeShown;
    /** The drawer is open: the pull area takes no touches (stripTouchable). */
    private boolean stripBlocked;
    private Camera camera;
    private Prefs prefs = new Prefs();
    /** Whether the windows are in the night colours (Ui.palette). */
    private boolean painted;
    /** The language the windows' words are in (L.code()), and the language choice last read from the settings (null before). */
    private String worded, langRead;
    private Catalog.Result catalog;
    private final List<Entry> shown = new ArrayList<Entry>();
    /** Where the pull area was put last (for the log). */
    private String placed;

    /** An open drawer nobody touches closes after the settings' time (it should not sit over the map), unless that is never. */
    private final Runnable idle = new Runnable() {
        public void run() {
            DLog.i("drawer closed: not touched for " + prefs.close + " s");
            shade.closeNow();
        }
    };

    private final BroadcastReceiver sys = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            // Home, another system dialog, the screen going off: the drawer goes
            if (shadeShown) shade.snapClosed();
        }
    };

    /** Starts the service (or hands it an action: OPEN, TOGGLE, RELOAD, CLOSE; null for none). */
    static void start(Context c, String action) {
        try {
            Intent i = new Intent(c, DrawerService.class);
            if (action != null) i.setAction(action);
            c.startService(i);
        } catch (Throwable t) {
            DLog.e("could not start the drawer", t);
        }
    }

    /** Why the drawer's windows could not be shown, or null (shown, or not tried yet). */
    static String problem() {
        return problem;
    }

    static boolean running() {
        return running;
    }

    static boolean crashedOut() {
        return crashedOut;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Store.init(this);
        L.init(this);
        running = true;
        DLog.i("drawer " + Version.NAME + " starting (pid " + Process.myPid() + ")");
        guard();
        writePid();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        // the car's day or night until the settings are read (apply() then follows their choice)
        painted = Ui.nightFor(this, prefs.theme);
        Ui.palette(painted);
        shade = new Shade(this, this);
        strip = new PullStrip(this, this);
        camera = new Camera(this, this);
        IntentFilter f = new IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(sys, f);
        camera.start();
        Bg.run(new Runnable() {
            public void run() {
                final Prefs p = Store.load();
                final Catalog.Result r = Catalog.cached();
                Bg.main(new Runnable() {
                    public void run() {
                        prefs = p;
                        catalog = r;
                        prefs.rename(r.moved);
                        apply();
                    }
                });
                // then what is installed now (a package may have come or gone since the last start)
                loadCatalog();
            }
        });
    }

    /** NEMESIS or HMG-API may still be starting when the drawer does: a list that missed one is asked for again, a few times. */
    private static final int RETRIES = 3;
    private static final long RETRY_MS = 60000;
    private int retries;
    private final Runnable retry = new Runnable() {
        public void run() {
            if (running) Bg.run(new Runnable() {
                public void run() {
                    loadCatalog();
                }
            });
        }
    };

    /** Reads what is installed (slow: on the Bg thread) and shows it. */
    private void loadCatalog() {
        final Catalog.Result now = Catalog.load(getApplicationContext());
        Bg.main(new Runnable() {
            public void run() {
                if (!running) return;
                catalog = now;
                // (Catalog.load moved the saved ones too)
                prefs.rename(now.moved);
                Icons.forget();
                apply();
                if (now.partial && retries < RETRIES) {
                    retries++;
                    DLog.i("the list missed a source: asked again in " + RETRY_MS / 1000 + " s (" + retries + " of " + RETRIES + ")");
                    Bg.mainLater(retry, RETRY_MS);
                }
            }
        });
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null ? null : i.getAction();
        if (TOGGLE.equals(a)) a = shadeShown && shade.isOpen() ? CLOSE : OPEN;
        if (OPEN.equals(a)) {
            if (camera.showingNow()) DLog.i("open asked while the camera may be showing: not opened");
            else if (shadeAdded) {
                showShade();
                shade.openNow();
            }
        } else if (CLOSE.equals(a)) {
            if (shadeShown) shade.closeNow();
        } else if (RELOAD.equals(a)) {
            reload();
        }
        return START_STICKY;
    }

    /** The settings changed (or HMG-API's mods did): read them again, and what is installed. */
    private void reload() {
        Bg.run(new Runnable() {
            public void run() {
                final Prefs p = Store.load();
                final Catalog.Result r = Catalog.cached();
                Bg.main(new Runnable() {
                    public void run() {
                        prefs = p;
                        catalog = r;
                        prefs.rename(r.moved);
                        Icons.forget();
                        apply();
                    }
                });
            }
        });
    }

    @Override
    public void onDestroy() {
        running = false;
        DLog.i("drawer stopping");
        camera.stop();
        try {
            unregisterReceiver(sys);
        } catch (Throwable ignored) {
        }
        Bg.cancel(idle);
        Bg.cancel(retry);
        removeStrip();
        removeShade();
        super.onDestroy();
    }

    /** The car switched its display between day and night (Android's night flag), among other things: follow it. */
    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        DLog.i("configuration changed: car display " + (Ui.carNight(c) ? "night" : "day"));
        apply();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    // ------------------------------------------------------------------ the windows

    /** The settings or the list changed: fill the card, put the pull area where the settings say. */
    private void apply() {
        if (!running) return;
        // the language chosen in the settings when the saved choice changed (the settings screen has put it in L
        // already, and an older read here must not undo it), else the same one again (the head unit's may have changed);
        // catalog is set with the settings' first read
        if (catalog != null && !prefs.lang.equals(langRead)) {
            langRead = prefs.lang;
            L.use(this, prefs.lang);
        } else {
            L.again(this);
        }
        if (!L.code().equals(worded)) {
            worded = L.code();
            shade.texts();
            strip.texts();
        }
        boolean night = Ui.nightFor(this, prefs.theme);
        Ui.palette(night);
        if (night != painted) {
            painted = night;
            DLog.i("colors: " + (night ? "night" : "day") + " (choice " + prefs.theme + ", car display "
                    + (Ui.carNight(getResources().getConfiguration()) ? "night" : "day") + ")");
            shade.paint();
            strip.invalidate();
        }
        shown.clear();
        List<Drawable> icons = new ArrayList<Drawable>();
        if (catalog != null) {
            for (Entry e : Catalog.pick(catalog, prefs.shortcuts)) {
                if (!e.openable()) continue;
                shown.add(e);
                icons.add(Icons.of(this, e, Ui.dp(this, TileView.ICON_DP)));
            }
        }
        // moved to the other edge: an open drawer closes first
        if (prefs.bottom() != shade.bottom() && shadeShown) shade.snapClosed();
        shade.fill(shown, icons, prefs.area, prefs.bottom());
        if (!camera.on()) addShade();
        placeStrip();
    }

    private void addShade() {
        if (shadeAdded || !running || crashedOut || camera.on()) return;
        shadeLp = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, TYPE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT);
        shadeLp.gravity = Gravity.TOP | Gravity.LEFT;
        shadeLp.setTitle("Drawer");
        shade.setVisibility(View.GONE);
        try {
            wm.addView(shade, shadeLp);
            shadeAdded = true;
            problem = null;
            DLog.i("drawer window added (type " + TYPE + ")");
        } catch (Throwable t) {
            problem = String.valueOf(t.getMessage() != null ? t.getMessage() : t);
            DLog.e("drawer window refused", t);
        }
    }

    private void showShade() {
        if (!shadeAdded || shadeShown) return;
        shadeShown = true;
        shade.setVisibility(View.VISIBLE);
        shadeLp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        update(shade, shadeLp);
    }

    private void hideShade() {
        if (!shadeAdded || !shadeShown) return;
        shadeShown = false;
        shade.setVisibility(View.GONE);
        shadeLp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        update(shade, shadeLp);
    }

    /** The drawer's window taken away altogether (the camera may be showing, or the service ends). */
    private void removeShade() {
        if (!shadeAdded) return;
        shadeShown = false;
        shade.setVisibility(View.GONE);
        try {
            wm.removeViewImmediate(shade);
        } catch (Throwable ignored) {
        }
        shadeAdded = false;
        DLog.i("drawer window removed");
    }

    /**
     * The pull area is above the drawer's window: once the drawer is open it must not take the touches
     * meant for the drawer (it would hide the top of the card and the gear), so it only takes touches
     * while the drawer is closed or being pulled.
     */
    private void stripTouchable(boolean yes) {
        stripBlocked = !yes;
        if (stripLp == null || !stripAdded) return;
        if (yes) stripLp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        else stripLp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        update(strip, stripLp);
    }

    private void update(View v, WindowManager.LayoutParams lp) {
        try {
            wm.updateViewLayout(v, lp);
        } catch (Throwable t) {
            DLog.e("window update", t);
        }
    }

    /** The pull area: there unless it is off or the camera may be showing; along the edge and the part of it the settings say. */
    private void placeStrip() {
        if (!running || !prefs.on || camera.on() || !shadeAdded) {
            removeStrip();
            return;
        }
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int w = "full".equals(prefs.area) ? WindowManager.LayoutParams.MATCH_PARENT : Math.round(dm.widthPixels * AREA_SHARE);
        int h = Ui.dp(this, Prefs.AREA_DP);
        int g = (prefs.bottom() ? Gravity.BOTTOM : Gravity.TOP)
                | ("left".equals(prefs.area) ? Gravity.LEFT : "right".equals(prefs.area) ? Gravity.RIGHT : Gravity.CENTER_HORIZONTAL);
        String where = prefs.edge + " " + prefs.area + ", " + Prefs.AREA_DP + " dp (" + h + " px)";
        if (stripLp == null) {
            stripLp = new WindowManager.LayoutParams(w, h, TYPE,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            stripLp.setTitle("DrawerPullArea");
        }
        stripLp.width = w;
        stripLp.height = h;
        stripLp.gravity = g;
        stripLp.x = 0;
        stripLp.y = 0;
        if (stripBlocked) stripLp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        else stripLp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        strip.setHandle(prefs.handle);
        strip.setEdge(prefs.bottom());
        try {
            if (stripAdded) {
                wm.updateViewLayout(strip, stripLp);
                if (!where.equals(placed)) DLog.i("pull area moved: " + where);
            } else {
                wm.addView(strip, stripLp);
                stripAdded = true;
                DLog.i("pull area added: " + where);
            }
            placed = where;
        } catch (Throwable t) {
            problem = String.valueOf(t.getMessage() != null ? t.getMessage() : t);
            DLog.e("pull area refused", t);
        }
    }

    private void removeStrip() {
        if (!stripAdded) return;
        try {
            wm.removeViewImmediate(strip);
        } catch (Throwable ignored) {
        }
        stripAdded = false;
        DLog.i("pull area removed");
    }

    // ------------------------------------------------------------------ PullStrip.Puller

    public void begin() {
        if (camera.showingNow()) return;
        Bg.cancel(idle);
        showShade();
    }

    public void drag(float y) {
        if (shadeShown) shade.dragTo(y);
    }

    public void end(float vy) {
        if (shadeShown) shade.release(vy);
    }

    // ------------------------------------------------------------------ Shade.Host

    public void open(Entry e) {
        shade.closeNow();
        Launcher.open(this, e);
    }

    public void settings() {
        shade.closeNow();
        try {
            startActivity(new Intent(this, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable t) {
            DLog.e("settings", t);
        }
    }

    public void opened() {
        stripTouchable(false);
        touched();
    }

    public void touched() {
        Bg.cancel(idle);
        if (shadeShown && prefs.close > 0) Bg.mainLater(idle, prefs.close * 1000L);
    }

    public void closed() {
        Bg.cancel(idle);
        hideShade();
        stripTouchable(true);
    }

    // ------------------------------------------------------------------ Camera.Listener

    public void camera(boolean on) {
        if (on) {
            // both windows go at once: nothing of the drawer is left on screen while the camera may show
            Bg.cancel(idle);
            removeStrip();
            if (shadeShown) shade.snapClosed();
            removeShade();
            stripBlocked = false;
        } else {
            addShade();
            placeStrip();
        }
    }

    /**
     * Records each crash of this process (before Android ends it), and stays without windows once it
     * has crashed CrashGuard.MAX times in CrashGuard.WINDOW_MS of this car start (graceful failure: a
     * broken drawer never keeps coming back over the screen).
     */
    private void guard() {
        String boot = Store.read(new File("/proc/sys/kernel/random/boot_id"), 128);
        File f = new File(Store.dir(), "crashes.txt");
        int n = CrashGuard.recent(Store.read(f, 16 * 1024), boot, SystemClock.elapsedRealtime());
        if (n >= CrashGuard.MAX) {
            crashedOut = true;
            DLog.i("crashed " + n + " times in the last " + CrashGuard.WINDOW_MS / 60000 + " min: no windows until the head unit restarts");
        }
        Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        if (!(prev instanceof Recorder)) Thread.setDefaultUncaughtExceptionHandler(new Recorder(prev, f, boot));
    }

    /** Writes the crash down at once (on the crashing thread: the process ends right after), then lets Android end it. */
    static final class Recorder implements Thread.UncaughtExceptionHandler {
        private final Thread.UncaughtExceptionHandler prev;
        private final File file;
        private final String boot;

        Recorder(Thread.UncaughtExceptionHandler prev, File file, String boot) {
            this.prev = prev;
            this.file = file;
            this.boot = boot;
        }

        public void uncaughtException(Thread t, Throwable e) {
            try {
                Store.write(file, CrashGuard.add(Store.read(file, 16 * 1024), boot, SystemClock.elapsedRealtime()));
                java.io.StringWriter w = new java.io.StringWriter();
                e.printStackTrace(new java.io.PrintWriter(w));
                Store.write(new File(file.getParentFile(), "crash.txt"), "thread " + t.getName() + "\n" + w);
            } catch (Throwable ignored) {
            }
            if (prev != null) prev.uncaughtException(t, e);
        }
    }

    /** For the keeper (bin/keep.sh): it starts the drawer again if this process is gone. */
    private void writePid() {
        Store.write(new File(Store.dir(), "service.pid"), Process.myPid() + "\n");
    }
}
