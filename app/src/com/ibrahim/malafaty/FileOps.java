package com.ibrahim.malafaty;

import android.content.Context;
import android.media.MediaScannerConnection;
import android.os.Environment;
import android.util.Base64;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** File operations, including the app's own trash folder. */
public class FileOps {

    public static class TrashEntry {
        public String trashName;
        public String originalPath;
        public long time;
        public long size;
        public boolean dir;
        public File file;

        public String displayName() {
            String p = originalPath == null ? trashName : originalPath;
            int i = p.lastIndexOf('/');
            return i >= 0 ? p.substring(i + 1) : p;
        }
    }

    public static File trashDir(Context c) {
        File d = new File(Environment.getExternalStorageDirectory(), ".Malafaty/trash");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static File indexFile(Context c) {
        return new File(trashDir(c), "index.tsv");
    }

    /** Moves a file or folder into the app trash. */
    public static boolean moveToTrash(Context c, File f) {
        if (f == null || !f.exists()) return false;
        File dir = trashDir(c);
        if (!dir.canWrite()) return false;
        String base = f.getName();
        if (base.length() > 60) base = base.substring(0, 60);
        String trashName = System.currentTimeMillis() + "_" + base.replace('/', '_');
        File target = new File(dir, trashName);
        boolean ok;
        try {
            ok = move(f, target);
        } catch (Exception e) {
            ok = false;
        }
        if (!ok) return false;
        appendIndex(c, trashName, System.currentTimeMillis(), f.getAbsolutePath());
        rescan(c, f.getAbsolutePath(), target.getAbsolutePath());
        return true;
    }

    public static List<TrashEntry> listTrash(Context c) {
        List<TrashEntry> out = new ArrayList<>();
        for (String[] row : readIndex(c)) {
            File f = new File(trashDir(c), row[0]);
            if (!f.exists()) continue;
            TrashEntry e = new TrashEntry();
            e.trashName = row[0];
            try { e.time = Long.parseLong(row[1]); } catch (Exception ignored) { }
            try { e.originalPath = new String(Base64.decode(row[2], Base64.URL_SAFE | Base64.NO_WRAP), "UTF-8"); }
            catch (Exception ex) { e.originalPath = row[2]; }
            e.dir = f.isDirectory();
            e.size = e.dir ? StorageUtils.dirSize(f) : f.length();
            e.file = f;
            out.add(e);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.time, a.time));
        return out;
    }

    public static boolean restore(Context c, TrashEntry e) {
        if (e.file == null || !e.file.exists()) return false;
        File dest = new File(e.originalPath);
        File parent = dest.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        if (dest.exists()) dest = uniqueTarget(parent, dest.getName());
        boolean ok;
        try {
            ok = move(e.file, dest);
        } catch (Exception ex) {
            ok = false;
        }
        if (ok) {
            removeIndex(c, e.trashName);
            rescan(c, dest.getAbsolutePath());
        }
        return ok;
    }

    public static boolean deleteForever(Context c, TrashEntry e) {
        if (e.file == null) return false;
        boolean ok = deleteRecursive(e.file);
        if (ok) removeIndex(c, e.trashName);
        return ok;
    }

    public static void emptyTrash(Context c) {
        File dir = trashDir(c);
        File[] kids = dir.listFiles();
        if (kids != null) for (File k : kids) {
            if (k.getName().equals("index.tsv")) continue;
            deleteRecursive(k);
        }
        indexFile(c).delete();
    }

    // ---------- generic operations ----------

    public static boolean move(File src, File dst) throws IOException {
        if (src == null || !src.exists()) return false;
        if (dst.exists()) dst = uniqueTarget(dst.getParentFile(), dst.getName());
        if (src.renameTo(dst)) return true;
        // different volumes: copy then delete
        if (src.isDirectory()) {
            if (!copyRecursive(src, dst)) return false;
        } else {
            if (!copyFile(src, dst)) return false;
        }
        return deleteRecursive(src);
    }

    public static boolean copyRecursive(File src, File dst) {
        if (src.isDirectory()) {
            if (!dst.exists() && !dst.mkdirs()) return false;
            File[] kids = src.listFiles();
            if (kids == null) return false;
            for (File k : kids) {
                if (!copyRecursive(k, new File(dst, k.getName()))) return false;
            }
            return true;
        }
        return copyFile(src, dst);
    }

    public static boolean copyFile(File src, File dst) {
        try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dst)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean deleteRecursive(File f) {
        if (f == null || !f.exists()) return true;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteRecursive(k);
        }
        return f.delete();
    }

    public static File uniqueTarget(File dir, String name) {
        if (dir == null) dir = new File("/");
        File f = new File(dir, name);
        if (!f.exists()) return f;
        String base = name, ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) { base = name.substring(0, dot); ext = name.substring(dot); }
        for (int i = 1; i < 1000; i++) {
            File c = new File(dir, base + " (" + i + ")" + ext);
            if (!c.exists()) return c;
        }
        return new File(dir, base + "_" + System.currentTimeMillis() + ext);
    }

    public static void rescan(Context c, String... paths) {
        try {
            MediaScannerConnection.scanFile(c, paths, null, null);
        } catch (Exception ignored) { }
    }

    // ---------- trash index ----------

    private static synchronized void appendIndex(Context c, String trashName, long time, String originalPath) {
        String enc = Base64.encodeToString(originalPath.getBytes(), Base64.URL_SAFE | Base64.NO_WRAP);
        List<String> lines = readLines(c);
        lines.add(trashName + "\t" + time + "\t" + enc);
        writeLines(c, lines);
    }

    private static synchronized void removeIndex(Context c, String trashName) {
        List<String> lines = readLines(c);
        List<String> keep = new ArrayList<>();
        for (String l : lines) {
            if (!l.startsWith(trashName + "\t")) keep.add(l);
        }
        writeLines(c, keep);
    }

    private static List<String[]> readIndex(Context c) {
        List<String[]> out = new ArrayList<>();
        for (String l : readLines(c)) {
            String[] p = l.split("\t");
            if (p.length >= 3) out.add(p);
        }
        return out;
    }

    private static List<String> readLines(Context c) {
        List<String> out = new ArrayList<>();
        File f = indexFile(c);
        if (!f.exists()) return out;
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(new FileInputStream(f), "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.trim().isEmpty()) out.add(line);
            }
        } catch (Exception ignored) { }
        return out;
    }

    private static void writeLines(Context c, List<String> lines) {
        File f = indexFile(c);
        File tmp = new File(f.getParentFile(), "index.tmp");
        try (java.io.BufferedWriter w = new java.io.BufferedWriter(new java.io.OutputStreamWriter(new FileOutputStream(tmp), "UTF-8"))) {
            for (String l : lines) {
                w.write(l);
                w.newLine();
            }
        } catch (Exception ignored) { }
        if (!tmp.renameTo(f)) {
            f.delete();
            tmp.renameTo(f);
        }
    }
}
