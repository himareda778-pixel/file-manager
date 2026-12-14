package com.hima.files;

import android.content.Context;
import android.os.Environment;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Trash that keeps deleted files recoverable. The trash folder lives on the same volume as the file
 * (app-specific external directory), so deleting is a rename, not a copy: a 4 GB video does not need
 * 4 GB free to be deleted.
 */
public final class Trash {

    public static final class Item {
        public String id;
        public String originalPath;
        public String trashPath;
        public String name;
        public long size;
        public long deletedAt;
        public boolean dir;
    }

    private Trash() {}

    /** App-specific directory on the same volume as {@code pathInVolume}. */
    public static File trashDir(Context c, String pathInVolume) {
        File[] dirs = c.getExternalFilesDirs(null);
        if (dirs != null) {
            for (File d : dirs) {
                if (d == null) continue;
                String p = d.getAbsolutePath();
                int cut = p.indexOf("/Android/");
                String root = cut > 0 ? p.substring(0, cut) : null;
                if (root != null && pathInVolume != null && pathInVolume.startsWith(root)) {
                    File t = new File(d, ".trash");
                    if (!t.exists()) t.mkdirs();
                    return t;
                }
            }
        }
        File t = new File(c.getFilesDir(), ".trash");
        if (!t.exists()) t.mkdirs();
        return t;
    }

    private static File index(Context c) {
        File f = new File(c.getFilesDir(), "trash.json");
        return f;
    }

    public static List<Item> list(Context c) {
        List<Item> out = new ArrayList<>();
        File f = index(c);
        if (!f.exists()) return out;
        try {
            String s = readAll(f);
            JSONArray arr = new JSONArray(s);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Item it = new Item();
                it.id = o.getString("id");
                it.originalPath = o.getString("original");
                it.trashPath = o.getString("trash");
                it.name = o.getString("name");
                it.size = o.optLong("size");
                it.deletedAt = o.optLong("at");
                it.dir = o.optBoolean("dir", false);
                if (new File(it.trashPath).exists()) out.add(it);
            }
        } catch (Throwable t) {
            AppLog.fail(c, "Trash.list", t);
        }
        return out;
    }

    private static void save(Context c, List<Item> items) {
        JSONArray arr = new JSONArray();
        try {
            for (Item it : items) {
                JSONObject o = new JSONObject();
                o.put("id", it.id);
                o.put("original", it.originalPath);
                o.put("trash", it.trashPath);
                o.put("name", it.name);
                o.put("size", it.size);
                o.put("at", it.deletedAt);
                o.put("dir", it.dir);
                arr.put(o);
            }
            writeAll(index(c), arr.toString());
        } catch (Throwable t) {
            AppLog.fail(c, "Trash.save", t);
        }
    }

    /** Move one path (file or folder) into the trash. Returns null on success, else the reason. */
    public static String moveToTrash(Context c, String path) {
        File src = new File(path);
        if (!src.exists()) return "غير موجود";
        File dir = trashDir(c, path);
        String id = UUID.randomUUID().toString().substring(0, 8);
        File dst = new File(dir, id + "-" + src.getName());
        boolean moved;
        try {
            moved = src.renameTo(dst);
        } catch (Throwable t) {
            AppLog.fail(c, "File.renameTo(trash)", t);
            moved = false;
        }
        if (!moved) {
            // Different filesystem (card vs phone): copy then delete, and say so in the log.
            try {
                copyTree(src, dst);
                deleteTree(src);
                moved = true;
            } catch (Throwable t) {
                AppLog.fail(c, "Trash copy fallback", t);
                return "تعذّر نقل الملف إلى سلة المهملات: " + t.getClass().getSimpleName();
            }
        }
        List<Item> items = list(c);
        Item it = new Item();
        it.id = id;
        it.originalPath = path;
        it.trashPath = dst.getAbsolutePath();
        it.name = src.getName();
        // A folder's total size is not computed here: walking a big tree on the UI thread is exactly
        // the kind of stall this rebuild removes. The trash row says "مجلد" instead of a number.
        it.dir = src.isDirectory();
        it.size = it.dir ? 0 : src.length();
        it.deletedAt = System.currentTimeMillis();
        items.add(0, it);
        save(c, items);
        return null;
    }

    /** Put an item back where it came from. Returns null on success, else the reason. */
    public static String restore(Context c, Item it) {
        File src = new File(it.trashPath);
        File dst = new File(it.originalPath);
        File parent = dst.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        if (dst.exists()) {
            dst = new File(parent, com.hima.files.core.UniqueName.pick(dst.getName(), namesIn(parent)));
        }
        boolean ok;
        try { ok = src.renameTo(dst); }
        catch (Throwable t) { AppLog.fail(c, "File.renameTo(restore)", t); ok = false; }
        if (!ok) {
            try {
                copyTree(src, dst);
                deleteTree(src);
                ok = true;
            } catch (Throwable t) {
                AppLog.fail(c, "Trash restore copy", t);
                return "تعذّر استعادة الملف: " + t.getClass().getSimpleName();
            }
        }
        List<Item> items = list(c);
        for (int i = 0; i < items.size(); i++) if (items.get(i).id.equals(it.id)) { items.remove(i); break; }
        save(c, items);
        return null;
    }

    /** Permanent delete of one trash item. */
    public static String purge(Context c, Item it) {
        deleteTree(new File(it.trashPath));
        List<Item> items = list(c);
        for (int i = 0; i < items.size(); i++) if (items.get(i).id.equals(it.id)) { items.remove(i); break; }
        save(c, items);
        return null;
    }

    public static void emptyAll(Context c) {
        for (Item it : list(c)) deleteTree(new File(it.trashPath));
        save(c, new ArrayList<Item>());
    }

    private static List<String> namesIn(File dir) {
        List<String> out = new ArrayList<>();
        File[] kids = dir == null ? null : dir.listFiles();
        if (kids != null) for (File f : kids) out.add(f.getName().toLowerCase(java.util.Locale.ROOT));
        return out;
    }

    public static void copyTree(File src, File dst) throws Exception {
        if (src.isDirectory()) {
            if (!dst.exists() && !dst.mkdirs()) throw new Exception("mkdirs failed");
            File[] kids = src.listFiles();
            if (kids == null) throw new Exception("unreadable dir");
            for (File k : kids) copyTree(k, new File(dst, k.getName()));
        } else {
            InputStream in = new FileInputStream(src);
            try {
                OutputStream os = new FileOutputStream(dst);
                try {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                } finally { os.close(); }
            } finally { in.close(); }
        }
    }

    public static boolean deleteTree(File f) {
        if (f == null || !f.exists()) return true;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteTree(k);
        }
        return f.delete();
    }

    private static String readAll(File f) throws Exception {
        InputStream in = new FileInputStream(f);
        try {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally { in.close(); }
    }

    private static void writeAll(File f, String s) throws Exception {
        File tmp = new File(f.getAbsolutePath() + ".tmp");
        OutputStream os = new FileOutputStream(tmp);
        try { os.write(s.getBytes(StandardCharsets.UTF_8)); } finally { os.close(); }
        if (!tmp.renameTo(f)) {
            if (f.exists()) f.delete();
            tmp.renameTo(f);
        }
    }

    /** Where the trash lives, for the Status screen. */
    public static String describe(Context c) {
        StringBuilder sb = new StringBuilder();
        File[] dirs = c.getExternalFilesDirs(null);
        if (dirs != null) for (File d : dirs) {
            if (d == null) continue;
            if (sb.length() > 0) sb.append(" | ");
            sb.append(new File(d, ".trash").getAbsolutePath());
        }
        return sb.toString();
    }
}
