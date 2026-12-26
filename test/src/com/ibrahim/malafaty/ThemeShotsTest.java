package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** Renders the home screen once per palette, so every theme can be looked at. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ThemeShotsTest {

    private static final int W = 1080, H = 2340;

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    @Test
    public void everyPaletteOnHome() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Theme.init(c);
        String first = Prefs.themeId(c);
        for (Theme t : Theme.all()) {
            Prefs.setThemeId(c, t.id);
            Prefs.setNightMode(c, t.dark ? "dark" : "light");
            Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            shot(a, "palette_" + t.id);
            a.finish();
        }
        Prefs.setThemeId(c, first);
    }

    private void shot(Activity a, String name) throws Exception {
        for (int i = 0; i < 6; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(80);
        }
        if (a.getActionBar() != null) a.getActionBar().hide();
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        decor.draw(canvas);
        File dir = new File("/workspace/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
