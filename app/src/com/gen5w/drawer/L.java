package com.gen5w.drawer;

import android.content.Context;
import android.content.res.Resources;

import java.util.Locale;

/**
 * The texts people see (app/res/values/ in English, values-ko, -fr, -es; as in EQ Engine). Android
 * picks the head unit's language; one the drawer does not have falls back to English. The log and
 * everything written to files stay in English (written in the code, never shown). Never put a shown
 * text in the code: add it to values and all three languages (tests/lang/check_lang.py).
 */
final class L {
    private static Resources res;

    private L() {}

    static synchronized void init(Context c) {
        res = c.getApplicationContext().getResources();
    }

    /** The text in the head unit's language; args fill in %1$s, %2$s, ... */
    static String s(int id, Object... args) {
        if (res == null) return "";
        try {
            String t = res.getString(id);
            return args.length == 0 ? t : String.format(Locale.getDefault(), t, args);
        } catch (RuntimeException e) {
            return "";
        }
    }
}
