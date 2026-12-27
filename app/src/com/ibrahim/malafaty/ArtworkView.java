package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * The picture behind the top card: the ridge at sunset, cropped to fill whatever shape it is given,
 * with a scrim along the bottom so the name underneath stays readable in every theme.
 */
class ArtworkView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint scrim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap bitmap;
    private int from, to;
    private float radius;

    ArtworkView(Context c, Bitmap b, int scrimFrom, int scrimTo, float radiusDp) {
        super(c);
        this.bitmap = b;
        this.from = scrimFrom;
        this.to = scrimTo;
        this.radius = Ui.dp(c, radiusDp);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    void setBitmap(Bitmap b) {
        this.bitmap = b;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        android.graphics.Path clip = new android.graphics.Path();
        clip.addRoundRect(new RectF(0, 0, w, h), radius, radius, android.graphics.Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        if (bitmap != null) {
            float scale = Math.max(w / (float) bitmap.getWidth(), h / (float) bitmap.getHeight());
            float dw = bitmap.getWidth() * scale, dh = bitmap.getHeight() * scale;
            RectF dst = new RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f);
            c.drawBitmap(bitmap, null, dst, paint);
        } else {
            paint.setColor(0xFF6B2B1A);
            c.drawRect(0, 0, w, h, paint);
        }
        float start = h * 0.55f;
        scrim.setShader(new LinearGradient(0, start, 0, h,
                new int[]{from, to}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, start, w, h, scrim);
        scrim.setShader(null);
        c.restore();
    }
}
