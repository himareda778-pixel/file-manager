package com.hima.files;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import com.hima.files.core.SortSpec;

import java.util.ArrayList;
import java.util.List;

/**
 * Gallery/music-library reading through MediaStore, not a filesystem walk (recipe 19.9). MediaStore
 * reports library changes without a per-folder watch limit, and the query is capped so a phone with
 * a huge library cannot exhaust memory (his 2026-11-26 crash on the Images/Videos tab).
 */
public final class MediaIndex {

    /** Hard cap per query. Beyond it we say so on screen instead of silently showing a partial list. */
    public static final int CAP = 8000;

    public static final class Item implements SortSpec.Row {
        public final String path;
        public final String name;
        public final String mime;
        public final long size;
        public final long date;
        public final String uri;
        public final String kind;

        Item(String path, String name, String mime, long size, long date, String uri, String kind) {
            this.path = path; this.name = name; this.mime = mime;
            this.size = size; this.date = date; this.uri = uri; this.kind = kind;
        }

        @Override public boolean isDir() { return false; }
        @Override public String sortName() { return name; }
        @Override public long sortSize() { return size; }
        @Override public long sortDate() { return date; }
        @Override public String sortType() { return kind; }
    }

    public static final class Result {
        public final List<Item> items = new ArrayList<>();
        public boolean truncated;
        public String error;
    }

    private MediaIndex() {}

    public static Result query(Context c, String kind, String volumePath) {
        Result r = new Result();
        Uri base = MediaStore.Files.getContentUri("external");
        String[] proj = {
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.MIME_TYPE,
                MediaStore.MediaColumns._ID,
        };
        String sel;
        String[] args;
        if ("image".equals(kind)) { sel = MediaStore.Files.FileColumns.MEDIA_TYPE + "=?"; args = new String[]{"1"}; }
        else if ("video".equals(kind)) { sel = MediaStore.Files.FileColumns.MEDIA_TYPE + "=?"; args = new String[]{"3"}; }
        else if ("audio".equals(kind)) { sel = MediaStore.Files.FileColumns.MEDIA_TYPE + "=?"; args = new String[]{"2"}; }
        else if ("download".equals(kind)) { sel = MediaStore.MediaColumns.DATA + " LIKE ?"; args = new String[]{"%/Download/%"}; }
        else {
            sel = MediaStore.Files.FileColumns.MEDIA_TYPE + "=0 AND (" + MediaStore.MediaColumns.MIME_TYPE + " LIKE ? OR "
                    + MediaStore.MediaColumns.MIME_TYPE + " LIKE ?) AND " + MediaStore.MediaColumns.MIME_TYPE + " NOT LIKE ?";
            args = new String[]{"text/%", "application/%", "%package-archive%"};
        }
        ContentResolver cr = c.getContentResolver();
        Cursor cur = null;
        try {
            cur = cr.query(base, proj, sel, args, MediaStore.MediaColumns.DATE_MODIFIED + " DESC");
            if (cur == null) {
                r.error = "أعاد أندرويد نتيجة فارغة للمكتبة";
                AppLog.fail(c, "MediaStore.query(" + kind + ")", "cursor == null");
                return r;
            }
            int iData = cur.getColumnIndex(MediaStore.MediaColumns.DATA);
            int iName = cur.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
            int iSize = cur.getColumnIndex(MediaStore.MediaColumns.SIZE);
            int iDate = cur.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED);
            int iMime = cur.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE);
            int iId = cur.getColumnIndex(MediaStore.MediaColumns._ID);
            while (cur.moveToNext()) {
                if (r.items.size() >= CAP) { r.truncated = true; break; }
                String data = iData >= 0 ? cur.getString(iData) : null;
                if (data == null) continue;
                if (volumePath != null && !data.startsWith(volumePath + "/")) continue;
                long id = iId >= 0 ? cur.getLong(iId) : 0;
                String mime = iMime >= 0 ? cur.getString(iMime) : Fs.mimeOf(data);
                r.items.add(new Item(
                        data,
                        iName >= 0 ? cur.getString(iName) : new java.io.File(data).getName(),
                        mime == null ? "application/octet-stream" : mime,
                        iSize >= 0 ? cur.getLong(iSize) : 0,
                        iDate >= 0 ? cur.getLong(iDate) * 1000L : 0,
                        Uri.withAppendedPath(base, Long.toString(id)).toString(),
                        kind));
            }
        } catch (Throwable t) {
            r.error = "المكتبة غير متاحة: " + t.getClass().getSimpleName();
            AppLog.fail(c, "MediaStore.query(" + kind + ")", t);
        } finally {
            if (cur != null) try { cur.close(); } catch (Throwable ignored) { }
        }
        return r;
    }
}
