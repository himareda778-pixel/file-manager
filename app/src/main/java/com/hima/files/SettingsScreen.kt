package com.hima.files

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView

class SettingsScreen(a: MainActivity) : Screen(a) {

    override val title = "الإعدادات"

    init {
        val scroll = ScrollView(a)
        val body = col(a, a.dpf(16))
        scroll.addView(body)
        addView(scroll)

        body.addView(tv(a, "الثيم", 17f, C.ink, true))
        body.addView(spacer(a, 4))
        body.addView(tv(a, "نفس عائلات ثيمات COLTON الثمانية، فاتح أو داكن. سيب «الأصلي» لو عاجباك ألوان التطبيق الأساسية.", 13f, C.sub))
        body.addView(spacer(a, 10))

        val currentFamily = ThemeManager.savedFamily(a)
        val dark = ThemeManager.isDark(a)

        // original palette entry
        body.addView(familyCard(null, "الأصلي", currentFamily == null))
        body.addView(spacer(a, 8))

        for ((family, name) in ThemeManager.families) {
            body.addView(familyCard(family, name, currentFamily == family))
            body.addView(spacer(a, 8))
        }

        if (currentFamily != null) {
            body.addView(spacer(a, 6))
            val c = card(act, pad = 12)
            val r = row(act)
            r.gravity = android.view.Gravity.CENTER_VERTICAL
            r.addView(tv(act, "الوضع", 15f, C.ink, true), lp(0, -2).apply { weight = 1f })
            val lightBtn = btn(act, "فاتح", !dark, C.brand)
            lightBtn.setOnClickListener { ThemeManager.select(act, currentFamily, false); act.recreate() }
            val darkBtn = btn(act, "داكن", dark, C.brand)
            darkBtn.setOnClickListener { ThemeManager.select(act, currentFamily, true); act.recreate() }
            r.addView(lightBtn, lpm(-2, -2, 0, 0, act.dpf(8), 0))
            r.addView(darkBtn, lp(-2, -2))
            c.addView(r)
            body.addView(c)
        }
        body.addView(spacer(act, 24))
    }

    private fun familyCard(family: String?, name: String, selected: Boolean): View {
        val c = card(act, pad = 12, bgColor = if (selected) C.brandSoft else C.card)
        val r = row(act)
        r.gravity = android.view.Gravity.CENTER_VERTICAL
        val texts = col(act)
        texts.addView(tv(act, name, 15f, C.ink, selected))
        texts.addView(tv(act, if (family == null) "ألوان التطبيق الأساسية" else "فاتح وداكن", 12f, C.sub))
        r.addView(texts, lp(0, -2).apply { weight = 1f })
        // swatches: dark variant + light variant of the family (or brand colors for original)
        val variants = if (family == null) emptyList()
        else listOf(ThemeManager.variant(family, true), ThemeManager.variant(family, false))
        if (family == null) {
            for (s in intArrayOf(C.brand, C.amber, C.blue)) r.addView(dot(s))
        } else {
            for (v in variants) {
                val sw = View(act).apply {
                    background = ThemeManager.swatch(v).apply {
                        cornerRadius = act.dpf(10).toFloat()
                        setStroke(act.dpf(1), C.line)
                    }
                }
                r.addView(sw, lpm(act.dpf(20), act.dpf(20), act.dpf(4), 0, 0, 0))
            }
        }
        if (selected) {
            r.addView(spacerH(act, 8))
            r.addView(tv(act, "✓", 16f, C.brand, true))
        }
        c.addView(r)
        c.setOnClickListener {
            // keep current mode when switching families; default light for a fresh pick
            ThemeManager.select(act, family, if (family == null) false else ThemeManager.isDark(act))
            act.recreate()
        }
        return c
    }

    private fun dot(color: Int): View = View(act).apply {
        background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(color)
            setStroke(act.dpf(1), C.line)
        }
        layoutParams = lpm(act.dpf(18), act.dpf(18), act.dpf(4), 0, 0, 0)
    }
}
