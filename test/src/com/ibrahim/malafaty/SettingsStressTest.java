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
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import java.util.ArrayList;
import java.util.List;

/** Every settings row, pressed twice in a row, the way a thumb does it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
public class SettingsStressTest {

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    @Test
    public void everyRowSurvivesTwoPresses() {
        for (int pass = 0; pass < 2; pass++) {
            Activity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
            idle();
            ViewGroup page = (ViewGroup) ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
            List<View> rows = new ArrayList<>();
            collect(page, rows);
            for (View v : rows) {
                for (int press = 0; press < 2; press++) {
                    try {
                        v.performClick();
                    } catch (Throwable t) {
                        throw new AssertionError("row " + describe(v) + " press " + press + ": " + t, t);
                    }
                    idle();
                    android.app.Dialog d = ShadowAlertDialog.getLatestAlertDialog();
                    if (d != null && d.isShowing()) d.dismiss();
                    idle();
                }
            }
            a.finish();
        }
    }

    private void idle() {
        for (int i = 0; i < 4; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private void collect(ViewGroup g, List<View> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof ViewGroup) collect((ViewGroup) v, out);
            else if (v.isClickable() && !(v instanceof android.widget.Switch)) out.add(v);
        }
        if (g.isClickable() && g instanceof LinearLayout) out.add(g);
    }

    private String describe(View v) {
        if (v instanceof android.widget.TextView) return "text:" + ((android.widget.TextView) v).getText();
        return v.getClass().getSimpleName();
    }
}
