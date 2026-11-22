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

        // الثيمات: compact squares grouped at the top, with each theme's own gleam
        body.addView(tv(a, "الثيمات", 17f, C.ink, true))
        body.addView(spacer(a, 4))
        body.addView(tv(a, "نفس عائلات ثيمات COLTON الثمانية، فاتح أو داكن. سيب «الأصلي» لو عاجباك ألوان التطبيق الأساسية.", 13f, C.sub))
        body.addView(spacer(a, 10))
        body.addView(themeGrid())
        body.addView(spacer(a, 10))

        val currentFamily = ThemeManager.savedFamily(a)
        if (currentFamily != null) {
            val dark = ThemeManager.isDark(a)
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
        body.addView(spacer(act, 18))

        // إمكانية الوصول
        body.addView(tv(a, "إمكانية الوصول", 17f, C.ink, true))
        body.addView(spacer(a, 4))
        body.addView(tv(a, "خيارات تريّح العين وتسهّل القراءة.", 13f, C.sub))
        body.addView(spacer(a, 10))
        body.addView(toggleCard(
            "خط أكبر",
            "تكبير كل النصوص في التطبيق شوية.",
            UiPrefs.isFontLarge(a)
        ) { on -> UiPrefs.setFontLarge(a, on); act.recreate() })
        body.addView(spacer(a, 8))
        body.addView(toggleCard(
            "تقليل الحركة",
            "إيقاف حركات الظهور والضغط والتنقل بين الشاشات لو بتزعجك.",
            UiPrefs.isReduceMotion(a)
        ) { on -> UiPrefs.setReduceMotion(a, on) })
        body.addView(spacer(act, 18))

        // عن التطبيق (الشرح): reachable here after it left the top menu
        val aboutC = card(act, pad = 12)
        val aboutR = row(act)
        aboutR.gravity = android.view.Gravity.CENTER_VERTICAL
        aboutR.addView(tv(act, "الشرح وعن التطبيق", 15f, C.ink, true), lp(0, -2).apply { weight = 1f })
        aboutR.addView(tv(act, "‹", 18f, C.sub))
        aboutC.addView(aboutR)
        aboutC.setOnClickListener { act.show("about") }
        body.addView(aboutC)
        body.addView(spacer(act, 24))
    }

    /** 3-per-row compact squares: original palette + the 8 COLTON families. */
    private fun themeGrid(): View {
        val grid = col(act)
        val current = ThemeManager.savedFamily(act)
        val entries = listOf<String?>(null) + ThemeManager.families.map { it.first }
        var r: LinearLayout? = null
        entries.forEachIndexed { i, family ->
            if (i % 3 == 0) {
                r = row(act)
                grid.addView(r, lp(-1, -2))
            }
            val sq = ThemeManager.themeSquare(act, family, family == current) {
                ThemeManager.select(act, family, if (family == null) false else ThemeManager.isDark(act))
                act.recreate()
            }
            r!!.addView(sq, lpm(0, act.dpf(86), act.dpf(4), act.dpf(4), act.dpf(4), act.dpf(4)).apply { weight = 1f })
        }
        // pad the last row so squares stay equal width
        val rem = entries.size % 3
        if (rem != 0) repeat(3 - rem) { r!!.addView(spacerH(act, 1), lp(0, 1).apply { weight = 1f }) }
        return grid
    }

    /**
     * Toggle card whose button repaints on every tap. The previous version
     * captured [on] once, so the button label never changed and the toggle
     * looked dead on the phone (real feedback, 2026-11-22).
     */
    private fun toggleCard(title: String, desc: String, on: Boolean, onToggle: (Boolean) -> Unit): View {
        val c = card(act, pad = 12)
        val r = row(act)
        r.gravity = android.view.Gravity.CENTER_VERTICAL
        val texts = col(act)
        texts.addView(tv(act, title, 15f, C.ink, true))
        texts.addView(tv(act, desc, 12f, C.sub))
        r.addView(texts, lp(0, -2).apply { weight = 1f })
        var state = on
        val b = btn(act, if (state) "مفعّل" else "إيقاف", state, C.brand)
        b.setOnClickListener {
            state = !state
            onToggle(state)
            paintToggle(b, state)
        }
        r.addView(b, lp(-2, -2))
        c.addView(r)
        return c
    }

    private fun paintToggle(b: com.google.android.material.button.MaterialButton, on: Boolean) {
        b.text = if (on) "مفعّل" else "إيقاف"
        if (on) {
            b.setBackgroundColor(C.brand)
            b.setTextColor(if (luminance(C.brand) > 150) android.graphics.Color.parseColor("#1F2937") else android.graphics.Color.WHITE)
            b.strokeWidth = 0
        } else {
            b.setBackgroundColor(android.graphics.Color.TRANSPARENT)
            b.setTextColor(C.brand)
            b.strokeWidth = act.dpf(1)
            b.strokeColor = android.content.res.ColorStateList.valueOf(C.line)
        }
    }
}
