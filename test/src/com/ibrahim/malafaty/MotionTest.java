package com.ibrahim.malafaty;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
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
import org.robolectric.shadows.ShadowSystemClock;

import java.time.Duration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The motion switch must really stop the animation, and stay stopped after a restart. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MotionTest {

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Prefs.setReduceMotion(RuntimeEnvironment.getApplication(), false);
        Ui.guardFailures = 0;
    }

    private void idle() {
        for (int i = 0; i < 5; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private BackgroundView bg() {
        BackgroundView v = new BackgroundView(RuntimeEnvironment.getApplication());
        v.setColors(0xFF08222F, 0xFF0F3B52, 0xFF1F7FA8, 0xFF28A7C9);
        v.measure(View.MeasureSpec.makeMeasureSpec(540, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 540, 800);
        v.onAttachedToWindowForTest();
        return v;
    }

    private Bitmap shot(View v) {
        Bitmap b = Bitmap.createBitmap(540, 800, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return b;
    }

    private int differingPixels(Bitmap a, Bitmap b) {
        int n = 0;
        for (int y = 0; y < a.getHeight(); y += 4)
            for (int x = 0; x < a.getWidth(); x += 4)
                if (a.getPixel(x, y) != b.getPixel(x, y)) n++;
        return n;
    }

    @Test
    public void theAnimationRunsAndThenReallyStops() {
        BackgroundView v = bg();
        Bitmap a = shot(v);
        ShadowSystemClock.advanceBy(Duration.ofMillis(4000));
        idle();
        Bitmap b = shot(v);
        int moving = differingPixels(a, b);
        System.out.println("MOTION moving-pixels=" + moving);
        assertTrue("the background does not animate at all when motion is on", moving > 0);

        Prefs.setReduceMotion(RuntimeEnvironment.getApplication(), true);
        v.setMotionEnabled(false);
        idle();
        Bitmap c = shot(v);
        ShadowSystemClock.advanceBy(Duration.ofMillis(8000));
        idle();
        Bitmap d = shot(v);
        int still = differingPixels(c, d);
        System.out.println("MOTION frozen-pixels=" + still + " enabled=" + v.motionEnabled());
        assertEquals("the background kept moving after the switch was turned off", 0, still);
        assertFalse("the view still reports motion on", v.motionEnabled());
        v.pause();
    }

    @Test
    public void theSwitchIsOnTheSettingsScreenAndSurvivesARestart() {
        org.robolectric.android.controller.ActivityController<SettingsActivity> ctl =
                Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity a = ctl.get();
        idle();
        TextView label = find(a.getWindow().getDecorView(), S.t("settings_reduce_motion"));
        assertTrue("the motion switch is not on the settings screen", label != null);
        View row = label;
        while (row != null && !row.isClickable()) row = (View) row.getParent();
        assertTrue("the motion row is not clickable", row != null);
        Switch sw = findSwitch((ViewGroup) row);
        assertTrue("the motion row has no switch", sw != null);
        assertFalse("the switch starts on", sw.isChecked());
        row.performClick();
        idle();
        System.out.println("MOTION switch-checked=" + sw.isChecked() + " saved=" + Prefs.reduceMotion(a));
        assertTrue("the switch did not save the setting", Prefs.reduceMotion(a));
        assertFalse("the settings background still animates", settingsBgMotion(a));
        a.finish();

        // a fresh screen must come up already frozen
        SettingsActivity again = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        TextView l2 = find(again.getWindow().getDecorView(), S.t("settings_reduce_motion"));
        View r2 = l2;
        while (r2 != null && !r2.isClickable()) r2 = (View) r2.getParent();
        Switch s2 = findSwitch((ViewGroup) r2);
        assertTrue("after a restart the switch is not on", s2 != null && s2.isChecked());
        assertFalse("after a restart the background animates again", settingsBgMotion(again));
        again.finish();
        Prefs.setReduceMotion(RuntimeEnvironment.getApplication(), false);
    }

    private boolean settingsBgMotion(SettingsActivity a) {
        BackgroundView v = findBg((ViewGroup) a.findViewById(android.R.id.content));
        assertTrue("no background on the settings screen", v != null);
        return v.motionEnabled();
    }

    private BackgroundView findBg(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof BackgroundView) return (BackgroundView) v;
            if (v instanceof ViewGroup) {
                BackgroundView r = findBg((ViewGroup) v);
                if (r != null) return r;
            }
        }
        return null;
    }

    private Switch findSwitch(View root) {
        if (!(root instanceof ViewGroup)) return root instanceof Switch ? (Switch) root : null;
        return findSwitchIn((ViewGroup) root);
    }

    private Switch findSwitchIn(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof Switch) return (Switch) v;
            if (v instanceof ViewGroup) {
                Switch r = findSwitchIn((ViewGroup) v);
                if (r != null) return r;
            }
        }
        return null;
    }

    private TextView find(View root, String text) {
        return root instanceof ViewGroup ? findIn((ViewGroup) root, text) : null;
    }

    private TextView findIn(ViewGroup g, String text) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof TextView && text.contentEquals(((TextView) v).getText())) return (TextView) v;
            if (v instanceof ViewGroup) {
                TextView r = findIn((ViewGroup) v, text);
                if (r != null) return r;
            }
        }
        return null;
    }
}
