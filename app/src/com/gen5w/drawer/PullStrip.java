package com.gen5w.drawer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;

/**
 * The pull area: a thin, invisible window along the top edge of the screen. A finger that goes down
 * here and moves down pulls the drawer after it (Puller); the window keeps the finger until it lets
 * go, wherever it moves. A tap here does nothing (the tap does not reach the screen below, so the
 * area is kept thin). With handle on, a faint bar shows where it is.
 */
final class PullStrip extends View {
    interface Puller {
        /** The finger moved down far enough: a pull has begun. */
        void begin();

        /** The finger is y px below the top of the screen. */
        void drag(float y);

        /** The finger let go, moving at vy px/s (down positive). */
        void end(float vy);
    }

    private final Puller puller;
    private final int slop;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();
    private boolean handle, pulling;
    private float downY;
    private VelocityTracker vt;

    PullStrip(Context c, Puller puller) {
        super(c);
        this.puller = puller;
        slop = Ui.dp(c, 6);
        setContentDescription(c.getString(R.string.drawer_title));
    }

    void setHandle(boolean on) {
        handle = on;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!handle) return;
        float d = Ui.density(getContext());
        float w = 64 * d, h = Math.min(4 * d, getHeight() * 0.5f);
        bar.set((getWidth() - w) / 2f, (getHeight() - h) / 2f, (getWidth() + w) / 2f, (getHeight() + h) / 2f);
        // in the colours set now (day or night: DrawerService redraws it after a change)
        p.setColor(Ui.TEXT2);
        p.setAlpha(110);
        c.drawRoundRect(bar, h / 2, h / 2, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        // the window is at the top of the screen, so its y is the screen's (also below the window's edge)
        float y = e.getRawY();
        switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
            pulling = false;
            downY = y;
            if (vt != null) vt.recycle();
            vt = VelocityTracker.obtain();
            vt.addMovement(e);
            return true;
        case MotionEvent.ACTION_MOVE:
            if (vt != null) vt.addMovement(e);
            if (!pulling && y - downY > slop) {
                pulling = true;
                puller.begin();
            }
            if (pulling) puller.drag(y);
            return true;
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL:
            float vy = 0;
            if (vt != null) {
                vt.addMovement(e);
                vt.computeCurrentVelocity(1000);
                vy = e.getActionMasked() == MotionEvent.ACTION_CANCEL ? 0 : vt.getYVelocity();
                vt.recycle();
                vt = null;
            }
            if (pulling) puller.end(vy);
            pulling = false;
            return true;
        default:
            return true;
        }
    }
}
