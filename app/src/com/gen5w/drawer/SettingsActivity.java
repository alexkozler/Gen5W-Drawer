package com.gen5w.drawer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * The drawer's one screen (what NEMESIS Manager and HMG-API open, and the drawer's cog): which
 * shortcuts are in the drawer and in what order, where the pull starts, and the drawer's status.
 * Every change is saved at once and the drawer follows it.
 */
public final class SettingsActivity extends Activity {
    private Prefs prefs = new Prefs();
    private Catalog.Result found;
    private LinearLayout list, side;
    private TextView hint, status;
    private boolean busy;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        L.init(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, Ui.dp(this, 12), pad, 0);

        // left: the shortcuts
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView title = Ui.line(this, L.s(R.string.set_title, Version.NAME), 24, Ui.ON_SURFACE, true);
        left.addView(title);
        hint = Ui.text(this, L.s(R.string.set_list_hint), 16, Ui.ON_SURFACE_VAR, false);
        hint.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));
        left.addView(hint);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, Ui.dp(this, 8), Ui.dp(this, 16));
        sv.addView(list);
        left.addView(sv, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 3));

        View gap = new View(this);
        root.addView(gap, new LinearLayout.LayoutParams(Ui.dp(this, 24), 1));

        // right: the pull area and the status
        ScrollView sv2 = new ScrollView(this);
        side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(0, 0, 0, Ui.dp(this, 16));
        sv2.addView(side);
        root.addView(sv2, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 2));
        setContentView(root);

        Bg.run(new Runnable() {
            public void run() {
                final Prefs p = Store.load();
                final Catalog.Result r = Catalog.cached();
                Bg.main(new Runnable() {
                    public void run() {
                        prefs = p;
                        found = r;
                        build();
                        refresh();
                    }
                });
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        DrawerService.start(this, null);
    }

    // ------------------------------------------------------------------ the list

    private void build() {
        buildSide();
        buildList();
    }

    private void buildList() {
        list.removeAllViews();
        List<Entry> all = found == null ? new ArrayList<Entry>() : found.all;
        // the chosen ones first, in the drawer's order, then the rest by name
        List<Entry> shown = new ArrayList<Entry>();
        for (String k : prefs.shortcuts) {
            Entry e = find(all, k);
            // one that is gone still takes a place in the drawer's 6 until it is unticked
            shown.add(e != null ? e : Entry.missing(k));
        }
        for (Entry e : all) if (!shown.contains(e)) shown.add(e);
        boolean full = prefs.shortcuts.size() >= Prefs.MAX;
        hint.setText(full ? L.s(R.string.set_full) : L.s(R.string.set_list_hint));
        hint.setTextColor(full ? Ui.WARN : Ui.ON_SURFACE_VAR);
        if (shown.isEmpty()) {
            TextView t = Ui.text(this, L.s(R.string.set_none_found), 18, Ui.ON_SURFACE_VAR, false);
            t.setPadding(0, Ui.dp(this, 24), 0, 0);
            list.addView(t);
        }
        for (Entry e : shown) list.addView(row(e, full));
    }

    private static Entry find(List<Entry> all, String key) {
        for (Entry e : all) if (e.key.equals(key)) return e;
        return null;
    }

    private View row(final Entry e, boolean full) {
        final int at = prefs.shortcuts.indexOf(e.key);
        final boolean chosen = at >= 0;
        final boolean gone = chosen && found != null && find(found.all, e.key) == null;
        // a chosen one can always be unticked, even one that cannot be opened (any more)
        boolean can = chosen || e.openable() && !full;
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        r.setBackground(Ui.states(Ui.round(chosen ? Ui.SURFACE_HI : Ui.SURFACE, Ui.dp(this, 16)),
                Ui.round(Ui.SURFACE_TOP, Ui.dp(this, 16)), Ui.round(Ui.SURFACE, Ui.dp(this, 16))));
        r.setMinimumHeight(Ui.dp(this, 64));
        r.setEnabled(can);
        r.setClickable(true);
        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (chosen) prefs.remove(e.key);
                else prefs.add(e.key);
                changed();
            }
        });
        r.addView(new Check(chosen, can), new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        ImageView iv = new ImageView(this);
        Drawable d = Icons.of(this, e, Ui.dp(this, 44));
        iv.setImageDrawable(d);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        il.leftMargin = Ui.dp(this, 10);
        il.rightMargin = Ui.dp(this, 14);
        iv.setAlpha(e.openable() ? 1f : 0.4f);
        r.addView(iv, il);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Ui.line(this, e.name, 19, e.openable() ? Ui.ON_SURFACE : Ui.ON_SURFACE_VAR, false));
        String src = L.s(e.source == Entry.NEMESIS ? R.string.set_src_nemesis : e.source == Entry.HMGAPI ? R.string.set_src_hmgapi
                : R.string.set_src_app);
        if (e.version.length() > 0) src = L.s(R.string.set_src_version, src, e.version);
        if (gone) src = src + " · " + L.s(R.string.set_missing);
        else if (!e.openable()) src = src + " · " + L.s(R.string.set_not_openable);
        TextView s = Ui.line(this, src, 14, Ui.ON_SURFACE_VAR, false);
        s.setPadding(0, Ui.dp(this, 4), 0, 0);
        words.addView(s);
        r.addView(words, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (chosen) {
            r.addView(arrow(e, -1, at > 0));
            r.addView(arrow(e, +1, at < prefs.shortcuts.size() - 1));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        r.setLayoutParams(lp);
        return r;
    }

    private View arrow(final Entry e, final int by, boolean can) {
        TextView b = Ui.button(this, by < 0 ? "▲" : "▼", Ui.TEXT, new View.OnClickListener() {
            public void onClick(View v) {
                if (prefs.move(e.key, by)) changed();
            }
        });
        b.setMinWidth(Ui.dp(this, 56));
        b.setPadding(0, 0, 0, 0);
        b.setEnabled(can);
        b.setAlpha(can ? 1f : 0.3f);
        b.setContentDescription(L.s(by < 0 ? R.string.set_up : R.string.set_down));
        return b;
    }

    /** The round tick in front of each row. */
    private final class Check extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean on, can;

        Check(boolean on, boolean can) {
            super(SettingsActivity.this);
            this.on = on;
            this.can = can;
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = Ui.density(getContext());
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = 13 * d;
            p.setStrokeWidth(2.5f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            if (on) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.PRIMARY);
                c.drawCircle(cx, cy, r, p);
                p.setColor(Ui.ON_PRIMARY);
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(cx - 6 * d, cy, cx - 1.5f * d, cy + 5 * d, p);
                c.drawLine(cx - 1.5f * d, cy + 5 * d, cx + 6.5f * d, cy - 5 * d, p);
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setColor(can ? Ui.ON_SURFACE_VAR : Ui.OUTLINE);
                c.drawCircle(cx, cy, r, p);
            }
        }
    }

    // ------------------------------------------------------------------ the pull area and status

    private void buildSide() {
        side.removeAllViews();
        section(R.string.set_area, 0);
        final String[] areas = Prefs.AREAS;
        int[] names = {R.string.set_area_left, R.string.set_area_center, R.string.set_area_right, R.string.set_area_full};
        LinearLayout chips = chipRow();
        for (int i = 0; i < areas.length; i++) {
            final String a = areas[i];
            chips.addView(chip(L.s(names[i]), a.equals(prefs.area), new View.OnClickListener() {
                public void onClick(View v) {
                    prefs.area = a;
                    changed();
                }
            }));
        }
        side.addView(chips);

        section(R.string.set_area_size, 14);
        final int[] sizes = {6, Prefs.AREA_DP_DEFAULT, 16};
        int[] sizeNames = {R.string.set_area_thin, R.string.set_area_normal, R.string.set_area_wide};
        LinearLayout chips2 = chipRow();
        for (int i = 0; i < sizes.length; i++) {
            final int s = sizes[i];
            chips2.addView(chip(L.s(sizeNames[i]), prefs.areaDp == s, new View.OnClickListener() {
                public void onClick(View v) {
                    prefs.areaDp = s;
                    changed();
                }
            }));
        }
        side.addView(chips2);

        side.addView(switchRow(R.string.set_handle, prefs.handle, new Toggle.Changed() {
            public void changed(boolean on) {
                prefs.handle = on;
                SettingsActivity.this.changed();
            }
        }));
        side.addView(switchRow(R.string.set_on, prefs.on, new Toggle.Changed() {
            public void changed(boolean on) {
                prefs.on = on;
                SettingsActivity.this.changed();
            }
        }));

        LinearLayout buttons = chipRow();
        buttons.addView(Ui.button(this, L.s(R.string.set_try), Ui.FILLED, new View.OnClickListener() {
            public void onClick(View v) {
                DrawerService.start(SettingsActivity.this, DrawerService.OPEN);
            }
        }));
        side.addView(buttons);

        section(R.string.set_status, 18);
        status = Ui.text(this, "", 16, Ui.ON_SURFACE_VAR, false);
        status.setLineSpacing(0, 1.2f);
        side.addView(status);
        LinearLayout more = chipRow();
        more.addView(Ui.button(this, L.s(R.string.set_refresh), Ui.TONAL, new View.OnClickListener() {
            public void onClick(View v) {
                refresh();
            }
        }));
        View g = new View(this);
        more.addView(g, new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        more.addView(Ui.button(this, L.s(R.string.set_logs), Ui.OUTLINED, new View.OnClickListener() {
            public void onClick(View v) {
                saveLogs();
            }
        }));
        side.addView(more);
        showStatus();
    }

    private void section(int text, int topDp) {
        TextView t = Ui.line(this, L.s(text), 18, Ui.ON_SURFACE, true);
        t.setPadding(0, Ui.dp(this, topDp), 0, Ui.dp(this, 8));
        side.addView(t);
    }

    private LinearLayout chipRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return r;
    }

    private TextView chip(String label, boolean on, View.OnClickListener l) {
        TextView t = Ui.line(this, label, 17, on ? Ui.ON_PRIMARY_CONTAINER : Ui.ON_SURFACE_VAR, on);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        t.setMinHeight(Ui.dp(this, 52));
        float r = Ui.dp(this, 14);
        t.setBackground(Ui.states(on ? Ui.round(Ui.PRIMARY_CONTAINER, r) : Ui.outlined(0, Ui.OUTLINE, Ui.dp(this, 1.5f), r),
                Ui.round(Ui.SURFACE_TOP, r), null));
        t.setClickable(true);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        lp.rightMargin = Ui.dp(this, 8);
        t.setLayoutParams(lp);
        return t;
    }

    private View switchRow(int text, boolean on, Toggle.Changed l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, Ui.dp(this, 6), 0, 0);
        r.addView(Ui.text(this, L.s(text), 18, Ui.ON_SURFACE, false), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Toggle t = new Toggle(this, on);
        t.onChange(l);
        r.addView(t);
        return r;
    }

    private void showStatus() {
        if (status == null) return;
        StringBuilder sb = new StringBuilder();
        String problem = DrawerService.problem();
        if (DrawerService.crashedOut()) sb.append(L.s(R.string.st_crashed, "" + CrashGuard.MAX));
        else if (problem != null) sb.append(L.s(R.string.st_no_overlay, problem));
        else sb.append(L.s(prefs.on ? R.string.st_running : R.string.st_off));
        if (found != null) {
            sb.append('\n').append(L.s(R.string.st_found, "" + found.nemesis, "" + found.hmgapi, "" + found.apps));
            if (!found.nemesisThere) sb.append('\n').append(L.s(R.string.st_no_nemesis));
            else if (!found.rootOk) sb.append('\n').append(L.s(R.string.st_no_root));
            if (!found.hmgapiThere) sb.append('\n').append(L.s(R.string.st_no_hmgapi));
        }
        status.setText(sb.toString());
    }

    // ------------------------------------------------------------------ actions

    /** A setting changed: save it, tell the drawer, redraw. */
    private void changed() {
        final Prefs p = Prefs.parse(prefs.format());
        Bg.run(new Runnable() {
            public void run() {
                Store.save(p);
                Bg.main(new Runnable() {
                    public void run() {
                        DrawerService.start(SettingsActivity.this, DrawerService.RELOAD);
                    }
                });
            }
        });
        build();
    }

    private void refresh() {
        if (busy) return;
        busy = true;
        Bg.run(new Runnable() {
            public void run() {
                final Catalog.Result r = Catalog.load(getApplicationContext());
                Bg.main(new Runnable() {
                    public void run() {
                        busy = false;
                        found = r;
                        Icons.forget();
                        if (!isFinishing()) build();
                        DrawerService.start(SettingsActivity.this, DrawerService.RELOAD);
                    }
                });
            }
        });
    }

    private void saveLogs() {
        Bg.run(new Runnable() {
            public void run() {
                final String where = Store.saveLogs(getApplicationContext());
                Bg.main(new Runnable() {
                    public void run() {
                        String msg = where == null ? L.s(R.string.logs_failed)
                                : where.length() == 0 ? L.s(R.string.logs_no_usb) : L.s(R.string.logs_saved, where);
                        Toast.makeText(SettingsActivity.this, msg, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
    }
}
