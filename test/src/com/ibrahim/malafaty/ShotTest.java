package com.ibrahim.malafaty;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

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

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ShotTest {

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }


    private static final int W = 1080, H = 2340;

    private void shot(Activity a, String name) throws Exception {
        for (int i = 0; i < 6; i++) {
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(120);
        }
        if (a.getActionBar() != null) a.getActionBar().hide();
        View decor = a.getWindow().getDecorView();
        hideBars(decor);
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        decor.draw(c);
        File dir = new File("/workspace/shots");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    @Test
    public void homeShot() throws Exception {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "home_plain");
    }

    @Test
    public void homeRtlShot() throws Exception {
        Ui.PREVIEW_RTL = true;
        try {
            android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
            Prefs.setNightMode(c, "dark");
            Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            shot(a, "home_rtl_dark");
            Prefs.setNightMode(c, "light");
            Activity b = Robolectric.buildActivity(MainActivity.class).setup().get();
            shot(b, "home_rtl_light");
            Prefs.setNightMode(c, "auto");
        } finally {
            Ui.PREVIEW_RTL = false;
        }
    }

    @Test
    public void settingsRtlShot() throws Exception {
        Ui.PREVIEW_RTL = true;
        try {
            Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
            shot(a, "settings_rtl");
        } finally {
            Ui.PREVIEW_RTL = false;
        }
    }

    @Test
    public void browserRtlShot() throws Exception {
        File dir = new File(android.os.Environment.getExternalStorageDirectory(), "rtldir");
        dir.mkdirs();
        String[] names = {"تقرير الأسرة.pdf", "صورة العائلة.jpg", "مقطع فيديو.mp4", "مستندات", "ملاحظاتي.txt", "أغنية.mp3"};
        for (String n : names) {
            File f = new File(dir, n);
            if (!f.exists()) { try (FileOutputStream o = new FileOutputStream(f)) { o.write(new byte[1024 * 300]); } }
        }
        Ui.PREVIEW_RTL = true;
        try {
            android.content.Intent i = new android.content.Intent(
                    org.robolectric.RuntimeEnvironment.getApplication(), BrowserActivity.class);
            i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
            i.putExtra(BrowserActivity.EXTRA_PATH, dir.getAbsolutePath());
            i.putExtra(BrowserActivity.EXTRA_TITLE, "ملفات الهاتف");
            Activity a = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
            shot(a, "browser_rtl");
        } finally {
            Ui.PREVIEW_RTL = false;
        }
    }

    @Test
    public void homeLightShot() throws Exception {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        Prefs.setNightMode(c, "light");
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "home_light");
    }

    @Test
    public void homeDarkShot() throws Exception {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        Prefs.setNightMode(c, "dark");
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shot(a, "home_dark2");
        Prefs.setNightMode(c, "auto");
    }

    @Test
    public void dumpHomeBounds() {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        for (int i = 0; i < 6; i++) { Shadows.shadowOf(Looper.getMainLooper()).idle(); }
        if (a.getActionBar() != null) a.getActionBar().hide();
        View decor = a.getWindow().getDecorView();
        hideBars(decor);
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        StringBuilder sb = new StringBuilder();
        walk(decor, 0, sb);
        System.out.println(sb);
    }

    private void hideBars(View v) {
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                String n = c.getClass().getSimpleName();
                if (n.equals("ActionBarContainer") || n.equals("Toolbar") || n.equals("ActionBarContextView")) { c.setVisibility(View.GONE); continue; }
                hideBars(c);
            }
        }
    }

    private void walk(View v, int depth, StringBuilder sb) {
        if (depth > 8) return;
        String cls = v.getClass().getSimpleName();
        sb.append("  ".repeat(depth)).append(cls).append(" ").append(v.getLeft()).append(",").append(v.getTop())
          .append(" ").append(v.getWidth()).append("x").append(v.getHeight()).append("\n");
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), depth + 1, sb);
        }
    }

    @Test
    public void settingsShot() throws Exception {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shot(a, "settings");
    }

    @Test
    public void browserShot() throws Exception {
        File dir = new File(android.os.Environment.getExternalStorageDirectory(), "shotdir");
        dir.mkdirs();
        String[] names = {"تقرير.pdf", "صورة العائلة.jpg", "مقطع.mp4", "مجلد جديد", "notes.txt", "song.mp3"};
        for (String n : names) {
            File f = new File(dir, n);
            if (!f.exists()) { try (FileOutputStream o = new FileOutputStream(f)) { o.write(new byte[1024 * 300]); } }
        }
        android.content.Intent i = new android.content.Intent(
                org.robolectric.RuntimeEnvironment.getApplication(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, dir.getAbsolutePath());
        i.putExtra(BrowserActivity.EXTRA_TITLE, "ملفات الهاتف");
        Activity a = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
        shot(a, "browser_list");
    }

    @Test
    public void trashShot() throws Exception {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        FileOps.emptyTrash(c);
        File f = new File(android.os.Environment.getExternalStorageDirectory(), "قديم.jpg");
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(new byte[1024 * 900]); }
        FileOps.moveToTrash(c, f);
        Activity a = Robolectric.buildActivity(TrashActivity.class).setup().get();
        shot(a, "trash");
    }

    @Test
    public void aboutShot() throws Exception {
        Activity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
        shot(a, "about");
    }
}
