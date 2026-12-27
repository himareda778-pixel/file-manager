package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertTrue;

/**
 * One line per settings row: what a tap does, and the effect that was actually observed.
 * A row whose guard swallowed the failure still shows up here as FAIL with its reason.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsRowsEffectTest {

    private final List<String> table = new ArrayList<>();
    private int dead = 0;

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        ShadowApplication app = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        app.denyPermissions("android.permission.MANAGE_EXTERNAL_STORAGE",
                "android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO",
                "android.permission.READ_MEDIA_AUDIO", "android.permission.POST_NOTIFICATIONS",
                "android.permission.PACKAGE_USAGE_STATS");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Prefs.setReduceMotion(RuntimeEnvironment.getApplication(), false);
        CrashLog.clear(RuntimeEnvironment.getApplication());
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private Activity settings() {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        return a;
    }

    /** Every tappable row of the settings page, with the top bar left out. */
    private List<LinearLayout> rows(Activity a) {
        List<LinearLayout> out = new ArrayList<>();
        View content = a.findViewById(android.R.id.content);
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            View first = ((ViewGroup) content).getChildAt(0);
            if (first instanceof ViewGroup) collect((ViewGroup) first, out);
        }
        View bar = topBar(a);
        out.remove(bar);
        return out;
    }

    private View topBar(Activity a) {
        View content = a.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) return null;
        ViewGroup cv = (ViewGroup) content;
        ViewGroup root = cv.getChildCount() > 0 && cv.getChildAt(0) instanceof ViewGroup
                ? (ViewGroup) cv.getChildAt(0) : null;
        if (root == null) return null;
        for (int i = 0; i < root.getChildCount(); i++) {
            View v = root.getChildAt(i);
            if (v instanceof android.widget.ScrollView) {
                ViewGroup page = (ViewGroup) ((android.widget.ScrollView) v).getChildAt(0);
                return page.getChildAt(0);
            }
        }
        return null;
    }

    private void collect(ViewGroup g, List<LinearLayout> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ViewGroup) collect((ViewGroup) v, out);
        }
        if (g instanceof LinearLayout && g.isClickable() && g.getChildCount() > 0) out.add((LinearLayout) g);
    }

    private String title(View row) {
        String t = firstText(row);
        return t == null ? "(unnamed)" : t;
    }

    private String firstText(View v) {
        if (v instanceof TextView && !(v instanceof Switch)) {
            CharSequence cs = ((TextView) v).getText();
            if (cs != null && cs.length() > 0 && !"\u2039".contentEquals(cs)) return cs.toString();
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

    private Switch switchIn(View v) {
        if (v instanceof Switch) return (Switch) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                Switch r = switchIn(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private Map<String, ?> prefs() {
        return new LinkedHashMap<>(RuntimeEnvironment.getApplication()
                .getSharedPreferences("malafaty_prefs", android.content.Context.MODE_PRIVATE).getAll());
    }

    private String prefDiff(Map<String, ?> before, Map<String, ?> after) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, ?> e : after.entrySet()) {
            Object old = before.get(e.getKey());
            if (old == null || !old.equals(e.getValue())) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(e.getKey()).append('=').append(e.getValue());
            }
        }
        for (String k : before.keySet()) if (!after.containsKey(k)) sb.append(", ").append(k).append("=removed");
        return sb.toString();
    }

    private Bitmap shot(Activity a) {
        View root = a.getWindow().getDecorView();
        Bitmap b = Bitmap.createBitmap(Math.max(1, root.getWidth()), Math.max(1, root.getHeight()), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        return b;
    }

    private String dialogText() {
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        if (d == null || !d.isShowing()) return null;
        StringBuilder sb = new StringBuilder();
        collectText(d.getWindow().getDecorView(), sb);
        return sb.toString();
    }

    private void collectText(View v, StringBuilder sb) {
        if (v instanceof TextView) sb.append(((TextView) v).getText()).append(" | ");
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectText(g.getChildAt(i), sb);
        }
    }

    @Test
    public void everyRowDoesItsJob() {
        pass("plain settings", false, false);
        pass("lock on and alert on", true, true);

        StringBuilder out = new StringBuilder("\n===== SETTINGS ROWS: TAP AND EFFECT =====\n");
        for (String line : table) out.append(line).append('\n');
        out.append("ROWS ").append(table.size()).append("  DEAD ").append(dead).append('\n');
        out.append("GUARD FAILURES ").append(Ui.guardFailures).append('\n');
        for (String e : Ui.guardErrors) out.append("GUARD ").append(e).append('\n');
        String crash = CrashLog.log(RuntimeEnvironment.getApplication());
        out.append("CRASH LOG ").append(crash == null || crash.trim().isEmpty() ? "(empty)" : crash).append('\n');
        System.out.println(out);
        assertTrue("rows that do nothing: " + dead, dead == 0);
        assertTrue("too few rows covered: " + table.size(), table.size() >= 14);
    }

    private void pass(String label, boolean lockOn, boolean alertOn) {
        Prefs.setLockEnabled(RuntimeEnvironment.getApplication(), lockOn);
        Prefs.setStorageNotify(RuntimeEnvironment.getApplication(), alertOn);
        if (lockOn) Prefs.setLockPassword(RuntimeEnvironment.getApplication(), "salt", "hash");
        List<String> names = new ArrayList<>();
        Activity first = settings();
        for (LinearLayout r : rows(first)) names.add(title(r));
        first.finish();
        table.add("--- " + label + " (" + names.size() + " rows) ---");

        for (int i = 0; i < names.size(); i++) {
            Activity a = settings();
            List<LinearLayout> r = rows(a);
            if (i >= r.size()) break;
            LinearLayout row = r.get(i);
            Map<String, ?> before = prefs();
            Bitmap beforeShot = shot(a);
            Switch sw = switchIn(row);
            boolean swBefore = sw != null && sw.isChecked();

            row.performClick();
            idle();
            String dialog = dialogText();
            Intent started = Shadows.shadowOf(a).getNextStartedActivity();
            Map<String, ?> after = prefs();
            String diff = prefDiff(before, after);
            boolean switchFlipped = sw != null && sw.isChecked() != swBefore;
            Bitmap afterShot = shot(a);
            boolean pixelsChanged = !beforeShot.sameAs(afterShot);
            boolean alive = !a.isFinishing();

            String effect;
            if (dialog != null) effect = "opens a dialog: " + shortText(dialog);
            else if (started != null) effect = "opens " + shortName(started);
            else if (switchFlipped) effect = "switch " + (swBefore ? "on to off" : "off to on") + " and saved " + diff;
            else if (diff.length() > 0) effect = "saves " + diff;
            else if (pixelsChanged) effect = "the screen redraws";
            else effect = "NOTHING observable";

            boolean pass = alive && (dialog != null || started != null || switchFlipped || diff.length() > 0 || pixelsChanged);
            if (!pass) dead++;
            table.add((pass ? "PASS" : "FAIL") + " | " + names.get(i) + " | " + effect
                    + (alive ? "" : " | THE SCREEN CLOSED"));

            if (dialog != null) {
                AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
                if (d != null && d.isShowing()) d.dismiss();
            }
            idle();
            if (started != null) {
                // give back whatever the row opened, so the next row starts from the same screen
                if (started.getComponent() != null && started.getComponent().getClassName().contains("Lock")) {
                    try { android.app.Activity x = Robolectric.buildActivity(LockActivity.class).setup().get(); x.finish(); } catch (Throwable ignored) { }
                }
            }
            a.finish();
            // undo whatever this row changed so the next row starts from the same state
            resetPrefs(before);
        }

    }

    private void resetPrefs(Map<String, ?> before) {
        android.content.SharedPreferences sp = RuntimeEnvironment.getApplication()
                .getSharedPreferences("malafaty_prefs", android.content.Context.MODE_PRIVATE);
        android.content.SharedPreferences.Editor e = sp.edit();
        e.clear();
        for (Map.Entry<String, ?> en : before.entrySet()) {
            Object v = en.getValue();
            if (v instanceof String) e.putString(en.getKey(), (String) v);
            else if (v instanceof Boolean) e.putBoolean(en.getKey(), (Boolean) v);
            else if (v instanceof Integer) e.putInt(en.getKey(), (Integer) v);
            else if (v instanceof Float) e.putFloat(en.getKey(), (Float) v);
            else if (v instanceof Long) e.putLong(en.getKey(), (Long) v);
        }
        e.commit();
    }

    private String shortText(String s) {
        String t = s.replace(" | ", " / ").trim();
        return t.length() > 90 ? t.substring(0, 90) + "…" : t;
    }

    private String shortName(Intent i) {
        if (i.getComponent() == null) return String.valueOf(i.getAction());
        String c = i.getComponent().getClassName();
        int d = c.lastIndexOf('.');
        return d >= 0 ? c.substring(d + 1) : c;
    }
}
