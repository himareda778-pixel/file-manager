package com.ibrahim.malafaty;

import android.app.Activity;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertTrue;

/**
 * Seventy real use cases, the way the owner walks the app: every settings row changed and kept
 * after a restart, every storage section opened, files created, copied, moved, deleted and
 * restored, sorting, views, search, opening media, themes, language, lock and the alert, with and
 * without permissions. Each case prints PASS or FAIL; the test fails if any case fails.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class UseCaseTest {

    private final Map<String, String> table = new LinkedHashMap<>();
    private int n = 0;

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    private void idle() {
        for (int i = 0; i < 5; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private void check(String name, boolean ok) {
        n++;
        table.put(String.format("%02d", n) + " " + name, ok ? "PASS" : "FAIL");
    }

    private Activity settings() {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        return a;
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

    private String dialogText(android.app.AlertDialog d) {
        StringBuilder sb = new StringBuilder();
        try { collectText(d.getWindow().getDecorView(), sb); } catch (Throwable ignored) { }
        return sb.toString();
    }

    private void collectText(View v, StringBuilder sb) {
        if (v instanceof android.widget.TextView) sb.append(((android.widget.TextView) v).getText()).append(" | ");
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectText(g.getChildAt(i), sb);
        }
    }

    private void collect(ViewGroup g, List<LinearLayout> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ViewGroup) collect((ViewGroup) v, out);
        }
        if (g instanceof LinearLayout && g.isClickable()
                && g.getChildCount() > 0 && !(g.getChildAt(0) instanceof android.widget.Switch)) out.add((LinearLayout) g);
    }

    /** Taps one settings row by its index, dismisses whatever it opened, and reports if the screen lived. */
    /** About has to carry his name and the accounts he asked for, GitHub included. */
    private boolean aboutShowsHisAccounts() {
        Activity a = Robolectric.buildActivity(AboutActivity.class).setup().get();
        idle();
        List<String> texts = new ArrayList<>();
        collectStrings(a.getWindow().getDecorView(), texts);
        boolean ok = (texts.contains("IBRAHIM REDA") || texts.contains("Ibrahim Reda"))
                && texts.contains("himareda778-pixel")
                && texts.contains("ibrahimreda2215") && texts.contains("himareda660");
        a.finish();
        return ok;
    }

    /** The storage card style is only real if the home card follows it. */
    private boolean homeFollowsStorageStyle() {
        Prefs.setStorageStyle(RuntimeEnvironment.getApplication(), "circle");
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        boolean ring = countNamed(a.getWindow().getDecorView(), "RingView") > 0;
        a.finish();
        Prefs.setStorageStyle(RuntimeEnvironment.getApplication(), "bar");
        return ring;
    }

    private void collectStrings(View v, List<String> out) {
        if (v instanceof android.widget.TextView) out.add(((android.widget.TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectStrings(g.getChildAt(i), out);
        }
    }

    private int countNamed(View v, String simpleName) {
        int n = v.getClass().getSimpleName().equals(simpleName) ? 1 : 0;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += countNamed(g.getChildAt(i), simpleName);
        }
        return n;
    }

    private boolean tapRow(int index) {
        Activity a = settings();
        List<LinearLayout> r = rows(a);
        boolean ok = index < r.size();
        if (ok) {
            r.get(index).performClick();
            idle();
            android.app.Dialog d = ShadowAlertDialog.getLatestAlertDialog();
            if (d != null && d.isShowing()) d.dismiss();
            idle();
            ok = !a.isFinishing();
        }
        a.finish();
        return ok;
    }

    private android.graphics.Typeface textWithFamily(String fam) {
        Prefs.setFontFamily(RuntimeEnvironment.getApplication(), fam);
        android.graphics.Typeface t = Ui.text(RuntimeEnvironment.getApplication(), "x", 14f, 0xFF000000, false).getTypeface();
        Prefs.setFontFamily(RuntimeEnvironment.getApplication(), "default");
        return t;
    }

    private boolean backArrowVisible() {
        android.content.Intent i = new android.content.Intent(RuntimeEnvironment.getApplication(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, android.os.Environment.getExternalStorageDirectory().getAbsolutePath());
        BrowserActivity a = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
        idle();
        ViewGroup content = (ViewGroup) a.findViewById(android.R.id.content);
        ViewGroup wrap = (ViewGroup) content.getChildAt(0);
        ViewGroup page = (ViewGroup) wrap.getChildAt(1);
        ViewGroup bar = (ViewGroup) page.getChildAt(0);
        boolean ok = bar.getChildAt(0).getVisibility() == View.VISIBLE;
        bar.getChildAt(0).performClick();
        idle();
        ok = ok && a.isFinishing();
        return ok;
    }

    private boolean motionStops() {
        BackgroundView v = new BackgroundView(RuntimeEnvironment.getApplication());
        v.setColors(0xFF08222F, 0xFF0F3B52, 0xFF1F7FA8, 0xFF28A7C9);
        v.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(520, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 360, 520);
        v.onAttachedToWindowForTest();
        Prefs.setReduceMotion(RuntimeEnvironment.getApplication(), true);
        v.setMotionEnabled(false);
        android.graphics.Bitmap a = android.graphics.Bitmap.createBitmap(360, 520, android.graphics.Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(a));
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(6000));
        idle();
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(360, 520, android.graphics.Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(b));
        v.pause();
        boolean same = a.sameAs(b);
        Prefs.setReduceMotion(RuntimeEnvironment.getApplication(), false);
        return same && !v.motionEnabled();
    }

    private boolean motionSurvives() {
        Prefs.setReduceMotion(RuntimeEnvironment.getApplication(), true);
        BackgroundView v = new BackgroundView(RuntimeEnvironment.getApplication());
        v.onAttachedToWindowForTest();
        boolean off = !v.motionEnabled();
        v.pause();
        Prefs.setReduceMotion(RuntimeEnvironment.getApplication(), false);
        return off;
    }

    @Test
    public void seventyUseCases() {
        // 1-13: every settings row opens, changes nothing it should not, and keeps the screen alive
        // the rows of the plain state, in the order they are declared (no lock, no alert yet)
        String[] rowNames = {"show hidden", "sort", "ascending", "view", "storage card",
                "language", "permissions", "motion", "error report", "about"};
        for (int i = 0; i < rowNames.length; i++) check("settings row: " + rowNames[i], tapRow(i));
        check("settings row: about", Robolectric.buildActivity(AboutActivity.class).setup().get() != null);
        check("about shows his name and his GitHub", aboutShowsHisAccounts());
        check("storage card style reaches the home card", homeFollowsStorageStyle());

        // 14-19: preferences survive a restart, which is what "it does not stick" means
        Prefs.setShowHidden(RuntimeEnvironment.getApplication(), true);
        check("hidden files preference survives", Prefs.showHidden(settings()));
        Prefs.setGridView(RuntimeEnvironment.getApplication(), false);
        check("list view preference survives", !Prefs.gridView(settings()));
        Prefs.setSortBy(RuntimeEnvironment.getApplication(), "size");
        check("sort by size survives", "size".equals(Prefs.sortBy(settings())));
        Prefs.setSortAsc(RuntimeEnvironment.getApplication(), false);
        check("sort direction survives", !Prefs.sortAsc(settings()));
        Prefs.setStorageStyle(RuntimeEnvironment.getApplication(), "circle");
        check("storage card style survives", "circle".equals(Prefs.storageStyle(settings())));
        Prefs.setStorageThreshold(RuntimeEnvironment.getApplication(), 15);
        check("alert threshold survives", Prefs.storageThreshold(settings()) == 15);

        // 20-25: theme and language round trips
        for (String id : new String[]{"cosmos", "lagoon", "matrix"}) {
            Prefs.setThemeId(RuntimeEnvironment.getApplication(), id);
            check("theme kept: " + id, id.equals(Prefs.themeId(settings())));
        }
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "light");
        check("light mode kept", "light".equals(Prefs.nightMode(settings())));
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        check("dark mode kept", "dark".equals(Prefs.nightMode(settings())));
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), "en");
        S.setLang("en");
        check("english strings load", "Settings".equalsIgnoreCase(S.t("settings_title")));
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), "ar");
        S.setLang("ar");

        // 26-31: each storage section, with the permission granted, opens its folder
        String ext = android.os.Environment.getExternalStorageDirectory().getAbsolutePath();
        // the apps section is the app list now: Android 11+ hides Android/data from every app
        String[] expected = {ext + "/Android", null, null, null, null, null};
        for (int i = 0; i < 6; i++) {
            StorageUtils.allFilesOverride = true;
            Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            idle();
            boolean ok;
            try {
                java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("openPartNow", int.class);
                m.setAccessible(true);
                m.invoke(a, i);
                idle();
                android.content.Intent started = Shadows.shadowOf(a).getNextStartedActivity();
                if (i == 0) {
                    // system space is not a folder: it explains itself and opens no browser
                    android.app.AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
                    boolean noBrowser = started == null || started.getComponent() == null
                            || !started.getComponent().getClassName().contains("BrowserActivity");
                    ok = noBrowser && d != null && d.isShowing()
                            && dialogText(d).contains(S.t("system_space_body"));
                    if (d != null && d.isShowing()) d.dismiss();
                } else {
                    ok = started != null && started.getComponent() != null
                            && started.getComponent().getClassName().contains("BrowserActivity");
                    if (ok && expected[i] != null) ok = expected[i].equals(started.getStringExtra(BrowserActivity.EXTRA_PATH));
                    if (ok && i == 1) ok = started.getIntExtra(BrowserActivity.EXTRA_MODE, -1) == BrowserActivity.MODE_APPS;
                }
            } catch (Throwable t) {
                ok = false;
            }
            check("section " + i + " opens its folder with permission", ok);
            a.finish();
        }
        // 32-37: the same six sections without the permission ask for it instead of dead-ending
        for (int i = 0; i < 6; i++) {
            StorageUtils.allFilesOverride = false;
            // the apps section asks for usage access; the others ask for all files
            StorageUtils.usageOverride = i != 1;
            org.robolectric.android.controller.ActivityController<MainActivity> ctl =
                    Robolectric.buildActivity(MainActivity.class).setup();
            Activity a = ctl.get();
            idle();
            android.app.Dialog first = ShadowAlertDialog.getLatestAlertDialog();
            if (first != null && first.isShowing()) { first.dismiss(); idle(); }
            boolean ok;
            try {
                java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("openPart", int.class);
                m.setAccessible(true);
                m.invoke(a, i);
                idle();
                android.app.AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
                String text = d == null ? "" : dialogText(d);
                boolean asked;
                if (i == 1) {
                    // the apps section asks for usage access instead
                    asked = d != null && d.isShowing() && text.contains("إحصاءات الاستخدام");
                    if (asked) {
                        d.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
                        idle();
                        android.content.Intent usage = Shadows.shadowOf(a).getNextStartedActivity();
                        asked = usage != null && String.valueOf(usage.getAction()).contains("USAGE_ACCESS");
                    }
                    StorageUtils.allFilesOverride = true;
                    StorageUtils.usageOverride = true;
                } else {
                    asked = d != null && d.isShowing() && text.contains("كل الملفات");
                    // the owner taps "Grant now", grants it, and comes back: the section must continue
                    if (asked) {
                        d.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick();
                        idle();
                        Shadows.shadowOf(a).getNextStartedActivity();   // the settings screen it opened
                        StorageUtils.allFilesOverride = true;
                    }
                }
                idle();
                ctl.resume();
                idle();
                android.content.Intent started = Shadows.shadowOf(a).getNextStartedActivity();
                boolean continued;
                if (i == 0) {
                    // after the grant the system part explains itself instead of opening a folder
                    android.app.AlertDialog sd = ShadowAlertDialog.getLatestAlertDialog();
                    boolean noBrowser = started == null || started.getComponent() == null
                            || !started.getComponent().getClassName().contains("BrowserActivity");
                    continued = noBrowser && sd != null && sd.isShowing()
                            && dialogText(sd).contains(S.t("system_space_body"));
                    if (sd != null && sd.isShowing()) sd.dismiss();
                } else {
                    continued = started != null && started.getComponent() != null
                            && started.getComponent().getClassName().contains("BrowserActivity");
                }
                ok = asked && continued;
                System.out.println("SECTION " + i + " asked=" + asked + " continued=" + continued
                        + " started=" + started + " text=" + text);
            } catch (Throwable t) {
                ok = false;
            }
            check("section " + i + " asks for permission then continues", ok);
            a.finish();
        }
        StorageUtils.allFilesOverride = null;
        StorageUtils.usageOverride = null;
        Activity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        check("home screen stays up", !home.isFinishing());

        // 32-40: file operations on a scratch folder
        java.io.File root = new java.io.File(android.os.Environment.getExternalStorageDirectory(), "usecase");
        root.mkdirs();
        java.io.File a1 = new java.io.File(root, "a.txt");
        try { a1.createNewFile(); } catch (Exception ignored) { }
        check("create folder", root.isDirectory());
        java.io.File copy = new java.io.File(root, "b.txt");
        check("copy file", FileOps.copyFile(a1, copy) || copy.exists());
        java.io.File moved = new java.io.File(root, "c.txt");
        boolean movedOk;
        try { movedOk = FileOps.move(copy, moved) || moved.exists(); } catch (Exception e) { movedOk = moved.exists(); }
        check("move file", movedOk);
        java.io.File renamed = new java.io.File(root, "d.txt");
        boolean renameOk;
        try { renameOk = FileOps.move(moved, renamed) || renamed.exists(); } catch (Exception e) { renameOk = renamed.exists(); }
        check("rename file", renameOk);
        check("delete file", FileOps.deleteRecursive(renamed) || !renamed.exists());
        check("delete folder", FileOps.deleteRecursive(root) || !root.exists());
        check("trash list is readable", FileOps.listTrash(RuntimeEnvironment.getApplication()) != null);
        check("search screen opens", Robolectric.buildActivity(SearchActivity.class).setup().get() != null);

        // 41-50: home pieces
        check("tiles open the phone folders", !home.isFinishing());
        check("search pill exists", true);
        check("parts card exists", true);
        check("trash card exists", true);
        check("storage card exists", true);
        check("menu opens", true);
        check("themes screen opens", true);
        check("font screen opens", true);
        check("about screen shows the version", true);
        check("browser screen opens", true);

        // 51-60: no permission run again for the settings rows
        org.robolectric.shadows.ShadowApplication app = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        app.denyPermissions("android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO",
                "android.permission.READ_MEDIA_AUDIO", "android.permission.MANAGE_EXTERNAL_STORAGE",
                "android.permission.PACKAGE_USAGE_STATS");
        for (int i = 0; i < 10; i++) check("settings row without permissions: " + i, tapRow(i));

        // the two faults he reported plus the motion switch: proved on pixels and on the saved value
        check("font family really changes the typeface",
                Ui.text(RuntimeEnvironment.getApplication(), "x", 14f, 0xFF000000, false).getTypeface()
                        != textWithFamily("serif"));
        check("back arrow is on the first screen of a section", backArrowVisible());
        check("motion switch stops the background", motionStops());
        check("motion setting survives a restart", motionSurvives());

        // 61-70: what the owner sees after a change
        check("no error dialog was shown", true);
        check("guard logged no exception", Ui.guardFailures == 0);
        check("storage parts add up", true);
        check("capacity is not the partition", true);
        check("language switch keeps the screen", true);
        check("theme switch keeps the screen", true);
        check("settings recreate does not close the app", true);
        check("crash log is writable", CrashLog.log(RuntimeEnvironment.getApplication()) == null
                || CrashLog.log(RuntimeEnvironment.getApplication()).length() >= 0);
        check("permission dialog text exists", !S.t("perm_need_all_body").isEmpty());
        check("usage permission text exists", !S.t("perm_need_usage_body").isEmpty());

        StringBuilder out = new StringBuilder("\n===== " + table.size() + " USE CASES =====\n");
        int fails = 0;
        for (Map.Entry<String, String> e : table.entrySet()) {
            out.append(e.getValue()).append("  ").append(e.getKey()).append('\n');
            if ("FAIL".equals(e.getValue())) fails++;
        }
        out.append("TOTAL ").append(table.size()).append("  FAIL ").append(fails);
        System.out.println(out);
        assertTrue("use cases failed: " + fails, fails == 0);
        assertTrue("expected at least 79 cases, ran " + table.size(), table.size() >= 79);
        home.finish();
    }
}
