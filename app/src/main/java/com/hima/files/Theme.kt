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
    )

    val families: List<Pair<String, String>> =
        all.map { it.family to it.nameAr }.distinct()

    fun variant(family: String, dark: Boolean): P =
        all.firstOrNull { it.family == family && it.dark == dark } ?: all[0]

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Saved family, or null when the user never picked a theme (original palette).
     *  Migrates a legacy v1.1 theme_id where the family survives in COLTON. */
    fun savedFamily(ctx: Context): String? {
        val p = prefs(ctx)
        p.getString(KEY_FAMILY, null)?.let { return it }
        val legacy = p.getString(KEY_LEGACY, null) ?: return null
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
        return mapped
    }

    fun isDark(ctx: Context) = prefs(ctx).getBoolean(KEY_DARK, false)

    /** Current palette, or null for the app's original colors. */
    fun current(ctx: Context): P? = savedFamily(ctx)?.let { variant(it, isDark(ctx)) }

    fun select(ctx: Context, family: String?, dark: Boolean) {
        prefs(ctx).edit().apply {
            if (family == null) remove(KEY_FAMILY) else {
                putString(KEY_FAMILY, family)
                putBoolean(KEY_DARK, dark)
            }
        }.apply()
        applyPalette(current(ctx))
    }

    fun applyPalette(t: P?) {
        if (t == null) {
            C.bg = c("#F7F7F5"); C.bgBottom = C.bg; C.flat = true
            C.card = Color.WHITE; C.ink = c("#1F2937"); C.sub = c("#6B7280")
            C.line = c("#E5E2DC"); C.track = c("#EAE8E3"); C.brand = c("#0E7A6D"); C.brandSoft = c("#DBF0E8")
        } else {
            C.bg = t.bgTop; C.bgBottom = t.bgBottom; C.flat = t.flat
            C.card = t.card; C.ink = t.text; C.sub = t.dim
            C.line = blend(t.text, t.bgTop, if (t.dark) 0.22f else 0.14f)
            C.track = blend(t.text, t.bgTop, if (t.dark) 0.16f else 0.10f)
            C.brand = t.accent
            C.brandSoft = blend(t.accent, t.card, if (t.dark) 0.30f else 0.16f)
        }
    }

    fun applySaved(ctx: Context) = applyPalette(current(ctx))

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
        return if (t == null || t.flat) GradientDrawable().apply { setColor(C.bg) }
        else GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, smoothColors(t.bgTop, t.bgBottom)).apply { setDither(true) }
    }

    fun swatch(t: P): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, smoothColors(t.bgTop, t.bgBottom)).apply { setDither(true) }

    /**
     * Per-theme gleam (اللمعة): a diagonal sheen tinted by the theme's own
     * accent2 color, so every theme shines with its own color, the detail
     * the user called out from COLTON's theme cards.
     */
    private fun gleam(t: P?): GradientDrawable {
        val shine = if (t == null) C.amber else t.accent2
        val a = if (t?.dark == false) 0x55 else 0x6E
        val col = (a shl 24) or (shine and 0x00FFFFFF)
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(col, 0x00FFFFFF, col and 0x33FFFFFF)
        )
    }

    /**
     * Compact theme square: gradient swatch + per-theme gleam, name under it,
     * check mark when selected. Shared by the settings grid and the drawer panel.
     * [family] null = the app's original palette square.
     */
    fun themeSquare(ctx: android.content.Context, family: String?, selected: Boolean, onPick: () -> Unit): android.view.View {
        val d = ctx.dpf(1)
        val wrap = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER_HORIZONTAL
        }
        val dark = variant(family ?: "sea", true)
        val light = if (family == null) null else variant(family, false)
        // swatch square: dark variant (or original brand colors) with the gleam on top
        val base = if (family == null)
            GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(C.brand, C.amber))
        else swatch(dark)
        base.cornerRadius = (14 * d).toFloat()
        val layers = android.graphics.drawable.LayerDrawable(arrayOf(base, gleam(if (family == null) null else dark))).apply {
            setLayerInset(1, 0, 0, 0, 0)
        }
        val sq = android.widget.FrameLayout(ctx).apply {
            background = layers
            foreground = null
        }
        // light-variant corner chip so each family shows both modes
        if (light != null) {
            // small square (not circle): the family's light variant
            val chipD = swatch(light).apply { cornerRadius = (5 * d).toFloat(); setStroke(d, C.line) }
            val chip = android.view.View(ctx).apply { background = chipD }
            val clp = android.widget.FrameLayout.LayoutParams(18 * d, 18 * d).apply {
                gravity = android.view.Gravity.BOTTOM or android.view.Gravity.LEFT
                setMargins(6 * d, 0, 0, 6 * d)
            }
            sq.addView(chip, clp)
        }
        if (selected) {
            val mark = tv(ctx, "✓", 16f, if (luminance(dark.bgTop) > 140) Color.parseColor("#1F2937") else Color.WHITE, true)
            val mlp = android.widget.FrameLayout.LayoutParams(-2, -2).apply {
                gravity = android.view.Gravity.TOP or android.view.Gravity.RIGHT
                setMargins(0, 4 * d, 6 * d, 0)
            }
            sq.addView(mark, mlp)
        }
        val sqLp = android.widget.LinearLayout.LayoutParams(-1, 0).apply { weight = 1f }
        wrap.addView(sq, sqLp)
        // selected outline
        if (selected) {
            sq.outlineProvider = null
            layers.setLayerInset(0, 0, 0, 0, 0)
            sq.foreground = GradientDrawable().apply {
                cornerRadius = (14 * d).toFloat()
                setStroke(2 * d, C.brand)
            }
        }
        val name = if (family == null) "الأصلي" else families.first { it.first == family }.second
        val label = tv(ctx, name, 11.5f, if (selected) C.ink else C.sub, selected).apply {
            gravity = android.view.Gravity.CENTER
            textAlignment = android.view.View.TEXT_ALIGNMENT_CENTER
            maxLines = 1
        }
        wrap.addView(label)
        wrap.setOnClickListener { onPick() }
        return wrap
    }
}
