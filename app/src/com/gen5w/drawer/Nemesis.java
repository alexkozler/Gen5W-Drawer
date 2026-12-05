package com.gen5w.drawer;

import java.util.ArrayList;
import java.util.List;

/**
 * What NEMESIS has installed, from `nemesis pkg-list` and each package's NEMESIS.data, read the way
 * NEMESIS Manager reads them (NEMESIS 1.16.9-1.17.x source: pkg.c cmd_pkg_list / cmd_pkg_launch,
 * manager PackageActivity.parseList). Pure Java (no Android classes), so tests/java runs it on a PC.
 *
 * pkg-list: one line per package, id|name|locked|types|package-version|short-desc|favicon (1.16 has no
 * favicon field); "nemesis:" lines are NEMESIS's own messages; locked=1 are NEMESIS's core packages,
 * which the Manager hides too.
 */
final class Nemesis {
    static final String CLI = "/system/xbin/nemesis";
    static final String APPS = "/data/nemesis/apps/";
    /** NEMESIS Manager itself (exported, MAIN without LAUNCHER). */
    static final String MANAGER_PKG = "com.nemesis.manager";
    static final String MANAGER = MANAGER_PKG + "/com.nemesis.manager.MainActivity";
    static final String MANAGER_KEY = "nemesis:manager";
    /** pkg-launch walks [app.0] to [app.31]. */
    static final int MAX_APPS = 32;

    /** One pkg-list line. */
    static final class Pkg {
        String id, name, types, version, favicon;
        boolean locked;
    }

    interface Descriptors {
        /** The package's NEMESIS.data, or null when it cannot be read. */
        String read(String id);
    }

    private Nemesis() {}

