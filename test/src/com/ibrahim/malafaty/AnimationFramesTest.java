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
        // the frame pair half a cycle apart must differ, otherwise the motion is invisible
        Bitmap first = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        bg.setPhase(0f);
        decor.draw(new Canvas(first));
        Bitmap half = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        bg.setPhase(0.5f);
        decor.draw(new Canvas(half));
        long diff = 0;
        for (int y = 0; y < H; y += 4)
            for (int x = 0; x < W; x += 4)
                if (first.getPixel(x, y) != half.getPixel(x, y)) diff++;
        if (diff < (W / 4) * (H / 4) / 4) throw new AssertionError("background barely moves: " + diff);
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
}
