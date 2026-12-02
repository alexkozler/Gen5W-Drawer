package com.gen5w.drawer;

import android.content.Context;
import android.graphics.Color;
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
 * A small Material-style (dark) look for Android 4.4, which has no Material widgets: the colours,
 * shapes and text styles of EQ Engine, so the two look like one family on the car.
 */
final class Ui {
    static final int BG = Color.BLACK;
    static final int SURFACE = Color.rgb(24, 29, 36);
    static final int SURFACE_HI = Color.rgb(33, 39, 48);
    static final int SURFACE_TOP = Color.rgb(43, 50, 61);
    static final int OUTLINE = Color.rgb(52, 61, 73);
    static final int PRIMARY = Color.rgb(79, 195, 247);
    static final int ON_PRIMARY = Color.rgb(0, 42, 60);
    static final int PRIMARY_CONTAINER = Color.rgb(13, 61, 84);
    static final int ON_PRIMARY_CONTAINER = Color.rgb(196, 236, 255);
    static final int ON_SURFACE = Color.rgb(230, 234, 240);
    static final int ON_SURFACE_VAR = Color.rgb(156, 166, 178);
    static final int OK = Color.rgb(108, 214, 140);
    static final int WARN = Color.rgb(255, 203, 107);
    static final int ERROR = Color.rgb(255, 138, 128);
    /** The drawer's panel: a little lighter than the surface, mostly opaque, so it reads over any screen. */
    static final int PANEL = Color.argb(242, 28, 33, 41);

    private Ui() {}

    static float density(Context c) {
        return c.getResources().getDisplayMetrics().density;
    }

    static int dp(Context c, float v) {
        return (int) (v * density(c) + 0.5f);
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

    static final int FILLED = 0, TONAL = 1, OUTLINED = 2, TEXT = 3;

    /** A Material-style button (a TextView with a rounded background), at least 56 dp high for a car's touch screen. */
    static TextView button(Context c, String label, int style, View.OnClickListener l) {
        TextView b = text(c, label, 18, ON_SURFACE, true);
        float r = dp(c, 24);
        int sw = dp(c, 1.5f);
        Drawable n, p, d;
        switch (style) {
        case FILLED:
            n = round(PRIMARY, r);
            p = round(Color.rgb(130, 214, 250), r);
            d = round(SURFACE_TOP, r);
            b.setTextColor(ON_PRIMARY);
            break;
        case TONAL:
            n = round(PRIMARY_CONTAINER, r);
            p = round(Color.rgb(22, 86, 116), r);
            d = round(SURFACE_HI, r);
            b.setTextColor(ON_PRIMARY_CONTAINER);
            break;
        case OUTLINED:
            n = outlined(Color.TRANSPARENT, OUTLINE, sw, r);
            p = outlined(SURFACE_HI, OUTLINE, sw, r);
            d = outlined(Color.TRANSPARENT, SURFACE_HI, sw, r);
            b.setTextColor(PRIMARY);
            break;
        default:
            n = round(Color.TRANSPARENT, r);
            p = round(SURFACE_HI, r);
            d = round(Color.TRANSPARENT, r);
            b.setTextColor(PRIMARY);
            break;
        }
        b.setBackground(states(n, p, d));
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 22), 0, dp(c, 22), 0);
        b.setMinHeight(dp(c, 56));
        b.setMinWidth(dp(c, 96));
        b.setClickable(true);
        b.setOnClickListener(l);
        return b;
    }
}
