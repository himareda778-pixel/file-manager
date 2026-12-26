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
            System.out.println("== settings stress, pass " + (pass + 1) + " ==");
            for (View v : rows) {
                System.out.println("row: " + describe(v));
                for (int press = 0; press < 2; press++) {
                    try {
                        v.performClick();
                    } catch (Throwable t) {
                        throw new AssertionError("row " + describe(v) + " press " + press + ": " + t, t);
                    }
                    idle();
                    android.app.Dialog d = ShadowAlertDialog.getLatestAlertDialog();
                    boolean open = d != null && d.isShowing();
                    if (open) d.dismiss();
                    idle();
                    System.out.println("   press " + (press + 1) + ": ok, dialog=" + open
                            + ", activity alive=" + !a.isFinishing());
                }
            }
            System.out.println("pass " + (pass + 1) + " finished with no crash");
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
        if (v instanceof android.widget.TextView) return ((android.widget.TextView) v).getText().toString();
        if (v instanceof ViewGroup) {
            String t = firstText((ViewGroup) v);
            if (t != null && !t.isEmpty()) return t;
        }
        return v.getClass().getSimpleName();
    }

    private String firstText(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c instanceof android.widget.TextView) {
                CharSequence cs = ((android.widget.TextView) c).getText();
                if (cs != null && cs.length() > 0) return cs.toString();
            }
            if (c instanceof ViewGroup) {
                String t = firstText((ViewGroup) c);
                if (t != null && !t.isEmpty()) return t;
            }
        }
        return null;
    }
}
