package com.ibrahim.malafaty;

import android.content.Context;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.app.usage.StorageStatsManager;
import android.os.storage.StorageVolume;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Real storage numbers, formatted for display. */
public class StorageUtils {

    public static final int CAT_IMAGES = 0;
    public static final int CAT_VIDEO = 1;
    public static final int CAT_AUDIO = 2;
    public static final int CAT_DOCS = 3;
    public static final int CAT_APPS = 4;
    public static final int CAT_DOWNLOADS = 5;

    public static class Volume {
        public String label;
        public String uuid;      // null for primary
        public boolean removable;
        public long total;
        public long free;
        public File root;
        public long used() { return Math.max(0, total - free); }
    }

    public static long total(Context c) { return volumes(c).get(0).total; }

    public static long free(Context c) { return volumes(c).get(0).free; }

    public static long used(Context c) { return volumes(c).get(0).used(); }

    /** Primary volume first, then any mounted memory card. */
    public static List<Volume> volumes(Context c) {
        List<Volume> out = new ArrayList<>();
        StorageManager sm = (StorageManager) c.getSystemService(Context.STORAGE_SERVICE);
        StorageStatsManager ssm = (StorageStatsManager) c.getSystemService(Context.STORAGE_STATS_SERVICE);
        File primaryRoot = Environment.getExternalStorageDirectory();

        Volume p = new Volume();
        p.label = S.t("volume_phone");
        p.uuid = null;
        p.removable = false;
        p.root = primaryRoot;
        // StatFs on internal storage is what the phone's own settings screen shows
        try {
            android.os.StatFs st = new android.os.StatFs(primaryRoot.getAbsolutePath());
            p.total = st.getTotalBytes();
            p.free = st.getAvailableBytes();
        } catch (Exception ignored) { }
        if (p.total <= 0) {
            try {
                if (ssm != null) {
                    p.total = ssm.getTotalBytes(StorageManager.UUID_DEFAULT);
                    p.free = ssm.getFreeBytes(StorageManager.UUID_DEFAULT);
                }
            } catch (Exception ignored) { }
        }
        if (p.total <= 0) {
            p.total = primaryRoot.getTotalSpace();
            p.free = primaryRoot.getFreeSpace();
        }
        out.add(p);

        if (sm != null) {
            try {
                for (StorageVolume v : sm.getStorageVolumes()) {
                    if (!v.isRemovable()) continue;
                    if (!Environment.MEDIA_MOUNTED.equals(v.getState())) continue;
                    String u = v.getUuid();
                    Volume m = new Volume();
                    m.label = v.getDescription(c);
                    m.uuid = u;
                    m.removable = true;
                    try {
                        UUID id = u == null ? StorageManager.UUID_DEFAULT : UUID.fromString(u);
                        if (ssm != null) {
                            m.total = ssm.getTotalBytes(id);
                            m.free = ssm.getFreeBytes(id);
                        }
                    } catch (Exception ignored) { }
                    File root = null;
                    try { root = v.getDirectory(); } catch (Throwable ignored) { }
                    if (root == null && u != null) root = new File("/storage/" + u);
                    m.root = root;
                    if (m.total > 0 && root != null) out.add(m);
                }
            } catch (Exception ignored) { }
        }
        return out;
    }

    /**
     * Splits the used space into system / apps / photos / other so the four always add up to
     * exactly the used figure, even when the media index reports more than the disk holds.
     */
    public static long[] parts(long used, long appsRaw, long imagesRaw, long restRaw) {
        long u = Math.max(0, used);
        long apps = Math.min(Math.max(0, appsRaw), u);
        long images = Math.min(Math.max(0, imagesRaw), Math.max(0, u - apps));
        long rest = Math.max(0, u - apps - images);
        long other = Math.min(Math.max(0, restRaw), rest);
        long system = rest - other;
        return new long[]{system, apps, images, other};
    }

    /** Size in bytes of one category of the primary volume. */
    public static long categorySize(Context c, int cat) {
        switch (cat) {
            case CAT_IMAGES: return sumMedia(c, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, null, null);
            case CAT_VIDEO: return sumMedia(c, android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, null, null);
            case CAT_AUDIO: return sumMedia(c, android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, null, null);
            case CAT_DOCS: {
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
                return sumMedia(c, android.provider.MediaStore.Files.getContentUri("external"), "(" + sel + ")", mimes);
            }
            case CAT_APPS: return appsSize(c);
            case CAT_DOWNLOADS: return dirSize(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS));
        }
        return 0;
    }

    private static long sumMedia(Context c, android.net.Uri uri, String sel, String[] args) {
        long sum = 0;
        try (android.database.Cursor cur = c.getContentResolver().query(uri, new String[]{"_size"}, sel, args, null)) {
            if (cur != null) {
                while (cur.moveToNext()) sum += cur.getLong(0);
            }
        } catch (Exception ignored) { }
        return sum;
    }

    public static long appsSize(Context c) {
        long sum = 0;
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            for (android.content.pm.ApplicationInfo ai : pm.getInstalledApplications(0)) {
                sum += appSize(ai);
            }
        } catch (Exception ignored) { }
        return sum;
    }

    public static long appSize(android.content.pm.ApplicationInfo ai) {
        long s = 0;
        try {
            if (ai.sourceDir != null) s += new File(ai.sourceDir).length();
            if (ai.splitSourceDirs != null) for (String p : ai.splitSourceDirs) s += new File(p).length();
            if (ai.nativeLibraryDir != null) s += dirSize(new File(ai.nativeLibraryDir));
        } catch (Exception ignored) { }
        return s;
    }

    public static long dirSize(File f) {
        if (f == null) return 0;
        if (f.isFile()) return f.length();
        long sum = 0;
        File[] kids = f.listFiles();
        if (kids == null) return 0;
        for (File k : kids) {
            if (k.isDirectory()) sum += dirSize(k);
            else sum += k.length();
        }
        return sum;
    }

    /** Arabic units read correctly inside Arabic text; Latin units need an LTR isolate. */
    private static String iso(String s) {
        return "en".equals(S.lang()) ? "\u2066" + s + "\u2069" : s;
    }

    public static String formatSize(long bytes) {
        if (bytes < 0) bytes = 0;
        double b = bytes;
        if (b < 1024) return iso(Math.round(b) + " " + S.t("unit_b"));
        double kb = b / 1024.0;
        if (kb < 1024) return iso(trim(kb) + " " + S.t("unit_kb"));
        double mb = kb / 1024.0;
        if (mb < 1024) return iso(trim(mb) + " " + S.t("unit_mb"));
        double gb = mb / 1024.0;
        if (gb < 1024) return iso(trim(gb) + " " + S.t("unit_gb"));
        return iso(trim(gb / 1024.0) + " " + S.t("unit_tb"));
    }

    private static String trim(double v) {
        if (v >= 10) return String.format(Locale.US, "%.0f", v);
        return String.format(Locale.US, "%.1f", v);
    }

    public static String formatDate(long millis) {
        if (millis <= 0) return "";
        SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy", new Locale("ar"));
        return iso(f.format(new Date(millis)));
    }

    public static String formatDateTime(long millis) {
        if (millis <= 0) return "";
        SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy  h:mm a", new Locale("ar"));
        return iso(f.format(new Date(millis)));
    }
}
