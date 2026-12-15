package com.hima.files;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;

/**
 * The light glass treatment every surface uses: a translucent fill of the theme colour, a soft sheen
 * that fades downward, and a thin bright border. It is the same recipe COLTON uses, so the two apps
 * look alike, which is what he asked for twice.
 *
 * The numbers are here once and tests/fit.py reads them from this file, so a preview image and the
 * app cannot drift apart.
 */
public final class Glass {

    /**
     * One knob for how heavy the glass feels. 1.0 is the current look; a single edit here makes every
     * surface lighter or heavier together (0.8 softer, 1.2 heavier), and the preview renderer follows
     * because it reads these numbers from this file.
     */
    public static final float WEIGHT = 1.0f;

    /** Card fill opacity, sheen strength at the top edge, border strength. */
    public static final float CARD_ALPHA = 0.66f;
    public static final float CARD_SHEEN = 0.12f;
    public static final float CARD_BORDER = 0.20f;

    /** Tiles are a bit more solid and glossier, like COLTON's colour swatches. */
    public static final float TILE_ALPHA = 0.72f;
    public static final float TILE_SHEEN = 0.16f;
    public static final float TILE_BORDER = 0.30f;

    private Glass() {}

    public static Drawable surface(Context c, int base, float radiusDp, float fillAlpha, float sheen, float border) {
        // WEIGHT tilts the whole treatment at once: fills move away from 1, gloss and border scale.
        fillAlpha = 1f - (1f - fillAlpha) / WEIGHT;
        sheen *= WEIGHT;
        border *= WEIGHT;
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(Themes.withAlpha(base, Math.round(255 * fillAlpha)));
        fill.setCornerRadius(Ui.dp(c, radiusDp));

        GradientDrawable gloss = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Themes.withAlpha(Color.WHITE, Math.round(255 * sheen)),
                        Themes.withAlpha(Color.WHITE, Math.round(255 * sheen * 0.18f)),
                        Themes.withAlpha(Color.WHITE, 0)});
        gloss.setCornerRadius(Ui.dp(c, radiusDp));

        GradientDrawable edge = new GradientDrawable();
        edge.setColor(Color.TRANSPARENT);
        edge.setCornerRadius(Ui.dp(c, radiusDp));
        edge.setStroke(Math.max(1, Ui.dp(c, 0.8f)), Themes.withAlpha(Color.WHITE, Math.round(255 * border)));

        return new LayerDrawable(new Drawable[]{fill, gloss, edge});
    }

    public static Drawable card(Context c) {
        return surface(c, Themes.p.card, 18f, CARD_ALPHA, CARD_SHEEN, CARD_BORDER);
    }

    public static Drawable tile(Context c, int color) {
        return surface(c, color, 20f, TILE_ALPHA, TILE_SHEEN, TILE_BORDER);
    }
}
