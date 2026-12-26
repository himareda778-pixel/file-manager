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
 * tile at its top, ten at its bottom, lit by a hairline along the top arc only, and lifted off
 * the tile by a soft shadow that falls down and to the left.
 *
 * <p>The view is larger than the plate so the shadow has somewhere to fall; {@link #insetPx()}
 * says how much room is reserved on each side.
 */
public class BadgeDrawable extends Drawable {

    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius, inset;
    private final int top, bottom;

    public BadgeDrawable(float radiusPx, int topColor, int bottomColor, float insetPx) {
        this.radius = radiusPx;
        this.top = topColor;
        this.bottom = bottomColor;
        this.inset = insetPx;
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, radiusPx / 9f));
        // a soft shadow under the plate, falling down and a little to the left
        body.setShadowLayer(insetPx * 0.75f, -insetPx * 0.18f, insetPx * 0.32f, 0x2E000000);
    }

    public float insetPx() { return inset; }

    @Override
    protected void onBoundsChange(android.graphics.Rect b) {
        rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
        // the plate is lit from the top-left: three points brighter there than at the bottom-right
        float[] h = Theme.rgbToHsl(top);
        int lit = Theme.hslToColor(h[0], h[1], Math.min(1f, h[2] + 0.06f));
        // the diagonal gradient runs top-left to bottom-right, so its far end sits four points
        // below the wanted bottom colour to land on it at the middle of the bottom edge
        float[] hb = Theme.rgbToHsl(bottom);
        int far = Theme.hslToColor(hb[0], hb[1], Math.max(0f, hb[2] - 0.04f));
        body.setShader(new LinearGradient(rect.left, rect.top, rect.right, rect.bottom,
                lit, far, Shader.TileMode.CLAMP));
        rim.setShader(new LinearGradient(rect.left, 0, rect.right, 0,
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
