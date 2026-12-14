package com.hima.files;

import android.app.AppOpsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Process;
import android.provider.Settings;

/**
 * Permission truth. The audit found the old build asked once, hid the card and then showed an empty
 * folder; here every state is readable at any time and is displayed permanently (defect 8).
 */
public final class Access {

    private Access() {}

    /** All files access (MANAGE_EXTERNAL_STORAGE). This is the one that makes a real file manager work. */
    public static boolean allFiles(Context c) {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                return Environment.isExternalStorageManager();
            } catch (Throwable t) {
                AppLog.fail(c, "Environment.isExternalStorageManager", t);
                return false;
            }
        }
        return c.checkPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE, Process.myPid(), Process.myUid())
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Opens the screen where he grants all-files access to this app. */
    public static Intent allFilesIntent(Context c) {
        if (Build.VERSION.SDK_INT >= 30) {
            Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
            i.setData(Uri.parse("package:" + c.getPackageName()));
            if (i.resolveActivity(c.getPackageManager()) != null) return i;
            Intent fallback = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
            if (fallback.resolveActivity(c.getPackageManager()) != null) return fallback;
        }
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.getPackageName()));
    }

    /** Media read permissions for the gallery/music library (13+ split them, below 13 one permission). */
    public static boolean media(Context c, String kind) {
        String perm;
        if (Build.VERSION.SDK_INT >= 33) {
            if ("image".equals(kind)) perm = "android.permission.READ_MEDIA_IMAGES";
            else if ("video".equals(kind)) perm = "android.permission.READ_MEDIA_VIDEO";
            else perm = "android.permission.READ_MEDIA_AUDIO";
        } else {
            perm = android.Manifest.permission.READ_EXTERNAL_STORAGE;
        }
        return c.checkPermission(perm, Process.myPid(), Process.myUid()) == PackageManager.PERMISSION_GRANTED;
    }

    public static String[] mediaPermissionsToRequest() {
        if (Build.VERSION.SDK_INT >= 33) {
            return new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO",
                    "android.permission.READ_MEDIA_AUDIO"};
        }
        return new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    /** Usage access, needed only for the Apps screen's storage figures. Absent = "not available", not zero. */
    public static boolean usageAccess(Context c) {
        try {
            AppOpsManager ops = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode;
            if (Build.VERSION.SDK_INT >= 29) {
                mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
            } else {
                mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName());
            }
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            AppLog.fail(c, "AppOpsManager.checkOpNoThrow(GET_USAGE_STATS)", t);
            return false;
        }
    }

    public static Intent usageAccessIntent() {
        return new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
    }

    public static String state(boolean granted) {
        return granted ? "ممنوح" : "مرفوض";
    }

    public static String androidVersion() {
        return "أندرويد " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")";
    }

    public static String device() {
        return Build.MANUFACTURER + " " + Build.MODEL;
    }
}
