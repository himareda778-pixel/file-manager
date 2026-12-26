package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Horizontal rounded bar split into coloured segments. */
public class SegBar extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path clip = new Path();
    private float[] parts = new float[0];
    private int[] colors = new int[0];
    private int trackColor = 0x22FFFFFF;
    private boolean fromRight = true;

    public void followLanguage() { fromRight = !"en".equals(S.lang()); invalidate(); }

    public SegBar(Context c) { super(c); }

    public void set(int trackColor, float[] parts, int[] colors) {
        this.trackColor = trackColor;
        this.parts = parts;
        this.colors = colors;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float rad = h / 2f;
        r.set(0, 0, w, h);
        clip.reset();
        clip.addRoundRect(r, rad, rad, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clip);
        bg.setColor(trackColor);
        canvas.drawRect(r, bg);
        float x = fromRight ? w : 0;
        for (int i = 0; i < parts.length && i < colors.length; i++) {
            float sw = w * Math.max(0f, Math.min(1f, parts[i]));
            p.setColor(colors[i]);
            if (fromRight) {
                canvas.drawRect(x - sw, 0, x, h, p);
                x -= sw;
            } else {
                canvas.drawRect(x, 0, x + sw, h, p);
                x += sw;
            }
        }
        canvas.restore();
    }
}
