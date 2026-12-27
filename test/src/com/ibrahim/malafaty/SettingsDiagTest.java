package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Intent;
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
import org.robolectric.shadows.ShadowApplication;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertTrue;

/**
 * Looks for the exception the owner's phone hits, in a state that looks like his phone: Arabic,
 * no permissions, hundreds of installed apps, a mounted card, real storage content. Every row must
 * also do something visible, because "nothing happens" is the fault he reports.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsDiagTest {

    @Before
    public void deviceLikeState() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        ShadowApplication app = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        app.denyPermissions("android.permission.MANAGE_EXTERNAL_STORAGE",
                "android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO",
                "android.permission.READ_MEDIA_AUDIO", "android.permission.POST_NOTIFICATIONS",
                "android.permission.PACKAGE_USAGE_STATS");
        // a few hundred apps, like a real phone
        org.robolectric.shadows.ShadowPackageManager spm = Shadows.shadowOf(RuntimeEnvironment.getApplication().getPackageManager());
        for (int i = 0; i < 220; i++) {
            android.content.pm.PackageInfo pi = new android.content.pm.PackageInfo();
            pi.packageName = "com.example.app" + i;
            pi.applicationInfo = new android.content.pm.ApplicationInfo();
            pi.applicationInfo.packageName = pi.packageName;
            pi.applicationInfo.sourceDir = "/data/app/app" + i + ".apk";
            spm.installPackage(pi);
        }
        CrashLog.clear(RuntimeEnvironment.getApplication());
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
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

    private String label(View row) {
        StringBuilder sb = new StringBuilder();
        collectText(row, sb);
        return sb.toString().trim();
    }

    private void collectText(View v, StringBuilder sb) {
        if (v instanceof android.widget.TextView) sb.append(((android.widget.TextView) v).getText()).append(' ');
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectText(g.getChildAt(i), sb);
        }
    }

    @Test
    public void everyRowDoesSomethingAndNothingThrows() {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        String buildCrash = CrashLog.log(RuntimeEnvironment.getApplication());
        System.out.println("DIAG build crash: " + (buildCrash == null ? "none" : buildCrash));
        List<LinearLayout> rows = rows(a);
        System.out.println("DIAG rows=" + rows.size());
        StringBuilder report = new StringBuilder();
        int dead = 0;
        for (LinearLayout row : rows) {
            String before = prefsSnapshot();
            android.app.Dialog d0 = ShadowAlertDialog.getLatestAlertDialog();
            if (d0 != null && d0.isShowing()) d0.dismiss();
            idle();
            Shadows.shadowOf(a).getNextStartedActivity();
            row.performClick();
            idle();
            android.app.Dialog d = ShadowAlertDialog.getLatestAlertDialog();
            boolean dialog = d != null && d.isShowing();
            if (dialog) d.dismiss();
            Intent started = Shadows.shadowOf(a).getNextStartedActivity();
            boolean changed = !before.equals(prefsSnapshot());
            boolean alive = !a.isFinishing();
            boolean ok = alive && (dialog || started != null || changed);
            if (!ok) dead++;
            report.append(ok ? "OK   " : "DEAD ").append(label(row))
                    .append(" dialog=").append(dialog)
                    .append(" intent=").append(started == null ? "-" : started.getComponent())
                    .append(" pref=").append(changed)
                    .append(" alive=").append(alive).append('\n');
            idle();
        }
        String log = CrashLog.log(RuntimeEnvironment.getApplication());
        System.out.println("DIAG ROWS:\n" + report);
        System.out.println("DIAG crash log: " + (log == null ? "empty" : log));
        System.out.println("DIAG guard errors: " + Ui.guardErrors.size() + " failures=" + Ui.guardFailures);
        a.finish();
        assertTrue("rows that did nothing: " + dead + "\n" + report, dead == 0);
        assertTrue("an exception was logged: " + log, log == null || log.isEmpty());
    }

    /** Every saved value, so a new row cannot look dead just because this list was not updated. */
    private String prefsSnapshot() {
        java.util.TreeMap<String, Object> all = new java.util.TreeMap<>();
        all.putAll(RuntimeEnvironment.getApplication()
                .getSharedPreferences("malafaty_prefs", android.content.Context.MODE_PRIVATE).getAll());
        return all.toString();
    }
}
