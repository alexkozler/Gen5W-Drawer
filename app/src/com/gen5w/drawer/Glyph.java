package com.gen5w.drawer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * A rounded button with a chevron on it (up, down or back) or an arrow (left, right), drawn: the car's fonts
 * may not have arrow characters. In the colors set now (Ui.palette); the view is the touch target.
 */
final class Glyph extends View {
    static final int UP = 0, DOWN = 1, BACK = 2, LEFT = 3, RIGHT = 4;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int dir;

    Glyph(Context c, int dir, OnClickListener l) {
        super(c);
        this.dir = dir;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(3 * Ui.density(c));
        p.setColor(Ui.BUTTON_TEXT);
        setBackground(Ui.button(c));
        setClickable(true);
        setOnClickListener(l);
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = Ui.density(getContext());
        float cx = getWidth() / 2f, cy = getHeight() / 2f, a = 8 * d, h = 4.5f * d;
        path.reset();
        if (dir == UP) {
            path.moveTo(cx - a, cy + h);
            path.lineTo(cx, cy - h);
            path.lineTo(cx + a, cy + h);
        } else if (dir == DOWN) {
            path.moveTo(cx - a, cy - h);
            path.lineTo(cx, cy + h);
            path.lineTo(cx + a, cy - h);
        } else if (dir == LEFT || dir == RIGHT) {
            // a shaft with its head: into the drawer (right) or out of it (left)
            float s = dir == RIGHT ? 1 : -1, len = 10 * d, head = 6 * d;
            path.moveTo(cx - s * len, cy);
            path.lineTo(cx + s * len, cy);
            path.moveTo(cx + s * (len - head), cy - head);
            path.lineTo(cx + s * len, cy);
            path.lineTo(cx + s * (len - head), cy + head);
        } else {
            path.moveTo(cx + h, cy - a);
            path.lineTo(cx - h, cy);
            path.lineTo(cx + h, cy + a);
        }
        c.drawPath(path, p);
    }
}
