package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Environment;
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

/** More rendered screens: list view, trash with items, about, small screen, big font. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class VisualTest {

    private static final int W = 1080, H = 2340;

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Ui.PREVIEW_RTL = true;
    }

    @org.junit.After
    public void tearDown() {
        Ui.PREVIEW_RTL = false;
        S.setLang("ar");
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setStorageStyle(c, "bar");
        Prefs.setGridView(c, true);
        Prefs.setFontScale(c, 1f);
        Prefs.setLanguage(c, "ar");
    }

    private void shot(Activity a, String name) throws Exception {
        for (int i = 0; i < 6; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(80);
        }
        if (a.getActionBar() != null) a.getActionBar().hide();
        View decor = a.getWindow().getDecorView();
        hideBars(decor);
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        File dir = new File("/workspace/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private void hideBars(View v) {
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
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

    private File dir(String n) {
        File d = new File(Environment.getExternalStorageDirectory(), n);
        d.mkdirs();
        return d;
    }

    private void touch(File d, String name, int size) throws Exception {
        try (FileOutputStream o = new FileOutputStream(new File(d, name))) { o.write(new byte[size]); }
    }

    @Test
    public void listViewRtl() throws Exception {
        File d = dir("vislist");
        touch(d, "تقرير الأسرة.pdf", 4000);
        touch(d, "صورة العائلة.jpg", 250000);
        touch(d, "أغنية.mp3", 3400000);
        touch(d, "مقطع فيديو.mp4", 12000000);
        new File(d, "مستندات").mkdirs();
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setGridView(c, false);
        Intent i = new Intent(c, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, d.getAbsolutePath());
        i.putExtra(BrowserActivity.EXTRA_TITLE, "ملفات الهاتف");
        Activity a = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
        shot(a, "browser_list_rtl");
        Prefs.setGridView(c, true);
    }

    @Test
    public void trashWithItemsRtl() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        FileOps.emptyTrash(c);
        File d = dir("vistrash");
        touch(d, "قديم.jpg", 900000);
        touch(d, "ملف مهم.pdf", 120000);
        FileOps.moveToTrash(c, new File(d, "قديم.jpg"));
        FileOps.moveToTrash(c, new File(d, "ملف مهم.pdf"));
        Activity a = Robolectric.buildActivity(TrashActivity.class).setup().get();
        shot(a, "trash_items_rtl");
    }

    @Test
    public void viewerImageRtl() throws Exception {
        java.io.File f = new java.io.File(org.robolectric.RuntimeEnvironment.getApplication().getCacheDir(), "sample.png");
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(600, 400, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
        cv.drawColor(0xFF2E7D8A);
        android.graphics.Paint pt = new android.graphics.Paint();
        pt.setColor(0xFFFFD166);
        cv.drawCircle(300, 200, 120, pt);
        try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
        android.content.Intent i = new android.content.Intent(
                org.robolectric.RuntimeEnvironment.getApplication(), ViewerActivity.class);
        i.putExtra(ViewerActivity.EXTRA_PATH, f.getAbsolutePath());
        i.putExtra(ViewerActivity.EXTRA_MIME, "image/png");
        i.putExtra(ViewerActivity.EXTRA_NAME, "صورة تجربة.png");
        android.app.Activity a = Robolectric.buildActivity(ViewerActivity.class, i).setup().get();
        shot(a, "viewer_image");
    }

    @Test
    public void themeScreenRtl() throws Exception {
        Activity a = Robolectric.buildActivity(ThemeActivity.class).setup().get();
        shot(a, "themes_rtl");
    }

    @Test
    public void fontScreenRtl() throws Exception {
        Activity a = Robolectric.buildActivity(FontActivity.class).setup().get();
        shot(a, "font_rtl");
    }

    @Test
    public void searchScreenRtl() throws Exception {
        Activity a = Robolectric.buildActivity(SearchActivity.class).setup().get();
        shot(a, "search_rtl");
    }

    @Test
    public void settingsScreenRtl() throws Exception {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shot(a, "settings_new_rtl");
    }

    @Test
    public void homeEnglish() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setLanguage(c, "en");
        S.setLang("en");
        Ui.PREVIEW_RTL = false;
        try {
            Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            shot(a, "home_en");
            Activity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
            shot(s, "settings_en");
        } finally {
            Prefs.setLanguage(c, "ar");
            S.setLang("ar");
            Ui.PREVIEW_RTL = true;
        }
    }

    @Test
    public void homeCircleStyle() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setStorageStyle(c, "circle");
        try {
            Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            shot(a, "home_circle_rtl");
        } finally {
            Prefs.setStorageStyle(c, "bar");
        }
    }

    @Test
    public void aboutRtl() throws Exception {
        Activity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
        shot(a, "about_rtl");
    }

    @Test
    public void bigFontHome() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setFontScale(c, 1.25f);
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "home_bigfont_rtl");
        Prefs.setFontScale(c, 1f);
    }

    @Test
    @Config(qualifiers = "ar-rEG-ldrtl-w320dp-h570dp-mdpi")
    public void smallScreenHome() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        View decor = a.getWindow().getDecorView();
        if (a.getActionBar() != null) a.getActionBar().hide();
        hideBars(decor);
        decor.measure(View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(570, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 320, 570);
        Bitmap bmp = Bitmap.createBitmap(320, 570, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        File dir = new File("/workspace/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, "home_small_rtl.png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }
}
