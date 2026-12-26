package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Color;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Colour tokens for one screen. Every colour the UI draws comes from here.
 *
 * <p>The palettes are not written in code: the app reads the twelve themes from
 * {@code assets/themes.json}, each one carrying the six tokens the design file defines:
 * background (BG), surface (Card), primary, secondary, text and border.
 * Everything else the UI needs (soft background wash, secondary text, tile gradients,
 * chart shades) is derived from those six so a theme can never drift out of tune.
 */
public class Theme {

    public final String id;
    public final boolean dark;
    /** True for the twelve palettes the picker shows; false for their opposite-mode twins. */
    public final boolean shown;
    /** The same family in the opposite mode, used when the user forces light or dark. */
    public final String twinId;

    // the six tokens, exactly as they appear in themes.json
    public final int bgToken, cardToken, primaryToken, secondaryToken, textToken, borderToken;

    // derived tokens used across the screens
    public final int bg1, bg2, blob1, blob2;
    public final int card, cardStroke, tile, badge, text, sub, accent, secondary, line, track;
    public final int tileTop, tileBottom, tileBase, tileInner, plateTop, plateBottom;
    public final int[] shades;

    private Theme(String id, boolean dark, boolean shown, String twinId,
                  int bg, int card, int primary, int secondary, int textColor, int border) {
        this.id = id;
        this.dark = dark;
        this.shown = shown;
        this.twinId = twinId;
        this.bgToken = bg;
        this.cardToken = card;
        this.primaryToken = primary;
        this.secondaryToken = secondary;
        this.textToken = textColor;
        this.borderToken = border;

        this.bg1 = bg;
        this.bg2 = mix(bg, primary, dark ? 0.06f : 0.04f);
        this.blob1 = alpha(primary, 0.10f);
        this.blob2 = alpha(secondary, 0.07f);

        this.card = card;
        this.cardStroke = border;
        this.tile = card;

        this.text = textColor;
        this.sub = mix(textColor, bg, 0.36f);
        this.accent = primary;
        this.secondary = secondary;
        this.line = border;
        this.track = mix(card, border, 0.6f);

        // A tile is a mid-dark shade of the palette's own hue: same hue as the primary, about
        // 55% of its saturation (never below 22% or above 52%), lightness 30%. It must read as
        // a distinct surface against both the card and the background.
        float[] ph = rgbToHsl(primary);
        float tileHue = ph[0];
        float tileSat = Math.max(0.26f, Math.min(0.47f, ph[1] * 0.52f));
        float tileLight = 0.30f;
        this.tileBase = hslToColor(tileHue, tileSat, tileLight);
        this.tileTop = hslToColor(tileHue, tileSat, tileLight + 0.04f);
        this.tileBottom = hslToColor(tileHue, tileSat, tileLight - 0.04f);
        // the icon plate is pressed in by six points at its top and ten at its bottom, never more
        float fillAtPlateTop = rgbToHsl(mix(tileBase, 0xFFFFFFFF, 0.35f * (1f - 0.33f)))[2];
        float fillAtPlateBottom = rgbToHsl(mix(tileBase, 0xFFFFFFFF, 0.35f * (1f - 0.67f)))[2];
        this.plateTop = hslToColor(tileHue, tileSat, fillAtPlateTop - 0.06f);
        this.plateBottom = hslToColor(tileHue, tileSat, fillAtPlateBottom - 0.10f);
        this.tileInner = plateTop;
        // the square that holds the icon: the same colour lifted by ten percent
        this.badge = hslToColor(tileHue, tileSat, tileLight + 0.10f);

        this.shades = new int[]{
                primary,
                secondary,
                mix(primary, secondary, 0.5f),
                mix(primary, textColor, 0.25f),
                mix(secondary, textColor, 0.35f),
                mix(textColor, bg, 0.45f)
        };
    }

    // ---- loading ----

    private static List<Theme> all;
    private static Context appContext;

