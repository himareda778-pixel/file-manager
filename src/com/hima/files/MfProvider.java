package com.hima.files;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import com.hima.files.core.PathGuard;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Hands a single file to another app for viewing or sharing.
 *
 * We use our own provider (the app carries no support library) and it only ever opens files inside
 * storage roots or the app's own directories, after a canonical path check. Grants are one-shot
 * read grants attached to the intent, never a broad export (reference 13: restricted URI grants).
 */
public final class MfProvider extends ContentProvider {

    public static final String AUTHORITY = "com.hima.files.files";

    public static Uri uriFor(String path) {
        Uri.Builder b = new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("f");
        if (path != null) {
            for (String seg : path.split("/")) if (!seg.isEmpty()) b.appendPath(seg);
        }
        return b.build();
    }

    private static String pathOf(Uri uri) throws FileNotFoundException {
        java.util.List<String> segs = uri.getPathSegments();
        if (segs.size() < 2 || !"f".equals(segs.get(0))) throw new FileNotFoundException("bad uri");
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < segs.size(); i++) sb.append('/').append(segs.get(i));
        return sb.toString();
    }

    private static final String[] ROOTS = {"/storage", "/mnt/media_rw", "/data/user/0", "/data/data"};

    private static File resolve(Uri uri) throws FileNotFoundException {
        String canonical = PathGuard.canonical(pathOf(uri));
        boolean inside = false;
        for (String root : ROOTS) if (PathGuard.inside(root, canonical)) { inside = true; break; }
        if (!inside) throw new FileNotFoundException("outside allowed roots");
        File f = new File(canonical);
        if (!f.isFile()) throw new FileNotFoundException("not a file");
        return f;
    }

    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (mode != null && mode.contains("w")) throw new FileNotFoundException("read only");
        File f = resolve(uri);
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public String getType(Uri uri) {
        try { return Fs.mimeOf(resolve(uri).getName()); }
        catch (FileNotFoundException e) { return "application/octet-stream"; }
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        try {
            File f = resolve(uri);
            String[] cols = projection != null ? projection : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
            MatrixCursor c = new MatrixCursor(cols, 1);
            Object[] row = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) row[i] = f.getName();
                else if (OpenableColumns.SIZE.equals(cols[i])) row[i] = f.length();
                else row[i] = null;
            }
            c.addRow(row);
            return c;
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { return 0; }
}
