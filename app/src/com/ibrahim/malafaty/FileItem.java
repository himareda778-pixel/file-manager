package com.ibrahim.malafaty;

import android.graphics.drawable.Drawable;
import android.net.Uri;

/** One row/tile in a list: file, folder, media item or app. */
public class FileItem {
    public static final int KIND_DIR = 0;
    public static final int KIND_IMAGE = 1;
    public static final int KIND_VIDEO = 2;
    public static final int KIND_AUDIO = 3;
    public static final int KIND_DOC = 4;
    public static final int KIND_APP = 5;
    public static final int KIND_FILE = 6;

    public String name;
    public String path;
    public String mime;
    public long size;
    public long modified;
    public boolean dir;
    public int kind = KIND_FILE;
    public Uri uri;
    public String packageName;
    public Drawable icon;
    public int count = -1;   // children count for folders
}
