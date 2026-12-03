package com.gen5w.drawer;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests of the drawer's pure-Java parts (no Android classes), run on a PC by tests/java/run.sh.
 * No test framework: each check prints what failed, and the exit code is the number of failures.
 */
public final class PureTest {
    private static final List<String> failed = new ArrayList<String>();
    private static int checks;

    static void eq(String what, Object want, Object got) {
        checks++;
        if (want == null ? got != null : !want.equals(got)) failed.add(what + ": wanted <" + want + ">, got <" + got + ">");
    }

    static void yes(String what, boolean ok) {
        checks++;
        if (!ok) failed.add(what);
    }

    public static void main(String[] a) throws Exception {
        letters();
        ini();
        prefs();
        entries();
        nemesis();
        hmgapi();
        dedupe();
        carScreens();
        button();
        json();
        camera();
        crashes();
        for (String f : failed) System.out.println("FAIL " + f);
        System.out.println(checks + " checks, " + failed.size() + " failed");
        System.exit(failed.size());
    }

    private static void letters() {
        eq("key", "eqengine", Letter.key("EQ Engine"));
        eq("key keeps digits", "3dmaps", Letter.key(" 3D-Maps! "));
        eq("EQ Engine letter", "E", Letter.letter("EQ Engine"));
        eq("EQ Engine is orange", 0xFFEF6C00, Letter.color("EQ Engine"));
        eq("same colour without the space", Letter.color("EQ Engine"), Letter.color("eqengine"));
        eq("letter skips symbols", "W", Letter.letter("  (Wireless) CarPlay"));
        eq("digit first", "3", Letter.letter("3D Maps"));
        eq("no letter", "?", Letter.letter("  --  "));
        eq("null name", "?", Letter.letter(null));
        eq("Korean", "이", Letter.letter("이퀄라이저"));
        eq("one letter from two", "S", Letter.letter("ßeta"));
        eq("lower case", "N", Letter.letter("nemesis"));
        // the colour must not change between versions: these are fixed by the algorithm (FNV-1a mod 14)
        eq("fnv-1a of empty", 0x811c9dc5, Letter.hash(""));
        eq("fnv-1a of eqengine", 0x9b07225d, Letter.hash("eqengine"));
        eq("index of NEMESIS Manager", 8, Letter.index("NEMESIS Manager"));
        // every colour is dark enough for a white letter (WCAG contrast >= 3:1)
        for (int c : Letter.COLORS) yes(String.format("contrast of %08X with white >= 3", c), contrast(c) >= 3.0);
        yes("14 colours", Letter.COLORS.length == 14);
    }

