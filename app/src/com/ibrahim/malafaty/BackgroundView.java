package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

/**
 * A flat wash of the palette background with a few slow, translucent bubbles drifting upwards.
 * The colour never shifts; only small shapes move, at very low opacity, and everything stops
 * the moment the screen loses focus.
 */
public class BackgroundView extends View {

    private static final int FRAME_MS = 90;
    private static final long CYCLE_MS = 26000L;
    private static final int BUBBLES = 14;

    private int bg1 = 0xFF08222F, bg2 = 0xFF0F3B52, blob1 = 0xFF1F7FA8, blob2 = 0xFF28A7C9;
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bubble = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RadialGradient bubbleShader;
    private long startedAt = 0;
    private boolean running = false;
    private float forcedPhase = -1f;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // fixed, hand-picked layout so the drift looks the same every launch
    private static final float[] BX = {0.08f, 0.19f, 0.31f, 0.42f, 0.55f, 0.64f, 0.73f, 0.86f,
            0.13f, 0.27f, 0.48f, 0.60f, 0.79f, 0.93f};
    private static final float[] BY = {0.10f, 0.72f, 0.35f, 0.88f, 0.18f, 0.58f, 0.94f, 0.44f,
            0.52f, 0.05f, 0.66f, 0.29f, 0.80f, 0.62f};
    private static final float[] BS = {38f, 24f, 46f, 28f, 18f, 42f, 26f, 34f,
            20f, 30f, 44f, 22f, 40f, 28f};   // size in dp
    private static final float[] BV = {0.030f, 0.045f, 0.022f, 0.038f, 0.050f, 0.026f, 0.034f, 0.020f,
            0.042f, 0.028f, 0.024f, 0.046f, 0.032f, 0.036f}; // screens per cycle
    private static final float[] BA = {0.12f, 0.09f, 0.11f, 0.08f, 0.10f, 0.12f, 0.07f, 0.11f,
            0.09f, 0.08f, 0.12f, 0.10f, 0.07f, 0.12f};

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            invalidate();
            handler.postDelayed(this, FRAME_MS);
        }
    };

    public BackgroundView(Context c) {
        super(c);
    }

    public void setColors(int bg1, int bg2, int blob1, int blob2) {
        this.bg1 = bg1; this.bg2 = bg2; this.blob1 = blob1; this.blob2 = blob2;
        base.setShader(null);
        bubbleShader = null;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        base.setShader(null);
        bubbleShader = null;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        resume();
    }

    @Override
    protected void onDetachedFromWindow() {
        pause();
        super.onDetachedFromWindow();
    }

    /** 0..1 position in the drift, or a negative value to follow the clock again. */
    public void setPhase(float p) {
        forcedPhase = p;
        invalidate();
    }

    public void pause() {
        running = false;
        handler.removeCallbacks(tick);
    }

    public void resume() {
        if (running) return;
        running = true;
        if (startedAt == 0) startedAt = System.currentTimeMillis();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, FRAME_MS);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        if (base.getShader() == null) {
            base.setShader(new LinearGradient(0, 0, 0, h, bg1, bg2, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, w, h, base);

        float phase = forcedPhase >= 0f ? forcedPhase
                : (startedAt == 0 ? 0f : ((System.currentTimeMillis() - startedAt) % CYCLE_MS) / (float) CYCLE_MS);

        for (int i = 0; i < BUBBLES; i++) {
            float r = Ui.dp(getContext(), BS[i]);
            int tint = (i % 3 == 0) ? blob2 : blob1;
            int alpha = (int) (255 * BA[i]);
            bubbleShader = new RadialGradient(0, 0, r,
                    new int[]{Ui.alpha(tint, alpha / 255f), Ui.alpha(tint, 0f)}, null, Shader.TileMode.CLAMP);
            bubble.setShader(bubbleShader);
            float y = (BY[i] - phase * BV[i] * 6f) % 1f;
            if (y < 0) y += 1f;
            float x = (float) (BX[i] + 0.012 * Math.sin((phase * 6.28) + i));
            canvas.save();
            canvas.translate(w * x, h * (1.15f - y * 1.3f));
            canvas.drawCircle(0, 0, r, bubble);
            canvas.restore();
        }
    }
}
