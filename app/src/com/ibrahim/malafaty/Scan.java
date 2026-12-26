package com.ibrahim.malafaty;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** One snapshot of the phone's storage: volumes, per-category size and count, trash. */
public class Scan {

    public List<StorageUtils.Volume> volumes = new ArrayList<>();
    public long[] size = new long[6];
    public int[] count = new int[6];
    public int trashCount = 0;
    public long trashSize = 0;
    public int appCount = 0;

    /** Only the volume numbers: fast, so the ring can draw immediately. */
    /** How many scans have been started from a settings tap. Must stay at zero: that is the ANR path. */
    public static int startedByTap = 0;

    public static Scan quick(Context c) {
        Scan s = new Scan();
        s.volumes = StorageUtils.volumes(c);
        return s;
    }

    private static Scan cached;
    private static long cachedAt;

    /** Full scan with a short cache: home screens resume often. */
    public static Scan runCached(Context c) {
        long now = System.currentTimeMillis();
        if (cached != null && now - cachedAt < 60000L) return cached;
        Scan s = run(c);
        cached = s;
        cachedAt = now;
        return s;
    }

    public static void invalidate() { cached = null; cachedAt = 0; }

    public static Scan run(Context c) {
        Scan s = quick(c);
        s.stat(c, StorageUtils.CAT_IMAGES, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, null, null);
        s.stat(c, StorageUtils.CAT_VIDEO, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, null, null);
        s.stat(c, StorageUtils.CAT_AUDIO, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, null, null);
        String[] mimes = {"application/pdf", "application/msword", "application/rtf", "text/plain", "text/csv",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "application/vnd.ms-powerpoint",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation"};
        StringBuilder sel = new StringBuilder();
        for (int i = 0; i < mimes.length; i++) {
            if (i > 0) sel.append(" OR ");
            sel.append("mime_type=?");
        }
        s.stat(c, StorageUtils.CAT_DOCS, MediaStore.Files.getContentUri("external"), "(" + sel + ")", mimes);

        // apps
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            List<android.content.pm.ApplicationInfo> list = pm.getInstalledApplications(0);
            int n = 0;
            long sum = 0;
            for (android.content.pm.ApplicationInfo ai : list) {
                boolean system = (ai.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0;
                boolean launchable = pm.getLaunchIntentForPackage(ai.packageName) != null;
                if (system && !launchable) continue;
                n++;
                sum += StorageUtils.appSize(ai);
            }
            s.count[StorageUtils.CAT_APPS] = n;
            s.size[StorageUtils.CAT_APPS] = sum;
            s.appCount = n;
        } catch (Exception ignored) { }

        // downloads folder
        File dl = MediaRepo.downloadsDir();
        s.size[StorageUtils.CAT_DOWNLOADS] = StorageUtils.dirSize(dl);
        s.count[StorageUtils.CAT_DOWNLOADS] = countFiles(dl);

        // trash
        List<FileOps.TrashEntry> trash = FileOps.listTrash(c);
        s.trashCount = trash.size();
        for (FileOps.TrashEntry e : trash) s.trashSize += e.size;
        return s;
    }

    private void stat(Context c, int cat, Uri uri, String sel, String[] args) {
        long sum = 0;
        int n = 0;
        try (Cursor cur = c.getContentResolver().query(uri, new String[]{"_size"}, sel, args, null)) {
            if (cur != null) {
                while (cur.moveToNext()) {
                    sum += cur.getLong(0);
                    n++;
                }
            }
        } catch (Exception ignored) { }
        size[cat] = sum;
        count[cat] = n;
    }

    private static int countFiles(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return 1;
        File[] kids = f.listFiles();
        if (kids == null) return 0;
        int n = 0;
        for (File k : kids) n += k.isDirectory() ? countFiles(k) : 1;
        return n;
    }

    public long total() { return volumes.isEmpty() ? 0 : volumes.get(0).total; }
    public long free() { return volumes.isEmpty() ? 0 : volumes.get(0).free; }
    public long used() { return Math.max(0, total() - free()); }

    /** Everything we could not attribute to a tile. */
    public long other() {
        long known = 0;
        for (int i = 0; i < 5; i++) known += size[i];
        return Math.max(0, used() - known);
    }
}
