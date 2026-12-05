package com.gen5w.drawer;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * The drawer's window content: a dimmed background over the whole screen and the drawer itself, a card
 * that comes out of the top edge (or up out of the bottom one). Its "pull" is how far the card is out of
 * its edge: 0 closed, height() open. While a pull from the edge is under way the finger belongs to the
 * pull area's window (DrawerService), which moves the card with dragTo() and lets go with release();
 * once open, this view takes touches itself: a tile opens its app, the gear opens the settings, a tap on
 * the background or a push back toward the edge closes it.
 */
final class Shade extends FrameLayout {
    interface Host {
        void open(Entry e);

        void settings();

        /** The card is all the way in again (the window can go). */
        void closed();

        /** The card is all the way out. */
        void opened();

        /** A finger is on the open drawer (it stays open while it is used). */
        void touched();
    }

    static final float CARD_MIN_DP = 560, CARD_MAX_DP = 1000;
    /** A push faster than this decides by its direction alone (dp per second). */
    private static final float FLING_DP = 500;
    private static final float SCRIM = 0.55f;

    private final Host host;
    private final View scrim;
    final LinearLayout card;
    private final FrameLayout top;
    private final LinearLayout row;
    private final TextView empty, title;
    private final GearView gear;
    private final View handle;
    private final GradientDrawable bg;
    private final int slop;
    private final float density;
    /** The card comes up out of the bottom edge (else down out of the top one). */
    private boolean bottom;
    private float pull;
    private ValueAnimator anim;
    private boolean dragging, down;
    private float downY, startPull;
    private VelocityTracker vt;

