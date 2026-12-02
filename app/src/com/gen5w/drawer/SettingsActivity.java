package com.gen5w.drawer;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * The drawer's settings (what NEMESIS Manager and HMG-API open, and the drawer's cog), laid out like the
 * car's own settings: the title along the top, the pages on the left, the open page's list in the middle
 * and a few words about it on the right. The pages: which shortcuts are in the drawer and in what order,
 * where along the top edge the pull starts, how tall the pull area is, the colours, and the status.
 * Every change is saved at once and the drawer follows it.
 */
public final class SettingsActivity extends Activity {
    private static final int SHORTCUTS = 0, PULL_FROM = 1, PULL_AREA = 2, COLOURS = 3, STATUS = 4;
    private static final int[] PAGES = {R.string.drawer_title, R.string.set_area, R.string.set_area_size, R.string.set_theme,
            R.string.set_status};
    /** The pull area heights offered (dp). */
    private static final int[] SIZES = {6, Prefs.AREA_DP_DEFAULT, 16};
    private static final String PAGE = "page";

    private Prefs prefs = new Prefs();
    private Catalog.Result found;
    private LinearLayout rail, list, info;
    private ScrollView listScroll, infoScroll;
    /** On the status page: its dot and its words (null on the other pages). */
    private View statusDot;
    private TextView status, statusMore;
    private int page = SHORTCUTS;
    private boolean busy;
    /** The settings have been read (the screen can be filled). */
    private boolean ready;
    /** The colours the screen is in (true: night), or null before it is made. */
    private Boolean painted;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        L.init(this);
        if (b != null) page = Math.max(0, Math.min(PAGES.length - 1, b.getInt(PAGE, SHORTCUTS)));
        // in the car's day or night colours until the settings are read
        paint();
        Bg.run(new Runnable() {
            public void run() {
                final Prefs p = Store.load();
                final Catalog.Result r = Catalog.cached();
                Bg.main(new Runnable() {
                    public void run() {
                        prefs = p;
                        found = r;
                        ready = true;
                        paint();
                        build();
                        refresh();
                    }
                });
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt(PAGE, page);
    }

    /** The car switched between day and night (or the language changed): the screen is made again. */
    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        painted = null;
        paint();
        if (ready) build();
    }

    /** Makes the screen's frame again when the colours it should be in (the choice, the car's display) are not the ones it has. */
    private void paint() {
        boolean night = Ui.nightFor(this, prefs.theme);
        Ui.palette(night);
        if (painted != null && painted == night) return;
        painted = night;
        frame();
    }

    private void frame() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int hair = Ui.hairline(this);

        // along the top: back on the left, the title in the middle, Refresh on the right
        FrameLayout top = new FrameLayout(this);
        int side = Ui.dp(this, 16);
        Glyph back = new Glyph(this, Glyph.BACK, new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        back.setContentDescription(L.s(R.string.set_back));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 48), Gravity.LEFT | Gravity.CENTER_VERTICAL);
        bl.leftMargin = side;
        top.addView(back, bl);
        TextView title = Ui.line(this, L.s(R.string.set_title, Version.NAME), 24, Ui.TITLE, false);
        title.setGravity(Gravity.CENTER);
        // (clear of the buttons on either side)
        title.setPadding(Ui.dp(this, 200), 0, Ui.dp(this, 200), 0);
        top.addView(title, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        TextView refresh = Ui.button(this, L.s(R.string.set_refresh), new View.OnClickListener() {
            public void onClick(View v) {
                refresh();
            }
        });
        refresh.setMinHeight(Ui.dp(this, 48));
        FrameLayout.LayoutParams rl = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48),
                Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        rl.rightMargin = side;
        top.addView(refresh, rl);
        root.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 60)));
        root.addView(Ui.divider(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, hair));

        // below: the pages | the open page's list | a few words about it
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        ScrollView railScroll = new ScrollView(this);
        rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        railScroll.addView(rail);
        body.addView(railScroll, new LinearLayout.LayoutParams(Ui.dp(this, 245), LinearLayout.LayoutParams.MATCH_PARENT));
        body.addView(Ui.divider(this), new LinearLayout.LayoutParams(hair, LinearLayout.LayoutParams.MATCH_PARENT));
        listScroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(list);
        body.addView(listScroll, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        body.addView(Ui.divider(this), new LinearLayout.LayoutParams(hair, LinearLayout.LayoutParams.MATCH_PARENT));
        infoScroll = new ScrollView(this);
        info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(Ui.dp(this, 32), Ui.dp(this, 28), Ui.dp(this, 32), Ui.dp(this, 28));
        infoScroll.addView(info);
        body.addView(infoScroll, new LinearLayout.LayoutParams(Ui.dp(this, 425), LinearLayout.LayoutParams.MATCH_PARENT));
        root.addView(body, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        statusDot = null;
        status = statusMore = null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        DrawerService.start(this, null);
    }

    // ------------------------------------------------------------------ the screen

    private void build() {
        buildRail();
        list.removeAllViews();
        info.removeAllViews();
        statusDot = null;
        status = statusMore = null;
        switch (page) {
        case PULL_FROM:
            buildPullFrom();
            break;
        case PULL_AREA:
            buildPullArea();
            break;
        case COLOURS:
            buildColours();
            break;
        case STATUS:
            buildStatus();
            break;
        default:
            buildShortcuts();
            break;
        }
    }

    private void buildRail() {
        rail.removeAllViews();
        for (int i = 0; i < PAGES.length; i++) {
            final int p = i;
            TextView t = Ui.text(this, L.s(PAGES[i]), 22, i == page ? Ui.ACCENT_TEXT : Ui.RAIL, false);
            t.setMaxLines(2);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setPadding(Ui.dp(this, 28), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 6));
            t.setMinHeight(Ui.dp(this, 72));
            t.setBackground(Ui.row(false));
            t.setClickable(true);
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (page == p) return;
                    page = p;
                    build();
                    listScroll.scrollTo(0, 0);
                    infoScroll.scrollTo(0, 0);
                }
            });
            rail.addView(t, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }

    /** One row of the middle list: 72 dp high at least, tinted when it is the chosen one. */
    private LinearLayout row(boolean selected, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 20), Ui.dp(this, 8));
        r.setMinimumHeight(Ui.dp(this, 72));
        r.setBackground(Ui.row(selected));
        if (l != null) {
            r.setClickable(true);
            r.setOnClickListener(l);
        }
        return r;
    }

    /** Puts a row in the list, with a line under it. */
    private void add(View row) {
        list.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        list.addView(Ui.divider(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.hairline(this)));
    }

    /** A row's tick box or radio ring, at its start. */
    private void mark(LinearLayout row, int kind, boolean on, boolean can) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
        lp.rightMargin = Ui.dp(this, 18);
        row.addView(new Mark(this, kind, on, can), lp);
    }

    /** A row's words, taking the rest of it: its name, and a second line under it (or none). */
    private void words(LinearLayout row, String name, String more, boolean dim) {
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(Ui.line(this, name, 24, dim ? Ui.TEXT2 : Ui.TEXT, false));
        if (more != null) {
            TextView s = Ui.text(this, more, 18, Ui.TEXT2, false);
            s.setMaxLines(2);
            s.setEllipsize(TextUtils.TruncateAt.END);
            s.setPadding(0, Ui.dp(this, 5), 0, 0);
            w.addView(s);
        }
        row.addView(w, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    }

    /** A row of a radio list. */
    private void choice(String name, String more, boolean on, View.OnClickListener l) {
        LinearLayout r = row(on, l);
        mark(r, Mark.RADIO, on, true);
        words(r, name, more, false);
        add(r);
    }

    /** A row with a tick box. */
    private void tick(String name, boolean on, View.OnClickListener l) {
        LinearLayout r = row(false, l);
        mark(r, Mark.BOX, on, true);
        words(r, name, null, false);
        add(r);
    }

    /** A few words on the right. */
    private TextView note(String s, int color) {
        TextView t = Ui.text(this, s, 18, color, false);
        t.setLineSpacing(0, 1.25f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (info.getChildCount() > 0) lp.topMargin = Ui.dp(this, 16);
        info.addView(t, lp);
        return t;
    }

    // ------------------------------------------------------------------ the shortcuts

    private void buildShortcuts() {
        List<Entry> all = found == null ? new ArrayList<Entry>() : found.all;
        // the chosen ones first, in the drawer's order, then the rest by name
        List<Entry> shown = new ArrayList<Entry>();
        List<Entry> chosen = new ArrayList<Entry>();
        for (String k : prefs.shortcuts) {
            Entry e = find(all, k);
            // one that is gone still takes a place in the drawer's 6 until it is unticked
            Entry s = e != null ? e : Entry.missing(k);
            shown.add(s);
            chosen.add(s);
        }
        for (Entry e : all) if (!shown.contains(e)) shown.add(e);
        boolean full = prefs.shortcuts.size() >= Prefs.MAX;
        if (shown.isEmpty()) {
            LinearLayout r = row(false, null);
            words(r, L.s(R.string.set_none_found), null, true);
            add(r);
        }
        for (Entry e : shown) add(shortcut(e, full));

        // on the right: how it works, how many are in, and the drawer's row of icons
        note(L.s(R.string.set_list_hint), Ui.TEXT2);
        if (full) note(L.s(R.string.set_full), Ui.WARN);
        note(L.s(R.string.set_count, "" + prefs.shortcuts.size(), "" + Prefs.MAX), Ui.TEXT2);
        if (!chosen.isEmpty()) {
            LinearLayout icons = new LinearLayout(this);
            icons.setOrientation(LinearLayout.HORIZONTAL);
            GradientDrawable g = new GradientDrawable();
            float r = Ui.dp(this, 12);
            g.setColor(Ui.PANEL);
            g.setStroke(Ui.hairline(this), Ui.PANEL_LINE);
            g.setCornerRadii(new float[] {0, 0, 0, 0, r, r, r, r});
            icons.setBackground(g);
            icons.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 12));
            int s = Ui.dp(this, 40);
            for (Entry e : chosen) {
                ImageView iv = new ImageView(this);
                iv.setImageDrawable(Icons.of(this, e, s));
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(s, s);
                il.rightMargin = Ui.dp(this, 8);
                icons.addView(iv, il);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 16);
            info.addView(icons, lp);
        }
    }

    private static Entry find(List<Entry> all, String key) {
        for (Entry e : all) if (e.key.equals(key)) return e;
        return null;
    }

    private View shortcut(final Entry e, boolean full) {
        final int at = prefs.shortcuts.indexOf(e.key);
        final boolean chosen = at >= 0;
        final boolean gone = chosen && found != null && find(found.all, e.key) == null;
        // a chosen one can always be unticked, even one that cannot be opened (any more)
        boolean can = chosen || e.openable() && !full;
        LinearLayout r = row(false, new View.OnClickListener() {
            public void onClick(View v) {
                if (chosen) prefs.remove(e.key);
                else prefs.add(e.key);
                changed();
            }
        });
        r.setEnabled(can);
        mark(r, Mark.BOX, chosen, can);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(Icons.of(this, e, Ui.dp(this, 44)));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setAlpha(e.openable() ? 1f : 0.4f);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        il.rightMargin = Ui.dp(this, 18);
        r.addView(iv, il);
        String src = L.s(e.source == Entry.NEMESIS ? R.string.set_src_nemesis : e.source == Entry.HMGAPI ? R.string.set_src_hmgapi
                : R.string.set_src_app);
        if (e.version.length() > 0) src = L.s(R.string.set_src_version, src, e.version);
        if (gone) src = src + " · " + L.s(R.string.set_missing);
        else if (!e.openable()) src = src + " · " + L.s(R.string.set_not_openable);
        words(r, e.name, src, !e.openable());
        if (chosen) {
            r.addView(arrow(e, -1, at > 0));
            r.addView(arrow(e, +1, at < prefs.shortcuts.size() - 1));
        }
        return r;
    }

    private View arrow(final Entry e, final int by, boolean can) {
        Glyph b = new Glyph(this, by < 0 ? Glyph.UP : Glyph.DOWN, new View.OnClickListener() {
            public void onClick(View v) {
                if (prefs.move(e.key, by)) changed();
            }
        });
        b.setEnabled(can);
        b.setAlpha(can ? 1f : 0.35f);
        b.setContentDescription(L.s(by < 0 ? R.string.set_up : R.string.set_down));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 52));
        lp.leftMargin = Ui.dp(this, 10);
        b.setLayoutParams(lp);
        return b;
    }

    // ------------------------------------------------------------------ the pull area

    private void buildPullFrom() {
        int[] names = {R.string.set_area_left, R.string.set_area_center, R.string.set_area_right, R.string.set_area_full};
        int[] more = {R.string.set_area_left_more, R.string.set_area_center_more, R.string.set_area_right_more, R.string.set_area_full_more};
        for (int i = 0; i < Prefs.AREAS.length; i++) {
            final String a = Prefs.AREAS[i];
            choice(L.s(names[i]), L.s(more[i]), a.equals(prefs.area), new View.OnClickListener() {
                public void onClick(View v) {
                    prefs.area = a;
                    changed();
                }
            });
        }
        tick(L.s(R.string.set_handle), prefs.handle, new View.OnClickListener() {
            public void onClick(View v) {
                prefs.handle = !prefs.handle;
                changed();
            }
        });
        note(L.s(R.string.set_area_info), Ui.TEXT2);
        edge();
    }

    private void buildPullArea() {
        int[] names = {R.string.set_area_thin, R.string.set_area_normal, R.string.set_area_wide};
        for (int i = 0; i < SIZES.length; i++) {
            final int s = SIZES[i];
            choice(L.s(names[i]), L.s(R.string.set_area_px, "" + s, "" + Ui.dp(this, s)), prefs.areaDp == s, new View.OnClickListener() {
                public void onClick(View v) {
                    prefs.areaDp = s;
                    changed();
                }
            });
        }
        note(L.s(R.string.set_area_size_info), Ui.TEXT2);
        edge();
    }

    /** The little screen on the right, with the pull area along its top edge. */
    private void edge() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 300), Ui.dp(this, 112));
        lp.topMargin = Ui.dp(this, 22);
        info.addView(new Edge(), lp);
    }

    /** A screen's outline, and the pull area where it is set now (its height drawn at half its size, so a thin one shows). */
    private final class Edge extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Edge() {
            super(SettingsActivity.this);
        }

        @Override
        protected void onDraw(Canvas c) {
            float d = Ui.density(getContext());
            float w = getWidth(), h = getHeight(), s = 1.5f * d, round = 4 * d;
            r.set(s / 2, s / 2, w - s / 2, h - s / 2);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.SELECTED);
            c.drawRoundRect(r, round, round, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s);
            p.setColor(Ui.CONTROL_OFF);
            c.drawRoundRect(r, round, round, p);
            float third = (w - 2 * s) / 3, x0 = s, x1 = w - s;
            if ("left".equals(prefs.area)) {
                x1 = s + third;
            } else if ("center".equals(prefs.area)) {
                x0 = s + third;
                x1 = s + 2 * third;
            } else if ("right".equals(prefs.area)) {
                x0 = s + 2 * third;
            }
            float bar = Math.max(3 * d, prefs.areaDp * d * 0.5f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.ACCENT);
            c.drawRect(x0, s, x1, s + bar, p);
        }
    }

    // ------------------------------------------------------------------ the colours

    private void buildColours() {
        int[] names = {R.string.set_theme_auto, R.string.set_theme_day, R.string.set_theme_night};
        int[] more = {R.string.set_theme_auto_more, R.string.set_theme_day_more, R.string.set_theme_night_more};
        for (int i = 0; i < Prefs.THEMES.length; i++) {
            final String t = Prefs.THEMES[i];
            choice(L.s(names[i]), L.s(more[i]), t.equals(prefs.theme), new View.OnClickListener() {
                public void onClick(View v) {
                    prefs.theme = t;
                    changed();
                }
            });
        }
        // what Auto follows, as the car says it now
        note(L.s(Ui.carNight(getResources().getConfiguration()) ? R.string.set_car_night : R.string.set_car_day), Ui.TEXT2);
    }

    // ------------------------------------------------------------------ the status

    private void buildStatus() {
        tick(L.s(R.string.set_on), prefs.on, new View.OnClickListener() {
            public void onClick(View v) {
                prefs.on = !prefs.on;
                changed();
            }
        });
        LinearLayout r = row(false, null);
        statusDot = new View(this);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 16));
        // (its words line up with the rows' names above)
        dl.leftMargin = Ui.dp(this, 12);
        dl.rightMargin = Ui.dp(this, 30);
        r.addView(statusDot, dl);
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        status = Ui.text(this, "", 24, Ui.TEXT, false);
        status.setLineSpacing(0, 1.15f);
        w.addView(status);
        statusMore = Ui.text(this, "", 18, Ui.TEXT2, false);
        statusMore.setLineSpacing(0, 1.2f);
        statusMore.setPadding(0, Ui.dp(this, 6), 0, 0);
        w.addView(statusMore);
        r.addView(w, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        add(r);

        LinearLayout b = row(false, null);
        b.addView(Ui.button(this, L.s(R.string.set_try), new View.OnClickListener() {
            public void onClick(View v) {
                DrawerService.start(SettingsActivity.this, DrawerService.OPEN);
            }
        }));
        View gap = new View(this);
        b.addView(gap, new LinearLayout.LayoutParams(Ui.dp(this, 14), 1));
        b.addView(Ui.button(this, L.s(R.string.set_logs), new View.OnClickListener() {
            public void onClick(View v) {
                saveLogs();
            }
        }));
        add(b);
        note(L.s(R.string.set_status_info), Ui.TEXT2);
        showStatus();
    }

    private void showStatus() {
        if (status == null) return;
        String problem = DrawerService.problem();
        int dot;
        if (DrawerService.crashedOut()) {
            status.setText(L.s(R.string.st_crashed, "" + CrashGuard.MAX));
            dot = Ui.ERROR;
        } else if (problem != null) {
            status.setText(L.s(R.string.st_no_overlay, problem));
            dot = Ui.ERROR;
        } else if (prefs.on) {
            status.setText(L.s(R.string.st_running));
            dot = Ui.OK;
        } else {
            status.setText(L.s(R.string.st_off));
            dot = Ui.CONTROL_OFF;
        }
        statusDot.setBackground(Ui.round(dot, Ui.dp(this, 8)));
        StringBuilder sb = new StringBuilder();
        if (found != null) {
            sb.append(L.s(R.string.st_found, "" + found.nemesis, "" + found.hmgapi, "" + found.apps));
            if (!found.nemesisThere) sb.append('\n').append(L.s(R.string.st_no_nemesis));
            else if (!found.rootOk) sb.append('\n').append(L.s(R.string.st_no_root));
            if (!found.hmgapiThere) sb.append('\n').append(L.s(R.string.st_no_hmgapi));
        }
        statusMore.setText(sb.toString());
        statusMore.setVisibility(sb.length() > 0 ? View.VISIBLE : View.GONE);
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
        // (the colours may be another choice now)
        paint();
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
