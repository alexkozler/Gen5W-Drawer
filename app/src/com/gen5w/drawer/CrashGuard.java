package com.gen5w.drawer;

/**
 * The drawer fails quietly: when its process has crashed MAX times within WINDOW_MS in this car start,
 * the next start shows no windows at all (no pull area, no drawer) until the head unit restarts, and
 * the settings screen says why. Android itself is never affected by the drawer's crashes (it is an
 * ordinary app); this only stops a broken drawer from flickering back over the screen again and again.
 *
 * crashes.txt holds one line per crash, "<boot id> <ms since the head unit started>" (the boot id is
 * Linux's, new at every start; the monotonic clock, since the wall clock can jump). No Android in it,
 * so the PC tests run it.
 */
final class CrashGuard {
    static final int MAX = 3;
    static final long WINDOW_MS = 10 * 60000;
    /** Lines kept in the file. */
    static final int KEEP = 10;

    private CrashGuard() {}

    /** The boot id as written ("-" when it could not be read; the times then still tell starts apart mostly). */
    static String id(String bootId) {
        return bootId == null || bootId.trim().length() == 0 ? "-" : bootId.trim();
    }

    /** How many crashes the file lists for this boot within WINDOW_MS before now. */
    static int recent(String text, String bootId, long now) {
        int n = 0;
        if (text == null) return 0;
        for (String line : text.split("\n")) {
            String[] f = line.trim().split(" ");
            if (f.length != 2 || !f[0].equals(id(bootId))) continue;
            try {
                long at = Long.parseLong(f[1]);
                if (at <= now && now - at <= WINDOW_MS) n++;
            } catch (NumberFormatException ignored) {
            }
        }
        return n;
    }

    /** The file with one more crash, now; only the last KEEP lines kept. */
    static String add(String text, String bootId, long now) {
        StringBuilder out = new StringBuilder();
        String[] old = text == null ? new String[0] : text.split("\n");
        int from = Math.max(0, old.length - (KEEP - 1));
        for (int i = from; i < old.length; i++) {
            if (old[i].trim().length() > 0) out.append(old[i].trim()).append('\n');
        }
        return out.append(id(bootId)).append(' ').append(now).append('\n').toString();
    }
}
