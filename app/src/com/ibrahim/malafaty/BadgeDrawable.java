package com.ibrahim.malafaty;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * The plate that holds a tile's icon. It is pressed into the tile: six points darker than the
 * tile at its top, ten at its bottom, with a single lit hairline along the top arc that fades
 * out by half its height. No inner shadow, no rectangle: the only shadow is the view's own.
 */
public class BadgeDrawable extends Drawable {

    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius;
    private final int top, bottom;

    public BadgeDrawable(float radiusPx, int topColor, int bottomColor) {
        this.radius = radiusPx;
        this.top = topColor;
        this.bottom = bottomColor;
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, radiusPx / 9f));
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect b) {
        rect.set(b);
        body.setShader(new LinearGradient(0, b.top, 0, b.bottom, top, bottom, Shader.TileMode.CLAMP));
        // a lit hairline across the top only, gone by the time it reaches the sides
        rim.setShader(new LinearGradient(b.left, 0, b.right, 0,
                new int[]{0x00FFFFFF, 0x33FFFFFF, 0x33FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.22f, 0.78f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas c) {
        c.drawRoundRect(rect, radius, radius, body);
        c.drawLine(rect.left + radius * 0.5f, rect.top + rim.getStrokeWidth() / 2f,
                rect.right - radius * 0.5f, rect.top + rim.getStrokeWidth() / 2f, rim);
    }

    @Override public void setAlpha(int alpha) { body.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { body.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
