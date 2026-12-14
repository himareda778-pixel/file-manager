package com.hima.files;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * The animated background he asked for: soft light waves behind everything, not bubbles.
 * Decorative only, never clickable, and a single still frame when "reduce motion" is on
 * (the toggle that did nothing in 1.4.1 now really stops the animation).
 */
public final class Waves extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private float phase;
    private long lastFrame;
    private final boolean animate;
    private Shader[] shaders = new Shader[0];

    private static final float[][] BANDS = {
            {0.22f, 0.050f, 1.3f, 0.050f, 0.0f, 34f},
            {0.55f, 0.065f, 1.8f, -0.035f, 1.7f, 28f},
            {0.84f, 0.045f, 1.1f, 0.060f, 3.1f, 36f},
    };

    public Waves(Context c, boolean animate) {
        super(c);
        this.animate = animate;
        paint.setStyle(Paint.Style.FILL);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        shaders = new Shader[BANDS.length];
        for (int i = 0; i < BANDS.length; i++) {
            float[] b = BANDS[i];
            float base = h * b[0];
            float amp = h * b[1];
            int col = (i % 2 == 0) ? Themes.p.accent : Themes.p.accent2;
            shaders[i] = new LinearGradient(0f, base - amp, 0f, base + amp * 2.2f,
                    Themes.withAlpha(col, (int) b[5]), Themes.withAlpha(col, 0), Shader.TileMode.CLAMP);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (shaders.length != BANDS.length) onSizeChanged((int) w, (int) h, (int) w, (int) h);
        for (int i = 0; i < BANDS.length; i++) {
            float[] b = BANDS[i];
            float base = h * b[0], amp = h * b[1];
            double k = 2 * Math.PI / (w * b[2]);
            path.rewind();
            path.moveTo(0f, base + amp * 2.2f);
            for (float x = 0f; x <= w + 12f; x += 12f) {
                float y = (float) (base + amp * Math.sin(x * k + phase * b[3] * 6.28f + b[4]));
                path.lineTo(x, y);
            }
            path.lineTo(w, base + amp * 2.2f);
            path.close();
            paint.setShader(shaders[i]);
            canvas.drawPath(path, paint);
        }
        if (animate) {
            long now = SystemClock.uptimeMillis();
            if (now - lastFrame >= 33) {   // ~30 fps: enough for a background, cheap on the UI thread
                phase += (now - lastFrame) / 1000f;
                lastFrame = now;
                postInvalidateOnAnimation();
            } else {
                postInvalidateOnAnimation();
            }
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        lastFrame = SystemClock.uptimeMillis();
        if (animate) postInvalidateOnAnimation();
    }
}