    private static double lin(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    private static double contrast(int argb) {
        double l = 0.2126 * lin((argb >> 16) & 255) + 0.7152 * lin((argb >> 8) & 255) + 0.0722 * lin(argb & 255);
        return 1.05 / (l + 0.05);
    }

    private static void ini() {
        String eq = "[nemesis]\nversion=1.2\nid=eqengine\nname=EQ Engine\nfavicon=favicon.png\n"
                + "short-desc=\"EQ for Android Auto and CarPlay, 48 kHz output\"\n"
                + "detailed-desc=\"Line one\nline \\\"two\\\" \\\\ end\"\n# comment\n; also a comment\n"
                + "[app.0]\r\nkind=apk\r\npath=app/EQEngine.apk\r\npackage=com.eqengine.app\r\n"
                + "component=com.eqengine.app/com.eqengine.app.MainActivity\r\n[service.0]\nname=boot\n";
        Ini i = Ini.parse(eq);
        eq("id", "eqengine", i.get("nemesis", "id"));
        eq("name", "EQ Engine", i.get("nemesis", "name"));
        eq("quoted", "EQ for Android Auto and CarPlay, 48 kHz output", i.get("nemesis", "short-desc"));
        eq("quoted over lines with escapes", "Line one\nline \"two\" \\ end", i.get("nemesis", "detailed-desc"));
        eq("CRLF section", "com.eqengine.app/com.eqengine.app.MainActivity", i.get("app.0", "component"));
        eq("apps", "[app.0]", i.named("app.").toString());
        eq("missing", null, i.get("app.1", "component"));
        Ini u = Ini.parse("[nemesis]\nname=\"never closed\nid=x\n");
        eq("unterminated quote keeps what it read", "never closed\nid=x\n", u.get("nemesis", "name"));
        Ini bom = Ini.parse("﻿[nemesis]\nid = spaced \n");
        eq("bom and spaces", "spaced", bom.get("nemesis", "id"));
    }

    private static void prefs() {
        Prefs d = Prefs.parse(null);
        eq("default edge", "top", d.edge);
        yes("default not bottom", !d.bottom());
        eq("default area", "center", d.area);
        eq("default auto close", 8, d.close);
        yes("default on", d.on);
        yes("default no bar", !d.handle);
        Prefs p = Prefs.parse("shortcuts=a, b,a,,c,d,e,f,g\narea=left\narea_dp=99\nhandle=1\non=0\nfuture=x=y\n# note\n");
        eq("shortcuts deduped and capped at 6", "[a, b, c, d, e, f]", p.shortcuts.toString());
        eq("area", "left", p.area);
        yes("bar", p.handle);
        yes("off", !p.on);
        eq("unknown kept, old area_dp dropped",
                "shortcuts=a,b,c,d,e,f\nedge=top\narea=left\nhandle=1\non=0\ntheme=auto\nclose=8\nlang=\nlang_asked=0\nfuture=x=y\n", p.format());
        // the user's 0.1.0 settings read as they were, with the new ones at their defaults
        Prefs old = Prefs.parse("shortcuts=nemesis:eqengine,nemesis:manager,hmgapi:app\narea=center\narea_dp=10\nhandle=0\non=1\ntheme=auto\n");
        eq("0.1.0 settings",
                "shortcuts=nemesis:eqengine,nemesis:manager,hmgapi:app\nedge=top\narea=center\nhandle=0\non=1\ntheme=auto\nclose=8\nlang=\nlang_asked=0\n",
                old.format());
        // 0.3.2: the language chosen in the settings, and whether they asked for one the first time they opened
        eq("default language: the head unit's", "", d.lang);
        yes("default not asked yet", !d.langAsked);
        Prefs ko = Prefs.parse(Prefs.parse("lang=ko\nlang_asked=1").format());
        eq("language kept", "ko", ko.lang);
        yes("asked kept", ko.langAsked);
        eq("language not ours: the head unit's", "", Prefs.parse("lang=de\nlang_asked=1").lang);
        eq("language in capitals not ours", "", Prefs.parse("lang=KO").lang);
        yes("asked without a choice", Prefs.parse("lang=\nlang_asked=1").langAsked);
        yes("the four languages", Prefs.knownLang("en") && Prefs.knownLang("ko") && Prefs.knownLang("fr") && Prefs.knownLang("es"));
        yes("none other", !Prefs.knownLang("") && !Prefs.knownLang(null) && !Prefs.knownLang("de"));
        eq("bottom edge", "bottom", Prefs.parse("edge=bottom").edge);
        yes("bottom", Prefs.parse("edge=bottom").bottom());
        eq("bad edge ignored", "top", Prefs.parse("edge=left").edge);
        eq("close 20", 20, Prefs.parse("close=20").close);
        eq("close never", 0, Prefs.parse("close=0").close);
        eq("close not offered ignored", 8, Prefs.parse("close=5").close);
        eq("close junk ignored", 8, Prefs.parse("close=soon").close);
        eq("edge and close kept", "bottom 12", Prefs.parse(Prefs.parse("edge=bottom\nclose=12").format()).edge + " "
                + Prefs.parse(Prefs.parse("edge=bottom\nclose=12").format()).close);
        yes("full", !p.add("z"));
        p.remove("c");
        yes("room again", p.add("z"));
        yes("no twice", !p.add("z"));
        yes("no comma", !Prefs.parse("").add("a,b"));
        yes("move up", p.move("z", -1));
        eq("moved", "[a, b, d, e, z, f]", p.shortcuts.toString());
        yes("first cannot move up", !p.move("a", -1));
        yes("last cannot move down", !p.move("f", 1));
        yes("unknown cannot move", !p.move("q", 1));
        eq("bad area ignored", "center", Prefs.parse("area=top").area);
        eq("round trip", p.format(), Prefs.parse(p.format()).format());
        // a drop between rows: the place counts the dragged one where it is
        Prefs q = Prefs.parse("shortcuts=a,b,c,d");
        yes("drop a after c", q.place("a", 3));
        eq("a after c", "[b, c, a, d]", q.shortcuts.toString());
        yes("drop d first", q.place("d", 0));
        eq("d first", "[d, b, c, a]", q.shortcuts.toString());
        yes("drop on its own place: nothing", !q.place("b", 1) && !q.place("b", 2));
        yes("drop a new one in the middle", q.place("n", 2));
        eq("n in the middle", "[d, b, n, c, a]", q.shortcuts.toString());
        yes("drop past the end: at the end", q.place("d", 99));
        eq("d last", "[b, n, c, a, d]", q.shortcuts.toString());
        yes("add one more", q.add("e"));
        yes("full: a new one cannot be dropped", !q.place("f", 0));
        yes("full: one already in still moves", q.place("e", 0));
        yes("no comma by drop", !Prefs.parse("").place("a,b", 0));
        // shortcuts saved for a duplicate that is left out now take the one kept
        Prefs r = Prefs.parse("shortcuts=nemesis:eqengine,nemesis:hmgapi,hmgapi:app,nemesis:hmgapi.carplay");
        java.util.Map<String, String> moved = new java.util.LinkedHashMap<String, String>();
        moved.put("nemesis:hmgapi", "hmgapi:app");
        moved.put("nemesis:hmgapi.carplay", "hmgapi:carplay");
        yes("renamed", r.rename(moved));
        eq("renamed in place, the twin dropped", "[nemesis:eqengine, hmgapi:app, hmgapi:carplay]", r.shortcuts.toString());
        yes("nothing to rename", !r.rename(moved));
        yes("no map", !r.rename(null));
        // colours: Auto (the default) follows the car's display, Day and Night do not
        eq("default theme", "auto", d.theme);
        eq("theme read", "night", Prefs.parse("theme=night").theme);
        eq("bad theme ignored", "auto", Prefs.parse("theme=purple").theme);
        eq("theme kept", "day", Prefs.parse(Prefs.parse("theme=day").format()).theme);
        yes("auto, car at night: night", Prefs.night("auto", true));
        yes("auto, car by day: day", !Prefs.night("auto", false));
        yes("day, car at night: day", !Prefs.night("day", true));
        yes("night, car by day: night", Prefs.night("night", false));
        yes("unknown choice: as the car", Prefs.night(null, true) && !Prefs.night("x", false));
    }

    private static void entries() {
        Entry m = Entry.missing("nemesis:eqengine");
        yes("missing: NEMESIS, named by its id, cannot be opened", m.source == Entry.NEMESIS && "eqengine".equals(m.name) && !m.openable());
        Entry mh = Entry.missing("hmgapi:wireless/screen2");
        yes("missing HMG-API screen: the mod's id", mh.source == Entry.HMGAPI && "wireless".equals(mh.name));
        Entry ma = Entry.missing("app:com.example/com.example.Main");
        yes("missing app: its package", ma.source == Entry.APP && "com.example".equals(ma.name));
        Entry mc = Entry.missing("car:com.car.radio/com.car.radio.Main");
        yes("missing car screen: its package", mc.source == Entry.CAR && "com.car.radio".equals(mc.name));
        eq("missing, odd key: the key", "odd", Entry.missing("odd").name);
        Entry e = new Entry("nemesis:eqengine", Entry.NEMESIS, "EQ\tEngine", "0.8.5", "com.eqengine.app/com.eqengine.app.MainActivity", "eqengine",
                true, "com.eqengine.app", "/data/nemesis/apps/eqengine/favicon.png");
        Entry b = Entry.of(e.line());
        yes("read back", b != null);
        eq("key", e.key, b.key);
        eq("tab in a name made a space", "EQ Engine", b.name);
        eq("component", e.component, b.component);
        eq("launch id", "eqengine", b.launchId);
        yes("direct", b.direct);
        eq("tab", -1, b.tab);
        eq("icon", e.iconFile, b.iconFile);
        Entry h = new Entry("hmgapi:x", Entry.HMGAPI, "", null, "bad", null, true, 0, null, null);
        eq("empty name is the key", "hmgapi:x", h.name);
        eq("no slash is no component", null, h.component);
        yes("not direct without a component", !h.direct);
        yes("nothing to open", !h.openable());
        eq("tab kept", 0, Entry.of(new Entry("hmgapi:y", Entry.HMGAPI, "Y", "", HmgApi.APP, null, true, 0, "hmgapi.app", null).line()).tab);
        eq("short line refused", null, Entry.of("a\tb\tc"));
        eq("bad number refused", null, Entry.of("k\tx\tn\tv\t\t\t0\t-1\t\t"));
    }

    private static void nemesis() {
        yes("id ok", Nemesis.validId("hmgapi.wireless-carplay_aa"));
        yes("leading dot", !Nemesis.validId(".x"));
        yes("leading dash", !Nemesis.validId("-x"));
        yes("dot dot", !Nemesis.validId("a..b"));
        yes("slash", !Nemesis.validId("a/b"));
        yes("65 long", !Nemesis.validId("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"));
        String list = "nemesis: 4 packages\n"
                + "nemesis.core|NEMESIS Core|1|service|1.17.2|core|\n"
                + "eqengine|EQ Engine|0|application,service|0.8.5|EQ|/data/nemesis/apps/eqengine/favicon.png\n"
                + "gen5w-drawer|Shortcut Drawer|0|application,service|0.1.0|Drawer|\n"
                + "tool||0|application|1.0\n"
                + "bad/id|Bad|0|application|1\n"
                + "two|Two Apps|0|application|2.0|x|\n"
                + "svc|Only Service|0|service|1|x|\n";
        final java.util.Map<String, String> ds = new java.util.HashMap<String, String>();
        ds.put("eqengine", "[nemesis]\nid=eqengine\nfavicon=favicon.png\n[app.0]\nkind=apk\npath=app/EQEngine.apk\n"
                + "package=com.eqengine.app\ncomponent=com.eqengine.app/com.eqengine.app.MainActivity\n[service.0]\nname=boot\nkind=sh\n");
        ds.put("tool", "[nemesis]\nid=tool\nfavicon=../../etc/x.png\n[app.0]\nkind=sh\npath=bin/run.sh\n");
        ds.put("two", "[nemesis]\nid=two\nfavicon=icon.png\n[app.0]\ncomponent=a.b/a.b.Main\n[app.1]\npackage=c.d\n");
        ds.put("svc", "[nemesis]\nid=svc\n[service.0]\nname=s\nkind=sh\n");
        List<Entry> l = Nemesis.entries(list, new Nemesis.Descriptors() {
            public String read(String id) {
                return ds.get(id);
            }
        }, "gen5w-drawer", true);
        eq("count (manager, eqengine, tool, two, svc)", 5, l.size());
        eq("manager first", Nemesis.MANAGER_KEY, l.get(0).key);
        Entry eqe = l.get(1);
        eq("eq key", "nemesis:eqengine", eqe.key);
        eq("eq version", "0.8.5", eqe.version);
        eq("eq favicon from the list", "/data/nemesis/apps/eqengine/favicon.png", eqe.iconFile);
        yes("eq direct (one apk, a background service only)", eqe.direct);
        eq("eq pkg", "com.eqengine.app", eqe.pkg);
        Entry tool = l.get(2);
        eq("no name: the id", "tool", tool.name);
        eq("unsafe favicon refused", null, tool.iconFile);
        yes("shell app opens through pkg-launch", "tool".equals(tool.launchId) && !tool.direct);
        Entry two = l.get(3);
        yes("two apps: pkg-launch", !two.direct && "two".equals(two.launchId));
        eq("favicon from the descriptor", "/data/nemesis/apps/two/icon.png", two.iconFile);
        Entry svc = l.get(4);
        yes("only a background service: nothing to open", !svc.openable());
        eq("no descriptor: still offered", "x", Nemesis.entries("x|X|0|application|1|d|\n", null, null, false).get(0).launchId);
        eq("nothing listed", 0, Nemesis.entries(null, null, null, false).size());
        eq("listed favicon with .. refused", null,
                Nemesis.entries("x|X|0|application|1|d|/data/nemesis/apps/x/../../../etc/shadow\n", null, null, false).get(0).iconFile);
        eq("listed favicon not a full path refused", null, Nemesis.entries("x|X|0|application|1|d|favicon.png\n", null, null, false).get(0).iconFile);
        eq("listed favicon with a quote refused", null, Nemesis.entries("x|X|0|application|1|d|/data/nemesis/apps/x/a'b.png\n", null, null, false).get(0).iconFile);
        yes("instance service opens", "i".equals(Nemesis.entries("i|I|0|service|1|d|\n", new Nemesis.Descriptors() {
            public String read(String id) {
                return "[nemesis]\nid=i\n[service.0]\nname=s\nkind=instance\n";
            }
        }, null, false).get(0).launchId));
        // what each package opens, for the log
        eq("opens: no descriptor", "descriptor not read", Nemesis.opens(null));
        eq("opens: one app", "app", Nemesis.opens(Ini.parse(ds.get("eqengine"))));
        eq("opens: a launch script", "launch script", Nemesis.opens(Ini.parse(ds.get("tool"))));
        eq("opens: two apps", "2 apps", Nemesis.opens(Ini.parse(ds.get("two"))));
        eq("opens: a background service only", "nothing", Nemesis.opens(Ini.parse(ds.get("svc"))));
        eq("opens: all kinds", "app, launch script, instance service",
                Nemesis.opens(Ini.parse("[app.0]\ncomponent=a/a.B\n[app.1]\nkind=sh\npath=x.sh\n[service.0]\nkind=instance\n")));
    }

    private static Entry nem(String id, String name, boolean opens) {
        return new Entry("nemesis:" + id, Entry.NEMESIS, name, "1", null, opens ? id : null, false, null, null);
    }

    private static Entry mod(String id, String name, boolean settingsOnly) {
        return settingsOnly ? new Entry("hmgapi:" + id, Entry.HMGAPI, name, "1", HmgApi.APP, null, true, 0, HmgApi.APP_PKG, null)
                : new Entry("hmgapi:" + id, Entry.HMGAPI, name, "1", "p." + id + "/p." + id + ".Main", null, true, -1, "p." + id, null);
    }

    private static String keys(List<Entry> l) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : l) sb.append(e.key).append(' ');
        return sb.toString().trim();
    }

    /** One of each: the duplicates seen in the car (HMG-API listed by NEMESIS too) and what has nothing to open. */
    private static void dedupe() {
        List<Entry> n = new ArrayList<Entry>();
        n.add(new Entry(Nemesis.MANAGER_KEY, Entry.NEMESIS, "NEMESIS Manager", "", Nemesis.MANAGER, null, true, "com.nemesis.manager", null));
        n.add(nem("eqengine", "EQ Engine", true));
        n.add(nem("hmgapi", "HMG-API", true));
        n.add(nem("hmgapi.wireless-carplay-aa", "Wireless CarPlay + Android Auto", true));
        n.add(nem("hmgapi.egmp-aa-ev", "E-GMP AA EV", true));
        n.add(nem("hmgapi.nemesis-shortcut", "NEMESIS Shortcut", true));
        n.add(nem("svc", "Only Service", false));
        n.add(nem("local.hkmc.factory82", "Factory 82", true));
        n.add(nem("car-check", "car  CHECK ", true));
        List<Entry> h = new ArrayList<Entry>();
        h.add(new Entry(HmgApi.APP_KEY, Entry.HMGAPI, "HMG-API", "", HmgApi.APP, null, true, -1, HmgApi.APP_PKG, null));
        h.add(mod("egmp-aa-ev", "E-GMP AA EV", true));
        h.add(mod("wireless-carplay-aa", "Wireless CarPlay + Android Auto", true));
        h.add(mod("nemesis-shortcut", "NEMESIS Shortcut", false));
        h.add(mod("car-check", "Car Check", false));
        java.util.Map<String, String> moved = new java.util.LinkedHashMap<String, String>();
        List<String> notes = new ArrayList<String>();
        List<Entry> none = new ArrayList<Entry>();
        List<Entry> l = Dedupe.tidy(n, h, none, moved, notes);
        eq("kept", "nemesis:manager nemesis:eqengine nemesis:local.hkmc.factory82 hmgapi:app hmgapi:nemesis-shortcut hmgapi:car-check", keys(l));
        eq("HMG-API's NEMESIS package: its app", HmgApi.APP_KEY, moved.get("nemesis:hmgapi"));
        eq("a mod's NEMESIS package with a screen listed: that screen", "hmgapi:nemesis-shortcut", moved.get("nemesis:hmgapi.nemesis-shortcut"));
        eq("a mod's NEMESIS package with settings only: the app", HmgApi.APP_KEY, moved.get("nemesis:hmgapi.wireless-carplay-aa"));
        eq("settings only: the app", HmgApi.APP_KEY, moved.get("hmgapi:egmp-aa-ev"));
        eq("same name, any case and spaces: HMG-API's", "hmgapi:car-check", moved.get("nemesis:car-check"));
        yes("nothing to open: not moved", !moved.containsKey("nemesis:svc"));
        eq("moved", 7, moved.size());
        eq("a note for each left out", 8, notes.size());
        yes("a note says who stands in", notes.contains("nemesis:hmgapi left out: HMG-API's own (hmgapi:app stands in)"));
        // without HMG-API's app its NEMESIS packages are the way in, and settings-only mods have nowhere to go
        h.remove(0);
        moved.clear();
        l = Dedupe.tidy(n, h, none, moved, new ArrayList<String>());
        eq("no app: NEMESIS's kept",
                "nemesis:manager nemesis:eqengine nemesis:hmgapi nemesis:hmgapi.wireless-carplay-aa nemesis:hmgapi.egmp-aa-ev "
                        + "nemesis:local.hkmc.factory82 hmgapi:nemesis-shortcut hmgapi:car-check",
                keys(l));
        yes("no app: only the twins moved", moved.size() == 2 && "hmgapi:car-check".equals(moved.get("nemesis:car-check"))
                && "hmgapi:nemesis-shortcut".equals(moved.get("nemesis:hmgapi.nemesis-shortcut")));
        eq("nothing listed", 0, Dedupe.tidy(none, none, none, moved, notes).size());

        // the car's HMG-API 1.1 list: a mod whose menu tile opens NEMESIS Manager, NEMESIS's copy of it, and the
        // car's own screens, one of them opening what an app does too
        n = new ArrayList<Entry>();
        n.add(new Entry(Nemesis.MANAGER_KEY, Entry.NEMESIS, "NEMESIS Manager", "", Nemesis.MANAGER, null, true, "com.nemesis.manager", null));
        n.add(nem("hmgapi.nemesis-shortcut", "NEMESIS in the app menu", true));
        h = new ArrayList<Entry>();
        h.add(new Entry(HmgApi.APP_KEY, Entry.HMGAPI, "HMG-API", "", HmgApi.APP, null, true, -1, HmgApi.APP_PKG, null));
        h.add(new Entry("hmgapi:nemesis-shortcut", Entry.HMGAPI, "NEMESIS", "1.1.0", Nemesis.MANAGER, null, true, -1, "com.nemesis.manager", null));
        List<Entry> o = new ArrayList<Entry>();
        o.add(new Entry("app:a.b/a.b.Main", Entry.APP, "AB", "", "a.b/a.b.Main", null, true, "a.b", null));
        o.add(new Entry("car:a.b/a.b.Main", Entry.CAR, "AB", "", "a.b/a.b.Main", null, true, "a.b", null));
        o.add(new Entry("car:c.d/c.d.Main", Entry.CAR, "CD", "", "c.d/c.d.Main", null, true, "c.d", null));
        moved.clear();
        notes.clear();
        l = Dedupe.tidy(n, h, o, moved, notes);
        eq("same screen: the first kept", "nemesis:manager hmgapi:app app:a.b/a.b.Main car:c.d/c.d.Main", keys(l));
        eq("the mod's tile: NEMESIS Manager stands in", Nemesis.MANAGER_KEY, moved.get("hmgapi:nemesis-shortcut"));
        eq("its NEMESIS copy: on to NEMESIS Manager, the one kept", Nemesis.MANAGER_KEY, moved.get("nemesis:hmgapi.nemesis-shortcut"));
        eq("a car screen an app opens too: the app's", "app:a.b/a.b.Main", moved.get("car:a.b/a.b.Main"));
        yes("its note names the one kept", notes.contains("nemesis:hmgapi.nemesis-shortcut left out: HMG-API's own (nemesis:manager stands in)"));
        yes("same screen noted", notes.contains("hmgapi:nemesis-shortcut left out: opens the same screen (nemesis:manager stands in)"));
        Prefs moving = Prefs.parse("shortcuts=nemesis:hmgapi.nemesis-shortcut,hmgapi:nemesis-shortcut,car:c.d/c.d.Main\n");
        moving.rename(moved);
        eq("saved shortcuts follow to the one kept, once", "[nemesis:manager, car:c.d/c.d.Main]", moving.shortcuts.toString());
        // a screen opened another way (a launch script, a tab) is not the same
        o.clear();
        o.add(new Entry("car:x/x.Main", Entry.CAR, "X", "", "x/x.Main", null, true, "x", null));
        n.clear();
        n.add(new Entry("nemesis:x", Entry.NEMESIS, "X pkg", "", "x/x.Main", "x", true, "x", null));
        moved.clear();
        eq("a launch script is another way", 2, Dedupe.tidy(n, none, o, moved, new ArrayList<String>()).size());
        eq("names compared", "wireless carplay + android auto", Dedupe.name("  Wireless  CarPlay + Android Auto "));
    }

    private static CarScreens.Found found(String pkg, String cls, String label) {
        return new CarScreens.Found(pkg, pkg + "." + cls, label);
    }

    /** The car's own screens offered: by rules that hold on any car, names that repeat told apart. */
    private static void carScreens() {
        List<CarScreens.Found> f = new ArrayList<CarScreens.Found>();
        f.add(found("car.navi", "NaviApp", "NAVIGATION"));
        f.add(found("car.radio", "RadioMainActivity", "Radio"));
        f.add(found("car.memo", "MainActivity", "Voice Memo"));
        f.add(found("car.memo", "StorageFullPopUpActivity", "Voice Memo"));
        f.add(found("car.memo", "VoiceMemoActivityPopup", "Voice Memo"));
        f.add(found("car.climate", "activities.DialogActivity", "Climate"));
        f.add(found("car.climate", "activities.UIClimate", "Climate"));
        f.add(found("car.climate", "activities.InteriorClimate", "Climate"));
        f.add(found("car.sys", "SystemPopup", ""));
        f.add(found("car.proj", "settings.DeviceSettings", " "));
        f.add(found("car.siri", "MainActivity", "car.siri.MainActivity"));
        f.add(found(CarScreens.DEV_TOOLS, "Development", "Dev Tools"));
        f.add(found("car.display", "WaitDisplay", "Screen Saver"));
        f.add(found("car.theme", "WaitDisplay", "Screen Saver"));
        f.add(found("car.radio", "RadioMainActivity", "Radio"));
        f.add(found("car.web", "Main", "Dr. Web"));
        java.util.Map<String, Integer> left = new java.util.LinkedHashMap<String, Integer>();
        List<Entry> l = CarScreens.pick(f, left);
        eq("offered, by name", "car:car.climate/car.climate.activities.InteriorClimate car:car.climate/car.climate.activities.UIClimate "
                + "car:car.web/car.web.Main car:car.navi/car.navi.NaviApp car:car.radio/car.radio.RadioMainActivity "
                + "car:car.display/car.display.WaitDisplay car:car.theme/car.theme.WaitDisplay car:car.memo/car.memo.MainActivity", keys(l));
        eq("left out, by why", "{a popup=3, no name=2, a class name for a name=1, developer tools=1}", left.toString());
        Entry climate = l.get(1);
        yes("a car screen: opened directly, by its own name", climate.source == Entry.CAR && climate.direct && "Climate".equals(climate.name)
                && "car.climate".equals(climate.pkg) && climate.launchId == null && climate.tab < 0);
        eq("a repeated name says which", "UIClimate", climate.version);
        eq("one name, one screen: nothing more", "", l.get(3).version);
        eq("which, when the activity's name repeats too: its app's", "display WaitDisplay", l.get(5).version);
        eq("Activity is left off", "Music", CarScreens.detail("a.b.ui.MusicActivity"));
        eq("an inner class: its own name", "Main", CarScreens.detail("a.b.Outer$Main"));
        eq("just Activity stays", "Activity", CarScreens.detail("a.Activity"));
        eq("nothing found", 0, CarScreens.pick(new ArrayList<CarScreens.Found>(), null).size());
        Entry back = Entry.of(climate.line());
        yes("read back from the catalog file", back != null && back.source == Entry.CAR && "UIClimate".equals(back.version));
    }

    private static void hmgapi() {
        yes("mod id ok", HmgApi.validId("car-check2"));
        yes("mod id upper", !HmgApi.validId("Car"));
        yes("mod id leading dash", !HmgApi.validId("-x"));
        yes("mod id dot", !HmgApi.validId("a.b"));
        eq("component short class", "a.b/a.b.Main", HmgApi.component("a.b", ".Main"));
        eq("component full class", "a.b/c.d.Main", HmgApi.component("a.b", "c.d.Main"));
        eq("component missing", null, HmgApi.component("a.b", null));
        String state = "{\"serial\":3,\"mods\":{"
                + "\"car-check\":{\"enabled\":true,\"version\":\"1.2.0\"},"
                + "\"off-mod\":{\"enabled\":false,\"version\":\"1\"},"
                + "\"gen5w-drawer\":{\"enabled\":true,\"version\":\"0.1.0\"},"
                + "\"two-screens\":{\"enabled\":true},"
                + "\"star-only\":{\"enabled\":true,\"version\":\"2\"},"
                + "\"settings-only\":{\"enabled\":true,\"version\":\"3\"},"
                + "\"Bad\":{\"enabled\":true}}}";
        final java.util.Map<String, String> mj = new java.util.HashMap<String, String>();
        mj.put("car-check", "{\"id\":\"car-check\",\"name\":\"Car Check\",\"provides\":{\"launcher\":[{\"package\":\"dev.cc\",\"class\":\".Main\",\"icon\":\"icons/icon.png\"}]}}");
        mj.put("two-screens", "{\"name\":\"Two\",\"version\":\"9\",\"provides\":{\"launcher\":[{\"id\":\"a\",\"title\":\"First\",\"package\":\"p\",\"class\":\".A\"},"
                + "{\"title\":\"Second\",\"package\":\"p\",\"class\":\".B\",\"icon\":\"../x.png\"}]}}");
        mj.put("star-only", "{\"name\":\"Star\",\"provides\":{\"star_key\":[{\"id\":\"go\",\"activity\":{\"package\":\"s\",\"class\":\".Go\"}},"
                + "{\"id\":\"bc\",\"broadcast\":\"s.X\"}]}}");
        mj.put("settings-only", "{\"name\":\"Tweaks\"}");
        List<Entry> l = HmgApi.entries(state, new HmgApi.ModFiles() {
            public String read(String id) {
                return mj.get(id);
            }
        }, "gen5w-drawer", true);
        StringBuilder keys = new StringBuilder();
        for (Entry e : l) keys.append(e.key).append(' ');
        eq("keys", "hmgapi:app hmgapi:car-check hmgapi:two-screens hmgapi:two-screens/1 hmgapi:star-only hmgapi:settings-only ", keys.toString());
        Entry cc = l.get(1);
        eq("name from mod.json", "Car Check", cc.name);
        eq("version from state", "1.2.0", cc.version);
        eq("short class expanded", "dev.cc/dev.cc.Main", cc.component);
        eq("tile icon", "/data/hmgapi/mods/car-check/icons/icon.png", cc.iconFile);
        eq("title of a screen", "First", l.get(2).name);
        eq("version from mod.json", "9", l.get(2).version);
        eq("unsafe icon refused", null, l.get(3).iconFile);
        eq("star key activity", "s/s.Go", l.get(4).component);
        Entry so = l.get(5);
        eq("settings only: HMG-API's app", HmgApi.APP, so.component);
        eq("settings only: Mods tab", 0, so.tab);
        yes("settings only without the app: nothing to open",
                !HmgApi.entries("{\"mods\":{\"t\":{\"enabled\":true}}}", null, null, false).get(0).openable());
        eq("no state", 0, HmgApi.entries(null, null, null, false).size());
        eq("bad state", 0, HmgApi.entries("{not json", null, null, false).size());
    }

    /** The button HMG-API holds for the drawer, from state.json. */
    private static void button() {
        String st = "{\"mods\":{\"gen5w-drawer\":{\"enabled\":true,\"settings\":{\"button\":\"wheel_custom\"}},\"x\":{\"enabled\":true}},"
                + "\"input\":[{\"mod\":\"x\",\"key\":\"custom\",\"press\":\"hold\"},{\"mod\":\"gen5w-drawer\",\"key\":\"wheel_custom\",\"press\":\"hold\"}]}";
        eq("setting", "wheel_custom", HmgApi.buttonSetting(st, "gen5w-drawer"));
        eq("held: ours, not another mod's", "wheel_custom", HmgApi.buttonBound(st, "gen5w-drawer"));
        String taken = "{\"mods\":{\"gen5w-drawer\":{\"enabled\":true,\"settings\":{\"button\":\"custom\"}}},"
                + "\"input\":[{\"mod\":\"x\",\"key\":\"custom\",\"press\":\"hold\"}]}";
        eq("another mod took the hold: none held", null, HmgApi.buttonBound(taken, "gen5w-drawer"));
        eq("still set", "custom", HmgApi.buttonSetting(taken, "gen5w-drawer"));
        eq("no settings published: empty", "", HmgApi.buttonSetting("{\"mods\":{\"gen5w-drawer\":{\"enabled\":true}}}", "gen5w-drawer"));
        eq("turned off: not HMG-API's mod now", null, HmgApi.buttonSetting("{\"mods\":{\"gen5w-drawer\":{\"enabled\":false}}}", "gen5w-drawer"));
        eq("not a mod (came through NEMESIS)", null, HmgApi.buttonSetting("{\"mods\":{}}", "gen5w-drawer"));
        eq("no state", null, HmgApi.buttonSetting(null, "gen5w-drawer"));
        eq("no state: none held", null, HmgApi.buttonBound("{", "gen5w-drawer"));
    }

    private static void json() {
        Object o = Json.parse("{\"a\":[1,2.5,-3e2,true,false,null,\"x\\\"y\\u00e9\\n\"],\"b\":{}}");
        java.util.Map<String, Object> m = Json.object(o);
        yes("object", m != null);
        List<Object> a = Json.array(m.get("a"));
        eq("long", 1L, a.get(0));
        eq("double", 2.5, a.get(1));
        eq("exponent", -300.0, a.get(2));
        eq("true", Boolean.TRUE, a.get(3));
        eq("null", null, a.get(5));
        eq("escapes", "x\"yé\n", a.get(6));
        eq("write", "{\"a\":[1,2.5,-300.0,true,false,null,\"x\\\"yé\\n\"],\"b\":{}}", Json.write(o));
        eq("bad json", null, Json.parse("{\"a\":"));
        eq("trailing junk", null, Json.parse("{} x"));
        eq("not an object", null, Json.object(Json.parse("[1]")));
        eq("str of a number", null, Json.str(Json.object(Json.parse("{\"v\":1}")), "v"));
    }

    /** The rear camera rule: the drawer never comes back while anything says the camera may be showing. */
    private static void camera() {
        long t = 100000;
        CameraRule r = new CameraRule();
        yes("starts off", !r.on());
        yes("off: nothing to decide", !r.decide(t, false, false));
        yes("seen turns it on", r.seen(t));
        yes("seen again does not turn it on again", !r.seen(t + 1));

        // reverse on, and the reverse status lags (still says false): held until reverse off
        r = new CameraRule();
        yes("reverse on", r.hold(CameraRule.REVERSE, t));
        yes("reverse held although the status says not reversing", !r.decide(t + 700, false, false));
        yes("reverse held after 30 s", !r.decide(t + 30000, false, false));
        r.release(CameraRule.REVERSE);

        r = new CameraRule();
        r.hold(CameraRule.REVERSE, t);
        r.release(CameraRule.REVERSE);
        yes("8 s minimum after the last sign", !r.decide(t + 7999, false, false));
        yes("gone after 8 s", r.decide(t + 8000, false, false));
        yes("then off", !r.on());

        // the reverse status saying reversing is a sign each time it is read
        r = new CameraRule();
        r.seen(t);
        yes("reversing by status", !r.decide(t + 5000, false, true));
        yes("8 s counted from the last reversing read", !r.decide(t + 12000, false, false));
        yes("gone 8 s after the last reversing read", r.decide(t + 13000, false, false));

        // the camera app in front keeps it away, however long, status readable or not
        r = new CameraRule();
        r.seen(t);
        yes("in front, status unreadable", !r.decide(t + 600000, true, null));
        yes("in front, status false", !r.decide(t + 1200000, true, false));
        yes("8 s after it left the front", !r.decide(t + 1200000 + 7000, false, false));
        yes("gone 8 s after it left the front", r.decide(t + 1200000 + 8000, false, false));

        // parking and surround views hold until their own off, with no time limit
        r = new CameraRule();
        r.hold(CameraRule.PARKING, t);
        yes("parking view held for an hour", !r.decide(t + 3600000, false, false));
        r.hold(CameraRule.SVM, t + 3600000);
        r.release(CameraRule.PARKING);
        yes("surround view still held", !r.decide(t + 3700000, false, false));
        r.release(CameraRule.SVM);
        yes("both off, 8 s after the last on", r.decide(t + 3708000, false, false));

        // the camera window: held while marked visible
        r = new CameraRule();
        yes("window shown turns it on", r.window(true, t));
        yes("window visible holds", !r.decide(t + 30000, false, false));
        yes("a window hidden turns nothing on", !r.window(false, t + 31000));
        yes("window hidden: gone", r.decide(t + 31000, false, false));

        // a lost "hidden" or "reverse off": stale only with a readable status saying not reversing for 60 s
        r = new CameraRule();
        r.window(true, t);
        r.hold(CameraRule.REVERSE, t);
        r.decide(t + 1000, false, false);
        yes("59 s quiet: still away", !r.decide(t + 60999, false, false));
        yes("60 s quiet: stale flags dropped", r.decide(t + 61000, false, false));
        yes("a note says so", r.note != null && r.note.contains("reverse taken as off"));
        r = new CameraRule();
        r.window(true, t);
        r.hold(CameraRule.REVERSE, t);
        yes("status unreadable: never dropped (1 h)", !r.decide(t + 1000, false, null) && !r.decide(t + 3600000, false, null));
        r = new CameraRule();
        r.window(true, t);
        r.decide(t + 1000, false, false);
        r.decide(t + 40000, true, false);
        yes("the camera app in front restarts the 60 s", !r.decide(t + 41000, false, false) && !r.decide(t + 100999, false, false));
        yes("60 s after it left the front", r.decide(t + 101000, false, false));
        r = new CameraRule();
        r.window(true, t);
        r.decide(t + 1000, false, false);
        r.decide(t + 30000, false, null);
        yes("an unreadable status restarts the 60 s", !r.decide(t + 31000, false, false) && !r.decide(t + 90999, false, false));
        r = new CameraRule();
        r.hold(CameraRule.PARKING, t);
        r.decide(t + 1000, false, false);
        yes("a parking hold is never stale", !r.decide(t + 7200000, false, false));
        yes("what still holds", "parking-view".equals(r.why()));

        // a sign while on restarts the 8 s
        r = new CameraRule();
        r.seen(t);
        r.seen(t + 5000);
        yes("8 s from the newest sign", !r.decide(t + 12000, false, false) && r.decide(t + 13000, false, false));
    }

    /** Graceful failure: a drawer that keeps crashing stays off for the rest of the car start. */
    private static void crashes() {
        String boot = "6f1c2a7e-1111-2222-3333-444455556666";
        long t = 5000000;
        String f = null;
        eq("no file: no crashes", 0, CrashGuard.recent(null, boot, t));
        f = CrashGuard.add(f, boot, t);
        f = CrashGuard.add(f, boot, t + 1000);
        eq("two crashes", 2, CrashGuard.recent(f, boot, t + 2000));
        yes("two is not enough to stay off", CrashGuard.recent(f, boot, t + 2000) < CrashGuard.MAX);
        f = CrashGuard.add(f, boot, t + 2000);
        yes("three in 10 minutes: off", CrashGuard.recent(f, boot, t + 3000) >= CrashGuard.MAX);
        eq("older than 10 minutes do not count", 0, CrashGuard.recent(f, boot, t + 2000 + CrashGuard.WINDOW_MS + 1));
        eq("another car start does not count", 0, CrashGuard.recent(f, "another-boot", t + 3000));
        eq("a time after now (a previous start) does not count", 0, CrashGuard.recent(f, boot, t - 1));
        String nb = CrashGuard.add(CrashGuard.add(CrashGuard.add(null, null, t), "", t + 1), " ", t + 2);
        eq("no boot id: still counted", 3, CrashGuard.recent(nb, null, t + 3));
        String many = null;
        for (int i = 0; i < 25; i++) many = CrashGuard.add(many, boot, i);
        eq("only the last 10 kept", 10, many.split("\n").length);
        eq("junk lines ignored", 1, CrashGuard.recent("garbage\n" + boot + " x\n\n" + boot + " 10\n", boot, 20));
    }
}
