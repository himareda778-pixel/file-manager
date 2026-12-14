package com.hima.files;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * One place that owns every stored setting (mistakes log rule 1: one source of truth).
 *
 * Settings written by the 1.7.x builds lived in "fm_settings" with a few different keys; we read
 * those once and carry them over, so a rebuild does not silently drop his theme, text size or
 * reduced-motion choice (checklist item: settings migration).
 */
public final class Prefs {
    private static final String FILE = "malafaty";
    private static final String OLD_FILE = "fm_settings";

    private static final String K_THEME_FAMILY = "theme_family";
    private static final String K_THEME_DARK = "theme_dark";
    private static final String K_FONT_SCALE = "font_scale";
    private static final String K_REDUCE_MOTION = "reduce_motion";
    private static final String K_VIEW_MODE = "view_mode";
    private static final String K_SORT = "sort";
    private static final String K_FAVOURITES = "favourites";
    private static final String K_LAST_ERROR = "last_error";
    private static final String K_MIGRATED = "migrated_v2";

    public static final float FONT_MIN = 1.0f;
    public static final float FONT_MAX = 1.5f;

    private Prefs() {}

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static SharedPreferences old(Context c) {
        return c.getApplicationContext().getSharedPreferences(OLD_FILE, Context.MODE_PRIVATE);
    }

    /** Read 1.7.x settings once. Every value is only copied when the new file has none. */
    public static void migrateIfNeeded(Context c) {
        SharedPreferences n = p(c);
        if (n.getBoolean(K_MIGRATED, false)) return;
        SharedPreferences o = old(c);
        SharedPreferences.Editor e = n.edit();
        if (!n.contains(K_THEME_FAMILY) && o.contains(K_THEME_FAMILY)) {
            e.putString(K_THEME_FAMILY, o.getString(K_THEME_FAMILY, "sea"));
        }
        if (!n.contains(K_THEME_DARK) && o.contains(K_THEME_DARK)) {
            e.putBoolean(K_THEME_DARK, o.getBoolean(K_THEME_DARK, true));
        }
        if (!n.contains(K_FONT_SCALE) && o.contains("font_large")) {
            e.putFloat(K_FONT_SCALE, o.getBoolean("font_large", false) ? 1.18f : 1f);
        }
        if (!n.contains(K_REDUCE_MOTION) && o.contains("reduce_motion")) {
            e.putBoolean(K_REDUCE_MOTION, o.getBoolean("reduce_motion", false));
        }
        if (!n.contains(K_VIEW_MODE) && o.contains(K_VIEW_MODE)) {
            e.putString(K_VIEW_MODE, o.getString(K_VIEW_MODE, "list"));
        }
        if (!n.contains(K_SORT) && o.contains(K_SORT)) {
            e.putString(K_SORT, o.getString(K_SORT, "DATE:desc"));
        }
        e.putBoolean(K_MIGRATED, true).apply();
    }

    public static String themeFamily(Context c) {
        return p(c).getString(K_THEME_FAMILY, "sea");
    }

    public static boolean themeDark(Context c) {
        return p(c).getBoolean(K_THEME_DARK, true);
    }

    public static void setTheme(Context c, String family, boolean dark) {
        p(c).edit().putString(K_THEME_FAMILY, family).putBoolean(K_THEME_DARK, dark).apply();
    }

    public static float fontScale(Context c) {
        float f = p(c).getFloat(K_FONT_SCALE, 1f);
        if (f < FONT_MIN) f = FONT_MIN;
        if (f > FONT_MAX) f = FONT_MAX;
        return f;
    }

    public static void setFontScale(Context c, float scale) {
        float f = Math.max(FONT_MIN, Math.min(FONT_MAX, scale));
        p(c).edit().putFloat(K_FONT_SCALE, f).apply();
    }

    public static boolean reduceMotion(Context c) {
        return p(c).getBoolean(K_REDUCE_MOTION, false);
    }

    public static void setReduceMotion(Context c, boolean on) {
        p(c).edit().putBoolean(K_REDUCE_MOTION, on).apply();
    }

    public static String viewMode(Context c) {
        return p(c).getString(K_VIEW_MODE, "list");
    }

    public static void setViewMode(Context c, String mode) {
        p(c).edit().putString(K_VIEW_MODE, mode).apply();
    }

    public static com.hima.files.core.SortSpec sort(Context c) {
        return com.hima.files.core.SortSpec.parse(p(c).getString(K_SORT, "DATE:desc"));
    }

    public static void setSort(Context c, com.hima.files.core.SortSpec s) {
        p(c).edit().putString(K_SORT, s.store()).apply();
    }

    public static Set<String> favourites(Context c) {
        Set<String> s = p(c).getStringSet(K_FAVOURITES, null);
        return s == null ? Collections.<String>emptySet() : new HashSet<>(s);
    }

    public static void toggleFavourite(Context c, String path) {
        Set<String> s = favourites(c);
        if (!s.remove(path)) s.add(path);
        p(c).edit().putStringSet(K_FAVOURITES, s).apply();
    }

    public static String lastError(Context c) {
        return p(c).getString(K_LAST_ERROR, null);
    }

    public static void setLastError(Context c, String msg) {
        p(c).edit().putString(K_LAST_ERROR, msg == null ? null : msg.trim()).apply();
    }

    static String keyFontScale() { return K_FONT_SCALE; }

    static String human(Context c) {
        return String.format(Locale.US, "theme=%s dark=%s font=%.2f motion=%s view=%s",
                themeFamily(c), themeDark(c), fontScale(c), reduceMotion(c) ? "reduced" : "on", viewMode(c));
    }
}
