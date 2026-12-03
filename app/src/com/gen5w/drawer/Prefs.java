package com.gen5w.drawer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The drawer's settings, as a small key=value text (settings.txt, Store). Pure Java (no Android
 * classes), so tests/java runs it on a PC. Unknown keys are kept, so an older version reading a newer
 * file does not lose what it does not know.
 *
 *   shortcuts=nemesis:eqengine,hmgapi:com.example.mod,app:com.foo/com.foo.Main  (in drawer order)
 *   edge=top | bottom                   (the drawer comes down from the top edge, or up from the bottom)
 *   area=center | left | right | full   (where along that edge a pull starts)
 *   handle=0 | 1                        (a faint bar shows where to pull)
 *   on=1 | 0                            (the pull area is there at all)
 *   theme=auto | day | night            (colors: auto follows the car's day/night display)
 *   close=8 | 12 | 20 | 0               (an open drawer nobody touches closes after this many seconds; 0 never)
 *   lang= | en | ko | fr | es           (0.3.2: the language chosen in the settings; empty: the head unit's)
 *   lang_asked=0 | 1                    (0.3.2: the settings asked for a language the first time they opened)
 *
 * Before 0.2 the pull area's height was a setting too (area_dp=6..24): it is 16 dp now, the only one that
 * worked well in the car, and an old area_dp line is dropped.
 */
final class Prefs {
    /** The most shortcuts in the drawer. */
    static final int MAX = 6;
    static final String[] EDGES = {"top", "bottom"};
    static final String[] AREAS = {"left", "center", "right", "full"};
    /** How far into the screen from its edge a pull may start (dp). */
    static final int AREA_DP = 16;
    static final String[] THEMES = {"auto", "day", "night"};
    /** The auto close times offered (seconds; 0 is never), and the default. */
    static final int[] CLOSES = {8, 12, 20, 0};
    static final int CLOSE_DEFAULT = 8;
    /** The languages the drawer has (app/res/values-<code>/; L), English first. */
    static final String[] LANGS = {"en", "ko", "fr", "es"};

    final List<String> shortcuts = new ArrayList<String>();
    String edge = "top";
    String area = "center";
    boolean handle = false;
    boolean on = true;
    String theme = "auto";
    int close = CLOSE_DEFAULT;
    /** One of LANGS, or "" for the head unit's language. */
    String lang = "";
    boolean langAsked;
    /** Lines this version does not know, kept as they were. */
    private final Map<String, String> rest = new LinkedHashMap<String, String>();

    static Prefs parse(String text) {
        Prefs p = new Prefs();
        if (text == null) return p;
        for (String raw : text.split("\n")) {
            String line = raw.trim();
            if (line.length() == 0 || line.charAt(0) == '#') continue;
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq).trim(), v = line.substring(eq + 1).trim();
            if (k.equals("shortcuts")) {
                for (String s : v.split(",")) {
                    s = s.trim();
                    if (s.length() > 0 && !p.shortcuts.contains(s) && p.shortcuts.size() < MAX) p.shortcuts.add(s);
                }
            } else if (k.equals("edge")) {
                for (String e : EDGES) if (e.equals(v)) p.edge = v;
            } else if (k.equals("area")) {
                for (String a : AREAS) if (a.equals(v)) p.area = v;
            } else if (k.equals("area_dp")) {
                // (before 0.2: the height is fixed now)
            } else if (k.equals("handle")) {
                p.handle = v.equals("1");
            } else if (k.equals("on")) {
                p.on = !v.equals("0");
            } else if (k.equals("theme")) {
                for (String t : THEMES) if (t.equals(v)) p.theme = v;
            } else if (k.equals("close")) {
                for (int c : CLOSES) if (("" + c).equals(v)) p.close = c;
            } else if (k.equals("lang")) {
                p.lang = knownLang(v) ? v : "";
            } else if (k.equals("lang_asked")) {
                p.langAsked = v.equals("1");
            } else {
                p.rest.put(k, v);
            }
        }
        return p;
    }

    String format() {
        StringBuilder sb = new StringBuilder();
        sb.append("shortcuts=");
        for (int i = 0; i < shortcuts.size(); i++) sb.append(i == 0 ? "" : ",").append(shortcuts.get(i));
        sb.append("\nedge=").append(edge);
        sb.append("\narea=").append(area);
        sb.append("\nhandle=").append(handle ? 1 : 0);
        sb.append("\non=").append(on ? 1 : 0);
        sb.append("\ntheme=").append(theme);
        sb.append("\nclose=").append(close);
        sb.append("\nlang=").append(lang);
        sb.append("\nlang_asked=").append(langAsked ? 1 : 0);
        for (Map.Entry<String, String> e : rest.entrySet()) sb.append('\n').append(e.getKey()).append('=').append(e.getValue());
        return sb.append('\n').toString();
    }

    static boolean knownLang(String k) {
        for (String x : LANGS) if (x.equals(k)) return true;
        return false;
    }

    boolean bottom() {
        return "bottom".equals(edge);
    }

    /** Night colors for a theme choice: "day" and "night" as they say, anything else as the car's display (carNight). */
    static boolean night(String theme, boolean carNight) {
        if ("day".equals(theme)) return false;
        if ("night".equals(theme)) return true;
        return carNight;
    }

    /** Adds a shortcut at the end; false when the drawer is full or it is already there. */
    boolean add(String key) {
        return !shortcuts.contains(key) && place(key, shortcuts.size());
    }

    void remove(String key) {
        shortcuts.remove(key);
    }

    /** Moves a shortcut by one place (-1 earlier, +1 later); false when it cannot move. */
    boolean move(String key, int by) {
        int i = shortcuts.indexOf(key), j = i + by;
        if (i < 0 || j < 0 || j >= shortcuts.size()) return false;
        shortcuts.set(i, shortcuts.get(j));
        shortcuts.set(j, key);
        return true;
    }

    /**
     * Puts a shortcut at place at (0 first) in the drawer as it is now, counting the shortcut itself where it
     * is (a drop between two rows): one already there moves, a new one is added when there is room. False
     * when nothing changed.
     */
    boolean place(String key, int at) {
        if (key == null || key.length() == 0 || key.indexOf(',') >= 0 || key.indexOf('\n') >= 0) return false;
        int i = shortcuts.indexOf(key);
        if (i < 0 && shortcuts.size() >= MAX) return false;
        at = Math.max(0, Math.min(shortcuts.size(), at));
        if (i >= 0) {
            // taken out first: the places after it move up one
            if (at > i) at--;
            if (at == i) return false;
            shortcuts.remove(i);
        }
        shortcuts.add(at, key);
        return true;
    }

    /**
     * Saved shortcuts for things now listed under another key (Dedupe: a duplicate left out) take that key,
     * in the same place; one whose new key is already in the drawer goes. True when anything changed.
     */
    boolean rename(Map<String, String> moved) {
        if (moved == null || moved.isEmpty()) return false;
        List<String> now = new ArrayList<String>();
        for (String k : shortcuts) {
            String to = moved.containsKey(k) ? moved.get(k) : k;
            if (to != null && !now.contains(to)) now.add(to);
        }
        if (now.equals(shortcuts)) return false;
        shortcuts.clear();
        shortcuts.addAll(now);
        return true;
    }
}
