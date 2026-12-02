package com.gen5w.drawer;

import java.nio.charset.Charset;
import java.util.Locale;

/**
 * The stand-in icon for a shortcut without one of its own: a coloured circle with the name's first
 * letter in white. The colour comes from the name alone, so the same name always gets the same colour,
 * on every car and after every update or reinstall ("EQ Engine" is always orange with an "E").
 *
 * Pure Java (no Android classes), so tests/java runs it on a PC.
 */
final class Letter {
    /**
     * The colours, each dark enough for a white letter (contrast at least 3:1, the minimum for large
     * text). Their order is part of the algorithm: changing it changes every stand-in icon's colour.
     */
    static final int[] COLORS = {
        0xFFE53935, // red
        0xFFD81B60, // pink
        0xFF8E24AA, // purple
        0xFF5E35B1, // deep purple
        0xFF3949AB, // indigo
        0xFF1E88E5, // blue
        0xFF0277BD, // light blue
        0xFF00838F, // cyan
        0xFF00796B, // teal
        0xFF388E3C, // green
        0xFF558B2F, // light green
        0xFF6D4C41, // brown
        0xFF546E7A, // blue grey
        0xFFEF6C00, // orange
    };

    private static final Charset UTF8 = Charset.forName("UTF-8");

    private Letter() {}

    /** The name as the colour sees it: lower case, letters and digits only ("EQ Engine" -> "eqengine"). */
    static String key(String name) {
        if (name == null) return "";
        String low = name.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(low.length());
        for (int i = 0; i < low.length(); ) {
            int cp = low.codePointAt(i);
            if (Character.isLetterOrDigit(cp)) sb.appendCodePoint(cp);
            i += Character.charCount(cp);
        }
        return sb.toString();
    }

    /** 32-bit FNV-1a of the key's UTF-8 bytes. */
    static int hash(String key) {
        int h = 0x811c9dc5;
        for (byte b : key.getBytes(UTF8)) {
            h ^= (b & 0xff);
            h *= 0x01000193;
        }
        return h;
    }

    /** Which of COLORS a name gets. */
    static int index(String name) {
        return (int) ((hash(key(name)) & 0xffffffffL) % COLORS.length);
    }

    /** The name's colour (ARGB). */
    static int color(String name) {
        return COLORS[index(name)];
    }

    /** The first letter or digit of the name, in upper case ("EQ Engine" -> "E", "3D Maps" -> "3"); "?" when it has none. */
    static String letter(String name) {
        if (name != null) {
            for (int i = 0; i < name.length(); ) {
                int cp = name.codePointAt(i);
                if (Character.isLetterOrDigit(cp)) {
                    // one letter even where upper case makes two ("ß" -> "SS" -> "S")
                    String u = new String(Character.toChars(cp)).toUpperCase(Locale.ROOT);
                    return u.substring(0, Character.charCount(u.codePointAt(0)));
                }
                i += Character.charCount(cp);
            }
        }
        return "?";
    }
}
