package com.gen5w.drawer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * The settings cog on a rounded button, drawn (the car's fonts may not have a gear character): eight
 * teeth round a ring. The view is the touch target; the gear is drawn in its middle.
 */
final class GearView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float sizeDp;

    GearView(Context c, float sizeDp, int color) {
        super(c);
        this.sizeDp = sizeDp;
        p.setStyle(Paint.Style.FILL);
        setClickable(true);
        paint(color);
    }

    /** Its colour, and the button under it in the colours set now (Ui.palette). */
    void paint(int color) {
        p.setColor(color);
        setBackground(Ui.button(getContext()));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Ui.dp(getContext(), sizeDp);
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float outer = s / 2f, body = outer * 0.74f, hole = outer * 0.32f;
        path.reset();
        int teeth = 8;
        for (int i = 0; i < teeth * 4; i++) {
            // each tooth: up the flank, across the top, down the flank, along the body
            double a = Math.PI * 2 * i / (teeth * 4) - Math.PI / 2;
            float r = (i % 4 == 1 || i % 4 == 2) ? outer : body;
            float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.close();
        path.addCircle(cx, cy, hole, Path.Direction.CCW);
        path.setFillType(Path.FillType.EVEN_ODD);
        c.drawPath(path, p);
    }
}
