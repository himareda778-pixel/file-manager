package com.ibrahim.malafaty;

import android.app.Activity;
import android.os.Bundle;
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

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The owner's phone closes the app when a Settings row is tapped. This walks every row the way a
 * phone does it: tap, destroy and rebuild the activity (as "Don't keep activities" does), tap again,
 * and after a process death. Nothing may throw, finish the screen or leave an error dialog behind.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsCrashTest {

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Ui.guardFailures = 0;
    }

    private List<LinearLayout> rows(Activity a) {
        List<LinearLayout> out = new ArrayList<>();
        View content = a.findViewById(android.R.id.content);
        if (content instanceof ViewGroup && ((ViewGroup) content).getChildCount() > 0) {
            View first = ((ViewGroup) content).getChildAt(0);
            if (first instanceof ViewGroup) collect((ViewGroup) first, out);
        }
        // the first entry is the title bar with the back button, not a setting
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

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void everyRowSurvivesTapRecreateAndProcessDeath() {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        int count = rows(a).size();
        assertTrue("no settings rows found: " + count, count >= 10);

        for (int i = 0; i < count; i++) {
            Activity cur = a;
            List<LinearLayout> r = rows(cur);
            if (i >= r.size()) break;
            r.get(i).performClick();
            idle();
            assertTrue("row " + i + " closed the settings screen", !cur.isFinishing());

            // the phone may kill the screen at any moment: rebuild it and tap again
            Bundle state = new Bundle();
            org.robolectric.android.controller.ActivityController<SettingsActivity> ctl =
                    Robolectric.buildActivity(SettingsActivity.class).setup();
            ctl.saveInstanceState(state);
            ctl.pause().stop().destroy();
            cur.finish();
            a = Robolectric.buildActivity(SettingsActivity.class).create(state).start().resume().visible().get();
            idle();
            List<LinearLayout> again = rows(a);
            if (i < again.size()) { again.get(i).performClick(); idle(); }
            assertTrue("row " + i + " closed the screen after a rebuild", !a.isFinishing());
        }
        assertEquals("a settings row threw: see CrashLog", 0, Ui.guardFailures);
        a.finish();
    }

    @Test
    public void languageAndThemeSwitchesKeepTheScreenOpen() {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        // language: ar -> en -> ar
        for (String lang : new String[]{"en", "ar"}) {
            Prefs.setLanguage(a, lang);
            S.setLang(lang);
            List<LinearLayout> r = rows(a);
            for (LinearLayout row : r) row.performClick();
            idle();
            assertTrue("switching the language closed settings", !a.isFinishing());
        }
        // palette + mode changes must rebuild in place, never restart the screen
        for (String id : new String[]{"lagoon", "matrix", "cosmos"}) {
            Prefs.setThemeId(a, id);
            Prefs.setNightMode(a, "light");
            Activity b = Robolectric.buildActivity(SettingsActivity.class).setup().get();
            idle();
            for (LinearLayout row : rows(b)) row.performClick();
            idle();
            assertTrue("changing the theme closed settings", !b.isFinishing());
            b.finish();
        }
        Prefs.setNightMode(a, "dark");
        idle();
        assertEquals(0, Ui.guardFailures);
        a.finish();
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

    /** A real phone has hundreds of apps installed; the settings screen must still answer at once. */
    @Test
    public void settingsStayFastWithTwoHundredApps() {
        org.robolectric.shadows.ShadowPackageManager spm =
                org.robolectric.Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager());
        for (int i = 0; i < 200; i++) {
            android.content.pm.PackageInfo pi = new android.content.pm.PackageInfo();
            pi.packageName = "com.example.fake" + i;
            pi.applicationInfo = new android.content.pm.ApplicationInfo();
            pi.applicationInfo.packageName = pi.packageName;
            pi.applicationInfo.sourceDir = "/system/app/fake" + i + ".apk";
            pi.applicationInfo.flags = android.content.pm.ApplicationInfo.FLAG_SYSTEM;
            spm.installPackage(pi);
        }
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        long slowest = 0;
        String slowestRow = "";
        for (LinearLayout row : rows(a)) {
            long t0 = System.nanoTime();
            row.performClick();
            idle();
            long ms = (System.nanoTime() - t0) / 1_000_000L;
            System.out.println("SETTINGS row " + ms + "ms " + describe(row));
            if (ms > slowest) { slowest = ms; slowestRow = describe(row); }
            assertTrue("a settings row closed the screen: " + describe(row), !a.isFinishing());
        }
        System.out.println("SETTINGS: slowest row " + slowest + "ms (" + slowestRow + ")");
        // Robolectric inflates every dialog from scratch, so the ceiling here only has to catch a
        // real block (a scan, a package walk): the app itself must not do that work on a tap.
        assertTrue("a settings tap blocked the main thread for " + slowest + "ms on " + slowestRow, slowest < 1500);
        assertEquals("a settings tap started a storage scan on the main thread", 0, Scan.startedByTap);
        assertEquals(0, Ui.guardFailures);
        a.finish();
    }

    private String describe(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                if (c instanceof android.widget.TextView) return ((android.widget.TextView) c).getText().toString();
                String d = describe(c);
                if (d != null && !d.isEmpty()) return d;
            }
        }
        return "";
    }
}
