package com.gen5w.drawer;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.util.DisplayMetrics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The status file that Save logs to USB writes (status.txt), in English. No personal data: the head
 * unit's software version, the screen, what the drawer found, how its windows are, and which of the
 * car's own apps can be launched (and why any of those is not offered).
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
        sb.append("settings folder ").append(Store.dir()).append(Store.nemesisPackage() ? " (NEMESIS package)" : "").append('\n');
        String manager = Catalog.version(c.getPackageManager(), Nemesis.MANAGER_PKG);
        sb.append("nemesis manager ").append(manager.length() > 0 ? manager : "(not installed)").append(Nemesis.ownDrawer(manager) ? ", has its own drawer" : "")
                .append('\n');
        sb.append("service running ").append(DrawerService.running()).append(", window problem ").append(DrawerService.problem()).append('\n');
        sb.append("nemesis cli ").append(new java.io.File(Nemesis.CLI).exists()).append(", hmgapi state ")
                .append(new java.io.File(HmgApi.STATE).canRead()).append(", hmgapi stands alone (2.0.0 on) ").append(Catalog.cached().standalone)
                .append('\n');
        String st = Store.read(new java.io.File(HmgApi.STATE), 1024 * 1024);
        String set = HmgApi.buttonSetting(st, Catalog.SELF_HMGAPI);
        if (set != null) {
            sb.append("hmgapi button: setting ").append(set.length() > 0 ? set : "(none)").append(", held ")
                    .append(HmgApi.buttonBound(st, Catalog.SELF_HMGAPI)).append('\n');
        }
        Catalog.Result r = Catalog.cached();
        sb.append("catalog: ").append(r.nemesis).append(" NEMESIS, ").append(r.hmgapi).append(" HMG-API, ").append(r.apps).append(" apps, ").append(r.car)
                .append(" car screens\n");
        for (Entry e : r.all) sb.append("  ").append(e).append('\n');
        sb.append("settings:\n").append(Store.load().format());
        carApps(c, sb);
        return sb.toString();
    }

    /**
     * The car's own apps that Android says can be launched (a launcher icon, installed with the system), each
     * with why it is not offered when it is not (CarScreens), so it can be seen which ones a unit has (they
     * differ between cars).
     */
    private static void carApps(Context c, StringBuilder sb) {
        try {
            PackageManager pm = c.getPackageManager();
            List<ResolveInfo> ris = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
            List<String> lines = new ArrayList<String>();
            for (ResolveInfo ri : ris) {
                if (ri.activityInfo == null) continue;
                ApplicationInfo ai = ri.activityInfo.applicationInfo;
                if ((ai.flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0) continue;
                CharSequence label = ri.loadLabel(pm);
                String why = CarScreens.why(new CarScreens.Found(ri.activityInfo.packageName, ri.activityInfo.name, label == null ? null : label.toString()));
                lines.add(ri.activityInfo.packageName + "/" + ri.activityInfo.name + " \"" + (label == null ? "" : label) + "\""
                        + (why != null ? "  (not offered: " + why + ")" : ""));
            }
            Collections.sort(lines);
            sb.append("car apps with a launcher icon (").append(lines.size()).append("):\n");
            for (String l : lines) sb.append("  ").append(l).append('\n');
        } catch (Throwable t) {
            sb.append("car apps: ").append(t).append('\n');
        }
    }
}
