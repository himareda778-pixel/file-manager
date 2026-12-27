package com.ibrahim.malafaty;

import android.app.Activity;
import android.os.Environment;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.android.controller.ActivityController;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE)
public class SmokeTest {

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }


    private File root() {
        return Environment.getExternalStorageDirectory();
    }

    private File makeFile(String name, String body) throws Exception {
        File f = new File(root(), name);
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(body.getBytes());
        }
        return f;
    }

    private String sz(long b) {
        return StorageUtils.formatSize(b).replace("\u2066", "").replace("\u2069", "");
    }


    @Test
    public void sizeFormatting() {
        S.setLang("ar");
        assertEquals("0 بايت", sz(0));
        assertEquals("512 بايت", sz(512));
        assertEquals("1 كيلوبايت", sz(1000));
        assertEquals("1.5 كيلوبايت", sz(1500));
        assertEquals("1 ميجابايت", sz(1_000_000L));
        assertEquals("1.6 جيجابايت", sz((long) (1.5 * 1024 * 1024 * 1024)));
        assertEquals("137.4 جيجابايت", sz(128L * 1024 * 1024 * 1024));
        assertEquals("0 بايت", sz(-5));
        S.setLang("en");
        assertEquals("1.6 GB", sz((long) (1.5 * 1024 * 1024 * 1024)));
        S.setLang("ar");
    }

    @Test
    public void paletteHasTwelveReadableThemes() {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        Theme.init(c);
        java.util.List<Theme> all = Theme.shown();
        assertEquals(12, all.size());
        assertEquals(22, Theme.all().size());
        int dark = 0, light = 0;
        java.util.HashSet<String> ids = new java.util.HashSet<>();
        for (Theme t : all) {
            assertTrue("duplicate id " + t.id, ids.add(t.id));
            if (t.dark) dark++; else light++;
            // the screen background and the cards use the palette tokens themselves
            assertEquals(t.id + " bg is the token", t.bgToken, t.bg1);
            assertEquals(t.id + " card is the token", t.cardToken, t.card);
            // body text on both surfaces must stay readable
            assertTrue(t.id + " text on bg", Theme.contrast(t.text, t.bg1) >= 7.0);
            assertTrue(t.id + " text on card", Theme.contrast(t.text, t.card) >= 7.0);
            // the tiles are a mid-dark shade: white icon on the tile itself must stay readable
            assertTrue(t.id + " white on tile", Theme.contrast(0xFFFFFFFF, t.tileTop) >= 4.5);
            float[] tileHsl = Theme.rgbToHsl(t.tileTop);
            assertTrue(t.id + " tile lightness", tileHsl[2] >= 0.26f && tileHsl[2] <= 0.36f);
            assertTrue(t.id + " tile saturation", tileHsl[1] >= 0.22f && tileHsl[1] <= 0.52f);
            // secondary text still legible
            assertTrue(t.id + " sub on bg", Theme.contrast(t.sub, t.bg1) >= 4.0);
        }
        assertEquals(6, dark);
        assertEquals(6, light);
        // every palette is visibly its own colour
        for (int i = 0; i < all.size(); i++)
            for (int j = i + 1; j < all.size(); j++)
                assertTrue(all.get(i).id + " vs " + all.get(j).id,
                        !sameColour(all.get(i).primaryToken, all.get(j).primaryToken));
    }

    private static boolean sameColour(int a, int b) {
        return Math.abs(android.graphics.Color.red(a) - android.graphics.Color.red(b)) < 18
                && Math.abs(android.graphics.Color.green(a) - android.graphics.Color.green(b)) < 18
                && Math.abs(android.graphics.Color.blue(a) - android.graphics.Color.blue(b)) < 18;
    }

    @Test
    public void prefsDefaults() {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        assertEquals(1f, Prefs.fontScale(c), 0.001f);
        assertEquals("cosmos", Prefs.themeId(c));
        assertFalse(Prefs.showHidden(c));
        assertTrue(Prefs.gridView(c));
        Prefs.setShowHidden(c, true);
        assertTrue(Prefs.showHidden(c));
        Prefs.setShowHidden(c, false);
    }

    @Test
    public void trashRoundTrip() throws Exception {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        FileOps.emptyTrash(c);
        File f = makeFile("report.txt", "hello");
        assertTrue(f.exists());
        assertTrue(FileOps.moveToTrash(c, f));
        assertFalse(f.exists());
        List<FileOps.TrashEntry> list = FileOps.listTrash(c);
        assertEquals(1, list.size());
        assertEquals("report.txt", list.get(0).displayName());
        assertEquals(f.getAbsolutePath(), list.get(0).originalPath);
        assertTrue(FileOps.restore(c, list.get(0)));
        assertTrue(f.exists());
        assertEquals(0, FileOps.listTrash(c).size());

        File g = makeFile("photo.jpg", "img");
        assertTrue(FileOps.moveToTrash(c, g));
        List<FileOps.TrashEntry> l2 = FileOps.listTrash(c);
        assertEquals(1, l2.size());
        assertTrue(FileOps.deleteForever(c, l2.get(0)));
        assertEquals(0, FileOps.listTrash(c).size());
    }

    @Test
    public void uniqueNames() throws Exception {
        File a = makeFile("dup.txt", "1");
        File b = FileOps.uniqueTarget(root(), "dup.txt");
        assertEquals("dup (1).txt", b.getName());
        assertTrue(FileOps.copyRecursive(a, b));
        assertEquals("1", new String(java.nio.file.Files.readAllBytes(b.toPath())));
    }

    @Test
    public void directoryListing() throws Exception {
        File dir = new File(root(), "listing");
        assertTrue(dir.mkdirs());
        makeFile("listing/one.txt", "1");
        makeFile("listing/.hidden.txt", "2");
        new File(dir, "sub").mkdirs();
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        List<FileItem> visible = MediaRepo.dir(c, dir, false);
        List<FileItem> all = MediaRepo.dir(c, dir, true);
        assertEquals(2, visible.size());
        assertEquals(3, all.size());
    }

    @Test
    public void arabicFileNamesSurvive() throws Exception {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        FileOps.emptyTrash(c);
        File dir = new File(root(), "arabic-names");
        assertTrue(dir.mkdirs());
        String name = "تقرير الأسرة ٢٠٢٦.pdf";
        File f = new File(dir, name);
        try (FileOutputStream out = new FileOutputStream(f)) { out.write("x".getBytes("UTF-8")); }
        List<FileItem> items = MediaRepo.dir(c, dir, false);
        assertEquals(1, items.size());
        assertEquals(name, items.get(0).name);
        assertTrue(FileOps.moveToTrash(c, f));
        List<FileOps.TrashEntry> trash = FileOps.listTrash(c);
        assertEquals(1, trash.size());
        assertEquals(name, trash.get(0).displayName());
        assertTrue(FileOps.restore(c, trash.get(0)));
        assertTrue(f.exists());
        assertEquals(name, f.getName());
    }

    @Test
    public void mainActivityStarts() {
        ActivityController<MainActivity> ctl = Robolectric.buildActivity(MainActivity.class).setup();
        Activity a = ctl.get();
        assertNotNull(a);
        assertNotNull(a.findViewById(android.R.id.content));
        ctl.pause().stop().destroy();
    }

    @Test
    public void settingsActivityStarts() {
        ActivityController<SettingsActivity> ctl = Robolectric.buildActivity(SettingsActivity.class).setup();
        assertNotNull(ctl.get());
        ctl.pause().stop().destroy();
    }

    @Test
    public void browserActivityStarts() {
        android.content.Intent i = new android.content.Intent(
                org.robolectric.RuntimeEnvironment.getApplication(), BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, root().getAbsolutePath());
        ActivityController<BrowserActivity> ctl = Robolectric.buildActivity(BrowserActivity.class, i).setup();
        assertNotNull(ctl.get());
        ctl.pause().stop().destroy();
    }

    @Test
    public void trashAndAboutStart() {
        ActivityController<TrashActivity> t = Robolectric.buildActivity(TrashActivity.class).setup();
        assertNotNull(t.get());
        t.pause().stop().destroy();
        ActivityController<AboutActivity> ab = Robolectric.buildActivity(AboutActivity.class).setup();
        assertNotNull(ab.get());
        ab.pause().stop().destroy();
    }

    @Test
    public void lockStarts() {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        SettingsActivity.savePassword(c, "1234");
        Prefs.setLockEnabled(c, true);
        assertTrue(SettingsActivity.verifyPassword(c, "1234"));
        assertFalse(SettingsActivity.verifyPassword(c, "9999"));
        ActivityController<LockActivity> l = Robolectric.buildActivity(LockActivity.class).setup();
        assertNotNull(l.get());
        l.pause().stop().destroy();
        Prefs.setLockEnabled(c, false);
    }

    @Test
    public void scanDoesNotCrash() {
        android.content.Context c = org.robolectric.RuntimeEnvironment.getApplication();
        Scan s = Scan.run(c);
        assertNotNull(s.volumes);
        assertFalse(s.volumes.isEmpty());
        assertTrue(s.volumes.get(0).total >= 0);
        assertTrue(s.other() >= 0);
    }

    /** A guarded tap that threw is a bug, not a warning: a smoke run must not pass with one. */
    @org.junit.After
    public void noGuardedTapThrew() {
        String detail = Ui.guardErrors.isEmpty() ? "" : "\n" + String.join("\n", Ui.guardErrors);
        org.junit.Assert.assertEquals("a guarded action threw during this run" + detail, 0, Ui.guardFailures);
    }
}
