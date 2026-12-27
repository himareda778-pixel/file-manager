package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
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
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * The diagnostics the owner needs: a saved exception shows up on the home screen by itself, the
 * guard really records what it swallows, and a real touch reaches every settings row.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DiagnosticsTest {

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
        CrashLog.clear(RuntimeEnvironment.getApplication());
        CrashLog.clearTrail(RuntimeEnvironment.getApplication());
        SettingsActivity.debugThrowRow = null;
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private MainActivity home() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        return a;
    }

    private TextView findText(View v, String needle) {
        if (v instanceof TextView && ((TextView) v).getText() != null
                && ((TextView) v).getText().toString().contains(needle)) return (TextView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView r = findText(g.getChildAt(i), needle);
                if (r != null) return r;
            }
        }
        return null;
    }

    @Test
    public void noErrorMeansNoStrip() {
        MainActivity a = home();
        assertNull("a strip showed with no error saved", findText(a.getWindow().getDecorView(), "خطأ محفوظ"));
        a.finish();
    }

    @Test
    public void aSavedErrorShowsOnTheHomeScreenAndExpandsToTheFullStack() {
        CrashLog.record(RuntimeEnvironment.getApplication(), "guard-failed", "الترتيب الافتراضي",
                new IllegalStateException("row blew up"));
        MainActivity a = home();
        TextView strip = findText(a.getWindow().getDecorView(), "خطأ محفوظ");
        assertNotNull("the saved error was not shown on the home screen", strip);
        String line = strip.getText().toString();
        System.out.println("STRIP " + line);
        assertTrue("the strip does not name the exception class", line.contains("IllegalStateException"));
        assertTrue("the strip does not show the first line of the message", line.contains("row blew up"));

        View clickable = strip;
        while (clickable != null && !clickable.isClickable()) clickable = (View) clickable.getParent();
        assertNotNull("the strip is not tappable", clickable);
        clickable.performClick();
        idle();
        TextView detail = findText(a.getWindow().getDecorView(), "تفاصيل آخر خطأ");
        assertNotNull("tapping the strip opened no details", detail);
        TextView body = findText(a.getWindow().getDecorView(), "at com.ibrahim.malafaty");
        assertNotNull("the expanded view has no stack trace", body);
        TextView trail = findText(a.getWindow().getDecorView(), "الترتيب الافتراضي");
        assertNotNull("the expanded view does not show which row failed", trail);
        System.out.println("STRIP detail-lines=" + body.getText().toString().split("\n").length);
        a.finish();
    }

    @Test
    public void theGuardRecordsWhatItSwallows() {
        SettingsActivity.debugThrowRow = "الترتيب الافتراضي";
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        LinearLayout row = rowByTitle(a, "الترتيب الافتراضي");
        assertNotNull("the row is not on the settings screen", row);
        row.performClick();
        idle();
        assertEquals("the guard did not count the failure", 1, Ui.guardFailures);
        String header = CrashLog.lastHeader(a);
        System.out.println("GUARD header=" + header);
        assertNotNull("nothing was saved for the strip", header);
        assertTrue("the saved header does not name the exception", header.contains("IllegalStateException"));
        assertTrue("the saved header does not name the row", header.contains("الترتيب الافتراضي"));
        assertTrue("the row label is not in the trail", CrashLog.trail(a, 20).contains("الترتيب الافتراضي"));
        assertTrue("the screen closed when a row failed", !a.isFinishing());
        a.finish();

        // and the home screen picks it up with nothing pressed
        MainActivity h = home();
        assertNotNull("the home screen did not show the failure", findText(h.getWindow().getDecorView(), "IllegalStateException"));
        h.finish();
        SettingsActivity.debugThrowRow = null;
    }

    @Test
    public void aRealTouchReachesTheSettingsRows() {
        Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        View decor = a.getWindow().getDecorView();
        // a tall window so every row is inside the viewport: this test is about touch routing,
        // not about scrolling
        decor.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(4200, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1080, 4200);
        idle();

        String[] titles = {"إظهار الملفات المخفية", "عن التطبيق", "الترتيب الافتراضي"};
        for (String title : titles) {
            decor.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(4200, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, 1080, 4200);
            idle();
            LinearLayout row = rowByTitle(a, title);
            assertNotNull("row missing: " + title, row);
            boolean hit = touch(decor, row);
            idle();
            String trail = CrashLog.trail(a, 6);
            System.out.println("TOUCH " + title + " reached=" + hit + " trail=" + trail.replace("\n", " / "));
            assertTrue("a real touch never reached the row: " + title, hit);
            android.app.Dialog d = ShadowAlertDialog.getLatestAlertDialog();
            if (d != null && d.isShowing()) d.dismiss();
            idle();
        }
        a.finish();
    }

    /** Sends a real down/up pair through the window, the way a finger does. */
    private boolean touch(View decor, View target) {
        int[] loc = new int[2];
        target.getLocationInWindow(loc);
        float x = loc[0] + target.getWidth() / 2f;
        float y = loc[1] + target.getHeight() / 2f;
        long t = SystemClock.uptimeMillis();
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0);
        boolean consumedDown = decor.dispatchTouchEvent(down);
        boolean consumedUp = decor.dispatchTouchEvent(up);
        down.recycle();
        up.recycle();
        return consumedDown && consumedUp;
    }

    private LinearLayout rowByTitle(Activity a, String title) {
        List<LinearLayout> rows = new ArrayList<>();
        View content = a.findViewById(android.R.id.content);
        if (content instanceof ViewGroup) collect((ViewGroup) content, rows);
        for (LinearLayout r : rows) {
            TextView t = findText(r, title);
            if (t != null && t.getText().toString().equals(title)) return r;
        }
        return null;
    }

    private void collect(ViewGroup g, List<LinearLayout> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ViewGroup) collect((ViewGroup) v, out);
        }
        if (g instanceof LinearLayout && g.isClickable()) out.add((LinearLayout) g);
    }
}
