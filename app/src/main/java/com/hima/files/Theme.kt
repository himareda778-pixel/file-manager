package com.hima.files

import android.content.Context
import android.graphics.Color

/**
 * Calm UI palettes from Ibrahim's theme guide (11 selectable themes).
 * The app's original palette stays the built-in default until the user
 * picks a theme in Settings; no theme is pre-selected on their behalf.
 */
data class ThemePalette(
    val id: String,
    val nameAr: String,
    val dark: Boolean,
    val bgPrimary: Int,
    val bgSecondary: Int,
    val primary: Int,
    val secondary: Int,
    val accent: Int,
    val textPrimary: Int,
    val textSecondary: Int,
)

object ThemeManager {
    private const val PREFS = "fm_settings"
    private const val KEY = "theme_id"

    private fun p(h: String) = Color.parseColor(h)

    val themes: List<ThemePalette> = listOf(
        ThemePalette("calm_deep_ocean", "أعماق المحيط الهادئ", false, p("#F4F9FD"), p("#E6F2FA"), p("#3B82A6"), p("#2B6CB0"), p("#56B4D3"), p("#1E3A5F"), p("#64748B")),
        ThemePalette("misty_forest", "ضباب الغابة", false, p("#F5F8F6"), p("#E8F0EB"), p("#4A7C59"), p("#3A6347"), p("#84A98C"), p("#1F3626"), p("#526B5C")),
        ThemePalette("obsidian_sky", "سماء الليل الأوبسيديان", true, p("#12161F"), p("#1B2230"), p("#60A5FA"), p("#3B82F6"), p("#7DD3FC"), p("#F1F5F9"), p("#94A3B8")),
        ThemePalette("soft_desert_sands", "رمال الصحراء الناعمة", false, p("#FAF8F5"), p("#F2ECE1"), p("#B08968"), p("#9C7352"), p("#DDB892"), p("#4A3B32"), p("#7F6A5D")),
        ThemePalette("misty_mountains", "ضباب الجبال", false, p("#F6F8FA"), p("#EBF0F5"), p("#5C768D"), p("#475E73"), p("#8FA8BE"), p("#243442"), p("#607282")),
        ThemePalette("soft_aurora", "الشفق القطبي الهادئ", true, p("#131822"), p("#1D2432"), p("#4ADE80"), p("#22C55E"), p("#C084FC"), p("#F1F5F9"), p("#94A3B8")),
        ThemePalette("calm_lavender", "حقول اللافندر الناعمة", false, p("#F9F7FC"), p("#F0EBF8"), p("#8B6BAE"), p("#735396"), p("#B89FD4"), p("#2E233D"), p("#6B5B7B")),
        ThemePalette("matcha_zen", "الشاي الأخضر الياباني", false, p("#F7F9F4"), p("#EBF0E4"), p("#6B8E55"), p("#557342"), p("#A3B899"), p("#283322"), p("#5C6B54")),
        ThemePalette("arctic_glacier", "الأنهار الجليدية", false, p("#F8FAFC"), p("#EFF6FF"), p("#4B9CD3"), p("#3682B5"), p("#7CC6FE"), p("#1E293B"), p("#64748B")),
        ThemePalette("volcanic_ash", "الرماد البركاني", true, p("#18181B"), p("#27272A"), p("#A1A1AA"), p("#71717A"), p("#D4A373"), p("#F4F4F5"), p("#A1A1AA")),
        ThemePalette("vaporwave_pastel", "غروب الباستيل", true, p("#191624"), p("#242033"), p("#E07A9B"), p("#C96283"), p("#76C7D6"), p("#F3EFFA"), p("#B4A9C9")),
    )

    /** Saved theme id, or null when the user never picked one (original palette). */
    fun savedId(ctx: Context): String? =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)

    fun byId(id: String?): ThemePalette? = themes.firstOrNull { it.id == id }

    /** Push a palette into the mutable C colors. null restores the original palette. */
    fun applyPalette(t: ThemePalette?) {
        if (t == null) {
            C.bg = p("#F7F7F5"); C.card = Color.WHITE; C.ink = p("#1F2937"); C.sub = p("#6B7280")
            C.line = p("#E5E2DC"); C.track = p("#EAE8E3"); C.brand = p("#0E7A6D"); C.brandSoft = p("#DBF0E8")
        } else {
            C.bg = t.bgPrimary
            C.card = t.bgSecondary
            C.ink = t.textPrimary
            C.sub = t.textSecondary
            C.line = blend(t.textPrimary, t.bgPrimary, if (t.dark) 0.22f else 0.14f)
            C.track = blend(t.textPrimary, t.bgPrimary, if (t.dark) 0.16f else 0.10f)
            C.brand = t.primary
            C.brandSoft = blend(t.primary, t.bgSecondary, if (t.dark) 0.30f else 0.16f)
        }
    }

    /** Apply the saved palette. Call before building any screen. */
    fun applySaved(ctx: Context) = applyPalette(byId(savedId(ctx)))

    /** Persist a choice (null = back to the original palette) and apply it now. */
    fun select(ctx: Context, id: String?) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .apply { if (id == null) remove(KEY) else putString(KEY, id) }.apply()
        applyPalette(byId(id))
    }
}
