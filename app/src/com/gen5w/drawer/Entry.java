package com.gen5w.drawer;

/**
 * One thing the drawer can open: a NEMESIS package, an HMG-API mod's screen, another app, or one of the
 * car's own screens. Pure Java (no Android classes), so tests/java runs it on a PC.
 */
final class Entry {
    static final int NEMESIS = 0, HMGAPI = 1, APP = 2, CAR = 3;

    /**
     * Stable across updates and car starts; what settings.txt lists ("nemesis:eqengine", "hmgapi:<id>",
     * "app:<component>", "car:<component>").
     */
    final String key;
    final int source;
    final String name;
    /** The package's own version ("0.8.5"), or ""; for a car screen whose name repeats, which one it is (CarScreens). */
    final String version;
    /**
     * "package/class" of the one activity that opens it, started directly (fast) when Android has it and
     * it is exported; or null.
     */
    final String component;
    /**
     * The NEMESIS package id to open with `nemesis pkg-launch` (what NEMESIS Manager does: every app of
     * the package, non-exported ones too, shell apps, instance services), or null.
     */
    final String launchId;
    /** The direct start does everything pkg-launch would (one app, no shell app, no instance service). */
    final boolean direct;
    /** HMG-API's app: which of its tabs to open (its int extra "tab": 0 is Mods), or -1. */
    final int tab;
    /** The Android package whose own icon may stand in, or null. */
    final String pkg;
    /** A PNG or JPEG the drawer may read (the package's favicon), or null. */
    final String iconFile;

    Entry(String key, int source, String name, String version, String component, String launchId, boolean direct, String pkg,
            String iconFile) {
        this(key, source, name, version, component, launchId, direct, -1, pkg, iconFile);
    }

    Entry(String key, int source, String name, String version, String component, String launchId, boolean direct, int tab, String pkg,
            String iconFile) {
        this.key = key;
        this.source = source;
        this.name = name == null || name.trim().length() == 0 ? key : name.trim();
        this.version = version == null ? "" : version;
        this.component = component != null && component.indexOf('/') > 0 ? component : null;
        this.launchId = launchId;
        this.direct = direct && this.component != null;
        this.tab = tab;
        this.pkg = pkg;
        this.iconFile = iconFile;
    }

    boolean openable() {
        return component != null || launchId != null;
    }

    /**
     * A shortcut settings.txt still lists that is not installed now (or not found this time): shown in
     * the settings, so it can be unticked, with what its key says ("nemesis:eqengine" is "eqengine").
     */
    static Entry missing(String key) {
        int c = key.indexOf(':');
        String kind = c < 0 ? "" : key.substring(0, c), rest = c < 0 ? key : key.substring(c + 1);
        int source = kind.equals("nemesis") ? NEMESIS : kind.equals("hmgapi") ? HMGAPI : kind.equals("car") ? CAR : APP;
        int slash = rest.indexOf('/');
        String name = slash > 0 ? rest.substring(0, slash) : rest;
        return new Entry(key, source, name, "", null, null, false, null, null);
    }

    /** One line of the catalog file (Catalog.save): fields separated by tabs, none of which holds one. */
    String line() {
        return key + "\t" + source + "\t" + clean(name) + "\t" + clean(version) + "\t" + opt(component) + "\t" + opt(launchId) + "\t"
                + (direct ? 1 : 0) + "\t" + tab + "\t" + opt(pkg) + "\t" + opt(iconFile);
    }

    static Entry of(String line) {
        String[] f = line.split("\t", -1);
        if (f.length < 10) return null;
        try {
            return new Entry(f[0], Integer.parseInt(f[1]), f[2], f[3], nul(f[4]), nul(f[5]), "1".equals(f[6]), Integer.parseInt(f[7]), nul(f[8]),
                    nul(f[9]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }

    private static String opt(String s) {
        return s == null ? "" : clean(s);
    }

    private static String nul(String s) {
        return s.length() == 0 ? null : s;
    }

    @Override
    public String toString() {
        return key + " \"" + name + "\" " + version + (component != null ? " -> " + component : "")
                + (launchId != null ? " pkg-launch " + launchId : "") + (openable() ? "" : " (nothing to open)");
    }
}
