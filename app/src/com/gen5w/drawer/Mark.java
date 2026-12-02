package com.gen5w.drawer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * A tick box or a radio button as the car's own lists draw them, in the colours set now (Ui.palette): a
 * square box (ticked: filled, with a tick) or a ring (chosen: with a dot), 30 dp in the middle of the view.
 * It only shows the row's state; the row takes the taps.
 */
final class Mark extends View {
    static final int BOX = 0, RADIO = 1;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final int kind;
    private final boolean on;

    Mark(Context c, int kind, boolean on, boolean can) {
        super(c);
        this.kind = kind;
        this.on = on;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        setAlpha(can ? 1f : 0.4f);
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = Ui.density(getContext());
        float cx = getWidth() / 2f, cy = getHeight() / 2f, half = 15 * d;
        if (kind == BOX) {
            if (on) {
                r.set(cx - half, cy - half, cx + half, cy + half);
                p.setStyle(Paint.Style.FILL);
                p.setColor(Ui.ACCENT);
                c.drawRoundRect(r, 4 * d, 4 * d, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3 * d);
                p.setColor(Ui.ON_ACCENT);
                c.drawLine(cx - 7 * d, cy + 0.5f * d, cx - 2 * d, cy + 5.5f * d, p);
                c.drawLine(cx - 2 * d, cy + 5.5f * d, cx + 7.5f * d, cy - 5.5f * d, p);
            } else {
                float s = 2.5f * d;
                r.set(cx - half + s / 2, cy - half + s / 2, cx + half - s / 2, cy + half - s / 2);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s);
                p.setColor(Ui.CONTROL_OFF);
                c.drawRoundRect(r, 3 * d, 3 * d, p);
            }
        } else {
            float s = 3 * d;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(s);
            p.setColor(on ? Ui.ACCENT : Ui.CONTROL_OFF);
            c.drawCircle(cx, cy, half - s / 2, p);
            if (on) {
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy, 7 * d, p);
            }
        }
    }
}
