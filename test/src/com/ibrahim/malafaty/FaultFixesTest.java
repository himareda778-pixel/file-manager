package com.ibrahim.malafaty;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Environment;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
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
import org.robolectric.android.controller.ActivityController;

import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/** Fault 3: a section opens with a way back. Fault 4: the chosen font is really applied. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FaultFixesTest {

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Prefs.setFontFamily(RuntimeEnvironment.getApplication(), "default");
        Prefs.setFontScale(RuntimeEnvironment.getApplication(), 1f);
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
    }

    private void idle() {
        for (int i = 0; i < 5; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private ViewGroup page(Activity a) {
        FrameLayout root = (FrameLayout) a.findViewById(android.R.id.content);
        ViewGroup wrap = (ViewGroup) root.getChildAt(0);
        return (ViewGroup) wrap.getChildAt(1);
    }

    @Test
    public void aSectionOpensWithAVisibleBackArrowThatClosesIt() {
        android.content.Intent i = new android.content.Intent(RuntimeEnvironment.getApplication(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, Environment.getExternalStorageDirectory().getAbsolutePath());
        ActivityController<BrowserActivity> ctl = Robolectric.buildActivity(BrowserActivity.class, i).setup();
        BrowserActivity a = ctl.get();
        idle();
        ViewGroup bar = (ViewGroup) page(a).getChildAt(0);
        View back = bar.getChildAt(0);
        System.out.println("BACK first-screen visibility=" + back.getVisibility() + " (0=VISIBLE)");
        assertSame("the first screen of a section shows no back control", View.VISIBLE, back.getVisibility());
        back.performClick();
        idle();
        assertTrue("the back control on the first screen did not leave the section", a.isFinishing());
    }

    @Test
    public void aPickedFontFamilyReachesEveryTextView() {
        android.content.Context c = RuntimeEnvironment.getApplication();
        Typeface before = Ui.text(c, "x", 14f, 0xFF000000, false).getTypeface();
        Prefs.setFontFamily(c, "serif");
        Typeface after = Ui.text(c, "x", 14f, 0xFF000000, false).getTypeface();
        System.out.println("FONT default=" + before + " serif=" + after);
        assertNotSame("the font family is saved but the text keeps the default typeface", before, after);
        Prefs.setFontFamily(c, "monospace");
        Typeface mono = Ui.text(c, "x", 14f, 0xFF000000, false).getTypeface();
        assertNotSame("a second family gives the same typeface", after, mono);
    }

    @Test
    public void pickingAFontInTheFontScreenChangesThePreviewAtOnce() {
        Prefs.setFontFamily(RuntimeEnvironment.getApplication(), "default");
        ActivityController<FontActivity> ctl = Robolectric.buildActivity(FontActivity.class).setup();
        FontActivity a = ctl.get();
        idle();
        TextView previewBefore = find(page(a), S.t("font_preview_text"));
        assertTrue("no preview text on the font screen", previewBefore != null);
        Typeface t0 = previewBefore.getTypeface();

        TextView serifLabel = find(page(a), S.t("family_serif"));
        assertTrue("the serif row is not on the font screen", serifLabel != null);
        View serifRow = serifLabel;
        while (serifRow != null && !serifRow.isClickable()) serifRow = (View) serifRow.getParent();
        assertTrue("the serif row is not clickable", serifRow != null);
        serifRow.performClick();
        idle();
        TextView previewAfter = find(page(a), S.t("font_preview_text"));
        Typeface t1 = previewAfter.getTypeface();
        System.out.println("FONT preview before=" + t0 + " after=" + t1 + " saved=" + Prefs.fontFamily(a));
        assertTrue("the family was not saved", "serif".equals(Prefs.fontFamily(a)));
        assertNotSame("the preview still draws in the old typeface", t0, t1);
        a.finish();
    }

    private TextView find(ViewGroup g, String text) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof TextView && text.contentEquals(((TextView) v).getText())) return (TextView) v;
            if (v instanceof ViewGroup) {
                TextView r = find((ViewGroup) v, text);
                if (r != null) return r;
            }
        }
        return null;
    }
}
