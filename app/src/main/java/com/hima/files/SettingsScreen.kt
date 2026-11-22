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

        // المظهر: نفس عرض COLTON — زر الوضع ثم شبكة السمات بالوضع الحالي
        body.addView(tv(a, "المظهر", 17f, C.ink, true))
        body.addView(spacer(a, 10))
        val dark = ThemeManager.isDark(a)
        val modeRow = row(act)
        val fam = ThemeManager.savedFamily(a)
        val lightBtn = btn(act, "فاتح", !dark)
        lightBtn.setOnClickListener { ThemeManager.select(act, fam, false); act.recreate() }
        val darkBtn = btn(act, "داكن", dark)
        darkBtn.setOnClickListener { ThemeManager.select(act, fam, true); act.recreate() }
        modeRow.addView(lightBtn, lpm(0, -2, 0, 0, act.dpf(8), 0).apply { weight = 1f })
        modeRow.addView(darkBtn, lp(0, -2).apply { weight = 1f })
        body.addView(modeRow, lp(-1, -2))
        body.addView(spacer(a, 10))
        val gridW = act.resources.displayMetrics.widthPixels - act.dpf(32)
        body.addView(ThemeManager.themeGrid(act, 3, gridW) { act.recreate() })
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
        stylePill(b, on, C.brand)
    }
}
