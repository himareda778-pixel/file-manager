package com.ibrahim.malafaty;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * The glass body every card and button wears: a soft vertical gradient, a light top edge,
 * a faint bottom shadow and a hairline border. Colours come from the active palette, so the
 * depth works in all twelve themes.
 */
public class GlassDrawable extends Drawable {

    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clip = new Path();
    private final float radius;
    private final int top, bottom, borderColor, highlight, lowlight, gloss;
    private final boolean glossy;

    public GlassDrawable(float radiusPx, int top, int bottom, int borderColor, int highlight,
                         int lowlight, int gloss, boolean glossy) {
        this.gloss = gloss;
        this.glossy = glossy;
        this.radius = radiusPx;
        this.top = top;
        this.bottom = bottom;
        this.borderColor = borderColor;
        this.highlight = highlight;
        this.lowlight = lowlight;
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Math.max(1f, radiusPx / 18f));
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(Math.max(1f, radiusPx / 14f));
        shade.setStyle(Paint.Style.STROKE);
        shade.setStrokeWidth(Math.max(1f, radiusPx / 14f));
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect b) {
        rect.set(b);
        body.setShader(new LinearGradient(0, b.top, 0, b.bottom, top, bottom, Shader.TileMode.CLAMP));
        clip.reset();
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
    }

    @Override
    public void draw(Canvas c) {
        c.drawRoundRect(rect, radius, radius, body);
        c.save();
        c.clipPath(clip);
        if (glossy) {
            // the sheen sits on the top half only, the way light falls on a raised surface
            sheen.setColor(gloss);
            sheen.setStyle(Paint.Style.FILL);
            c.drawRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.5f, sheen);
        }
        // light catching the top edge
        edge.setColor(highlight);
        c.drawLine(rect.left + radius * 0.6f, rect.top + edge.getStrokeWidth() / 2f,
                rect.right - radius * 0.6f, rect.top + edge.getStrokeWidth() / 2f, edge);
        // a faint shadow gathering at the bottom
        shade.setColor(lowlight);
        c.drawLine(rect.left + radius * 0.6f, rect.bottom - shade.getStrokeWidth() / 2f,
                rect.right - radius * 0.6f, rect.bottom - shade.getStrokeWidth() / 2f, shade);
        c.restore();
        border.setColor(borderColor);
        c.drawRoundRect(rect, radius, radius, border);
    }

    @Override public void setAlpha(int alpha) { body.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { body.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
