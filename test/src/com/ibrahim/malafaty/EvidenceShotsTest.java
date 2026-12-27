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
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowApplication;

import java.io.File;
import java.io.FileOutputStream;

/** Shots for the two permission states the owner asked to see. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EvidenceShotsTest {

    private static final int W = 1080, H = 2340;
    private final File dir = new File("/workspace/shots/evidence");

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        dir.mkdirs();
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private Bitmap render(Activity a) {
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        return bmp;
    }

    private void save(Bitmap b, String name) throws Exception {
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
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

    @Test
    public void sectionAsksForThePermissionWhenItIsMissing() throws Exception {
        ShadowApplication app = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        app.denyPermissions("android.permission.MANAGE_EXTERNAL_STORAGE",
                "android.permission.READ_MEDIA_IMAGES", "android.permission.PACKAGE_USAGE_STATS");
        StorageUtils.allFilesOverride = false;   // the state of a fresh install
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        if (a.getActionBar() != null) a.getActionBar().hide();
        hideBars(a.getWindow().getDecorView());
        for (int i = 0; i < 40; i++) { idle(); Thread.sleep(10); }
        // the first-run dialog comes first; dismiss it so the section's own dialog is the one shown
        android.app.Dialog first = ShadowAlertDialog.getLatestAlertDialog();
        if (first != null && first.isShowing()) { first.dismiss(); idle(); }

        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("openPart", int.class);
        m.setAccessible(true);
        m.invoke(a, 2);
        idle();
        android.app.Dialog d = ShadowAlertDialog.getLatestAlertDialog();
        if (d == null || !d.isShowing()) throw new AssertionError("no permission dialog appeared for a section");
        android.app.AlertDialog ad = ShadowAlertDialog.getLatestAlertDialog();
        String shown = describeDialog(ad);
        System.out.println("EVIDENCE dialog text: " + shown);
        StorageUtils.allFilesOverride = null;
        if (!shown.contains("كل الملفات")) throw new AssertionError("the section dialog does not ask for all files access: " + shown);
        View dv = d.getWindow().getDecorView();
        dv.measure(View.MeasureSpec.makeMeasureSpec(Math.round(W * 0.88f), View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(H / 2, View.MeasureSpec.AT_MOST));
        dv.layout(0, 0, dv.getMeasuredWidth(), dv.getMeasuredHeight());
        Bitmap dlg = Bitmap.createBitmap(dv.getMeasuredWidth(), dv.getMeasuredHeight(), Bitmap.Config.ARGB_8888);
        dv.draw(new Canvas(dlg));

        Bitmap out = render(a);
        Canvas oc = new Canvas(out);
        oc.drawColor(0x66000000);
        oc.drawBitmap(dlg, (W - dlg.getWidth()) / 2f, (H - dlg.getHeight()) / 2f, null);
        save(out, "no_permission_section_dialog");
        a.finish();
    }

    private String describeDialog(android.app.AlertDialog d) {
        StringBuilder sb = new StringBuilder();
        try {
            View v = d.getWindow().getDecorView();
            collectText(v, sb);
        } catch (Throwable ignored) { }
        return sb.toString();
    }

    private void collectText(View v, StringBuilder sb) {
        if (v instanceof android.widget.TextView) sb.append(((android.widget.TextView) v).getText()).append(" | ");
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectText(g.getChildAt(i), sb);
        }
    }

    @Test
    public void sectionShowsItsFilesWhenOpened() throws Exception {
        // a folder with real files, opened the way the section opens it
        java.io.File dir2 = new java.io.File(android.os.Environment.getExternalStorageDirectory(), "Android");
        dir2.mkdirs();
        for (String name : new String[]{"data", "obb", "media", "AndroidManifest.xml"}) {
            java.io.File f = new java.io.File(dir2, name);
            if (name.contains(".")) {
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) { out.write("demo".getBytes("UTF-8")); }
            } else f.mkdirs();
        }
        android.content.Intent i = new android.content.Intent(RuntimeEnvironment.getApplication(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, dir2.getAbsolutePath());
        i.putExtra(BrowserActivity.EXTRA_TITLE, S.t("title_system_files"));
        Activity a = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
        idle();
        if (a.getActionBar() != null) a.getActionBar().hide();
        hideBars(a.getWindow().getDecorView());
        for (int k = 0; k < 30; k++) { idle(); Thread.sleep(10); }
        int items = adapterCount(a.getWindow().getDecorView());
        java.util.List<FileItem> direct = MediaRepo.dir(RuntimeEnvironment.getApplication(), dir2, true);
        System.out.println("EVIDENCE direct listing=" + direct.size());
        System.out.println("EVIDENCE folder items=" + items + " path=" + dir2.getAbsolutePath());
        if (items < 4) throw new AssertionError("the opened folder shows " + items + " items, expected 4");
        save(render(a), "section_opened_folder");
        a.finish();
    }

    private int adapterCount(View v) {
        if (v instanceof android.widget.ListView) {
            android.widget.ListAdapter ad = ((android.widget.ListView) v).getAdapter();
            if (ad != null) return ad.getCount();
        }
        if (v instanceof android.widget.GridView) {
            android.widget.ListAdapter ad = ((android.widget.GridView) v).getAdapter();
            if (ad != null) return ad.getCount();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int k = 0; k < g.getChildCount(); k++) {
                int r = adapterCount(g.getChildAt(k));
                if (r > 0) return r;
            }
        }
        return 0;
    }

    private android.widget.ListView findList(View v) {
        if (v instanceof android.widget.ListView) return (android.widget.ListView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int k = 0; k < g.getChildCount(); k++) {
                android.widget.ListView r = findList(g.getChildAt(k));
                if (r != null) return r;
            }
        }
        return null;
    }

    @Test
    public void sectionsOpenWhenThePermissionIsGranted() throws Exception {
        // the same path the app takes when all-files access is there: the section opens its folder
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        if (a.getActionBar() != null) a.getActionBar().hide();
        hideBars(a.getWindow().getDecorView());
        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("openPartNow", int.class);
        m.setAccessible(true);
        m.invoke(a, 2);
        idle();
        android.content.Intent started = Shadows.shadowOf(a).getNextStartedActivity();
        System.out.println("EVIDENCE section intent: " + (started == null ? "none" : started.getComponent()));
        if (started == null) throw new AssertionError("the section did not open anything");
        save(render(a), "section_opened");
        a.finish();
    }
}
