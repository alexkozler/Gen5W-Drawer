package com.gen5w.drawer;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * A shortcut's icon, best first: the package's own icon file (NEMESIS favicon, HMG-API mod icon), a
 * car screen's own icon, the Android app's own launcher icon (when it has one), else the stand-in letter
 * (Letter).
 */
final class Icons {
    /** NEMESIS shows the generic icon for anything bigger; so does the drawer. */
    static final long MAX_FILE = 256 * 1024;

    /** By the entry's key and the size asked for; a null value: it has no icon of its own (the letter). */
    private static final Map<String, Drawable> cache = new HashMap<String, Drawable>();

    private Icons() {}

    static synchronized void forget() {
        cache.clear();
    }

    /**
     * Safe on any thread. Every call gives a drawable of its own (two views sharing one would share its
     * bounds: the drawer's tile and the settings list draw the same shortcut at other sizes), over the
     * bitmap read once per entry and size.
     */
    static synchronized Drawable of(Context c, Entry e, int sizePx) {
        String k = e.key + "@" + sizePx;
        Drawable d;
        if (cache.containsKey(k)) {
            d = cache.get(k);
        } else {
            d = file(c, e.iconFile, sizePx);
            // a car app's screens can each have their own icon
            if (d == null && e.source == Entry.CAR) d = activity(c, e.component);
            if (d == null) d = app(c, e.pkg);
            cache.put(k, d);
        }
        if (d == null) return new LetterDrawable(e.name);
        Drawable.ConstantState cs = d.getConstantState();
        return cs != null ? cs.newDrawable(c.getResources()) : d;
    }

    private static Drawable file(Context c, String path, int sizePx) {
        if (path == null) return null;
        try {
            File f = new File(path);
            if (!f.isFile() || f.length() == 0 || f.length() > MAX_FILE) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, o);
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int sample = 1;
            while (Math.min(o.outWidth, o.outHeight) / (sample * 2) >= sizePx) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap b = BitmapFactory.decodeFile(path, o);
            return b == null ? null : new BitmapDrawable(c.getResources(), b);
        } catch (Throwable t) {
            DLog.w("icon " + path + ": " + t);
            return null;
        }
    }

    /** The activity's own icon (else its app's), only when it has one. */
    private static Drawable activity(Context c, String component) {
        ComponentName cn = component == null ? null : ComponentName.unflattenFromString(component);
        if (cn == null) return null;
        try {
            PackageManager pm = c.getPackageManager();
            ActivityInfo ai = pm.getActivityInfo(cn, 0);
            if (ai.getIconResource() == 0) return null;
            return ai.loadIcon(pm);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The app's own icon, only when it has one (the system's default icon would hide the letter). */
    private static Drawable app(Context c, String pkg) {
        if (pkg == null) return null;
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            if (ai.icon == 0) return null;
            return pm.getApplicationIcon(ai);
        } catch (Throwable t) {
            return null;
        }
    }
}
