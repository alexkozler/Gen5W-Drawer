package com.gen5w.drawer;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

/**
 * The texts people see (app/res/values/ in English, values-ko, -fr, -es; as in EQ Engine), in the
 * language chosen in the settings (Prefs.lang), else the head unit's when the drawer has it, else
 * English. The log and everything written to files stay in English (written in the code, never shown).
 * Never put a shown text in the code: add it to values and all three languages (tests/lang/check_lang.py).
 *
 * The settings screen and the drawer run in one process and share this: each keeps the language its
 * texts are in (code()) and puts them in again when that is not the one shown now.
 */
final class L {
    /** Each of Prefs.LANGS in its own language. */
    static final String[] NAMES = {"English", "한국어", "Français", "Español"};

    private static Resources res;
    /** The language shown now (one of Prefs.LANGS), and the choice it comes from ("" = the head unit's). */
    private static String code = "en", chosen = "";

    private L() {}

    /** Texts in the language chosen last (the head unit's until a choice is read). */
    static synchronized void init(Context c) {
        if (res == null) load(c);
    }

    /** choice: one of Prefs.LANGS, or "" for the head unit's language. */
    static synchronized void use(Context c, String choice) {
        chosen = Prefs.knownLang(choice) ? choice : "";
        reload(c);
    }

    /** The same choice again: after the head unit's language may have changed. */
    static synchronized void again(Context c) {
        reload(c);
    }

    private static void reload(Context c) {
        String was = res == null ? null : code;
        load(c);
        if (was != null && !was.equals(code)) DLog.i("language: " + code + (chosen.length() == 0 ? " (the head unit's)" : " (chosen)"));
    }

    private static void load(Context c) {
        Context app = c.getApplicationContext();
        String sys = system();
        code = chosen.length() > 0 ? chosen : sys != null ? sys : "en";
        // the head unit's own language: the app's own texts, which follow it; another one: made for it
        res = code.equals(sys) ? app.getResources() : in(app, code);
    }

    /** The head unit's language when the drawer has it, or null. */
    static String system() {
        Locale l = Locale.getDefault();
        String k = l == null ? "" : l.getLanguage();
        return Prefs.knownLang(k) ? k : null;
    }

    /** The language shown now (one of Prefs.LANGS). */
    static synchronized String code() {
        return code;
    }

    /** A language's name in that language. */
    static String name(String k) {
        for (int i = 0; i < Prefs.LANGS.length; i++) if (Prefs.LANGS[i].equals(k)) return NAMES[i];
        return k;
    }

    private static Resources in(Context app, String k) {
        try {
            Configuration conf = new Configuration(app.getResources().getConfiguration());
            conf.locale = new Locale(k);
            // (Android 4.2 on; the stubs this is compiled against are older)
            Context c = (Context) Context.class.getMethod("createConfigurationContext", Configuration.class).invoke(app, conf);
            return c.getResources();
        } catch (Throwable t) {
            DLog.e("texts in " + k + " are not available", t);
            return app.getResources();
        }
    }

    /** The text in the shown language; args fill in %1$s, %2$s, ... */
    static synchronized String s(int id, Object... args) {
        if (res == null) return "";
        try {
            String t = res.getString(id);
            return args.length == 0 ? t : String.format(Locale.US, t, args);
        } catch (RuntimeException e) {
            return "";
        }
    }
}
