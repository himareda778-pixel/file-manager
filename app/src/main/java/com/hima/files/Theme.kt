package com.hima.files

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable

/**
 * Theme engine: the exact 8 COLTON theme families (sea, violet, sunset,
 * emerald, steel, vice, ocean, sands), each with a dark and a light variant,
 * transferred from the COLTON Theme.kt source (commit 409285e, calmer
 * gradients update synced 2026-11-21: subdued dark endpoints, Steel/Sea/Sand
 * unchanged per user instruction) for the user's cross-project theme request. The app's original palette stays the
 * default until the user picks a theme; no theme is pre-selected for them.
 */
object ThemeManager {
    private const val PREFS = "fm_settings"
    private const val KEY_FAMILY = "theme_family"
    private const val KEY_DARK = "theme_dark"
    private const val KEY_LEGACY = "theme_id"

    data class P(
        val id: String, val nameAr: String,
        val bgTop: Int, val bgBottom: Int, val card: Int,
        val accent: Int, val accent2: Int, val text: Int, val dim: Int,
        val flat: Boolean = false, val family: String, val dark: Boolean,
    )

    private fun c(s: String) = Color.parseColor(s)

    // Exact palette values from COLTON 1.2 Theme.kt
    val all = listOf(
        P("sea", "البحر", c("#031722"), c("#1AA6A9"), c("#0B2C3A"), c("#2BD4D0"), c("#9DF5E4"), c("#EAFBFA"), c("#9ED6D6"), family = "sea", dark = true),
        P("sea_light", "البحر", c("#F2FBFB"), c("#D6F0EE"), c("#E0F4F2"), c("#0B7F82"), c("#2BB5B0"), c("#0B2C3A"), c("#3F6468"), family = "sea", dark = false),
        P("night", "البنفسجي", c("#080A24"), c("#4F4BA3"), c("#171A45"), c("#9A8CFF"), c("#6EE7F0"), c("#EFEEFF"), c("#B7B4EC"), family = "violet", dark = true),
        P("calm_lavender", "البنفسجي", c("#F9F7FC"), c("#F0EBF8"), c("#F0EBF8"), c("#8B6BAE"), c("#B89FD4"), c("#2E233D"), c("#6B5B7B"), flat = true, family = "violet", dark = false),
        P("sunset", "الغروب", c("#1D0A1C"), c("#B3693F"), c("#35172F"), c("#FF9A55"), c("#FFD27A"), c("#FFF1E6"), c("#EDBFA6"), family = "sunset", dark = true),
        P("sunset_light", "الغروب", c("#FFF8F2"), c("#FFE3CC"), c("#FFECDC"), c("#B84E0E"), c("#E8903A"), c("#3A1A12"), c("#6E4C3C"), family = "sunset", dark = false),
        P("emerald", "الزمردي", c("#05130B"), c("#2E7F59"), c("#0E2E1D"), c("#4EDC8B"), c("#C3F7A8"), c("#EAFBF1"), c("#A6D9BA"), family = "emerald", dark = true),
        P("misty_forest", "الزمردي", c("#F5F8F6"), c("#E8F0EB"), c("#E8F0EB"), c("#4A7C59"), c("#84A98C"), c("#1F3626"), c("#526B5C"), flat = true, family = "emerald", dark = false),
        P("steel", "الفولاذي", c("#0A0C10"), c("#6B7886"), c("#1A1F27"), c("#9FB3C8"), c("#E3C58E"), c("#F2F5F8"), c("#B4BEC9"), family = "steel", dark = true),
        P("steel_light", "الفولاذي", c("#F6F8FA"), c("#E1E6EC"), c("#E9EDF2"), c("#5A6068"), c("#9A7A45"), c("#1B2430"), c("#505C6B"), family = "steel", dark = false),
        P("vice", "فايس سيتي", c("#12062B"), c("#8A3A68"), c("#2A0F45"), c("#FF3FA4"), c("#35E0FF"), c("#FFF1FA"), c("#E7B5D8"), family = "vice", dark = true),
        P("vice_light", "فايس سيتي", c("#FFF5FB"), c("#F9DCEC"), c("#FBE6F2"), c("#B3125A"), c("#0A8DA6"), c("#3B0F2E"), c("#744561"), family = "vice", dark = false),
        P("ocean_dark", "المحيط", c("#040D1F"), c("#2E5E9E"), c("#0B2147"), c("#4DA3FF"), c("#8FD0FF"), c("#EAF3FF"), c("#A9C3E4"), family = "ocean", dark = true),
        P("calm_deep_ocean", "المحيط", c("#F4F9FD"), c("#E6F2FA"), c("#E6F2FA"), c("#3B82A6"), c("#56B4D3"), c("#1E3A5F"), c("#64748B"), flat = true, family = "ocean", dark = false),
        P("sands_dark", "الرمال", c("#15120A"), c("#7C6C3E"), c("#2A241A"), c("#D4BC85"), c("#F0E0B8"), c("#FBF3E8"), c("#CDB8A0"), family = "sands", dark = true),
        P("soft_desert_sands", "الرمال", c("#FAF8F5"), c("#F2ECE1"), c("#F2ECE1"), c("#B08968"), c("#DDB892"), c("#4A3B32"), c("#7F6A5D"), flat = true, family = "sands", dark = false),
        // «غروب الغرب» — مرشح معاينة فقط (مستوحى من غروب Red Dead Redemption 2)، غير قابل للاختيار بعد
        P("west", "غروب الغرب", c("#190507"), c("#8E1A20"), c("#2B0A0E"), c("#E8632F"), c("#F0B45C"), c("#FFF3E8"), c("#E0AE96"), family = "west", dark = true),
        P("west_light", "غروب الغرب", c("#FFF6EE"), c("#FFE0C2"), c("#FFEDDB"), c("#B33E12"), c("#E07B2E"), c("#3A1508"), c("#7A4E38"), family = "west", dark = false),
        // معاينات بديلة لنفس السمة (غير قابلة للاختيار): جمر المخيم / ذهب السهول / ليل الغرب
        P("west_ember", "غروب الغرب", c("#0E0806"), c("#45200E"), c("#1E100A"), c("#FF8C3A"), c("#FFC46B"), c("#FFF3E8"), c("#D9A98C"), family = "west_ember", dark = true),
        P("west_gold", "غروب الغرب", c("#181005"), c("#A06820"), c("#2C1E0C"), c("#FFC46B"), c("#FF8C5A"), c("#FFF6E8"), c("#E0C09A"), family = "west_gold", dark = true),
        P("west_night", "غروب الغرب", c("#070B16"), c("#16224A"), c("#101832"), c("#F0B45C"), c("#E8632F"), c("#EEF2FF"), c("#A8B4DC"), family = "west_night", dark = true),
    )

