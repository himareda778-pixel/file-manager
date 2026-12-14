package com.hima.files;

import android.graphics.Color;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Theme engine. The palette values are COLTON's, byte for byte, because he asked twice (2026-11-22
 * and 2026-11-23) that Malafaty look exactly like COLTON so he never finds a different style.
 * Nine families, each with a dark and a light variant; one is chosen and applied once per screen
 * by {@link #apply(Themes.P)} before any view is built.
 */
public final class Themes {

    public static final class P {
        public final String id, nameAr, family;
        public final boolean dark, flat;
        public final int bgTop, bgBottom, card, accent, accent2, text, dim;

        P(String id, String nameAr, String family, boolean dark, boolean flat,
          int bgTop, int bgBottom, int card, int accent, int accent2, int text, int dim) {
            this.id = id; this.nameAr = nameAr; this.family = family; this.dark = dark; this.flat = flat;
            this.bgTop = bgTop; this.bgBottom = bgBottom; this.card = card;
            this.accent = accent; this.accent2 = accent2; this.text = text; this.dim = dim;
        }
    }

    private static int c(String s) { return Color.parseColor(s); }

    /** Exact COLTON 1.2 palette. */
    public static final List<P> ALL = new ArrayList<>();
    static {
        ALL.add(new P("sea", "البحر", "sea", true, false, c("#031722"), c("#1AA6A9"), c("#0B2C3A"), c("#2BD4D0"), c("#9DF5E4"), c("#EAFBFA"), c("#9ED6D6")));
        ALL.add(new P("sea_light", "البحر", "sea", false, false, c("#F2FBFB"), c("#D6F0EE"), c("#E0F4F2"), c("#0B7F82"), c("#2BB5B0"), c("#0B2C3A"), c("#3F6468")));
        ALL.add(new P("night", "البنفسجي", "violet", true, false, c("#080A24"), c("#4F4BA3"), c("#171A45"), c("#9A8CFF"), c("#6EE7F0"), c("#EFEEFF"), c("#B7B4EC")));
        ALL.add(new P("calm_lavender", "البنفسجي", "violet", false, true, c("#F9F7FC"), c("#F0EBF8"), c("#F0EBF8"), c("#8B6BAE"), c("#B89FD4"), c("#2E233D"), c("#6B5B7B")));
        ALL.add(new P("sunset", "الغروب", "sunset", true, false, c("#1D0A1C"), c("#B3693F"), c("#35172F"), c("#FF9A55"), c("#FFD27A"), c("#FFF1E6"), c("#EDBFA6")));
        ALL.add(new P("sunset_light", "الغروب", "sunset", false, false, c("#FFF8F2"), c("#FFE3CC"), c("#FFECDC"), c("#B84E0E"), c("#E8903A"), c("#3A1A12"), c("#6E4C3C")));
        ALL.add(new P("emerald", "الزمردي", "emerald", true, false, c("#05130B"), c("#2E7F59"), c("#0E2E1D"), c("#4EDC8B"), c("#C3F7A8"), c("#EAFBF1"), c("#A6D9BA")));
        ALL.add(new P("misty_forest", "الزمردي", "emerald", false, true, c("#F5F8F6"), c("#E8F0EB"), c("#E8F0EB"), c("#4A7C59"), c("#84A98C"), c("#1F3626"), c("#526B5C")));
        ALL.add(new P("steel", "الفولاذي", "steel", true, false, c("#0A0C10"), c("#6B7886"), c("#1A1F27"), c("#9FB3C8"), c("#E3C58E"), c("#F2F5F8"), c("#B4BEC9")));
        ALL.add(new P("steel_light", "الفولاذي", "steel", false, false, c("#F6F8FA"), c("#E1E6EC"), c("#E9EDF2"), c("#5A6068"), c("#9A7A45"), c("#1B2430"), c("#505C6B")));
        ALL.add(new P("vice", "فايس سيتي", "vice", true, false, c("#12062B"), c("#8A3A68"), c("#2A0F45"), c("#FF3FA4"), c("#35E0FF"), c("#FFF1FA"), c("#E7B5D8")));
        ALL.add(new P("vice_light", "فايس سيتي", "vice", false, false, c("#FFF5FB"), c("#F9DCEC"), c("#FBE6F2"), c("#B3125A"), c("#0A8DA6"), c("#3B0F2E"), c("#744561")));
        ALL.add(new P("ocean_dark", "المحيط", "ocean", true, false, c("#040D1F"), c("#2E5E9E"), c("#0B2147"), c("#4DA3FF"), c("#8FD0FF"), c("#EAF3FF"), c("#A9C3E4")));
        ALL.add(new P("calm_deep_ocean", "المحيط", "ocean", false, true, c("#F4F9FD"), c("#E6F2FA"), c("#E6F2FA"), c("#3B82A6"), c("#56B4D3"), c("#1E3A5F"), c("#64748B")));
        ALL.add(new P("sands_dark", "الرمال", "sands", true, false, c("#15120A"), c("#7C6C3E"), c("#2A241A"), c("#D4BC85"), c("#F0E0B8"), c("#FBF3E8"), c("#CDB8A0")));
        ALL.add(new P("soft_desert_sands", "الرمال", "sands", false, true, c("#FAF8F5"), c("#F2ECE1"), c("#F2ECE1"), c("#B08968"), c("#DDB892"), c("#4A3B32"), c("#7F6A5D")));
        ALL.add(new P("west", "غروب الغرب", "west", true, false, c("#190507"), c("#8E1A20"), c("#2B0A0E"), c("#E8632F"), c("#F0B45C"), c("#FFF3E8"), c("#E0AE96")));
        ALL.add(new P("west_light", "غروب الغرب", "west", false, false, c("#FFF6EE"), c("#FFE0C2"), c("#FFEDDB"), c("#B33E12"), c("#E07B2E"), c("#3A1508"), c("#7A4E38")));
    }

    // ---- applied state, read by Ui when it builds views ----
    public static P p = ALL.get(0);
    public static int line, track, stroke;

    private Themes() {}

    public static void load(android.content.Context ctx) {
        String fam = Prefs.themeFamily(ctx);
        boolean dark = Prefs.themeDark(ctx);
        P found = null;
        for (P q : ALL) if (q.family.equals(fam) && q.dark == dark) { found = q; break; }
        if (found == null) for (P q : ALL) if (q.family.equals(fam)) { found = q; break; }
        apply(found == null ? ALL.get(0) : found);
    }

    public static void apply(P t) {
        p = t;
        line = blend(t.text, t.card, 0.14f);
        track = blend(t.text, t.card, 0.09f);
        stroke = blend(t.text, t.card, 0.18f);
    }

    /** Family order for the picker, with the Arabic names he already knows. */
    public static Map<String, String> families() {
        Map<String, String> m = new LinkedHashMap<>();
        for (P q : ALL) if (!m.containsKey(q.family)) m.put(q.family, q.nameAr);
        return m;
    }

    public static P variant(String family, boolean dark) {
        for (P q : ALL) if (q.family.equals(family) && q.dark == dark) return q;
        for (P q : ALL) if (q.family.equals(family)) return q;
        return ALL.get(0);
    }

    public static int blend(int fg, int bg, float amount) {
        float a = Math.max(0f, Math.min(1f, amount));
        int r = (int) (Color.red(fg) * a + Color.red(bg) * (1 - a));
        int g = (int) (Color.green(fg) * a + Color.green(bg) * (1 - a));
        int b = (int) (Color.blue(fg) * a + Color.blue(bg) * (1 - a));
        return Color.rgb(r, g, b);
    }

    /** Translucent version of a colour, for the waves and the tile shine. */
    public static int withAlpha(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int soft(int accent) {
        return blend(accent, p.card, 0.16f);
    }

    public static boolean isLight() {
        return !p.dark;
    }
}
