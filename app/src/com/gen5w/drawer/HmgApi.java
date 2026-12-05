package com.gen5w.drawer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What HMG-API has installed, read without root the way HMG-API publishes it (HMG-API 1.1 source:
 * engine/LiveState.java): /data/hmgapi/public/state.json (world-readable) lists every mod with
 * "enabled" and "version", and each mod's folder has a readable mod.json with its name and the
 * screens it offers (provides.launcher, provides.star_key). Mods' icon files stay root-only, so the
 * drawer uses the activity's own icon or the letter. Pure Java, so tests/java runs it on a PC.
 */
final class HmgApi {
    static final String STATE = "/data/hmgapi/public/state.json";
    static final String MODS = "/data/hmgapi/mods/";
    /** After every change HMG-API broadcasts this. */
    static final String CHANGED = "hmgapi.intent.action.STATE_CHANGED";
    /** HMG-API's own app (MAIN without LAUNCHER); its int extra "tab": 0 Mods, 1 Settings, 2 Car Report, 3 Logs. */
    static final String APP_PKG = "hmgapi.app";
    static final String APP = "hmgapi.app/hmgapi.app.MainActivity";
    static final String APP_KEY = "hmgapi:app";

    interface ModFiles {
        /** The mod's mod.json, or null when it cannot be read. */
        String read(String id);
    }

    private HmgApi() {}

    /**
     * Whether this HMG-API stands alone, without NEMESIS: 2.0.0 and later. appVersion is its app's
     * versionName (hmgapi.app), which is HMG-API's version ("1.1.0"); unknown or unreadable: false.
     */
    static boolean standalone(String appVersion) {
        if (appVersion == null) return false;
        String v = appVersion.trim();
        if (v.startsWith("v") || v.startsWith("V")) v = v.substring(1);
        int major = 0, i = 0;
        while (i < v.length() && i < 6 && v.charAt(i) >= '0' && v.charAt(i) <= '9') major = major * 10 + (v.charAt(i++) - '0');
        return i > 0 && major >= 2;
    }

