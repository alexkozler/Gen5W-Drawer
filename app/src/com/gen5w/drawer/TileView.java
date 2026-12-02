package com.gen5w.drawer;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** One shortcut in the drawer, as on a phone's home screen: the icon with its name below. */
final class TileView extends LinearLayout {
    static final float WIDTH_DP = 120, ICON_DP = 64;

    final Entry entry;

    TileView(Context c, Entry e, Drawable icon) {
        super(c);
        entry = e;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setPadding(Ui.dp(c, 6), Ui.dp(c, 10), Ui.dp(c, 6), Ui.dp(c, 8));
        setClickable(true);
        setBackground(Ui.states(Ui.round(0, Ui.dp(c, 18)), Ui.round(Ui.SURFACE_TOP, Ui.dp(c, 18)), null));
        ImageView iv = new ImageView(c);
        iv.setImageDrawable(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int s = Ui.dp(c, ICON_DP);
        addView(iv, new LayoutParams(s, s));
        TextView t = new TextView(c);
        t.setText(e.name);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setTextColor(Ui.ON_SURFACE);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setIncludeFontPadding(false);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(c, 8);
        addView(t, lp);
        setContentDescription(e.name);
    }
}
