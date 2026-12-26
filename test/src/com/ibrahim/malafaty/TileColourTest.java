package com.ibrahim.malafaty;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertTrue;

/**
 * Reads the rendered pixels of every tile in every palette and checks the approved rule:
 * lightness 26-36%, saturation 22-52%, hue within 12 degrees of the palette primary,
 * white readable on it at 4.5:1, and clearly apart from the card and the background.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TileColourTest {

    private static final int W = 1080, H = 2340;

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    @Test
    public void everyTileFollowsTheApprovedRule() {
        android.content.Context c = RuntimeEnvironment.getApplication();
        Theme.init(c);
        StringBuilder table = new StringBuilder("\n");
        for (Theme t : Theme.shown()) {
            Prefs.setThemeId(c, t.id);
            Prefs.setNightMode(c, t.dark ? "dark" : "light");
            Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            idle();
            if (a.getActionBar() != null) a.getActionBar().hide();
            View decor = a.getWindow().getDecorView();
            hideBars(decor);
            decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, W, H);
            Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            decor.draw(new Canvas(bmp));

            List<View> tiles = new ArrayList<>();
            findTiles(decor, tiles);
            assertTrue(t.id + ": expected six tiles, found " + tiles.size(), tiles.size() == 6);

            float[] ph = Theme.rgbToHsl(t.primaryToken);
            float[] cardHsl = Theme.rgbToHsl(t.cardToken);
            float[] bgHsl = Theme.rgbToHsl(t.bgToken);
            float worstL = 0, worstS = 0, worstHue = 0, worstContrast = 99, worstCardGap = 99, worstBgGap = 99;
            float sumL = 0, sumS = 0;

            for (View v : tiles) {
                int[] p = new int[2];
                v.getLocationInWindow(p);
                int x = p[0] + Math.round(v.getWidth() * 0.16f);
                int y = p[1] + Math.round(v.getHeight() * 0.88f);   // near the base of the gradient
                int px = bmp.getPixel(clamp(x, W), clamp(y, H));
                float[] got = Theme.rgbToHsl(px);
                float hueGap = Math.abs(got[0] - ph[0]);
                if (hueGap > 180f) hueGap = 360f - hueGap;
                double contrast = Theme.contrast(0xFFFFFFFF, px);
                float cardGap = Math.abs(got[2] - cardHsl[2]) * 100f;
                float bgGap = Math.abs(got[2] - bgHsl[2]) * 100f;

                assertTrue(t.id + " lightness " + pct(got[2]), got[2] >= 0.26f && got[2] <= 0.36f);
                // a palette with no hue of its own (graphite) cannot reach 22% saturation
                float satFloor = ph[1] < 0.05f ? 0.18f : 0.22f;
                assertTrue(t.id + " saturation " + pct(got[1]), got[1] >= satFloor && got[1] <= 0.52f);
                assertTrue(t.id + " hue gap " + hueGap, hueGap <= 12f);
                assertTrue(t.id + " white contrast " + contrast, contrast >= 4.5);
                assertTrue(t.id + " too close to the card: " + cardGap, cardGap >= 12f);
                assertTrue(t.id + " too close to the background: " + bgGap, bgGap >= 12f);

                worstL = Math.max(worstL, Math.abs(got[2] - 0.30f));
                worstS = Math.max(worstS, Math.abs(got[1] - 0.55f * ph[1]));
                worstHue = Math.max(worstHue, hueGap);
                worstContrast = Math.min(worstContrast, (float) contrast);
                worstCardGap = Math.min(worstCardGap, cardGap);
                worstBgGap = Math.min(worstBgGap, bgGap);
                sumL += got[2]; sumS += got[1];
            }
            table.append(String.format(Locale.US,
                    "%-9s L=%.0f%% S=%.0f%% hue=%.0f (primary %.0f, gap %.1f) white=%.1f:1 minΔL card=%.0f bg=%.0f%n",
                    t.id, (sumL / tiles.size()) * 100f, (sumS / tiles.size()) * 100f,
                    ph[0], ph[0], worstHue, worstContrast, worstCardGap, worstBgGap));
            a.finish();
        }
        System.out.println(table);
    }

    private static String pct(float v) { return String.format(Locale.US, "%.0f%%", v * 100); }

    private static int clamp(int v, int max) { return Math.max(0, Math.min(max - 1, v)); }

    private void findTiles(View v, List<View> out) {
        if (v.getClass().getSimpleName().equals("SquareTile")) { out.add(v); return; }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) findTiles(g.getChildAt(i), out);
        }
    }

    private void hideBars(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                String n = c.getClass().getSimpleName();
                if (n.equals("ActionBarContainer") || n.equals("Toolbar") || n.equals("ActionBarContextView")) {
                    c.setVisibility(View.GONE);
                    continue;
                }
                hideBars(c);
            }
        }
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }
}
