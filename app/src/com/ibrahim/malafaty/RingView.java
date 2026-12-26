package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.View;

/** Circular usage chart with a percentage in the middle. */
public class RingView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pct = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cap = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float fraction = 0f;
    private String caption = "";

    public RingView(Context c) {
        super(c);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeCap(Paint.Cap.ROUND);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.ROUND);
        pct.setTextAlign(Paint.Align.CENTER);
        pct.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        cap.setTextAlign(Paint.Align.CENTER);
    }

    public void setColors(int trackColor, int arcColor, int textColor, int capColor) {
        track.setColor(trackColor);
        arc.setColor(arcColor);
        pct.setColor(textColor);
        cap.setColor(capColor);
        invalidate();
    }

    public void setFraction(float f) {
        fraction = Math.max(0f, Math.min(1f, f));
        invalidate();
    }

    public void setCaption(String s) { caption = s; invalidate(); }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        float stroke = w * 0.105f;
        track.setStrokeWidth(stroke);
        arc.setStrokeWidth(stroke);
        float pad = stroke / 2f + w * 0.03f;
        oval.set(pad, pad, w - pad, h - pad);
        canvas.drawArc(oval, 0, 360, false, track);
        if (fraction > 0.001f) {
            canvas.drawArc(oval, -90, 360 * fraction, false, arc);
        }
        pct.setTextSize(w * 0.235f);
        float cy = h / 2f - (caption.isEmpty() ? 0 : h * 0.02f);
        canvas.drawText(Math.round(fraction * 100) + "%", w / 2f, cy + pct.getTextSize() * 0.35f, pct);
        if (!caption.isEmpty()) {
            cap.setTextSize(w * 0.115f);
            canvas.drawText(caption, w / 2f, cy + pct.getTextSize() * 0.35f + cap.getTextSize() * 1.35f, cap);
        }
    }
}
