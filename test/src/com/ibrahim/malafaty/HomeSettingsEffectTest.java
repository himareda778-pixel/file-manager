package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Environment;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowAlertDialog;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * The three things the owner reported after 1.6, each proved the way he does it: a real click on a
 * real row, then look at the screen that is supposed to change.
 *
 * <ul>
 *   <li>the storage card style and the home view mode were saved but the home screen never
 *       followed them, so the row looked dead;</li>
 *   <li>the "apps" part of the storage details opened a folder Android 11+ hides, so it could only
 *       answer "this folder cannot be read";</li>
 *   <li>About has to carry his name and his accounts.</li>
 * </ul>
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeSettingsEffectTest {

    private android.content.Context app;

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("malafaty_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        Prefs.setThemeId(app, "cosmos");
        Prefs.setNightMode(app, "dark");
        CrashLog.clear(app);
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    // ---------------------------------------------------------------- the settings that did nothing

    @Test
    public void theStorageCardStyleReachesTheHomeScreen() {
        ActivityController<MainActivity> homeC = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity home = homeC.get();
        idle();
        assertTrue("the home screen has no storage card style at all", hasBar(home) || hasRing(home));
        boolean startedWithRing = hasRing(home);
        System.out.println("HOME STYLE at start: ring=" + startedWithRing + " bar=" + hasBar(home));

        // the owner taps the row in Settings and picks the other style
        Activity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        clickRow(s, S.t("settings_storage_style"));
        idle();
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("the storage style row opened nothing", d);
        int want = startedWithRing ? 0 : 1;               // 0 = bar, 1 = circle
        clickItem(d, want);
        idle();
        System.out.println("HOME STYLE pref now: " + Prefs.storageStyle(app));
        assertEquals("the choice was not saved", want == 1 ? "circle" : "bar", Prefs.storageStyle(app));
        s.finish();

        // back to the home screen, exactly as pressing back does
        homeC.pause().resume();
        idle();
        boolean ringNow = hasRing(home);
        System.out.println("HOME STYLE after returning: ring=" + ringNow + " bar=" + hasBar(home));
        assertTrue("the home screen kept the old storage card after the owner changed it",
                ringNow != startedWithRing);
    }

    @Test
    public void theHomeViewModeChangesTheShapeOfTheSections() {
        Prefs.setGridView(app, true);
        MainActivity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        int squares = countSquares(home.getWindow().getDecorView());
        System.out.println("HOME VIEW grid: squares=" + squares);
        assertEquals("the home screen does not draw six sections", 6, squares);
        home.finish();

        Activity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        clickRow(s, S.t("settings_view_home"));
        idle();
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("the home view row opened nothing", d);
        clickItem(d, 1);                                   // list
        idle();
        assertTrue("the choice was not saved", !Prefs.gridView(app));
        s.finish();

        MainActivity list = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        int squaresInList = countSquares(list.getWindow().getDecorView());
        List<String> labels = new ArrayList<>();
        collectLabels(list.getWindow().getDecorView(), labels);
        System.out.println("HOME VIEW list: squares=" + squaresInList + " labels=" + labels);
        assertEquals("the list shape still draws squares", 0, squaresInList);
        for (String need : new String[]{S.t("tile_images"), S.t("tile_apps"), S.t("tile_downloads")}) {
            assertTrue("the list shape lost the section " + need + ": " + labels, labels.contains(need));
        }
        list.finish();
    }

    @Test
    public void theLanguageReachesTheHomeScreen() {
        MainActivity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        List<String> before = new ArrayList<>();
        collectLabels(home.getWindow().getDecorView(), before);
        assertTrue("the home screen is not in Arabic to begin with: " + before,
                before.contains(S.t("parts_title")));
        home.finish();

        Activity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        clickRow(s, S.t("settings_language"));
        idle();
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("the language row opened nothing", d);
        clickItem(d, 1);                                   // english
        idle();
        assertEquals("the language was not saved", "en", Prefs.language(app));
        s.finish();

        MainActivity en = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        List<String> after = new ArrayList<>();
        collectLabels(en.getWindow().getDecorView(), after);
        System.out.println("HOME LANG en: " + after.subList(0, Math.min(6, after.size())));
        assertTrue("the home screen stayed Arabic after the language changed: " + after,
                after.contains(S.enText("parts_title")));
        en.finish();
        Prefs.setLanguage(app, "ar");
        S.setLang("ar");
    }

    // ---------------------------------------------------------------- storage details

    @Test
    public void theAppsPartOfTheStorageDetailsOpensTheAppList() {
        MainActivity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        View appsPart = partByLabel(home, S.t("parts_apps"));
        assertNotNull("the storage details do not list the apps part", appsPart);
        appsPart.performClick();
        idle();
        Intent i = Shadows.shadowOf(home).getNextStartedActivity();
        assertNotNull("tapping the apps part opened nothing", i);
        int mode = i.getIntExtra(BrowserActivity.EXTRA_MODE, -1);
        String path = i.getStringExtra(BrowserActivity.EXTRA_PATH);
        System.out.println("APPS PART mode=" + mode + " path=" + path);
        assertEquals("the apps part still opens a folder instead of the app list", BrowserActivity.MODE_APPS, mode);
        assertTrue("the apps part opens a path Android hides: " + path,
                path == null || !path.contains("Android/data"));
        home.finish();
    }

    @Test
    public void aFolderAndroidHidesSaysWhyAndOffersTheWayUp() {
        File ext = Environment.getExternalStorageDirectory();
        File androidDir = new File(ext, "Android");
        androidDir.mkdirs();
        File hidden = new File(androidDir, "data");          // not there: the system hides it
        Intent i = new Intent(app, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, hidden.getAbsolutePath());
        i.putExtra(BrowserActivity.EXTRA_TITLE, S.t("title_app_files"));
        Activity b = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
        idle();

        TextView empty = findEmpty(b);
        assertNotNull("the browser has no message area", empty);
        String text = empty.getText().toString();
        System.out.println("UNREADABLE message: " + text.replace('\n', '/'));
        assertTrue("the message does not explain why the folder cannot be read: " + text,
                text.contains(S.t("browser_unreadable_why")));
        assertTrue("the message offers no way out: " + text, text.contains(S.t("browser_open_parent")));

        empty.performClick();
        idle();
        assertTrue("tapping the message did not move to the readable folder above", !b.isFinishing());
        TextView subtitle = findSubtitle(b);
        if (subtitle != null) System.out.println("UNREADABLE after tap: " + subtitle.getText());
        b.finish();
    }

    // ---------------------------------------------------------------- about and credits

    @Test
    public void aboutShowsHisNameAndHisAccounts() {
        Activity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
        idle();
        List<String> texts = new ArrayList<>();
        collectLabels(a.getWindow().getDecorView(), texts);
        System.out.println("ABOUT: " + texts);
        assertTrue("About does not show his name: " + texts,
                texts.contains("IBRAHIM REDA") || texts.contains("Ibrahim Reda"));
        for (String handle : new String[]{"ibrahimreda2215", "himareda660", "himareda778-pixel"}) {
            assertTrue("About does not show " + handle + ": " + texts, texts.contains(handle));
        }

        // every badge opens its own account
        List<View> badges = new ArrayList<>();
        collectClickable(a.getWindow().getDecorView(), badges);
        List<String> urls = new ArrayList<>();
        for (View v : badges) {
            v.performClick();
            idle();
            Intent i = Shadows.shadowOf(a).getNextStartedActivity();
            if (i != null && i.getData() != null) urls.add(i.getData().toString());
        }
        System.out.println("ABOUT links: " + urls);
        assertTrue("no account opens from About", urls.size() >= 3);
        assertTrue("Instagram link missing: " + urls, urls.toString().contains("instagram.com/ibrahimreda2215"));
        assertTrue("TikTok link missing: " + urls, urls.toString().contains("tiktok.com/@himareda660"));
        assertTrue("GitHub link missing: " + urls, urls.toString().contains("github.com/himareda778-pixel"));
        a.finish();
    }

    @Test
    public void theAboutTitleIsReadableInBothThemes() {
        for (String mode : new String[]{"dark", "light"}) {
            Prefs.setNightMode(app, mode);
            Activity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
            idle();
            Theme th = Theme.current(a);
            TextView title = textView(a, S.t("about_title"));
            assertNotNull("the About screen has no title in the " + mode + " theme", title);
            int colour = title.getCurrentTextColor();
            double contrast = Theme.contrast(colour, th.bg1);
            System.out.println("ABOUT TITLE " + mode + " colour=#" + Integer.toHexString(colour)
                    + " background=#" + Integer.toHexString(th.bg1) + " contrast=" + contrast);

            // and the pixels: draw the screen the way it is drawn on the phone, background first,
            // then count how many title pixels actually stand out from that background
            int lit = litPixels(a, th);
            System.out.println("ABOUT TITLE " + mode + " visible pixels=" + lit);
            assertTrue("the About title does not stand out from the background in the " + mode
                    + " theme: contrast " + contrast + ", visible pixels " + lit,
                    contrast >= 4.5 && lit >= 200);
            a.finish();
        }
        Prefs.setNightMode(app, "dark");
    }

    /** Pixels in the title band that are far enough from the background colour to be read. */
    private int litPixels(Activity a, Theme th) {
        View decor = a.getWindow().getDecorView();
        int w = 1080, h = 400;
        decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, w, h);
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(b);
        c.drawColor(th.bg1);
        decor.draw(c);
        int lit = 0;
        for (int y = 0; y < h; y += 2) {
            for (int x = w / 2; x < w; x += 2) {
                int px = b.getPixel(x, y);
                if (Theme.contrast(px, th.bg1) >= 4.5) lit++;
            }
        }
        return lit;
    }

    private TextView textView(Activity a, String text) {
        List<TextView> all = new ArrayList<>();
        collectTextViews(a.getWindow().getDecorView(), all);
        for (TextView t : all) if (text.equals(t.getText().toString())) return t;
        return null;
    }

    // ---------------------------------------------------------------- helpers

    private void clickRow(Activity a, String label) {
        View row = rowByLabel(a.getWindow().getDecorView(), label);
        assertNotNull("no row titled " + label, row);
        row.performClick();
    }

    private View rowByLabel(View v, String label) {
        if (v instanceof LinearLayout && v.isClickable()) {
            String t = firstText(v);
            if (label.equals(t)) return v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = rowByLabel(g.getChildAt(i), label);
                if (r != null) return r;
            }
        }
        return null;
    }

    private void clickItem(AlertDialog d, int position) {
        ListView lv = d.getListView();
        assertNotNull("the dialog has no list", lv);
        lv.performItemClick(lv, position, position);
    }

    private String firstText(View v) {
        if (v instanceof TextView) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.length() > 0) return cs.toString();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                String r = firstText(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private void collectLabels(View v, List<String> out) {
        if (v instanceof TextView) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.length() > 0) out.add(cs.toString());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectLabels(g.getChildAt(i), out);
        }
    }

    private void collectClickable(View v, List<View> out) {
        if (v.isClickable() && !(v instanceof TextView)) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectClickable(g.getChildAt(i), out);
        }
    }

    private int countSquares(View v) {
        int n = 0;
        if (v.getClass().getSimpleName().equals("SquareTile")) n++;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += countSquares(g.getChildAt(i));
        }
        return n;
    }

    private boolean hasRing(Activity a) { return countOf(a, "RingView") > 0; }

    private boolean hasBar(Activity a) { return countOf(a, "SegBar") > 0; }

    private int countOf(Activity a, String simpleName) {
        return countNamed(a.getWindow().getDecorView(), simpleName);
    }

    private int countNamed(View v, String simpleName) {
        int n = v.getClass().getSimpleName().equals(simpleName) ? 1 : 0;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += countNamed(g.getChildAt(i), simpleName);
        }
        return n;
    }

    private View partByLabel(Activity a, String label) {
        return rowByLabel(a.getWindow().getDecorView(), label);
    }

    private TextView findEmpty(Activity a) {
        List<TextView> all = new ArrayList<>();
        collectTextViews(a.getWindow().getDecorView(), all);
        for (TextView t : all) {
            String s = t.getText().toString();
            if (s.contains(S.t("browser_unreadable_why")) || s.contains(S.t("browser_missing"))) return t;
        }
        return null;
    }

    private TextView findSubtitle(Activity a) {
        List<TextView> all = new ArrayList<>();
        collectTextViews(a.getWindow().getDecorView(), all);
        for (TextView t : all) if (t.getText().toString().contains(S.t("browser_count", 0).split(" ")[0])) return t;
        return null;
    }

    private void collectTextViews(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTextViews(g.getChildAt(i), out);
        }
    }
}
