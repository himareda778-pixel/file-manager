package com.hima.files;

import android.content.Context;
import android.webkit.MimeTypeMap;

import com.hima.files.core.SortSpec;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Real filesystem listing. The important part is {@link Listing#accessible}: an unreadable folder is
 * reported as unreadable, never as "empty" (that was the audit finding on the old build).
 */
public final class Fs {

    public static final class Entry implements SortSpec.Row {
        public final String path;
        public final String name;
        public final boolean dir;
        public final long size;
        public final long modified;
        public final String mime;
        public final boolean readable;

        Entry(File f) {
            this.path = f.getAbsolutePath();
            this.name = f.getName();
            this.dir = f.isDirectory();
            this.size = dir ? 0 : f.length();
            this.modified = f.lastModified();
            this.readable = f.canRead();
            this.mime = dir ? "" : mimeOf(name);
        }

        @Override public boolean isDir() { return dir; }
        @Override public String sortName() { return name; }
        @Override public long sortSize() { return size; }
        @Override public long sortDate() { return modified; }
        @Override public String sortType() { return typeKey(name, dir); }
    }

    public static final class Listing {
        public final String dir;
        public final List<Entry> entries = new ArrayList<>();
        public boolean accessible;
        public String reason;     // why it could not be read, when !accessible
        public int hidden;

        Listing(String dir) { this.dir = dir; }
    }

    private Fs() {}

    public static Listing list(Context c, String dirPath, boolean showHidden) {
        Listing out = new Listing(dirPath);
        if (dirPath == null) { out.reason = "المسار غير معروف"; return out; }
        File dir = new File(dirPath);
        if (!dir.exists()) { out.reason = "هذا الموقع غير موجود"; return out; }
        if (!dir.isDirectory()) { out.reason = "هذا ملف وليس مجلدًا"; return out; }
        // Android 11+ blocks every app, with or without all-files access, from another app's private
        // directory under Android/data and Android/obb. There is no route that would make these
        // folders non-empty, so the only true state is "not accessible", with the reason shown.
        String canon = com.hima.files.core.PathGuard.canonical(dirPath);
        if (canon != null && (canon.contains("/Android/data") || canon.contains("/Android/obb"))) {
            out.reason = "يمنع أندرويد الوصول إلى مجلد تطبيق آخر داخل Android/data و Android/obb — حتى بصلاحية «كل الملفات». المجلد ليس فارغًا، لكن غير مسموح بقراءته.";
            return out;
        }
        if (!dir.canRead()) {
            out.reason = Access.allFiles(c)
                    ? "يرفض أندرويد قراءة هذا المجلد"
                    : "تحتاج إلى صلاحية «كل الملفات» لقراءة هذا المجلد";
            return out;
        }
        File[] kids;
        try {
            kids = dir.listFiles();
        } catch (Throwable t) {
            AppLog.fail(c, "File.listFiles(" + dir.getName() + ")", t);
            kids = null;
        }
        if (kids == null) {
            out.reason = Access.allFiles(c)
                    ? "أعاد أندرويد قائمة فارغة بدلًا من قراءة المجلد (غير مسموح)"
                    : "محتاج صلاحية «كل الملفات»";
            return out;
        }
        out.accessible = true;
        for (File f : kids) {
            if (!showHidden && f.getName().startsWith(".")) { out.hidden++; continue; }
            out.entries.add(new Entry(f));
        }
        out.entries.sort(Prefs.sort(c).comparator());
        return out;
    }

    public static String parent(String path) {
        if (path == null) return null;
        File f = new File(path);
        return f.getParent();
    }

    public static String join(String dir, String name) {
        return dir.endsWith("/") ? dir + name : dir + "/" + name;
    }

    public static String displayPath(String path) {
        if (path == null) return "";
        String p = path;
        if (p.startsWith("/storage/emulated/0")) p = p.substring("/storage/emulated/0".length());
        if (p.isEmpty()) return "/";
        return p;
    }

    /** Type key used by "sort by type" and by the row icon. */
    public static String typeKey(String name, boolean dir) {
        if (dir) return "0-folder";
        String ext = ext(name);
        String kind = kindOf(ext);
        return kind + "-" + ext;
    }

    public static String ext(String name) {
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) return "";
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** Coarse kind: image, video, audio, doc, archive, apk, other. */
    public static String kindOf(String ext) {
        switch (ext) {
            case "jpg": case "jpeg": case "png": case "gif": case "webp": case "bmp": case "heic": case "heif": case "dng": case "svg":
                return "image";
            case "mp4": case "mkv": case "webm": case "3gp": case "avi": case "mov": case "m4v": case "ts": case "flv":
                return "video";
            case "mp3": case "m4a": case "aac": case "wav": case "ogg": case "opus": case "flac": case "amr": case "wma": case "mid":
                return "audio";
            case "pdf": case "doc": case "docx": case "xls": case "xlsx": case "ppt": case "pptx": case "txt": case "rtf": case "csv": case "md":
                return "doc";
            case "zip": case "rar": case "7z": case "tar": case "gz": case "bz2": case "xz": case "iso":
                return "archive";
            case "apk": case "apks": case "xapk":
                return "apk";
            default:
                return "other";
        }
    }

    public static String mimeOf(String name) {
        String ext = ext(name);
        if (ext.isEmpty()) return "application/octet-stream";
        String m = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        if (m != null) return m;
        switch (ext) {
            case "mkv": return "video/x-matroska";
            case "opus": return "audio/opus";
            case "heic": case "heif": return "image/heic";
            case "apk": return "application/vnd.android.package-archive";
            case "md": return "text/markdown";
            default: return "application/octet-stream";
        }
    }

    /** Total bytes of a directory tree, bounded by entry count so it cannot hang the UI. */
    public static long treeSize(File f, int[] budget) {
        if (f == null) return 0;
        if (f.isFile()) return f.length();
        File[] kids = f.listFiles();
        if (kids == null) return 0;
        long total = 0;
        for (File k : kids) {
            if (budget != null) {
                if (budget[0] <= 0) break;
                budget[0]--;
            }
            total += treeSize(k, budget);
        }
        return total;
    }
}
