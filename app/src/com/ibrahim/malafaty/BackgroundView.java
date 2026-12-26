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
 * A calm, slow-moving wash of colour behind everything. It redraws about ten times a second and
 * stops completely whenever the screen is not in front of the user.
 */
public class BackgroundView extends View {

    private static final int FRAME_MS = 90;
    private static final long CYCLE_MS = 18000L;

    private int bg1 = 0xFF08222F, bg2 = 0xFF0F3B52, blob1 = 0xFF1F7FA8, blob2 = 0xFF28A7C9;
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blobs = new Paint(Paint.ANTI_ALIAS_FLAG);
    private RadialGradient g1, g2;
    private long startedAt = 0;
    private boolean running = false;
    /** Set by the frame-capture harness so a recording can step the animation. */
    private float forcedPhase = -1f;
    private final Handler handler = new Handler(Looper.getMainLooper());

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
        g1 = null; g2 = null;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        base.setShader(null);
        g1 = null; g2 = null;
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

    /** 0..1 position in the animation, or a negative value to follow the clock again. */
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
        if (!ValueAnimatorEnabled()) { invalidate(); return; }
        running = true;
        if (startedAt == 0) startedAt = System.currentTimeMillis();
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, FRAME_MS);
        invalidate();
    }

    private boolean ValueAnimatorEnabled() {
        try {
            return android.animation.ValueAnimator.areAnimatorsEnabled();
        } catch (Throwable t) {
            return true;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        if (base.getShader() == null) {
            base.setShader(new LinearGradient(0, 0, w * 0.35f, h, bg1, bg2, Shader.TileMode.CLAMP));
        }
        float r = Math.max(w, h) * 0.62f;
        if (g1 == null) {
            g1 = new RadialGradient(0, 0, r, new int[]{Ui.alpha(blob1, 0.75f), Ui.alpha(blob1, 0f)}, null, Shader.TileMode.CLAMP);
            g2 = new RadialGradient(0, 0, r * 0.8f, new int[]{Ui.alpha(blob2, 0.6f), Ui.alpha(blob2, 0f)}, null, Shader.TileMode.CLAMP);
        }
        canvas.drawRect(0, 0, w, h, base);

        float phase = forcedPhase >= 0f ? forcedPhase
                : (startedAt == 0 ? 0f : ((System.currentTimeMillis() - startedAt) % CYCLE_MS) / (float) CYCLE_MS);
        double t = phase * Math.PI * 2;

        float x1 = (float) (w * (0.30 + 0.26 * Math.sin(t)));
        float y1 = (float) (h * (0.24 + 0.18 * Math.cos(t * 0.8)));
        blobs.setShader(g1);
        canvas.save();
        canvas.translate(x1, y1);
        canvas.drawCircle(0, 0, r, blobs);
        canvas.restore();

        float x2 = (float) (w * (0.74 + 0.24 * Math.cos(t * 0.7)));
        float y2 = (float) (h * (0.72 + 0.20 * Math.sin(t * 0.9)));
        blobs.setShader(g2);
        canvas.save();
        canvas.translate(x2, y2);
        canvas.drawCircle(0, 0, r * 0.8f, blobs);
        canvas.restore();
    }
}
