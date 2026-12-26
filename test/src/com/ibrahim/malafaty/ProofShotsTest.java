package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;

import java.io.File;
import java.io.FileOutputStream;

/** Renders the screens the owner asked to see, as one set of images for the proof file. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ProofShotsTest {

    private static final int W = 1080, H = 2340;

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    private void save(Bitmap bmp, String name) throws Exception {
        File dir = new File("/workspace/shots/proof");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private Bitmap render(View decor) {
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        return bmp;
    }

    @Test
    public void settingsFullPage() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setThemeId(c, "cosmos");
        Prefs.setNightMode(c, "dark");
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        View content = a.findViewById(android.R.id.content);
        android.widget.ScrollView sv = find(content, android.widget.ScrollView.class);
        if (sv == null) throw new AssertionError("no scroll view in settings");
        View page = sv.getChildAt(0);
        // measure the whole page, not just the visible part, so every row is in the picture
        page.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = page.getMeasuredHeight();
        page.layout(0, 0, W, h);
        Bitmap bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(0xFF101418);
        page.draw(canvas);
        save(bmp, "settings_full");
        a.finish();
    }

    @Test
    public void themeScreenBothModes() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setThemeId(c, "cosmos");
        Prefs.setNightMode(c, "light");
        Activity light = Robolectric.buildActivity(ThemeActivity.class).setup().get();
        idle();
        save(render(light.getWindow().getDecorView()), "themes_light");
        light.finish();
        Prefs.setNightMode(c, "dark");
        Activity dark = Robolectric.buildActivity(ThemeActivity.class).setup().get();
        idle();
        save(render(dark.getWindow().getDecorView()), "themes_dark");
        dark.finish();
        Prefs.setNightMode(c, "auto");
    }

    @Test
    public void viewerChooserDialog() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setThemeId(c, "cosmos");
        Prefs.setNightMode(c, "dark");
        Prefs.setViewerFor(c, "image", "");
        File dir = new File(android.os.Environment.getExternalStorageDirectory(), "proof");
        dir.mkdirs();
        Bitmap photo = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888);
        Canvas pc = new Canvas(photo);
        pc.drawColor(0xFF2E7D8A);
        android.graphics.Paint p = new android.graphics.Paint();
        p.setColor(0xFFFFD166);
        pc.drawCircle(200, 150, 90, p);
        File f = new File(dir, "photo.png");
        try (FileOutputStream out = new FileOutputStream(f)) { photo.compress(Bitmap.CompressFormat.PNG, 100, out); }

        Intent i = new Intent(RuntimeEnvironment.getApplication(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, dir.getAbsolutePath());
        i.putExtra(BrowserActivity.EXTRA_TITLE, S.t("title_phone_files"));
        Activity a = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
        idle();
        View decor = a.getWindow().getDecorView();
        Bitmap behind = render(decor);

        // open the picture: the app must ask which viewer to use the first time
        android.widget.GridView grid = find(decor, android.widget.GridView.class);
        if (grid != null && grid.getAdapter() != null && grid.getAdapter().getCount() > 0) {
            grid.performItemClick(grid.getChildAt(0), 0, grid.getAdapter().getItemId(0));
        } else {
            android.widget.ListView list = find(decor, android.widget.ListView.class);
            if (list != null && list.getAdapter() != null && list.getAdapter().getCount() > 0)
                list.performItemClick(list.getChildAt(0), 0, list.getAdapter().getItemId(0));
        }
        idle();
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        if (d == null || !d.isShowing()) throw new AssertionError("no viewer chooser dialog appeared");
        View dv = d.getWindow().getDecorView();
        dv.measure(View.MeasureSpec.makeMeasureSpec(Math.round(W * 0.86f), View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(H / 2, View.MeasureSpec.AT_MOST));
        dv.layout(0, 0, dv.getMeasuredWidth(), dv.getMeasuredHeight());
        Bitmap dialogBmp = Bitmap.createBitmap(dv.getMeasuredWidth(), dv.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        dv.draw(new Canvas(dialogBmp));

        Bitmap out = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas oc = new Canvas(out);
        oc.drawBitmap(behind, 0, 0, null);
        oc.drawColor(0x66000000);
        oc.drawBitmap(dialogBmp, (W - dialogBmp.getWidth()) / 2f, (H - dialogBmp.getHeight()) / 2f, null);
        save(out, "viewer_chooser");
        a.finish();
    }

    @Test
    public void homeInEnglish() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setLanguage(c, "en");
        S.setLang("en");
        Prefs.setThemeId(c, "cosmos");
        Prefs.setNightMode(c, "dark");
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        if (a.getActionBar() != null) a.getActionBar().hide();
        View decor = a.getWindow().getDecorView();
        hideBars(decor);
        waitForScan(decor, "used of");
        java.util.List<String> texts = new java.util.ArrayList<>();
        collectText(decor, texts);
        for (String t : texts) {
            if (t != null && t.contains("\u2026") && !t.equals(S.t("search_running")))
                throw new AssertionError("english screen still shows an ellipsis instead of a value: " + t);
        }
        boolean numbers = false;
        for (String t : texts) if (t != null && t.contains("used of") && t.matches(".*\\d.*")) numbers = true;
        if (!numbers) throw new AssertionError("storage card has no numbers in english: " + texts);
        save(render(decor), "home_en");
        a.finish();
        Prefs.setLanguage(c, "ar");
        S.setLang("ar");
    }

    @Test
    public void aboutScreen() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setThemeId(c, "cosmos");
        Prefs.setNightMode(c, "dark");
        Activity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
        idle();
        View decor = a.getWindow().getDecorView();
        hideBars(decor);
        java.util.List<String> texts = new java.util.ArrayList<>();
        collectText(decor, texts);
        String v = Ui.versionName(c);
        boolean ok = false;
        for (String t : texts) if (t != null && t.contains(v)) ok = true;
        if (!ok) throw new AssertionError("about screen does not show the package version " + v + ": " + texts);
        save(render(decor), "about");
        a.finish();
    }

    private void waitForScan(View decor, String marker) throws Exception {
        for (int i = 0; i < 120; i++) {
            idle();
            java.util.List<String> texts = new java.util.ArrayList<>();
            collectText(decor, texts);
            for (String t : texts) if (t != null && t.contains(marker)) return;
            Thread.sleep(25);
        }
        throw new AssertionError("the storage scan never finished: no text containing " + marker);
    }

    private void collectText(View v, java.util.List<String> out) {
        if (v instanceof android.widget.TextView) out.add(((android.widget.TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectText(g.getChildAt(i), out);
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends View> T find(View v, Class<T> cls) {
        if (cls.isInstance(v)) return (T) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                T r = find(g.getChildAt(i), cls);
                if (r != null) return r;
            }
        }
        return null;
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
