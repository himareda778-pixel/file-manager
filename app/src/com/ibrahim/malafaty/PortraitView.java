package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * His picture in a round frame: the photograph is cropped to the circle, a warm vignette pulls the
 * eye to the face, and two rings sit around it, one thick in the sunset gold and one hairline
 * inside, the way a photograph is set into a frame rather than dropped on a page.
 */
class PortraitView extends View {

    private final Paint photo = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint vignette = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fallback = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint initials = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap bitmap;
    private int gold = 0xFFE3B268;

    PortraitView(Context c, Bitmap b, int gold) {
        super(c);
        this.bitmap = b;
        this.gold = gold;
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    void setBitmap(Bitmap b) {
        this.bitmap = b;
        invalidate();
    }

    private float dp(float v) {
        return Ui.dp(getContext(), v);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        float size = Math.min(w, h);
        float cx = w / 2f, cy = h / 2f;
        float r = size / 2f - dp(6);

        // the shadow the frame casts on the card
        ring.setStyle(Paint.Style.FILL);
        ring.setColor(0x33000000);
        ring.setShadowLayer(dp(10), 0, dp(3), 0x66000000);
        c.drawCircle(cx, cy + dp(1), r, ring);
        ring.clearShadowLayer();

        Path clip = new Path();
        clip.addCircle(cx, cy, r, Path.Direction.CW);
        c.save();
        c.clipPath(clip);

        if (bitmap != null) {
            float scale = Math.max((2 * r) / bitmap.getWidth(), (2 * r) / bitmap.getHeight());
            float dw = bitmap.getWidth() * scale, dh = bitmap.getHeight() * scale;
            RectF dst = new RectF(cx - dw / 2f, cy - dh / 2f, cx + dw / 2f, cy + dh / 2f);
            c.drawBitmap(bitmap, null, dst, photo);
        } else {
            fallback.setColor(0xFF2A2118);
            c.drawCircle(cx, cy, r, fallback);
            initials.setColor(0xFFE3B268);
            initials.setTextAlign(Paint.Align.CENTER);
            initials.setTextSize(r * 0.7f);
            initials.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD));
            c.drawText("IR", cx, cy + r * 0.25f, initials);
        }

        // a warm vignette: the corners darken, the face keeps the light
        vignette.setShader(new RadialGradient(cx, cy - r * 0.15f, r * 1.12f,
                new int[]{0x00000000, 0x00000000, 0x66000000},
                new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, vignette);
        vignette.setShader(null);
        c.restore();

        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(dp(3));
        ring.setColor(gold);
        c.drawCircle(cx, cy, r, ring);
        ring.setStrokeWidth(dp(1));
        ring.setColor(0x55FFFFFF);
        c.drawCircle(cx, cy, r - dp(4.5f), ring);
    }
}
