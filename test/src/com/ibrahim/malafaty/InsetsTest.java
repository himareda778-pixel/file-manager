package com.ibrahim.malafaty;

import android.app.Activity;
import android.graphics.Insets;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Every screen takes its top and bottom space from the window's own insets, in one place. A phone
 * with a display cutout reports a taller safe area than the fixed status-bar height, and a phone
 * with a gesture bar reports a different bottom than the navigation-bar height; reading the fixed
 * numbers puts content under a hole or a bar, which is what the owner sees as "the app is broken".
 *
 * <p>These tests feed each screen a window with a notch and a gesture bar and check the padding
 * that comes out, so the check is the constraint the system imposes, not just "no exception".
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
public class InsetsTest {

    private static final String SRC = "/workspace/malafaty/app/src/com/ibrahim/malafaty";

    /** Every screen that draws content of its own. */
    private static final Class<?>[] SCREENS = {
            MainActivity.class, SettingsActivity.class, BrowserActivity.class, TrashActivity.class,
            AboutActivity.class, ThemeActivity.class, FontActivity.class, SearchActivity.class,
            ViewerActivity.class, LockActivity.class
    };

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    @Test
    public void everyScreenHasAViewThatOwnsItsInsets() {
        List<String> missing = new ArrayList<>();
        for (Class<?> c : SCREENS) {
            Activity a = build(c);
            View v = tagged(a.getWindow().getDecorView());
            System.out.println("INSETS " + c.getSimpleName() + " owner=" + (v == null ? "NONE" : v.getClass().getSimpleName()));
            if (v == null) missing.add(c.getSimpleName());
            a.finish();
        }
        assertTrue("screens that never call Ui.applyInsets: " + missing, missing.isEmpty());
    }

    @Test
    public void aCutoutAndAGestureBarReplaceTheFixedNumbers() {
        for (Class<?> c : SCREENS) {
            Activity a = build(c);
            View page = tagged(a.getWindow().getDecorView());
            assertNotNull(c.getSimpleName() + " has no insets owner", page);

            int fallbackTop = Ui.statusBarHeight(a), fallbackBottom = Ui.navBarHeight(a);
            int baseLeft = page.getPaddingLeft(), baseTop = page.getPaddingTop() - fallbackTop;
            int baseRight = page.getPaddingRight(), baseBottom = page.getPaddingBottom() - fallbackBottom;

            // a notch 120px tall above a 96px status bar, a 10px side inset and a 48px gesture bar
            page.dispatchApplyWindowInsets(window(10, 96, 12, 48, 120));
            int top = page.getPaddingTop(), bottom = page.getPaddingBottom();
            int left = page.getPaddingLeft(), right = page.getPaddingRight();
            System.out.println("INSETS " + c.getSimpleName() + " top " + baseTop + "->" + top
                    + " bottom " + baseBottom + "->" + bottom + " left " + left + " right " + right);

            assertEquals(c.getSimpleName() + " ignores the cutout: it keeps the status-bar height", baseTop + 120, top);
            assertEquals(c.getSimpleName() + " ignores the gesture bar", baseBottom + 48, bottom);
            assertEquals(c.getSimpleName() + " ignores the side inset", baseLeft + 10, left);
            assertEquals(c.getSimpleName() + " ignores the right inset", baseRight + 12, right);
            assertTrue(c.getSimpleName() + " lost its own content margin", baseTop >= 0 && baseLeft > 0);

            // the listener stays live: a second window with different numbers is followed too
            page.dispatchApplyWindowInsets(window(0, 60, 0, 0, 0));
            assertEquals(c.getSimpleName() + " keeps the old insets after a change", baseTop + 60, page.getPaddingTop());
            assertEquals(c.getSimpleName() + " keeps the old bottom inset", baseBottom, page.getPaddingBottom());
            a.finish();
        }
    }

