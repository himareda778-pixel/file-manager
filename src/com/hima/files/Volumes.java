package com.hima.files;

import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Storage volumes: the phone's own storage and the memory card, kept apart (his 2026-11-26 request:
 * the card had been merged into phone storage). Numbers come from StatFs and are labelled with
 * their source on screen.
 */
public final class Volumes {

    public static final class V {
        public final String id;
        public final String label;
        public final String path;
        public final boolean primary;
        public final boolean removable;
        public long totalBytes;
        public long availableBytes;
        public boolean measurable;

        V(String id, String label, String path, boolean primary, boolean removable) {
            this.id = id;
            this.label = label;
            this.path = path;
            this.primary = primary;
            this.removable = removable;
        }

        public long advertisedBytes() {
            return com.hima.files.core.StorageMath.advertisedBytes(totalBytes);
        }

        public long usedBytes() {
            return com.hima.files.core.StorageMath.usedBytes(totalBytes, availableBytes);
        }

        public long availableBytes() { return availableBytes; }

        public long totalBytes() { return totalBytes; }

        public float usedFraction() {
            return com.hima.files.core.StorageMath.usedFraction(totalBytes, availableBytes);
        }

        /** Human name: "ذاكرة الهاتف" / "بطاقة الذاكرة". */
        public String title() {
            return primary ? "ذاكرة الهاتف" : (removable ? "بطاقة الذاكرة" : label);
        }
    }

    private Volumes() {}

    public static List<V> list(Context c) {
        List<V> out = new ArrayList<>();
        File primaryDir = Environment.getExternalStorageDirectory();
        StorageManager sm = (StorageManager) c.getSystemService(Context.STORAGE_SERVICE);
        if (sm != null && Build.VERSION.SDK_INT >= 24) {
            try {
                List<StorageVolume> vols = sm.getStorageVolumes();
                for (StorageVolume sv : vols) {
                    File dir = null;
                    if (Build.VERSION.SDK_INT >= 30) {
                        dir = sv.getDirectory();
                    }
                    if (dir == null) {
                        String state = sv.getState();
                        if (sv.isPrimary()) dir = primaryDir;
                        else if (state != null && state.equals(Environment.MEDIA_MOUNTED)) {
                            // Fallback for API 26-29: match by scanning /storage for a non-emulated mount.
                            dir = findRemovableDir();
                        }
                    }
                    if (dir == null) continue;
                    V v = new V(sv.isPrimary() ? "primary" : "card", sv.getDescription(c),
                            dir.getAbsolutePath(), sv.isPrimary(), sv.isRemovable());
                    measure(v);
                    out.add(v);
                }
            } catch (Throwable t) {
                AppLog.fail(c, "StorageManager.getStorageVolumes", t);
            }
        }
        if (out.isEmpty()) {
            V v = new V("primary", "ذاكرة الهاتف", primaryDir.getAbsolutePath(), true, false);
            measure(v);
            out.add(v);
        }
        File card = findRemovableDir();
        if (card != null) {
            boolean known = false;
            for (V v : out) if (v.path.equals(card.getAbsolutePath())) known = true;
            if (!known) {
                V v = new V("card", "بطاقة الذاكرة", card.getAbsolutePath(), false, true);
                measure(v);
                out.add(v);
            }
        }
        return out;
    }

    public static V primary(Context c) {
        for (V v : list(c)) if (v.primary) return v;
        V v = new V("primary", "ذاكرة الهاتف", Environment.getExternalStorageDirectory().getAbsolutePath(), true, false);
        measure(v);
        return v;
    }

    /** The card, or null when there is none. */
    public static V card(Context c) {
        for (V v : list(c)) if (!v.primary) return v;
        return null;
    }

    public static V byPath(Context c, String path) {
        if (path == null) return null;
        for (V v : list(c)) if (path.equals(v.path) || path.startsWith(v.path + "/")) return v;
        return null;
    }

    private static void measure(V v) {
        try {
            android.os.StatFs st = new android.os.StatFs(v.path);
            v.totalBytes = st.getTotalBytes();
            v.availableBytes = st.getAvailableBytes();
            v.measurable = v.totalBytes > 0;
        } catch (Throwable t) {
            v.measurable = false;
            AppLog.warn("StatFs failed for " + v.path + ": " + t.getClass().getSimpleName());
        }
    }

    private static File findRemovableDir() {
        File storage = new File("/storage");
        File[] kids = storage.listFiles();
        if (kids == null) return null;
        for (File f : kids) {
            String n = f.getName();
            if (n.equals("emulated") || n.equals("self")) continue;
            if (!f.isDirectory() || !f.canRead()) continue;
            try {
                if (Environment.isExternalStorageRemovable(f)) return f;
            } catch (Throwable ignored) {
                // not removable per the platform; keep looking
            }
        }
        return null;
    }
}
