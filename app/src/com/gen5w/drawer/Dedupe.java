package com.gen5w.drawer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Tidies what NEMESIS, HMG-API and Android list before the drawer offers it. Pure Java (no Android
 * classes), so tests/java runs it on a PC.
 *
 * - HMG-API comes as a NEMESIS package too ("hmgapi", and "hmgapi.<mod>" for each mod), whose only app is
 *   a script that opens HMG-API's app. With HMG-API's app listed itself, those are left out.
 * - A NEMESIS package with the same name (any case) as an HMG-API screen is left out: HMG-API's is kept.
 * - What has nothing to open is left out: an HMG-API mod with settings only (they are in HMG-API's app,
 *   Mods tab) and a NEMESIS package with no app, launch script or instance service (one that only
 *   changes how something else works). A package whose descriptor could not be read stays: it may open.
 * - Of two that open the same screen the same way (an HMG-API mod's menu tile for NEMESIS Manager, say),
 *   the first is kept: NEMESIS's, then HMG-API's, then apps, then the car's own.
 *
 * A shortcut saved for one that is left out moves to the one that stands in for it (moved: old key to
 * new key; Prefs.rename), in the same place in the drawer; when that one is left out too, on to the one
 * kept.
 */
final class Dedupe {
    private Dedupe() {}

    /**
     * Everything the drawer offers, one of each: NEMESIS's entries, then HMG-API's, then the others (apps
     * and the car's screens). moved gets old key to new key for each one left out that something stands in
     * for; notes gets a line for the log for each one left out.
     */
    static List<Entry> tidy(List<Entry> nemesis, List<Entry> hmgapi, List<Entry> others, Map<String, String> moved, List<String> notes) {
        List<String[]> left = new ArrayList<String[]>();
        List<Entry> all = merge(nemesis, hmgapi, moved, left);
        all.addAll(others);
        List<Entry> out = sameScreen(all, moved, left);
        settle(moved);
        for (String[] l : left) notes.add(l[0] + " left out: " + l[1] + (moved.containsKey(l[0]) ? " (" + moved.get(l[0]) + " stands in)" : ""));
        return out;
    }

    /** NEMESIS's entries, then HMG-API's, without HMG-API's own NEMESIS packages, twins and what opens nothing. */
    private static List<Entry> merge(List<Entry> nemesis, List<Entry> hmgapi, Map<String, String> moved, List<String[]> left) {
        boolean app = false;
        for (Entry e : hmgapi) if (e.key.equals(HmgApi.APP_KEY) && e.openable()) app = true;

        List<Entry> hm = new ArrayList<Entry>();
        Set<String> hmKeys = new HashSet<String>();
        Map<String, String> byName = new HashMap<String, String>();
        for (Entry e : hmgapi) {
            if (!e.key.equals(HmgApi.APP_KEY) && e.tab >= 0) {
                left.add(new String[] {e.key, "settings only (in HMG-API's app, Mods tab)"});
                if (app) moved.put(e.key, HmgApi.APP_KEY);
                continue;
            }
            if (!e.openable()) {
                left.add(new String[] {e.key, "nothing to open"});
                continue;
            }
            if (!hmKeys.add(e.key)) continue;
            hm.add(e);
            String n = name(e.name);
            if (!byName.containsKey(n)) byName.put(n, e.key);
        }

        List<Entry> out = new ArrayList<Entry>();
        Set<String> keys = new HashSet<String>();
        for (Entry e : nemesis) {
            String id = e.key.startsWith("nemesis:") ? e.key.substring("nemesis:".length()) : "";
            if (app && (id.equals("hmgapi") || id.startsWith("hmgapi."))) {
                String mod = id.startsWith("hmgapi.") ? "hmgapi:" + id.substring("hmgapi.".length()) : null;
                moved.put(e.key, mod != null && hmKeys.contains(mod) ? mod : HmgApi.APP_KEY);
                left.add(new String[] {e.key, "HMG-API's own"});
                continue;
            }
            String twin = byName.get(name(e.name));
            if (twin != null) {
                moved.put(e.key, twin);
                left.add(new String[] {e.key, "the same name as an HMG-API screen"});
                continue;
            }
            if (!e.openable()) {
                left.add(new String[] {e.key, "nothing to open (no app, launch script or instance service)"});
                continue;
            }
            if (keys.add(e.key)) out.add(e);
        }
        out.addAll(hm);
        return out;
    }

    /** The first of each key, and of each screen opened the same way (one activity, no launch script, no tab). */
    private static List<Entry> sameScreen(List<Entry> in, Map<String, String> moved, List<String[]> left) {
        List<Entry> out = new ArrayList<Entry>();
        Set<String> keys = new HashSet<String>();
        Map<String, String> screens = new HashMap<String, String>();
        for (Entry e : in) {
            if (!keys.add(e.key)) continue;
            boolean plain = e.component != null && e.launchId == null && e.tab < 0;
            String first = plain ? screens.get(e.component) : null;
            if (first != null) {
                moved.put(e.key, first);
                left.add(new String[] {e.key, "opens the same screen"});
                continue;
            }
            if (plain) screens.put(e.component, e.key);
            out.add(e);
        }
        return out;
    }

    /** A key moved to one that was itself left out goes on to the one kept (at most as many steps as moves). */
    private static void settle(Map<String, String> moved) {
        for (Map.Entry<String, String> m : moved.entrySet()) {
            String to = m.getValue();
            for (int i = 0; i < moved.size() && moved.containsKey(to) && !to.equals(m.getKey()); i++) to = moved.get(to);
            m.setValue(to);
        }
    }

    /** A name compared without case and extra spaces. */
    static String name(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
