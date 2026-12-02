package com.gen5w.drawer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/** The stand-in icon (Letter): a circle in the name's colour with its first letter in white. */
final class LetterDrawable extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String letter;
    private final Rect bounds = new Rect();

    LetterDrawable(String name) {
        fill.setColor(Letter.color(name));
        ink.setColor(0xFFFFFFFF);
        ink.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        ink.setTextAlign(Paint.Align.CENTER);
        letter = Letter.letter(name);
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float d = Math.min(b.width(), b.height());
        float cx = b.exactCenterX(), cy = b.exactCenterY();
        c.drawCircle(cx, cy, d / 2f, fill);
        ink.setTextSize(d * 0.48f);
        // centred on the letter's own height, not the font's line
        ink.getTextBounds(letter, 0, letter.length(), bounds);
        c.drawText(letter, cx, cy + bounds.height() / 2f - bounds.bottom, ink);
    }

    @Override
    public void setAlpha(int a) {
        fill.setAlpha(a);
        ink.setAlpha(a);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
        fill.setColorFilter(cf);
        ink.setColorFilter(cf);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
