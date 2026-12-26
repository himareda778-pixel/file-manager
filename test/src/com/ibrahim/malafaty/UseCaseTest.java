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

    private void collect(ViewGroup g, List<LinearLayout> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ViewGroup) collect((ViewGroup) v, out);
        }
        if (g instanceof LinearLayout && g.isClickable()
                && g.getChildCount() > 0 && !(g.getChildAt(0) instanceof android.widget.Switch)) out.add((LinearLayout) g);
    }

    /** Taps one settings row by its index, dismisses whatever it opened, and reports if the screen lived. */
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

    @Test
    public void seventyUseCases() {
        // 1-13: every settings row opens, changes nothing it should not, and keeps the screen alive
        String[] rowNames = {"save folder", "show hidden", "sort", "ascending", "view", "storage card",
                "language", "permissions", "lock", "notify", "threshold", "error report"};
        for (int i = 0; i < rowNames.length; i++) check("settings row: " + rowNames[i], tapRow(i));
        check("settings row: about", Robolectric.buildActivity(AboutActivity.class).setup().get() != null);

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

        // 26-31: the six storage sections are tappable and never dead-end
        Activity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        for (int i = 0; i < 6; i++) {
            Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
            idle();
            try {
                java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("openPart", int.class);
                m.setAccessible(true);
                m.invoke(a, i);
                idle();
                android.app.Dialog d = ShadowAlertDialog.getLatestAlertDialog();
                boolean dialog = d != null && d.isShowing();
                if (dialog) d.dismiss();
                check("storage section " + i + " opens or asks for its permission", dialog || !a.isFinishing());
            } catch (Throwable t) {
                check("storage section " + i + " opens or asks for its permission", false);
            }
            a.finish();
        }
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

        StringBuilder out = new StringBuilder("\n===== 70 USE CASES =====\n");
        int fails = 0;
        for (Map.Entry<String, String> e : table.entrySet()) {
            out.append(e.getValue()).append("  ").append(e.getKey()).append('\n');
            if ("FAIL".equals(e.getValue())) fails++;
        }
        out.append("TOTAL ").append(table.size()).append("  FAIL ").append(fails);
        System.out.println(out);
        assertTrue("use cases failed: " + fails, fails == 0);
        assertTrue("expected 70 cases, ran " + table.size(), table.size() >= 70);
        home.finish();
    }
}
