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
import org.robolectric.shadows.ShadowApplication;
import org.robolectric.shadows.ShadowAlertDialog;

import java.util.ArrayList;
import java.util.List;

/**
 * The owner's phone is a fresh install: nothing is granted. No all-files access, no media
 * permission, no usage access. This is the state the app has to survive, so every screen is opened
 * and every settings row is tapped here with the permissions taken away.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NoPermissionTest {

    @Before
    public void denyEverything() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        ShadowApplication app = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        app.denyPermissions(
                "android.permission.READ_EXTERNAL_STORAGE",
                "android.permission.WRITE_EXTERNAL_STORAGE",
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO",
                "android.permission.READ_MEDIA_AUDIO",
                "android.permission.POST_NOTIFICATIONS",
                "android.permission.MANAGE_EXTERNAL_STORAGE",
                "android.permission.PACKAGE_USAGE_STATS");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void settingsRowsWorkWithNoPermissions() {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        List<LinearLayout> rows = rows(a);
        System.out.println("NOPERM rows=" + rows.size());
        for (LinearLayout row : rows) {
            row.performClick();
            idle();
            android.app.Dialog d = ShadowAlertDialog.getLatestAlertDialog();
            if (d != null && d.isShowing()) d.dismiss();
            idle();
            if (a.isFinishing()) throw new AssertionError("a row closed the settings screen");
        }
        for (String e : Ui.guardErrors) System.out.println("NOPERM GUARD " + e);
        a.finish();
        if (Ui.guardFailures > 0) throw new AssertionError(Ui.guardFailures + " rows threw with no permissions");
    }

    @Test
    public void homeAndStorageWorkWithNoPermissions() {
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        for (int i = 0; i < 40; i++) { idle(); try { Thread.sleep(10); } catch (Exception ignored) { } }
        StorageUtils.Volume v = StorageUtils.volumes(a).get(0);
        long[] parts = StorageUtils.parts(v.total, v.partition, v.free,
                StorageUtils.categorySize(a, StorageUtils.CAT_APPS),
                StorageUtils.categorySize(a, StorageUtils.CAT_IMAGES),
                StorageUtils.categorySize(a, StorageUtils.CAT_VIDEO),
                StorageUtils.categorySize(a, StorageUtils.CAT_DOCS),
                StorageUtils.usageAccessGranted(a));
        System.out.println("NOPERM home total=" + v.total + " free=" + v.free + " parts="
                + java.util.Arrays.toString(parts));
        long sum = 0;
        for (long p : parts) sum += p;
        if (v.total > 0) {
            if (sum != v.used()) throw new AssertionError("parts " + sum + " != used " + v.used());
        }
        for (String e : Ui.guardErrors) System.out.println("NOPERM GUARD " + e);
        if (a.isFinishing()) throw new AssertionError("the home screen closed itself");
        a.finish();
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
}