    /** Reads the palettes from assets/themes.json. Safe to call more than once. */
    public static synchronized void init(Context c) {
        if (c != null) appContext = c.getApplicationContext();
        if (all != null) return;
        List<Theme> list = new ArrayList<>();
        try {
            if (appContext == null) throw new java.io.IOException("no context");
            InputStream in = null;
            try {
                in = appContext.getAssets().open("themes.json");
            } catch (Exception ignored) { }
            if (in == null) {
                // same file, read from the classpath (used by the test runner)
                in = Theme.class.getClassLoader().getResourceAsStream("themes.json");
            }
            if (in == null) throw new java.io.IOException("themes.json not found");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONObject root = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            JSONArray arr = root.getJSONArray("themes");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new Theme(
                        o.getString("id"),
                        "dark".equals(o.optString("mode", "dark")),
                        o.optBoolean("shown", true),
                        o.optString("twin", ""),
                        Color.parseColor(o.getString("bg")),
                        Color.parseColor(o.getString("card")),
                        Color.parseColor(o.getString("primary")),
                        Color.parseColor(o.getString("secondary")),
                        Color.parseColor(o.getString("text")),
                        Color.parseColor(o.getString("border"))));
            }
        } catch (Exception e) {
            list.clear();
        }
        if (list.isEmpty()) {
            // never ship an app without a palette
            list.add(new Theme("cosmos", true, true, "",
                    Color.parseColor("#090E1A"), Color.parseColor("#131C31"),
                    Color.parseColor("#0EA5E9"), Color.parseColor("#6366F1"),
                    Color.parseColor("#F8FAFC"), Color.parseColor("#1E293B")));
        }
        all = list;
    }

    public static List<Theme> all() {
        if (all == null) init(null);
        return all;
    }

    public static Theme byId(Context c, String id) {
        Theme t = find(c, id);
        return t == null ? all().get(0) : t;
    }

    /** Look one palette up, or null when there is no such id. */
    public static Theme find(Context c, String id) {
        init(c);
        if (all != null) {
            for (Theme t : all) if (t.id.equals(id)) return t;
        }
        return null;
    }

    /** The twelve palettes the picker offers. */
    public static List<Theme> shown() {
        List<Theme> out = new ArrayList<>();
        for (Theme t : all()) if (t.shown) out.add(t);
        return out;
    }

    /**
     * The theme in use right now. The user picks a palette and, separately, whether the app
     * follows the system, light or dark; when the palette's own mode does not match, its twin
     * from the same colour family is used instead of switching the choice off.
     */
    public static Theme current(Context c) {
        init(c);
        Theme base = byId(c, Prefs.themeId(c));
        String mode = Prefs.nightMode(c);
        boolean wantDark;
        if ("dark".equals(mode)) wantDark = true;
        else if ("light".equals(mode)) wantDark = false;
        else wantDark = systemDark(c);
        if (base.dark == wantDark) return base;
        Theme twin = find(c, base.twinId);
        if (twin != null && twin.dark == wantDark) return twin;
        return base;
    }

    /** Whether the phone itself is in night mode right now. */
    public static boolean systemDark(Context c) {
        try {
            int mask = c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            return mask == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        } catch (Exception e) {
            return false;
        }
    }

    // ---- colour helpers ----

    /** Blends a toward b by f (0..1). */
    public static int mix(int a, int b, float f) {
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * f);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * f);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f);
        return Color.rgb(clamp(r), clamp(g), clamp(bl));
    }

    public static int lighten(int color, float f) { return mix(color, 0xFFFFFFFF, f); }

    public static int darken(int color, float f) { return mix(color, 0xFF000000, f); }

    public static int alpha(int color, float a) {
        return Color.argb((int) (255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }

    /** [hue 0..360, saturation 0..1, lightness 0..1]. */
    public static float[] rgbToHsl(int color) {
        float r = Color.red(color) / 255f, g = Color.green(color) / 255f, b = Color.blue(color) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        float l = (max + min) / 2f;
        float h = 0f, s = 0f;
        if (max != min) {
            float d = max - min;
            s = l > 0.5f ? d / (2f - max - min) : d / (max + min);
            if (max == r) h = (g - b) / d + (g < b ? 6f : 0f);
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h *= 60f;
        }
        return new float[]{h, s, l};
    }

    public static int hslToColor(float h, float s, float l) {
        h = ((h % 360f) + 360f) % 360f;
        s = Math.max(0f, Math.min(1f, s));
        l = Math.max(0f, Math.min(1f, l));
        float c = (1f - Math.abs(2f * l - 1f)) * s;
        float x = c * (1f - Math.abs((h / 60f) % 2f - 1f));
        float m = l - c / 2f;
        float r, g, b;
        if (h < 60) { r = c; g = x; b = 0; }
        else if (h < 120) { r = x; g = c; b = 0; }
        else if (h < 180) { r = 0; g = c; b = x; }
        else if (h < 240) { r = 0; g = x; b = c; }
        else if (h < 300) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        return Color.rgb(clamp(Math.round((r + m) * 255)), clamp(Math.round((g + m) * 255)), clamp(Math.round((b + m) * 255)));
    }

    /** WCAG relative luminance. */
    private static double lum(int c) {
        double r = channel(Color.red(c)), g = channel(Color.green(c)), b = channel(Color.blue(c));
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    /** Contrast ratio between two colours, 1..21. */
    public static double contrast(int a, int b) {
        double la = lum(a), lb = lum(b);
        double hi = Math.max(la, lb), lo = Math.min(la, lb);
        return (hi + 0.05) / (lo + 0.05);
    }

    /** Darkens a fill until white content on it reaches the wanted contrast. */
    static int readableFor(int color, double target) { return readable(color, target); }

    /** Darkens a fill until white text sits on it comfortably (used for the coloured tiles). */
    private static int readable(int color, double target) {
        int c = color;
        int guard = 0;
        while (contrast(0xFFFFFFFF, c) < target && guard < 40) {
            c = darken(c, 0.08f);
            guard++;
        }
        return c;
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
}