    Shade(Context c, Host host) {
        super(c);
        this.host = host;
        density = Ui.density(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        scrim = new View(c);
        scrim.setBackgroundColor(Color.BLACK);
        scrim.setAlpha(0f);
        addView(scrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        bg = new GradientDrawable();
        card.setBackground(bg);
        card.setClickable(true); // (a tap on the card between tiles does not close it)

        // the top line, kept low: "Shortcuts" small at the left, the gear's button at the right, no line under them
        top = new FrameLayout(c);
        title = Ui.line(c, L.s(R.string.drawer_title), 16, Ui.TEXT2, false);
        title.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        title.setPadding(Ui.dp(c, 8), 0, Ui.dp(c, 64), 0);
        top.addView(title, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        gear = new GearView(c, 22, Ui.BUTTON_TEXT);
        gear.setContentDescription(L.s(R.string.drawer_settings));
        gear.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                Shade.this.host.settings();
            }
        });
        top.addView(gear, new LayoutParams(Ui.dp(c, 52), Ui.dp(c, 36), Gravity.RIGHT | Gravity.CENTER_VERTICAL));

        row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        empty = Ui.text(c, L.s(R.string.drawer_empty), 18, Ui.TEXT2, false);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(Ui.dp(c, 16), Ui.dp(c, 26), Ui.dp(c, 16), Ui.dp(c, 30));

        // the handle, on the side away from the edge: shows the card can be pushed back
        handle = new View(c);
        handle.setAlpha(0.6f);

        arrange();
        addView(card, new LayoutParams(Ui.dp(c, CARD_MIN_DP), LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        paint();
        setPull(0);
    }

    /**
     * The card's parts in order for its edge: from the top edge the top line, the tiles, the handle below
     * them; from the bottom edge the handle on top. Rounded on the side away from the edge.
     */
    private void arrange() {
        Context c = getContext();
        card.removeAllViews();
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(Ui.dp(c, 56), Ui.dp(c, 5));
        hl.gravity = Gravity.CENTER_HORIZONTAL;
        if (bottom) {
            hl.bottomMargin = Ui.dp(c, 2);
            card.addView(handle, hl);
        }
        card.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 36)));
        card.addView(row, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        card.addView(empty, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        if (!bottom) {
            hl.topMargin = Ui.dp(c, 6);
            card.addView(handle, hl);
        }
        float r = Ui.dp(c, 12);
        bg.setCornerRadii(bottom ? new float[] {r, r, r, r, 0, 0, 0, 0} : new float[] {0, 0, 0, 0, r, r, r, r});
        if (bottom) card.setPadding(Ui.dp(c, 16), Ui.dp(c, 8), Ui.dp(c, 16), Ui.dp(c, 4));
        else card.setPadding(Ui.dp(c, 16), Ui.dp(c, 4), Ui.dp(c, 16), Ui.dp(c, 10));
    }

    /** The card's words in the language shown now (L). */
    void texts() {
        title.setText(L.s(R.string.drawer_title));
        gear.setContentDescription(L.s(R.string.drawer_settings));
        empty.setText(L.s(R.string.drawer_empty));
    }

    /** The card in the colors set now (Ui.palette); the tiles take them when fill() makes them again. */
    void paint() {
        Context c = getContext();
        bg.setColor(Ui.panel());
        bg.setStroke(Ui.hairline(c), Ui.PANEL_LINE);
        title.setTextColor(Ui.TEXT2);
        gear.paint(Ui.BUTTON_TEXT);
        empty.setTextColor(Ui.TEXT2);
        handle.setBackground(Ui.round(Ui.TEXT2, Ui.dp(c, 3)));
        card.invalidate();
    }

    boolean bottom() {
        return bottom;
    }

    /**
     * Puts the shortcuts in the card (icons: one per entry, same order) and lines it up with the pull area:
     * at its edge (isBottom: the bottom one), under or over its part of the edge (area).
     */
    void fill(List<Entry> entries, List<Drawable> icons, String area, boolean isBottom) {
        if (isBottom != bottom) {
            bottom = isBottom;
            arrange();
        }
        row.removeAllViews();
        Context c = getContext();
        for (int i = 0; i < entries.size(); i++) {
            final Entry e = entries.get(i);
            TileView t = new TileView(c, e, icons.get(i));
            t.setOnClickListener(new OnClickListener() {
                public void onClick(View v) {
                    host.open(e);
                }
            });
            row.addView(t, new LinearLayout.LayoutParams(Ui.dp(c, TileView.WIDTH_DP), LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        empty.setVisibility(entries.isEmpty() ? VISIBLE : GONE);
        row.setVisibility(entries.isEmpty() ? GONE : VISIBLE);
        float w = Math.max(CARD_MIN_DP, Math.min(CARD_MAX_DP, entries.size() * TileView.WIDTH_DP + 32));
        LayoutParams lp = (LayoutParams) card.getLayoutParams();
        lp.width = Ui.dp(c, w);
        lp.gravity = (bottom ? Gravity.BOTTOM : Gravity.TOP)
                | ("left".equals(area) ? Gravity.LEFT : "right".equals(area) ? Gravity.RIGHT : Gravity.CENTER_HORIZONTAL);
        int side = Ui.dp(c, 24);
        lp.leftMargin = "left".equals(area) ? side : 0;
        lp.rightMargin = "right".equals(area) ? side : 0;
        card.setLayoutParams(lp);
        setPull(pull);
    }

    /** The card's height, or a fair guess before it has been laid out. */
    float height() {
        int h = card.getHeight();
        return h > 0 ? h : 190 * density;
    }

    float pull() {
        return pull;
    }

    boolean isOpen() {
        return pull >= height() - 0.5f && anim == null;
    }

    private void setPull(float p) {
        float h = height();
        pull = Math.max(0, Math.min(h, p));
        card.setTranslationY(bottom ? h - pull : pull - h);
        scrim.setAlpha(SCRIM * pull / h);
    }

    // -------------------------------------------------------------- driven by the pull area's touches

    /** A pull from the edge: the finger is d px from the edge, into the screen. */
    void dragTo(float d) {
        stop();
        setPull(d);
    }

    /** The finger let go of a pull from the edge, moving at v px/s (into the screen positive). */
    void release(float v) {
        settle(decide(v));
    }

    /** Open or closed, from the speed out of the edge (v px/s) or else how far out it is. */
    private boolean decide(float v) {
        float fling = FLING_DP * density;
        if (v > fling) return true;
        if (v < -fling) return false;
        return pull > height() * 0.4f;
    }

    void openNow() {
        settle(true);
    }

    void closeNow() {
        settle(false);
    }

    /** Closes at once, without the animation (Home or the screen going off, the area moved to the other edge). */
    void snapClosed() {
        stop();
        setPull(0);
        host.closed();
    }

    private void stop() {
        if (anim != null) {
            ValueAnimator a = anim;
            anim = null;
            a.cancel();
        }
    }

    private void settle(final boolean open) {
        stop();
        float to = open ? height() : 0;
        float dist = Math.abs(to - pull);
        if (dist < 1) {
            setPull(to);
            if (open) host.opened();
            else host.closed();
            return;
        }
        final ValueAnimator a = ValueAnimator.ofFloat(pull, to);
        a.setDuration((long) Math.max(110, Math.min(260, 260 * dist / height())));
        a.setInterpolator(new DecelerateInterpolator(1.6f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator v) {
                if (anim == a) setPull((Float) v.getAnimatedValue());
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator x) {
                if (anim != a) return;
                anim = null;
                if (open) host.opened();
                else host.closed();
            }
        });
        anim = a;
        a.start();
    }

    // -------------------------------------------------------------- touches while open

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        host.touched();
        return super.dispatchTouchEvent(e);
    }

    private boolean onCard(MotionEvent e) {
        float y = e.getY(), t = card.getTranslationY();
        boolean inY = bottom ? y >= card.getTop() + t : y <= card.getBottom() + t;
        return inY && e.getX() >= card.getLeft() && e.getX() <= card.getRight();
    }

    /** How far the finger moved from where it went down, out of the edge (positive) or back toward it. */
    private float out(MotionEvent e) {
        float dy = e.getRawY() - downY;
        return bottom ? -dy : dy;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        // a push back toward the edge anywhere (also over a tile) moves the card; taps go on to the tiles
        switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
            begin(e);
            return !onCard(e);
        case MotionEvent.ACTION_MOVE:
            track(e);
            if (!dragging && out(e) < -slop) {
                stop();
                dragging = true;
                startPull = pull;
                downY = e.getRawY();
            }
            return dragging;
        default:
            return false;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
            begin(e);
            return true;
        case MotionEvent.ACTION_MOVE:
            track(e);
            if (!dragging && Math.abs(out(e)) > slop) {
                stop();
                dragging = true;
                startPull = pull;
                downY = e.getRawY();
            }
            if (dragging) setPull(startPull + out(e));
            return true;
        case MotionEvent.ACTION_UP:
            track(e);
            if (dragging) {
                vt.computeCurrentVelocity(1000);
                float v = vt.getYVelocity();
                settle(decide(bottom ? -v : v));
            } else if (down && !onCard(e)) {
                closeNow(); // a tap on the dimmed background
            }
            end();
            return true;
        case MotionEvent.ACTION_CANCEL:
            if (dragging) settle(pull > height() * 0.5f);
            end();
            return true;
        default:
            return true;
        }
    }

    private void begin(MotionEvent e) {
        down = true;
        dragging = false;
        downY = e.getRawY();
        if (vt != null) vt.recycle();
        vt = VelocityTracker.obtain();
        vt.addMovement(e);
    }

    private void track(MotionEvent e) {
        if (vt != null) vt.addMovement(e);
    }

    private void end() {
        down = false;
        dragging = false;
        if (vt != null) {
            vt.recycle();
            vt = null;
        }
    }
}
