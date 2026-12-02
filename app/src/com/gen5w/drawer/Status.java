package com.gen5w.drawer;

import android.content.Context;
import android.os.Build;
import android.util.DisplayMetrics;

/**
 * The status file that Save logs to USB writes (status.txt), in English. No personal data: the head
 * unit's software version, the screen, what the drawer found and how its windows are.
 */
final class Status {
    private Status() {}

    static String report(Context c) {
        StringBuilder sb = new StringBuilder();
        sb.append("Shortcut Drawer ").append(Version.NAME).append('\n');
        sb.append("android ").append(Build.VERSION.RELEASE).append(" sdk ").append(Build.VERSION.SDK_INT).append(" build ").append(Build.DISPLAY)
                .append('\n');
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        sb.append("screen ").append(dm.widthPixels).append('x').append(dm.heightPixels).append(" density ").append(dm.density).append('\n');
        sb.append("settings folder ").append(Store.dir()).append('\n');
        sb.append("service running ").append(DrawerService.running()).append(", window problem ").append(DrawerService.problem()).append('\n');
        sb.append("nemesis cli ").append(new java.io.File(Nemesis.CLI).exists()).append(", hmgapi state ")
                .append(new java.io.File(HmgApi.STATE).canRead()).append('\n');
        Catalog.Result r = Catalog.cached();
        sb.append("catalog: ").append(r.nemesis).append(" NEMESIS, ").append(r.hmgapi).append(" HMG-API, ").append(r.apps).append(" apps\n");
        for (Entry e : r.all) sb.append("  ").append(e).append('\n');
        sb.append("settings:\n").append(Store.load().format());
        return sb.toString();
    }
}
