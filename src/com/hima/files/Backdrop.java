package com.hima.files;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * The background: a smooth multi-stop gradient (no banding), a soft light bloom in the theme accent,
 * and three translucent ribbons that drift sideways. It replaces the old two-colour gradient plus
 * waves, and it is the animated background he means when he says the themes have motion.
 *
 * With "reduce motion" on it draws one still frame.
 */
public final class Backdrop extends View {

    /** Gradient stops as fractions of the height; the colours between them are blended. */
    public static final float[] STOPS = {0f, 0.26f, 0.52f, 0.78f, 1f};
    public static final float BLOOM_AT = 0.38f;
    public static final float BLOOM_ALPHA = 0.10f;
    public static final float BLOOM_RADIUS = 0.55f;

    private static final float[][] BANDS = {
            {0.20f, 0.048f, 1.25f, 0.055f, 0.0f, 40f},
            {0.54f, 0.062f, 1.75f, -0.038f, 1.7f, 32f},
            {0.83f, 0.042f, 1.05f, 0.062f, 3.1f, 42f},
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ribbon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final boolean animate;
    private float phase;
    private long last;
    private Shader gradient, bloom;
    private Shader[] shaders = new Shader[0];

    public Backdrop(Context c, boolean animate) {
        super(c);
        this.animate = animate;
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ribbon.setStyle(Paint.Style.FILL);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        int[] colors = new int[STOPS.length];
        for (int i = 0; i < STOPS.length; i++) {
            colors[i] = Themes.blend(Themes.p.bgBottom, Themes.p.bgTop, 1f - STOPS[i]);
        }
        gradient = new LinearGradient(0, 0, 0, h, colors, STOPS, Shader.TileMode.CLAMP);
        bloom = new RadialGradient(w * 0.68f, h * BLOOM_AT, h * BLOOM_RADIUS,
                new int[]{Themes.withAlpha(Themes.p.accent, Math.round(255 * BLOOM_ALPHA)),
                        Themes.withAlpha(Themes.p.accent, 0)}, null, Shader.TileMode.CLAMP);
        shaders = new Shader[BANDS.length];
        for (int i = 0; i < BANDS.length; i++) {
            float[] b = BANDS[i];
            float base = h * b[0], amp = h * b[1];
            int col = (i % 2 == 0) ? Themes.p.accent : Themes.p.accent2;
            shaders[i] = new LinearGradient(0f, base - amp, 0f, base + amp * 2.2f,
                    new int[]{Themes.withAlpha(col, 0), Themes.withAlpha(col, (int) b[5]), Themes.withAlpha(col, 0)},
                    new float[]{0f, 0.34f, 1f}, Shader.TileMode.CLAMP);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (gradient == null) onSizeChanged((int) w, (int) h, (int) w, (int) h);
        paint.setShader(gradient);
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(bloom);
        canvas.drawRect(0, 0, w, h, paint);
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
            ribbon.setShader(shaders[i]);
            canvas.drawPath(path, ribbon);
        }
        if (animate) {
            long now = SystemClock.uptimeMillis();
            if (now - last >= 33) {
                phase += (now - last) / 1000f;
                last = now;
            }
            postInvalidateOnAnimation();
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        last = SystemClock.uptimeMillis();
        if (animate) postInvalidateOnAnimation();
    }
}
