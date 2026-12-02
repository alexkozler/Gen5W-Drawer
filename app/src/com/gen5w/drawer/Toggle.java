package com.gen5w.drawer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** A Material-style on/off switch (Android 4.4 has only the Holo one): a track and a round thumb. */
final class Toggle extends View {
    interface Changed {
        void changed(boolean on);
    }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private boolean on;
    private Changed listener;

    Toggle(Context c, boolean on) {
        super(c);
        this.on = on;
        setClickable(true);
        setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                set(!Toggle.this.on);
                if (listener != null) listener.changed(Toggle.this.on);
            }
        });
    }

    void onChange(Changed l) {
        listener = l;
    }

    void set(boolean v) {
        on = v;
        invalidate();
    }

    boolean on() {
        return on;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(Ui.dp(getContext(), 64), Ui.dp(getContext(), 48));
    }

    @Override
    protected void onDraw(Canvas c) {
        float d = Ui.density(getContext());
        float tw = 52 * d, th = 32 * d;
        float x0 = (getWidth() - tw) / 2f, y0 = (getHeight() - th) / 2f;
        r.set(x0, y0, x0 + tw, y0 + th);
        p.setStyle(Paint.Style.FILL);
        p.setColor(on ? Ui.PRIMARY : Ui.SURFACE_TOP);
        c.drawRoundRect(r, th / 2, th / 2, p);
        if (!on) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * d);
            p.setColor(Ui.OUTLINE);
            c.drawRoundRect(r, th / 2, th / 2, p);
            p.setStyle(Paint.Style.FILL);
        }
        float rad = on ? 12 * d : 8 * d;
        float cx = on ? r.right - th / 2 : r.left + th / 2;
        p.setColor(on ? Ui.ON_PRIMARY : Ui.ON_SURFACE_VAR);
        c.drawCircle(cx, r.centerY(), rad, p);
    }
}
