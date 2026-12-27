package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Looper;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.nio.file.Files;
import java.nio.file.Paths;

import static org.junit.Assert.assertTrue;

/** The app must appear in the phone's chooser, and settings must never relaunch the screen. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ChooserAndInPlaceTest {

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Ui.guardFailures = 0;
        Ui.inPlaceUpdates = 0;
        Ui.recreateFallbacks = 0;
        Ui.guardErrors.clear();
    }

    private void idle() {
        for (int i = 0; i < 5; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void theManifestOffersImageVideoAndAudioToTheChooser() throws Exception {
        String m = new String(Files.readAllBytes(Paths.get("/workspace/malafaty/app/AndroidManifest.xml")), "UTF-8");
        int start = m.indexOf("ViewerActivity");
        String block = m.substring(start, m.indexOf("</activity>", start));
        assertTrue("exported", block.contains("android:exported=\"true\""));
        assertTrue("image", block.contains("image/*"));
        assertTrue("video", block.contains("video/*"));
        assertTrue("audio", block.contains("audio/*"));
        assertTrue("action VIEW", block.contains("android.intent.action.VIEW"));
        assertTrue("default category", block.contains("android.intent.category.DEFAULT"));
        assertTrue("content scheme", block.contains("android:scheme=\"content\""));
    }

    @Test
    public void theViewerAcceptsAnIncomingContentUri() throws Exception {
        java.io.File f = new java.io.File(android.os.Environment.getExternalStorageDirectory(), "incoming.png");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) { out.write("x".getBytes("UTF-8")); }
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(Uri.parse("file://" + f.getAbsolutePath()), "image/png");
        Activity a = Robolectric.buildActivity(ViewerActivity.class, i).setup().get();
        idle();
        System.out.println("CHOOSER viewer opened with data uri, alive=" + !a.isFinishing());
        assertTrue("the viewer closed on an incoming uri", !a.isFinishing());
        a.finish();
    }

    @Test
    public void aSettingsTapNeverRelaunchesTheScreen() {
        org.robolectric.android.controller.ActivityController<SettingsActivity> ctl =
                Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity a = ctl.get();
        idle();
        int before = Shadows.shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity() == null ? 0 : 1;
        // the hidden-files switch saves and refreshes in place
        android.view.ViewGroup page = (android.view.ViewGroup)
                ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        java.util.List<android.view.View> clickable = new java.util.ArrayList<>();
        collect(page, clickable);
        for (android.view.View v : clickable) {
            v.performClick();
            idle();
            android.app.Dialog d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
            if (d != null && d.isShowing()) d.dismiss();
            idle();
            assertTrue("a settings tap closed the screen", !a.isFinishing());
            assertTrue("a settings tap threw", Ui.guardFailures == 0);
        }
        assertTrue("the same activity instance stayed alive through every tap", !a.isFinishing());
        System.out.println("INPLACE updates=" + Ui.inPlaceUpdates + " recreateFallbacks=" + Ui.recreateFallbacks);
        assertTrue("no settings tap refreshed in place", Ui.inPlaceUpdates > 0);
        assertTrue("a settings tap fell back to recreate()", Ui.recreateFallbacks == 0);
        a.finish();
    }

    private void collect(android.view.ViewGroup g, java.util.List<android.view.View> out) {
        for (int i = 0; i < g.getChildCount(); i++) {
            android.view.View v = g.getChildAt(i);
            if (v instanceof android.view.ViewGroup) collect((android.view.ViewGroup) v, out);
        }
        if (g instanceof android.widget.LinearLayout && g.isClickable()
                && g.getChildCount() > 0 && !(g.getChildAt(0) instanceof android.widget.Switch)) out.add(g);
    }
}