    /** A mod id as HMG-API allows it: [a-z0-9][a-z0-9-]{0,63}. */
    static boolean validId(String id) {
        if (id == null || id.length() == 0 || id.length() > 64) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean ok = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || (i > 0 && c == '-');
            if (!ok) return false;
        }
        return true;
    }

    /** "pkg" + ".Main" -> "pkg/pkg.Main"; "pkg" + "a.b.Main" -> "pkg/a.b.Main"; null when either is missing. */
    static String component(String pkg, String cls) {
        if (pkg == null || cls == null || pkg.length() == 0 || cls.length() == 0) return null;
        return pkg + "/" + (cls.startsWith(".") ? pkg + cls : cls);
    }

    /**
     * The entries for the enabled mods (one per screen a mod offers; a mod with none opens HMG-API's
     * Mods tab, where its settings are), HMG-API's own app first when it is installed (appThere).
     * selfId: the drawer's own mod, left out.
     */
    /** Whether state.json was read whole: an object with "mods" (false while HMG-API is still writing it, say). */
    static boolean readable(String stateJson) {
        Map<String, Object> st = Json.object(Json.parse(stateJson));
        return st != null && Json.object(st.get("mods")) != null;
    }

    static List<Entry> entries(String stateJson, ModFiles files, String selfId, boolean appThere) {
        List<Entry> out = new ArrayList<Entry>();
        if (appThere) out.add(new Entry(APP_KEY, Entry.HMGAPI, "HMG-API", "", APP, null, true, -1, APP_PKG, null));
        Map<String, Object> st = Json.object(Json.parse(stateJson));
        Map<String, Object> mods = st == null ? null : Json.object(st.get("mods"));
        if (mods == null) return out;
        for (Map.Entry<String, Object> m : mods.entrySet()) {
            String id = m.getKey();
            Map<String, Object> s = Json.object(m.getValue());
            if (!validId(id) || id.equals(selfId) || s == null || !Boolean.TRUE.equals(s.get("enabled"))) continue;
            String version = Json.str(s, "version");
            Map<String, Object> mj = files == null ? null : Json.object(Json.parse(files.read(id)));
            String name = mj == null ? null : Json.str(mj, "name");
            if (name == null || name.trim().length() == 0) name = id;
            if (version == null && mj != null) version = Json.str(mj, "version");
            Map<String, Object> prov = mj == null ? null : Json.object(mj.get("provides"));
            List<Entry> screens = new ArrayList<Entry>();
            List<Object> launcher = prov == null ? null : Json.array(prov.get("launcher"));
            if (launcher != null) {
                for (int i = 0; i < launcher.size(); i++) {
                    Map<String, Object> l = Json.object(launcher.get(i));
                    if (l == null) continue;
                    String pkg = Json.str(l, "package"), comp = component(pkg, Json.str(l, "class"));
                    if (comp == null) continue;
                    String title = Json.str(l, "title");
                    String icon = Json.str(l, "icon");
                    screens.add(screen(id, Json.str(l, "id"), i, screens.isEmpty(), title != null ? title : name, version, comp, pkg, icon));
                }
            }
            // no menu tile: the screens it offers on the star key
            List<Object> star = prov == null || !screens.isEmpty() ? null : Json.array(prov.get("star_key"));
            if (star != null) {
                for (int i = 0; i < star.size(); i++) {
                    Map<String, Object> k = Json.object(star.get(i));
                    Map<String, Object> a = k == null ? null : Json.object(k.get("activity"));
                    if (a == null) continue;
                    String pkg = Json.str(a, "package"), comp = component(pkg, Json.str(a, "class"));
                    if (comp == null) continue;
                    screens.add(screen(id, Json.str(k, "id"), i, screens.isEmpty(), name, version, comp, pkg, null));
                }
            }
            if (screens.isEmpty()) {
                // settings only: HMG-API's Mods tab
                out.add(new Entry("hmgapi:" + id, Entry.HMGAPI, name, version, appThere ? APP : null, null, true, 0, APP_PKG, null));
            } else {
                out.addAll(screens);
            }
        }
        return out;
    }

    /** The drawer's mod setting for its button (settings.json "button"). */
    static final String BUTTON = "button";

    /**
     * The drawer's button setting ("custom", "wheel_custom", "off") as HMG-API last applied it, from state.json;
     * null when HMG-API does not have the drawer as a mod (it came through NEMESIS, or HMG-API is not there).
     */
    static String buttonSetting(String stateJson, String selfId) {
        Map<String, Object> st = Json.object(Json.parse(stateJson));
        Map<String, Object> mods = st == null ? null : Json.object(st.get("mods"));
        Map<String, Object> self = mods == null ? null : Json.object(mods.get(selfId));
        if (self == null || !Boolean.TRUE.equals(self.get("enabled"))) return null;
        Map<String, Object> s = Json.object(self.get("settings"));
        String v = s == null ? null : Json.str(s, BUTTON);
        return v == null ? "" : v;
    }

    /**
     * The button HMG-API holds for the drawer now ("custom"), from state.json's settled bindings; null when
     * none (turned off, or another mod's binding took that button's hold).
     */
    static String buttonBound(String stateJson, String selfId) {
        Map<String, Object> st = Json.object(Json.parse(stateJson));
        List<Object> input = st == null ? null : Json.array(st.get("input"));
        for (int i = 0; input != null && i < input.size(); i++) {
            Map<String, Object> b = Json.object(input.get(i));
            if (b != null && selfId.equals(Json.str(b, "mod")) && "hold".equals(Json.str(b, "press"))) return Json.str(b, "key");
        }
        return null;
    }

    /** The first screen is "hmgapi:<mod>" (a mod that adds screens later keeps it); the others add their id or place. */
    private static Entry screen(String mod, String sid, int i, boolean first, String name, String version, String comp, String pkg, String icon) {
        String key = "hmgapi:" + mod + (first ? "" : "/" + (sid != null && sid.length() > 0 ? sid : "" + i));
        String iconFile = icon != null && !icon.startsWith("/") && !icon.contains("..") ? MODS + mod + "/" + icon : null;
        return new Entry(key, Entry.HMGAPI, name, version, comp, null, true, -1, pkg, iconFile);
    }
}
