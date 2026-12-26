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
 * The icon plate inside a tile: six points darker than the tile at its top and ten at its bottom,
 * never more than fifteen, no hard rectangle behind it, and a lit rim on the top edge only.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class IconPlateTest {

    private static final int W = 1080, H = 2340;

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    @Test
    public void iconPlateIsPressedInGently() {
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
            View plate = ((ViewGroup) tile).getChildAt(0);
            int[] tp = new int[2], pp = new int[2];
            tile.getLocationInWindow(tp);
            plate.getLocationInWindow(pp);
            // the view is bigger than the plate: the drawable reserves room for its shadow
            int inset = Math.round(((BadgeDrawable) plate.getBackground()).insetPx());
            pp[0] += inset; pp[1] += inset;
            int plateW = plate.getWidth() - inset * 2;
            int plateH = plate.getHeight() - inset * 2;
            int plateX = clamp(pp[0] + plateW / 2, W);
            int outsideX = clamp(tp[0] + Math.round(tile.getWidth() * 0.10f), W);

            // (أ) six points darker at the top of the plate, ten at the bottom
            int topY = clamp(pp[1] + 10, H);
            int bottomY = clamp(pp[1] + plateH - 6, H);
            float plateTopL = Theme.rgbToHsl(bmp.getPixel(plateX, topY))[2] * 100f;
            float fillTopL = tileFillAt(t, tp, tile, topY);
            float plateBottomL = Theme.rgbToHsl(bmp.getPixel(plateX, bottomY))[2] * 100f;
            float fillBottomL = tileFillAt(t, tp, tile, bottomY);
            float dTop = fillTopL - plateTopL;
            float dBottom = fillBottomL - plateBottomL;
            assertTrue(t.id + " plate top delta " + dTop, Math.abs(dTop - 6f) <= 2.5f);
            assertTrue(t.id + " plate bottom delta " + dBottom, Math.abs(dBottom - 10f) <= 2.5f);

            // (ب) nothing inside the plate is more than fifteen points darker than the tile
            float worst = 0;
            for (int x = pp[0] + 6; x < pp[0] + plateW - 6; x += 4) {
                for (int y = pp[1] + 4; y < pp[1] + plateH - 4; y += 4) {
                    float inside = Theme.rgbToHsl(bmp.getPixel(clamp(x, W), clamp(y, H)))[2] * 100f;
                    float outside = tileFillAt(t, tp, tile, y);
                    if (inside > outside) continue;              // the icon itself is white
                    worst = Math.max(worst, outside - inside);
                }
            }
            assertTrue(t.id + " plate too dark " + worst, worst <= 15f);

            // (ج) no hard rectangle: a scan above the plate must be smooth
            float maxJump = 0;
            float prev = -1;
            for (int x = tp[0] + 4; x < tp[0] + tile.getWidth() - 4; x += 2) {
                float l = Theme.rgbToHsl(bmp.getPixel(clamp(x, W), clamp(pp[1] - 30, H)))[2] * 100f;
                if (prev >= 0) maxJump = Math.max(maxJump, Math.abs(l - prev));
                prev = l;
            }
            assertTrue(t.id + " hard edge above the plate " + maxJump, maxJump <= 3f);

            // (د) the lit rim is on the top edge only
            float rimL = 0;
            for (int dy = 1; dy <= 4; dy++) rimL = Math.max(rimL, Theme.rgbToHsl(bmp.getPixel(plateX, clamp(pp[1] + dy, H)))[2] * 100f);
            float bottomRimL = Theme.rgbToHsl(bmp.getPixel(plateX, clamp(pp[1] + plateH - 2, H)))[2] * 100f;
            assertTrue(t.id + " no lit rim on top", rimL - plateTopL >= 4f);
            assertTrue(t.id + " lit rim should not be at the bottom", bottomRimL - plateBottomL <= 6f);

            if (t.id.equals("cosmos") || t.id.equals("lagoon")) {
                int cx = pp[0] + plateW / 2, cy = pp[1] + plateH / 2;
                int half = Math.round(plateW * 1.9f);
                int x1 = clamp(cx - half, W - 1), y1 = clamp(cy - half, H - 1);
                int w2 = Math.min(half * 2, W - x1), h2 = Math.min(half * 2, H - y1);
                Bitmap crop = Bitmap.createBitmap(bmp, x1, y1, w2, h2);
                Bitmap big = Bitmap.createScaledBitmap(crop, w2 * 5, h2 * 5, false);
                java.io.File dir = new java.io.File("/workspace/shots");
                dir.mkdirs();
                try {
                    java.io.FileOutputStream out = new java.io.FileOutputStream(
                            new java.io.File(dir, "plate_zoom5_" + t.id + ".png"));
                    big.compress(Bitmap.CompressFormat.PNG, 100, out);
                    out.close();
                } catch (Exception ignored) { }
            }
            table.append(String.format(Locale.US,
                    "%-9s plateTop=-%.1f plateBottom=-%.1f darkest=%.1f scanJump=%.1f rim=+%.1f bottomRim=+%.1f%n",
                    t.id, dTop, dBottom, worst, maxJump, rimL - plateTopL, bottomRimL - plateBottomL));
            a.finish();
        }
        System.out.println(table);
    }

    private static int clamp(int v, int max) { return Math.max(0, Math.min(max - 1, v)); }

    /** The tile's own fill at a given row: base colour plus the top wash, straight from Theme. */
    private static float tileFillAt(Theme t, int[] tilePos, View tile, int y) {
        float f = (y - tilePos[1]) / (float) tile.getHeight();
        f = Math.max(0f, Math.min(1f, f));
        int fill = Theme.mix(t.tileBase, 0xFFFFFFFF, 0.35f * (1f - f));
        return Theme.rgbToHsl(fill)[2] * 100f;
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