    val families: List<Pair<String, String>> =
        all.map { it.family to it.nameAr }.distinct().filter { !it.first.startsWith("west") }

    fun variant(family: String, dark: Boolean): P =
        all.firstOrNull { it.family == family && it.dark == dark } ?: all[0]

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Saved family; defaults to COLTON's default (sea) so Malafaty opens with
     *  the same look as COLTON. Migrates a legacy v1.1 theme_id where the
     *  family survives in COLTON. */
    fun savedFamily(ctx: Context): String {
        val p = prefs(ctx)
        p.getString(KEY_FAMILY, null)?.let { return it }
        val legacy = p.getString(KEY_LEGACY, null) ?: return "sea"
        val mapped = when (legacy) {
            "calm_deep_ocean" -> "ocean"
            "misty_forest" -> "emerald"
            "soft_desert_sands" -> "sands"
            "calm_lavender" -> "violet"
            else -> null
        }
        p.edit().apply {
            remove(KEY_LEGACY)
            if (mapped != null) {
                putString(KEY_FAMILY, mapped)
                putBoolean(KEY_DARK, false)
            }
        }.apply()
        return mapped ?: "sea"
    }

    fun isDark(ctx: Context) = prefs(ctx).getBoolean(KEY_DARK, true)

    /** Current palette; always one of the 8 COLTON families. */
    fun current(ctx: Context): P = variant(savedFamily(ctx), isDark(ctx))

    fun select(ctx: Context, family: String, dark: Boolean) {
        prefs(ctx).edit().apply {
            putString(KEY_FAMILY, family)
            putBoolean(KEY_DARK, dark)
        }.apply()
        applyPalette(current(ctx))
    }

    fun applyPalette(t: P) {
        C.bg = t.bgTop; C.bgBottom = t.bgBottom; C.flat = t.flat
        C.card = t.card; C.ink = t.text; C.sub = dimText(t)
        C.line = blend(t.text, t.bgTop, if (t.dark) 0.22f else 0.14f)
        C.track = blend(t.text, t.bgTop, if (t.dark) 0.16f else 0.10f)
        C.accent = t.accent; C.accent2 = t.accent2
        C.brand = accentText(t)
        C.brandSoft = blend(t.accent, t.card, if (t.dark) 0.30f else 0.16f)
        C.cardStroke = withAlpha(t.accent, 0x55)
    }

    fun applySaved(ctx: Context) = applyPalette(current(ctx))