    @Test
    public void theSearchCapsuleClearsTheGestureBar() {
        Activity a = build(MainActivity.class);
        List<View> tagged = new ArrayList<>();
        collectTagged(a.getWindow().getDecorView(), tagged);
        assertTrue("the home screen has only one insets owner: the pinned capsule was left out",
                tagged.size() >= 2);
        View capsule = null;
        for (View v : tagged) if (!insideScroll(v)) capsule = v;
        assertNotNull("no pinned capsule among the insets owners", capsule);

        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) capsule.getLayoutParams();
        int before = lp.bottomMargin;
        int fallback = Ui.navBarHeight(a);
        capsule.dispatchApplyWindowInsets(window(0, 80, 0, 60, 0));
        int after = ((ViewGroup.MarginLayoutParams) capsule.getLayoutParams()).bottomMargin;
        System.out.println("INSETS capsule bottom " + before + "->" + after + " fallback=" + fallback);
        assertEquals("the pinned capsule keeps the fixed navigation-bar height instead of the real inset",
                before - fallback + 60, after);
        a.finish();
    }

    private boolean insideScroll(View v) {
        android.view.ViewParent p = v.getParent();
        while (p != null) {
            if (p instanceof android.widget.ScrollView) return true;
            p = p.getParent();
        }
        return false;
    }

    @Test
    public void noScreenReadsTheFixedBarHeightsAnyMore() throws Exception {
        File root = new File(SRC);
        List<String> bad = new ArrayList<>();
        int callers = 0;
        for (File f : root.listFiles()) {
            if (f == null || !f.getName().endsWith(".java")) continue;
            String src = new String(Files.readAllBytes(f.toPath()), "UTF-8");
            if (src.contains("Ui.applyInsets(") || src.contains("Ui.applyInsetsToMargin(")) callers++;
            if (f.getName().equals("Ui.java")) continue;
            String[] lines = src.split("\n");
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].contains("status_bar_height") || lines[i].contains("navigation_bar_height")
                        || lines[i].contains("statusBarHeight(") || lines[i].contains("navBarHeight(")) {
                    bad.add(f.getName() + ":" + (i + 1) + "  " + lines[i].trim());
                }
            }
        }
        System.out.println("INSETS callers=" + callers + " bad=" + bad);
        assertTrue("screens that still guess the bar height:\n" + String.join("\n", bad), bad.isEmpty());
        assertTrue("too few screens take their insets from Ui: " + callers, callers >= SCREENS.length);
    }

    // ---------------------------------------------------------------- helpers

    private WindowInsets window(int left, int top, int right, int bottom, int cutoutTop) {
        WindowInsets.Builder b = new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.systemBars(), Insets.of(left, top, right, bottom));
        if (cutoutTop > 0) b.setInsets(WindowInsets.Type.displayCutout(), Insets.of(0, cutoutTop, 0, 0));
        return b.build();
    }

    private Activity build(Class<?> c) {
        if (c == ViewerActivity.class) {
            // the viewer refuses to open without a file, and it is the only screen that needs one
            java.io.File f = new java.io.File(RuntimeEnvironment.getApplication().getCacheDir(), "insets-probe.png");
            try {
                f.getParentFile().mkdirs();
                java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                out.write(new byte[]{1, 2, 3});
                out.close();
            } catch (Exception ignored) { }
            android.content.Intent i = new android.content.Intent(RuntimeEnvironment.getApplication(), ViewerActivity.class);
            i.putExtra(ViewerActivity.EXTRA_PATH, f.getAbsolutePath());
            i.putExtra(ViewerActivity.EXTRA_MIME, "image/png");
            Activity a = Robolectric.buildActivity(ViewerActivity.class, i).setup().get();
            for (int k = 0; k < 4; k++) Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
            return a;
        }
        Activity a = (Activity) Robolectric.buildActivity((Class<? extends Activity>) c).setup().get();
        for (int i = 0; i < 4; i++) Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        return a;
    }

    private View tagged(View root) {
        List<View> all = new ArrayList<>();
        collectTagged(root, all);
        return all.isEmpty() ? null : all.get(0);
    }

    private void collectTagged(View v, List<View> out) {
        if (Ui.INSETS_TAG.equals(v.getTag())) out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectTagged(g.getChildAt(i), out);
        }
    }
}
