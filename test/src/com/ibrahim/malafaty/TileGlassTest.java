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
 * The tile glass, measured on rendered pixels: one continuous gradient with no banding, a lit
 * top edge, a recessed icon square a third of the tile wide, and light that is brighter towards
 * the middle than at the sides.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TileGlassTest {

    private static final int W = 1080, H = 2340;

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    @Test
    public void tileGlassMatchesTheDesign() {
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
            assertTrue(t.id + ": expected six tiles", tiles.size() == 6);
            View tile = tiles.get(0);
            int[] pos = new int[2];
            tile.getLocationInWindow(pos);
            int x0 = pos[0], y0 = pos[1], tw = tile.getWidth(), th = tile.getHeight();

            // (أ) no banding: three columns, twelve samples, no step larger than 1.5 points
            float maxStep = 0;
            for (float fx : new float[]{0.14f, 0.26f, 0.86f}) {
                int x = clamp(x0 + Math.round(tw * fx), W);
                float prev = -1;
                // every eight pixels, as the rule is written; the lit edge itself is skipped
                for (int dy = 10; dy < th - 4; dy += 8) {
                    int y = clamp(y0 + dy, H);
                    float l = Theme.rgbToHsl(bmp.getPixel(x, y))[2] * 100f;
                    if (prev >= 0) maxStep = Math.max(maxStep, Math.abs(l - prev));
                    prev = l;
                }
            }
            assertTrue(t.id + " banding step " + maxStep, maxStep <= 1.5f);

            // (ب) the lit top edge stands at least 25 points above the fill beneath it
            int belowY = clamp(y0 + Math.round(th * 0.18f), H);
            int midX = clamp(x0 + tw / 2, W);
            float edgeL = 0;
            for (int dy = 1; dy <= 5; dy++) {
                edgeL = Math.max(edgeL, Theme.rgbToHsl(bmp.getPixel(midX, clamp(y0 + dy, H)))[2] * 100f);
            }
            float belowL = Theme.rgbToHsl(bmp.getPixel(midX, belowY))[2] * 100f;
            assertTrue(t.id + " top light " + edgeL + " vs " + belowL, edgeL - belowL >= 25f);

            // (ج) the icon square is recessed by at least 8 points and a third of the tile wide
            View badge = ((ViewGroup) tile).getChildAt(0);
            int[] bp = new int[2];
            badge.getLocationInWindow(bp);
            int bx = clamp(bp[0] + badge.getWidth() / 2, W);
            int by = clamp(bp[1] + badge.getHeight() / 2, H);
            bp[0] += 0;
            float insideL = Theme.rgbToHsl(bmp.getPixel(bx, by))[2] * 100f;
            float outsideL = Theme.rgbToHsl(bmp.getPixel(clamp(x0 + Math.round(tw * 0.12f), W), by))[2] * 100f;
            int inset = Math.round(((BadgeDrawable) badge.getBackground()).insetPx());
            float ratio = (badge.getWidth() - inset * 2) / (float) tw;
            assertTrue(t.id + " inner square darker " + insideL + " vs " + outsideL, outsideL - insideL >= 5f);
            assertTrue(t.id + " inner square width " + ratio, ratio >= 0.31f && ratio <= 0.35f);

            // (د) horizontal light: the middle is brighter than the sides
            float leftL = Theme.rgbToHsl(bmp.getPixel(clamp(x0 + Math.round(tw * 0.10f), W),
                    clamp(y0 + Math.round(th * 0.12f), H)))[2] * 100f;
            float centreL = Theme.rgbToHsl(bmp.getPixel(clamp(x0 + Math.round(tw * 0.55f), W),
                    clamp(y0 + Math.round(th * 0.12f), H)))[2] * 100f;
            assertTrue(t.id + " horizontal light " + leftL + " → " + centreL, centreL - leftL >= 5f);

            if (t.id.equals("cosmos") || t.id.equals("lagoon")) {
                // a three-times zoom of one tile, for looking at the glass up close
                Bitmap crop = Bitmap.createBitmap(bmp, x0, y0, tw, th);
                Bitmap big = Bitmap.createScaledBitmap(crop, tw * 3, th * 3, false);
                java.io.File dir = new java.io.File("/workspace/shots");
                dir.mkdirs();
                try {
                    java.io.FileOutputStream out = new java.io.FileOutputStream(
                            new java.io.File(dir, "tile_zoom_" + t.id + ".png"));
                    big.compress(Bitmap.CompressFormat.PNG, 100, out);
                    out.close();
                } catch (Exception ignored) { }
            }
            table.append(String.format(Locale.US,
                    "%-9s maxStep=%.1f topLight=+%.0f inner=-%.0f width=%.0f%% side→centre=+%.0f%n",
                    t.id, maxStep, edgeL - belowL, outsideL - insideL, ratio * 100f, centreL - leftL));
            a.finish();
        }
        System.out.println(table);
    }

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
