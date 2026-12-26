package com.ibrahim.malafaty;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Environment;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
public class FlowTest {

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    private File root() { return Environment.getExternalStorageDirectory(); }

    private File dir(String name) {
        File d = new File(root(), name);
        d.mkdirs();
        return d;
    }

    private void write(File dir, String name, int bytes) throws Exception {
        File f = new File(dir, name);
        try (FileOutputStream o = new FileOutputStream(f)) { o.write(new byte[bytes]); }
    }

    @Test
    public void manyFilesListQuickly() throws Exception {
        File d = dir("many");
        for (int i = 0; i < 400; i++) write(d, "ملف رقم " + i + ".txt", 10);
        long t0 = System.currentTimeMillis();
        List<FileItem> items = MediaRepo.dir(RuntimeEnvironment.getApplication(), d, false);
        long ms = System.currentTimeMillis() - t0;
        assertEquals(400, items.size());
        assertTrue("listing took " + ms + "ms", ms < 5000);
    }

    @Test
    public void longFileNameFits() throws Exception {
        File d = dir("longname");
        String longName = "تقرير مفصل جدا عن كل الملفات اللي في الجهاز ومساحتها بالتفصيل الممل جدا جدا.txt";
        write(d, longName, 5);
        List<FileItem> items = MediaRepo.dir(RuntimeEnvironment.getApplication(), d, false);
        assertEquals(1, items.size());
        assertEquals(longName, items.get(0).name);
        Intent i = new Intent(RuntimeEnvironment.getApplication(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, d.getAbsolutePath());
        ActivityController<BrowserActivity> ctl = Robolectric.buildActivity(BrowserActivity.class, i).setup();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertNotNull(ctl.get());
        ctl.pause().stop().destroy();
    }

    @Test
    public void listModeStarts() {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setGridView(c, false);
        File d = dir("listmode");
        try { write(d, "a.txt", 100); } catch (Exception ignored) { }
        Intent i = new Intent(c, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, d.getAbsolutePath());
        ActivityController<BrowserActivity> ctl = Robolectric.buildActivity(BrowserActivity.class, i).setup();
        assertNotNull(ctl.get());
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        ctl.pause().stop().destroy();
        Prefs.setGridView(c, true);
    }

    @Test
    public void emptyFolderShowsEmptyState() {
        Context c = RuntimeEnvironment.getApplication();
        File d = dir("emptydir");
        Intent i = new Intent(c, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, d.getAbsolutePath());
        ActivityController<BrowserActivity> ctl = Robolectric.buildActivity(BrowserActivity.class, i).setup();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertNotNull(ctl.get());
        ctl.pause().stop().destroy();
    }

    @Test
    public void missingFolderDoesNotCrash() {
        Context c = RuntimeEnvironment.getApplication();
        Intent i = new Intent(c, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, new File(root(), "does-not-exist-xyz").getAbsolutePath());
        ActivityController<BrowserActivity> ctl = Robolectric.buildActivity(BrowserActivity.class, i).setup();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertNotNull(ctl.get());
        ctl.pause().stop().destroy();
    }

    @Test
    public void pickModeStarts() {
        Context c = RuntimeEnvironment.getApplication();
        File d = dir("pickmode");
        dir("pickmode/sub");
        Intent i = new Intent(c, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_PICK);
        i.putExtra(BrowserActivity.EXTRA_PATH, d.getAbsolutePath());
        ActivityController<BrowserActivity> ctl = Robolectric.buildActivity(BrowserActivity.class, i).setup();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertNotNull(ctl.get());
        ctl.pause().stop().destroy();
    }

    @Test
    public void copyAndMoveBetweenFolders() throws Exception {
        File a = dir("copyA"), b = dir("copyB");
        write(a, "ملف.txt", 2048);
        File src = new File(a, "ملف.txt");
        assertTrue(FileOps.copyRecursive(src, FileOps.uniqueTarget(b, "ملف.txt")));
        assertTrue(new File(b, "ملف.txt").exists());
        assertEquals(2048, new File(b, "ملف.txt").length());
        assertTrue(src.exists());
        assertTrue(FileOps.move(src, new File(b, "منقول.txt")));
        assertFalse(src.exists());
        assertTrue(new File(b, "منقول.txt").exists());
    }

    @Test
    public void lockUnlocksWithRightPassword() {
        Context c = RuntimeEnvironment.getApplication();
        SettingsActivity.savePassword(c, "4321");
        Prefs.setLockEnabled(c, true);
        Prefs.setLockMode(c, "password");
        App.unlocked = false;
        ActivityController<LockActivity> ctl = Robolectric.buildActivity(LockActivity.class).setup();
        LockActivity a = ctl.get();
        assertNotNull(a);
        android.widget.EditText input = find(a.getWindow().getDecorView(), android.widget.EditText.class);
        assertNotNull(input);
        input.setText("4321");
        android.widget.TextView go = findText(a.getWindow().getDecorView(), "دخول");
        assertNotNull(go);
        go.performClick();
        assertTrue(App.unlocked);
        ctl.pause().stop().destroy();
        Prefs.setLockEnabled(c, false);
        App.unlocked = true;
    }

    @Test
    public void storageStylePersists() {
        Context c = RuntimeEnvironment.getApplication();
        assertEquals("bar", Prefs.storageStyle(c));
        Prefs.setStorageStyle(c, "circle");
        assertEquals("circle", Prefs.storageStyle(c));
        Prefs.setStorageStyle(c, "bar");
    }

    @Test
    public void storageCheckRuns() {
        Context c = RuntimeEnvironment.getApplication();
        Prefs.setStorageNotify(c, true);
        Prefs.setStorageThreshold(c, 10);
        StorageJobService.checkNow(c);
        StorageJobService.schedule(c);
        StorageJobService.cancel(c);
        Prefs.setStorageNotify(c, false);
    }

    @Test
    public void trashEmptyState() {
        Context c = RuntimeEnvironment.getApplication();
        FileOps.emptyTrash(c);
        ActivityController<TrashActivity> ctl = Robolectric.buildActivity(TrashActivity.class).setup();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertNotNull(ctl.get());
        ctl.pause().stop().destroy();
    }

    @SuppressWarnings("unchecked")
    private <T extends android.view.View> T find(android.view.View v, Class<T> cls) {
        if (cls.isInstance(v)) return (T) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                T r = find(g.getChildAt(i), cls);
                if (r != null) return r;
            }
        }
        return null;
    }

    private android.widget.TextView findText(android.view.View v, String text) {
        if (v instanceof android.widget.TextView) {
            CharSequence t = ((android.widget.TextView) v).getText();
            if (t != null && t.toString().equals(text)) return (android.widget.TextView) v;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                android.widget.TextView r = findText(g.getChildAt(i), text);
                if (r != null) return r;
            }
        }
        return null;
    }
}