    // ---- COLTON theme engine helpers (ported 1:1 so every surface matches) ----
    private fun lum(x: Int): Double { fun ch(v: Int): Double { val s = v / 255.0; return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4) }; return 0.2126 * ch(Color.red(x)) + 0.7152 * ch(Color.green(x)) + 0.0722 * ch(Color.blue(x)) }
    fun contrast(a: Int, b: Int): Double { val x = lum(a); val y = lum(b); return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05) }
    fun accentText(t: P): Int {
        var c = t.accent2; var k = 0f
        while (k < 1f && (contrast(c, t.card) < 4.5 || contrast(c, t.bgTop) < 4.5)) {
            k += 0.05f
            c = Color.rgb((Color.red(t.accent2) + (Color.red(t.text) - Color.red(t.accent2)) * k).toInt(), (Color.green(t.accent2) + (Color.green(t.text) - Color.green(t.accent2)) * k).toInt(), (Color.blue(t.accent2) + (Color.blue(t.text) - Color.blue(t.accent2)) * k).toInt())
        }
        return c
    }
    fun isLight(t: P) = lum(t.bgTop) > 0.4
    fun over(top: Int, bottom: Int): Int { val a = Color.alpha(top) / 255f; return Color.rgb((Color.red(top) * a + Color.red(bottom) * (1 - a)).toInt(), (Color.green(top) * a + Color.green(bottom) * (1 - a)).toInt(), (Color.blue(top) * a + Color.blue(bottom) * (1 - a)).toInt()) }
    fun onFill(t: P, fill: Int): Int = listOf(t.text, t.bgTop, Color.BLACK, Color.WHITE).maxByOrNull { contrast(it, fill) }!!
    fun legible(c0: Int, t: P, vararg on: Int): Int {
        var k = 0f; var c = c0
        while (k < 1f && on.any { contrast(c, it) < 4.5 }) {
            k += 0.05f
            c = Color.rgb((Color.red(c0) + (Color.red(t.text) - Color.red(c0)) * k).toInt(), (Color.green(c0) + (Color.green(t.text) - Color.green(c0)) * k).toInt(), (Color.blue(c0) + (Color.blue(t.text) - Color.blue(c0)) * k).toInt())
        }
        return c
    }
    fun dimText(t: P): Int = legible(t.dim, t, t.card, t.bgTop)
    /** ألوان الزر المتدرج مثل COLTON: accent→accent2 مع أعلى تباين للنص. */
    class Btn(val from: Int, val to: Int, val label: Int)
    fun button(t: P): Btn {
        fun mix(c: Int, k: Float) = Color.rgb((Color.red(c) * (1 - k)).toInt(), (Color.green(c) * (1 - k)).toInt(), (Color.blue(c) * (1 - k)).toInt())
        var k = 0f
        while (true) {
            val a = mix(t.accent, k); val b = mix(t.accent2, k)
            fun worst(x: Int) = minOf(contrast(x, a), contrast(x, b))
            val label = listOf(t.bgTop, t.text, Color.BLACK, Color.WHITE).maxByOrNull { worst(it) }!!
            if (worst(label) >= 4.5 || k >= 0.7f) return Btn(a, b, label)
            k += 0.05f
        }
    }
    fun withAlpha(color: Int, a: Int) = (color and 0x00FFFFFF) or (a shl 24)

    /** شبكة اختيار السمات بشكل COLTON بالضبط: مربع بتدرج الوضع الحالي واسم العائلة عليه. */
    fun themeGrid(ctx: Context, cols: Int, totalW: Int, onPicked: () -> Unit): android.widget.GridLayout {
        val g = android.widget.GridLayout(ctx).apply { columnCount = cols; layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL }
        val w = totalW / cols
        val dm = isDark(ctx); val cur = current(ctx)
        families.map { variant(it.first, dm) }.forEach { t ->
            val cell = tv(ctx, t.nameAr, 14f, onFill(t, over(withAlpha(t.bgTop, 0x99), t.bgBottom)), true).apply {
                gravity = android.view.Gravity.CENTER
                background = swatch(t).also { it.cornerRadius = ctx.dpf(14).toFloat(); it.setStroke(if (t.family == cur.family) ctx.dpf(3) else ctx.dpf(1), if (t.family == cur.family) t.accent2 else t.accent) }
                setOnClickListener { select(ctx, t.family, dm); onPicked() }
            }
            g.addView(cell, android.widget.GridLayout.LayoutParams().apply { width = w - ctx.dpf(8); height = ctx.dpf(64); setMargins(ctx.dpf(4), ctx.dpf(4), ctx.dpf(4), ctx.dpf(4)) })
        }
        return g
    }

    /** Smooth multi-stop gradient like COLTON's background (no banding). */
    private fun smoothColors(top: Int, bottom: Int, stops: Int = 16): IntArray = IntArray(stops) { i ->
        val t = i / (stops - 1f); val e = t * t * (3 - 2 * t)
        Color.rgb(
            (Color.red(top) + (Color.red(bottom) - Color.red(top)) * e).toInt(),
            (Color.green(top) + (Color.green(bottom) - Color.green(top)) * e).toInt(),
            (Color.blue(top) + (Color.blue(bottom) - Color.blue(top)) * e).toInt(),
        )
    }

    /** Root background for the current palette (solid when flat or unthemed). */
    fun rootBackground(ctx: Context): GradientDrawable {
        val t = current(ctx)
        return if (t.flat) GradientDrawable().apply { setColor(C.bg) }
        else GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, smoothColors(t.bgTop, t.bgBottom)).apply { setDither(true) }
    }

    fun swatch(t: P): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, smoothColors(t.bgTop, t.bgBottom)).apply { setDither(true) }

}