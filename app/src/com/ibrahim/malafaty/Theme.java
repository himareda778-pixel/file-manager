package com.ibrahim.malafaty;

import android.content.Context;
import android.graphics.Color;

import java.util.ArrayList;
import java.util.List;

/**
 * Colour tokens for one screen. Every colour the UI draws comes from here, so a theme can change
 * without touching any screen code.
 */
public class Theme {
    public final String id;
    public final String name;
    public final boolean dark;
    public final boolean darkTheme;   // theme's own default mode

    public final int bg1, bg2, blob1, blob2;
    public final int card, cardStroke, tile, badge, text, sub, accent, line, track;
    public final int tileTop, tileBottom;
    public final int[] shades;

    private Theme(String id, String name, boolean darkTheme, int accent, int tileTop, int tileBottom, boolean dark) {
        this.id = id;
        this.name = name;
        this.darkTheme = darkTheme;
        this.dark = dark;
        this.accent = accent;
        this.tileTop = tileTop;
        this.tileBottom = tileBottom;

        if (dark) {
            bg1 = darken(accent, 0.90f);
            bg2 = darken(accent, 0.80f);
            blob1 = alpha(accent, 0.22f);
            blob2 = alpha(accent, 0.14f);
            card = 0x1FFFFFFF;
            cardStroke = 0x26FFFFFF;
            tile = 0x1FFFFFFF;
            badge = 0x33FFFFFF;
            text = 0xFFFFFFFF;
            sub = 0xB3FFFFFF;
            line = 0x1FFFFFFF;
            track = 0x1FFFFFFF;
            shades = new int[]{tileTop, tileBottom, darken(accent, 0.55f), darken(accent, 0.35f), 0x4E5A66, 0x6B7885};
        } else {
            bg1 = lighten(accent, 0.93f);
            bg2 = lighten(accent, 0.84f);
            blob1 = alpha(accent, 0.16f);
            blob2 = alpha(accent, 0.10f);
            card = 0xE6FFFFFF;
            cardStroke = 0x14000000;
            tile = 0xB3FFFFFF;
            badge = 0x33FFFFFF;
            text = 0xFF16211E;
            sub = 0x9916211E;
            line = 0x14000000;
            track = 0x1A000000;
            shades = new int[]{tileTop, tileBottom, darken(accent, 0.25f), darken(accent, 0.45f), 0x5F6B78, 0x7C8894};
        }
    }

    private static List<Theme> all;

    public static List<Theme> all() {
        if (all == null) {
            all = new ArrayList<>();
            all.add(new Theme("sea", S.t("theme_sea"), true, c("#7FD3E0"), c("#2E6472"), c("#1B414D"), true));
            all.add(new Theme("emerald", S.t("theme_emerald"), false, c("#2F7A55"), c("#3F7253"), c("#22452F"), false));
            all.add(new Theme("night", S.t("theme_night"), true, c("#9AA0DA"), c("#3C3F60"), c("#23253A"), true));
            all.add(new Theme("sunset", S.t("theme_sunset"), false, c("#B45C33"), c("#7E472B"), c("#4C2A19"), false));
            all.add(new Theme("lilac", S.t("theme_lilac"), false, c("#8A6A96"), c("#644E70"), c("#3B2E45"), false));
            all.add(new Theme("sand", S.t("theme_sand"), false, c("#967F55"), c("#6E5C3E"), c("#453A26"), false));
        }
        return all;
    }

    public static Theme byId(String id) {
        for (Theme t : all()) if (t.id.equals(id)) return t;
        return all().get(0);
    }

    /** The theme in use right now, honouring the theme choice and the light/dark setting. */
    public static Theme current(Context c) {
        Theme base = byId(Prefs.themeId(c));
        String mode = Prefs.nightMode(c); // auto | light | dark
        boolean dark;
        if ("dark".equals(mode)) dark = true;
        else if ("light".equals(mode)) dark = false;
        else dark = Prefs.isDark(c);
        return base.withDark(dark);
    }

    public Theme withDark(boolean dark) {
        if (dark == this.dark) return this;
        return new Theme(id, name, darkTheme, accent, tileTop, tileBottom, dark);
    }

    public static int lighten(int color, float f) {
        int r = (int) (Color.red(color) + (255 - Color.red(color)) * f);
        int g = (int) (Color.green(color) + (255 - Color.green(color)) * f);
        int b = (int) (Color.blue(color) + (255 - Color.blue(color)) * f);
        return Color.rgb(clamp(r), clamp(g), clamp(b));
    }

    public static int darken(int color, float f) {
        int r = (int) (Color.red(color) * (1 - f));
        int g = (int) (Color.green(color) * (1 - f));
        int b = (int) (Color.blue(color) * (1 - f));
        return Color.rgb(clamp(r), clamp(g), clamp(b));
    }

    public static int alpha(int color, float a) {
        return Color.argb((int) (255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }

    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    private static int c(String hex) { return Color.parseColor(hex); }
}
