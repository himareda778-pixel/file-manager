package com.ibrahim.malafaty;

import android.content.ContentUris;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Reads the real file system, the media library and the installed apps. */
public class MediaRepo {

    public static final int MAX_ITEMS = 3000;

    private static final String[] PROJ = {
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATA
    };

    public static List<FileItem> images(Context c) { return media(c, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, FileItem.KIND_IMAGE, null, null); }
    public static List<FileItem> videos(Context c) { return media(c, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, FileItem.KIND_VIDEO, null, null); }
    public static List<FileItem> audio(Context c) { return media(c, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, FileItem.KIND_AUDIO, null, null); }

    public static List<FileItem> documents(Context c) {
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
        return media(c, MediaStore.Files.getContentUri("external"), FileItem.KIND_DOC, "(" + sel + ")", mimes);
    }

    private static List<FileItem> media(Context c, Uri uri, int kind, String sel, String[] args) {
        List<FileItem> out = new ArrayList<>();
        try (Cursor cur = c.getContentResolver().query(uri, PROJ, sel, args, MediaStore.MediaColumns.DATE_MODIFIED + " DESC")) {
            if (cur != null) {
                while (cur.moveToNext() && out.size() < MAX_ITEMS) {
                    FileItem it = new FileItem();
                    long id = cur.getLong(0);
                    it.name = cur.getString(1);
                    it.size = cur.getLong(2);
                    it.modified = cur.getLong(3) * 1000L;
                    it.mime = cur.getString(4);
                    it.path = cur.getString(5);
                    it.uri = ContentUris.withAppendedId(uri, id);
                    it.kind = kind;
                    if (it.name == null && it.path != null) {
                        it.name = new File(it.path).getName();
                    }
                    if (it.name == null) it.name = "";
                    out.add(it);
                }
            }
        } catch (Exception ignored) { }
        return out;
    }

    /** Real directory listing. */
    public static List<FileItem> dir(Context c, File d, boolean showHidden) {
        List<FileItem> out = new ArrayList<>();
        if (d == null) return out;
        File[] kids = null;
        try { kids = d.listFiles(); } catch (Exception ignored) { }
        if (kids == null) return out;
        for (File f : kids) {
            if (!showHidden && f.getName().startsWith(".")) continue;
            if (f.getName().equals("index.tsv")) continue;
            FileItem it = new FileItem();
            it.name = f.getName();
            it.path = f.getAbsolutePath();
            it.dir = f.isDirectory();
            it.size = it.dir ? 0 : f.length();
            it.modified = f.lastModified();
            it.mime = it.dir ? null : mimeOf(f);
            it.kind = it.dir ? FileItem.KIND_DIR : kindFor(it.mime, it.name);
            out.add(it);
        }
        return out;
    }

    public static List<FileItem> apps(Context c) {
        List<FileItem> out = new ArrayList<>();
        PackageManager pm = c.getPackageManager();
        List<ApplicationInfo> list = pm.getInstalledApplications(0);
        for (ApplicationInfo ai : list) {
            boolean system = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean launchable = pm.getLaunchIntentForPackage(ai.packageName) != null;
            if (system && !launchable) continue;
            FileItem it = new FileItem();
            it.kind = FileItem.KIND_APP;
            it.packageName = ai.packageName;
            it.name = String.valueOf(pm.getApplicationLabel(ai));
            it.path = ai.sourceDir;
            it.size = StorageUtils.appSize(ai);
            it.modified = 0;
            try { it.icon = pm.getApplicationIcon(ai); } catch (Exception ignored) { }
            out.add(it);
        }
        Collections.sort(out, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }

    public static String mimeOf(File f) {
        String name = f.getName();
        int dot = name.lastIndexOf('.');
        if (dot < 0) return "application/octet-stream";
        String ext = name.substring(dot + 1).toLowerCase();
        String m = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return m == null ? "application/octet-stream" : m;
    }

    public static int kindFor(String mime, String name) {
        if (mime == null || mime.equals("application/octet-stream")) {
            String ext = "";
            if (name != null) {
                int dot = name.lastIndexOf('.');
                if (dot >= 0) ext = name.substring(dot + 1).toLowerCase();
            }
            if (ext.matches("jpg|jpeg|png|gif|webp|bmp|heic|heif")) return FileItem.KIND_IMAGE;
            if (ext.matches("mp4|mkv|avi|mov|3gp|webm|flv|wmv")) return FileItem.KIND_VIDEO;
            if (ext.matches("mp3|m4a|aac|wav|ogg|flac|opus|amr")) return FileItem.KIND_AUDIO;
            if (ext.matches("pdf|doc|docx|xls|xlsx|ppt|pptx|txt|csv|rtf")) return FileItem.KIND_DOC;
            if (ext.equals("apk")) return FileItem.KIND_APP;
        }
        if (mime == null) mime = "";
        if (mime.startsWith("image/")) return FileItem.KIND_IMAGE;
        if (mime.startsWith("video/")) return FileItem.KIND_VIDEO;
        if (mime.startsWith("audio/")) return FileItem.KIND_AUDIO;
        if (mime.equals("application/vnd.android.package-archive")) return FileItem.KIND_APP;
        if (mime.startsWith("text/") || mime.contains("pdf") || mime.contains("word")
                || mime.contains("excel") || mime.contains("spreadsheet") || mime.contains("presentation")
                || mime.contains("powerpoint") || mime.contains("rtf")) return FileItem.KIND_DOC;
        return FileItem.KIND_FILE;
    }

    public static File downloadsDir() {
        return android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
    }
}
