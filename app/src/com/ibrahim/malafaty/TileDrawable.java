package com.ibrahim.malafaty;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * The tile body, drawn the way the approved design draws it: one continuous vertical gradient
 * (a 35% white wash at the top fading to nothing at the bottom, over the palette's mid-dark
 * shade), a soft radial light near the top centre, and a thin lit line along the top edge that
 * fades out down the sides. No bands, no steps: every eight pixels differ by a point and a half
 * of lightness at most.
 */
public class TileDrawable extends Drawable {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private final Path edgePath = new Path();
    private final float radius;
    private final int base;

    public TileDrawable(float radiusPx, int baseColor, float edgePx) {
        this.radius = radiusPx;
        this.base = baseColor;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(edgePx);
        edge.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect b) {
        rect.set(b);
        float w = b.width(), h = b.height();
        fill.setShader(new LinearGradient(0, b.top, 0, b.bottom,
                Theme.mix(base, 0xFFFFFFFF, 0.35f), base, Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(b.left + w * 0.55f, b.top + h * 0.10f, w * 0.55f,
                new int[]{0x2BFFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        clip.reset();
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
        // the lit line runs along the top edge and fades out towards the two shoulders
        edgePath.reset();
        edgePath.moveTo(rect.left + radius * 0.55f, rect.top + edge.getStrokeWidth() / 2f);
        edgePath.lineTo(rect.right - radius * 0.55f, rect.top + edge.getStrokeWidth() / 2f);
        edge.setShader(new LinearGradient(rect.left, 0, rect.right, 0,
                new int[]{0x00FFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.18f, 0.82f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas c) {
        c.drawRoundRect(rect, radius, radius, fill);
        c.save();
        c.clipPath(clip);
        c.drawRect(rect, glow);
        edge.setColor(0x8CFFFFFF);            // 55% white
        c.drawPath(edgePath, edge);
        c.restore();
    }

    @Override public void setAlpha(int alpha) { fill.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { fill.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
