package com.gen5w.drawer;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

/** Mounted USB sticks, raw vold mounts first (as EQ Engine finds them). */
final class Usb {
    private Usb() {}

    static List<String> roots() {
        List<String> media = new ArrayList<String>();
        List<String> storage = new ArrayList<String>();
        BufferedReader r = null;
        try {
            r = new BufferedReader(new FileReader("/proc/mounts"));
            String line;
            while ((line = r.readLine()) != null) {
                String[] f = line.split(" ");
                if (f.length < 2 || f[1].indexOf('\'') >= 0) continue;
                if (f[1].startsWith("/mnt/media_rw/usb") && !media.contains(f[1])) media.add(f[1]);
                else if (f[1].startsWith("/storage/usb") && !storage.contains(f[1])) storage.add(f[1]);
            }
        } catch (Throwable ignored) {
        } finally {
            Root.close(r);
        }
        media.addAll(storage);
        return media;
    }
}
