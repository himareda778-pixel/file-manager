package com.ibrahim.malafaty;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Environment;
import android.os.Looper;
import android.os.storage.StorageManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowStatFs;
import org.robolectric.shadows.ShadowStorageStatsManager;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Home screen shots for the delivery, on an emulated phone with the owner's specs (128 GB, part of it
 * used) so the storage card carries real numbers instead of zeros. Every raw number is written out
 * next to the shots, and the four parts must add up to the used figure.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, manifest = Config.NONE, qualifiers = "ar-rEG-ldrtl-w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StorageShotTest {

    private static final int W = 1080, H = 2340;
    private static final long BLOCK = 4096;
    private static final long PARTITION = 112_742_891_520L;   // the data partition of a 128 GB phone
    private static final long VOLUME = 137_438_953_472L;      // 128 GiB, what the box says
    private static final long FREE = 60_000_000_000L;         // free space on the emulated phone

    private final File dir = new File("/workspace/shots/delivery2");

    @Before
    public void setUp() {
        java.util.Locale.setDefault(new java.util.Locale("ar"));
        dir.mkdirs();
        // the emulated device: 128 GiB volume, a 105 GB data partition, 60 GB free
        ShadowStorageStatsManager ssm = Shadows.shadowOf(
                (android.app.usage.StorageStatsManager) RuntimeEnvironment.getApplication()
                        .getSystemService(android.content.Context.STORAGE_STATS_SERVICE));
        ssm.setStorageDeviceFreeAndTotalBytes(StorageManager.UUID_DEFAULT, FREE, VOLUME);
        try {
            android.app.usage.StorageStatsManager real = (android.app.usage.StorageStatsManager)
                    RuntimeEnvironment.getApplication().getSystemService(android.content.Context.STORAGE_STATS_SERVICE);
            System.out.println("STORAGE-DIAG volume=" + real.getTotalBytes(StorageManager.UUID_DEFAULT)
                    + " free=" + real.getFreeBytes(StorageManager.UUID_DEFAULT));
        } catch (Throwable t) {
            System.out.println("STORAGE-DIAG threw " + t);
        }
        File ext = Environment.getExternalStorageDirectory();
        // registerStats(path, blockCount, blockSize, availableBlocks)
        ShadowStatFs.registerStats(ext, (int) (PARTITION / BLOCK), (int) BLOCK, (int) (FREE / BLOCK));
        ShadowStatFs.registerStats(ext.getAbsolutePath(), (int) (PARTITION / BLOCK), (int) BLOCK, (int) (FREE / BLOCK));
        try {
            android.os.StatFs probe = new android.os.StatFs(ext.getAbsolutePath());
            System.out.println("STORAGE-DIAG path=" + ext.getAbsolutePath()
                    + " total=" + probe.getTotalBytes() + " avail=" + probe.getAvailableBytes());
        } catch (Throwable t) { System.out.println("STORAGE-DIAG statfs threw " + t); }
    }

    private void save(Bitmap bmp, String name) throws Exception {
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    private Bitmap render(View decor) {
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        return bmp;
    }

    private void idle() {
        for (int i = 0; i < 8; i++) Shadows.shadowOf(Looper.getMainLooper()).idle();
    }

    private Activity home(String lang) throws Exception {
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), lang);
        S.setLang(lang);
        Prefs.setThemeId(RuntimeEnvironment.getApplication(), "cosmos");
        Prefs.setNightMode(RuntimeEnvironment.getApplication(), "dark");
        Activity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        if (a.getActionBar() != null) a.getActionBar().hide();
        hideBars(a.getWindow().getDecorView());
        for (int i = 0; i < 60; i++) {
            idle();
            List<String> texts = new ArrayList<>();
            collect(a.getWindow().getDecorView(), texts);
            for (String t : texts) if (t != null && (t.contains("مستخدمة") || t.contains("used of"))) return a;
            Thread.sleep(20);
        }
        return a;
    }

    @Test
    public void homeShotsWithRealNumbers() throws Exception {
        StringBuilder log = new StringBuilder();
        for (String lang : new String[]{"ar", "en"}) {
            Activity a = home(lang);
            View decor = a.getWindow().getDecorView();
            save(render(decor), "home_" + lang + "_top");
            ScrollView sv = find(decor, ScrollView.class);
            if (sv == null) throw new AssertionError("no scroll view on home");
            View child = sv.getChildAt(0);
            int max = Math.max(0, child.getHeight() - sv.getHeight());
            sv.scrollTo(0, max);
            idle();
            save(render(decor), "home_" + lang + "_bottom");

            // the numbers the card is showing, straight from the same run
            StorageUtils.Volume v = StorageUtils.volumes(a).get(0);
            System.out.println("STORAGE-RAW lang=" + lang + " total=" + v.total + " partition=" + v.partition
                    + " free=" + v.free + " cap(part,vol)=" + StorageUtils.capacity(v.partition, 137_438_953_472L));
            long used = v.used();
            long[] parts = partsOf(a, v, used);
            log.append(lang).append(": capacity=").append(v.total)
               .append(" partition=").append(v.partition)
               .append(" free=").append(v.free)
               .append(" used=").append(used)
               .append(" system=").append(parts[0])
               .append(" apps=").append(parts[1])
               .append(" images=").append(parts[2])
               .append(" videos=").append(parts[3])
               .append(" docs=").append(parts[4])
               .append(" other=").append(parts[5])
               .append("\n");
            assertEquals("capacity must come from the volume, not the partition", 128_000_000_000L, v.total);
            assertTrue("system must not be zero", parts[0] > 0);
            assertEquals("the six parts must add up to used", used, parts[0] + parts[1] + parts[2] + parts[3] + parts[4] + parts[5]);
            assertTrue("used must not be zero", used > 0);
            a.finish();
        }
        try (FileOutputStream out = new FileOutputStream(new File(dir, "storage_numbers.txt"))) {
            out.write(log.toString().getBytes("UTF-8"));
        }
        System.out.println("STORAGE " + log);
        Prefs.setLanguage(RuntimeEnvironment.getApplication(), "ar");
        S.setLang("ar");
    }

    private long[] partsOf(Activity a, StorageUtils.Volume v, long used) {
        long apps = StorageUtils.appsSize(a);
        long images = StorageUtils.categorySize(a, StorageUtils.CAT_IMAGES);
        long videos = StorageUtils.categorySize(a, StorageUtils.CAT_VIDEO);
        long docs = StorageUtils.categorySize(a, StorageUtils.CAT_DOCS)
                + StorageUtils.categorySize(a, StorageUtils.CAT_DOWNLOADS);
        return StorageUtils.parts(v.total, v.partition, v.free, apps, images, videos, docs,
                StorageUtils.usageAccessGranted(a) && apps > 0);
    }

    private void collect(View v, List<String> out) {
        if (v instanceof android.widget.TextView) out.add(((android.widget.TextView) v).getText().toString());
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    private void hideBars(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i);
                String n = c.getClass().getSimpleName();
                if (n.equals("ActionBarContainer") || n.equals("Toolbar") || n.equals("ActionBarContextView")) {
                    c.setVisibility(View.GONE);
                    continue;
                }
                hideBars(c);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends View> T find(View v, Class<T> cls) {
        if (cls.isInstance(v)) return (T) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                T r = find(g.getChildAt(i), cls);
                if (r != null) return r;
            }
        }
        return null;
    }
}
