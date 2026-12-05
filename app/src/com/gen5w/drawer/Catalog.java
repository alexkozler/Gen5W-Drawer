package com.gen5w.drawer;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything the drawer can offer: NEMESIS packages, HMG-API mods' screens, other apps, and the car's own
 * screens (CarScreens). load() is slow (it asks NEMESIS and the package manager): call it off the main
 * thread. Its result is kept in catalog.txt, so the drawer has its shortcuts at once after a restart.
 */
final class Catalog {
    /** The drawer's own ids, never offered as its own shortcuts. */
    static final String SELF_NEMESIS = "gen5w-drawer", SELF_HMGAPI = "gen5w-drawer", SELF_PKG = "com.gen5w.drawer";

    static final class Result {
        final List<Entry> all = new ArrayList<Entry>();
        int nemesis, hmgapi, apps, car;
        boolean nemesisThere, rootOk, hmgapiThere;
        /** HMG-API 2.0.0 or later: it stands alone, and NEMESIS is not looked for (HmgApi.standalone). */
        boolean standalone;
        /** NEMESIS or HMG-API did not answer: its part is the last list's (not saved). */
        boolean partial;
        long when;
        /** Saved shortcuts for duplicates left out, and the keys they move to (Dedupe, Prefs.rename). */
        final Map<String, String> moved = new LinkedHashMap<String, String>();
    }

    private static Result last;

    private Catalog() {}

    /** The last result: this run's, else the one saved in catalog.txt, else an empty one. */
    static synchronized Result cached() {
        if (last != null) return last;
        Result r = new Result();
        String t = Store.read(new File(Store.dir(), "catalog.txt"), 512 * 1024);
        List<Entry> nem = new ArrayList<Entry>(), hm = new ArrayList<Entry>(), apps = new ArrayList<Entry>();
        if (t != null) {
            for (String line : t.split("\n")) {
                if (line.startsWith("#")) {
                    String[] f = line.substring(1).split(" ");
                    if (f.length >= 3) {
                        r.nemesisThere = f[0].equals("1");
                        r.rootOk = f[1].equals("1");
                        r.hmgapiThere = f[2].equals("1");
                        // (a list saved before 0.4.0 has no fourth)
                        r.standalone = f.length >= 4 && f[3].equals("1");
                    }
                    continue;
                }
                Entry e = Entry.of(line);
                if (e == null) continue;
                (e.source == Entry.NEMESIS ? nem : e.source == Entry.HMGAPI ? hm : apps).add(e);
            }
        }
        // (a list saved by 0.1.0 still has the duplicates)
        for (Entry e : Dedupe.tidy(nem, hm, apps, r.moved, new ArrayList<String>())) add(r, e);
        Root.noNemesis(r.standalone);
        last = r;
        return r;
    }

