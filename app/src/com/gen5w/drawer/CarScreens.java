package com.gen5w.drawer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Which of the car's own screens the drawer offers: the activities with a launcher icon in the apps
 * installed with the system. They differ between cars and software versions, so they are picked by rules
 * that hold on any of them, never by their names. Pure Java (no Android classes), so tests/java runs it on
 * a PC.
 *
 * Left out: popups and dialogs (an activity named so: they belong to a moment, "storage full" and the
 * like), ones with no name or a class name for one, and Android's developer tools. Where a name repeats
 * (an app with several screens under one name), each says which it is, its activity's name, on its second
 * line in the settings.
 */
final class CarScreens {
    /** Android's developer tools: settings that are not for the road. */
    static final String DEV_TOOLS = "com.android.development";

    /** One activity Android lists with a launcher icon. */
    static final class Found {
        final String pkg, cls, label;

        Found(String pkg, String cls, String label) {
            this.pkg = pkg;
            this.cls = cls;
            this.label = label == null ? "" : label.trim();
        }

        String component() {
            return pkg + "/" + cls;
        }
    }

    private CarScreens() {}

    /** Why one is not offered ("a popup"), or null when it is. */
    static String why(Found f) {
        if (f.label.length() == 0) return "no name";
        if (f.label.indexOf(' ') < 0 && dots(f.label) >= 2) return "a class name for a name";
        String s = simple(f.cls).toLowerCase(Locale.ROOT);
        if (s.contains("popup") || s.contains("dialog")) return "a popup";
        if (DEV_TOOLS.equals(f.pkg)) return "developer tools";
        return null;
    }

    /** The ones offered, sorted by name; leftOut (may be null) counts the others by why. */
    static List<Entry> pick(List<Found> found, Map<String, Integer> leftOut) {
        List<Found> kept = new ArrayList<Found>();
        Set<String> seen = new HashSet<String>();
        for (Found f : found) {
            if (f == null || f.pkg == null || f.cls == null || f.pkg.length() == 0 || f.cls.length() == 0 || !seen.add(f.component())) continue;
            String w = why(f);
            if (w == null) {
                kept.add(f);
            } else if (leftOut != null) {
                leftOut.put(w, (leftOut.containsKey(w) ? leftOut.get(w) : 0) + 1);
            }
        }
        Map<String, Integer> names = new HashMap<String, Integer>(), details = new HashMap<String, Integer>();
        for (Found f : kept) {
            String n = Dedupe.name(f.label);
            bump(names, n);
            bump(details, n + "\n" + detail(f.cls));
        }
        List<Entry> out = new ArrayList<Entry>();
        for (Found f : kept) {
            String n = Dedupe.name(f.label), which = "";
            if (names.get(n) > 1) {
                which = detail(f.cls);
                if (details.get(n + "\n" + which) > 1) which = last(f.pkg) + " " + which;
            }
            out.add(new Entry("car:" + f.component(), Entry.CAR, f.label, which, f.component(), null, true, f.pkg, null));
        }
        Collections.sort(out, new Comparator<Entry>() {
            public int compare(Entry a, Entry b) {
                int c = Dedupe.name(a.name).compareTo(Dedupe.name(b.name));
                if (c == 0) c = a.version.compareTo(b.version);
                return c != 0 ? c : a.key.compareTo(b.key);
            }
        });
        return out;
    }

    /** Which of several by one name: "com.x.ui.MusicActivity" is "Music", an inner class "A$Main" is "Main". */
    static String detail(String cls) {
        String s = simple(cls);
        int d = s.lastIndexOf('$');
        if (d >= 0 && d < s.length() - 1) s = s.substring(d + 1);
        if (s.length() > 8 && s.endsWith("Activity")) s = s.substring(0, s.length() - 8);
        return s;
    }

    static String simple(String cls) {
        return last(cls);
    }

    private static String last(String dotted) {
        int d = dotted.lastIndexOf('.');
        return d < 0 ? dotted : dotted.substring(d + 1);
    }

    private static int dots(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '.') n++;
        return n;
    }

    private static void bump(Map<String, Integer> m, String k) {
        m.put(k, (m.containsKey(k) ? m.get(k) : 0) + 1);
    }
}
