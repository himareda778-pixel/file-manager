package com.ibrahim.malafaty;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Environment;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Browsing the storage the way the owner does it, and what the app says when it cannot.
 *
 * <p>He reported: opening "تفاصيل المساحة" then "النظام" showed a card that only said the folder
 * cannot be read. The cause is that system space is not a folder at all, and that the folder the
 * old code opened (Android/) is protected without the All-files permission. These tests pin the
 * new behaviour: the system part explains itself, a folder that needs the permission offers it,
 * and a folder Android protects from every app says so instead of failing silently.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
public class StorageBrowseTest {

    private android.content.Context app;

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        S.setLang("ar");
        app = RuntimeEnvironment.getApplication();
        Prefs.setThemeId(app, "cosmos");
        Prefs.setNightMode(app, "dark");
        CrashLog.clear(app);
        Ui.guardFailures = 0;
        Ui.guardErrors.clear();
        StorageUtils.allFilesOverride = null;
    }

    @After
    public void tearDown() {
        StorageUtils.allFilesOverride = null;
    }

    private void idle() {
        for (int i = 0; i < 6; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private BrowserActivity browser(String path) {
        Intent i = new Intent(app, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, path);
        i.putExtra(BrowserActivity.EXTRA_TITLE, S.t("title_system_files"));
        BrowserActivity b = Robolectric.buildActivity(BrowserActivity.class, i).setup().get();
        idle();
        return b;
    }

    // ---------------------------------------------------------------- the system part

    @Test
    public void theSystemPartExplainsItselfInsteadOfOpeningAFolder() throws Exception {
        MainActivity home = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("openPartNow", int.class);
        m.setAccessible(true);
        m.invoke(home, 0);           // 0 = النظام
        idle();

        Intent started = Shadows.shadowOf(home).getNextStartedActivity();
        assertNull("the system part still opens a folder browser", started);

        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("the system part opened nothing at all", d);
        String title = String.valueOf(Shadows.shadowOf(d).getTitle());
        String body = message(d);
        System.out.println("SYSTEM PART title=" + title + " body=" + body);
        assertTrue("the system part does not name itself", title.contains(S.t("system_space_title")));
        assertTrue("the explanation is missing", body.contains(S.t("system_space_body")));
        d.dismiss();
        home.finish();
    }

    // ---------------------------------------------------------------- a folder that needs the permission

    @Test
    public void aFolderThatNeedsAllFilesOffersThePermission() throws Exception {
        StorageUtils.allFilesOverride = false;         // what his phone looked like
        File hidden = new File(Environment.getExternalStorageDirectory(), "Android");
        BrowserActivity b = browser(hidden.getAbsolutePath());
        idle();

        String msg = emptyMessage(b);
        System.out.println("NO PERMISSION message=" + msg.replace('\n', '/'));
        assertTrue("the card does not say what is missing: " + msg, msg.contains(S.t("browser_need_all")));

        View action = emptyAction(b);
        assertNotNull("the card offers no way to grant it", action);
        assertEquals("the button does not name the permission", S.t("browser_grant_all"),
                ((TextView) action).getText().toString());

        action.performClick();
        idle();
        Intent i = Shadows.shadowOf(b).getNextStartedActivity();
        assertNotNull("the button does not open the permission screen", i);
        System.out.println("GRANT intent=" + i.getAction() + " data=" + i.getData());
        assertTrue("it does not open All files access",
                String.valueOf(i.getAction()).contains("MANAGE_APP_ALL_FILES_ACCESS_PERMISSION")
                        || String.valueOf(i.getAction()).contains("MANAGE_ALL_FILES_ACCESS_PERMISSION"));
        assertTrue("it does not point at this app", String.valueOf(i.getData()).contains(b.getPackageName()));
        b.finish();
    }

    @Test
    public void withThePermissionAGenuinelyProtectedFolderOffersTheWayUp() throws Exception {
        StorageUtils.allFilesOverride = true;          // permission granted
        File ext = Environment.getExternalStorageDirectory();
        File androidDir = new File(ext, "Android");
        androidDir.mkdirs();
        File hidden = new File(androidDir, "data");    // Android hides this from every app

        BrowserActivity b = browser(hidden.getAbsolutePath());
        idle();
        String msg = emptyMessage(b);
        System.out.println("PROTECTED message=" + msg.replace('\n', '/'));
        assertTrue("it does not explain why: " + msg, msg.contains(S.t("browser_unreadable_why")));

        View action = emptyAction(b);
        assertNotNull("no way out of the dead end", action);
        assertEquals(S.t("browser_open_parent"), ((TextView) action).getText().toString());
        action.performClick();
        idle();
        assertTrue("the screen closed instead of moving up", !b.isFinishing());
        b.finish();
    }

    // ---------------------------------------------------------------- the two folders Android keeps shut

    @Test
    public void tappingAndroidDataExplainsInsteadOfFailing() throws Exception {
        BrowserActivity b = browser(Environment.getExternalStorageDirectory().getAbsolutePath());
        java.lang.reflect.Method m = BrowserActivity.class.getDeclaredMethod("isProtected", String.class);
        m.setAccessible(true);
        String ext = Environment.getExternalStorageDirectory().getAbsolutePath();
        assertTrue("Android/data is not recognised as protected", (Boolean) m.invoke(b, ext + "/Android/data"));
        assertTrue("Android/obb is not recognised as protected", (Boolean) m.invoke(b, ext + "/Android/obb"));
        assertTrue("a trailing slash breaks it", (Boolean) m.invoke(b, ext + "/Android/data/"));
        assertTrue("Android/media is wrongly treated as protected",
                !((Boolean) m.invoke(b, ext + "/Android/media")));
        assertTrue("a normal folder is wrongly treated as protected",
                !((Boolean) m.invoke(b, ext + "/Download")));

        java.lang.reflect.Method show = BrowserActivity.class.getDeclaredMethod("showProtected");
        show.setAccessible(true);
        show.invoke(b);
        idle();
        AlertDialog d = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull("tapping a protected folder shows nothing", d);
        String title = String.valueOf(Shadows.shadowOf(d).getTitle());
        System.out.println("PROTECTED DIALOG title=" + title);
        assertEquals(S.t("browser_protected_title"), title);
        assertTrue("the explanation is missing", message(d).contains(S.t("browser_protected_body")));
        d.dismiss();
        b.finish();
    }

    @Test
    public void aReadableFolderStillListsItsContents() {
        StorageUtils.allFilesOverride = true;
        File ext = Environment.getExternalStorageDirectory();
        File dir = new File(ext, "Download");
        dir.mkdirs();
        try {
            File f = new File(dir, "note.txt");
            java.io.FileOutputStream out = new java.io.FileOutputStream(f);
            out.write("hello".getBytes());
            out.close();
        } catch (Exception ignored) { }

        BrowserActivity b = browser(dir.getAbsolutePath());
        idle();
        List<String> names = new ArrayList<>();
        collectText(b.getWindow().getDecorView(), names);
        System.out.println("LISTING = " + names);
        boolean listed = false;
        for (String n : names) if (n.contains("note.txt")) listed = true;
        assertTrue("a readable folder shows nothing: " + names, listed);
        assertNull("the empty card is showing on a folder with a file in it", emptyMessage(b));
        b.finish();
    }

    // ---------------------------------------------------------------- helpers

    private String emptyMessage(Activity a) {
        for (TextView t : texts(a)) {
            if (!t.isShown()) continue;              // the empty card is gone on a folder with files
            String s = t.getText().toString();
            if (s.contains(S.t("browser_need_all")) || s.contains(S.t("browser_unreadable_why"))
                    || s.contains(S.t("browser_missing"))) return s;
        }
        return null;
    }

    private View emptyAction(Activity a) {
        for (TextView t : texts(a)) {
            String s = t.getText().toString();
            if ((s.equals(S.t("browser_grant_all")) || s.equals(S.t("browser_open_parent"))) && t.isShown())
                return t;
        }
        return null;
    }

    private String message(AlertDialog d) {
        StringBuilder sb = new StringBuilder();
        collectText(d.getWindow().getDecorView(), sb == null ? new ArrayList<>() : new ArrayList<>());
        List<String> all = new ArrayList<>();
        collectText(d.getWindow().getDecorView(), all);
        for (String s : all) sb.append(s).append('\n');
        return sb.toString();
    }

    private List<TextView> texts(Activity a) {
        List<TextView> out = new ArrayList<>();
        collect(a.getWindow().getDecorView(), out);
        return out;
    }

    private void collect(View v, List<TextView> out) {
        if (v instanceof TextView) out.add((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private void collectText(View v, List<String> out) {
        if (v instanceof TextView) out.add(((TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectText(g.getChildAt(i), out);
        }
    }
}
