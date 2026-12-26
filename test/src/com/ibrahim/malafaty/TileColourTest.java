package com.ibrahim.malafaty;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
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

import static org.junit.Assert.assertTrue;

/**
 * The tiles and the cards must be the palette's Card token, not a brighter colour of their own.
 * Samples the rendered pixels and reports the lightness and saturation difference.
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
    public void tilesAndCardsStayOnTheCardToken() {
        android.content.Context c = RuntimeEnvironment.getApplication();
        Theme.init(c);
        StringBuilder report = new StringBuilder("\n");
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
            assertTrue(t.id + ": no tiles found", tiles.size() == 6);
            float[] cardHsl = hsl(t.cardToken);
            int n = 0;
            for (View v : tiles) {
                int[] p = new int[2];
                v.getLocationInWindow(p);
                // a point inside the tile but outside the icon badge
                int x = p[0] + Math.round(v.getWidth() * 0.16f);
                int y = p[1] + Math.round(v.getHeight() * 0.62f);   // below the sheen
                float[] got = hsl(bmp.getPixel(clamp(x, W), clamp(y, H)));
                float dL = Math.abs(got[2] - cardHsl[2]);
                float dS = Math.abs(got[1] - cardHsl[1]);
                report.append(String.format(java.util.Locale.US, "%s tile%d  ΔL=%.3f ΔS=%.3f%n", t.id, ++n, dL, dS));
                assertTrue(t.id + " tile " + n + " lightness off by " + dL, dL <= 0.06f);
                assertTrue(t.id + " tile " + n + " saturation off by " + dS, dS <= 0.06f);
            }
            a.finish();
        }
        System.out.println(report);
    }

    private static int clamp(int v, int max) { return Math.max(0, Math.min(max - 1, v)); }

    /** Proper HSL: [hue, saturation, lightness], each 0..1. */
    private static float[] hsl(int color) {
        float r = Color.red(color) / 255f, g = Color.green(color) / 255f, b = Color.blue(color) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        float l = (max + min) / 2f;
        float s = 0f;
        if (max != min) s = (max - min) / (1f - Math.abs(2f * l - 1f));
        return new float[]{0f, s, l};
    }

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
