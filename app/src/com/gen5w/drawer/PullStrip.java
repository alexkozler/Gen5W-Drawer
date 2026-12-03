package com.gen5w.drawer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;

/**
 * The pull area: a thin, invisible window along the top or the bottom edge of the screen. A finger that
 * goes down here and moves into the screen (down from the top edge, up from the bottom one) pulls the
 * drawer after it (Puller); the window keeps the finger until it lets go, wherever it moves. A tap here
 * does nothing (the tap does not reach the screen below, so the area is kept thin). With handle on, a
 * faint bar shows where it is.
 */
final class PullStrip extends View {
    interface Puller {
        /** The finger moved into the screen far enough: a pull has begun. */
        void begin();

        /** The finger is d px from the edge, into the screen. */
        void drag(float d);

        /** The finger let go, moving at v px/s (into the screen positive). */
        void end(float v);
    }

    private final Puller puller;
    private final int slop;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();
    private boolean handle, bottom, pulling;
    /** The screen edge's y (from the window's place on screen at the touch), and how far in the finger went down. */
    private float edgeY, downD;
    private VelocityTracker vt;

    PullStrip(Context c, Puller puller) {
        super(c);
        this.puller = puller;
        slop = Ui.dp(c, 6);
        texts();
    }

    /** Its name for a screen reader, in the language shown now (L). */
    void texts() {
        setContentDescription(L.s(R.string.drawer_title));
    }

    void setHandle(boolean on) {
        handle = on;
        invalidate();
    }

    /** Along the bottom edge (true) or the top one. */
    void setEdge(boolean isBottom) {
        bottom = isBottom;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!handle) return;
        float d = Ui.density(getContext());
        float w = 64 * d, h = Math.min(4 * d, getHeight() * 0.5f);
        bar.set((getWidth() - w) / 2f, (getHeight() - h) / 2f, (getWidth() + w) / 2f, (getHeight() + h) / 2f);
        // in the colors set now (day or night: DrawerService redraws it after a change)
        p.setColor(Ui.TEXT2);
        p.setAlpha(110);
        c.drawRoundRect(bar, h / 2, h / 2, p);
    }

    /** How far into the screen from its edge the finger is (px). */
    private float in(MotionEvent e) {
        return bottom ? edgeY - e.getRawY() : e.getRawY() - edgeY;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
            pulling = false;
            // the window lies along the edge: its top (or bottom) on screen is the screen's edge
            edgeY = e.getRawY() - e.getY() + (bottom ? getHeight() : 0);
            downD = in(e);
            if (vt != null) vt.recycle();
            vt = VelocityTracker.obtain();
            vt.addMovement(e);
            return true;
        case MotionEvent.ACTION_MOVE:
            if (vt != null) vt.addMovement(e);
            float d = in(e);
            if (!pulling && d - downD > slop) {
                pulling = true;
                puller.begin();
            }
            if (pulling) puller.drag(d);
            return true;
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL:
            float v = 0;
            if (vt != null) {
                vt.addMovement(e);
                vt.computeCurrentVelocity(1000);
                v = e.getActionMasked() == MotionEvent.ACTION_CANCEL ? 0 : vt.getYVelocity();
                if (bottom) v = -v;
                vt.recycle();
                vt = null;
            }
            if (pulling) puller.end(v);
            pulling = false;
            return true;
        default:
            return true;
        }
    }
}
