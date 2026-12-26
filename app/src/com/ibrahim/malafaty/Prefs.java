package com.ibrahim.malafaty;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;

/** All persisted settings of the app. */
public class Prefs {
    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("malafaty_prefs", Context.MODE_PRIVATE);
    }

    // ---- theme ----
    public static String themeId(Context c) { return sp(c).getString("theme", "sea"); }
    public static void setThemeId(Context c, String id) { sp(c).edit().putString("theme", id).apply(); }

    // ---- storage card style: bar | circle ----
    public static String storageStyle(Context c) { return sp(c).getString("storageStyle", "bar"); }
    public static void setStorageStyle(Context c, String v) { sp(c).edit().putString("storageStyle", v).apply(); }

    // ---- save location ----
    public static String saveFolder(Context c) { return sp(c).getString("saveFolder", ""); }
    public static void setSaveFolder(Context c, String path) { sp(c).edit().putString("saveFolder", path).apply(); }

    // ---- language: ar | en ----
    public static String language(Context c) { return sp(c).getString("lang", "ar"); }
    public static void setLanguage(Context c, String lang) { sp(c).edit().putString("lang", lang).apply(); }

    // ---- font family ----
    public static String fontFamily(Context c) { return sp(c).getString("fontFamily", "default"); }
    public static void setFontFamily(Context c, String f) { sp(c).edit().putString("fontFamily", f).apply(); }

    // ---- font size (multiplier) ----
    public static float fontScale(Context c) { return sp(c).getFloat("font", 1f); }
    public static void setFontScale(Context c, float v) { sp(c).edit().putFloat("font", v).apply(); }

    // ---- night mode: auto | light | dark ----
    public static String nightMode(Context c) { return sp(c).getString("night", "auto"); }
    public static void setNightMode(Context c, String v) { sp(c).edit().putString("night", v).apply(); }
    public static int nightStart(Context c) { return sp(c).getInt("nightStart", 19); }
    public static void setNightStart(Context c, int v) { sp(c).edit().putInt("nightStart", v).apply(); }
    public static int nightEnd(Context c) { return sp(c).getInt("nightEnd", 7); }
    public static void setNightEnd(Context c, int v) { sp(c).edit().putInt("nightEnd", v).apply(); }

    /** True when the UI should be dark right now. */
    public static boolean isDark(Context c) {
        String m = nightMode(c);
        if ("dark".equals(m)) return true;
        if ("light".equals(m)) return false;
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        int s = nightStart(c), e = nightEnd(c);
        if (s == e) return false;
        if (s < e) return h >= s && h < e;
        return h >= s || h < e;
    }

    // ---- files ----
    public static boolean showHidden(Context c) { return sp(c).getBoolean("showHidden", false); }
    public static void setShowHidden(Context c, boolean v) { sp(c).edit().putBoolean("showHidden", v).apply(); }

    /** name | date | size | type */
    public static String sortBy(Context c) { return sp(c).getString("sortBy", "name"); }
    public static void setSortBy(Context c, String v) { sp(c).edit().putString("sortBy", v).apply(); }
    public static boolean sortAsc(Context c) { return sp(c).getBoolean("sortAsc", true); }
    public static void setSortAsc(Context c, boolean v) { sp(c).edit().putBoolean("sortAsc", v).apply(); }

    public static boolean gridView(Context c) { return sp(c).getBoolean("grid", true); }
    public static void setGridView(Context c, boolean v) { sp(c).edit().putBoolean("grid", v).apply(); }

    // ---- lock ----
    public static boolean lockEnabled(Context c) { return sp(c).getBoolean("lockOn", false); }
    public static void setLockEnabled(Context c, boolean v) { sp(c).edit().putBoolean("lockOn", v).apply(); }
    /** password | biometric */
    public static String lockMode(Context c) { return sp(c).getString("lockMode", "password"); }
    public static void setLockMode(Context c, String v) { sp(c).edit().putString("lockMode", v).apply(); }
    public static String lockSalt(Context c) { return sp(c).getString("lockSalt", ""); }
    public static String lockHash(Context c) { return sp(c).getString("lockHash", ""); }
    public static void setLockPassword(Context c, String salt, String hash) {
        sp(c).edit().putString("lockSalt", salt).putString("lockHash", hash).apply();
    }

    // ---- storage notification ----
    public static boolean storageNotify(Context c) { return sp(c).getBoolean("stNotify", false); }
    public static void setStorageNotify(Context c, boolean v) { sp(c).edit().putBoolean("stNotify", v).apply(); }
    public static int storageThreshold(Context c) { return sp(c).getInt("stThreshold", 10); }
    public static void setStorageThreshold(Context c, int v) { sp(c).edit().putInt("stThreshold", v).apply(); }

    public static boolean askedNotif(Context c) { return sp(c).getBoolean("askedNotif", false); }
    public static void setAskedNotif(Context c, boolean v) { sp(c).edit().putBoolean("askedNotif", v).apply(); }
}
