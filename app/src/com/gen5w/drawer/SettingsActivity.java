package com.gen5w.drawer;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * The drawer's settings (what NEMESIS Manager and HMG-API open, and the drawer's gear), laid out like the
 * car's own settings: the title along the top, the pages on the left, the open page on the right. Full
 * screen, with its own back button. The pages:
 *
 * - Shortcuts: two columns, what can be added on the left and what is in the drawer on the right. An
 *   arrow (or a tap on the row) adds one, another takes it out, up and down set the order; a row can also
 *   be held and dragged across or up and down.
 * - Pull Area: the top or the bottom edge, and which part of it.
 * - Auto Close: how long an open drawer nobody touches stays open.
 * - Colors: day, night, or as the car's display.
 * - Status: whether the drawer is on and working, what it found, and the logs.
 *
 * Every change is saved at once and the drawer follows it.
 */
public final class SettingsActivity extends Activity {
    private static final int SHORTCUTS = 0, PULL_AREA = 1, AUTO_CLOSE = 2, COLORS = 3, STATUS = 4;
    private static final int[] PAGES = {R.string.drawer_title, R.string.set_area, R.string.set_close, R.string.set_theme, R.string.set_status};
    private static final String PAGE = "page";

    private Prefs prefs = new Prefs();
    private Catalog.Result found;
    private LinearLayout rail;
    /** The open page, right of the page names. */
    private FrameLayout content;
    /** On the status page: its dot and its words (null on the other pages). */
    private View statusDot;
    private TextView status, statusMore;
    /** On the shortcuts page: Refresh, and the right column with its rows (for a drop between them). */
    private TextView refreshButton;
    private Rows inList;
    private final List<View> inRows = new ArrayList<View>();
    /** The row being dragged (shown faint until the drag ends). */
    private View dragged;
    private int page = SHORTCUTS;
    private boolean busy;
    /** The settings have been read (the screen can be filled). */
    private boolean ready;
    /** The colors the screen is in (true: night), or null before it is made. */
    private Boolean painted;
    /** The language the screen's words are in (L.code()). */
    private String worded;
    /** The whole screen, and the language list over it while it is open (picking; pickingFirst: asked at the first open). */
    private FrameLayout screen;
    private View picker;
    private boolean picking, pickingFirst;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // full screen (the manifest's theme too): it has its own back button, and the room is better used
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        Store.init(this);
        L.init(this);
        if (b != null) page = Math.max(0, Math.min(PAGES.length - 1, b.getInt(PAGE, SHORTCUTS)));
        // in the car's day or night colors until the settings are read
        paint();
        Bg.run(new Runnable() {
            public void run() {
                final Prefs p = Store.load();
                final Catalog.Result r = Catalog.cached();
                Bg.main(new Runnable() {
                    public void run() {
                        prefs = p;
                        found = r;
                        prefs.rename(r.moved);
                        ready = true;
                        L.use(SettingsActivity.this, prefs.lang);
                        paint();
                        if (!L.code().equals(worded)) frame();
                        build();
                        refresh();
                        // the first time the settings open after an install: which language
                        if (!prefs.langAsked) showPicker(true);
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
        // (until the settings are read, the choice L has is the one to keep)
        if (ready) L.use(this, prefs.lang);
        else L.again(this);
        painted = null;
        paint();
        if (ready) build();
    }

    /** Makes the screen's frame again when the colors it should be in (the choice, the car's display) are not the ones it has. */
    private void paint() {
        boolean night = Ui.nightFor(this, prefs.theme);
        Ui.palette(night);
        if (painted != null && painted == night) return;
        painted = night;
        frame();
    }

    private void frame() {
        worded = L.code();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int hair = Ui.hairline(this);

        // along the top: back on the left, the title in the middle, the language on the right
        FrameLayout top = new FrameLayout(this);
        Glyph back = new Glyph(this, Glyph.BACK, new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        back.setContentDescription(L.s(R.string.set_back));
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 48), Gravity.LEFT | Gravity.CENTER_VERTICAL);
        bl.leftMargin = Ui.dp(this, 16);
        top.addView(back, bl);
        TextView title = Ui.line(this, L.s(R.string.set_title, Version.NAME), 24, Ui.TITLE, false);
        title.setGravity(Gravity.CENTER);
        // (clear of the back button and the language)
        title.setPadding(Ui.dp(this, 210), 0, Ui.dp(this, 210), 0);
        top.addView(title, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        // the language shown, in its own name, with an arrow: opens the list of languages
        TextView lang = Ui.button(this, L.name(L.code()), new View.OnClickListener() {
            public void onClick(View v) {
                if (ready && !picking) showPicker(false);
            }
        });
        lang.setTextSize(18);
        lang.setMinHeight(Ui.dp(this, 48));
        lang.setMaxWidth(Ui.dp(this, 190));
        lang.setContentDescription(L.s(R.string.set_language) + " · " + L.name(L.code()));
        Ui.DownArrow arrow = new Ui.DownArrow(Ui.BUTTON_TEXT);
        arrow.setBounds(0, 0, Ui.dp(this, 12), Ui.dp(this, 12));
        lang.setCompoundDrawables(null, null, arrow, null);
        lang.setCompoundDrawablePadding(Ui.dp(this, 10));
        FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        ll.rightMargin = Ui.dp(this, 16);
        top.addView(lang, ll);
        root.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 60)));
        root.addView(Ui.divider(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, hair));

        // below: the pages | the open page
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.HORIZONTAL);
        ScrollView railScroll = new ScrollView(this);
        rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        railScroll.addView(rail);
        body.addView(railScroll, new LinearLayout.LayoutParams(Ui.dp(this, 245), LinearLayout.LayoutParams.MATCH_PARENT));
        body.addView(Ui.divider(this), new LinearLayout.LayoutParams(hair, LinearLayout.LayoutParams.MATCH_PARENT));
        content = new FrameLayout(this);
        body.addView(content, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        root.addView(body, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        // the screen, with room over it for the language list
        screen = new FrameLayout(this);
        screen.addView(root, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(screen);
        forget();
        picker = null;
        if (picking) showPicker(pickingFirst);
    }

    /** The views of the page that was open are gone. */
    private void forget() {
        statusDot = null;
        status = statusMore = null;
        refreshButton = null;
        inList = null;
        inRows.clear();
        dragged = null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        DrawerService.start(this, null);
    }

    // ------------------------------------------------------------------ the screen

    private void build() {
        buildRail();
        content.removeAllViews();
        forget();
        switch (page) {
        case PULL_AREA:
            buildPullArea();
            break;
        case AUTO_CLOSE:
            buildAutoClose();
            break;
        case COLORS:
            buildColors();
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
                }
            });
            rail.addView(t, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
    }

    // ------------------------------------------------------------------ the page's parts

    /** The open page's columns go in this, side by side. */
    private LinearLayout columns() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(h, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        return h;
    }

    private void line(LinearLayout cols) {
        cols.addView(Ui.divider(this), new LinearLayout.LayoutParams(Ui.hairline(this), LinearLayout.LayoutParams.MATCH_PARENT));
    }

    /** A column: a header that stays put (or none) over a list that scrolls. Returns the list (its parent is the ScrollView). */
    private Rows column(LinearLayout cols, LinearLayout.LayoutParams lp, View header) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        if (header != null) {
            col.addView(header, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            col.addView(Ui.divider(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.hairline(this)));
        }
        ScrollView s = new ScrollView(this);
        Rows list = new Rows();
        s.addView(list);
        col.addView(s, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        cols.addView(col, lp);
        return list;
    }

    private LinearLayout.LayoutParams half() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1);
    }

    /** The column of a few words on the right of a list page. */
    private LinearLayout info(LinearLayout cols) {
        LinearLayout info = column(cols, new LinearLayout.LayoutParams(Ui.dp(this, 425), LinearLayout.LayoutParams.MATCH_PARENT), null);
        info.setPadding(Ui.dp(this, 32), Ui.dp(this, 28), Ui.dp(this, 32), Ui.dp(this, 28));
        return info;
    }

    /** A column's header: its name, a line under it (or none), and room on the right for a button or a count. */
    private LinearLayout header(String name, String more) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        h.setMinimumHeight(Ui.dp(this, 64));
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(Ui.line(this, name, 20, Ui.TITLE, false));
        if (more != null) {
            TextView m = Ui.line(this, more, 16, Ui.TEXT2, false);
            m.setPadding(0, Ui.dp(this, 4), 0, 0);
            w.addView(m);
        }
        h.addView(w, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return h;
    }

    /** One row of a list: 72 dp high at least, tinted when it is the chosen one. */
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

    /** Puts a row in a list, with a line under it. */
    private void add(LinearLayout list, View row) {
        list.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        list.addView(Ui.divider(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.hairline(this)));
    }

    /** A row's tick box or radio ring, at its start. */
    private void mark(LinearLayout row, int kind, boolean on, boolean can) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40));
        lp.rightMargin = Ui.dp(this, 18);
        row.addView(new Mark(this, kind, on, can), lp);
    }

    /** A row's words, taking the rest of it: its name, and a second line under it (or none); smaller in a half-width column. */
    private void words(LinearLayout row, String name, String more, boolean small) {
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(Ui.line(this, name, small ? 22 : 24, Ui.TEXT, false));
        if (more != null) {
            TextView s = Ui.text(this, more, small ? 16 : 18, Ui.TEXT2, false);
            s.setMaxLines(2);
            s.setEllipsize(TextUtils.TruncateAt.END);
            s.setPadding(0, Ui.dp(this, 5), 0, 0);
            w.addView(s);
        }
        row.addView(w, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    }

    /** A row of a radio list. */
    private void choice(LinearLayout list, String name, String more, boolean on, View.OnClickListener l) {
        LinearLayout r = row(on, l);
        mark(r, Mark.RADIO, on, true);
        words(r, name, more, false);
        add(list, r);
    }

    /** A row with a tick box. */
    private void tick(LinearLayout list, String name, boolean on, View.OnClickListener l) {
        LinearLayout r = row(false, l);
        mark(r, Mark.BOX, on, true);
        words(r, name, null, false);
        add(list, r);
    }

    /** A few words in the info column. */
    private TextView note(LinearLayout info, String s, int color) {
        TextView t = Ui.text(this, s, 18, color, false);
        t.setLineSpacing(0, 1.25f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (info.getChildCount() > 0) lp.topMargin = Ui.dp(this, 16);
        info.addView(t, lp);
        return t;
    }

    /** A few words in a list, where its rows would be (an empty list, a column's note). */
    private void say(LinearLayout list, String s, int color) {
        TextView t = Ui.text(this, s, 18, color, false);
        t.setLineSpacing(0, 1.25f);
        t.setPadding(Ui.dp(this, 24), Ui.dp(this, 18), Ui.dp(this, 24), Ui.dp(this, 18));
        list.addView(t, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private View glyph(int kind, int description, boolean can, View.OnClickListener l) {
        Glyph b = new Glyph(this, kind, l);
        b.setEnabled(can);
        b.setAlpha(can ? 1f : 0.35f);
        b.setContentDescription(L.s(description));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 52));
        lp.leftMargin = Ui.dp(this, 8);
        b.setLayoutParams(lp);
        return b;
    }

    // ------------------------------------------------------------------ the shortcuts

    private void buildShortcuts() {
        List<Entry> all = found == null ? new ArrayList<Entry>() : found.all;
        boolean full = prefs.shortcuts.size() >= Prefs.MAX;
        LinearLayout cols = columns();

        // left: what can be added, with Refresh
        LinearLayout lh = header(L.s(R.string.set_available), null);
        refreshButton = Ui.button(this, L.s(R.string.set_refresh), new View.OnClickListener() {
            public void onClick(View v) {
                refresh();
            }
        });
        refreshButton.setTextSize(18);
        refreshButton.setMinHeight(Ui.dp(this, 48));
        showBusy();
        lh.addView(refreshButton, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 48)));
        LinearLayout out = column(cols, half(), lh);
        line(cols);

        // right: what is in the drawer, in its order
        LinearLayout rh = header(L.s(R.string.set_in_drawer), L.s(R.string.set_drag_hint));
        TextView count = Ui.line(this, L.s(R.string.set_count, "" + prefs.shortcuts.size(), "" + Prefs.MAX), 20, full ? Ui.WARN : Ui.TEXT2, false);
        count.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        rh.addView(count);
        inList = column(cols, half(), rh);

        int avail = 0;
        for (Entry e : all) {
            if (prefs.shortcuts.contains(e.key) || !e.openable()) continue;
            if (avail == 0 && full) say(out, L.s(R.string.set_full), Ui.WARN);
            add(out, available(e, full));
            avail++;
        }
        if (avail == 0) say(out, L.s(all.isEmpty() ? R.string.set_none_found : R.string.set_all_in), Ui.TEXT2);

        for (int i = 0; i < prefs.shortcuts.size(); i++) {
            String k = prefs.shortcuts.get(i);
            Entry e = find(all, k);
            // one that is gone still takes a place in the drawer's 6 until it is taken out
            View r = chosen(e != null ? e : Entry.missing(k), e == null, i);
            add(inList, r);
            inRows.add(r);
        }
        if (prefs.shortcuts.isEmpty()) say(inList, L.s(R.string.set_drawer_none), Ui.TEXT2);

        ((View) out.getParent()).setOnDragListener(new OutDrop());
        ((View) inList.getParent()).setOnDragListener(new InDrop());
    }

    private static Entry find(List<Entry> all, String key) {
        for (Entry e : all) if (e.key.equals(key)) return e;
        return null;
    }

    /**
     * What a row's second line says it is: "NEMESIS package 1.2", "HMG-API mod", "App", "Car screen" (and which,
     * "Car screen · UIClimate", when its name repeats); HMG-API's own app is "HMG-API".
     */
    private String source(Entry e) {
        if (HmgApi.APP_KEY.equals(e.key)) return L.s(R.string.set_src_hmgapi_app);
        if (e.source == Entry.CAR) {
            String car = L.s(R.string.set_src_car);
            return e.version.length() > 0 ? L.s(R.string.set_src_which, car, e.version) : car;
        }
        String src = L.s(e.source == Entry.NEMESIS ? R.string.set_src_nemesis : e.source == Entry.HMGAPI ? R.string.set_src_hmgapi
                : R.string.set_src_app);
        return e.version.length() > 0 ? L.s(R.string.set_src_version, src, e.version) : src;
    }

    /** A shortcut's picture, at the start of its row. */
    private void icon(LinearLayout r, Entry e) {
        ImageView iv = new ImageView(this);
        int s = Ui.dp(this, 40);
        iv.setImageDrawable(Icons.of(this, e, s));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(s, s);
        il.rightMargin = Ui.dp(this, 14);
        r.addView(iv, il);
    }

    /** A row on the left: a tap on it or its arrow puts it in the drawer, while there is room. */
    private View available(final Entry e, boolean full) {
        View.OnClickListener in = new View.OnClickListener() {
            public void onClick(View v) {
                if (prefs.add(e.key)) changed();
            }
        };
        LinearLayout r = row(false, full ? null : in);
        r.setPadding(Ui.dp(this, 20), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        r.setMinimumHeight(Ui.dp(this, 64));
        icon(r, e);
        words(r, e.name, source(e), true);
        r.addView(glyph(Glyph.RIGHT, R.string.set_add, !full, in));
        if (!full) draggable(r, e.key);
        return r;
    }

    /** A row on the right: its arrows take it out or move it; gone: it is not installed now. */
    private View chosen(final Entry e, boolean gone, int at) {
        LinearLayout r = row(false, null);
        r.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        r.setMinimumHeight(Ui.dp(this, 64));
        View out = glyph(Glyph.LEFT, R.string.set_remove, true, new View.OnClickListener() {
            public void onClick(View v) {
                prefs.remove(e.key);
                changed();
            }
        });
        LinearLayout.LayoutParams ol = (LinearLayout.LayoutParams) out.getLayoutParams();
        ol.leftMargin = 0;
        ol.rightMargin = Ui.dp(this, 12);
        r.addView(out);
        icon(r, e);
        words(r, e.name, gone ? L.s(R.string.set_missing) : source(e), true);
        r.addView(arrow(e, -1, at > 0));
        r.addView(arrow(e, +1, at < prefs.shortcuts.size() - 1));
        draggable(r, e.key);
        return r;
    }

    private View arrow(final Entry e, final int by, boolean can) {
        return glyph(by < 0 ? Glyph.UP : Glyph.DOWN, by < 0 ? R.string.set_up : R.string.set_down, can, new View.OnClickListener() {
            public void onClick(View v) {
                if (prefs.move(e.key, by)) changed();
            }
        });
    }

    // ------------------------------------------------------------------ dragging a shortcut

    /** A row that is held can be dragged: to the other column, or up and down in the drawer's. */
    private void draggable(View row, final String key) {
        row.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View v) {
                try {
                    if (!v.startDrag(ClipData.newPlainText("shortcut", key), new View.DragShadowBuilder(v), key, 0)) return false;
                } catch (Throwable t) {
                    DLog.e("drag", t);
                    return false;
                }
                dragged = v;
                v.setAlpha(0.4f);
                return true;
            }
        });
    }

    /** Scrolls a column when a drag is near its top or bottom. */
    private void edgeScroll(View column, float y) {
        int zone = Ui.dp(this, 56), step = Ui.dp(this, 14);
        if (y < zone) column.scrollBy(0, -step);
        else if (y > column.getHeight() - zone) column.scrollBy(0, step);
    }

    /** The drag is over: the row looks as it did, the mark goes. */
    private void dragOver() {
        if (dragged != null) dragged.setAlpha(1f);
        dragged = null;
        if (inList != null) inList.mark(-1);
    }

    /** A drop changes the settings once the drag's events are done with the views (they are made again). */
    private void later(final String key, final int at) {
        Bg.main(new Runnable() {
            public void run() {
                if (isFinishing()) return;
                boolean done = at < 0 ? prefs.shortcuts.remove(key) : prefs.place(key, at);
                if (done) changed();
            }
        });
    }

    /** The left column takes a shortcut dragged out of the drawer. */
    private final class OutDrop implements View.OnDragListener {
        public boolean onDrag(View v, DragEvent e) {
            Object key = e.getLocalState();
            switch (e.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                return key instanceof String && prefs.shortcuts.contains(key);
            case DragEvent.ACTION_DRAG_ENTERED:
                v.setBackgroundColor(Ui.SELECTED);
                return true;
            case DragEvent.ACTION_DRAG_LOCATION:
                edgeScroll(v, e.getY());
                return true;
            case DragEvent.ACTION_DROP:
                v.setBackgroundColor(Color.TRANSPARENT);
                later((String) key, -1);
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
            case DragEvent.ACTION_DRAG_ENDED:
                v.setBackgroundColor(Color.TRANSPARENT);
                if (e.getAction() == DragEvent.ACTION_DRAG_ENDED) dragOver();
                return true;
            default:
                return true;
            }
        }
    }

    /** The right column takes a shortcut dropped between its rows (a new one while there is room). */
    private final class InDrop implements View.OnDragListener {
        public boolean onDrag(View v, DragEvent e) {
            Object key = e.getLocalState();
            if (!(key instanceof String)) return false;
            boolean can = prefs.shortcuts.contains(key) || prefs.shortcuts.size() < Prefs.MAX;
            switch (e.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                // (also when it cannot go in: the drag's end still comes here)
                return true;
            case DragEvent.ACTION_DRAG_LOCATION:
                if (can) mark(at(v, e.getY()));
                edgeScroll(v, e.getY());
                return true;
            case DragEvent.ACTION_DROP:
                if (inList != null) inList.mark(-1);
                if (!can) return false;
                later((String) key, at(v, e.getY()));
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
                if (inList != null) inList.mark(-1);
                return true;
            case DragEvent.ACTION_DRAG_ENDED:
                dragOver();
                return true;
            default:
                return true;
            }
        }

        /** The place between the rows nearest the finger (y in the column). */
        private int at(View column, float y) {
            float in = y + column.getScrollY();
            for (int i = 0; i < inRows.size(); i++) {
                View r = inRows.get(i);
                if (in < r.getTop() + r.getHeight() / 2f) return i;
            }
            return inRows.size();
        }

        /** A line where the shortcut would go. */
        private void mark(int at) {
            if (inList == null) return;
            if (inRows.isEmpty()) inList.mark(Ui.dp(SettingsActivity.this, 4));
            else if (at < inRows.size()) inList.mark(inRows.get(at).getTop());
            else inList.mark(inRows.get(inRows.size() - 1).getBottom());
        }
    }

    /** A column's list, which can show a line where a dragged shortcut would go (y, or -1 for none). */
    private final class Rows extends LinearLayout {
        private final Paint p = new Paint();
        private int markY = -1;

        Rows() {
            super(SettingsActivity.this);
            setOrientation(VERTICAL);
        }

        void mark(int y) {
            if (y == markY) return;
            markY = y;
            invalidate();
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            if (markY < 0) return;
            float d = Ui.density(getContext());
            p.setColor(Ui.ACCENT);
            c.drawRect(12 * d, Math.max(0, markY - 2 * d), getWidth() - 12 * d, markY + 2 * d, p);
        }
    }

    // ------------------------------------------------------------------ the pull area

    private void buildPullArea() {
        LinearLayout cols = columns();
        LinearLayout left = column(cols, half(), header(L.s(R.string.set_edge), null));
        line(cols);
        LinearLayout right = column(cols, half(), header(L.s(R.string.set_part), null));

        int[] edges = {R.string.set_edge_top, R.string.set_edge_bottom};
        int[] edgesMore = {R.string.set_edge_top_more, R.string.set_edge_bottom_more};
        for (int i = 0; i < Prefs.EDGES.length; i++) {
            final String edge = Prefs.EDGES[i];
            choice(left, L.s(edges[i]), L.s(edgesMore[i]), edge.equals(prefs.edge), new View.OnClickListener() {
                public void onClick(View v) {
                    prefs.edge = edge;
                    changed();
                }
            });
        }
        tick(left, L.s(R.string.set_handle), prefs.handle, new View.OnClickListener() {
            public void onClick(View v) {
                prefs.handle = !prefs.handle;
                changed();
            }
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(this, 300), Ui.dp(this, 112));
        sl.setMargins(Ui.dp(this, 24), Ui.dp(this, 22), Ui.dp(this, 24), Ui.dp(this, 22));
        left.addView(new Screen(), sl);

        int[] names = {R.string.set_area_left, R.string.set_area_center, R.string.set_area_right, R.string.set_area_full};
        int[] more = {R.string.set_area_left_more, R.string.set_area_center_more, R.string.set_area_right_more, R.string.set_area_full_more};
        for (int i = 0; i < Prefs.AREAS.length; i++) {
            final String a = Prefs.AREAS[i];
            choice(right, L.s(names[i]), L.s(more[i]), a.equals(prefs.area), new View.OnClickListener() {
                public void onClick(View v) {
                    prefs.area = a;
                    changed();
                }
            });
        }
        say(right, L.s(R.string.set_area_info), Ui.TEXT2);
        buttonNote(right);
    }

    /**
     * Under the pull area's choices, when the drawer is an HMG-API mod: the button HMG-API holds for it
     * (its mod setting, in HMG-API's app), as HMG-API last applied it. state.json is read off the main thread.
     */
    private void buttonNote(final LinearLayout list) {
        Bg.run(new Runnable() {
            public void run() {
                String st = Store.read(new java.io.File(HmgApi.STATE), 1024 * 1024);
                final String set = HmgApi.buttonSetting(st, Catalog.SELF_HMGAPI), bound = HmgApi.buttonBound(st, Catalog.SELF_HMGAPI);
                Bg.main(new Runnable() {
                    public void run() {
                        if (set == null || page != PULL_AREA || isFinishing()) return;
                        String s = bound != null ? L.s(R.string.set_button_on, keyName(bound))
                                : set.length() == 0 || set.equals("off") ? L.s(R.string.set_button_off) : L.s(R.string.set_button_taken, keyName(set));
                        say(list, s, Ui.TEXT2);
                    }
                });
            }
        });
    }

    /** An HMG-API button name ("custom") in words. */
    private static String keyName(String key) {
        if (key.equals("custom")) return L.s(R.string.set_key_custom);
        if (key.equals("wheel_custom")) return L.s(R.string.set_key_wheel_custom);
        return key;
    }

    /** A screen's outline, and the pull area where it is set now (along the top or bottom edge, drawn at half its height). */
    private final class Screen extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Screen() {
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
            float bar = Prefs.AREA_DP * d * 0.5f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.ACCENT);
            if (prefs.bottom()) c.drawRect(x0, h - s - bar, x1, h - s, p);
            else c.drawRect(x0, s, x1, s + bar, p);
        }
    }

    // ------------------------------------------------------------------ auto close

    private void buildAutoClose() {
        LinearLayout cols = columns();
        LinearLayout list = column(cols, half(), header(L.s(R.string.set_close_after), null));
        line(cols);
        LinearLayout info = info(cols);
        for (final int s : Prefs.CLOSES) {
            String name = s == 0 ? L.s(R.string.set_close_never) : L.s(R.string.set_close_secs, "" + s);
            String more = s == 0 ? L.s(R.string.set_close_never_more) : s == Prefs.CLOSE_DEFAULT ? L.s(R.string.set_close_default) : null;
            choice(list, name, more, prefs.close == s, new View.OnClickListener() {
                public void onClick(View v) {
                    prefs.close = s;
                    changed();
                }
            });
        }
        note(info, L.s(R.string.set_close_info), Ui.TEXT2);
    }

    // ------------------------------------------------------------------ the colors

    private void buildColors() {
        LinearLayout cols = columns();
        LinearLayout list = column(cols, half(), null);
        line(cols);
        LinearLayout info = info(cols);
        int[] names = {R.string.set_theme_auto, R.string.set_theme_day, R.string.set_theme_night};
        int[] more = {R.string.set_theme_auto_more, R.string.set_theme_day_more, R.string.set_theme_night_more};
        for (int i = 0; i < Prefs.THEMES.length; i++) {
            final String t = Prefs.THEMES[i];
            choice(list, L.s(names[i]), L.s(more[i]), t.equals(prefs.theme), new View.OnClickListener() {
                public void onClick(View v) {
                    prefs.theme = t;
                    changed();
                }
            });
        }
        // what Auto follows, as the car says it now
        note(info, L.s(Ui.carNight(getResources().getConfiguration()) ? R.string.set_car_night : R.string.set_car_day), Ui.TEXT2);
    }

    // ------------------------------------------------------------------ the status

    private void buildStatus() {
        LinearLayout cols = columns();
        LinearLayout list = column(cols, half(), null);
        line(cols);
        LinearLayout info = info(cols);
        tick(list, L.s(R.string.set_on), prefs.on, new View.OnClickListener() {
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
        add(list, r);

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
        add(list, b);
        note(info, L.s(R.string.set_status_info), Ui.TEXT2);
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
            // HMG-API 2.0.0 or later stands alone: NEMESIS is not looked for, nor missed
            if (found.standalone) {
                sb.append(L.s(R.string.st_found_alone, "" + found.hmgapi, "" + found.apps, "" + found.car));
            } else {
                sb.append(L.s(R.string.st_found, "" + found.nemesis, "" + found.hmgapi, "" + found.apps, "" + found.car));
                if (!found.nemesisThere) sb.append('\n').append(L.s(R.string.st_no_nemesis));
                else if (!found.rootOk) sb.append('\n').append(L.s(R.string.st_no_root));
            }
            if (!found.hmgapiThere) sb.append('\n').append(L.s(R.string.st_no_hmgapi));
        }
        // NEMESIS 1.17.3 and later have a drawer of their own: one drawer at a time, and this NEMESIS package
        // is not for them
        String manager = Catalog.version(getPackageManager(), Nemesis.MANAGER_PKG);
        if (Nemesis.ownDrawer(manager)) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(L.s(Store.nemesisPackage() ? R.string.st_nemesis_drawer_pkg : R.string.st_nemesis_drawer, manager));
        }
        statusMore.setText(sb.toString());
        statusMore.setVisibility(sb.length() > 0 ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------ the language

    /**
     * The list of languages, over the screen, each in its own name. first: asked the first time the settings
     * open, with the language shown now marked (the head unit's when the drawer has it, else English); from
     * the language button: Automatic (the head unit's) first, and the choice marked.
     */
    private void showPicker(boolean first) {
        if (picker != null) screen.removeView(picker);
        picking = true;
        pickingFirst = first;
        FrameLayout dim = new FrameLayout(this);
        dim.setBackgroundColor(0x99000000);
        // a tap beside the list closes it
        dim.setClickable(true);
        dim.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                dismissPicker();
            }
        });
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.outlined(Ui.PANEL, Ui.PANEL_LINE, Ui.hairline(this), Ui.dp(this, 12)));
        card.setPadding(0, 0, 0, Ui.dp(this, 10));
        // (a tap on the card is not one beside it)
        card.setClickable(true);
        // the title in every language: whoever opens it can read it
        TextView t = Ui.line(this, L.s(R.string.set_language_title), 22, Ui.TITLE, false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(this, 28), 0, Ui.dp(this, 28), 0);
        card.addView(t, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 64)));
        card.addView(Ui.divider(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.hairline(this)));
        ScrollView s = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        s.addView(list);
        card.addView(s, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        if (!first) {
            String sys = L.system();
            language(list, "", L.s(R.string.set_language_auto, L.name(sys != null ? sys : "en")), prefs.lang.length() == 0);
        }
        for (int i = 0; i < Prefs.LANGS.length; i++) {
            String k = Prefs.LANGS[i];
            language(list, k, L.NAMES[i], k.equals(first ? L.code() : prefs.lang));
        }
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(Ui.dp(this, 560), FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        cl.topMargin = cl.bottomMargin = Ui.dp(this, 24);
        dim.addView(card, cl);
        screen.addView(dim, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        picker = dim;
    }

    /** One language in the list (k: one of Prefs.LANGS, or "" for the head unit's); a tap chooses it. */
    private void language(LinearLayout list, final String k, String name, boolean on) {
        if (list.getChildCount() > 0) list.addView(Ui.divider(this), new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.hairline(this)));
        LinearLayout r = row(on, new View.OnClickListener() {
            public void onClick(View v) {
                chooseLanguage(k);
            }
        });
        r.setMinimumHeight(Ui.dp(this, 60));
        mark(r, Mark.RADIO, on, true);
        words(r, name, null, false);
        list.addView(r, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private void hidePicker() {
        picking = pickingFirst = false;
        if (picker != null) screen.removeView(picker);
        picker = null;
    }

    /** Closed without a choice: at the first open, the language shown stays (and is not asked again). */
    private void dismissPicker() {
        boolean first = pickingFirst;
        hidePicker();
        if (first) {
            prefs.langAsked = true;
            changed();
        }
    }

    /** k: one of Prefs.LANGS, or "" for the head unit's. The screen is made again in it; the drawer follows. */
    private void chooseLanguage(String k) {
        hidePicker();
        prefs.lang = k;
        prefs.langAsked = true;
        L.use(this, k);
        if (!L.code().equals(worded)) frame();
        changed();
    }

    @Override
    public void onBackPressed() {
        if (picking) dismissPicker();
        else super.onBackPressed();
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
        // (the colors may be another choice now)
        paint();
        build();
    }

    /** Refresh looks pressed down while the list is being read again. */
    private void showBusy() {
        if (refreshButton == null) return;
        refreshButton.setEnabled(!busy);
        refreshButton.setAlpha(busy ? 0.5f : 1f);
    }

    private void refresh() {
        if (busy) return;
        busy = true;
        showBusy();
        Bg.run(new Runnable() {
            public void run() {
                final Catalog.Result r = Catalog.load(getApplicationContext());
                Bg.main(new Runnable() {
                    public void run() {
                        busy = false;
                        found = r;
                        // (Catalog.load moved the saved ones too)
                        prefs.rename(r.moved);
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
