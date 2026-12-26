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
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Steps the background animation and writes every frame, so the motion can be looked at
 * (and turned into a short recording) instead of guessed from code.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AnimationFramesTest {

    private static final int W = 1080, H = 2340, FRAMES = 120, FPS = 12;

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    @Test
    public void captureOneCycle() throws Exception {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        Prefs.setThemeId(c, "cosmos");
        Prefs.setNightMode(c, "dark");
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
        if (a.getActionBar() != null) a.getActionBar().hide();
        View decor = a.getWindow().getDecorView();
        hideBars(decor);
        BackgroundView bg = find(decor);
        if (bg == null) throw new AssertionError("no BackgroundView on the home screen");
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);

        File dir = new File("/workspace/shots/anim");
        dir.mkdirs();
        for (File old : dir.listFiles()) old.delete();

        for (int f = 0; f < FRAMES; f++) {
            bg.setPhase(f / (float) FRAMES);
            Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            decor.draw(new Canvas(bmp));
            try (FileOutputStream out = new FileOutputStream(new File(dir, String.format("frame_%03d.png", f)))) {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
        }
        // two seconds of drift must be visible, but still calm: measure it instead of eyeballing.
        // The cards cover part of the wash, so the motion is measured against the background that is
        // actually visible: render the same screen once with the bubbles switched off to get that mask.
        Bitmap first = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        bg.setPhase(0f);
        decor.draw(new Canvas(first));
        Bitmap later = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        bg.setPhase(2f / 26f);   // two seconds into the 26 second drift
        decor.draw(new Canvas(later));
        bg.setBubblesVisible(false);
        bg.setPhase(0f);
        Bitmap wash = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(wash));
        bg.setBubblesVisible(true);
        // and once with the wash itself hidden: what is left is the cards and text on top of it
        bg.setVisibility(View.INVISIBLE);
        Bitmap uiOnly = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(uiOnly));
        bg.setVisibility(View.VISIBLE);

        long sampled = 0, changed = 0, bgPixels = 0, bgChanged = 0;
        int maxDiff = 0;
        for (int y = 0; y < H; y += 2) {
            for (int x = 0; x < W; x += 2) {
                int p1 = first.getPixel(x, y), p2 = later.getPixel(x, y);
                sampled++;
                boolean isBg = wash.getPixel(x, y) != uiOnly.getPixel(x, y);
                if (isBg) bgPixels++;
                int d = Math.max(Math.abs(((p1 >> 16) & 255) - ((p2 >> 16) & 255)),
                        Math.max(Math.abs(((p1 >> 8) & 255) - ((p2 >> 8) & 255)),
                                Math.abs((p1 & 255) - (p2 & 255))));
                if (d >= 8) { changed++; if (isBg) bgChanged++; }
                if (d > maxDiff) maxDiff = d;
            }
        }
        double pct = 100.0 * changed / sampled;
        double bgPct = bgPixels == 0 ? 0 : 100.0 * bgChanged / bgPixels;
        System.out.println("ANIMATION frame=" + Math.round(pct) + "% of all pixels, "
                + Math.round(bgPct) + "% of the visible background ("
                + Math.round(100.0 * bgPixels / sampled) + "% of the screen is background), maxDiff="
                + maxDiff + "/255, bubbles=20 r=12-14dp 18-20dp/s alpha 8-12%");
        if (bgPct < 3.0) throw new AssertionError("motion invisible: only " + Math.round(bgPct) + "% of the visible background moved");
        if (maxDiff < 40) throw new AssertionError("motion too faint: max channel difference " + maxDiff + "/255");
        if (maxDiff > 62) throw new AssertionError("motion too strong: max channel difference " + maxDiff + "/255");

        // the animation must come from the current build: the approved tile colour has to be in the frame
        int tile = Theme.current(org.robolectric.RuntimeEnvironment.getApplication()).tileBase;
        int tileHits = 0;
        for (int y = 0; y < H; y += 3)
            for (int x = 0; x < W; x += 3) {
                int px = first.getPixel(x, y);
                if (Math.abs(((px >> 16) & 255) - ((tile >> 16) & 255)) <= 2
                        && Math.abs(((px >> 8) & 255) - ((tile >> 8) & 255)) <= 2
                        && Math.abs((px & 255) - (tile & 255)) <= 2) tileHits++;
            }
        System.out.printf("ANIMATION tile=%06X hits=%d%n", tile & 0xFFFFFF, tileHits);
        if (tileHits < 500) throw new AssertionError("frames do not carry the current tile colour " + Integer.toHexString(tile & 0xFFFFFF));

        // and the permission banner must not be on the home screen at all
        String perm = S.t("perm_all_files"), media = S.t("perm_media");
        java.util.List<String> texts = new java.util.ArrayList<>();
        collectText(decor, texts);
        for (String t : texts) {
            if (t != null && (t.equals(perm) || t.equals(media)))
                throw new AssertionError("permission banner is still on the home screen: " + t);
        }
        a.finish();
    }

    private void hideBars(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                String n = c.getClass().getSimpleName();
                if (n.equals("ActionBarContainer") || n.equals("Toolbar") || n.equals("ActionBarContextView")) { c.setVisibility(View.GONE); continue; }
                hideBars(c);
            }
        }
    }

    private BackgroundView find(View v) {
        if (v instanceof BackgroundView) return (BackgroundView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                BackgroundView r = find(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private void collectText(View v, java.util.List<String> out) {
        if (v instanceof android.widget.TextView) out.add(((android.widget.TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectText(g.getChildAt(i), out);
        }
    }
}
