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
 * The small square that holds a tile's icon: pressed into the tile (ten points darker than the
 * tile at the same height), with a hairline lit border and a shadow gathering under its top edge.
 */
public class BadgeDrawable extends Drawable {

    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inset = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float radius;
    private final int fillColor;

    public BadgeDrawable(float radiusPx, int fillColor) {
        this.radius = radiusPx;
        this.fillColor = fillColor;
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Math.max(1f, radiusPx / 8f));
        border.setColor(0x38FFFFFF);   // 22% white hairline
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect b) {
        rect.set(b);
        // an inset shadow under the top edge, the way a recessed square catches light
        inset.setShader(new LinearGradient(0, b.top, 0, b.top + b.height() * 0.45f,
                0x40000000, 0x00000000, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas c) {
        body.setColor(fillColor);
        c.drawRoundRect(rect, radius, radius, body);
        c.drawRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.45f, inset);
        c.drawRoundRect(rect, radius, radius, border);
    }

    @Override public void setAlpha(int alpha) { body.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { body.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
