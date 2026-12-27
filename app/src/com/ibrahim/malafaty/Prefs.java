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
    public static String themeId(Context c) {
        String v = sp(c).getString("theme", "cosmos");
        String m = migrateTheme(v);
        if (!m.equals(v)) sp(c).edit().putString("theme", m).commit();
        return m;
    }

    /** Palettes from the first builds map onto the new ones so nobody loses their choice. */
    private static String migrateTheme(String v) {
        if ("sea".equals(v)) return "lagoon";
        if ("emerald".equals(v)) return "matrix";
        if ("night".equals(v)) return "cosmos";
        if ("sunset".equals(v)) return "gold";
        if ("lilac".equals(v)) return "plum";
        if ("sand".equals(v)) return "linen";
        return v;
    }
    public static void setThemeId(Context c, String id) { sp(c).edit().putString("theme", id).commit(); }

    // ---- which viewer opens a file: "" (not asked yet) | app | device ----
    public static String viewerFor(Context c, String kind) { return sp(c).getString("viewer_" + kind, ""); }
    public static void setViewerFor(Context c, String kind, String v) { sp(c).edit().putString("viewer_" + kind, v).commit(); }

    // ---- light / dark / follow system ----
    public static String nightMode(Context c) { return sp(c).getString("night", "auto"); }
    public static void setNightMode(Context c, String v) { sp(c).edit().putString("night", v).commit(); }

    // ---- storage card style: bar | circle ----
    public static String storageStyle(Context c) { return sp(c).getString("storageStyle", "bar"); }
    public static void setStorageStyle(Context c, String v) { sp(c).edit().putString("storageStyle", v).commit(); }

    // ---- save location ----
    public static String saveFolder(Context c) { return sp(c).getString("saveFolder", ""); }
    public static void setSaveFolder(Context c, String path) { sp(c).edit().putString("saveFolder", path).commit(); }

    // ---- language: ar | en ----
    public static String language(Context c) { return sp(c).getString("lang", "ar"); }
    public static void setLanguage(Context c, String lang) { sp(c).edit().putString("lang", lang).commit(); }

    // ---- font family ----
    public static String fontFamily(Context c) { return sp(c).getString("fontFamily", "default"); }
    public static void setFontFamily(Context c, String f) { sp(c).edit().putString("fontFamily", f).commit(); }

    // ---- font size (multiplier) ----
    public static float fontScale(Context c) { return sp(c).getFloat("font", 1f); }
    public static void setFontScale(Context c, float v) { sp(c).edit().putFloat("font", v).commit(); }

    // ---- files ----
    // ---- diagnostics counters ----
    public static int settingsOpens(Context c) { return sp(c).getInt("diagOpens", 0); }
    public static void bumpSettingsOpens(Context c) { sp(c).edit().putInt("diagOpens", settingsOpens(c) + 1).commit(); }
    public static int settingsTaps(Context c) { return sp(c).getInt("diagTaps", 0); }
    public static void bumpSettingsTaps(Context c) { sp(c).edit().putInt("diagTaps", settingsTaps(c) + 1).commit(); }
    public static void clearDiagCounters(Context c) { sp(c).edit().putInt("diagOpens", 0).putInt("diagTaps", 0).commit(); }

    // ---- background motion ----
    public static boolean reduceMotion(Context c) { return sp(c).getBoolean("reduceMotion", false); }
    public static void setReduceMotion(Context c, boolean v) { sp(c).edit().putBoolean("reduceMotion", v).commit(); }

    public static boolean showHidden(Context c) { return sp(c).getBoolean("showHidden", false); }
    public static void setShowHidden(Context c, boolean v) { sp(c).edit().putBoolean("showHidden", v).commit(); }

    /** name | date | size | type */
    public static String sortBy(Context c) { return sp(c).getString("sortBy", "name"); }
    public static void setSortBy(Context c, String v) { sp(c).edit().putString("sortBy", v).commit(); }
    public static boolean sortAsc(Context c) { return sp(c).getBoolean("sortAsc", true); }
    public static void setSortAsc(Context c, boolean v) { sp(c).edit().putBoolean("sortAsc", v).commit(); }

    public static boolean gridView(Context c) { return sp(c).getBoolean("grid", true); }
    public static void setGridView(Context c, boolean v) { sp(c).edit().putBoolean("grid", v).commit(); }

    /** Each section keeps its own shape; a section that was never set follows the home default. */
    public static String viewMode(Context c, String section) {
        String v = sp(c).getString("view_" + section, null);
        if (v != null) return v;
        return gridView(c) ? "grid" : "list";
    }

    public static void setViewMode(Context c, String section, String mode) {
        sp(c).edit().putString("view_" + section, mode).commit();
    }

    /** Forgets every per-section choice, used when the owner resets the app. */
    public static void clearSectionViews(Context c) {
        SharedPreferences.Editor e = sp(c).edit();
        for (String k : sp(c).getAll().keySet()) if (k.startsWith("view_")) e.remove(k);
        e.commit();
    }

    // ---- lock ----
    public static boolean lockEnabled(Context c) { return sp(c).getBoolean("lockOn", false); }
    public static void setLockEnabled(Context c, boolean v) { sp(c).edit().putBoolean("lockOn", v).commit(); }
    /** password | biometric */
    public static String lockMode(Context c) { return sp(c).getString("lockMode", "password"); }
    public static void setLockMode(Context c, String v) { sp(c).edit().putString("lockMode", v).commit(); }
    public static String lockSalt(Context c) { return sp(c).getString("lockSalt", ""); }
    public static String lockHash(Context c) { return sp(c).getString("lockHash", ""); }
    public static void setLockPassword(Context c, String salt, String hash) {
        sp(c).edit().putString("lockSalt", salt).putString("lockHash", hash).commit();
    }

    // ---- storage notification ----
    public static boolean storageNotify(Context c) { return sp(c).getBoolean("stNotify", false); }
    public static void setStorageNotify(Context c, boolean v) { sp(c).edit().putBoolean("stNotify", v).commit(); }
    public static int storageThreshold(Context c) { return sp(c).getInt("stThreshold", 10); }
    public static void setStorageThreshold(Context c, int v) { sp(c).edit().putInt("stThreshold", v).commit(); }

    public static boolean permsAsked(Context c) { return sp(c).getBoolean("permsAsked", false); }
    public static void setPermsAsked(Context c, boolean v) { sp(c).edit().putBoolean("permsAsked", v).commit(); }

    public static boolean askedNotif(Context c) { return sp(c).getBoolean("askedNotif", false); }
    public static void setAskedNotif(Context c, boolean v) { sp(c).edit().putBoolean("askedNotif", v).commit(); }
}