    /** A package id NEMESIS accepts (pkg.c valid_id): 1-64 of A-Z a-z 0-9 . _ -, not starting with . or -, no "..". */
    static boolean validId(String id) {
        if (id == null || id.length() == 0 || id.length() > 64 || id.charAt(0) == '.' || id.charAt(0) == '-' || id.contains("..")) {
            return false;
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!(c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '.' || c == '_' || c == '-')) return false;
        }
        return true;
    }

    static List<Pkg> parseList(String out) {
        List<Pkg> l = new ArrayList<Pkg>();
        if (out == null) return l;
        for (String raw : out.split("\n")) {
            String line = raw.trim();
            if (line.length() == 0 || line.startsWith("nemesis:")) continue;
            String[] f = line.split("\\|", -1);
            if (f.length < 4 || !validId(f[0])) continue;
            Pkg p = new Pkg();
            p.id = f[0];
            String name = unescape(f[1]).replace('\r', ' ').replace('\n', ' ').trim();
            p.name = name.length() > 0 ? name : f[0];
            p.locked = "1".equals(f[2]);
            p.types = f[3];
            p.version = f.length > 4 ? f[4] : "";
            p.favicon = f.length > 6 ? listedFavicon(unescape(f[6])) : null;
            l.add(p);
        }
        return l;
    }

    /**
     * A pkg-list field as it was before NEMESIS percent-encoded % | CR LF in it (%25 %7C %0D %0A; NEMESIS
     * Manager decodes the name, short-desc and favicon fields the same way). Anything else is left as it is.
     */
    static String unescape(String s) {
        if (s == null || s.indexOf('%') < 0) return s;
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            String code = c == '%' && i + 2 < s.length() ? s.substring(i + 1, i + 3).toUpperCase(java.util.Locale.US) : "";
            char d = code.equals("25") ? '%' : code.equals("7C") ? '|' : code.equals("0D") ? '\r' : code.equals("0A") ? '\n' : 0;
            if (d != 0) {
                b.append(d);
                i += 2;
            } else {
                b.append(c);
            }
        }
        return b.toString();
    }

    /**
     * NEMESIS 1.17.3 and later have a shortcut drawer of their own (NEMESIS Manager > Settings > Shortcut
     * drawer). managerVersion: NEMESIS Manager's versionName, which is NEMESIS's version ("1.17.3"); a
     * pre-release of 1.17.3 counts. Unknown or unreadable: false.
     */
    static boolean ownDrawer(String managerVersion) {
        if (managerVersion == null) return false;
        String[] parts = managerVersion.trim().split("[^0-9]+", -1);
        int[] want = {1, 17, 3};
        int n = 0;
        for (String p : parts) {
            if (n == want.length) break;
            if (p.length() == 0) {
                if (n == 0) continue;
                break;
            }
            if (p.length() > 6) return false;
            int v = Integer.parseInt(p);
            if (v != want[n]) return v > want[n];
            n++;
        }
        return n == want.length;
    }

    /** The favicon path pkg-list gives: a full path without "..", or null (it may be copied as root, see Catalog). */
    static String listedFavicon(String f) {
        if (f == null || !f.startsWith("/") || f.contains("..") || f.indexOf('\\') >= 0 || f.indexOf('\'') >= 0) return null;
        return f;
    }

    /** The favicon's path from the descriptor (NEMESIS 1.16 does not list it), or null. */
    static String faviconOf(String id, Ini d) {
        String f = d == null ? null : d.get("nemesis", "favicon");
        if (f == null || f.length() == 0 || f.startsWith("/") || f.contains("..") || f.indexOf('\\') >= 0) return null;
        return APPS + id + "/" + f;
    }

    /**
     * The entries for what is installed, skipping NEMESIS's own core packages and the drawer itself
     * (selfId). NEMESIS Manager comes first, when it is installed (managerThere).
     */
    static List<Entry> entries(String listOut, Descriptors ds, String selfId, boolean managerThere) {
        List<Entry> out = new ArrayList<Entry>();
        if (managerThere) out.add(new Entry(MANAGER_KEY, Entry.NEMESIS, "NEMESIS Manager", "", MANAGER, null, true, MANAGER_PKG, null));
        for (Pkg p : parseList(listOut)) {
            if (p.locked || p.id.equals(selfId)) continue;
            String text = ds == null ? null : ds.read(p.id);
            Ini d = text == null ? null : Ini.parse(text);
            out.add(entry(p, d));
        }
        return out;
    }

    /** What a descriptor has that pkg-launch opens: {apps, launch scripts, instance services}. */
    private static int[] count(Ini d) {
        int[] n = new int[3];
        for (int i = 0; i < MAX_APPS; i++) {
            String s = "app." + i;
            if (!d.sections.containsKey(s)) continue;
            String kind = d.get(s, "kind"), path = d.get(s, "path"), c = d.get(s, "component"), k = d.get(s, "package");
            boolean apk = kind == null || kind.equals("apk");
            if (apk && (nonEmpty(c) || nonEmpty(k))) n[0]++;
            else if ("sh".equals(kind) && nonEmpty(path)) n[1]++;
        }
        for (String s : d.named("service.")) if ("instance".equals(d.get(s, "kind"))) n[2]++;
        return n;
    }

    /** For the log: what the package opens ("app", "2 apps, launch script", "instance service", "nothing"), or "descriptor not read". */
    static String opens(Ini d) {
        if (d == null) return "descriptor not read";
        int[] n = count(d);
        StringBuilder sb = new StringBuilder();
        if (n[0] > 0) sb.append(n[0] == 1 ? "app" : n[0] + " apps");
        if (n[1] > 0) sb.append(sb.length() > 0 ? ", " : "").append(n[1] == 1 ? "launch script" : n[1] + " launch scripts");
        if (n[2] > 0) sb.append(sb.length() > 0 ? ", " : "").append(n[2] == 1 ? "instance service" : n[2] + " instance services");
        return sb.length() > 0 ? sb.toString() : "nothing";
    }

    /** One package. Without its descriptor it is still offered: pkg-launch says when there is nothing to open. */
    static Entry entry(Pkg p, Ini d) {
        String icon = p.favicon != null ? p.favicon : faviconOf(p.id, d);
        if (d == null) return new Entry("nemesis:" + p.id, Entry.NEMESIS, p.name, p.version, null, p.id, false, null, icon);
        String comp = null, pkg = null;
        for (int i = 0; i < MAX_APPS; i++) {
            String s = "app." + i;
            if (!d.sections.containsKey(s)) continue;
            String kind = d.get(s, "kind"), c = d.get(s, "component"), k = d.get(s, "package");
            boolean apk = kind == null || kind.equals("apk");
            if (apk && (nonEmpty(c) || nonEmpty(k))) {
                if (comp == null && nonEmpty(c)) comp = c;
                if (pkg == null) pkg = nonEmpty(k) ? k : c != null && c.indexOf('/') > 0 ? c.substring(0, c.indexOf('/')) : null;
            }
        }
        int[] n = count(d);
        int apps = n[0], shells = n[1];
        boolean instance = n[2] > 0;
        boolean openable = apps + shells > 0 || instance;
        boolean direct = apps == 1 && shells == 0 && !instance && comp != null;
        return new Entry("nemesis:" + p.id, Entry.NEMESIS, p.name, p.version, comp, openable ? p.id : null, direct, pkg, icon);
    }

    private static boolean nonEmpty(String s) {
        return s != null && s.trim().length() > 0;
    }
}
