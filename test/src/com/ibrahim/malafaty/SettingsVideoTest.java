package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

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
import java.util.ArrayList;
import java.util.List;

/**
 * A frame-by-frame recording of the settings screen: open it, scroll to the last rows, tap every row,
 * switch the language, switch the palette, and come back to the home screen. 12 frames a second,
 * played back at 24, so the walkthrough is real motion and not a slideshow.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsVideoTest {

    private static final int W = 1080, H = 2340;
    private final File dir = new File("/workspace/shots/video");
    private int frame = 0;

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        dir.mkdirs();
        for (File f : dir.listFiles()) f.delete();
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), "ar");
        S.setLang("ar");
        // the emulated phone: 128 GiB volume, a 105 GB partition, 60 GB free, so the card is not zeroes
        long block = 4096, partition = 112_742_891_520L, free = 60_000_000_000L;
        org.robolectric.shadows.ShadowStorageStatsManager ssm = Shadows.shadowOf(
                (android.app.usage.StorageStatsManager) RuntimeEnvironment.getApplication()
                        .getSystemService(android.content.Context.STORAGE_STATS_SERVICE));
        ssm.setStorageDeviceFreeAndTotalBytes(android.os.storage.StorageManager.UUID_DEFAULT, free, 137_438_953_472L);
        java.io.File ext = android.os.Environment.getExternalStorageDirectory();
        org.robolectric.shadows.ShadowStatFs.registerStats(ext, (int) (partition / block), (int) block, (int) (free / block));
        org.robolectric.shadows.ShadowStatFs.registerStats(ext.getAbsolutePath(), (int) (partition / block), (int) block, (int) (free / block));
    }

    private void idle() {
        for (int i = 0; i < 4; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private Bitmap render(Activity a) {
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.RGB_565);
        decor.draw(new Canvas(bmp));
        return bmp;
    }

    private void grab(Activity a) throws Exception {
        Bitmap b = render(a);
        try (FileOutputStream out = new FileOutputStream(new File(dir, String.format("v%04d.jpg", frame++)))) {
            b.compress(Bitmap.CompressFormat.JPEG, 88, out);
        }
    }

    private void hold(Activity a, int frames) throws Exception {
        for (int i = 0; i < frames; i++) { idle(); grab(a); }
    }

    private void scrollTo(Activity a, ScrollView sv, int y) { sv.scrollTo(0, y); idle(); }

    @Test
    public void recordTheWholeSettingsWalkthrough() throws Exception {
        Activity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        if (home.getActionBar() != null) home.getActionBar().hide();
        hideBars(home.getWindow().getDecorView());
        for (int i = 0; i < 40; i++) { idle(); Thread.sleep(15); }
        hold(home, 36);                                   // 3s on the home screen

        Activity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        hideBars(s.getWindow().getDecorView());
        hold(s, 36);                                      // settings open at the top

        ScrollView sv = find(s.getWindow().getDecorView(), ScrollView.class);
        int max = Math.max(0, sv.getChildAt(0).getHeight() - sv.getHeight());
        for (int y = 0; y <= max; y += Math.max(1, max / 50)) {   // 3s scroll to the last row
            scrollTo(s, sv, y);
            grab(s);
        }
        scrollTo(s, sv, max);
        hold(s, 6);

        List<LinearLayout> rows = rows(s);
        for (LinearLayout row : rows) {
            row.performClick();
            idle();
            hold(s, 20);                                  // the row's dialog, held for a moment
            Dialog d = ShadowAlertDialog.getLatestAlertDialog();
            if (d != null && d.isShowing()) d.dismiss();
            idle();
            hold(s, 6);
        }
        if (s.isFinishing()) throw new AssertionError("settings closed itself during the recording");

        // language: Arabic -> English -> Arabic, without leaving the screen
        Prefs.setLanguage(s, "en"); S.setLang("en");
        Activity en = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle(); hideBars(en.getWindow().getDecorView());
        hold(en, 36);
        en.finish();
        Prefs.setLanguage(s, "ar"); S.setLang("ar");

        // palette: two other themes, then back
        for (String id : new String[]{"lagoon", "matrix", "cosmos"}) {
            Prefs.setThemeId(s, id);
            Activity t = Robolectric.buildActivity(SettingsActivity.class).setup().get();
            idle(); hideBars(t.getWindow().getDecorView());
            hold(t, 24);
            t.finish();
        }

        // back to the home screen, in the last palette
        Activity home2 = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        if (home2.getActionBar() != null) home2.getActionBar().hide();
        hideBars(home2.getWindow().getDecorView());
        hold(home2, 36);
        s.finish();
        home.finish();
        home2.finish();
        System.out.println("VIDEO frames=" + frame + " seconds=" + (frame / 12.0));
        if (frame < 540) throw new AssertionError("recording too short: " + frame + " frames");
    }

    private List<LinearLayout> rows(Activity a) {
        List<LinearLayout> out = new ArrayList<>();
        View content = a.findViewById(android.R.id.content);
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            View first = ((ViewGroup) content).getChildAt(0);
            if (first instanceof ViewGroup) collect((ViewGroup) first, out);
        }
        if (!out.isEmpty()) out.remove(0);
        return out;
    }

    private void collect(ViewGroup g, List<LinearLayout> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ViewGroup) collect((ViewGroup) v, out);
        }
        if (g instanceof LinearLayout && g.isClickable()
                && g.getChildCount() > 0 && !(g.getChildAt(0) instanceof android.widget.Switch)) out.add((LinearLayout) g);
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
}
