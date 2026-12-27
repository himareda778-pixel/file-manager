package com.ibrahim.malafaty;

import android.content.Intent;
import android.os.Environment;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridView;
import android.widget.ListView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Every section keeps its own view mode; one section never forces its shape on another. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SectionViewTest {

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Prefs.clearSectionViews(RuntimeEnvironment.getApplication());
        Prefs.setGridView(RuntimeEnvironment.getApplication(), true);
        StorageUtils.allFilesOverride = true;
        Ui.guardFailures = 0;
    }

    private void idle() {
        for (int i = 0; i < 5; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private BrowserActivity open(int mode) {
        Intent i = new Intent(RuntimeEnvironment.getApplication(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, mode);
        if (mode == BrowserActivity.MODE_DIR)
            i.putExtra(BrowserActivity.EXTRA_PATH, Environment.getExternalStorageDirectory().getAbsolutePath());
        BrowserActivity a = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
        idle();
        return a;
    }

    /** true when the screen is showing a grid, false when it is showing rows. */
    private boolean showsGrid(BrowserActivity a) {
        return find(a.findViewById(android.R.id.content)) != null;
    }

    private View find(View v) {
        if (v instanceof GridView) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = find(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private boolean hasList(BrowserActivity a) {
        return findList(a.findViewById(android.R.id.content)) != null;
    }

    private View findList(View v) {
        if (v instanceof ListView) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View r = findList(g.getChildAt(i));
                if (r != null) return r;
            }
        }
        return null;
    }

    private void tapViewToggle(BrowserActivity a) {
        ViewGroup content = (ViewGroup) a.findViewById(android.R.id.content);
        ViewGroup wrap = (ViewGroup) content.getChildAt(0);
        ViewGroup page = (ViewGroup) wrap.getChildAt(1);
        ViewGroup bar = (ViewGroup) page.getChildAt(0);
        // back(0), gap(1), titles(2), sort(3), gap(4), view toggle(5)
        bar.getChildAt(5).performClick();
        idle();
    }

    @Test
    public void musicCanStayRowsWhileVideosStayAGrid() {
        BrowserActivity audio = open(BrowserActivity.MODE_AUDIO);
        assertTrue("audio does not start as a grid", showsGrid(audio));
        tapViewToggle(audio);
        assertTrue("audio did not switch to rows", hasList(audio));
        System.out.println("VIEW audio saved=" + Prefs.viewMode(RuntimeEnvironment.getApplication(), "audio")
                + " video saved=" + Prefs.viewMode(RuntimeEnvironment.getApplication(), "video"));
        audio.finish();

        BrowserActivity video = open(BrowserActivity.MODE_VIDEO);
        assertTrue("changing audio also changed video", showsGrid(video));
        assertTrue("video is not a grid any more", !hasList(video));
        video.finish();

        BrowserActivity audioAgain = open(BrowserActivity.MODE_AUDIO);
        assertTrue("audio did not remember its rows", hasList(audioAgain));
        assertTrue("audio came back as a grid", !showsGrid(audioAgain));
        audioAgain.finish();
    }

    @Test
    public void theHomeDefaultIsNotTouchedByASection() {
        Prefs.setGridView(RuntimeEnvironment.getApplication(), true);
        BrowserActivity docs = open(BrowserActivity.MODE_DOCS);
        tapViewToggle(docs);
        docs.finish();
        assertTrue("a section changed the home default", Prefs.gridView(RuntimeEnvironment.getApplication()));
        assertEquals("docs", Prefs.viewMode(RuntimeEnvironment.getApplication(), "docs"), "list");
        assertEquals("folders follow the home default", Prefs.viewMode(RuntimeEnvironment.getApplication(), "folders"), "grid");
    }

    @Test
    public void aFreshInstallStillFollowsTheHomeDefault() {
        Prefs.clearSectionViews(RuntimeEnvironment.getApplication());
        Prefs.setGridView(RuntimeEnvironment.getApplication(), false);
        BrowserActivity images = open(BrowserActivity.MODE_IMAGES);
        assertTrue("an unset section ignored the home default", hasList(images));
        images.finish();
        Prefs.setGridView(RuntimeEnvironment.getApplication(), true);
    }
}
