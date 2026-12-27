package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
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

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * The Settings screen is declared as one array of rows. This walks that array instead of the
 * pixels: every row must carry a label in both languages, a value reader, a declared default and
 * an action that really does something, and no row may be built anywhere but from the array.
 *
 * <p>A green run here means a row cannot be written without those four parts, and that pressing
 * each declared row produces a visible effect - a dialog, a screen, or a saved setting.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsRowTableTest {

    private static final String SRC = "/workspace/malafaty/app/src/com/ibrahim/malafaty";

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
        clearPrefs();
        CrashLog.clear(RuntimeEnvironment.getApplication());
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    private void clearPrefs() {
        RuntimeEnvironment.getApplication()
                .getSharedPreferences("malafaty_prefs", android.content.Context.MODE_PRIVATE)
                .edit().clear().commit();
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private SettingsActivity settings() {
        SettingsActivity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        return a;
    }

    // ---------------------------------------------------------------- the table itself

    @Test
    public void everyDeclaredRowCarriesALabelAValueAndAnAction() {
        SettingsActivity s = settings();
        List<SettingRow> table = s.rows();
        StringBuilder out = new StringBuilder("\n===== DECLARED SETTINGS ROWS =====\n");
        List<String> problems = new ArrayList<>();
        int sections = 0, actions = 0, switches = 0;

        for (SettingRow r : table) {
            if (r.labelKey == null || r.labelKey.isEmpty()) problems.add("a row with no label key");
            if (r.value == null) problems.add(r.labelKey + ": no value reader");
            if (r.action == null) problems.add(r.labelKey + ": no action");
            String ar = S.arText(r.labelKey), en = S.enText(r.labelKey);
            if (ar == null || ar.trim().isEmpty()) problems.add(r.labelKey + ": no arabic label");
            if (en == null || en.trim().isEmpty()) problems.add(r.labelKey + ": no english label");
            if (r.type != SettingRow.SECTION && r.type != SettingRow.ACTION && r.type != SettingRow.SWITCH)
                problems.add(r.labelKey + ": unknown type " + r.type);
            if (r.value() == null) problems.add(r.labelKey + ": the value reader returned null");
            if (r.isSwitch()) {
                switches++;
                if (r.toggle == null) problems.add(r.labelKey + ": a switch with no toggle");
                if (r.subKey != null && (S.arText(r.subKey) == null || S.enText(r.subKey) == null))
                    problems.add(r.labelKey + ": the second line has no text");
            } else if (r.isSection()) {
                sections++;
                if (r.toggle != null) problems.add(r.labelKey + ": a heading with a toggle");
            } else {
                actions++;
            }
            out.append(String.format("%-14s %-22s value=%-18s default=%s%n",
                    typeName(r.type), r.labelKey, shortText(r.value()),
                    r.defaultValue == null ? "(live)" : shortText(r.defaultValue)));
        }
        out.append("SECTIONS ").append(sections).append("  ACTIONS ").append(actions)
           .append("  SWITCHES ").append(switches).append("  TOTAL ").append(table.size()).append('\n');
        System.out.println(out);

        assertTrue("the declared table is empty", table.size() >= 18);
        assertTrue("no headings declared", sections >= 4);
        assertTrue("too few rows declared: " + actions, actions >= 10);
        assertTrue("no switch rows declared", switches >= 4);
        assertTrue("rows that are missing a part:\n" + String.join("\n", problems), problems.isEmpty());
        s.finish();
    }

    @Test
    public void aRowCannotExistWithoutADescription() {
        SettingRow.Value v = () -> "";
        SettingRow.Action noop = () -> { };
        SettingRow.Toggle flip = on -> true;
        expectRefused("no label key", () -> SettingRow.section(null));
        expectRefused("empty label key", () -> SettingRow.section(""));
        expectRefused("no value reader", () -> SettingRow.action("settings_sort", LineIcon.SORT, null, "x", noop));
        expectRefused("no action", () -> SettingRow.action("settings_sort", LineIcon.SORT, v, "x", null));
        expectRefused("switch without a toggle",
                () -> SettingRow.toggle("settings_lock", "settings_lock_sub", LineIcon.LOCK, v, false, null));
        // and a complete row is accepted, so the refusals above are about the missing part only
        assertNotNull(SettingRow.action("settings_sort", LineIcon.SORT, v, "x", noop));
        assertNotNull(SettingRow.toggle("settings_lock", "settings_lock_sub", LineIcon.LOCK, v, false, flip));
    }

    private void expectRefused(String what, Runnable make) {
        try {
            make.run();
            fail("a row was accepted with " + what);
        } catch (IllegalArgumentException expected) {
            assertTrue("the refusal does not say what is missing: " + expected.getMessage(),
                    expected.getMessage() != null && expected.getMessage().length() > 5);
        }
    }

    @Test
    public void everyDeclaredRowIsOnTheScreen() {
        SettingsActivity s = settings();
        List<SettingRow> visible = s.visibleRows();
        List<String> labels = new ArrayList<>();
        for (SettingRow r : visible) if (!r.isSection()) labels.add(r.label());

        List<String> onScreen = new ArrayList<>();
        List<View> clickable = new ArrayList<>();
        collectClickable((ViewGroup) s.findViewById(android.R.id.content), clickable);
        for (View v : clickable) {
            String t = firstText(v);
            if (t != null) onScreen.add(t);
        }
        System.out.println("SCREEN rows=" + onScreen.size() + " declared=" + labels.size()
                + "\n  declared: " + labels + "\n  screen:   " + onScreen);

        for (String l : labels) {
            assertTrue("the declared row '" + l + "' never reaches the screen", onScreen.contains(l));
        }
        assertEquals("the screen shows rows that are not in the declared table: " + onScreen,
                labels.size(), onScreen.size());
        assertTrue("a tap on a row was swallowed: " + Ui.guardErrors, Ui.guardErrors.isEmpty());
        s.finish();
    }

    @Test
    public void everyValueMatchesTheDefaultItDeclares() {
        SettingsActivity s = settings();
        List<String> problems = new ArrayList<>();
        for (SettingRow r : s.rows()) {
            if (r.defaultValue == null) {
                if (r.value() == null) problems.add(r.labelKey + ": live value came back null");
                continue;
            }
            if (!r.defaultValue.equals(r.value()))
                problems.add(r.labelKey + ": declared default '" + r.defaultValue + "' but reads '" + r.value() + "'");
        }
        System.out.println("DEFAULTS problems=" + problems);
        assertTrue("a row does not show the value it declares:\n" + String.join("\n", problems), problems.isEmpty());
        s.finish();
    }

    @Test
    public void everyDeclaredActionChangesSomething() {
        SettingsActivity probe = settings();
        int count = probe.visibleRows().size();
        probe.finish();

        List<String> dead = new ArrayList<>();
        StringBuilder out = new StringBuilder("\n===== PRESSING EVERY DECLARED ROW =====\n");
        for (int i = 0; i < count; i++) {
            clearPrefs();
            SettingsActivity s = settings();
            List<SettingRow> visible = s.visibleRows();
            SettingRow r = visible.get(i);
            if (r.isSection()) { s.finish(); continue; }

            Map<String, ?> before = prefs();
            boolean wasOn = r.isOn();
            String beforeValue = r.value();
            int childrenBefore = pageChildren(s);

            r.action.run();
            idle();

            String dialog = dialogText();
            Intent started = Shadows.shadowOf(s).getNextStartedActivity();
            String diff = prefDiff(before, prefs());
            boolean flipped = r.isSwitch() && r.isOn() != wasOn;
            boolean valueChanged = !beforeValue.equals(r.value());
            boolean pageChanged = pageChildren(s) != childrenBefore;
            boolean alive = !s.isFinishing();

            String effect;
            if (dialog != null) effect = "dialog: " + dialog;
            else if (started != null) effect = "opens " + shortName(started);
            else if (flipped) effect = "switch flips and saves " + diff;
            else if (valueChanged) effect = "value changes to " + shortText(r.value());
            else if (diff.length() > 0) effect = "saves " + diff;
            else if (pageChanged) effect = "the page is rebuilt";
            else effect = "NOTHING";

            boolean ok = alive && (dialog != null || started != null || flipped || valueChanged
                    || diff.length() > 0 || pageChanged);
            if (!ok) dead.add(r.labelKey);
            out.append((ok ? "PASS" : "FAIL")).append(" | ").append(r.labelKey).append(" | ").append(effect).append('\n');

            AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
            if (d != null && d.isShowing()) d.dismiss();
            s.finish();
        }
        out.append("DEAD ").append(dead).append("  GUARD FAILURES ").append(Ui.guardFailures).append('\n');
        for (String e : Ui.guardErrors) out.append("GUARD ").append(e).append('\n');
        System.out.println(out);

        assertTrue("rows whose action changed nothing: " + dead, dead.isEmpty());
        assertTrue("a row threw and the guard ate it: " + Ui.guardErrors, Ui.guardFailures == 0);
    }

    @Test
    public void everySwitchSavesTheStateItShows() {
        SettingsActivity probe = settings();
        List<String> keys = new ArrayList<>();
        for (SettingRow r : probe.visibleRows()) if (r.isSwitch()) keys.add(r.labelKey);
        probe.finish();
        assertTrue("no switch rows to check", keys.size() >= 4);

        for (String key : keys) {
            clearPrefs();
            SettingsActivity s = settings();
            SettingRow row = null;
            for (SettingRow r : s.visibleRows()) if (r.labelKey.equals(key)) row = r;
            assertNotNull("the switch row vanished: " + key, row);

            Switch sw = findSwitch(s, row.label());
            assertNotNull("no switch drawn for " + key, sw);
            assertEquals("the switch does not show the value the row reads: " + key, row.isOn(), sw.isChecked());

            boolean before = row.isOn();
            sw.performClick();
            idle();
            String dialog = dialogText();
            System.out.println("SWITCH " + key + " " + before + " -> " + row.value()
                    + " dialog=" + (dialog != null) + " pref=" + prefDiff(new LinkedHashMap<>(), prefs()));
            assertTrue("the guard swallowed the switch: " + Ui.guardErrors, Ui.guardErrors.isEmpty());

            if (row.isOn() == before) {
                // a switch that refuses the change has to say why on screen, not just stay put
                assertNotNull("the switch on " + key + " neither saved the change nor explained it", dialog);
                System.out.println("   refused on purpose, explained by: " + dialog);
                AlertDialog d0 = ShadowAlertDialog.getLatestAlertDialog();
                if (d0 != null && d0.isShowing()) d0.dismiss();
                s.finish();
                continue;
            }
            assertEquals("pressing the switch saved the opposite of what it shows: " + key, !before, row.isOn());

            // and pressing the row itself does the same, the way a thumb hits the middle of it
            View rowView = findRowByLabel(s, row.label());
            assertNotNull("no row drawn for " + key, rowView);
            rowView.performClick();
            idle();
            if (row.isOn() != before) {
                AlertDialog d1 = ShadowAlertDialog.getLatestAlertDialog();
                assertNotNull("pressing the row on " + key + " changed nothing and said nothing", d1);
                if (d1.isShowing()) d1.dismiss();
            }
            assertEquals("pressing the row did not flip it back: " + key, before, row.isOn());
            s.finish();
        }
    }

    @Test
    public void theScreenIsBuiltOnlyFromTheTable() throws Exception {
        String src = new String(Files.readAllBytes(new File(SRC, "SettingsActivity.java").toPath()), "UTF-8");
        int a = src.indexOf("private void buildPage()");
        int b = src.indexOf("java.util.List<SettingRow> visibleRows()");
        assertTrue("buildPage is gone", a > 0 && b > a);
        String buildPage = src.substring(a, b);
        System.out.println("BUILDPAGE length=" + buildPage.length());

        assertTrue("buildPage does not read the declared table", buildPage.contains("visibleRows()"));
        // the only text buildPage may name itself is the screen title; every row's label is data
        String rowsOnly = buildPage.replace("S.t(\"settings_title\")", "");
        assertFalse("buildPage still writes a row by hand (S.t literal):\n" + buildPage,
                rowsOnly.contains("S.t(\"settings_\""));
        assertFalse("buildPage still writes a row by hand (SettingRow literal):\n" + buildPage,
                buildPage.contains("SettingRow."));
        assertFalse("buildPage still switches rows itself", buildPage.contains("addRow("));
        // the whole file must declare its rows in one method only
        int first = src.indexOf("java.util.List<SettingRow> rows()");
        assertTrue("there is no single declared table", first > 0);
        assertTrue("rows are declared twice", src.indexOf("java.util.List<SettingRow> rows()", first + 10) < 0);
    }

    // ---------------------------------------------------------------- helpers

    private String typeName(int t) {
        return t == SettingRow.SECTION ? "heading" : t == SettingRow.SWITCH ? "switch" : "action";
    }

    private String shortText(String s) {
        if (s == null) return "null";
        String t = s.replace('\n', ' ');
        return t.length() > 18 ? t.substring(0, 18) + "…" : t;
    }

    private int pageChildren(Activity a) {
        View content = a.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) return -1;
        ViewGroup cv = (ViewGroup) content;
        if (cv.getChildCount() == 0) return -1;
        View root = cv.getChildAt(0);
        if (!(root instanceof ViewGroup)) return -1;
        for (int i = 0; i < ((ViewGroup) root).getChildCount(); i++) {
            View v = ((ViewGroup) root).getChildAt(i);
            if (v instanceof android.widget.ScrollView && ((android.widget.ScrollView) v).getChildCount() > 0)
                return ((ViewGroup) ((android.widget.ScrollView) v).getChildAt(0)).getChildCount();
        }
        return -1;
    }

    private void collectClickable(ViewGroup g, List<View> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof Switch) continue;
            if (v instanceof ViewGroup) collectClickable((ViewGroup) v, out);
        }
        if (g instanceof LinearLayout && g.isClickable() && g.getChildCount() > 0
                && !(g instanceof android.widget.ScrollView) && g != g.getRootView()) {
            // only the row itself: a row is a clickable LinearLayout that carries a label
            if (firstText(g) != null) out.add(g);
        }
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

    private View findRowByLabel(Activity a, String label) {
        List<View> found = new ArrayList<>();
        collectClickable((ViewGroup) a.findViewById(android.R.id.content), found);
        for (View v : found) if (label.equals(firstText(v))) return v;
        return null;
    }

    private Switch findSwitch(Activity a, String label) {
        View row = findRowByLabel(a, label);
        return row == null ? null : switchIn(row);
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

    private String dialogText() {
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        if (d == null || !d.isShowing()) return null;
        StringBuilder sb = new StringBuilder();
        collectText(d.getWindow().getDecorView(), sb);
        String t = sb.toString().replace(" | ", " / ").trim();
        return t.length() > 90 ? t.substring(0, 90) + "…" : t;
    }

    private void collectText(View v, StringBuilder sb) {
        if (v instanceof TextView) sb.append(((TextView) v).getText()).append(" | ");
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectText(g.getChildAt(i), sb);
        }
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

    private String shortName(Intent i) {
        if (i.getComponent() == null) return String.valueOf(i.getAction());
        String c = i.getComponent().getClassName();
        int d = c.lastIndexOf('.');
        return d >= 0 ? c.substring(d + 1) : c;
    }
}
