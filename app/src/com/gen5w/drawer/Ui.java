package com.gen5w.drawer;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/**
 * The look of the car's own screens on Android 4.4: near-black or light grey backgrounds, thin lines between
 * rows, square tick boxes, radio lists and dark rounded buttons, in colours close to the car's Black (night)
 * and White (day) themes. Where the light theme's own greys and blues are too faint to read, these are a
 * little darker: every text colour keeps a contrast of at least 4.5:1 on the backgrounds it is used on, and
 * every control 3:1. palette() picks night or day before views are made, and whoever made views makes or
 * repaints them after a change.
 */
final class Ui {
    /** The screen, its title, a row's text and its second line, and the page names on the left. */
    static int BG, TITLE, TEXT, TEXT2, RAIL;
    /** Ticks and radio dots, and accent-coloured text (the open page's name), and a tick on ACCENT. */
    static int ACCENT, ACCENT_TEXT, ON_ACCENT;
    /** The lines between rows, a chosen row, a row being pressed, an unticked box or empty radio ring. */
    static int DIVIDER, SELECTED, PRESSED, CONTROL_OFF;
    /** The rounded buttons. */
    static int BUTTON, BUTTON_PRESSED, BUTTON_LINE, BUTTON_TEXT;
    /** The drawer's card and its edge. */
    static int PANEL, PANEL_LINE;
    /** The card lets a little of the screen show through (94%; the dimmed screen behind it keeps the text clear). */
    static final int PANEL_ALPHA = 240;
    static int OK, WARN, ERROR;
    /** Which colours are set now. */
    static boolean night;

    static {
        palette(true);
    }

    private Ui() {}

    static void palette(boolean isNight) {
        night = isNight;
        if (isNight) {
            BG = Color.rgb(2, 6, 10);
            TITLE = Color.WHITE;
            TEXT = Color.WHITE;
            TEXT2 = Color.rgb(163, 166, 169);
            RAIL = Color.rgb(163, 166, 169);
            ACCENT = Color.rgb(42, 214, 253);
            ACCENT_TEXT = Color.rgb(42, 214, 253);
            ON_ACCENT = Color.rgb(0, 20, 28);
            DIVIDER = Color.rgb(22, 29, 34);
            SELECTED = Color.rgb(12, 22, 34);
            PRESSED = Color.rgb(20, 34, 46);
            CONTROL_OFF = Color.rgb(106, 112, 119);
            BUTTON = Color.rgb(26, 34, 41);
            BUTTON_PRESSED = Color.rgb(42, 55, 67);
            BUTTON_LINE = Color.rgb(42, 52, 61);
            BUTTON_TEXT = Color.WHITE;
            PANEL = Color.rgb(12, 22, 34);
            PANEL_LINE = Color.rgb(36, 49, 59);
            OK = Color.rgb(108, 214, 140);
            WARN = Color.rgb(255, 203, 107);
            ERROR = Color.rgb(255, 138, 128);
        } else {
            BG = Color.rgb(240, 240, 240);
            TITLE = Color.rgb(70, 91, 85);
            TEXT = Color.rgb(46, 63, 61);
            TEXT2 = Color.rgb(80, 99, 95);
            RAIL = Color.rgb(80, 99, 95);
            ACCENT = Color.rgb(8, 130, 180);
            ACCENT_TEXT = Color.rgb(0, 100, 152);
            ON_ACCENT = Color.WHITE;
            DIVIDER = Color.rgb(217, 221, 220);
            SELECTED = Color.rgb(224, 236, 236);
            PRESSED = Color.rgb(214, 229, 229);
            CONTROL_OFF = Color.rgb(113, 123, 120);
            BUTTON = Color.rgb(228, 231, 230);
            BUTTON_PRESSED = Color.rgb(211, 217, 215);
            BUTTON_LINE = Color.rgb(201, 207, 205);
            BUTTON_TEXT = Color.rgb(46, 63, 61);
            PANEL = Color.rgb(250, 250, 250);
            PANEL_LINE = Color.rgb(201, 207, 205);
            OK = Color.rgb(27, 120, 60);
            WARN = Color.rgb(140, 85, 0);
            ERROR = Color.rgb(186, 26, 26);
        }
    }

