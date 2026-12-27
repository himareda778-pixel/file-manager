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
    private static final int BUBBLES = 20;

    private int bg1 = 0xFF08222F, bg2 = 0xFF0F3B52, blob1 = 0xFF1F7FA8, blob2 = 0xFF28A7C9;
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bubble = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RadialGradient bubbleShader;
    private long startedAt = 0;
    private boolean running = false;
    /** when the owner turned the motion off, the drift stops on the frame he was looking at */
    private boolean motionOff = false;
    private long frozenElapsedMs = 0;
    private float forcedPhase = -1f;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // fixed, hand-picked layout so the drift looks the same every launch.
    // 18 bubbles, radius 8-14dp, 8-12% body opacity, rising 10-20dp per second.
    private static final float[] BX = {0.06f, 0.17f, 0.28f, 0.38f, 0.49f, 0.58f, 0.68f, 0.79f, 0.90f,
            0.11f, 0.23f, 0.34f, 0.44f, 0.55f, 0.65f, 0.74f, 0.85f, 0.95f, 0.31f, 0.72f};
    private static final float[] BY = {0.12f, 0.68f, 0.33f, 0.86f, 0.20f, 0.55f, 0.92f, 0.41f, 0.75f,
            0.48f, 0.07f, 0.62f, 0.27f, 0.80f, 0.16f, 0.71f, 0.36f, 0.58f, 0.44f, 0.03f};
    private static final float[] BR = {12f, 14f, 13f, 14f, 12f, 14f, 13f, 12f, 14f,
            14f, 13f, 12f, 14f, 13f, 14f, 12f, 13f, 14f, 12f, 14f};
    private static final float[] BSPD = {20f, 20f, 19f, 20f, 20f, 19f, 20f, 20f, 19f,
            20f, 20f, 19f, 20f, 20f, 19f, 20f, 20f, 19f, 20f, 20f};
    private static final float[] BA = {0.10f, 0.12f, 0.08f, 0.11f, 0.09f, 0.12f, 0.10f, 0.08f, 0.11f,
            0.12f, 0.09f, 0.10f, 0.12f, 0.08f, 0.11f, 0.10f, 0.09f, 0.12f, 0.10f, 0.11f};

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

    /** Test hook: run the attach path without a real window. */
    public void onAttachedToWindowForTest() { resume(); }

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
    /** Test hook: draw the wash with no bubbles, so a test can tell the background from the UI on top. */
    public void setBubblesVisible(boolean visible) { bubblesVisible = visible; invalidate(); }

    private boolean bubblesVisible = true;

    public void setPhase(float p) {
        forcedPhase = p;
        invalidate();
    }

    public void pause() {
        running = false;
        handler.removeCallbacks(tick);
    }

    /** Follows the owner's setting: off freezes the drift on the current frame, on continues it. */
    public void setMotionEnabled(boolean enabled) {
        motionOff = !enabled;
        if (motionOff) {
            frozenElapsedMs = elapsedMs();
            pause();
            invalidate();
        } else {
            startedAt = System.currentTimeMillis() - frozenElapsedMs;
            frozenElapsedMs = 0;
            resume();
        }
    }

    public boolean motionEnabled() { return !motionOff; }

    private long elapsedMs() {
        if (motionOff) return frozenElapsedMs;
        return startedAt == 0 ? 0 : (System.currentTimeMillis() - startedAt) % CYCLE_MS;
    }

    public void resume() {
        if (running) return;
        if (motionOff || Prefs.reduceMotion(getContext())) {
            // no ticking at all: one still frame, and it stays still until the setting changes
            if (!motionOff) {
                motionOff = true;
                frozenElapsedMs = elapsedMs();
            }
            invalidate();
            return;
        }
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

        float elapsedSec = (forcedPhase >= 0f ? forcedPhase
                : elapsedMs() / (float) CYCLE_MS) * (CYCLE_MS / 1000f);

        if (!bubblesVisible) return;
        for (int i = 0; i < BUBBLES; i++) {
            float r = Ui.dp(getContext(), BR[i]);
            int tint = lighten((i % 3 == 0) ? blob2 : blob1, 0.45f);
            float body = BA[i];
            bubbleShader = new RadialGradient(0, 0, r,
                    new int[]{Ui.alpha(0xFFFFFFFF, 0.20f), Ui.alpha(tint, body), Ui.alpha(tint, 0f)},
                    new float[]{0f, 0.72f, 1f}, Shader.TileMode.CLAMP);
            bubble.setShader(bubbleShader);
            float span = h + 2f * r;
            float y = BY[i] * h - Ui.dp(getContext(), BSPD[i]) * elapsedSec;
            y = ((y + r) % span + span) % span - r;
            float x = (float) (BX[i] + 0.010 * Math.sin((elapsedSec * 0.35) + i));
            canvas.save();
            canvas.translate(w * x, y);
            canvas.drawCircle(0, 0, r, bubble);
            canvas.restore();
        }
    }

    /** Pull a colour toward white, so a 8-12% bubble still reads against the wash behind it. */
    private static int lighten(int c, float f) {
        int r = Math.round(((c >> 16) & 255) * (1 - f) + 255 * f);
        int g = Math.round(((c >> 8) & 255) * (1 - f) + 255 * f);
        int b = Math.round((c & 255) * (1 - f) + 255 * f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
