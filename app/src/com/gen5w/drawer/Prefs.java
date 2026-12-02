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
 *   area=center | left | right | full   (where along the top edge a pull starts)
 *   area_dp=10                          (how far down from the top edge a pull may start)
 *   handle=0 | 1                        (a faint bar shows where to pull)
 *   on=1 | 0                            (the pull area is there at all)
 *   theme=auto | day | night            (colours: auto follows the car's day/night display)
 */
final class Prefs {
    /** The most shortcuts in the drawer. */
    static final int MAX = 6;
    static final String[] AREAS = {"left", "center", "right", "full"};
    static final int AREA_DP_MIN = 6, AREA_DP_MAX = 24, AREA_DP_DEFAULT = 10;
    static final String[] THEMES = {"auto", "day", "night"};

    final List<String> shortcuts = new ArrayList<String>();
    String area = "center";
    int areaDp = AREA_DP_DEFAULT;
    boolean handle = false;
    boolean on = true;
    String theme = "auto";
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
            } else if (k.equals("area")) {
                for (String a : AREAS) if (a.equals(v)) p.area = v;
            } else if (k.equals("area_dp")) {
                try {
                    p.areaDp = Math.max(AREA_DP_MIN, Math.min(AREA_DP_MAX, Integer.parseInt(v)));
                } catch (NumberFormatException ignored) {
                }
            } else if (k.equals("handle")) {
                p.handle = v.equals("1");
            } else if (k.equals("on")) {
                p.on = !v.equals("0");
            } else if (k.equals("theme")) {
                for (String t : THEMES) if (t.equals(v)) p.theme = v;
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
        sb.append("\narea=").append(area);
        sb.append("\narea_dp=").append(areaDp);
        sb.append("\nhandle=").append(handle ? 1 : 0);
        sb.append("\non=").append(on ? 1 : 0);
        sb.append("\ntheme=").append(theme);
        for (Map.Entry<String, String> e : rest.entrySet()) sb.append('\n').append(e.getKey()).append('=').append(e.getValue());
        return sb.append('\n').toString();
    }

    /** Night colours for a theme choice: "day" and "night" as they say, anything else as the car's display (carNight). */
    static boolean night(String theme, boolean carNight) {
        if ("day".equals(theme)) return false;
        if ("night".equals(theme)) return true;
        return carNight;
    }

    /** Adds a shortcut at the end; false when the drawer is full or it is already there. */
    boolean add(String key) {
        if (shortcuts.contains(key) || shortcuts.size() >= MAX || key.indexOf(',') >= 0 || key.indexOf('\n') >= 0) return false;
        shortcuts.add(key);
        return true;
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
}
