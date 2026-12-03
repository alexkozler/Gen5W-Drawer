package com.gen5w.drawer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Tidies what NEMESIS and HMG-API list before the drawer offers it. Pure Java (no Android classes), so
 * tests/java runs it on a PC.
 *
 * - HMG-API comes as a NEMESIS package too ("hmgapi", and "hmgapi.<mod>" for each mod), whose only app is
 *   a script that opens HMG-API's app. With HMG-API's app listed itself, those are left out.
 * - A NEMESIS package with the same name (any case) as an HMG-API screen is left out: HMG-API's is kept.
 * - What has nothing to open is left out: an HMG-API mod with settings only (they are in HMG-API's app,
 *   Mods tab) and a NEMESIS package with no app, launch script or instance service (one that only
 *   changes how something else works). A package whose descriptor could not be read stays: it may open.
 *
 * A shortcut saved for one that is left out moves to the one that stands in for it (moved: old key to
 * new key; Prefs.rename), in the same place in the drawer.
 */
final class Dedupe {
    private Dedupe() {}

    /**
     * NEMESIS's entries, then HMG-API's, tidied. moved gets old key to new key for each one left out that
     * something stands in for; notes gets a line for the log for each one left out.
     */
    static List<Entry> merge(List<Entry> nemesis, List<Entry> hmgapi, Map<String, String> moved, List<String> notes) {
        boolean app = false;
        for (Entry e : hmgapi) if (e.key.equals(HmgApi.APP_KEY) && e.openable()) app = true;

        List<Entry> hm = new ArrayList<Entry>();
        Set<String> hmKeys = new HashSet<String>();
        Map<String, String> byName = new HashMap<String, String>();
        for (Entry e : hmgapi) {
            if (!e.key.equals(HmgApi.APP_KEY) && e.tab >= 0) {
                notes.add(e.key + " left out: settings only (in HMG-API's app, Mods tab)");
                if (app) moved.put(e.key, HmgApi.APP_KEY);
                continue;
            }
            if (!e.openable()) {
                notes.add(e.key + " left out: nothing to open");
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
                String to = mod != null && hmKeys.contains(mod) ? mod : HmgApi.APP_KEY;
                moved.put(e.key, to);
                notes.add(e.key + " left out: HMG-API's own (" + to + " is listed)");
                continue;
            }
            String twin = byName.get(name(e.name));
            if (twin != null) {
                moved.put(e.key, twin);
                notes.add(e.key + " left out: the same name as " + twin);
                continue;
            }
            if (!e.openable()) {
                notes.add(e.key + " left out: nothing to open (no app, launch script or instance service)");
                continue;
            }
            if (keys.add(e.key)) out.add(e);
        }
        out.addAll(hm);
        return out;
    }

    /** A name compared without case and extra spaces. */
    static String name(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