    static Result load(Context c) {
        long t0 = System.currentTimeMillis();
        // what was found last time stands in for a source that does not answer now, so a slow or
        // restarting NEMESIS or HMG-API does not empty the drawer
        Result prev = cached();
        Result r = new Result();
        PackageManager pm = c.getPackageManager();
        Set<String> covered = new HashSet<String>();
        covered.add(SELF_PKG);
        // HMG-API's version first: from 2.0.0 it stands alone, without NEMESIS
        boolean app = installed(pm, HmgApi.APP_PKG);
        String hmgapiVersion = app ? version(pm, HmgApi.APP_PKG) : "";
        r.standalone = HmgApi.standalone(hmgapiVersion);
        Root.noNemesis(r.standalone);

        // NEMESIS: only when HMG-API is older than 2.0.0 (or not there) and NEMESIS's command is on the unit
        List<Entry> nem = new ArrayList<Entry>();
        r.nemesisThere = !r.standalone && new File(Nemesis.CLI).exists();
        if (r.standalone) DLog.i("HMG-API " + hmgapiVersion + " stands alone: NEMESIS is not looked for");
        String manager = version(pm, Nemesis.MANAGER_PKG);
        if (Nemesis.ownDrawer(manager)) {
            DLog.w("NEMESIS " + manager + " has a shortcut drawer of its own" + (Store.nemesisPackage() ? "; this NEMESIS package is for NEMESIS up to 1.17.2" : ""));
        }
        if (r.nemesisThere) {
            String[] out = Root.exec(Nemesis.CLI, "pkg-list");
            r.rootOk = out != null && "0".equals(out[1]);
            if (r.rootOk) {
                List<Nemesis.Pkg> pkgs = Nemesis.parseList(out[0]);
                final Map<String, String> descs = descriptors(pkgs);
                // what each package opens, for the log (one with nothing to open is not offered)
                for (Nemesis.Pkg p : pkgs) {
                    String d = descs.get(p.id);
                    DLog.i("nemesis package " + p.id + (p.locked ? ": NEMESIS core, not offered" : " opens: " + Nemesis.opens(d == null ? null : Ini.parse(d))));
                }
                List<Entry> es = Nemesis.entries(out[0], new Nemesis.Descriptors() {
                    public String read(String id) {
                        return descs.get(id);
                    }
                }, SELF_NEMESIS, installed(pm, Nemesis.MANAGER_PKG));
                for (Entry e : es) {
                    // the HMG-API mod wrapped as a NEMESIS package ("hmgapi.<id>") is the drawer too
                    if (e.key.equals("nemesis:hmgapi." + SELF_HMGAPI)) continue;
                    nem.add(withIcon(c, e));
                    if (e.pkg != null) covered.add(e.pkg);
                }
            } else {
                int kept = keep(prev, nem, Entry.NEMESIS, covered);
                r.partial = true;
                DLog.w("nemesis pkg-list: " + (out == null ? "did not run" : "exit " + out[1] + ": " + firstLine(out[0])) + "; kept " + kept
                        + " from the last list");
            }
        }

        // HMG-API
        List<Entry> hm = new ArrayList<Entry>();
        File state = new File(HmgApi.STATE);
        r.hmgapiThere = app || state.isFile();
        if (r.hmgapiThere) {
            String json = state.isFile() ? Store.read(state, 1024 * 1024) : null;
            if (state.isFile() && !HmgApi.readable(json)) {
                int kept = keep(prev, hm, Entry.HMGAPI, covered);
                r.partial = true;
                DLog.w("HMG-API state.json could not be read whole; kept " + kept + " from the last list");
            }
            List<Entry> es = HmgApi.entries(json, new HmgApi.ModFiles() {
                public String read(String id) {
                    return Store.read(new File(HmgApi.MODS + id + "/mod.json"), 256 * 1024);
                }
            }, SELF_HMGAPI, app);
            for (Entry e : es) {
                if (e.pkg != null && e.pkg.equals(SELF_PKG)) continue;
                hm.add(e);
                if (e.pkg != null && e.tab < 0) covered.add(e.pkg);
            }
        }

        // what has a launcher icon: the car's own screens (installed with the system), and other apps that are
        // not NEMESIS's or HMG-API's stand-ins
        List<Entry> others = new ArrayList<Entry>();
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
            List<CarScreens.Found> car = new ArrayList<CarScreens.Found>();
            for (ResolveInfo ri : ris) {
                if (ri.activityInfo == null) continue;
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(SELF_PKG)) continue;
                CharSequence label = ri.loadLabel(pm);
                if ((ai.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0) {
                    car.add(new CarScreens.Found(pkg, ri.activityInfo.name, label == null ? null : label.toString()));
                    continue;
                }
                if (covered.contains(pkg) || pkg.startsWith("com.nemesis.tile.") || pkg.equals("com.mobis.market")) continue;
                String comp = pkg + "/" + ri.activityInfo.name;
                others.add(new Entry("app:" + comp, Entry.APP, label == null ? pkg : label.toString(), version(pm, pkg), comp, null, true, pkg, null));
            }
            Map<String, Integer> carLeft = new LinkedHashMap<String, Integer>();
            List<Entry> screens = CarScreens.pick(car, carLeft);
            others.addAll(screens);
            StringBuilder why = new StringBuilder();
            for (Map.Entry<String, Integer> w : carLeft.entrySet()) why.append(why.length() > 0 ? ", " : "").append(w.getKey()).append(' ').append(w.getValue());
            DLog.i("car screens: " + car.size() + " with a launcher icon, " + screens.size() + " offered" + (why.length() > 0 ? "; left out: " + why : ""));
        } catch (Throwable t) {
            DLog.e("app list", t);
        }

        // one of each: HMG-API's own NEMESIS packages, same-named twins and what opens the same screen left out,
        // and what has nothing to open
        List<String> notes = new ArrayList<String>();
        for (Entry e : Dedupe.tidy(nem, hm, others, r.moved, notes)) add(r, e);
        for (String n : notes) DLog.i(n);

