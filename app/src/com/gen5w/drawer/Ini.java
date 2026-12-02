package com.gen5w.drawer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads a NEMESIS.data the way NEMESIS's own parser does: [section] lines, key=value lines, '#' and
 * ';' comments, and a value that starts with '"' runs to the next unescaped '"' (\" and \\ escapes),
 * even across lines. Keys outside any section are kept under "".
 *
 * Pure Java (no Android classes), so tests/java runs it on a PC.
 */
final class Ini {
    /** section name -> (key -> value), both in file order. */
    final Map<String, Map<String, String>> sections = new LinkedHashMap<String, Map<String, String>>();

    private Ini() {}

    static Ini parse(String text) {
        Ini ini = new Ini();
        String s = text.replace("\r\n", "\n").replace('\r', '\n');
        if (s.length() > 0 && s.charAt(0) == '﻿') s = s.substring(1);
        String sec = "";
        int pos = 0, n = s.length();
        while (pos < n) {
            int end = s.indexOf('\n', pos);
            if (end < 0) end = n;
            String line = s.substring(pos, end).trim();
            if (line.startsWith("[") && line.endsWith("]")) {
                sec = line.substring(1, line.length() - 1).trim();
                ini.section(sec);
                pos = end + 1;
                continue;
            }
            int eq = s.indexOf('=', pos);
            if (line.length() == 0 || line.charAt(0) == '#' || line.charAt(0) == ';' || eq < 0 || eq >= end) {
                pos = end + 1;
                continue;
            }
            String key = s.substring(pos, eq).trim();
            int v = eq + 1;
            while (v < n && (s.charAt(v) == ' ' || s.charAt(v) == '\t')) v++;
            String value;
            if (v < n && s.charAt(v) == '"') {
                StringBuilder b = new StringBuilder();
                int j = v + 1;
                boolean closed = false;
                while (j < n) {
                    char c = s.charAt(j++);
                    if (c == '"') {
                        closed = true;
                        break;
                    }
                    if (c == '\\' && j < n && (s.charAt(j) == '"' || s.charAt(j) == '\\')) c = s.charAt(j++);
                    b.append(c);
                }
                value = b.toString();
                if (!closed) {
                    ini.section(sec).put(key, value);
                    break;
                }
                end = s.indexOf('\n', j);
                if (end < 0) end = n;
            } else {
                value = s.substring(v, end).trim();
            }
            ini.section(sec).put(key, value);
            pos = end + 1;
        }
        return ini;
    }

    private Map<String, String> section(String name) {
        Map<String, String> m = sections.get(name);
        if (m == null) {
            m = new LinkedHashMap<String, String>();
            sections.put(name, m);
        }
        return m;
    }

    /** A value, or null. */
    String get(String section, String key) {
        Map<String, String> m = sections.get(section);
        return m == null ? null : m.get(key);
    }

    /** The section names that start with prefix ("app." gives app.0, app.1, ...), in file order. */
    List<String> named(String prefix) {
        List<String> out = new ArrayList<String>();
        for (String k : sections.keySet()) if (k.startsWith(prefix)) out.add(k);
        return out;
    }
}
