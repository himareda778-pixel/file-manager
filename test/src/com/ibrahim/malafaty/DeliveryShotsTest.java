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

/** Shots and the settings walkthrough frames for the 1.0.11 delivery. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DeliveryShotsTest {

    private static final int W = 1080, H = 2340;
    private final File dir = new File("/workspace/shots/delivery");

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        dir.mkdirs();
        for (File f : dir.listFiles()) f.delete();
    }

    private void save(Bitmap bmp, String name) throws Exception {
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

    private void collectText(View v, List<String> out) {
        if (v instanceof android.widget.TextView) out.add(((android.widget.TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectText(g.getChildAt(i), out);
        }
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private Activity home(String lang) {
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), lang);
        S.setLang(lang);
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        if (a.getActionBar() != null) a.getActionBar().hide();
        hideBars(a.getWindow().getDecorView());
        for (int i = 0; i < 120; i++) {
            idle();
            if (a.findViewById(android.R.id.content) != null) {
                List<String> texts = new ArrayList<>();
                collectText(a.getWindow().getDecorView(), texts);
                boolean ready = false;
                for (String t : texts) if (t != null && (t.contains("مستخدمة") || t.contains("used of"))) ready = true;
                if (ready) break;
            }
            try { Thread.sleep(25); } catch (InterruptedException ignored) { }
        }
        return a;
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
    public void homeFullPageBothLanguages() throws Exception {
        for (String lang : new String[]{"ar", "en"}) {
            Activity a = home(lang);
            View decor = a.getWindow().getDecorView();
            Bitmap view = render(decor);
            save(view, "home_" + lang + "_viewport");
            // the whole page, top to bottom, including what is below the fold
            ScrollView sv = find(decor, ScrollView.class);
            if (sv != null && sv.getChildAt(0) != null) {
                View page = sv.getChildAt(0);
                page.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                int h = Math.max(page.getMeasuredHeight(), H);
                page.layout(0, 0, W, h);
                Bitmap full = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(full);
                c.drawColor(0xFF0A1218);
                page.draw(c);
                save(full, "home_" + lang + "_full");
            }
            a.finish();
        }
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), "ar");
        S.setLang("ar");
    }

    @Test
    public void searchPillSitsAtTheBottom() throws Exception {
        Activity a = home("ar");
        View decor = a.getWindow().getDecorView();
        Bitmap view = render(decor);
        // bottom 560px of the screen: where the pill has to be, next to the edge
        Bitmap bottom = Bitmap.createBitmap(view, 0, H - 560, W, 560);
        save(bottom, "search_bottom");
        View pill = findSearchPill(decor);
        if (pill == null) throw new AssertionError("no search pill on the home screen");
        int[] loc = new int[2];
        pill.getLocationOnScreen(loc);
        int gap = H - (loc[1] + pill.getHeight());
        System.out.println("SEARCH: pill bottom gap=" + gap + "px height=" + pill.getHeight()
                + " navBar=" + Ui.navBarHeight(a));
        if (gap > Ui.navBarHeight(a) + Ui.dp(a, 24) + 1)
            throw new AssertionError("the search pill is not pinned to the bottom: " + gap + "px of empty space under it");
        a.finish();
    }

    @Test
    public void settingsWalkthroughFrames() throws Exception {
        Activity a = home("ar");
        Bitmap homeShot = render(a.getWindow().getDecorView());
        a.finish();
        int f = 0;
        save(scale(homeShot, 0.5f), String.format("v%03d", f++));

        Activity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        hideBars(s.getWindow().getDecorView());
        save(scale(render(s.getWindow().getDecorView()), 0.5f), String.format("v%03d", f++));

        List<LinearLayout> rows = rows(s);
        for (LinearLayout row : rows) {
            row.performClick();
            idle();
            save(scale(render(s.getWindow().getDecorView()), 0.5f), String.format("v%03d", f++));
            Dialog d = ShadowAlertDialog.getLatestAlertDialog();
            if (d != null && d.isShowing()) d.dismiss();
            idle();
            if (s.isFinishing()) throw new AssertionError("settings closed itself during the walkthrough");
        }
        // finish with the language and the palette changed, still on the same screen
        Prefs.setLanguage(s, "en");
        S.setLang("en");
        Activity en = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        hideBars(en.getWindow().getDecorView());
        save(scale(render(en.getWindow().getDecorView()), 0.5f), String.format("v%03d", f++));
        en.finish();
        Prefs.setLanguage(s, "ar");
        S.setLang("ar");
        for (String id : new String[]{"lagoon", "matrix", "cosmos"}) {
            Prefs.setThemeId(s, id);
            Activity t = Robolectric.buildActivity(SettingsActivity.class).setup().get();
            idle();
            hideBars(t.getWindow().getDecorView());
            save(scale(render(t.getWindow().getDecorView()), 0.5f), String.format("v%03d", f++));
            t.finish();
        }
        s.finish();
        System.out.println("VIDEO frames=" + f);
    }

    private Bitmap scale(Bitmap b, float f) {
        return Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * f), Math.round(b.getHeight() * f), true);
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

    private View findSearchPill(View v) {
        if (v instanceof android.widget.TextView) {
            String t = ((android.widget.TextView) v).getText().toString();
            if (t.equals(S.t("search")) && v.getParent() instanceof View)
                return (View) v.getParent();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findSearchPill(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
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