        r.when = System.currentTimeMillis();
        save(r);
        synchronized (Catalog.class) {
            last = r;
        }
        // shortcuts saved for a duplicate now left out take the one kept (the drawer and the settings do the
        // same to the settings they hold; Bg runs one job at a time, so no save comes between)
        if (!r.moved.isEmpty()) {
            Prefs p = Store.load();
            String was = p.shortcuts.toString();
            if (p.rename(r.moved) && Store.save(p)) DLog.i("shortcuts moved off left-out duplicates: " + was + " -> " + p.shortcuts);
        }
        DLog.i("catalog: " + r.nemesis + " NEMESIS, " + r.hmgapi + " HMG-API, " + r.apps + " apps, " + r.car + " car screens (NEMESIS "
                + (r.standalone ? "not looked for" : r.nemesisThere ? "there" : "absent") + (r.nemesisThere ? r.rootOk ? ", answered" : ", did not answer" : "")
                + ", HMG-API " + (r.hmgapiThere ? "there" + (hmgapiVersion.length() > 0 ? " " + hmgapiVersion : "") : "absent") + ") in "
                + (r.when - t0) + " ms");
        for (Entry e : r.all) DLog.i("  " + e);
        return r;
    }

    /** Copies the previous result's entries from one source; how many were copied. */
    private static int keep(Result prev, List<Entry> into, int source, Set<String> covered) {
        int n = 0;
        if (prev == null) return 0;
        for (Entry e : prev.all) {
            if (e.source != source) continue;
            into.add(e);
            n++;
            if (e.pkg != null && e.tab < 0) covered.add(e.pkg);
        }
        return n;
    }

    /** Adds an entry, and counts it, unless one with its key is already there (Dedupe left out the rest). */
    private static boolean add(Result r, Entry e) {
        for (Entry x : r.all) if (x.key.equals(e.key)) return false;
        r.all.add(e);
        if (e.source == Entry.NEMESIS) r.nemesis++;
        else if (e.source == Entry.HMGAPI) r.hmgapi++;
        else if (e.source == Entry.CAR) r.car++;
        else r.apps++;
        return true;
    }

    /**
     * The packages' NEMESIS.data. Folders NEMESIS made 0755 are read directly; a package installed by
     * NEMESIS 1.16.7 or older can still have a root-only folder, read through the root channel.
     */
    private static Map<String, String> descriptors(List<Nemesis.Pkg> pkgs) {
        Map<String, String> m = new LinkedHashMap<String, String>();
        List<String> closed = new ArrayList<String>();
        for (Nemesis.Pkg p : pkgs) {
            if (p.locked) continue;
            String t = Store.read(new File(Nemesis.APPS + p.id + "/NEMESIS.data"), 64 * 1024);
            if (t != null) m.put(p.id, t);
            else closed.add(p.id);
        }
        // as few root commands as fit in NEMESIS's 767 bytes; ids are only [A-Za-z0-9._-]
        StringBuilder cmd = new StringBuilder();
        for (int i = 0; i <= closed.size(); i++) {
            String id = i < closed.size() ? closed.get(i) : null;
            String part = id == null ? null : "echo '@@@ " + id + "';cat " + Nemesis.APPS + id + "/NEMESIS.data 2>/dev/null;";
            if (cmd.length() > 0 && (id == null || cmd.length() + part.length() > Root.MAX_COMMAND)) {
                split(Root.run(cmd.toString()), m);
                cmd.setLength(0);
            }
            if (part != null) cmd.append(part);
        }
        return m;
    }

    private static void split(String out, Map<String, String> into) {
        if (out == null) return;
        String id = null;
        StringBuilder b = new StringBuilder();
        for (String line : (out + "\n@@@ \n").split("\n")) {
            if (line.startsWith("@@@ ")) {
                if (id != null) into.put(id, b.toString());
                id = line.substring(4).trim();
                b.setLength(0);
            } else if (id != null) {
                b.append(line).append('\n');
            }
        }
    }

    /** A favicon the app may not read (a root-only package folder) is copied, through the root channel, to the app's cache. */
    private static Entry withIcon(Context c, Entry e) {
        if (e.iconFile == null) return e;
        File f = new File(e.iconFile);
        if (f.canRead() || !e.iconFile.startsWith(Nemesis.APPS) || e.iconFile.contains("..") || e.iconFile.indexOf('\'') >= 0) return e;
        File dir = new File(c.getCacheDir(), "icons");
        dir.mkdirs();
        File copy = new File(dir, e.key.replace(':', '_') + ".img");
        String out = Root.run("cat '" + e.iconFile + "' > '" + copy.getPath() + "' && chmod 644 '" + copy.getPath() + "' && echo ok");
        String icon = out != null && out.contains("ok") ? copy.getPath() : null;
        return new Entry(e.key, e.source, e.name, e.version, e.component, e.launchId, e.direct, e.tab, e.pkg, icon);
    }

    private static void save(Result r) {
        StringBuilder sb = new StringBuilder();
        sb.append('#').append(r.nemesisThere ? 1 : 0).append(' ').append(r.rootOk ? 1 : 0).append(' ').append(r.hmgapiThere ? 1 : 0).append(' ')
                .append(r.standalone ? 1 : 0).append('\n');
        for (Entry e : r.all) sb.append(e.line()).append('\n');
        Store.write(new File(Store.dir(), "catalog.txt"), sb.toString());
    }

    static boolean installed(PackageManager pm, String pkg) {
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static String version(PackageManager pm, String pkg) {
        try {
            String v = pm.getPackageInfo(pkg, 0).versionName;
            return v == null ? "" : v;
        } catch (Throwable t) {
            return "";
        }
    }

    private static String firstLine(String s) {
        if (s == null) return "";
        int n = s.indexOf('\n');
        return (n < 0 ? s : s.substring(0, n)).trim();
    }

    /** The entries for keys, in that order, skipping those that are gone. */
    static List<Entry> pick(Result r, List<String> keys) {
        List<Entry> out = new ArrayList<Entry>();
        for (String k : keys) {
            for (Entry e : r.all) {
                if (e.key.equals(k)) {
                    out.add(e);
                    break;
                }
            }
        }
        return out;
    }
}