    /**
     * The car's display is in night mode: Android's own night flag, as the car's launcher reads it for
     * its night icons (and HMG-API for mods' night tiles).
     */
    static boolean carNight(Configuration c) {
        return c != null && (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** Night or day colours for this theme choice (Prefs.theme) and the car's display now. */
    static boolean nightFor(Context c, String theme) {
        return Prefs.night(theme, carNight(c.getResources().getConfiguration()));
    }

    /** The drawer card's fill: PANEL, a little see-through. */
    static int panel() {
        return (PANEL & 0x00FFFFFF) | (PANEL_ALPHA << 24);
    }

    static float density(Context c) {
        return c.getResources().getDisplayMetrics().density;
    }

    static int dp(Context c, float v) {
        return (int) (v * density(c) + 0.5f);
    }

    /** A line as thin as the screen can draw it well: one pixel on the car (density 1.5), two on a denser screen. */
    static int hairline(Context c) {
        return Math.max(1, (int) density(c));
    }

    static GradientDrawable round(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    static GradientDrawable outlined(int fill, int stroke, int strokePx, float radiusPx) {
        GradientDrawable g = round(fill, radiusPx);
        g.setStroke(strokePx, stroke);
        return g;
    }

    /** normal / pressed / disabled backgrounds */
    static Drawable states(Drawable normal, Drawable pressed, Drawable disabled) {
        StateListDrawable s = new StateListDrawable();
        if (disabled != null) s.addState(new int[] {-android.R.attr.state_enabled}, disabled);
        s.addState(new int[] {android.R.attr.state_pressed}, pressed);
        s.addState(new int[] {}, normal);
        return s;
    }

    /** A list row's background: tinted when it is the chosen one, darker while pressed. */
    static Drawable row(boolean selected) {
        Drawable n = new GradientDrawable();
        ((GradientDrawable) n).setColor(selected ? SELECTED : Color.TRANSPARENT);
        GradientDrawable p = new GradientDrawable();
        p.setColor(PRESSED);
        return states(n, p, n);
    }

    /** A rounded button's background, with its thin edge. */
    static Drawable button(Context c) {
        float r = dp(c, 8);
        int line = hairline(c);
        return states(outlined(BUTTON, BUTTON_LINE, line, r), outlined(BUTTON_PRESSED, BUTTON_LINE, line, r), null);
    }

    /** A line between rows, or (in a horizontal layout) between columns. */
    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(DIVIDER);
        return v;
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setIncludeFontPadding(false);
        return t;
    }

    static TextView line(Context c, String s, float sp, int color, boolean bold) {
        TextView t = text(c, s, sp, color, bold);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    /** A rounded button with words on it (a TextView), 52 dp high at least for a car's touch screen. */
    static TextView button(Context c, String label, View.OnClickListener l) {
        TextView b = line(c, label, 20, BUTTON_TEXT, false);
        b.setBackground(button(c));
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 22), 0, dp(c, 22), 0);
        b.setMinHeight(dp(c, 52));
        b.setMinWidth(dp(c, 96));
        b.setClickable(true);
        b.setOnClickListener(l);
        return b;
    }

    /** A small arrow pointing down, drawn (the car's font may not have the character): the settings' language button. */
    static final class DownArrow extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path h = new Path();

        DownArrow(int color) {
            p.setColor(color);
            p.setStyle(Paint.Style.FILL);
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float w = b.width(), cx = b.exactCenterX(), cy = b.exactCenterY();
            h.reset();
            h.moveTo(cx - w * 0.5f, cy - w * 0.3f);
            h.lineTo(cx + w * 0.5f, cy - w * 0.3f);
            h.lineTo(cx, cy + w * 0.3f);
            h.close();
            c.drawPath(h, p);
        }

        @Override
        public void setAlpha(int a) {
            p.setAlpha(a);
        }

        @Override
        public void setColorFilter(ColorFilter f) {
            p.setColorFilter(f);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
