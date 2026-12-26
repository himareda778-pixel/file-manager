package com.ibrahim.malafaty;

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
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import static org.junit.Assert.*;

/** Every dialog in the app must build and show without throwing. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
public class DialogTest {

    @Before
    public void arabicLocale() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
    }

    private File dir(String n) {
        File d = new File(Environment.getExternalStorageDirectory(), n);
        d.mkdirs();
        return d;
    }

    private void touch(File d, String name) throws Exception {
        try (FileOutputStream o = new FileOutputStream(new File(d, name))) { o.write(new byte[64]); }
    }

    private void call(Object target, String method, Class<?>[] types, Object... args) throws Exception {
        Method m = target.getClass().getDeclaredMethod(method, types);
        m.setAccessible(true);
        m.invoke(target, args);
    }

    @Test
    public void settingsDialogsBuild() throws Exception {
        ActivityController<SettingsActivity> ctl = Robolectric.buildActivity(SettingsActivity.class).setup();
        SettingsActivity a = ctl.get();
        for (String m : new String[]{"sortDialog", "viewDialog", "thresholdDialog", "lockModeDialog", "languageDialog"}) {
            call(a, m, new Class<?>[0]);
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        }
        call(a, "setupPassword", new Class<?>[0]);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        ctl.pause().stop().destroy();
    }

    @Test
    public void browserDialogsBuild() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        File d = dir("dlgdir");
        touch(d, "ملف.txt");
        File sub = new File(d, "مجلد");
        sub.mkdirs();
        Intent i = new Intent(c, BrowserActivity.class);
        i.putExtra(BrowserActivity.EXTRA_MODE, BrowserActivity.MODE_DIR);
        i.putExtra(BrowserActivity.EXTRA_PATH, d.getAbsolutePath());
        ActivityController<BrowserActivity> ctl = Robolectric.buildActivity(BrowserActivity.class, i).setup();
        BrowserActivity a = ctl.get();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();

        Field f = BrowserActivity.class.getDeclaredField("items");
        f.setAccessible(true);
        List<FileItem> items = (List<FileItem>) f.get(a);
        assertFalse(items.isEmpty());

        call(a, "showSortDialog", new Class<?>[0]);
        call(a, "newFolderDialog", new Class<?>[0]);
        call(a, "showActions", new Class<?>[]{FileItem.class}, items.get(0));
        call(a, "detailsDialog", new Class<?>[]{FileItem.class}, items.get(0));
        call(a, "renameDialog", new Class<?>[]{FileItem.class}, items.get(0));
        call(a, "deleteDialog", new Class<?>[]{FileItem.class}, items.get(0));
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        ctl.pause().stop().destroy();
    }

    @Test
    public void trashDialogBuilds() throws Exception {
        Context c = RuntimeEnvironment.getApplication();
        FileOps.emptyTrash(c);
        File d = dir("dlgtrash");
        touch(d, "قديم.txt");
        FileOps.moveToTrash(c, new File(d, "قديم.txt"));
        ActivityController<TrashActivity> ctl = Robolectric.buildActivity(TrashActivity.class).setup();
        TrashActivity a = ctl.get();
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        Field f = TrashActivity.class.getDeclaredField("items");
        f.setAccessible(true);
        List<?> items = (List<?>) f.get(a);
        assertFalse(items.isEmpty());
        call(a, "showActions", new Class<?>[]{int.class}, 0);
        Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        ctl.pause().stop().destroy();
    }

    @Test
    public void scanCacheReusesResult() {
        Context c = RuntimeEnvironment.getApplication();
        Scan a = Scan.runCached(c);
        Scan b = Scan.runCached(c);
        assertSame(a, b);
        Scan.invalidate();
        Scan d = Scan.runCached(c);
        assertNotSame(a, d);
    }
}
